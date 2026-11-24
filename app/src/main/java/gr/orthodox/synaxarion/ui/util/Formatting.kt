package gr.orthodox.synaxarion.ui.util

import androidx.annotation.StringRes
import gr.orthodox.synaxarion.APP_LOCALE
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.calendar.FastingLevel
import gr.orthodox.synaxarion.calendar.LiturgicalSeason
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "Τρίτη, 24 Νοεμβρίου 2026" (the genitive month form comes from CLDR). */
fun formatLongDate(date: LocalDate, locale: Locale = APP_LOCALE): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale))
        .replaceFirstChar { it.titlecase(locale) }

/** "24 Νοε" — compact date badge. */
fun formatShortDate(date: LocalDate, locale: Locale = APP_LOCALE): String =
    date.format(DateTimeFormatter.ofPattern("d MMM", locale)).trimEnd('.')

/** Material 3 DatePicker works in UTC milliseconds. */
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun utcMillisToLocalDate(millis: Long): LocalDate =
    java.time.Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@StringRes
fun LiturgicalSeason.labelRes(): Int = when (this) {
    LiturgicalSeason.TRIODION -> R.string.season_triodion
    LiturgicalSeason.GREAT_LENT -> R.string.season_great_lent
    LiturgicalSeason.HOLY_WEEK -> R.string.season_holy_week
    LiturgicalSeason.BRIGHT_WEEK -> R.string.season_bright_week
    LiturgicalSeason.PENTECOSTARION -> R.string.season_pentecostarion
    LiturgicalSeason.APOSTLES_FAST -> R.string.season_apostles_fast
    LiturgicalSeason.DORMITION_FAST -> R.string.season_dormition_fast
    LiturgicalSeason.NATIVITY_FAST -> R.string.season_nativity_fast
    LiturgicalSeason.DODECAEMERON -> R.string.season_dodecaemeron
    LiturgicalSeason.ORDINARY -> R.string.season_ordinary
}

/** Label for a fasting level; ordinary days have none. */
@StringRes
fun FastingLevel.labelRes(): Int? = when (this) {
    FastingLevel.NONE -> null
    FastingLevel.STRICT -> R.string.fasting_strict
    FastingLevel.OIL_WINE -> R.string.fasting_oil_wine
    FastingLevel.FISH -> R.string.fasting_fish
    FastingLevel.DAIRY -> R.string.fasting_dairy
    FastingLevel.FAST_FREE -> R.string.fasting_fast_free
}
