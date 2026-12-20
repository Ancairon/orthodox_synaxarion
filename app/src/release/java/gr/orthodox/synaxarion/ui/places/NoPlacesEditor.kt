package gr.orthodox.synaxarion.ui.places

import android.content.Context
import androidx.compose.runtime.Composable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gr.orthodox.synaxarion.data.places.PlacesDrafts
import gr.orthodox.synaxarion.data.places.SaintPlaces
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Release builds: no editor and no drafts; places come only from the published file. */
class NoPlacesEditor @Inject constructor() : PlacesEditorHooks, PlacesDrafts {
    override val available = false
    override fun editorIntent(context: Context, entryId: String) = null
    override val drafts: Flow<Map<String, SaintPlaces>> = flowOf(emptyMap())

    @Composable
    override fun SettingsSection() = Unit
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PlacesEditorModule {
    @Binds
    abstract fun bindHooks(editor: NoPlacesEditor): PlacesEditorHooks

    @Binds
    abstract fun bindDrafts(editor: NoPlacesEditor): PlacesDrafts
}
