package app.appchod.chat

import app.appchod.packs.StickerAnimation

const val ME = "me"

enum class MessageKind {
    STICKER, QUOTE, INSULT, SWEAR, EMOJI, MADLIB, REMIX,

    /** Plain text sent from another Matrix app. Shown as "📵 tried to talk normally", never as text. */
    NORMIE,

    /** An Appchod message that broke the rules (filtered or malformed). [Message.detail] says why. */
    BLOCKED,

    /** Encrypted message this phone can't read (yet). */
    LOCKED,
}

/**
 * One message. There is no "plain text" kind: every message is one of the weird kinds.
 * [detail] holds the quote's attribution, the emoji riddle's meaning or the remix style.
 */
data class Message(
    /** Matrix event ID (or a local transaction ID until the server confirms it). */
    val id: String,
    val senderId: String,
    val kind: MessageKind,
    val text: String,
    val detail: String? = null,
    val sticker: Sticker? = null,
    val spicy: Boolean = false,
    val sentAt: Long,
)

data class Sticker(val emoji: String, val caption: String, val animation: StickerAnimation)

/** What the composer hands to the repository. */
data class MessageDraft(
    val kind: MessageKind,
    val text: String,
    val detail: String? = null,
    val sticker: Sticker? = null,
    val spicy: Boolean = false,
)

data class Friend(
    val id: String,
    val name: String,
    val handle: String,
    val colorIndex: Int,
    val spicy: SpicyConsent = SpicyConsent(),
    val blocked: Boolean = false,
    val isDemo: Boolean = true,
    val request: FriendRequest = FriendRequest.NONE,
)

enum class FriendRequest {
    NONE,

    /** They invited you. Nothing of theirs is shown until you accept. */
    INCOMING,

    /** You invited them and they haven't accepted yet. */
    OUTGOING,
}

/**
 * Spicy mode is on in a chat only while every member has switched it on (SPEC.md section 5).
 * Each member's choice is a Matrix state event (see `SpicyWire`).
 */
data class SpicyConsent(val mine: Boolean = false, val theirs: Boolean = false) {
    val active: Boolean get() = mine && theirs

    val status: SpicyStatus
        get() = when {
            active -> SpicyStatus.ON
            mine -> SpicyStatus.WAITING_FOR_THEM
            theirs -> SpicyStatus.THEY_WANT_IT
            else -> SpicyStatus.OFF
        }
}

enum class SpicyStatus { OFF, WAITING_FOR_THEM, THEY_WANT_IT, ON }
