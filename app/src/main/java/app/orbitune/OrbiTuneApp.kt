package app.orbitune

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.backup.BackupManager
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.db.OrbiTuneDatabase
import app.orbitune.data.local.LocalAudioRepository
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.playback.OrbiTuneAudioEffects
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.SpectrumAudioProcessor
import com.lehzz.unduh.MusicDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OrbiTuneApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var prefs: OrbiTunePreferences
        private set
    lateinit var database: OrbiTuneDatabase
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var localAudioRepository: LocalAudioRepository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var ytManager: YouTubeClientManager
        private set
    lateinit var musicDownloader: MusicDownloader
        private set
    lateinit var spectrumAudioProcessor: SpectrumAudioProcessor
        private set
    lateinit var audioEffects: OrbiTuneAudioEffects
        private set
    lateinit var playbackManager: PlaybackManager
        private set

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()

        prefs = OrbiTunePreferences(this)
        database = OrbiTuneDatabase.create(this)
        libraryRepository = LibraryRepository(database)
        localAudioRepository = LocalAudioRepository(this)
        backupManager = BackupManager(this, libraryRepository)

        ytManager = YouTubeClientManager()
        ytManager.wireLyricsEngine()

        musicDownloader = MusicDownloader(this)
        spectrumAudioProcessor = SpectrumAudioProcessor()
        audioEffects = OrbiTuneAudioEffects(prefs)

        playbackManager = PlaybackManager(
            context = this,
            ytManager = ytManager,
            musicDownloader = musicDownloader,
            libraryRepository = libraryRepository,
            prefs = prefs,
            spectrumProcessor = spectrumAudioProcessor,
        )

        appScope.launch {
            prefs.ytCookie.collectLatest { cookie ->
                ytManager.updateCookie(cookie)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Kontrol pemutaran musik OrbiTune"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "orbitune_playback"
        lateinit var instance: OrbiTuneApp
            private set
    }
}
