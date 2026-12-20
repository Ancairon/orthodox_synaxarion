package gr.orthodox.synaxarion.ui.places.editor

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gr.orthodox.synaxarion.BuildConfig
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.places.PlacesDrafts
import gr.orthodox.synaxarion.data.places.editor.GitHubTokenStore
import gr.orthodox.synaxarion.data.places.editor.PlacesDraftStore
import gr.orthodox.synaxarion.ui.places.PlacesEditorHooks
import javax.inject.Inject

/** Debug builds: the places editor (decisions 34–35). */
class DebugPlacesEditor @Inject constructor(private val tokenStore: GitHubTokenStore) : PlacesEditorHooks {

    override val available = true

    override fun editorIntent(context: Context, entryId: String): Intent = PlacesEditorActivity.intent(context, entryId)

    @Composable
    override fun SettingsSection() {
        val hasToken by tokenStore.hasToken.collectAsStateWithLifecycle()
        var showDialog by rememberSaveable { mutableStateOf(false) }

        Text(
            text = stringResource(R.string.editor_settings_header),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        ListItem(
            modifier = Modifier,
            onClick = { showDialog = true },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            supportingContent = {
                Text(
                    stringResource(
                        if (hasToken) R.string.editor_token_set else R.string.editor_token_missing,
                        BuildConfig.PLACES_REPO,
                    ),
                )
            },
        ) { Text(stringResource(R.string.editor_token)) }

        if (showDialog) {
            TokenDialog(
                hasToken = hasToken,
                onDismiss = { showDialog = false },
                onSave = {
                    tokenStore.set(it)
                    showDialog = false
                },
                onClear = {
                    tokenStore.clear()
                    showDialog = false
                },
            )
        }
    }
}

@Composable
private fun TokenDialog(hasToken: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit, onClear: () -> Unit) {
    // Never prefilled: the stored token is not shown again.
    var token by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_token)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.editor_token_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = token.isNotBlank(), onClick = { onSave(token) }) { Text(stringResource(R.string.editor_token_save)) }
        },
        dismissButton = {
            if (hasToken) {
                TextButton(onClick = onClear) { Text(stringResource(R.string.editor_token_clear)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PlacesEditorModule {
    @Binds
    abstract fun bindHooks(editor: DebugPlacesEditor): PlacesEditorHooks

    @Binds
    abstract fun bindDrafts(store: PlacesDraftStore): PlacesDrafts
}
