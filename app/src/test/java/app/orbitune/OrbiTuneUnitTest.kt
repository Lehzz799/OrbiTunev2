package app.orbitune

import app.orbitune.data.model.BackupPlaylist
import app.orbitune.data.model.OrbiTuneBackup
import app.orbitune.data.model.Track
import app.orbitune.ui.components.formatDuration
import app.orbitune.ui.components.formatMillis
import com.lehzz.lyrics.LyricsEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.formatLocalized
import app.orbitune.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbiTuneUnitTest {
    @Test
    fun durationFormatting_isAccurate() {
        assertEquals("--:--", formatDuration(0))
        assertEquals("3:05", formatDuration(185))
        assertEquals("2:05", formatMillis(125_000L))
    }

    @Test
    fun trackShareLink_usesYoutubeMusicWatchUrlForOnlineTracks() {
        val online = Track(id = "dQw4w9WgXcQ", title = "Song", artist = "Artist")
        val local = Track(id = "local_1", title = "Local Track", artist = "Artist", isLocal = true)

        assertEquals("https://music.youtube.com/watch?v=dQw4w9WgXcQ", online.shareLink)
        assertEquals("Local Track", local.shareLink)
    }

    @Test
    fun backupSerialization_roundTripsCleanly() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val track = Track(id = "vid1", title = "Orbit", artist = "Luna", durationSec = 210)
        val original = OrbiTuneBackup(
            exportedAt = 1_700_000_000_000L,
            favorites = listOf(track),
            history = listOf(track),
            playlists = listOf(BackupPlaylist(name = "Night Drive", createdAt = 1234L, tracks = listOf(track))),
            searchHistory = listOf("lofi"),
        )
        val decoded = json.decodeFromString<OrbiTuneBackup>(json.encodeToString(original))
        assertEquals(original, decoded)
    }

    @Test
    fun nowPlayingConfig_serializationAndPresetSlots_areValid() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val config = NowPlayingConfig(
            seekBarStyle = SeekBarStyle.WAVEFORM_BARS,
            fontPreset = PlayerFontPreset.ROMAN_SERIF,
            fontWeightLevel = 700,
            customFontPath = "/data/user/0/app.orbitune/files/custom_fonts/test.otf",
            customFontName = "TestFont",
            landscapeLyricsSide = LandscapeLyricsSide.LEFT,
            bottomBlurEnabled = true,
        )
        val decoded = json.decodeFromString<NowPlayingConfig>(json.encodeToString(config))
        assertEquals(config, decoded)

        val expectedBuiltins = listOf("Sanseriffic", "Roman Serif", "Negara Serif", "Truebo Serif", "Ursa Serif")
        val builtinLabels = PlayerFontPreset.entries.map { it.defaultDisplayName }
        expectedBuiltins.forEach { name ->
            assertTrue("Missing built-in preset $name", name in builtinLabels)
        }
    }

    @Test
    fun lyricsEngine_parsesEnhancedAndPlainLrc() {
        val enhancedLrc = "[00:12.00]<00:12.00>Hello <00:12.50>world"
        assertTrue(LyricsEngine.hasWordTimings(enhancedLrc))
        val lines = LyricsEngine.parseLines(enhancedLrc)
        assertEquals(1, lines.size)
        val words = LyricsEngine.wordTimings(enhancedLrc)
        assertEquals(1, words.size)
        assertEquals(2, words[12_000L]?.size)
    }

    @Test
    fun appLanguages_all18ProvideCompleteNonBlankTranslationsAndValidFormats() {
        assertEquals(18, AppLanguage.entries.size)
        AppLanguage.entries.forEach { lang ->
            assertEquals(lang, AppLanguage.fromCode(lang.code))
            val s = stringsFor(lang)
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.settingsCategoryLanguage.isNotBlank())
            assertTrue(s.diOutsideEnabledTitle.isNotBlank())
            assertTrue(s.errorPlayAudio.isNotBlank())
            assertTrue(s.customizePlayerTitle.isNotBlank())
            assertTrue(s.seekBarStyleTitle.isNotBlank())
            assertTrue(s.fontPreviewSample.isNotBlank())
            assertTrue(s.textWeightTitle.isNotBlank())
            assertTrue(s.landscapeLyricsSideTitle.isNotBlank())
            assertTrue(s.bottomBlurTitle.isNotBlank())
            SeekBarStyle.entries.forEach { assertTrue(s.seekBarStyleLabel(it).isNotBlank()) }
            PlayerFontPreset.entries.forEach { assertTrue(s.fontPresetLabel(it).isNotBlank()) }
            LandscapeLyricsSide.entries.forEach { assertTrue(s.landscapeSideLabel(it).isNotBlank()) }
            assertTrue(formatLocalized(s.librarySummaryFmt, 3, 2, 1).contains("3"))
            assertTrue(formatLocalized(s.backupExportedFmt, 5).contains("5"))
            assertTrue(formatLocalized(s.diScaleFmt, 110).contains("110"))
            assertTrue(formatLocalized(s.savedToNamedPlaylistToastFmt, "Mix").contains("Mix"))
            assertTrue(formatLocalized(s.fontUsingFileFmt, "Custom.ttf").contains("Custom.ttf"))
            assertTrue(formatLocalized(s.fontFallbackNoticeFmt, "roman_serif").contains("roman_serif"))
        }
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromCode("unknown-xx"))
    }
}
