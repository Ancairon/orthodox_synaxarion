package gr.orthodox.synaxarion.ui.places

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable

/**
 * Entry points of the places editor (decisions 34–35). Release builds bind a no-op: the editor
 * code exists only in the debug source set.
 */
interface PlacesEditorHooks {
    val available: Boolean

    /** Opens the editor for one saint, or null when there is no editor. */
    fun editorIntent(context: Context, entryId: String): Intent?

    /** Extra rows for the settings screen (the GitHub token). */
    @Composable
    fun SettingsSection()
}
