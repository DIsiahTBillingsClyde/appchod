package app.appchod.matrix

import app.appchod.account.Homeserver
import app.appchod.account.MatrixAccountApi
import app.appchod.account.MatrixException
import app.appchod.chat.AddFriendResult
import app.appchod.chat.ChatRepository
import app.appchod.chat.Friend
import app.appchod.chat.FriendRequest
import app.appchod.chat.ME
import app.appchod.chat.Message
import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.chat.ReportReceipt
import app.appchod.chat.SpicyConsent
import app.appchod.safety.SafetyFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.CreateRoomParameters
import org.matrix.rustcomponents.sdk.EventOrTransactionId
import org.matrix.rustcomponents.sdk.IgnoredUsersListener
import org.matrix.rustcomponents.sdk.Membership
import org.matrix.rustcomponents.sdk.MessageType
import org.matrix.rustcomponents.sdk.MsgLikeKind
import org.matrix.rustcomponents.sdk.Room
import org.matrix.rustcomponents.sdk.RoomPreset
import org.matrix.rustcomponents.sdk.RoomStateEvent
import org.matrix.rustcomponents.sdk.RoomStateEventsListener
import org.matrix.rustcomponents.sdk.RoomVisibility
import org.matrix.rustcomponents.sdk.SyncService
import org.matrix.rustcomponents.sdk.TaskHandle
import org.matrix.rustcomponents.sdk.TextMessageContent
import org.matrix.rustcomponents.sdk.Timeline
import org.matrix.rustcomponents.sdk.TimelineDiff
import org.matrix.rustcomponents.sdk.TimelineItem
import org.matrix.rustcomponents.sdk.TimelineItemContent
import org.matrix.rustcomponents.sdk.TimelineListener
import uniffi.ruma_events.stateEventTypeFromString
import java.util.concurrent.ConcurrentHashMap

/**
 * [ChatRepository] backed by a real Matrix account through the Matrix Rust SDK.
 *
 * A friend is a direct (1:1), end-to-end encrypted room with one other person. Messages use
 * [AppchodWire]; spicy consent uses [SpicyWire]. Blocking uses Matrix "ignore", so the server
 * stops delivering the blocked person's messages and invites to you.
 *
 * Group chats come in a later milestone.
 */
