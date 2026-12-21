package app.appchod.age

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AgeGateTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun `exactly 18 today is an adult`() =
        assertEquals(AgeGate.Result.Adult, AgeGate.evaluate(2008, 12, 21, today))

    @Test fun `one day short of 18 is too young`() =
        assertEquals(AgeGate.Result.TooYoung, AgeGate.evaluate(2008, 12, 22, today))

    @Test fun `impossible dates are rejected`() {
        assertEquals(AgeGate.Result.InvalidDate, AgeGate.evaluate(2001, 2, 30, today))
        assertEquals(AgeGate.Result.InvalidDate, AgeGate.evaluate(2030, 1, 1, today))
        assertEquals(AgeGate.Result.InvalidDate, AgeGate.evaluate(1800, 1, 1, today))
        assertEquals(AgeGate.Result.InvalidDate, AgeGate.evaluate(null, 1, 1, today))
    }

    @Test fun `leap day birthdays work`() =
        assertEquals(AgeGate.Result.Adult, AgeGate.evaluate(2004, 2, 29, today))
}
