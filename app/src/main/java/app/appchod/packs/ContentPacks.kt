package app.appchod.packs

import app.appchod.safety.SafetyCategory
import app.appchod.safety.SafetyFilter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Pack(
    val id: String,
    val kind: PackKind,
    val name: String,
    val entries: List<TextEntry> = emptyList(),
    val stickers: List<StickerEntry> = emptyList(),
    val templates: List<MadLibTemplate> = emptyList(),
)

@Serializable
enum class PackKind {
    @kotlinx.serialization.SerialName("sticker") STICKER,
    @kotlinx.serialization.SerialName("quote") QUOTE,
    @kotlinx.serialization.SerialName("insult") INSULT,
    @kotlinx.serialization.SerialName("swear") SWEAR,
    @kotlinx.serialization.SerialName("emoji") EMOJI,
    @kotlinx.serialization.SerialName("madlib") MADLIB,
}

@Serializable
data class TextEntry(
    val text: String,
    val by: String? = null,
    val meaning: String? = null,
    val spicy: Boolean = false,
)

@Serializable
data class StickerEntry(val emoji: String, val caption: String, val animation: StickerAnimation)

@Serializable
enum class StickerAnimation {
    @kotlinx.serialization.SerialName("pulse") PULSE,
    @kotlinx.serialization.SerialName("shake") SHAKE,
    @kotlinx.serialization.SerialName("spin") SPIN,
    @kotlinx.serialization.SerialName("slide") SLIDE,
    @kotlinx.serialization.SerialName("bounce") BOUNCE,
    @kotlinx.serialization.SerialName("tilt") TILT,
}

@Serializable
data class MadLibTemplate(val template: String, val slots: Map<String, List<String>>) {
    /** Slot names in the order they appear, e.g. "{adj}" -> "adj". */
    val slotNames: List<String> get() = SLOT.findAll(template).map { it.groupValues[1] }.toList()

    fun fill(values: Map<String, String>): String =
        SLOT.replace(template) { values[it.groupValues[1]] ?: it.value }

    companion object {
        val SLOT = Regex("\\{(\\w+)\\}")
    }
}

/** All packs, grouped by kind. */
class ContentPacks(packs: List<Pack>) {
    val stickers: List<StickerEntry> = packs.filter { it.kind == PackKind.STICKER }.flatMap { it.stickers }
    val madLibs: List<MadLibTemplate> = packs.filter { it.kind == PackKind.MADLIB }.flatMap { it.templates }
    private val text: Map<PackKind, List<TextEntry>> = packs.groupBy { it.kind }.mapValues { (_, p) -> p.flatMap { it.entries } }

    fun entries(kind: PackKind, spicyAllowed: Boolean): List<TextEntry> =
        text[kind].orEmpty().filter { spicyAllowed || !it.spicy }

    companion object {
        private val json = Json { ignoreUnknownKeys = false }

        fun parse(source: String): Pack = json.decodeFromString(Pack.serializer(), source)
    }
}

/**
 * Rules every pack must pass. Run in CI by ContentPackTest, so a bad entry can't be merged.
 * Returns human-readable problems; empty means the pack is fine.
 */
object PackValidator {
    private const val MAX_LENGTH = 140

    fun validate(pack: Pack, filter: SafetyFilter = SafetyFilter()): List<String> {
        val problems = mutableListOf<String>()
        fun checkText(where: String, text: String, spicy: Boolean) {
            if (text.isBlank()) problems += "$where: empty text"
            if (text.length > MAX_LENGTH) problems += "$where: longer than $MAX_LENGTH characters"
            val alwaysBlocked = filter.check(text, spicyAllowed = true).categories - SafetyCategory.TOO_LONG
            if (alwaysBlocked.isNotEmpty()) problems += "$where: blocked as $alwaysBlocked"
            if (!spicy && !filter.check(text, spicyAllowed = false).isAllowed) {
                problems += "$where: contains profanity but isn't tagged \"spicy\""
            }
        }

        pack.entries.forEachIndexed { i, e ->
            val where = "${pack.id}[$i] \"${e.text}\""
            checkText(where, e.text, e.spicy)
            if (pack.kind == PackKind.QUOTE && e.by.isNullOrBlank()) problems += "$where: quote needs \"by\""
            if (pack.kind == PackKind.EMOJI && e.meaning.isNullOrBlank()) problems += "$where: emoji riddle needs \"meaning\""
        }
        pack.stickers.forEachIndexed { i, s -> checkText("${pack.id}.sticker[$i]", s.caption, spicy = false) }
        pack.templates.forEachIndexed { i, t ->
            val where = "${pack.id}.template[$i]"
            val missing = t.slotNames.filter { t.slots[it].isNullOrEmpty() }
            if (missing.isNotEmpty()) problems += "$where: no words for slots $missing"
            checkText(where, t.template, spicy = false)
            t.slots.forEach { (slot, words) -> words.forEach { checkText("$where.$slot \"$it\"", it, spicy = false) } }
        }
        return problems
    }
}
