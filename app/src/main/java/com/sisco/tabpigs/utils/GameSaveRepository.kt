package com.sisco.tabpigs.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tab_pigs_save")

class GameSaveRepository(private val context: Context) {

    private val highestUnlockedLevelKey = intPreferencesKey("highest_unlocked_level")

    val hasSaveData: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[highestUnlockedLevelKey] != null
    }

    val highestUnlockedLevel: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[highestUnlockedLevelKey] ?: Globals.INIT_LEVEL).coerceAtLeast(Globals.INIT_LEVEL)
    }

    suspend fun unlockLevel(level: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[highestUnlockedLevelKey] ?: Globals.INIT_LEVEL
            prefs[highestUnlockedLevelKey] = maxOf(current, level)
        }
    }
}
