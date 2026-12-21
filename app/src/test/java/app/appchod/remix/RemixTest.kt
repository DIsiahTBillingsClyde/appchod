package app.appchod.remix

import app.appchod.safety.SafetyCategory
import app.appchod.safety.SafetyFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RemixTest {
    private val filter = SafetyFilter()

    @Test fun `every preset style produces safe text without spicy`() {
        val engine = TemplateRemixEngine(Random(42), filter)
        RemixStyle.entries.forEach { style ->
            repeat(20) {
                val out = engine.generateNow(RemixRequest("you still owe me for pizza", style, spicy = false))
                assertTrue("$style: $out", filter.check(out, spicyAllowed = false).isAllowed)
            }
        }
    }

    @Test fun `the topic word comes from the input`() {
        assertEquals("pizza", TemplateRemixEngine.topicOf("you still owe me for pizza"))
        assertEquals(null, TemplateRemixEngine.topicOf("ok"))
    }

    @Test fun `profane input words are not copied into a non-spicy remix`() {
        val engine = TemplateRemixEngine(Random(1), filter)
        repeat(20) {
            val out = engine.generateNow(RemixRequest("you motherfucker", RemixStyle.PIRATE, spicy = false))
            assertTrue(out, filter.check(out, spicyAllowed = false).isAllowed)
        }
    }

    @Test fun `blocked engine output never reaches the user`() = runBlocking {
        val evil = object : RemixEngine {
            override val name = "evil"
            override suspend fun generate(request: RemixRequest) = "go kill yourself"
        }
        val result = SafeRemixer(evil, filter).remix(RemixRequest("hi", RemixStyle.SOAP, spicy = true))
        assertEquals(RemixResult.Blocked(setOf(SafetyCategory.THREAT)), result)
    }

    @Test fun `empty input is rejected`() = runBlocking {
        assertEquals(RemixResult.EmptyInput, SafeRemixer(TemplateRemixEngine()).remix(RemixRequest("  ", RemixStyle.SOAP, false)))
    }

    @Test fun `rate limiter allows ten a minute`() {
        var now = 0L
        val limiter = RateLimiter(10, 60_000) { now }
        repeat(10) { assertTrue(limiter.tryAcquire()) }
        assertEquals(false, limiter.tryAcquire())
        now = 60_000
        assertTrue(limiter.tryAcquire())
    }
}
