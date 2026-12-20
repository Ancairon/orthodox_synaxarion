package gr.orthodox.synaxarion.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit

/**
 * Offline liturgical calendar for the New Calendar (Church of Greece).
 *
 * Fixed feasts use civil dates directly: the Revised Julian calendar matches the
 * Gregorian calendar until 2800. Pascha is still computed on the Julian calendar
 * and converted to a civil date, which adds 13 days between 1900 and 2099.
 */
object OrthodoxCalendarCalculator {

    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2099
    val MIN_DATE: LocalDate = LocalDate.of(MIN_YEAR, 1, 1)
    val MAX_DATE: LocalDate = LocalDate.of(MAX_YEAR, 12, 31)

    private const val JULIAN_TO_CIVIL_DAYS = 13L

    fun isSupported(date: LocalDate): Boolean = date.year in MIN_YEAR..MAX_YEAR

    /** Orthodox Pascha as a civil (Gregorian) date. Meeus, "Astronomical Algorithms", Julian Easter. */
    fun pascha(year: Int): LocalDate {
        require(year in MIN_YEAR..MAX_YEAR) { "Year $year outside supported range $MIN_YEAR..$MAX_YEAR" }
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        // month/day is a Julian date (always Mar 22 – Apr 25, so a valid date); shift it to the civil calendar.
        return LocalDate.of(year, month, day).plusDays(JULIAN_TO_CIVIL_DAYS)
    }

    /** Days from Pascha of the same civil year to [date] (negative before Pascha). */
    fun paschaOffset(date: LocalDate): Int =
        ChronoUnit.DAYS.between(pascha(date.year), date).toInt()

    /** The date a rule is commemorated in [year], or null when it does not occur that year. */
    fun dateInYear(rule: FeastRule, year: Int): LocalDate? = when (rule) {
        is FeastRule.Fixed -> fixedDate(year, rule.month, rule.day)

        is FeastRule.FixedWithTransfer -> {
            // Moves when the fixed date falls before its transfer day (decision 67): St George
            // (Pascha + 1) when on or before Pascha, St Mark (Pascha + 2) also on Bright Monday.
            val date = fixedDate(year, rule.month, rule.day)
            val transfer = pascha(year).plusDays(rule.moveToPaschaOffset.toLong())
            if (date != null && date.isBefore(transfer)) transfer else date
        }

        is FeastRule.Movable -> pascha(year).plusDays(rule.paschaOffset.toLong())

        is FeastRule.SundayInWindow -> {
            val start = fixedDate(year, rule.month, rule.day)
            start?.let {
                (0 until rule.withinDays)
                    .map { offset -> it.plusDays(offset.toLong()) }
                    .firstOrNull { day -> day.dayOfWeek == DayOfWeek.SUNDAY }
            }
        }
    }

    fun occursOn(rule: FeastRule, date: LocalDate): Boolean = dateInYear(rule, date.year) == date

    fun season(date: LocalDate): LiturgicalSeason {
        val offset = paschaOffset(date)
        val md = date.month to date.dayOfMonth
        return when {
            offset in -70..-49 -> LiturgicalSeason.TRIODION
            offset in -48..-7 -> LiturgicalSeason.GREAT_LENT
            offset in -6..-1 -> LiturgicalSeason.HOLY_WEEK
            offset in 0..6 -> LiturgicalSeason.BRIGHT_WEEK
            offset in 7..56 -> LiturgicalSeason.PENTECOSTARION
            // Apostles' Fast: Monday after All Saints until June 28; it may not exist in late-Pascha years.
            offset >= 57 && !date.isAfter(LocalDate.of(date.year, Month.JUNE, 28)) -> LiturgicalSeason.APOSTLES_FAST
            date.month == Month.AUGUST && date.dayOfMonth in 1..14 -> LiturgicalSeason.DORMITION_FAST
            isBetween(md, Month.NOVEMBER to 15, Month.DECEMBER to 24) -> LiturgicalSeason.NATIVITY_FAST
            isBetween(md, Month.DECEMBER to 25, Month.DECEMBER to 31) ||
                isBetween(md, Month.JANUARY to 1, Month.JANUARY to 4) -> LiturgicalSeason.DODECAEMERON
            else -> LiturgicalSeason.ORDINARY
        }
    }

    /** Feb 29 commemorations are read on Feb 28 in non-leap years. */
    private fun fixedDate(year: Int, month: Int, day: Int): LocalDate? {
        if (month == 2 && day == 29 && !java.time.Year.isLeap(year.toLong())) return LocalDate.of(year, 2, 28)
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private fun isBetween(md: Pair<Month, Int>, from: Pair<Month, Int>, to: Pair<Month, Int>): Boolean {
        val value = md.first.value * 100 + md.second
        return value in (from.first.value * 100 + from.second)..(to.first.value * 100 + to.second)
    }
}
