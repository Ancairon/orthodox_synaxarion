package gr.orthodox.synaxarion.ui.reader

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.ui.places.PlacesEditorHooks
import gr.orthodox.synaxarion.ui.setAppContent
import gr.orthodox.synaxarion.withAppLocale
import javax.inject.Inject

/**
 * The reader is its own activity so that opening it and going back (including the predictive
 * back gesture) use Android's standard system animations.
 */
@AndroidEntryPoint
class ReaderActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var iconStore: IconStore
    @Inject lateinit var editorHooks: PlacesEditorHooks

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setAppContent(settingsRepository, iconStore) {
            val entryId = intent.getStringExtra(EXTRA_ENTRY_ID).orEmpty()
            ReaderScreen(
                onBack = { onBackPressedDispatcher.onBackPressed() },
                onEditPlaces = editorHooks.editorIntent(this, entryId)?.let { editor -> { startActivity(editor) } },
            )
        }
    }

    companion object {
        const val EXTRA_ENTRY_ID = "gr.orthodox.synaxarion.ENTRY_ID"

        fun intent(context: Context, entryId: String): Intent =
            Intent(context, ReaderActivity::class.java).putExtra(EXTRA_ENTRY_ID, entryId)
    }
}
