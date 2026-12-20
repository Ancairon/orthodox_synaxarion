package gr.orthodox.synaxarion.ui.places

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.ui.reader.ReaderActivity
import gr.orthodox.synaxarion.ui.setAppContent
import gr.orthodox.synaxarion.withAppLocale
import java.time.LocalDate
import javax.inject.Inject

/** Full-screen map. Its own activity so both Σήμερα and the reader can open it (decision 29). */
@AndroidEntryPoint
class MapActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var iconStore: IconStore

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setAppContent(settingsRepository, iconStore) {
            MapScreen(
                initialFocus = intent.focus(),
                onBack = { onBackPressedDispatcher.onBackPressed() },
                onOpenEntry = { startActivity(ReaderActivity.intent(this, it)) },
            )
        }
    }

    companion object {
        const val EXTRA_SAINT_ID = "gr.orthodox.synaxarion.SAINT_ID"
        const val EXTRA_EPOCH_DAY = "gr.orthodox.synaxarion.EPOCH_DAY"
        private const val EXTRA_FOCUS_LAT = "gr.orthodox.synaxarion.FOCUS_LAT"
        private const val EXTRA_FOCUS_LON = "gr.orthodox.synaxarion.FOCUS_LON"

        /** All saints of [date], with filters. */
        fun dayIntent(context: Context, date: LocalDate): Intent =
            Intent(context, MapActivity::class.java).putExtra(EXTRA_EPOCH_DAY, date.toEpochDay())

        /** One saint only. */
        fun saintIntent(context: Context, saintId: String): Intent =
            Intent(context, MapActivity::class.java).putExtra(EXTRA_SAINT_ID, saintId)

        /** Opens the map flown to a place picked in a preview's sheet (decision 73). */
        fun Intent.withFocus(lat: Double, lon: Double): Intent = putExtra(EXTRA_FOCUS_LAT, lat).putExtra(EXTRA_FOCUS_LON, lon)

        private fun Intent.focus(): MapFocus? =
            if (hasExtra(EXTRA_FOCUS_LAT) && hasExtra(EXTRA_FOCUS_LON)) {
                MapFocus(getDoubleExtra(EXTRA_FOCUS_LAT, 0.0), getDoubleExtra(EXTRA_FOCUS_LON, 0.0))
            } else {
                null
            }
    }
}
