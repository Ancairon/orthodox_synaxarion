package gr.orthodox.synaxarion.calendar

/**
 * When a synaxarion entry is commemorated. Built from the flat rule fields stored
 * in the database / JSON (see docs/DESIGN.md, "Data format").
 */
sealed interface FeastRule {

    /** Same civil date every year (New Calendar). */
    data class Fixed(val month: Int, val day: Int) : FeastRule

    /** Fixed date that moves to `Pascha + moveToPaschaOffset` when it falls on or before Pascha (e.g. St. George). */
    data class FixedWithTransfer(val month: Int, val day: Int, val moveToPaschaOffset: Int) : FeastRule

    /** Days relative to Pascha (-48 Clean Monday, 0 Pascha, +49 Pentecost, ...). */
    data class Movable(val paschaOffset: Int) : FeastRule

    /** The Sunday falling within `[month/day, month/day + withinDays - 1]` (e.g. Forefathers: Dec 11, 7 days). */
    data class SundayInWindow(val month: Int, val day: Int, val withinDays: Int) : FeastRule

    companion object {
        /** Maps the flat storage fields to a rule. Returns null when the fields describe no valid rule. */
        fun from(
            month: Int?,
            day: Int?,
            paschaOffset: Int?,
            sundayWithinDays: Int?,
            beforePaschaMoveTo: Int?,
        ): FeastRule? = when {
            paschaOffset != null -> Movable(paschaOffset)
            month == null || day == null -> null
            sundayWithinDays != null -> SundayInWindow(month, day, sundayWithinDays)
            beforePaschaMoveTo != null -> FixedWithTransfer(month, day, beforePaschaMoveTo)
            else -> Fixed(month, day)
        }
    }
}
