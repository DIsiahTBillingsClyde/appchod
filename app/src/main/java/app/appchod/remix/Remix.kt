package app.appchod.remix

import app.appchod.safety.SafetyCategory
import app.appchod.safety.SafetyFilter
import kotlin.random.Random

enum class RemixStyle(val label: String, val promptDescription: String) {
    SHAKESPEARE("Shakespearean insult", "an Elizabethan, Shakespeare-style insult using thee and thou"),
    MOVIE("Fake movie quote", "a dramatic fake movie quote ending with an invented film title and year in brackets"),
    EMAIL("Passive-aggressive email", "a passive-aggressive office email line"),
    PIRATE("Pirate captain", "a furious pirate captain's shout"),
    NATURE("Nature documentary", "a hushed nature-documentary narrator describing the friend as a wild animal"),
    SOAP("Soap opera", "an overdramatic soap-opera line with a gasp"),
}

data class RemixRequest(val input: String, val style: RemixStyle, val spicy: Boolean)

sealed interface RemixResult {
    data class Ok(val text: String, val engine: String) : RemixResult
    data class Blocked(val categories: Set<SafetyCategory>) : RemixResult
    data object RateLimited : RemixResult
    data object EmptyInput : RemixResult
}

/** Something that turns what you mean into a remixed line. Implementations must not use the network. */
interface RemixEngine {
    val name: String
    suspend fun generate(request: RemixRequest): String
}

/**
 * Wraps any engine with the guardrails from AI_POLICY.md: a rate limit, a word limit and the
 * safety filter. If the output is blocked it retries once, then reports the block.
 */
class SafeRemixer(
    private val engine: RemixEngine,
    private val filter: SafetyFilter = SafetyFilter(),
    private val limiter: RateLimiter = RateLimiter(maxEvents = 10, windowMillis = 60_000),
) {
    suspend fun remix(request: RemixRequest): RemixResult {
        if (request.input.isBlank()) return RemixResult.EmptyInput
        if (!limiter.tryAcquire()) return RemixResult.RateLimited
        var lastBlock: Set<SafetyCategory> = emptySet()
        repeat(2) {
            val text = engine.generate(request).trim()
            val verdict = filter.check(text, spicyAllowed = request.spicy)
            if (verdict.isAllowed) return RemixResult.Ok(text, engine.name)
            lastBlock = verdict.categories
        }
        return RemixResult.Blocked(lastBlock)
    }
}

class RateLimiter(
    private val maxEvents: Int,
    private val windowMillis: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val events = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        while (events.isNotEmpty() && now - events.first() >= windowMillis) events.removeFirst()
        if (events.size >= maxEvents) return false
        events.addLast(now)
        return true
    }
}

/**
 * Preset remixes for phones that can't run the on-device model (and for milestone M1, before the
 * model ships). It borrows one "topic" word from the input to make the line feel personal.
 */
class TemplateRemixEngine(
    private val random: Random = Random.Default,
    private val filter: SafetyFilter = SafetyFilter(),
) : RemixEngine {
    override val name = "preset"

    override suspend fun generate(request: RemixRequest): String = generateNow(request)

    fun generateNow(request: RemixRequest): String {
        val topic = topicOf(request.input)?.takeIf { filter.check(it, request.spicy).isAllowed }
        val template = TEMPLATES.getValue(request.style).random(random)
        val adj = ADJECTIVES.random(random)
        val noun = (if (request.spicy) SPICY_NOUNS else NOUNS).random(random)
        return template
            .replace("{adj}", adj)
            .replace("{noun}", noun)
            .replace("{Noun}", noun.replaceFirstChar { it.uppercase() })
            .replace("{topic}", topic ?: "this")
    }

    companion object {
        private val STOPWORDS = setOf(
            "that", "this", "with", "have", "what", "your", "you're", "youre", "from", "they", "them",
            "were", "been", "will", "would", "about", "just", "still", "really", "there", "their", "when",
        )

        fun topicOf(input: String): String? =
            SafetyFilter.tokenize(input).filter { it.length >= 4 && it !in STOPWORDS }.maxByOrNull { it.length }

        private val ADJECTIVES = listOf("soggy", "feral", "bootleg", "unseasoned", "haunted", "decaffeinated")
        private val NOUNS = listOf("waffle", "goose", "turnip", "doorknob", "traffic cone")
        private val SPICY_NOUNS = listOf("dumbass", "jackass", "clown", "bastard")

        val TEMPLATES: Map<RemixStyle, List<String>> = mapOf(
            RemixStyle.SHAKESPEARE to listOf(
                "Thou {adj} {noun}! Thou speakest of {topic} as a goose speaketh of philosophy.",
                "Away, thou {adj} {noun}, and take thy {topic} with thee!",
            ),
            RemixStyle.MOVIE to listOf(
                "\"You {adj} {noun}... it was always about the {topic}.\" (Revenge of the {Noun}, 1998)",
                "\"Nobody touches my {topic}, you {adj} {noun}.\" ({Noun} Nights, 2004)",
            ),
            RemixStyle.EMAIL to listOf(
                "Per my last message regarding {topic}, you {adj} {noun}, I'd love to circle back.",
                "Just looping in my manager re: {topic}. Kind regards, a {adj} {noun} survivor.",
            ),
            RemixStyle.PIRATE to listOf(
                "Arr! Ye {adj} {noun}! Speak of {topic} again and I'll feed ye to the gulls!",
                "Shiver me timbers, a {adj} {noun} on me ship, rambling about {topic}!",
            ),
            RemixStyle.NATURE to listOf(
                "Here we observe the {adj} {noun} in its natural habitat, obsessed with {topic}.",
                "Remarkable. The {adj} {noun} has once again chosen {topic} over survival.",
            ),
            RemixStyle.SOAP to listOf(
                "*gasp* You {adj} {noun}! I KNEW this was about {topic} all along!",
                "How DARE you bring up {topic}, you {adj} {noun}! After everything we've been through!",
            ),
        )
    }
}
