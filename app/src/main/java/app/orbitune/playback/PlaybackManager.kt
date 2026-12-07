package app.orbitune.playback

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.RepeatMode
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrack
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lehzz.lyrics.LyricsEngine
import com.lehzz.unduh.DownloadedSong
import com.lehzz.unduh.MusicDownloader
import com.lehzz.unduh.SongRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
    val gradientColors: List<Color> = listOf(Color(0xFF1E3A5F), Color(0xFF3E6CA3), Color(0xFF14243B)),
)

class PlaybackManager(
    private val context: Context,
    private val ytManager: YouTubeClientManager,
    private val musicDownloader: MusicDownloader,
    private val libraryRepository: LibraryRepository,
    private val prefs: OrbiTunePreferences,
    val spectrumProcessor: SpectrumAudioProcessor,
    private val stringsProvider: () -> AppStrings = { IndonesianStrings },
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, throwable ->
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = throwable.localizedMessage ?: stringsProvider().errorLoadAudio,
                )
            }
        },
    )

    private var mediaController: MediaController? = null
    private var controllerInitializing = false
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var sleepTimerJob: Job? = null
    private val imageLoader = ImageLoader(context)

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsState())
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadedSong>>(emptyList())
    val downloads: StateFlow<List<DownloadedSong>> = _downloads.asStateFlow()

    private val _activeDownloads = MutableStateFlow<Map<String, DownloadTaskState>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, DownloadTaskState>> = _activeDownloads.asStateFlow()

    private var pendingTrackAfterConnect: Track? = null

    init {
        refreshDownloads()
        connectController()
        startPositionTicker()
    }

    fun refreshDownloads() {
        _downloads.value = musicDownloader.entries().reversed()
    }

    fun isDownloaded(videoId: String): Boolean = musicDownloader.isDownloaded(videoId)

    private fun connectController() {
        if (mediaController != null || controllerInitializing) return
        controllerInitializing = true
        runCatching {
            val token = SessionToken(context, ComponentName(context, OrbiTunePlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                {
                    controllerInitializing = false
                    runCatching { future.get() }
                        .onSuccess { controller ->
                            mediaController = controller
                            controller.addListener(playerListener)
                            pendingTrackAfterConnect?.let { pending ->
                                pendingTrackAfterConnect = null
                                loadAndPlayTrack(pending)
                            }
                        }
                        .onFailure { err ->
                            pendingTrackAfterConnect = null
                            _playerState.update {
                                it.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    errorMessage = err.localizedMessage ?: stringsProvider().errorPlayAudio,
                                )
                            }
                        }
                },
                ContextCompat.getMainExecutor(context),
            )
        }.onFailure { err ->
            controllerInitializing = false
            pendingTrackAfterConnect = null
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = err.localizedMessage ?: stringsProvider().errorPlayAudio,
                )
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                spectrumProcessor.clearLevels()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val dur = mediaController?.duration?.takeIf { it > 0L } ?: _playerState.value.durationMs
            _playerState.update { it.copy(isBuffering = buffering, durationMs = dur) }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = error.localizedMessage ?: stringsProvider().errorPlayAudio,
                )
            }
        }
    }

    private fun startPositionTicker() {
        scope.launch {
            while (true) {
                val mc = mediaController
                if (mc != null && _playerState.value.currentTrack != null) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L }
                        ?: (_playerState.value.currentTrack?.durationSec?.toLong()?.times(1000L) ?: 0L)
                    _playerState.update { it.copy(positionMs = pos, durationMs = dur) }
                    updateActiveLyricIndices(pos)
                }
                delay(200L)
            }
        }
    }

    fun hasNextTrack(): Boolean {
        val st = _playerState.value
        if (st.queue.isEmpty()) return false
        return when {
            st.repeatMode == RepeatMode.ALL -> true
            st.shuffleEnabled && st.queue.size > 1 -> true
            else -> st.currentIndex in 0 until (st.queue.size - 1)
        }
    }

    fun hasPreviousTrack(): Boolean {
        val st = _playerState.value
        if (st.queue.isEmpty()) return false
        return st.currentIndex > 0 || st.repeatMode == RepeatMode.ALL || st.positionMs > 3000L
    }

    fun playTrack(track: Track, autoFetchUpNext: Boolean = true) {
        _playerState.update {
            it.copy(
                queue = listOf(track),
                currentIndex = 0,
                currentTrack = track,
                errorMessage = null,
            )
        }
        loadAndPlayTrack(track)
        if (autoFetchUpNext && !track.isLocal) {
            scope.launch {
                ytManager.loadUpNext(track.id).onSuccess { next ->
                    val extras = next.items.map { it.toTrack() }.filter { it.id != track.id }
                    if (extras.isNotEmpty() && _playerState.value.currentTrack?.id == track.id) {
                        _playerState.update { state ->
                            val existingIds = state.queue.mapTo(HashSet()) { it.id }
                            val merged = state.queue + extras.filterNot { it.id in existingIds }
                            state.copy(queue = merged)
                        }
                    }
                }
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[safeIndex]
        _playerState.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = track,
                errorMessage = null,
            )
        }
        loadAndPlayTrack(track)
    }

    fun playNext(track: Track) {
        _playerState.update { st ->
            if (st.queue.isEmpty()) {
                return@update st.copy(queue = listOf(track), currentIndex = 0, currentTrack = track)
            }
            val list = st.queue.toMutableList()
            val insertAt = (st.currentIndex + 1).coerceIn(0, list.size)
            list.add(insertAt, track)
            st.copy(queue = list)
        }
        if (_playerState.value.currentTrack?.id == track.id && _playerState.value.queue.size == 1) {
            loadAndPlayTrack(track)
        }
    }

    fun addToQueue(track: Track) {
        _playerState.update { st ->
            if (st.queue.isEmpty()) {
                st.copy(queue = listOf(track), currentIndex = 0, currentTrack = track)
            } else {
                st.copy(queue = st.queue + track)
            }
        }
        if (_playerState.value.queue.size == 1) {
            loadAndPlayTrack(track)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val st = _playerState.value
        if (index !in st.queue.indices) return
        val track = st.queue[index]
        _playerState.update { it.copy(currentIndex = index, currentTrack = track, errorMessage = null) }
        loadAndPlayTrack(track)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _playerState.update { st ->
            if (fromIndex !in st.queue.indices || toIndex !in st.queue.indices || fromIndex == toIndex) return@update st
            val list = st.queue.toMutableList()
            val currentId = st.currentTrack?.id
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            val newCurrentIndex = if (currentId != null) list.indexOfFirst { it.id == currentId } else st.currentIndex
            st.copy(queue = list, currentIndex = newCurrentIndex)
        }
    }

    fun removeQueueItem(index: Int) {
        val st = _playerState.value
        if (index !in st.queue.indices) return
        val list = st.queue.toMutableList()
        val removingCurrent = index == st.currentIndex
        list.removeAt(index)
        if (list.isEmpty()) {
            mediaController?.stop()
            _playerState.value = PlayerUiState()
            _lyricsState.value = LyricsState()
            return
        }
        val newIndex = when {
            removingCurrent -> index.coerceAtMost(list.lastIndex)
            index < st.currentIndex -> st.currentIndex - 1
            else -> st.currentIndex
        }
        val nextTrack = list[newIndex]
        _playerState.update {
            it.copy(queue = list, currentIndex = newIndex, currentTrack = nextTrack)
        }
        if (removingCurrent) {
            loadAndPlayTrack(nextTrack)
        }
    }

    fun togglePlayPause() {
        val mc = mediaController ?: run {
            connectController()
            return
        }
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE || mc.mediaItemCount == 0) {
                _playerState.value.currentTrack?.let { loadAndPlayTrack(it) }
            } else {
                mc.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(target)
        _playerState.update { it.copy(positionMs = target) }
        updateActiveLyricIndices(target)
    }

    fun skipNext() {
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        val nextIndex = when {
            st.shuffleEnabled && st.queue.size > 1 -> {
                val candidates = st.queue.indices.filter { it != st.currentIndex }
                candidates.random()
            }
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL -> 0
            else -> return
        }
        jumpToQueueIndex(nextIndex)
    }

    fun skipPrevious() {
        val mc = mediaController
        if (mc != null && mc.currentPosition > 3500L) {
            seekTo(0L)
            return
        }
        val st = _playerState.value
        if (st.queue.isEmpty()) return
        val prevIndex = when {
            st.currentIndex > 0 -> st.currentIndex - 1
            st.repeatMode == RepeatMode.ALL -> st.queue.lastIndex
            else -> {
                seekTo(0L)
                return
            }
        }
        jumpToQueueIndex(prevIndex)
    }

    fun toggleShuffle() {
        _playerState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeat() {
        _playerState.update { st ->
            val next = when (st.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            st.copy(repeatMode = next)
        }
    }

    private fun handleTrackEnded() {
        if (_sleepTimerState.value.isActive && _sleepTimerState.value.finishCurrentSong) {
            cancelSleepTimer()
            mediaController?.pause()
            return
        }
        val st = _playerState.value
        if (st.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            mediaController?.play()
            return
        }
        if (hasNextTrack()) {
            skipNext()
        } else {
            _playerState.update { it.copy(isPlaying = false, positionMs = 0L) }
        }
    }

    private fun loadAndPlayTrack(track: Track) {
        val mc = mediaController
        if (mc == null) {
            pendingTrackAfterConnect = track
            connectController()
            return
        }
        playJob?.cancel()
        _playerState.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                positionMs = 0L,
                durationMs = track.durationSec * 1000L,
                errorMessage = null,
            )
        }

        extractArtworkColors(track.thumbnailUrl)
        loadLyricsForTrack(track)
        scope.launch { libraryRepository.recordHistory(track) }

        playJob = scope.launch {
            try {
                val uriResult = resolvePlayableUri(track)
                uriResult.onSuccess { uri ->
                    runCatching {
                        val metadata = MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .setAlbumTitle(track.album)
                            .apply {
                                if (track.thumbnailUrl.isNotBlank()) {
                                    setArtworkUri(Uri.parse(track.thumbnailUrl))
                                }
                            }
                            .build()

                        val mediaItem = MediaItem.Builder()
                            .setMediaId(track.id)
                            .setUri(uri)
                            .setMediaMetadata(metadata)
                            .build()

                        mc.setMediaItem(mediaItem)
                        mc.prepare()
                        mc.play()
                    }.onFailure { err ->
                        _playerState.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = err.message ?: stringsProvider().errorLoadAudio,
                            )
                        }
                    }
                }.onFailure { err ->
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = err.message ?: stringsProvider().errorLoadAudio,
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = t.message ?: stringsProvider().errorLoadAudio,
                    )
                }
            }
        }
    }

    private suspend fun resolvePlayableUri(track: Track): Result<Uri> {
        return try {
            if (track.isLocal && !track.localUri.isNullOrBlank()) {
                return Result.success(Uri.parse(track.localUri))
            }
            // ALWAYS check MusicDownloader cache first before streaming.
            val cachedFile = musicDownloader.downloadedFile(track.id)
            if (cachedFile != null && cachedFile.exists()) {
                return Result.success(Uri.fromFile(cachedFile))
            }
            val quality = prefs.audioQuality.first()
            ytManager.resolveStreamUrl(track.id, quality).map { Uri.parse(it.url) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun downloadTrack(track: Track) {
        if (track.isLocal) return
        if (_activeDownloads.value.containsKey(track.id)) return

        scope.launch {
            _activeDownloads.update {
                it + (track.id to DownloadTaskState(track.id, track.title, track.artist, 0f))
            }
            val quality: AudioQuality = prefs.audioQuality.first()
            val ref = SongRef(
                videoId = track.id,
                title = track.title,
                artist = track.artist,
                durationSeconds = track.durationSec,
            )
            val result = musicDownloader.download(
                song = ref,
                resolve = { videoId ->
                    // Always resolve fresh expiring stream URL at download time.
                    ytManager.resolveStreamUrl(videoId, quality).getOrNull()
                },
                onProgress = { downloaded, total ->
                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                    _activeDownloads.update { map ->
                        val prev = map[track.id] ?: return@update map
                        map + (track.id to prev.copy(progress = progress))
                    }
                },
            )
            result.onSuccess {
                _activeDownloads.update { it - track.id }
                refreshDownloads()
            }.onFailure { err ->
                _activeDownloads.update {
                    it + (track.id to DownloadTaskState(
                        videoId = track.id,
                        title = track.title,
                        artist = track.artist,
                        progress = 0f,
                        isFailed = true,
                        errorMessage = err.message,
                    ))
                }
                delay(2500L)
                _activeDownloads.update { it - track.id }
            }
        }
    }

    fun cancelDownload(videoId: String) {
        musicDownloader.cancel(videoId)
        _activeDownloads.update { it - videoId }
    }

    fun deleteDownload(videoId: String) {
        scope.launch {
            musicDownloader.delete(videoId)
            refreshDownloads()
        }
    }

    fun clearDownloadError(videoId: String) {
        _activeDownloads.update { it - videoId }
    }

    fun startSleepTimer(minutes: Int, finishCurrentSong: Boolean) {
        sleepTimerJob?.cancel()
        if (minutes <= 0 && !finishCurrentSong) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMillis = totalMs,
            finishCurrentSong = finishCurrentSong,
        )
        if (minutes > 0) {
            sleepTimerJob = scope.launch {
                var remaining = totalMs
                while (remaining > 0L) {
                    delay(1000L)
                    remaining = (remaining - 1000L).coerceAtLeast(0L)
                    _sleepTimerState.update { it.copy(remainingMillis = remaining) }
                }
                if (_sleepTimerState.value.finishCurrentSong && _playerState.value.isPlaying) {
                    // Wait until track ends; handled in handleTrackEnded()
                    return@launch
                }
                mediaController?.pause()
                cancelSleepTimer()
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerState.value = SleepTimerState()
    }

    private fun loadLyricsForTrack(track: Track) {
        lyricsJob?.cancel()
        if (track.isLocal) {
            _lyricsState.value = LyricsState(trackId = track.id, isLoading = false)
            return
        }
        _lyricsState.value = LyricsState(trackId = track.id, isLoading = true)
        lyricsJob = scope.launch {
            try {
                val lrc = withContext(Dispatchers.IO) {
                    LyricsEngine.getSyncedLyrics(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        durationSeconds = track.durationSec,
                    )
                }
                if (lrc.isNullOrBlank()) {
                    val ytPlain = withContext(Dispatchers.IO) {
                        LyricsEngine.youTubeLyricsFetcher?.invoke(track.id)
                    }
                    _lyricsState.value = LyricsState(
                        trackId = track.id,
                        isLoading = false,
                        plainFallback = ytPlain,
                    )
                    return@launch
                }

                val hasWords = LyricsEngine.hasWordTimings(lrc)
                val wordMap = if (hasWords) LyricsEngine.wordTimings(lrc) else emptyMap()
                val parsed = LyricsEngine.parseLines(lrc)
                val lines = parsed.map { (startMs, text) ->
                    LyricLineUi(
                        startMs = startMs,
                        text = text,
                        words = wordMap[startMs].orEmpty(),
                    )
                }.filter { it.text.isNotBlank() || it.words.isNotEmpty() }

                if (lines.isEmpty()) {
                    _lyricsState.value = LyricsState(
                        trackId = track.id,
                        isLoading = false,
                        plainFallback = LyricsEngine.stripWordTags(lrc),
                    )
                } else {
                    _lyricsState.value = LyricsState(
                        trackId = track.id,
                        isLoading = false,
                        lines = lines,
                        hasWordTimings = hasWords,
                    )
                    updateActiveLyricIndices(_playerState.value.positionMs)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _lyricsState.value = LyricsState(trackId = track.id, isLoading = false)
            }
        }
    }

    private fun updateActiveLyricIndices(positionMs: Long) {
        val state = _lyricsState.value
        val lines = state.lines
        if (lines.isEmpty()) return

        var lineIdx = -1
        for (i in lines.indices) {
            if (lines[i].startMs <= positionMs) {
                lineIdx = i
            } else {
                break
            }
        }

        var wordIdx = -1
        if (lineIdx >= 0) {
            val words = lines[lineIdx].words
            for (j in words.indices) {
                if (words[j].startMs <= positionMs) {
                    wordIdx = j
                } else {
                    break
                }
            }
        }

        if (lineIdx != state.activeLineIndex || wordIdx != state.activeWordIndex) {
            _lyricsState.update {
                it.copy(activeLineIndex = lineIdx, activeWordIndex = wordIdx)
            }
        }
    }

    private fun extractArtworkColors(url: String) {
        if (url.isBlank()) {
            _playerState.update {
                it.copy(gradientColors = listOf(Color(0xFF1F3B5C), Color(0xFF3E6CA6), Color(0xFF122033)))
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .build()
                val res = imageLoader.execute(req) as? SuccessResult ?: return@runCatching
                val bitmap = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching
                val palette = Palette.from(bitmap).generate()
                val c1 = palette.vibrantSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: 0xFF284B76.toInt()
                val c2 = palette.darkVibrantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: 0xFF1B324E.toInt()
                val c3 = palette.lightVibrantSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
                    ?: 0xFF4777B8.toInt()
                _playerState.update {
                    it.copy(gradientColors = listOf(Color(c1), Color(c3), Color(c2)))
                }
            }
        }
    }
}
