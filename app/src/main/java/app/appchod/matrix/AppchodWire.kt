package app.appchod.matrix

import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.chat.Sticker
import app.appchod.packs.StickerAnimation
import app.appchod.safety.SafetyCategory
import app.appchod.safety.SafetyFilter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * How Appchod messages look on the wire.
 *
 * Each message is an ordinary, end-to-end encrypted `m.room.message` with `msgtype: m.text`, so
 * the Matrix SDK shows it in the timeline and other Matrix apps show the readable fallback in
 * `body`. The structured message sits next to it under the [KEY] key:
 *
 * ```json
 * {"msgtype": "m.text", "body": "[Appchod quote] “Hell is other people.” — Sartre",
 *  "app.appchod.message": {"v": 1, "kind": "quote", "text": "Hell is other people.", "detail": "Sartre"}}
 * ```
 *
 * A message without that key came from another Matrix app, which means someone typed plain
 * text. Appchod never shows it: it shows "📵 tried to talk normally" instead (SPEC.md D2).
 *
 * Incoming payloads are untrusted. [decode] caps lengths, rejects unknown kinds and runs the
 * safety filter again, so a modified client can't push hate speech or unconsented swears
 * past the rules.
 */
object AppchodWire {
    const val KEY = "app.appchod.message"
    const val VERSION = 1
    const val MAX_TEXT = 500
    const val MAX_DETAIL = 160

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }

    @Serializable
    data class Payload(
        val v: Int = VERSION,
        val kind: String,
        val text: String,
        val detail: String? = null,
        val sticker: StickerPayload? = null,
        val spicy: Boolean = false,
    )

    @Serializable
    data class StickerPayload(val emoji: String, val caption: String, @SerialName("anim") val animation: String)

    /** The `body` fallback and the extra content JSON for `Timeline.sendWithExtraContent`. */
    data class Outgoing(val fallbackBody: String, val extraContentJson: String)

    fun encode(draft: MessageDraft): Outgoing {
        require(draft.kind in SENDABLE) { "Can't send ${draft.kind}" }
        val payload = Payload(
            kind = draft.kind.wireName,
            text = draft.text.take(MAX_TEXT),
            detail = draft.detail?.take(MAX_DETAIL),
            sticker = draft.sticker?.let { StickerPayload(it.emoji, it.caption.take(MAX_DETAIL), it.animation.name.lowercase()) },
            spicy = draft.spicy,
        )
        val extra = buildJsonObject { put(KEY, json.encodeToJsonElement(payload)) }
        return Outgoing(fallback(payload), extra.toString())
    }

    /** What an incoming `m.room.message` turned out to be. */
    sealed interface Incoming {
        data class Appchod(val draft: MessageDraft) : Incoming
        /** Plain text from another Matrix app. The text itself is dropped. */
        data object Normie : Incoming
        /** An Appchod message that broke the rules (bad payload, or content the filter blocks). */
        data class Blocked(val reason: String) : Incoming
    }

    /**
     * Decodes the full event JSON (as from `LazyTimelineItemProvider.latestJson()`), or just its
     * `content`. [spicyActive] is whether both people have spicy mode on in this chat.
     */
    fun decode(eventJson: String, spicyActive: Boolean, filter: SafetyFilter): Incoming {
        val root = runCatching { json.parseToJsonElement(eventJson).jsonObject }.getOrNull() ?: return Incoming.Normie
        val content = (root["content"] as? JsonObject) ?: root
        val raw = content[KEY] as? JsonObject ?: return Incoming.Normie
        val p = runCatching { json.decodeFromJsonElement<Payload>(raw) }.getOrNull() ?: return Incoming.Blocked("unreadable")
        if (p.v > VERSION) return Incoming.Blocked("from a newer Appchod; update the app")
        val kind = KINDS[p.kind] ?: return Incoming.Blocked("unknown kind")
        if (p.text.isBlank() || p.text.length > MAX_TEXT || (p.detail?.length ?: 0) > MAX_DETAIL) return Incoming.Blocked("too long")
        val sticker = p.sticker?.let { s ->
            val anim = StickerAnimation.entries.firstOrNull { it.name.equals(s.animation, ignoreCase = true) } ?: StickerAnimation.PULSE
            Sticker(s.emoji.take(16), s.caption.take(MAX_DETAIL), anim)
        }
        if (kind == MessageKind.STICKER && sticker == null) return Incoming.Blocked("sticker without a sticker")

        val verdict = filter.check(listOfNotNull(p.text, p.detail, sticker?.caption).joinToString(" "), spicyAllowed = true, maxWords = 120)
        if (SafetyCategory.HATE in verdict.categories || SafetyCategory.THREAT in verdict.categories) {
            return Incoming.Blocked("hidden by your safety filter")
        }
        // Swears are marked spicy by the sender's app. Don't trust that flag alone: anything the
        // filter calls profane is treated as spicy, so it stays hidden until both opt in.
        val profane = !filter.check(p.text, spicyAllowed = false, maxWords = 120).isAllowed && !spicyActive
        return Incoming.Appchod(MessageDraft(kind, p.text, p.detail, sticker, spicy = p.spicy || profane))
    }

    private fun fallback(p: Payload): String {
        val label = "[Appchod ${p.kind}]"
        val body = when (p.kind) {
            "quote" -> "“${p.text}”" + (p.detail?.let { " — $it" } ?: "")
            "sticker" -> "${p.sticker?.emoji.orEmpty()} ${p.text}"
            else -> p.text
        }
        return if (p.spicy) "$label 🌶 spicy message (open Appchod to see it)" else "$label $body"
    }

    private val SENDABLE = setOf(
        MessageKind.STICKER, MessageKind.QUOTE, MessageKind.INSULT, MessageKind.SWEAR,
        MessageKind.EMOJI, MessageKind.MADLIB, MessageKind.REMIX,
    )
    private val MessageKind.wireName get() = name.lowercase()
    private val KINDS = SENDABLE.associateBy { it.wireName }
}

/**
 * Spicy consent, stored as one state event per member: type [TYPE], state key = the member's
 * user ID, content `{"on": true}`.
 *
 * State events are not end-to-end encrypted, so the server can see who switched spicy on
 * (recorded in DATA_MAP.md). In current room versions any member with enough power can write
 * any state key, so [consent] only trusts an event whose sender is its own state key.
 */
object SpicyWire {
    const val TYPE = "app.appchod.spicy"

    fun content(on: Boolean): String = """{"on":$on}"""

    data class StateEntry(val stateKey: String, val sender: String, val contentJson: String)

    /** Returns (mine, theirs). Theirs is on only if every other member is on. */
    fun consent(entries: List<StateEntry>, me: String, others: Collection<String>): Pair<Boolean, Boolean> {
        val on = entries
            .filter { it.sender == it.stateKey }
            .associate { it.stateKey to isOn(it.contentJson) }
        val mine = on[me] == true
        val theirs = others.isNotEmpty() && others.all { on[it] == true }
        return mine to theirs
    }

    private fun isOn(contentJson: String): Boolean = runCatching {
        (Json.parseToJsonElement(contentJson).jsonObject["on"] as? JsonPrimitive)?.booleanOrNull == true
    }.getOrDefault(false)
}
