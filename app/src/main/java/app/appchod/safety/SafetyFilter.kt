package app.appchod.safety

/**
 * On-device text safety filter.
 *
 * Every piece of text the app can send that isn't fixed, reviewed pack content (AI remixes,
 * filled-in mad libs) passes through [check] before the Send button is enabled. Content packs are
 * also checked by `ContentPackTest` in CI.
 *
 * It is deliberately simple and conservative: whole-word matching after normalising case,
 * common character substitutions ("sh1t", "f@g") and stretched letters ("fuuuck").
 * The word lists are a starting point; extend them through reviewed pull requests.
 */
class SafetyFilter(private val lists: SafetyLists = SafetyLists.DEFAULT) {

    fun check(text: String, spicyAllowed: Boolean, maxWords: Int = DEFAULT_MAX_WORDS): SafetyVerdict {
        val found = mutableSetOf<SafetyCategory>()
        val tokens = tokenize(text)

        if (tokens.size > maxWords) found += SafetyCategory.TOO_LONG

        for (token in tokens) {
            if (matchesAny(token, lists.hate, lists.hateStems)) found += SafetyCategory.HATE
            if (!spicyAllowed && matchesAny(token, lists.profanity, lists.profanityStems)) {
                found += SafetyCategory.PROFANITY
            }
        }

        val joined = tokens.joinToString(" ", prefix = " ", postfix = " ")
        if (lists.threatPhrases.any { joined.contains(" $it ") }) found += SafetyCategory.THREAT

        return SafetyVerdict(found)
    }

    private fun matchesAny(token: String, words: Set<String>, stems: Set<String>): Boolean {
        val collapsed = collapseRepeats(token)
        if (token in words || collapsed in words) return true
        // Stretched spellings ("biiitch"). Only for words of 4+ letters once collapsed, so that
        // "ass" doesn't turn into "as" and block ordinary sentences.
        if (collapsed.length >= 4 && words.any { val w = collapseRepeats(it); w.length >= 4 && w == collapsed }) return true
        return stems.any { token.startsWith(it) || collapsed.startsWith(collapseRepeats(it)) }
    }

    companion object {
        const val DEFAULT_MAX_WORDS = 40

        private val SUBSTITUTIONS = mapOf(
            '0' to 'o', '1' to 'i', '!' to 'i', '3' to 'e', '4' to 'a', '@' to 'a',
            '5' to 's', '$' to 's', '7' to 't', '+' to 't', '8' to 'b',
        )

        /** Lowercase, undo common substitutions, then split into words of letters only. */
        fun tokenize(text: String): List<String> {
            val normalised = buildString(text.length) {
                for (c in text.lowercase()) append(SUBSTITUTIONS[c] ?: c)
            }
            return normalised
                .split(Regex("[^\\p{L}'’]+"))
                .map { it.replace("'", "").replace("’", "") }
                .filter { it.isNotEmpty() }
        }

        /** "fuuuuck" -> "fuck", "assss" -> "as". Compared on both sides, so short words still match. */
        fun collapseRepeats(word: String): String = buildString(word.length) {
            for (c in word) if (isEmpty() || last() != c) append(c)
        }
    }
}

enum class SafetyCategory { HATE, THREAT, PROFANITY, TOO_LONG }

data class SafetyVerdict(val categories: Set<SafetyCategory>) {
    val isAllowed: Boolean get() = categories.isEmpty()
}

/**
 * Word lists. Hate and threat entries are always blocked. Profanity is blocked unless the chat is
 * in spicy mode. Stems match any word that starts with them ("fuck" matches "fucking").
 */
data class SafetyLists(
    val hate: Set<String>,
    val hateStems: Set<String>,
    val profanity: Set<String>,
    val profanityStems: Set<String>,
    val threatPhrases: Set<String>,
) {
    companion object {
        val DEFAULT = SafetyLists(
            hate = setOf(
                // Racial and ethnic slurs
                "nigger", "niggers", "nigga", "niggas", "chink", "chinks", "gook", "gooks", "spic", "spics",
                "kike", "kikes", "wetback", "wetbacks", "paki", "pakis", "raghead", "ragheads",
                "towelhead", "towelheads", "beaner", "beaners", "coon", "coons", "gyppo", "golliwog",
                // Anti-LGBTQ+ slurs
                "fag", "fags", "faggot", "faggots", "dyke", "dykes", "tranny", "trannies", "shemale",
                // Disability slurs
                "retard", "retards", "retarded", "spaz", "spastic",
                // Caste and religious slurs (South Asia)
                "chamar", "bhangi", "katua", "katwa", "mulla", "jihadi",
            ),
            hateStems = setOf("nigger", "faggot"),
            profanity = setOf(
                "ass", "arse", "asshole", "arsehole", "dumbass", "jackass", "bastard", "bastards",
                "bitch", "bitches", "bollocks", "cock", "cocks", "dick", "dicks", "dickhead", "prick",
                "pricks", "piss", "pissed", "twat", "twats", "wanker", "wankers", "bullshit", "crap",
                // Hindi and Hinglish
                "chutiya", "chutiye", "chutiyapa", "madarchod", "behenchod", "bhenchod", "bhosdike",
                "bhosdi", "gaandu", "gaand", "lund", "lauda", "lavda", "randi", "harami", "kamina", "kutta",
                "kutti", "saala", "saali",
            ),
            profanityStems = setOf("fuck", "shit", "cunt", "motherfuck", "wank", "bullshit", "dickhead"),
            threatPhrases = setOf(
                "kill yourself", "kys", "kill urself", "go die", "hope you die", "i hope you die",
                "neck yourself", "i will kill you", "ill kill you", "im going to kill you",
                "im gonna kill you", "i know where you live", "you should die", "drink bleach",
            ),
        )
    }
}
