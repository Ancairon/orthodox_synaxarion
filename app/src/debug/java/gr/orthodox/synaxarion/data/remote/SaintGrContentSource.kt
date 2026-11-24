package gr.orthodox.synaxarion.data.remote

import android.content.Context
import androidx.core.content.edit
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.model.SynaxarionEntryJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug builds: fetches saint.gr on demand and caches it in the local database (decisions 24–28).
 * One request at a time, and nothing is fetched twice.
 */
@Singleton
class SaintGrContentSource @Inject constructor(
    @ApplicationContext context: Context,
    private val httpClient: OkHttpClient,
    private val dao: SynaxarionDao,
    private val iconStore: IconStore,
) : RemoteContentSource {

    /** Which days have been fetched; kept outside the database so the schema stays release-only. */
    private val fetchedDays = context.getSharedPreferences("saint_gr_days", Context.MODE_PRIVATE)

    /** Parser version each entry's text was fetched with (see SaintGrParser.VERSION). */
    private val fetchedTexts = context.getSharedPreferences("saint_gr_texts", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override val usesSampleData = false

    /** saint.gr's day pages always describe the current year (decision 28). */
    override fun covers(date: LocalDate) = date.year == LocalDate.now().year

    override suspend fun ensureDay(date: LocalDate) {
        if (!covers(date)) return
        val key = date.toString()
        mutex.withLock {
            if (fetchedDays.getBoolean(key, false)) return
            val saints = SaintGrParser.parseDay(fetch("$BASE/%02d/%02d/index.aspx".format(date.monthValue, date.dayOfMonth)))
            if (saints.isEmpty()) throw IOException("No saints found for $date")
            // Assumed fixed on this date until the saint's own page says it is Pascha-based.
            dao.merge(
                saints.mapIndexed { index, saint ->
                    SynaxarionEntryJson(
                        id = ID_PREFIX + saint.id,
                        month = date.monthValue,
                        day = date.dayOfMonth,
                        title = saint.name,
                        rank = index,
                        source = SOURCE,
                        icon = saint.iconUrl,
                    ).toEntity()
                },
            )
            fetchedDays.edit { putBoolean(key, true) }
        }
        iconStore.sync()
    }

    override suspend fun ensureEntryText(entryId: String) {
        if (!entryId.startsWith(ID_PREFIX)) return
        mutex.withLock {
            val entry = dao.getByEntryId(entryId) ?: return
            if (entry.body.isNotBlank() && fetchedTexts.getInt(entryId, 1) >= SaintGrParser.VERSION) return
            val page = SaintGrParser.parseSaint(fetch("$BASE/${entryId.removePrefix(ID_PREFIX)}/saint.aspx"))
            val movable = page.paschaOffset != null
            dao.merge(
                listOf(
                    SynaxarionEntryJson(
                        id = entryId,
                        rev = entry.revision + 1,
                        month = if (movable) null else entry.month,
                        day = if (movable) null else entry.day,
                        paschaOffset = page.paschaOffset,
                        title = entry.title,
                        summary = page.summary,
                        body = page.body,
                        rank = entry.rank,
                        source = entry.source,
                        icon = entry.iconUrl,
                    ).toEntity(),
                ),
            )
            fetchedTexts.edit { putInt(entryId, SaintGrParser.VERSION) }
        }
    }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            response.body.string()
        }
    }

    private companion object {
        const val BASE = "https://www.saint.gr"
        const val ID_PREFIX = "saintgr-"
        const val SOURCE = "saint.gr"
        const val USER_AGENT = "OrthodoxSynaxarion-debug/1.0"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RemoteContentModule {
    @Binds
    abstract fun bindRemoteContentSource(source: SaintGrContentSource): RemoteContentSource
}
