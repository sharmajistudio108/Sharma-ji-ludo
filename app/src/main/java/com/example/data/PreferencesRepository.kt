package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ludoDataStore by preferencesDataStore(name = "sharma_ji_ludo_prefs")

data class LocalAudioSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

class PreferencesRepository(private val context: Context) {
    private val keySound = booleanPreferencesKey("sound_enabled")
    private val keyHaptics = booleanPreferencesKey("haptics_enabled")

    val audioSettings: Flow<LocalAudioSettings> = context.ludoDataStore.data.map { prefs ->
        LocalAudioSettings(
            soundEnabled = prefs[keySound] ?: true,
            hapticsEnabled = prefs[keyHaptics] ?: true,
        )
    }

    suspend fun setAudioSettings(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        context.ludoDataStore.edit { prefs ->
            prefs[keySound] = soundEnabled
            prefs[keyHaptics] = hapticsEnabled
        }
    }
}
