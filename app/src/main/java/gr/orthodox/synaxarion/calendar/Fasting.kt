package gr.orthodox.synaxarion.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the fast allows on a day (saint.gr categories, docs/DESIGN.md decisions 19–21). */
enum class FastingLevel {
    /** Ordinary day: no fast and no special label. */
    NONE,

    /** Strict fast (no oil). */
    STRICT,

    /** Oil and wine allowed. */
    OIL_WINE,

    /** Fish allowed (also oil and wine). */
    FISH,

    /** Everything except meat (Cheesefare week). */
    DAIRY,

    /** Fast-free: even Wednesday and Friday. */
    FAST_FREE,
}

/**
 * Fasting rules as published by saint.gr's fasting calendar (Νηστειοδρόμιο), which this app
 * follows where traditions differ. The rules plus [FEAST_RELAXATIONS] reproduce saint.gr's
 * calendar exactly for every day from 2010 to 2045 (see FastingTest).
 */
object Fasting {

    fun level(date: LocalDate): FastingLevel {
        val base = baseLevel(date)
        // Feasts can only make a fasting day lighter, never stricter.
        if (base != FastingLevel.STRICT && base != FastingLevel.OIL_WINE) return base
        // The lightest applicable level wins (STRICT < OIL_WINE < FISH in declaration order).
        return listOfNotNull(
            base,
            FEAST_RELAXATIONS[date.monthValue * 100 + date.dayOfMonth],
            MOVABLE_RELAXATIONS[paschaOffset(date)],
        ).maxBy { it.ordinal }
    }

    private fun baseLevel(date: LocalDate): FastingLevel {
        val offset = paschaOffset(date)
        val md = date.monthValue * 100 + date.dayOfMonth
        val wedOrFri = date.dayOfWeek == DayOfWeek.WEDNESDAY || date.dayOfWeek == DayOfWeek.FRIDAY
        val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

        return when {
            // Fast-free periods: Dodecaemeron, Theophany, Publican week, Bright Week, week after Pentecost.
            md >= 1225 || md <= 104 || md == 106 -> FastingLevel.FAST_FREE
            offset in -70..-63 -> FastingLevel.FAST_FREE
            offset in 1..7 -> FastingLevel.FAST_FREE
            offset in 50..56 -> FastingLevel.FAST_FREE
            // Cheesefare week.
            offset in -55..-49 -> FastingLevel.DAIRY
            // Holy Week, then Great Lent (oil and wine on weekends).
            offset in -6..-1 -> FastingLevel.STRICT
            offset in -48..-7 -> if (weekend) FastingLevel.OIL_WINE else FastingLevel.STRICT
            offset == 0 -> FastingLevel.NONE
            // Pentecostarion: Wednesday and Friday are kept with oil and wine.
            offset in 8..49 -> if (wedOrFri) FastingLevel.OIL_WINE else FastingLevel.NONE
            // Apostles' Fast, until June 28.
            offset >= 57 && md <= 628 -> if (wedOrFri) FastingLevel.STRICT else FastingLevel.FISH
            // Dormition Fast.
            md in 801..814 -> if (weekend) FastingLevel.OIL_WINE else FastingLevel.STRICT
            // Nativity Fast: fish until Dec 17, then stricter until the eve.
            md in 1115..1217 -> if (wedOrFri) FastingLevel.STRICT else FastingLevel.FISH
            md in 1218..1224 -> if (weekend) FastingLevel.OIL_WINE else FastingLevel.STRICT
            // Single fast days: Eve of Theophany, Beheading of the Forerunner, Exaltation of the Cross.
            md == 105 || md == 829 || md == 914 -> if (weekend) FastingLevel.OIL_WINE else FastingLevel.STRICT
            wedOrFri -> FastingLevel.STRICT
            else -> FastingLevel.NONE
        }
    }

    private fun paschaOffset(date: LocalDate): Int =
        ChronoUnit.DAYS.between(OrthodoxCalendarCalculator.pascha(date.year), date).toInt()

    /** Palm Sunday, Mid-Pentecost, Apodosis of Pascha. */
    private val MOVABLE_RELAXATIONS = mapOf(
        -7 to FastingLevel.FISH,
        24 to FastingLevel.FISH,
        38 to FastingLevel.FISH,
    )

    /**
     * Fixed feasts (month * 100 + day) that relax a fasting day, derived from saint.gr's
     * fasting calendar for 2010–2045.
     */
    private val FEAST_RELAXATIONS: Map<Int, FastingLevel> = buildMap {
        listOf(107, 202, 325, 624, 629, 806, 815, 908, 1114, 1121)
            .forEach { put(it, FastingLevel.FISH) }
        listOf(
            116, 117, 118, 120, 122, 125, 127, 130,
            208, 210, 211, 217, 224,
            309, 326,
            608, 611, 630,
            701, 702, 717, 720, 722, 725, 726, 727,
            831,
            901, 906, 909, 913, 920, 923, 926,
            1006, 1026, 1028,
            1101, 1108, 1112, 1113, 1116, 1125, 1130,
            1204, 1205, 1206, 1209, 1212, 1215, 1217,
        ).forEach { put(it, FastingLevel.OIL_WINE) }
    }
}
