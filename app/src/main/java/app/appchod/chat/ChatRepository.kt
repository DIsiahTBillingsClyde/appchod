package app.appchod.chat

import app.appchod.packs.ContentPacks
import app.appchod.packs.PackKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Where chats come from. M1 uses [DemoChatRepository]; M2 replaces it with a Matrix-backed
 * implementation without changing the UI.
 */
interface ChatRepository {
    val friends: StateFlow<List<Friend>>
    val messages: StateFlow<Map<String, List<Message>>>
    val typing: StateFlow<Set<String>>

    /** Your Matrix user ID, or null in the demo. */
    val myUserId: String?

    /** Short messages for the person when something fails in the background. */
    val notices: SharedFlow<String>

    fun send(friendId: String, draft: MessageDraft)
    fun setMySpicy(friendId: String, on: Boolean)
    fun setBlocked(friendId: String, blocked: Boolean)
    suspend fun report(friendId: String, messageIds: List<String>, note: String): ReportReceipt

    /** Sends a friend request to a username, user ID or invite link. */
    suspend fun addFriend(input: String): AddFriendResult
    fun answerRequest(friendId: String, accept: Boolean)

    /** Stops background work. */
    fun close() {}
}

data class ReportReceipt(val friendId: String, val messageCount: Int, val submittedLocally: Boolean)

sealed interface AddFriendResult {
    data class Sent(val friendId: String) : AddFriendResult
    data class AlreadyFriends(val friendId: String) : AddFriendResult
    data class Invalid(val why: String) : AddFriendResult
}

/**
 * Simulated friends who reply with random pack content. Clearly labelled as a demo in the UI.
 * Nothing leaves the phone.
 */
class DemoChatRepository(
    private val packs: ContentPacks,
    private val scope: CoroutineScope,
    private val random: Random = Random.Default,
    private val clock: () -> Long = System::currentTimeMillis,
) : ChatRepository {

    private var nextId = 1L
    private val _friends = MutableStateFlow(
        listOf(
            Friend("tasha", "Tasha Okafor", "@tasha", 0, SpicyConsent(theirs = true)),
            Friend("rohan", "Rohan Mehta", "@rohan", 1),
            Friend("lena", "Lena Fischer", "@lena", 2, SpicyConsent(theirs = true)),
            Friend("dev", "Dev Nair", "@devnair", 3),
        ),
    )
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _messages = MutableStateFlow(seedMessages())
    override val messages: StateFlow<Map<String, List<Message>>> = _messages.asStateFlow()

    private val _typing = MutableStateFlow<Set<String>>(emptySet())
    override val typing: StateFlow<Set<String>> = _typing.asStateFlow()

    val reports = mutableListOf<ReportReceipt>()

    override val myUserId: String? = null
    override val notices = MutableSharedFlow<String>(extraBufferCapacity = 4)

    override suspend fun addFriend(input: String): AddFriendResult =
        AddFriendResult.Invalid("The demo has only pretend friends. Sign in to add real ones.")

    override fun answerRequest(friendId: String, accept: Boolean) = Unit

    override fun send(friendId: String, draft: MessageDraft) {
        val friend = friend(friendId) ?: return
        if (friend.blocked) return
        append(friendId, draft.toMessage(ME))
        scheduleReply(friendId)
    }

    override fun setMySpicy(friendId: String, on: Boolean) = updateFriend(friendId) {
        it.copy(spicy = it.spicy.copy(mine = on))
    }

    override fun setBlocked(friendId: String, blocked: Boolean) = updateFriend(friendId) { it.copy(blocked = blocked) }

    override suspend fun report(friendId: String, messageIds: List<String>, note: String): ReportReceipt {
        // M2 sends this to the moderation inbox. In the demo it is only recorded on the phone.
        return ReportReceipt(friendId, messageIds.size, submittedLocally = true).also { reports += it }
    }

    private fun scheduleReply(friendId: String) {
        if (friendId in _typing.value) return
        scope.launch {
            delay(700)
            _typing.update { it + friendId }
            delay(1500L + random.nextLong(1200))
            _typing.update { it - friendId }
            val friend = friend(friendId) ?: return@launch
            if (!friend.blocked) append(friendId, randomReply(friend.spicy.active).toMessage(friendId))
        }
    }

    fun randomReply(spicyActive: Boolean): MessageDraft {
        val kinds = listOf(PackKind.STICKER, PackKind.STICKER, PackKind.INSULT, PackKind.QUOTE, PackKind.SWEAR, PackKind.EMOJI)
        return when (val kind = kinds.random(random)) {
            PackKind.STICKER -> packs.stickers.random(random).let {
                MessageDraft(MessageKind.STICKER, it.caption, sticker = Sticker(it.emoji, it.caption, it.animation))
            }
            else -> {
                val entry = packs.entries(kind, spicyActive).random(random)
                MessageDraft(kind.toMessageKind(), entry.text, detail = entry.by ?: entry.meaning, spicy = entry.spicy)
            }
        }
    }

    private fun MessageDraft.toMessage(sender: String) =
        Message("demo-${nextId++}", sender, kind, text, detail, sticker, spicy, clock())

    private fun append(friendId: String, message: Message) =
        _messages.update { it + (friendId to (it[friendId].orEmpty() + message)) }

    private fun friend(id: String) = _friends.value.firstOrNull { it.id == id }

    private fun updateFriend(id: String, change: (Friend) -> Friend) =
        _friends.update { list -> list.map { if (it.id == id) change(it) else it } }

    private fun seedMessages(): Map<String, List<Message>> {
        val now = clock()
        val hour = 3_600_000L
        return mapOf(
            "tasha" to listOf(
                Message("demo-${nextId++}", "tasha", MessageKind.STICKER, "Grabs popcorn", sticker = packs.stickers.first { it.caption == "Grabs popcorn" }.let { Sticker(it.emoji, it.caption, it.animation) }, sentAt = now - hour),
                Message("demo-${nextId++}", ME, MessageKind.INSULT, "Your vibe is a loading screen.", sentAt = now - hour + 60_000),
                Message("demo-${nextId++}", "tasha", MessageKind.QUOTE, "Hell is other people.", detail = "Jean-Paul Sartre, No Exit", sentAt = now - hour + 120_000),
            ),
            "rohan" to listOf(Message("demo-${nextId++}", "rohan", MessageKind.EMOJI, "🍕❓", detail = "Pizza?", sentAt = now - 2 * hour)),
            "lena" to listOf(Message("demo-${nextId++}", "lena", MessageKind.SWEAR, "Cheese and crackers!", sentAt = now - 24 * hour)),
        )
    }
}

fun PackKind.toMessageKind(): MessageKind = when (this) {
    PackKind.STICKER -> MessageKind.STICKER
    PackKind.QUOTE -> MessageKind.QUOTE
    PackKind.INSULT -> MessageKind.INSULT
    PackKind.SWEAR -> MessageKind.SWEAR
    PackKind.EMOJI -> MessageKind.EMOJI
    PackKind.MADLIB -> MessageKind.MADLIB
}