class MatrixChatRepository(
    private val client: Client,
    private val filter: SafetyFilter,
    private val scope: CoroutineScope,
) : ChatRepository {

    override val myUserId: String = client.userId()
    private val myServer = myUserId.substringAfter(':')
    private val accountApi = MatrixAccountApi(Homeserver.parse(client.homeserver()))

    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _messages = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    override val messages: StateFlow<Map<String, List<Message>>> = _messages.asStateFlow()

    // Appchod sends no typing notifications: they tell the server when you're active.
    override val typing: StateFlow<Set<String>> = MutableStateFlow(emptySet())

    override val notices = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Everything we hold per friend room. Native handles are released in [close]. */
    private class RoomSlot(val room: Room) {
        var otherUserId: String? = null
        var timeline: Timeline? = null
        var timelineHandle: TaskHandle? = null
        var spicyHandle: TaskHandle? = null
        var consent = SpicyConsent()
        /** Mirrors the SDK timeline item by item; null for items that aren't messages. */
        val items = mutableListOf<Message?>()
    }

    private val slots = ConcurrentHashMap<String, RoomSlot>()
    @Volatile private var ignored: Set<String> = emptySet()
    private var ignoredHandle: TaskHandle? = null
    private var sync: SyncService? = null
    private var loop: Job? = null

    fun start() {
        ignoredHandle = client.subscribeToIgnoredUsers(object : IgnoredUsersListener {
            override fun call(ignoredUserIds: List<String>) {
                ignored = ignoredUserIds.toSet()
                publishFriends()
            }
        })
        loop = scope.launch {
            runCatching {
                sync = client.syncService().finish().also { it.start() }
            }.onFailure { notices.tryEmit("Can't reach your server. Check your connection.") }
            // The room list is read from the SDK's local store, so this is cheap. The timeline and
            // state listeners below push new messages and spicy changes as they arrive.
            while (isActive) {
                runCatching { refreshRooms() }
                delay(ROOM_REFRESH_MS)
            }
        }
    }

    override fun close() {
        loop?.cancel()
        scope.launch { runCatching { sync?.stop() } }
        ignoredHandle?.cancel()
        slots.values.forEach { slot ->
            slot.timelineHandle?.cancel()
            slot.spicyHandle?.cancel()
            slot.timeline?.destroy()
            slot.room.destroy()
        }
        slots.clear()
    }

    private suspend fun refreshRooms() {
        val current = client.rooms()
        val seen = mutableSetOf<String>()
        for (room in current) {
            val id = room.id()
            val membership = room.membership()
            if (membership != Membership.JOINED && membership != Membership.INVITED) {
                room.destroy()
                continue
            }
            seen += id
            val slot = slots[id]
            if (slot == null) {
                val fresh = RoomSlot(room)
                slots[id] = fresh
                if (membership == Membership.JOINED) attach(fresh)
            } else {
                room.destroy()
                if (membership == Membership.JOINED && slot.timeline == null) attach(slot)
            }
        }
        (slots.keys - seen).forEach { id -> slots.remove(id)?.let { it.timelineHandle?.cancel(); it.spicyHandle?.cancel() } }
        publishFriends()
    }

    /** Starts listening to a joined room's timeline and spicy state. */
    private suspend fun attach(slot: RoomSlot) {
        val room = slot.room
        slot.otherUserId = otherMember(room)
        val timeline = room.timeline()
        slot.timeline = timeline
        slot.timelineHandle = timeline.addListener(object : TimelineListener {
            override fun onUpdate(diff: List<TimelineDiff>) {
                synchronized(slot.items) { diff.forEach { apply(slot, it) } }
                publishMessages(room.id(), slot)
            }
        })
        scope.launch { runCatching { timeline.paginateBackwards(INITIAL_HISTORY.toUShort()) } }

        val spicyType = stateEventTypeFromString(SpicyWire.TYPE)
        val onSpicy = { events: List<RoomStateEvent> ->
            val others = listOfNotNull(slot.otherUserId)
            val (mine, theirs) = SpicyWire.consent(events.map { SpicyWire.StateEntry(it.stateKey, it.sender, it.contentJson) }, myUserId, others)
            slot.consent = SpicyConsent(mine, theirs)
            publishFriends()
        }
        runCatching { onSpicy(room.stateEvents(spicyType)) }
        slot.spicyHandle = room.subscribeToStateEvents(
            stateEventTypeFromString(SpicyWire.TYPE),
            object : RoomStateEventsListener {
                override fun onUpdate(events: List<RoomStateEvent>) = onSpicy(events)
            },
        )
    }

    private suspend fun otherMember(room: Room): String? {
        room.heroes().firstOrNull { it.userId != myUserId }?.let { return it.userId }
        val members = room.members()
        val chunk = members.nextChunk(10u).orEmpty()
        return chunk.map { it.userId }.firstOrNull { it != myUserId }
    }

    private fun apply(slot: RoomSlot, d: TimelineDiff) {
        val list = slot.items
        when (d) {
            is TimelineDiff.Append -> list.addAll(d.values.map(::toMessage))
            is TimelineDiff.Clear -> list.clear()
            is TimelineDiff.PushFront -> list.add(0, toMessage(d.value))
            is TimelineDiff.PushBack -> list.add(toMessage(d.value))
            is TimelineDiff.PopFront -> if (list.isNotEmpty()) list.removeAt(0)
            is TimelineDiff.PopBack -> if (list.isNotEmpty()) list.removeAt(list.lastIndex)
            is TimelineDiff.Insert -> list.add(d.index.toInt().coerceIn(0, list.size), toMessage(d.value))
            is TimelineDiff.Set -> d.index.toInt().let { i -> if (i in list.indices) list[i] = toMessage(d.value) }
            is TimelineDiff.Remove -> d.index.toInt().let { i -> if (i in list.indices) list.removeAt(i) }
            is TimelineDiff.Truncate -> d.length.toInt().let { n -> while (list.size > n) list.removeAt(list.lastIndex) }
            is TimelineDiff.Reset -> { list.clear(); list.addAll(d.values.map(::toMessage)) }
        }
    }

    /** Converts one SDK timeline item, then releases its native handle. */
    private fun toMessage(item: TimelineItem): Message? = item.use { it ->
        val ev = it.asEvent() ?: return@use null
        val content = ev.content as? TimelineItemContent.MsgLike ?: return@use null
        val id = when (val e = ev.eventOrTransactionId) {
            is EventOrTransactionId.EventId -> e.eventId
            is EventOrTransactionId.TransactionId -> "txn:" + e.transactionId
        }
        val sender = if (ev.isOwn) ME else ev.sender
        val sentAt = ev.timestamp.toLong()
        val base = Message(id, sender, MessageKind.NORMIE, "", sentAt = sentAt)
        val result = when (content.content.kind) {
            is MsgLikeKind.Message -> {
                // Spicy is decided at display time against the chat's current consent, so decode as "not active".
                when (val d = AppchodWire.decode(ev.lazyProvider.latestJson() ?: "", spicyActive = false, filter = filter)) {
                    is AppchodWire.Incoming.Appchod -> base.copy(
                        kind = d.draft.kind, text = d.draft.text, detail = d.draft.detail,
                        sticker = d.draft.sticker, spicy = d.draft.spicy,
                    )
                    AppchodWire.Incoming.Normie -> base
                    is AppchodWire.Incoming.Blocked -> base.copy(kind = MessageKind.BLOCKED, detail = d.reason)
                }
            }
            is MsgLikeKind.UnableToDecrypt -> base.copy(kind = MessageKind.LOCKED)
            is MsgLikeKind.Sticker -> base // A Matrix sticker from another app: images aren't allowed in Appchod.
            else -> null
        }
        ev.lazyProvider.destroy()
        result
    }

    private fun publishMessages(roomId: String, slot: RoomSlot) {
        val list = synchronized(slot.items) { slot.items.filterNotNull() }
        _messages.update { it + (roomId to list) }
    }

    private fun publishFriends() {
        val list = slots.entries.mapNotNull { (roomId, slot) ->
            val room = slot.room
            val invited = room.membership() == Membership.INVITED
            val other = slot.otherUserId ?: if (invited) null else return@mapNotNull null
            val display = room.displayName()?.takeIf { it.isNotBlank() } ?: other ?: "Friend request"
            val waiting = !invited && room.activeMembersCount() < 2uL
            Friend(
                id = roomId,
                name = display,
                handle = other ?: "wants to be your friend",
                colorIndex = (other ?: roomId).hashCode().mod(8),
                spicy = slot.consent,
                blocked = other != null && other in ignored,
                isDemo = false,
                request = when {
                    invited -> FriendRequest.INCOMING
                    waiting -> FriendRequest.OUTGOING
                    else -> FriendRequest.NONE
                },
            )
        }.sortedWith(compareBy<Friend> { it.request != FriendRequest.INCOMING }.thenBy { it.name.lowercase() })
        _friends.value = list
    }

    override fun send(friendId: String, draft: MessageDraft) {
        val slot = slots[friendId] ?: return
        val friend = _friends.value.firstOrNull { it.id == friendId } ?: return
        if (friend.blocked || friend.request == FriendRequest.INCOMING) return
        val timeline = slot.timeline ?: return
        scope.launch {
            runCatching {
                val out = AppchodWire.encode(draft)
                val msg = timeline.createMessageContent(MessageType.Text(TextMessageContent(out.fallbackBody, null)))
                    ?: error("Couldn't build the message")
                timeline.sendWithExtraContent(msg, out.extraContentJson).destroy()
            }.onFailure { notices.tryEmit("Couldn't send that. It'll retry when you're back online.") }
        }
    }

    override fun setMySpicy(friendId: String, on: Boolean) {
        val slot = slots[friendId] ?: return
        scope.launch {
            runCatching { slot.room.sendStateEventRaw(SpicyWire.TYPE, myUserId, SpicyWire.content(on)) }
                .onFailure { notices.tryEmit("Couldn't change spicy mode. Try again.") }
        }
    }

    override fun setBlocked(friendId: String, blocked: Boolean) {
        val other = slots[friendId]?.otherUserId ?: return
        scope.launch {
            runCatching { if (blocked) client.ignoreUser(other) else client.unignoreUser(other) }
                .onFailure { notices.tryEmit("Couldn't update the block. Try again.") }
        }
    }

    /**
     * Messages are end-to-end encrypted, so moderators can't read them on the server. The
     * reporter's phone copies the reported messages into the report, and nothing else
     * (MODERATION_POLICY.md). Event IDs let moderators check the messages exist.
     */
    override suspend fun report(friendId: String, messageIds: List<String>, note: String): ReportReceipt {
        val slot = slots[friendId] ?: return ReportReceipt(friendId, 0, submittedLocally = false)
        val other = slot.otherUserId ?: return ReportReceipt(friendId, 0, submittedLocally = false)
        val chosen = _messages.value[friendId].orEmpty().filter { it.id in messageIds && it.senderId != ME }
        val reason = buildString {
            appendLine("[Appchod report v1]")
            if (note.isNotBlank()) appendLine("Note: ${note.take(500)}")
            chosen.take(MAX_REPORTED).forEach { m ->
                appendLine("- ${m.id} ${m.kind.name.lowercase()}: ${m.text.take(300)}${m.detail?.let { " ($it)" } ?: ""}")
            }
        }
        return try {
            client.reportUser(other, reason)
            ReportReceipt(friendId, chosen.size, submittedLocally = false)
        } catch (e: Exception) {
            notices.tryEmit("Couldn't send the report. Check your connection and try again.")
            ReportReceipt(friendId, 0, submittedLocally = false)
        }
    }

    override suspend fun addFriend(input: String): AddFriendResult {
        val userId = FriendLinks.parse(input, myServer)
            ?: return AddFriendResult.Invalid("That isn't a username or an Appchod link.")
        if (userId == myUserId) return AddFriendResult.Invalid("That's you.")
        client.getDmRoom(userId)?.let { room -> return AddFriendResult.AlreadyFriends(room.id().also { room.destroy() }) }

        // The server hides profiles from strangers, so check the name exists the way sign-up does.
        if (userId.substringAfter(':') == myServer) {
            val exists = try {
                !accountApi.isUsernameAvailable(userId.substring(1).substringBefore(':'))
            } catch (e: MatrixException) {
                e.errcode == "M_USER_IN_USE"
            } catch (e: Exception) {
                return AddFriendResult.Invalid("Couldn't reach your server. Try again.")
            }
            if (!exists) return AddFriendResult.Invalid("No one is called ${userId.substringBefore(':')} here.")
        } else {
            return AddFriendResult.Invalid("That person is on another Appchod server. Servers don't talk to each other yet.")
        }

        return try {
            val roomId = client.createRoom(
                CreateRoomParameters(
                    name = null,
                    isEncrypted = true,
                    isDirect = true,
                    visibility = RoomVisibility.Private,
                    preset = RoomPreset.TRUSTED_PRIVATE_CHAT,
                    invite = listOf(userId),
                ),
            )
            refreshRooms()
            AddFriendResult.Sent(roomId)
        } catch (e: Exception) {
            AddFriendResult.Invalid("Couldn't send the request. Try again.")
        }
    }

    override fun answerRequest(friendId: String, accept: Boolean) {
        val slot = slots[friendId] ?: return
        scope.launch {
            runCatching {
                if (accept) slot.room.join() else { slot.room.leave(); runCatching { slot.room.forget() } }
                refreshRooms()
            }.onFailure { notices.tryEmit("Couldn't answer the request. Try again.") }
        }
    }

    companion object {
        private const val ROOM_REFRESH_MS = 2_000L
        private const val INITIAL_HISTORY = 40
        private const val MAX_REPORTED = 20
    }
}
