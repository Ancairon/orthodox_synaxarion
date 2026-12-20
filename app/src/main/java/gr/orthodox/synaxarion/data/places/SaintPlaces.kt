package gr.orthodox.synaxarion.data.places

import gr.orthodox.synaxarion.calendar.FeastRule
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Where one saint's life took place (docs/DESIGN.md, decisions 31–33). Title and date rule are
 * stored with the points so the map can show saints that are not in the local database.
 */
@Serializable
data class SaintPlaces(
    val id: String,
    val title: String,
    val month: Int? = null,
    val day: Int? = null,
    val paschaOffset: Int? = null,
    val sundayWithinDays: Int? = null,
    val beforePaschaMoveTo: Int? = null,
    /** In life order: start first, end last. */
    val points: List<PlacePoint> = emptyList(),
) {
    fun rule(): FeastRule? = FeastRule.from(month, day, paschaOffset, sundayWithinDays, beforePaschaMoveTo)
}

@Serializable
data class PlacePoint(
    val type: PointType,
    val name: String,
    val lat: Double,
    val lon: Double,
    val note: String? = null,
    /** Free text such as "304", "περ. 304" or "4ος αι." (decision 59); saints' dates are often vague. */
    val date: String? = null,
    /** Only for [PointType.END]. */
    val death: DeathManner? = null,
)

@Serializable
enum class PointType {
    @SerialName("start") START,
    @SerialName("visited") VISITED,
    @SerialName("end") END,
    /** Where the relics are or were kept after death; may follow the end point (decision 55). */
    @SerialName("relics") RELICS,
}

@Serializable
enum class DeathManner {
    @SerialName("peace") PEACE,
    @SerialName("martyrdom") MARTYRDOM,
    @SerialName("unknown") UNKNOWN,
}
