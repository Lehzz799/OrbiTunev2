package app.orbitune.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.RepeatMode as PlayerRepeatMode
import app.orbitune.data.model.Track
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.shareTrack
import app.orbitune.ui.theme.SilverBlueGlow
import coil.compose.AsyncImage
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenFullLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onViewArtist: (Track) -> Unit,
    onViewAlbum: (Track) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val track = playerState.currentTrack
    if (track == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    // Apple Music-style animated fluid gradient from Palette artwork colors
    val targetC1 = playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) }
    val targetC2 = playerState.gradientColors.getOrElse(1) { Color(0xFF3E6CA6) }
    val targetC3 = playerState.gradientColors.getOrElse(2) { Color(0xFF122033) }

    val color1 by animateColorAsState(targetC1, animationSpec = tween(900), label = "np_c1")
    val color2 by animateColorAsState(targetC2, animationSpec = tween(900), label = "np_c2")
    val color3 by animateColorAsState(targetC3, animationSpec = tween(900), label = "np_c3")

    val fluidTransition = rememberInfiniteTransition(label = "apple_fluid_bg")
    val phase by fluidTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fluid_phase",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("now_playing_screen"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(listOf(color3, color1.copy(alpha = 0.85f), Color(0xFF0A0D14))),
            )
            val blob1Center = Offset(
                x = w * (0.35f + 0.25f * cos(phase)),
                y = h * (0.28f + 0.14f * sin(phase)),
            )
            val blob2Center = Offset(
                x = w * (0.68f + 0.22f * sin(phase * 0.8f)),
                y = h * (0.58f + 0.16f * cos(phase * 0.8f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color2.copy(alpha = 0.72f), Color.Transparent),
                    center = blob1Center,
                    radius = w * 0.75f,
                ),
                center = blob1Center,
                radius = w * 0.75f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color1.copy(alpha = 0.65f), Color.Transparent),
                    center = blob2Center,
                    radius = w * 0.80f,
                ),
                center = blob2Center,
                radius = w * 0.80f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp).testTag("now_playing_close"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = s.closePlayerCd, tint = Color.White, modifier = Modifier.size(30.dp))
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.nowPlayingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                    if (!track.album.isNullOrBlank()) {
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier.size(48.dp).testTag("now_playing_queue_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = s.openQueueCd, tint = Color.White)
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(48.dp).testTag("now_playing_more_menu"),
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = s.moreMenuCd, tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            if (!track.isLocal) {
                                DropdownMenuItem(
                                    text = { Text(if (isDownloaded) s.deleteDownload else s.download) },
                                    leadingIcon = {
                                        Icon(
                                            if (isDownloaded) Icons.Filled.DeleteOutline else Icons.Filled.Download,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        if (isDownloaded) onDeleteDownload(track.id) else onDownloadTrack(track)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(s.addToPlaylist) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onAddToPlaylist(track)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.playNext) },
                                leadingIcon = { Icon(Icons.Filled.QueuePlayNext, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onPlayNext(track)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.share) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    shareTrack(context, track, s)
                                },
                            )
                            if (!track.isLocal) {
                                DropdownMenuItem(
                                    text = { Text(s.viewArtist) },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onViewArtist(track)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(s.viewAlbum) },
                                    leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onViewAlbum(track)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(s.sleepTimerTitle) },
                                leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSleepTimer()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.equalizerTitle) },
                                leadingIcon = { Icon(Icons.Filled.Equalizer, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenEqualizer()
                                },
                            )
                        }
                    }
                }
            }

            // Cover Art
            Box(
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .shadow(24.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (track.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.thumbnailUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(84.dp),
                    )
                }
            }

            // Title, Artist, Like button, and 1-line Live Synced Lyric + Full Lyrics button
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(track) },
                        modifier = Modifier.size(48.dp).testTag("now_playing_like_button"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                            tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 1-line synced lyric strip + Full Lyrics button
                val activeLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenFullLyrics)
                        .testTag("now_playing_lyric_strip"),
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            when {
                                lyricsState.isLoading -> {
                                    Text(
                                        text = s.loadingSyncedLyrics,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.7f),
                                        maxLines = 1,
                                    )
                                }
                                activeLine != null && activeLine.words.isNotEmpty() -> {
                                    val annotated = buildAnnotatedString {
                                        activeLine.words.forEachIndexed { wIdx, w ->
                                            withStyle(
                                                SpanStyle(
                                                    color = when {
                                                        wIdx < lyricsState.activeWordIndex -> Color.White
                                                        wIdx == lyricsState.activeWordIndex -> SilverBlueGlow
                                                        else -> Color.White.copy(alpha = 0.48f)
                                                    },
                                                    fontWeight = if (wIdx <= lyricsState.activeWordIndex) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            ) {
                                                append(w.text)
                                            }
                                        }
                                    }
                                    Text(text = annotated, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                activeLine != null -> {
                                    Text(
                                        text = activeLine.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                lyricsState.lines.isNotEmpty() -> {
                                    Text(
                                        text = lyricsState.lines.first().text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = if (lyricsState.plainFallback != null) s.tapFullLyrics else s.lyricsLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Lyrics,
                            contentDescription = s.openFullLyricsCd,
                            tint = SilverBlueGlow,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Seekbar + Transport Controls
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)) {
                val dur = playerState.durationMs.coerceAtLeast(1L)
                val pos = playerState.positionMs.coerceIn(0L, dur)
                Slider(
                    value = pos.toFloat() / dur.toFloat(),
                    onValueChange = { frac -> onSeekTo((frac * dur).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("now_playing_seekbar"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatMillis(pos), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                    Text(formatMillis(dur), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                }

                if (!playerState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB4AB),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.size(48.dp).testTag("now_playing_shuffle"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = s.shuffle,
                            tint = if (playerState.shuffleEnabled) SilverBlueGlow else Color.White.copy(alpha = 0.65f),
                        )
                    }

                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.size(56.dp).testTag("now_playing_prev"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = s.previous,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("now_playing_play_pause"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playerState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp,
                                color = Color(0xFF0E1726),
                            )
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playerState.isPlaying) s.pause else s.play,
                                tint = Color(0xFF0E1726),
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.size(56.dp).testTag("now_playing_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = s.next,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.size(48.dp).testTag("now_playing_repeat"),
                    ) {
                        Icon(
                            imageVector = if (playerState.repeatMode == PlayerRepeatMode.ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                            contentDescription = s.repeat,
                            tint = if (playerState.repeatMode != PlayerRepeatMode.OFF) SilverBlueGlow else Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
    }
}
