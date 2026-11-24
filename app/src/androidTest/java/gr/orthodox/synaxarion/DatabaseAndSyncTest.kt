package gr.orthodox.synaxarion

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import gr.orthodox.synaxarion.data.GreekNormalizer
import gr.orthodox.synaxarion.data.db.AppDatabase
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.model.SynaxarionEntryJson
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.sync.SyncOutcome
import gr.orthodox.synaxarion.data.sync.SyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DatabaseAndSyncTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: SynaxarionDao
    private lateinit var settings: SettingsRepository
    private lateinit var server: MockWebServer
    private val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun entry(id: String, title: String, rev: Int = 1, body: String = "") =
        SynaxarionEntryJson(id = id, rev = rev, month = 12, day = 6, title = title, body = body).toEntity()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.synaxarionDao()
        val dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) {
            context.preferencesDataStoreFile("test-${UUID.randomUUID()}")
        }
        settings = SettingsRepository(dataStore)
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        db.close()
        server.close()
        dataStoreScope.cancel()
    }

    @Test
    fun mergeAppendsAndOnlyHigherRevisionsReplace() = runBlocking {
        assertEquals(2, dao.merge(listOf(entry("a", "Πρώτο"), entry("b", "Δεύτερο"))).inserted)

        // Same revision: ignored. Higher revision: replaces. Lower: ignored.
        val result = dao.merge(listOf(entry("a", "Αλλαγή"), entry("b", "Διόρθωση", rev = 2)))
        assertEquals(0, result.inserted)
        assertEquals(1, result.updated)
        dao.merge(listOf(entry("b", "Παλιό", rev = 1)))

        assertEquals("Πρώτο", dao.observeByEntryId("a").first()!!.title)
        assertEquals("Διόρθωση", dao.observeByEntryId("b").first()!!.title)
        assertEquals(2, dao.observeCount().first())
    }

    @Test
    fun ftsSearchIsAccentInsensitiveAndFollowsUpdates() = runBlocking {
        dao.merge(listOf(entry("n", "Άγιος Νικόλαος", body = "Ο Θαυματουργός των Μύρων")))

        assertEquals(1, dao.search(GreekNormalizer.toFtsQuery("αγιος νικολαος")!!).size)
        assertEquals(1, dao.search(GreekNormalizer.toFtsQuery("ΘΑΥΜΑΤ")!!).size)
        assertEquals(0, dao.search(GreekNormalizer.toFtsQuery("Σπυρίδων")!!).size)

        // The external-content FTS index must follow a revision update.
        dao.merge(listOf(entry("n", "Άγιος Σπυρίδων", rev = 2)))
        assertEquals(1, dao.search(GreekNormalizer.toFtsQuery("σπυριδων")!!).size)
        assertEquals(0, dao.search(GreekNormalizer.toFtsQuery("νικολαος")!!).size)
    }

    @Test
    fun syncDownloadsOnlyNewBatches() = runBlocking {
        val manifest = """{"latestBatch":2,"batches":[{"version":1,"path":"b/1.json"},{"version":2,"path":"b/2.json"}]}"""
        val batch1 = """{"entries":[{"id":"x","month":1,"day":1,"title":"Χ"}]}"""
        val batch2 = """{"entries":[{"id":"y","paschaOffset":0,"title":"Ψ"},{"id":"x","rev":2,"month":1,"day":1,"title":"Χ2"}]}"""
        server.enqueue(MockResponse(body = manifest))
        server.enqueue(MockResponse(body = batch1))
        server.enqueue(MockResponse(body = batch2))

        val sync = SyncRepository(OkHttpClient(), dao, settings)
        val url = server.url("/data/manifest.json").toString()

        val first = sync.sync(url)
        assertTrue(first is SyncOutcome.Updated)
        assertEquals(2, (first as SyncOutcome.Updated).batchesApplied)
        assertEquals("/data/manifest.json", server.takeRequest().url.encodedPath)
        assertEquals("/data/b/1.json", server.takeRequest().url.encodedPath)
        assertEquals("/data/b/2.json", server.takeRequest().url.encodedPath)
        assertEquals(2, settings.currentSyncState().lastSyncedBatchVersion)
        assertEquals("Χ2", dao.observeByEntryId("x").first()!!.title)

        // Second run: only the manifest is fetched.
        server.enqueue(MockResponse(body = manifest))
        assertEquals(SyncOutcome.UpToDate, sync.sync(url))
        assertEquals(4, server.requestCount)
    }
}
