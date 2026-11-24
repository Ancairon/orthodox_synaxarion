package gr.orthodox.synaxarion.data.model

import gr.orthodox.synaxarion.data.GreekNormalizer
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Shared parser: unknown fields are ignored so newer data files stay readable by older app versions. */
val SynaxarionJsonFormat = Json { ignoreUnknownKeys = true }

/** A seed file or a remote batch file. */
@Serializable
data class SynaxarionBatch(val entries: List<SynaxarionEntryJson>)

/** One entry as published in data files. Rule fields are described in docs/DESIGN.md. */
@Serializable
data class SynaxarionEntryJson(
    val id: String,
    val rev: Int = 1,
    val month: Int? = null,
    val day: Int? = null,
    val paschaOffset: Int? = null,
    val sundayWithinDays: Int? = null,
    val beforePaschaMoveTo: Int? = null,
    val title: String,
    val summary: String = "",
    val body: String = "",
    val rank: Int = 5,
    val source: String? = null,
    /** Absolute URL of the saint's icon; downloaded and stored by IconStore during sync. */
    val icon: String? = null,
) {
    fun toEntity() = SynaxarionEntity(
        entryId = id,
        revision = rev,
        month = month,
        day = day,
        paschaOffset = paschaOffset,
        sundayWithinDays = sundayWithinDays,
        beforePaschaMoveTo = beforePaschaMoveTo,
        title = title,
        summary = summary,
        body = body,
        rank = rank,
        source = source,
        searchTitle = GreekNormalizer.normalize(title),
        searchText = GreekNormalizer.normalize("$summary\n$body"),
        iconUrl = icon,
    )
}

@Serializable
data class SyncManifest(
    val latestBatch: Int,
    val batches: List<BatchRef>,
)

@Serializable
data class BatchRef(
    val version: Int,
    /** Relative to the manifest URL. */
    val path: String,
)
