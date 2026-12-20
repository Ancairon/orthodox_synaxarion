package gr.orthodox.synaxarion.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK, OLED }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val notificationHour: Int = 8,
    val notificationMinute: Int = 0,
    val readerFontScale: Float = 1.0f,
    val homeMapVisible: Boolean = false,
    val readerMapVisible: Boolean = false,
    /** Legend and saint key under every map (decision 52). */
    val mapLegendVisible: Boolean = true,
    /** Weekly check for a newer GitHub release; release builds only (decision 76). */
    val appUpdateChecks: Boolean = true,
)

data class SyncState(
    val lastSyncedBatchVersion: Int = 0,
    /** Time of the last successful remote check, or null if never synced. */
    val lastSyncEpochMillis: Long? = null,
    val seedVersion: Int = 0,
)

/** All persisted user settings and sync bookkeeping, backed by Preferences DataStore. */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
        val notificationHour = intPreferencesKey("notification_hour")
        val notificationMinute = intPreferencesKey("notification_minute")
        val readerFontScale = floatPreferencesKey("reader_font_scale")
        val homeMapVisible = booleanPreferencesKey("home_map_visible")
        val readerMapVisible = booleanPreferencesKey("reader_map_visible")
        val mapLegendVisible = booleanPreferencesKey("map_legend_visible")
        val lastSyncedBatchVersion = intPreferencesKey("last_synced_batch_version")
        val lastSyncEpochMillis = longPreferencesKey("last_sync_epoch_millis")
        val seedVersion = intPreferencesKey("seed_version")
        /** "<year>:<entryId>" for each saint opened in the Reader (decision 62). */
        val readEntries = stringSetPreferencesKey("read_entries")
        val appUpdateChecks = booleanPreferencesKey("app_update_checks")
        /** The release version last notified, so each one notifies once. */
        val lastNotifiedUpdate = stringPreferencesKey("last_notified_update")
        /** The first-launch notification permission prompt has been shown (decision 78). */
        val notificationPermissionAsked = booleanPreferencesKey("notification_permission_asked")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        val defaults = AppSettings()
        AppSettings(
            themeMode = p[Keys.themeMode]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: defaults.themeMode,
            dynamicColor = p[Keys.dynamicColor] ?: defaults.dynamicColor,
            notificationsEnabled = p[Keys.notificationsEnabled] ?: defaults.notificationsEnabled,
            notificationHour = p[Keys.notificationHour] ?: defaults.notificationHour,
            notificationMinute = p[Keys.notificationMinute] ?: defaults.notificationMinute,
            readerFontScale = p[Keys.readerFontScale] ?: defaults.readerFontScale,
            homeMapVisible = p[Keys.homeMapVisible] ?: defaults.homeMapVisible,
            readerMapVisible = p[Keys.readerMapVisible] ?: defaults.readerMapVisible,
            mapLegendVisible = p[Keys.mapLegendVisible] ?: defaults.mapLegendVisible,
            appUpdateChecks = p[Keys.appUpdateChecks] ?: defaults.appUpdateChecks,
        )
    }

    val syncState: Flow<SyncState> = dataStore.data.map { p ->
        SyncState(
            lastSyncedBatchVersion = p[Keys.lastSyncedBatchVersion] ?: 0,
            lastSyncEpochMillis = p[Keys.lastSyncEpochMillis],
            seedVersion = p[Keys.seedVersion] ?: 0,
        )
    }

    /** Entry ids read in the current calendar year; earlier years no longer count (decision 62). */
    val readThisYear: Flow<Set<String>> = dataStore.data.map { p ->
        val prefix = "${LocalDate.now().year}:"
        p[Keys.readEntries].orEmpty().filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toSet()
    }

    /** Marks [entryId] read this year and drops marks of earlier years. */
    suspend fun markRead(entryId: String) = dataStore.edit {
        val prefix = "${LocalDate.now().year}:"
        it[Keys.readEntries] = it[Keys.readEntries].orEmpty().filter { mark -> mark.startsWith(prefix) }.toSet() + (prefix + entryId)
    }

    suspend fun currentSettings(): AppSettings = settings.first()
    suspend fun currentSyncState(): SyncState = syncState.first()

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[Keys.themeMode] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[Keys.dynamicColor] = enabled }
    suspend fun setNotificationsEnabled(enabled: Boolean) = dataStore.edit { it[Keys.notificationsEnabled] = enabled }
    suspend fun setReaderFontScale(scale: Float) = dataStore.edit { it[Keys.readerFontScale] = scale }
    suspend fun setHomeMapVisible(visible: Boolean) = dataStore.edit { it[Keys.homeMapVisible] = visible }
    suspend fun setReaderMapVisible(visible: Boolean) = dataStore.edit { it[Keys.readerMapVisible] = visible }
    suspend fun setMapLegendVisible(visible: Boolean) = dataStore.edit { it[Keys.mapLegendVisible] = visible }
    suspend fun setAppUpdateChecks(enabled: Boolean) = dataStore.edit { it[Keys.appUpdateChecks] = enabled }
    suspend fun lastNotifiedUpdate(): String? = dataStore.data.first()[Keys.lastNotifiedUpdate]
    suspend fun setLastNotifiedUpdate(version: String) = dataStore.edit { it[Keys.lastNotifiedUpdate] = version }

    /** True the first time only: later calls find the prompt already shown. */
    suspend fun claimNotificationPermissionPrompt(): Boolean {
        var first = false
        dataStore.edit { prefs ->
            first = prefs[Keys.notificationPermissionAsked] != true
            prefs[Keys.notificationPermissionAsked] = true
        }
        return first
    }

    suspend fun setNotificationTime(hour: Int, minute: Int) = dataStore.edit {
        it[Keys.notificationHour] = hour
        it[Keys.notificationMinute] = minute
    }

    suspend fun setLastSyncedBatchVersion(version: Int) = dataStore.edit { it[Keys.lastSyncedBatchVersion] = version }
    suspend fun setLastSyncEpochMillis(millis: Long) = dataStore.edit { it[Keys.lastSyncEpochMillis] = millis }
    suspend fun setSeedVersion(version: Int) = dataStore.edit { it[Keys.seedVersion] = version }
}
