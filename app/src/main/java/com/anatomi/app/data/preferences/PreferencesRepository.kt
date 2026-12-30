package com.anatomi.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "anatomi_prefs")

enum class TerminologyMode {
    LATIN_FIRST,
    TURKISH_FIRST,
    LATIN_ONLY
}

data class UserPreferences(
    val darkTheme: Boolean = true,
    val terminologyMode: TerminologyMode = TerminologyMode.LATIN_FIRST,
    val dailyGoal: Int = 15,
    val streakDays: Int = 0,
    val todayReviewed: Int = 0,
    val lastStudyEpochDay: Long = 0L
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val TERMINOLOGY_MODE = stringPreferencesKey("terminology_mode")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val TODAY_REVIEWED = intPreferencesKey("today_reviewed")
        val LAST_STUDY_DAY = longPreferencesKey("last_study_day")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val today = LocalDate.now().toEpochDay()
        val lastDay = prefs[Keys.LAST_STUDY_DAY] ?: 0L
        val modeName = prefs[Keys.TERMINOLOGY_MODE] ?: TerminologyMode.LATIN_FIRST.name
        val mode = runCatching { TerminologyMode.valueOf(modeName) }
            .getOrDefault(TerminologyMode.LATIN_FIRST)
        val storedStreak = prefs[Keys.STREAK_DAYS] ?: 0
        val effectiveStreak = if (lastDay == today || lastDay == today - 1) storedStreak else 0
        val effectiveToday = if (lastDay == today) (prefs[Keys.TODAY_REVIEWED] ?: 0) else 0

        UserPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            terminologyMode = mode,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 15,
            streakDays = effectiveStreak,
            todayReviewed = effectiveToday,
            lastStudyEpochDay = lastDay
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setTerminologyMode(mode: TerminologyMode) {
        context.dataStore.edit { it[Keys.TERMINOLOGY_MODE] = mode.name }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.dataStore.edit { it[Keys.DAILY_GOAL] = goal.coerceIn(5, 100) }
    }

    suspend fun recordStudyActivity(count: Int = 1) {
        val today = LocalDate.now().toEpochDay()
        context.dataStore.edit { prefs ->
            val lastDay = prefs[Keys.LAST_STUDY_DAY] ?: 0L
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 0
            val currentToday = if (lastDay == today) (prefs[Keys.TODAY_REVIEWED] ?: 0) else 0

            val newStreak = when (lastDay) {
                today -> currentStreak.coerceAtLeast(1)
                today - 1 -> currentStreak + 1
                else -> 1
            }

            prefs[Keys.LAST_STUDY_DAY] = today
            prefs[Keys.STREAK_DAYS] = newStreak
            prefs[Keys.TODAY_REVIEWED] = currentToday + count
        }
    }
}
