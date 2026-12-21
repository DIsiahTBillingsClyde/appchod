package app.appchod.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpicyConsentTest {
    @Test fun `spicy needs both people`() {
        assertFalse(SpicyConsent(mine = true, theirs = false).active)
        assertFalse(SpicyConsent(mine = false, theirs = true).active)
        assertTrue(SpicyConsent(mine = true, theirs = true).active)
    }

    @Test fun `status explains who is missing`() {
        assertEquals(SpicyStatus.WAITING_FOR_THEM, SpicyConsent(mine = true).status)
        assertEquals(SpicyStatus.THEY_WANT_IT, SpicyConsent(theirs = true).status)
        assertEquals(SpicyStatus.OFF, SpicyConsent().status)
        assertEquals(SpicyStatus.ON, SpicyConsent(true, true).status)
    }
}
