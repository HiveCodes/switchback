package app.switchback.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Units
import app.switchback.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "switchback")

private val SAVED = stringSetPreferencesKey("saved_trail_ids")
private val ONBOARDED = booleanPreferencesKey("onboarding_complete")
private val THEME = stringPreferencesKey("theme_mode")
private val UNITS = stringPreferencesKey("units")

class DataStoreSavedTrailsRepository(private val context: Context) : SavedTrailsRepository {
    override val savedTrailIds: Flow<Set<String>> = context.store.data.map { it[SAVED].orEmpty() }

    override suspend fun setSaved(trailId: String, saved: Boolean) {
        context.store.edit { p ->
            val current = p[SAVED].orEmpty()
            p[SAVED] = if (saved) current + trailId else current - trailId
        }
    }
}

class DataStorePreferencesRepository(private val context: Context) : PreferencesRepository {
    override val preferences: Flow<UserPreferences> = context.store.data.map { p ->
        UserPreferences(
            onboardingComplete = p[ONBOARDED] ?: false,
            themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            units = p[UNITS]?.let { runCatching { Units.valueOf(it) }.getOrNull() } ?: Units.METRIC,
        )
    }

    override suspend fun setOnboardingComplete(complete: Boolean) {
        context.store.edit { it[ONBOARDED] = complete }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.store.edit { it[THEME] = mode.name }
    }

    override suspend fun setUnits(units: Units) {
        context.store.edit { it[UNITS] = units.name }
    }
}
