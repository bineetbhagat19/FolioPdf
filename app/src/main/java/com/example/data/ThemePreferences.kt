package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "folio_preferences")

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark")
}

class ThemePreferences(private val context: Context) {

  private val themeModeKey = stringPreferencesKey("theme_mode")
  private val adFreeKey = booleanPreferencesKey("is_ad_free_purchased")
  private val rewardedExportsKey = intPreferencesKey("rewarded_export_credits")

  val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
    when (prefs[themeModeKey]) {
      ThemeMode.LIGHT.name -> ThemeMode.LIGHT
      ThemeMode.SYSTEM.name -> ThemeMode.SYSTEM
      else -> ThemeMode.DARK
    }
  }

  val isAdFree: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[adFreeKey] ?: false
  }

  val rewardedExportsRemaining: Flow<Int> = context.dataStore.data.map { prefs ->
    prefs[rewardedExportsKey] ?: 0
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { prefs ->
      prefs[themeModeKey] = mode.name
    }
  }

  suspend fun setAdFree(adFree: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[adFreeKey] = adFree
    }
  }

  suspend fun grantRewardedExportCredits(amount: Int = 1) {
    context.dataStore.edit { prefs ->
      val current = prefs[rewardedExportsKey] ?: 0
      prefs[rewardedExportsKey] = current + amount
    }
  }

  suspend fun consumeRewardedExportCredit(): Boolean {
    var consumed = false
    context.dataStore.edit { prefs ->
      val current = prefs[rewardedExportsKey] ?: 0
      if (current > 0) {
        prefs[rewardedExportsKey] = current - 1
        consumed = true
      }
    }
    return consumed
  }
}
