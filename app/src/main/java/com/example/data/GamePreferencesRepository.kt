package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GraphicsQuality
import com.example.model.UserProgress
import com.example.model.WrestlerSpecies
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "animal_wrestling_prefs")

class GamePreferencesRepository(private val context: Context) {

    private object Keys {
        val CAREER_CHAPTER = intPreferencesKey("career_chapter_unlocked")
        val TOTAL_WINS = intPreferencesKey("total_wins")
        val BELTS_WON = intPreferencesKey("championship_belts_won")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val FAVORITE_WRESTLER = stringPreferencesKey("favorite_wrestler")
    }

    val userProgress: Flow<UserProgress> = context.gameDataStore.data.map { prefs ->
        val quality = prefs[Keys.GRAPHICS_QUALITY]?.let { name ->
            GraphicsQuality.entries.firstOrNull { it.name == name }
        } ?: GraphicsQuality.ULTRA_4K

        val fav = prefs[Keys.FAVORITE_WRESTLER]?.let { name ->
            WrestlerSpecies.entries.firstOrNull { it.name == name }
        } ?: WrestlerSpecies.HIPPO

        UserProgress(
            careerChapterUnlocked = prefs[Keys.CAREER_CHAPTER] ?: 1,
            totalWins = prefs[Keys.TOTAL_WINS] ?: 0,
            championshipBeltsWon = prefs[Keys.BELTS_WON] ?: 0,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            graphicsQuality = quality,
            favoriteWrestler = fav
        )
    }

    suspend fun recordMatchWin(wonChampionship: Boolean, careerChapterCompleted: Int?) {
        context.gameDataStore.edit { prefs ->
            val currentWins = prefs[Keys.TOTAL_WINS] ?: 0
            prefs[Keys.TOTAL_WINS] = currentWins + 1
            if (wonChampionship) {
                prefs[Keys.BELTS_WON] = (prefs[Keys.BELTS_WON] ?: 0) + 1
            }
            if (careerChapterCompleted != null) {
                val currentChapter = prefs[Keys.CAREER_CHAPTER] ?: 1
                val next = (careerChapterCompleted + 1).coerceAtMost(7)
                if (next > currentChapter) {
                    prefs[Keys.CAREER_CHAPTER] = next
                }
            }
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS_QUALITY] = quality.name
        }
    }

    suspend fun setFavoriteWrestler(species: WrestlerSpecies) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.FAVORITE_WRESTLER] = species.name
        }
    }
}
