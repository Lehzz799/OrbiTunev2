package app.orbitune

import app.orbitune.data.model.BackupPlaylist
import app.orbitune.data.model.OrbiTuneBackup
import app.orbitune.data.model.Track
import app.orbitune.ui.components.formatDuration
import app.orbitune.ui.components.formatMillis
import com.lehzz.lyrics.LyricsEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
    fun lyricsEngine_parsesEnhancedAndPlainLrc() {
        val enhancedLrc = "[00:12.00]<00:12.00>Hello <00:12.50>world"
        assertTrue(LyricsEngine.hasWordTimings(enhancedLrc))
        val lines = LyricsEngine.parseLines(enhancedLrc)
        assertEquals(1, lines.size)
        val words = LyricsEngine.wordTimings(enhancedLrc)
        assertEquals(1, words.size)
        assertEquals(2, words[12_000L]?.size)
    }
}
