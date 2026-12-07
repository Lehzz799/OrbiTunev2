package app.orbitune.data.db

import app.orbitune.data.model.BackupPlaylist
import app.orbitune.data.model.OrbiTuneBackup
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val db: OrbiTuneDatabase,
) {
    private val favoriteDao = db.favoriteDao()
    private val historyDao = db.historyDao()
    private val playlistDao = db.playlistDao()
    private val searchHistoryDao = db.searchHistoryDao()

    val favorites: Flow<List<Track>> =
        favoriteDao.observeAll().map { rows -> rows.map { it.toTrack() } }

    val history: Flow<List<Track>> =
        historyDao.observeRecent().map { rows -> rows.map { it.toTrack() } }

    val playlists: Flow<List<PlaylistUi>> =
        playlistDao.observePlaylists().map { rows ->
            rows.map { row ->
                PlaylistUi(
                    id = row.id,
                    name = row.name,
                    createdAt = row.createdAt,
                    trackCount = row.trackCount,
                    coverUrl = row.coverUrl,
                )
            }
        }

    val searchHistory: Flow<List<String>> =
        searchHistoryDao.observeRecent().map { rows -> rows.map { it.query } }

    fun observeIsFavorite(trackId: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(trackId)

    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?> =
        playlistDao.observePlaylist(playlistId)

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observeTracks(playlistId).map { rows -> rows.map { it.toTrack() } }

    suspend fun toggleFavorite(track: Track): Boolean {
        val exists = favoriteDao.isFavorite(track.id)
        if (exists) {
            favoriteDao.deleteById(track.id)
            return false
        } else {
            favoriteDao.upsert(track.toFavoriteEntity())
            return true
        }
    }

    suspend fun recordHistory(track: Track) {
        historyDao.upsert(track.toHistoryEntity())
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim().ifEmpty { "Playlist Baru" }
        return playlistDao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        val pos = playlistDao.nextPosition(playlistId)
        playlistDao.upsertTrack(track.toPlaylistTrackEntity(playlistId, pos))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        playlistDao.removeTrack(playlistId, trackId)
        val remaining = playlistDao.getTracks(playlistId)
        playlistDao.reorderTracks(playlistId, remaining.map { it.trackId })
    }

    suspend fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val items = playlistDao.getTracks(playlistId).toMutableList()
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        playlistDao.reorderTracks(playlistId, items.map { it.trackId })
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        searchHistoryDao.delete(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    suspend fun createBackupSnapshot(): OrbiTuneBackup {
        val favs = favoriteDao.getAll().map { it.toTrack() }
        val hist = historyDao.getAll().map { it.toTrack() }
        val search = searchHistoryDao.getAll().map { it.query }
        val pls = playlistDao.getAllPlaylists().map { pl ->
            val tracks = playlistDao.getTracks(pl.id).map { it.toTrack() }
            BackupPlaylist(name = pl.name, createdAt = pl.createdAt, tracks = tracks)
        }
        return OrbiTuneBackup(
            favorites = favs,
            history = hist,
            playlists = pls,
            searchHistory = search,
        )
    }

    suspend fun restoreBackup(backup: OrbiTuneBackup, merge: Boolean) {
        if (!merge) {
            favoriteDao.clearAll()
            historyDao.clearAll()
            playlistDao.clearAll()
            searchHistoryDao.clearAll()
        }
        val baseTime = System.currentTimeMillis()
        backup.favorites.forEachIndexed { idx, track ->
            favoriteDao.upsert(track.toFavoriteEntity(addedAt = baseTime - idx))
        }
        backup.history.forEachIndexed { idx, track ->
            historyDao.upsert(track.toHistoryEntity(playedAt = baseTime - idx))
        }
        backup.searchHistory.forEachIndexed { idx, q ->
            searchHistoryDao.upsert(SearchHistoryEntity(query = q, searchedAt = baseTime - idx))
        }
        backup.playlists.forEach { bpl ->
            val id = playlistDao.insertPlaylist(
                PlaylistEntity(name = bpl.name, createdAt = bpl.createdAt),
            )
            val entities = bpl.tracks.mapIndexed { idx, track ->
                track.toPlaylistTrackEntity(playlistId = id, position = idx)
            }
            playlistDao.upsertTracks(entities)
        }
    }
}
