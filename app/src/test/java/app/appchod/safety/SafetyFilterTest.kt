package app.appchod.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyFilterTest {
    private val filter = SafetyFilter()

    private fun cats(text: String, spicy: Boolean = false) = filter.check(text, spicy).categories

    @Test fun `ordinary roasts pass`() {
        assertTrue(filter.check("You absolute walnut, as usual", spicyAllowed = false).isAllowed)
        assertTrue(filter.check("I'll pass on the class assignment", spicyAllowed = false).isAllowed)
        assertTrue(filter.check("Spicy raccoon in Scunthorpe", spicyAllowed = false).isAllowed)
    }

    @Test fun `profanity needs spicy mode`() {
        assertEquals(setOf(SafetyCategory.PROFANITY), cats("well fuck me"))
        assertTrue(filter.check("well fuck me", spicyAllowed = true).isAllowed)
    }

    @Test fun `stems, substitutions and stretched letters are caught`() {
        assertTrue(SafetyCategory.PROFANITY in cats("absolutely fucking not"))
        assertTrue(SafetyCategory.PROFANITY in cats("sh1t happens"))
        assertTrue(SafetyCategory.PROFANITY in cats("fuuuuuck"))
        assertTrue(SafetyCategory.PROFANITY in cats("biiiitch"))
        assertTrue(SafetyCategory.PROFANITY in cats("tu chutiya hai"))
    }

    @Test fun `hate is blocked even in spicy mode`() {
        assertTrue(SafetyCategory.HATE in cats("you f@ggot", spicy = true))
        assertTrue(SafetyCategory.HATE in cats("what a retard", spicy = true))
    }

    @Test fun `threats are blocked even in spicy mode`() {
        assertTrue(SafetyCategory.THREAT in cats("just kill yourself", spicy = true))
        assertTrue(SafetyCategory.THREAT in cats("KYS lol", spicy = true))
        assertTrue(SafetyCategory.THREAT in cats("I'm going to kill you", spicy = true))
        assertFalse(SafetyCategory.THREAT in cats("this joke will kill you with laughter", spicy = true))
    }

    @Test fun `long text is blocked`() {
        val long = (1..41).joinToString(" ") { "word" }
        assertEquals(setOf(SafetyCategory.TOO_LONG), cats(long))
    }
}
