package app.appchod.age

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Period

/**
 * Appchod is for adults only. The date of birth is checked here and then discarded:
 * only the fact that the check passed, and the date it passed, are stored (see DATA_MAP.md).
 */
object AgeGate {
    const val MINIMUM_AGE = 18

    sealed interface Result {
        data object Adult : Result
        data object TooYoung : Result
        data object InvalidDate : Result
    }

    fun evaluate(year: Int?, month: Int?, day: Int?, today: LocalDate): Result {
        if (year == null || month == null || day == null) return Result.InvalidDate
        val dob = try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            return Result.InvalidDate
        }
        if (dob.isAfter(today) || year < today.year - 120) return Result.InvalidDate
        return if (Period.between(dob, today).years >= MINIMUM_AGE) Result.Adult else Result.TooYoung
    }
}
