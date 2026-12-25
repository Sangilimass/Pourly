package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.engine.BackdropStyle
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameSettings
import com.example.domain.engine.LiquidPalette
import com.example.domain.engine.PlayerAvatar
import com.example.domain.engine.PlayerProfile
import com.example.domain.engine.ThemeMode
import com.example.domain.engine.TubeSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pourlyDataStore: DataStore<Preferences> by preferencesDataStore(name = "pourly_prefs")

data class ProgressCounters(
    val currentLevel: Int = 1,
    val highestUnlocked: Int = 1,
    val totalCompleted: Int = 0,
    val totalHintsUsed: Int = 0,
    val totalUndosUsed: Int = 0,
    val undosRemaining: Int = GameConstants.DEFAULT_UNDOS,
    val hintsRemaining: Int = GameConstants.DEFAULT_HINTS,
    val skipsRemaining: Int = GameConstants.DEFAULT_SKIPS,
    val faucetsRemaining: Int = GameConstants.DEFAULT_FAUCETS,
    val dailyStreak: Int = 0,
    val lastDailyDate: String? = null
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val BACKDROP = stringPreferencesKey("backdrop_style")
        val TUBE_SKIN = stringPreferencesKey("tube_skin")
        val LIQUID_PALETTE = stringPreferencesKey("liquid_palette")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val RELAX = booleanPreferencesKey("relax_mode")
        val COLORBLIND = booleanPreferencesKey("colorblind_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")

        val USERNAME = stringPreferencesKey("profile_username")
        val AVATAR_ID = stringPreferencesKey("profile_avatar_id")
        val SIGNED_IN = booleanPreferencesKey("profile_signed_in")
        val EMAIL = stringPreferencesKey("profile_email")
        val SERVER_URL = stringPreferencesKey("profile_server_url")

        val CURRENT_LEVEL = intPreferencesKey("current_level")
        val HIGHEST_UNLOCKED = intPreferencesKey("highest_unlocked")
        val TOTAL_COMPLETED = intPreferencesKey("total_completed")
        val TOTAL_HINTS = intPreferencesKey("total_hints_used")
        val TOTAL_UNDOS = intPreferencesKey("total_undos_used")
        val UNDOS_LEFT = intPreferencesKey("undos_remaining")
        val HINTS_LEFT = intPreferencesKey("hints_remaining")
        val SKIPS_LEFT = intPreferencesKey("skips_remaining")
        val FAUCETS_LEFT = intPreferencesKey("faucets_remaining")
        val DAILY_STREAK = intPreferencesKey("daily_streak")
        val LAST_DAILY = stringPreferencesKey("last_daily_date")
    }

    val settingsFlow: Flow<GameSettings> = context.pourlyDataStore.data.map { p ->
        GameSettings(
            themeMode = ThemeMode.fromId(p[Keys.THEME] ?: ThemeMode.DARK.id),
            backdropStyle = BackdropStyle.fromId(p[Keys.BACKDROP] ?: BackdropStyle.GRID.id),
            tubeSkin = TubeSkin.fromId(p[Keys.TUBE_SKIN] ?: TubeSkin.CLASSIC.id),
            liquidPalette = LiquidPalette.fromId(p[Keys.LIQUID_PALETTE] ?: LiquidPalette.CLASSIC.id),
            soundEnabled = p[Keys.SOUND] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            relaxMode = p[Keys.RELAX] ?: false,
            colorblindMode = p[Keys.COLORBLIND] ?: false,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false
        )
    }

    val profileFlow: Flow<PlayerProfile> = context.pourlyDataStore.data.map { p ->
        PlayerProfile(
            username = p[Keys.USERNAME] ?: "Guest",
            avatarId = p[Keys.AVATAR_ID] ?: PlayerAvatar.DEFAULT.id,
            isSignedIn = p[Keys.SIGNED_IN] ?: false,
            email = p[Keys.EMAIL],
            serverUrl = p[Keys.SERVER_URL] ?: ""
        )
    }

    val countersFlow: Flow<ProgressCounters> = context.pourlyDataStore.data.map { p ->
        ProgressCounters(
            currentLevel = (p[Keys.CURRENT_LEVEL] ?: 1).coerceAtLeast(1),
            highestUnlocked = (p[Keys.HIGHEST_UNLOCKED] ?: 1).coerceAtLeast(1),
            totalCompleted = (p[Keys.TOTAL_COMPLETED] ?: 0).coerceAtLeast(0),
            totalHintsUsed = (p[Keys.TOTAL_HINTS] ?: 0).coerceAtLeast(0),
            totalUndosUsed = (p[Keys.TOTAL_UNDOS] ?: 0).coerceAtLeast(0),
            undosRemaining = (p[Keys.UNDOS_LEFT] ?: GameConstants.DEFAULT_UNDOS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            hintsRemaining = (p[Keys.HINTS_LEFT] ?: GameConstants.DEFAULT_HINTS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            skipsRemaining = (p[Keys.SKIPS_LEFT] ?: GameConstants.DEFAULT_SKIPS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            faucetsRemaining = (p[Keys.FAUCETS_LEFT] ?: GameConstants.DEFAULT_FAUCETS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            dailyStreak = (p[Keys.DAILY_STREAK] ?: 0).coerceAtLeast(0),
            lastDailyDate = p[Keys.LAST_DAILY]
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings) {
        context.pourlyDataStore.edit { p ->
            val current = GameSettings(
                themeMode = ThemeMode.fromId(p[Keys.THEME] ?: ThemeMode.DARK.id),
                backdropStyle = BackdropStyle.fromId(p[Keys.BACKDROP] ?: BackdropStyle.GRID.id),
                tubeSkin = TubeSkin.fromId(p[Keys.TUBE_SKIN] ?: TubeSkin.CLASSIC.id),
                liquidPalette = LiquidPalette.fromId(p[Keys.LIQUID_PALETTE] ?: LiquidPalette.CLASSIC.id),
                soundEnabled = p[Keys.SOUND] ?: true,
                hapticsEnabled = p[Keys.HAPTICS] ?: true,
                relaxMode = p[Keys.RELAX] ?: false,
                colorblindMode = p[Keys.COLORBLIND] ?: false,
                reducedMotion = p[Keys.REDUCED_MOTION] ?: false
            )
            val next = transform(current)
            p[Keys.THEME] = next.themeMode.id
            p[Keys.BACKDROP] = next.backdropStyle.id
            p[Keys.TUBE_SKIN] = next.tubeSkin.id
            p[Keys.LIQUID_PALETTE] = next.liquidPalette.id
            p[Keys.SOUND] = next.soundEnabled
            p[Keys.HAPTICS] = next.hapticsEnabled
            p[Keys.RELAX] = next.relaxMode
            p[Keys.COLORBLIND] = next.colorblindMode
            p[Keys.REDUCED_MOTION] = next.reducedMotion
        }
    }

    suspend fun updateProfile(username: String, avatarId: String, serverUrl: String? = null) {
        context.pourlyDataStore.edit { p ->
            p[Keys.USERNAME] = username.trim().take(24).ifEmpty { "Guest" }
            p[Keys.AVATAR_ID] = PlayerAvatar.fromId(avatarId).id
            if (serverUrl != null) p[Keys.SERVER_URL] = serverUrl.trim()
        }
    }

    suspend fun updateCounters(transform: (ProgressCounters) -> ProgressCounters) {
        context.pourlyDataStore.edit { p ->
            val current = ProgressCounters(
                currentLevel = (p[Keys.CURRENT_LEVEL] ?: 1).coerceAtLeast(1),
                highestUnlocked = (p[Keys.HIGHEST_UNLOCKED] ?: 1).coerceAtLeast(1),
                totalCompleted = (p[Keys.TOTAL_COMPLETED] ?: 0).coerceAtLeast(0),
                totalHintsUsed = (p[Keys.TOTAL_HINTS] ?: 0).coerceAtLeast(0),
                totalUndosUsed = (p[Keys.TOTAL_UNDOS] ?: 0).coerceAtLeast(0),
                undosRemaining = (p[Keys.UNDOS_LEFT] ?: GameConstants.DEFAULT_UNDOS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
                hintsRemaining = (p[Keys.HINTS_LEFT] ?: GameConstants.DEFAULT_HINTS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
                skipsRemaining = (p[Keys.SKIPS_LEFT] ?: GameConstants.DEFAULT_SKIPS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
                faucetsRemaining = (p[Keys.FAUCETS_LEFT] ?: GameConstants.DEFAULT_FAUCETS).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
                dailyStreak = (p[Keys.DAILY_STREAK] ?: 0).coerceAtLeast(0),
                lastDailyDate = p[Keys.LAST_DAILY]
            )
            val next = transform(current)
            p[Keys.CURRENT_LEVEL] = next.currentLevel.coerceAtLeast(1)
            p[Keys.HIGHEST_UNLOCKED] = next.highestUnlocked.coerceAtLeast(1)
            p[Keys.TOTAL_COMPLETED] = next.totalCompleted.coerceAtLeast(0)
            p[Keys.TOTAL_HINTS] = next.totalHintsUsed.coerceAtLeast(0)
            p[Keys.TOTAL_UNDOS] = next.totalUndosUsed.coerceAtLeast(0)
            p[Keys.UNDOS_LEFT] = next.undosRemaining.coerceIn(0, GameConstants.MAX_BOOSTER_CAP)
            p[Keys.HINTS_LEFT] = next.hintsRemaining.coerceIn(0, GameConstants.MAX_BOOSTER_CAP)
            p[Keys.SKIPS_LEFT] = next.skipsRemaining.coerceIn(0, GameConstants.MAX_BOOSTER_CAP)
            p[Keys.FAUCETS_LEFT] = next.faucetsRemaining.coerceIn(0, GameConstants.MAX_BOOSTER_CAP)
            p[Keys.DAILY_STREAK] = next.dailyStreak.coerceAtLeast(0)
            if (next.lastDailyDate != null) p[Keys.LAST_DAILY] = next.lastDailyDate
        }
    }

    suspend fun resetProgress() {
        context.pourlyDataStore.edit { p ->
            p[Keys.CURRENT_LEVEL] = 1
            p[Keys.HIGHEST_UNLOCKED] = 1
            p[Keys.TOTAL_COMPLETED] = 0
            p[Keys.TOTAL_HINTS] = 0
            p[Keys.TOTAL_UNDOS] = 0
            p[Keys.UNDOS_LEFT] = GameConstants.DEFAULT_UNDOS
            p[Keys.HINTS_LEFT] = GameConstants.DEFAULT_HINTS
            p[Keys.SKIPS_LEFT] = GameConstants.DEFAULT_SKIPS
            p[Keys.FAUCETS_LEFT] = GameConstants.DEFAULT_FAUCETS
            p[Keys.DAILY_STREAK] = 0
            p.remove(Keys.LAST_DAILY)
        }
    }
}
