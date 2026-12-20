package gr.orthodox.synaxarion

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import gr.orthodox.synaxarion.data.GreekNormalizer
import gr.orthodox.synaxarion.data.db.AppDatabase
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.model.SynaxarionEntryJson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseAndSyncTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: SynaxarionDao

    private fun entry(id: String, title: String, rev: Int = 1, body: String = "") =
        SynaxarionEntryJson(id = id, rev = rev, month = 12, day = 6, title = title, body = body).toEntity()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.synaxarionDao()
    }

    @After
    fun tearDown() {
        db.close()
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
}
