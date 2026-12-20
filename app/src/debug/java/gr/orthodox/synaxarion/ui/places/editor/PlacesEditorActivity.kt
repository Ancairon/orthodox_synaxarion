package gr.orthodox.synaxarion.ui.places.editor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.ui.setAppContent
import gr.orthodox.synaxarion.withAppLocale
import javax.inject.Inject

/** Debug builds only: edits one saint's places (decisions 34–37). */
@AndroidEntryPoint
class PlacesEditorActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var iconStore: IconStore

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setAppContent(settingsRepository, iconStore) {
            PlacesEditorScreen(onClose = ::finish)
        }
    }

    companion object {
        const val EXTRA_ENTRY_ID = "gr.orthodox.synaxarion.EDIT_ENTRY_ID"

        fun intent(context: Context, entryId: String): Intent =
            Intent(context, PlacesEditorActivity::class.java).putExtra(EXTRA_ENTRY_ID, entryId)
    }
}
