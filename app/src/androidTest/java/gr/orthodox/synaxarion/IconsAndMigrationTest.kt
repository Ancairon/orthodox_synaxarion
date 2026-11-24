package gr.orthodox.synaxarion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import gr.orthodox.synaxarion.data.db.AppDatabase
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.model.SynaxarionEntryJson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class IconsAndMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val migrationHelper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private val server = MockWebServer().apply { start() }

    @After
    fun tearDown() {
        server.close()
        File(context.filesDir, "icons").deleteRecursively()
    }

    @Test
    fun migrationFrom1To2KeepsRowsAndAddsEmptyIconUrl() {
        migrationHelper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                """INSERT INTO synaxaria (entryId, revision, month, day, title, summary, body, rank, source, searchTitle, searchText)
                   VALUES ('a', 1, 12, 6, 'Άγιος Νικόλαος', '', '', 1, NULL, 'ΑΓΙΟΣ ΝΙΚΟΛΑΟΣ', '')""",
            )
        }
        migrationHelper.runMigrationsAndValidate(TEST_DB, 2, true).close()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB).build()
        try {
            val entry = runBlocking { db.synaxarionDao().observeByEntryId("a").first() }!!
            assertEquals("Άγιος Νικόλαος", entry.title)
            assertNull(entry.iconUrl)
        } finally {
            db.close()
            context.deleteDatabase(TEST_DB)
        }
    }

    @Test
    fun iconSyncStoresCroppedSquaresOnceAndRemovesUnreferenced() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.synaxarionDao()
            val store = IconStore(context, OkHttpClient(), dao)
            val goodUrl = server.url("/icons/tall.jpg").toString()
            val badUrl = server.url("/icons/missing.jpg").toString()
            dao.merge(
                listOf(
                    SynaxarionEntryJson(id = "a", month = 1, day = 1, title = "Α", icon = goodUrl).toEntity(),
                    SynaxarionEntryJson(id = "b", month = 1, day = 2, title = "Β", icon = badUrl).toEntity(),
                ),
            )
            server.enqueue(
                MockResponse.Builder().code(200).addHeader("Content-Type", "image/jpeg").body(tallJpeg()).build(),
            )
            server.enqueue(MockResponse(code = 404))

            // A missing icon is skipped; the good one is stored as a 256 px square.
            assertEquals(1, store.sync())
            val stored = store.storedFile(goodUrl)!!
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(stored.path, bounds)
            assertEquals(IconStore.ICON_SIZE_PX, bounds.outWidth)
            assertEquals(IconStore.ICON_SIZE_PX, bounds.outHeight)
            assertNull(store.storedFile(badUrl))

            // Second run: only the failed icon is requested again.
            server.enqueue(MockResponse(code = 404))
            assertEquals(0, store.sync())
            assertEquals(3, server.requestCount)

            // A new revision without an icon makes the stored file unreferenced, so it is deleted.
            dao.merge(listOf(SynaxarionEntryJson(id = "a", rev = 2, month = 1, day = 1, title = "Α").toEntity()))
            server.enqueue(MockResponse(code = 404))
            store.sync()
            assertFalse(stored.exists())
            assertTrue(File(context.filesDir, "icons").isDirectory)
        } finally {
            db.close()
        }
    }

    /** A 300x700 JPEG, shaped like saint.gr's full-length icons. */
    private fun tallJpeg(): Buffer {
        val bitmap = Bitmap.createBitmap(300, 700, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Buffer().write(out.toByteArray())
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
