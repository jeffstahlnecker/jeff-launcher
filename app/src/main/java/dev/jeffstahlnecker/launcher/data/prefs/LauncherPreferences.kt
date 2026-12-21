package dev.jeffstahlnecker.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jeffstahlnecker.launcher.domain.model.LauncherPersistedState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jeff_launcher_prefs"
)

class LauncherPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val stateKey = stringPreferencesKey("launcher_state_json")

    val stateFlow: Flow<LauncherPersistedState> = context.launcherDataStore.data.map { prefs ->
        val raw = prefs[stateKey] ?: return@map LauncherPersistedState()
        runCatching {
            json.decodeFromString<LauncherPersistedState>(raw)
        }.getOrDefault(LauncherPersistedState())
    }

    suspend fun update(transform: (LauncherPersistedState) -> LauncherPersistedState) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[stateKey]?.let { raw ->
                runCatching { json.decodeFromString<LauncherPersistedState>(raw) }.getOrNull()
            } ?: LauncherPersistedState()
            val updated = transform(current)
            prefs[stateKey] = json.encodeToString(updated)
        }
    }
}
