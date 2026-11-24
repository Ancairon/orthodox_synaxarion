package gr.orthodox.synaxarion.data.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline copies of saint icons (docs/DESIGN.md, decision 18). Each icon is downloaded once,
 * cropped to a top square (the face sits at the top of full-length icons) and stored as a
 * small JPEG named by a hash of its URL, so a changed URL is simply a new file.
 */
@Singleton
class IconStore @Inject constructor(
    @ApplicationContext context: Context,
    private val httpClient: OkHttpClient,
    private val dao: SynaxarionDao,
) {
    private val dir = File(context.filesDir, "icons")
    private val mutex = Mutex()

    private val _version = MutableStateFlow(0)

    /** Changes whenever new icons are stored, so the UI can look again for missing files. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun fileFor(url: String): File = File(dir, sha1(url) + ".jpg")

    /** The stored icon for [url], or null if there is none yet. Touches the disk: call off the main thread. */
    fun storedFile(url: String?): File? = url?.let(::fileFor)?.takeIf { it.isFile }

    /**
     * Downloads icons referenced by the database that are not stored yet and deletes stored
     * icons nothing references anymore. A failing icon is skipped and retried on the next sync.
     * @return number of icons downloaded.
     */
    suspend fun sync(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val urls = dao.iconUrls()
            var downloaded = 0
            for (url in urls) {
                val target = fileFor(url)
                if (target.isFile) continue
                try {
                    download(url, target)
                    downloaded++
                } catch (e: Exception) {
                    // Any single bad URL or image must not stop the rest.
                    Log.w(TAG, "Icon download failed: $url", e)
                }
            }

            val wanted = urls.map { fileFor(it).name }.toSet()
            dir.listFiles()?.filter { it.name !in wanted }?.forEach { it.delete() }

            if (downloaded > 0) _version.value++
            downloaded
        }
    }

    private fun download(url: String, target: File) {
        val bytes = httpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.bytes()
        }
        // Decode at a reduced size when the source is much larger than needed, to bound memory use.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= ICON_SIZE_PX) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw IOException("Not an image")
        val icon = cropTopSquare(bitmap, ICON_SIZE_PX)
        // Write to a temp file first so a crash never leaves a half-written icon behind.
        val temp = File(dir, target.name + ".tmp")
        temp.outputStream().use { icon.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        if (!temp.renameTo(target)) throw IOException("Could not store icon")
    }

    companion object {
        private const val TAG = "IconStore"
        const val ICON_SIZE_PX = 256
        private const val JPEG_QUALITY = 88

        /** Square from the top of the image, scaled to [size]. */
        fun cropTopSquare(source: Bitmap, size: Int): Bitmap {
            val side = minOf(source.width, source.height)
            val square = Bitmap.createBitmap(source, (source.width - side) / 2, 0, side, side)
            return Bitmap.createScaledBitmap(square, size, size, true)
        }

        private fun sha1(text: String): String =
            MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
