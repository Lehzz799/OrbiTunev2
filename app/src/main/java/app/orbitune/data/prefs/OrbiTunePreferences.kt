package app.orbitune.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.model.UserAccountState
import app.orbitune.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orbitune_prefs")

class OrbiTunePreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val YT_COOKIE = stringPreferencesKey("yt_cookie")
        val ACCOUNT_NAME = stringPreferencesKey("account_name")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_AVATAR = stringPreferencesKey("account_avatar")
        val DI_ENABLED = booleanPreferencesKey("di_enabled")
        val DI_STYLE = stringPreferencesKey("di_style")
        val DI_SCALE = floatPreferencesKey("di_scale")
        val DI_FONT_COLOR = longPreferencesKey("di_font_color")
        val DI_ACCENT_COLOR = longPreferencesKey("di_accent_color")
        val DI_ACCENT_SECONDARY = longPreferencesKey("di_accent_secondary")
        val DI_MINI_LYRICS = booleanPreferencesKey("di_mini_lyrics")
        val DI_VINYL = booleanPreferencesKey("di_vinyl")
        val DI_SPECTRUM = booleanPreferencesKey("di_spectrum")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BASS = intPreferencesKey("eq_bass")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val NP_SEEKBAR_STYLE = stringPreferencesKey("np_seekbar_style")
        val NP_FONT_PRESET = stringPreferencesKey("np_font_preset")
        val NP_FONT_WEIGHT = intPreferencesKey("np_font_weight")
        val NP_CUSTOM_FONT_PATH = stringPreferencesKey("np_custom_font_path")
        val NP_CUSTOM_FONT_NAME = stringPreferencesKey("np_custom_font_name")
        val NP_LANDSCAPE_LYRICS_SIDE = stringPreferencesKey("np_landscape_lyrics_side")
        val NP_BOTTOM_BLUR = booleanPreferencesKey("np_bottom_blur")
    }

    val onboardingCompleted: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }

    val themeMode: Flow<AppThemeMode> =
        context.dataStore.data.map { prefs ->
            runCatching {
                AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.WHITE.name)
            }.getOrDefault(AppThemeMode.WHITE)
        }

    val audioQuality: Flow<AudioQuality> =
        context.dataStore.data.map { prefs ->
            runCatching {
                AudioQuality.valueOf(prefs[Keys.AUDIO_QUALITY] ?: AudioQuality.HIGH.name)
            }.getOrDefault(AudioQuality.HIGH)
        }

    val appLanguage: Flow<AppLanguage> =
        context.dataStore.data.map { prefs ->
            AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE])
        }

    val ytCookie: Flow<String?> =
        context.dataStore.data.map { it[Keys.YT_COOKIE]?.takeIf { c -> c.isNotBlank() } }

    val accountState: Flow<UserAccountState> =
        context.dataStore.data.map { prefs ->
            val cookie = prefs[Keys.YT_COOKIE]
            if (cookie.isNullOrBlank()) {
                UserAccountState(isLoggedIn = false)
            } else {
                UserAccountState(
                    isLoggedIn = true,
                    name = prefs[Keys.ACCOUNT_NAME].orEmpty(),
                    email = prefs[Keys.ACCOUNT_EMAIL].orEmpty(),
                    avatarUrl = prefs[Keys.ACCOUNT_AVATAR],
                )
            }
        }

    val dynamicIslandConfig: Flow<DynamicIslandConfig> =
        context.dataStore.data.map { prefs ->
            DynamicIslandConfig(
                enabled = prefs[Keys.DI_ENABLED] ?: true,
                style = runCatching {
                    DynamicIslandStyle.valueOf(
                        prefs[Keys.DI_STYLE] ?: DynamicIslandStyle.LIQUID_GLASS.name,
                    )
                }.getOrDefault(DynamicIslandStyle.LIQUID_GLASS),
                scale = (prefs[Keys.DI_SCALE] ?: 1.0f).coerceIn(0.8f, 1.3f),
                fontColorArgb = prefs[Keys.DI_FONT_COLOR] ?: 0xFFFFFFFFL,
                accentColorArgb = prefs[Keys.DI_ACCENT_COLOR] ?: 0xFF5A9DF8L,
                accentSecondaryArgb = prefs[Keys.DI_ACCENT_SECONDARY] ?: 0xFF9AC5FFL,
                showMiniLyrics = prefs[Keys.DI_MINI_LYRICS] ?: true,
                showVinylDisc = prefs[Keys.DI_VINYL] ?: true,
                showSpectrum = prefs[Keys.DI_SPECTRUM] ?: true,
            )
        }

    val eqSavedSettings: Flow<Triple<Boolean, Int, List<Short>>> =
        context.dataStore.data.map { prefs ->
            val enabled = prefs[Keys.EQ_ENABLED] ?: false
            val bass = prefs[Keys.EQ_BASS] ?: 0
            val bands = prefs[Keys.EQ_BANDS_CSV]
                ?.split(",")
                ?.mapNotNull { it.trim().toShortOrNull() }
                ?: emptyList()
            Triple(enabled, bass, bands)
        }

    val nowPlayingConfig: Flow<NowPlayingConfig> =
        context.dataStore.data.map { prefs ->
            NowPlayingConfig(
                seekBarStyle = runCatching {
                    SeekBarStyle.valueOf(
                        prefs[Keys.NP_SEEKBAR_STYLE] ?: SeekBarStyle.CLASSIC_CAPSULE.name,
                    )
                }.getOrDefault(SeekBarStyle.CLASSIC_CAPSULE),
                fontPreset = runCatching {
                    PlayerFontPreset.valueOf(
                        prefs[Keys.NP_FONT_PRESET] ?: PlayerFontPreset.SYSTEM_DEFAULT.name,
                    )
                }.getOrDefault(PlayerFontPreset.SYSTEM_DEFAULT),
                fontWeightLevel = (prefs[Keys.NP_FONT_WEIGHT] ?: 600).coerceIn(300, 800),
                customFontPath = prefs[Keys.NP_CUSTOM_FONT_PATH]?.takeIf { it.isNotBlank() },
                customFontName = prefs[Keys.NP_CUSTOM_FONT_NAME]?.takeIf { it.isNotBlank() },
                landscapeLyricsSide = runCatching {
                    LandscapeLyricsSide.valueOf(
                        prefs[Keys.NP_LANDSCAPE_LYRICS_SIDE] ?: LandscapeLyricsSide.RIGHT.name,
                    )
                }.getOrDefault(LandscapeLyricsSide.RIGHT),
                bottomBlurEnabled = prefs[Keys.NP_BOTTOM_BLUR] ?: true,
            )
        }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.dataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun saveYouTubeAccount(
        cookie: String,
        name: String,
        email: String,
        avatarUrl: String?,
    ) {
        context.dataStore.edit {
            it[Keys.YT_COOKIE] = cookie
            it[Keys.ACCOUNT_NAME] = name
            it[Keys.ACCOUNT_EMAIL] = email
            if (avatarUrl != null) {
                it[Keys.ACCOUNT_AVATAR] = avatarUrl
            } else {
                it.remove(Keys.ACCOUNT_AVATAR)
            }
        }
    }

    suspend fun clearYouTubeAccount() {
        context.dataStore.edit {
            it.remove(Keys.YT_COOKIE)
            it.remove(Keys.ACCOUNT_NAME)
            it.remove(Keys.ACCOUNT_EMAIL)
            it.remove(Keys.ACCOUNT_AVATAR)
        }
    }

    suspend fun updateDynamicIslandConfig(config: DynamicIslandConfig) {
        context.dataStore.edit {
            it[Keys.DI_ENABLED] = config.enabled
            it[Keys.DI_STYLE] = config.style.name
            it[Keys.DI_SCALE] = config.scale.coerceIn(0.8f, 1.3f)
            it[Keys.DI_FONT_COLOR] = config.fontColorArgb
            it[Keys.DI_ACCENT_COLOR] = config.accentColorArgb
            it[Keys.DI_ACCENT_SECONDARY] = config.accentSecondaryArgb
            it[Keys.DI_MINI_LYRICS] = config.showMiniLyrics
            it[Keys.DI_VINYL] = config.showVinylDisc
            it[Keys.DI_SPECTRUM] = config.showSpectrum
        }
    }

    suspend fun saveEqualizer(enabled: Boolean, bassStrength: Int, bandLevels: List<Short>) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_BASS] = bassStrength
            it[Keys.EQ_BANDS_CSV] = bandLevels.joinToString(",")
        }
    }

    suspend fun updateNowPlayingConfig(config: NowPlayingConfig) {
        context.dataStore.edit {
            it[Keys.NP_SEEKBAR_STYLE] = config.seekBarStyle.name
            it[Keys.NP_FONT_PRESET] = config.fontPreset.name
            it[Keys.NP_FONT_WEIGHT] = config.fontWeightLevel.coerceIn(300, 800)
            if (!config.customFontPath.isNullOrBlank()) {
                it[Keys.NP_CUSTOM_FONT_PATH] = config.customFontPath
            } else {
                it.remove(Keys.NP_CUSTOM_FONT_PATH)
            }
            if (!config.customFontName.isNullOrBlank()) {
                it[Keys.NP_CUSTOM_FONT_NAME] = config.customFontName
            } else {
                it.remove(Keys.NP_CUSTOM_FONT_NAME)
            }
            it[Keys.NP_LANDSCAPE_LYRICS_SIDE] = config.landscapeLyricsSide.name
            it[Keys.NP_BOTTOM_BLUR] = config.bottomBlurEnabled
        }
    }
}
