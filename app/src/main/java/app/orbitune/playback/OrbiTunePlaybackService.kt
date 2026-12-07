package app.orbitune.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.orbitune.MainActivity
import app.orbitune.OrbiTuneApp

class OrbiTunePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as? OrbiTuneApp
        val spectrumProcessor = app?.takeIf { it.isInitialized }?.spectrumAudioProcessor ?: SpectrumAudioProcessor()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(spectrumProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        if (app != null && app.isInitialized) {
            app.audioEffects.attachToSession(player.audioSessionId)
        }
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (app != null && app.isInitialized) {
                    app.audioEffects.attachToSession(audioSessionId)
                }
            }
        })

        val forwardingPlayer = object : ForwardingPlayer(player) {
            override fun isCommandAvailable(command: Int): Boolean {
                val pm = app?.takeIf { it.isInitialized }?.playbackManager
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> pm?.hasNextTrack() ?: false
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> pm?.hasPreviousTrack() ?: false
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun getAvailableCommands(): Player.Commands {
                val pm = app?.takeIf { it.isInitialized }?.playbackManager
                val base = super.getAvailableCommands().buildUpon()
                if (pm?.hasNextTrack() == true) {
                    base.add(Player.COMMAND_SEEK_TO_NEXT)
                    base.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                }
                if (pm?.hasPreviousTrack() == true) {
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    base.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                }
                return base.build()
            }

            override fun hasNextMediaItem(): Boolean =
                app?.takeIf { it.isInitialized }?.playbackManager?.hasNextTrack() ?: false

            override fun hasPreviousMediaItem(): Boolean =
                app?.takeIf { it.isInitialized }?.playbackManager?.hasPreviousTrack() ?: false

            override fun seekToNext() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipNext()
            }

            override fun seekToNextMediaItem() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipNext()
            }

            override fun seekToPrevious() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipPrevious()
            }

            override fun seekToPreviousMediaItem() {
                app?.takeIf { it.isInitialized }?.playbackManager?.skipPrevious()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
