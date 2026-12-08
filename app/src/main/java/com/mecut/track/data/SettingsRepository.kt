package com.mecut.track.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Settings(
    val name: String = "",
    val weightKg: Double = 65.0,
    val autoPause: Boolean = true,
    val keepScreenOn: Boolean = false,
    /** False until the first-run setup (welcome → profile → permissions) has been completed or skipped. */
    val onboarded: Boolean = false,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private val name = stringPreferencesKey("name")
    private val weight = doublePreferencesKey("weight_kg")
    private val autoPause = booleanPreferencesKey("auto_pause")
    private val keepScreenOn = booleanPreferencesKey("keep_screen_on")
    private val onboarded = booleanPreferencesKey("onboarded")

    val settings: Flow<Settings> = context.dataStore.data.map {
        Settings(
            name = it[name] ?: "",
            weightKg = it[weight] ?: 65.0,
            autoPause = it[autoPause] ?: true,
            keepScreenOn = it[keepScreenOn] ?: false,
            onboarded = it[onboarded] ?: false,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setName(value: String) = context.dataStore.edit { it[name] = value.trim().take(24) }
    suspend fun setWeight(kg: Double) = context.dataStore.edit { it[weight] = kg.coerceIn(20.0, 250.0) }
    suspend fun setAutoPause(enabled: Boolean) = context.dataStore.edit { it[autoPause] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = context.dataStore.edit { it[keepScreenOn] = enabled }
    suspend fun setOnboarded() = context.dataStore.edit { it[onboarded] = true }
}
