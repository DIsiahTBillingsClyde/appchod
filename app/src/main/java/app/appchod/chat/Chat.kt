package app.appchod.chat

import app.appchod.packs.StickerAnimation

const val ME = "me"

enum class MessageKind { STICKER, QUOTE, INSULT, SWEAR, EMOJI, MADLIB, REMIX }

/**
 * One message. There is no "plain text" kind: every message is one of the weird kinds.
 * [detail] holds the quote's attribution, the emoji riddle's meaning or the remix style.
 */
data class Message(
    val id: Long,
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
)

/**
 * Spicy mode is on in a chat only while every member has switched it on (SPEC.md section 5).
 * In M2 each member's choice is stored in Matrix room account data.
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
