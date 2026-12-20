package gr.orthodox.synaxarion.data.places

import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import java.time.LocalDate

/** Saints with at least one point; the others have nothing to draw. */
fun Collection<SaintPlaces>.withPoints(): List<SaintPlaces> = filter { it.points.isNotEmpty() }

/** Saints commemorated on [date]. */
fun Collection<SaintPlaces>.onDate(date: LocalDate): List<SaintPlaces> =
    withPoints().filter { saint -> saint.rule()?.let { OrthodoxCalendarCalculator.occursOn(it, date) } == true }

/** Saints commemorated at least once within [start]..[end] (inclusive). */
fun Collection<SaintPlaces>.inRange(start: LocalDate, end: LocalDate): List<SaintPlaces> {
    val (from, to) = if (start <= end) start to end else end to start
    return withPoints().filter { saint ->
        val rule = saint.rule() ?: return@filter false
        (from.year..to.year).any { year ->
            OrthodoxCalendarCalculator.dateInYear(rule, year)?.let { it in from..to } == true
        }
    }
}

/** A place several saints share, such as Κωνσταντινούπολη (decision 71). */
data class SharedPlace(val name: String, val lat: Double, val lon: Double, val saints: List<SaintPlaces>)

/** Saints needed for a place to count as shared. */
const val SHARED_PLACE_MIN_SAINTS = 3

/** Points with the same name within this distance are the same place. */
private const val SHARED_PLACE_RADIUS_KM = 25.0

/**
 * Places used by at least [SHARED_PLACE_MIN_SAINTS] saints: points with the same name (case and
 * spacing ignored) within ~25 km are one place (one city can be geocoded several km apart), placed at
 * its first point.
 */
fun Collection<SaintPlaces>.sharedPlaces(): List<SharedPlace> {
    class Cluster(val name: String, val lat: Double, val lon: Double) {
        val saints = LinkedHashMap<String, SaintPlaces>()
    }
    val byName = mutableMapOf<String, MutableList<Cluster>>()
    for (saint in this) {
        for (point in saint.points) {
            val key = point.name.trim().replace(Regex("\\s+"), " ").lowercase()
            if (key.isEmpty()) continue
            val clusters = byName.getOrPut(key) { mutableListOf() }
            val cluster = clusters.firstOrNull { distanceKm(it.lat, it.lon, point.lat, point.lon) <= SHARED_PLACE_RADIUS_KM }
                ?: Cluster(point.name.trim(), point.lat, point.lon).also(clusters::add)
            cluster.saints[saint.id] = saint
        }
    }
    return byName.values.flatten()
        .filter { it.saints.size >= SHARED_PLACE_MIN_SAINTS }
        .map { SharedPlace(it.name, it.lat, it.lon, it.saints.values.toList()) }
}

/** Great-circle distance (haversine). */
private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = Math.sin(dLat / 2).let { it * it } +
        Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2).let { it * it }
    return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}
