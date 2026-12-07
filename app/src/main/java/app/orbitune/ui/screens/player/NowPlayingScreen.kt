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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.RepeatMode as PlayerRepeatMode
import app.orbitune.data.model.Track
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.BottomFrostedBlurOverlay
import app.orbitune.ui.components.SingleLineSyncedLyricText
import app.orbitune.ui.components.StyledPlayerSeekBar
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.shareTrack
import app.orbitune.ui.theme.PlayerFontManager
import app.orbitune.ui.theme.SilverBlueGlow
import coil.compose.AsyncImage
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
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
    onOpenCustomizer: () -> Unit,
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
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    val resolvedFont = remember(
        nowPlayingConfig.fontPreset,
        nowPlayingConfig.fontWeightLevel,
        nowPlayingConfig.customFontPath,
    ) {
        PlayerFontManager.resolveFont(context, nowPlayingConfig)
    }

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

        // Aesthetic frosted blur at bottom edge of Now Playing
        if (nowPlayingConfig.bottomBlurEnabled) {
            BottomFrostedBlurOverlay(
                tintColor = color3,
                height = 72.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isLandscape) 20.dp else 22.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Bar
                NowPlayingTopBar(
                    albumName = track.album,
                    fontFamily = resolvedFont.fontFamily,
                    track = track,
                    isDownloaded = isDownloaded,
                    menuExpanded = menuExpanded,
                    onMenuExpandedChange = { menuExpanded = it },
                    onClose = onClose,
                    onOpenCustomizer = onOpenCustomizer,
                    onOpenQueue = onOpenQueue,
                    onDownloadTrack = onDownloadTrack,
                    onDeleteDownload = onDeleteDownload,
                    onAddToPlaylist = onAddToPlaylist,
                    onPlayNext = onPlayNext,
                    onViewArtist = onViewArtist,
                    onViewAlbum = onViewAlbum,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onOpenEqualizer = onOpenEqualizer,
                )

                if (isLandscape) {
                    // Apple Music-style Dual-Pane Landscape Mode
                    LandscapeNowPlayingBody(
                        track = track,
                        playerState = playerState,
                        lyricsState = lyricsState,
                        nowPlayingConfig = nowPlayingConfig,
                        spectrumBands = spectrumBands,
                        fontFamily = resolvedFont.fontFamily,
                        fontWeight = resolvedFont.fontWeight,
                        isFavorite = isFavorite,
                        blurTintColor = color3,
                        onToggleFavorite = { onToggleFavorite(track) },
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 4.dp, bottom = 6.dp),
                    )
                } else {
                    // Polished Portrait Mode
                    PortraitNowPlayingBody(
                        track = track,
                        playerState = playerState,
                        lyricsState = lyricsState,
                        nowPlayingConfig = nowPlayingConfig,
                        spectrumBands = spectrumBands,
                        fontFamily = resolvedFont.fontFamily,
                        fontWeight = resolvedFont.fontWeight,
                        isFavorite = isFavorite,
                        onToggleFavorite = { onToggleFavorite(track) },
                        onOpenFullLyrics = onOpenFullLyrics,
                        onOpenCustomizer = onOpenCustomizer,
                        onOpenEqualizer = onOpenEqualizer,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTopBar(
    albumName: String?,
    fontFamily: FontFamily,
    track: Track,
    isDownloaded: Boolean,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onOpenCustomizer: () -> Unit,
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
    val context = LocalContext.current
    val s = LocalAppStrings.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_close"),
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = s.closePlayerCd,
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        ) {
            Text(
                text = s.nowPlayingBadge,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = fontFamily,
                color = Color.White.copy(alpha = 0.68f),
                letterSpacing = 1.sp,
            )
            if (!albumName.isNullOrBlank()) {
                Text(
                    text = albumName,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = fontFamily,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenCustomizer,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_customize_button"),
            ) {
                Icon(Icons.Filled.Tune, contentDescription = s.customizePlayerCd, tint = Color.White)
            }

            IconButton(
                onClick = onOpenQueue,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_queue_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = s.openQueueCd, tint = Color.White)
            }

            Box {
                IconButton(
                    onClick = { onMenuExpandedChange(true) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_more_menu"),
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = s.moreMenuCd, tint = Color.White)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onMenuExpandedChange(false) },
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
                                onMenuExpandedChange(false)
                                if (isDownloaded) onDeleteDownload(track.id) else onDownloadTrack(track)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(s.addToPlaylist) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            onAddToPlaylist(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(s.playNext) },
                        leadingIcon = { Icon(Icons.Filled.QueuePlayNext, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            onPlayNext(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(s.share) },
                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            shareTrack(context, track, s)
                        },
                    )
                    if (!track.isLocal) {
                        DropdownMenuItem(
                            text = { Text(s.viewArtist) },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            onClick = {
                                onMenuExpandedChange(false)
                                onViewArtist(track)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(s.viewAlbum) },
                            leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                            onClick = {
                                onMenuExpandedChange(false)
                                onViewAlbum(track)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(s.customizePlayerTitle) },
                        leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            onOpenCustomizer()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(s.sleepTimerTitle) },
                        leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            onOpenSleepTimer()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(s.equalizerTitle) },
                        leadingIcon = { Icon(Icons.Filled.Equalizer, contentDescription = null) },
                        onClick = {
                            onMenuExpandedChange(false)
                            onOpenEqualizer()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PortraitNowPlayingBody(
    track: Track,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Column(
        modifier = modifier.padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        // Artwork
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 8.dp)
                .widthIn(max = 310.dp)
                .sizeIn(maxHeight = 310.dp)
                .fillMaxWidth(0.82f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            TrackCoverCard(
                track = track,
                cornerRadius = 26.dp,
                iconSize = 80.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Song Info + Separate 1-Line Lyric Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = fontFamily,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_like_button"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                        tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 1-line live lyric preview strip (distinct from the dedicated Lyrics button below)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenFullLyrics)
                    .testTag("now_playing_lyric_strip"),
                color = Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    SingleLineSyncedLyricText(
                        lyricsState = lyricsState,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Seekbar + Transport + Dedicated Action Pills (Lyrics button separate!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
        ) {
            val dur = playerState.durationMs.coerceAtLeast(1L)
            val pos = playerState.positionMs.coerceIn(0L, dur)

            StyledPlayerSeekBar(
                style = nowPlayingConfig.seekBarStyle,
                positionMs = pos,
                durationMs = dur,
                isPlaying = playerState.isPlaying,
                spectrumBands = spectrumBands,
                onSeekTo = onSeekTo,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatMillis(pos),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Text(
                    formatMillis(dur),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }

            if (!playerState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = playerState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFB4AB),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            TransportControlsRow(
                playerState = playerState,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
                playButtonSize = 68.dp,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Dedicated Bottom Action Bar (Separate Lyrics Button, Customize Style/Font, Equalizer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenFullLyrics)
                        .testTag("now_playing_lyrics_button"),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lyrics,
                            contentDescription = s.openFullLyricsCd,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = s.lyricsLabel,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenCustomizer)
                        .testTag("now_playing_customize_pill"),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.12f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = s.customizePlayerCd,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = s.customizePlayerTitle,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenEqualizer)
                        .testTag("now_playing_eq_button"),
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = s.equalizerTitle,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeNowPlayingBody(
    track: Track,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isFavorite: Boolean,
    blurTintColor: Color,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infoPane: @Composable (Modifier) -> Unit = { paneModifier ->
        LandscapeSongInfoPane(
            track = track,
            playerState = playerState,
            nowPlayingConfig = nowPlayingConfig,
            spectrumBands = spectrumBands,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onSeekTo = onSeekTo,
            onToggleShuffle = onToggleShuffle,
            onSkipPrevious = onSkipPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onCycleRepeat = onCycleRepeat,
            modifier = paneModifier,
        )
    }

    val lyricsPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Surface(
            modifier = paneModifier
                .fillMaxHeight()
                .testTag("now_playing_landscape_lyrics"),
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.07f),
        ) {
            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = blurTintColor,
                onSeekTo = onSeekTo,
                compactMode = true,
                bottomInsetPadding = 28.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    Row(
        modifier = modifier.testTag("now_playing_landscape_layout"),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (nowPlayingConfig.landscapeLyricsSide == LandscapeLyricsSide.LEFT) {
            lyricsPane(Modifier.weight(0.54f))
            infoPane(Modifier.weight(0.46f))
        } else {
            infoPane(Modifier.weight(0.46f))
            lyricsPane(Modifier.weight(0.54f))
        }
    }
}

@Composable
private fun LandscapeSongInfoPane(
    track: Track,
    playerState: PlayerUiState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Upper section: Artwork + Song title & artist beside or centered depending on available height
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            contentAlignment = Alignment.Center,
        ) {
            val availableHeight = maxHeight
            val compactLandscape = availableHeight < 170.dp
            if (compactLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TrackCoverCard(
                        track = track,
                        cornerRadius = 18.dp,
                        iconSize = 40.dp,
                        modifier = Modifier
                            .size(availableHeight.coerceIn(84.dp, 140.dp))
                            .aspectRatio(1f),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = fontFamily,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                            tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val coverSize = (availableHeight - 66.dp).coerceIn(96.dp, 240.dp)
                    TrackCoverCard(
                        track = track,
                        cornerRadius = 22.dp,
                        iconSize = 52.dp,
                        modifier = Modifier.size(coverSize),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = fontFamily,
                                fontWeight = fontWeight,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = fontFamily,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) s.removeFromFavoritesCd else s.likeSongCd,
                                tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Bottom controls section: Seekbar + Transport buttons
        Column(modifier = Modifier.fillMaxWidth()) {
            val dur = playerState.durationMs.coerceAtLeast(1L)
            val pos = playerState.positionMs.coerceIn(0L, dur)
            StyledPlayerSeekBar(
                style = nowPlayingConfig.seekBarStyle,
                positionMs = pos,
                durationMs = dur,
                isPlaying = playerState.isPlaying,
                spectrumBands = spectrumBands,
                onSeekTo = onSeekTo,
                barHeight = 30.dp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatMillis(pos),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Text(
                    formatMillis(dur),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = fontFamily,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            TransportControlsRow(
                playerState = playerState,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
                playButtonSize = 56.dp,
            )
        }
    }
}

@Composable
private fun TrackCoverCard(
    track: Track,
    cornerRadius: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .shadow(22.dp, RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(cornerRadius)),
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
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun TransportControlsRow(
    playerState: PlayerUiState,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    playButtonSize: Dp,
) {
    val s = LocalAppStrings.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_shuffle"),
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = s.shuffle,
                tint = if (playerState.shuffleEnabled) SilverBlueGlow else Color.White.copy(alpha = 0.65f),
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(52.dp)
                .testTag("now_playing_prev"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = s.previous,
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(playButtonSize)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
        ) {
            if (playerState.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 3.dp,
                    color = Color(0xFF0E1726),
                )
            } else {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playerState.isPlaying) s.pause else s.play,
                    tint = Color(0xFF0E1726),
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(52.dp)
                .testTag("now_playing_next"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = s.next,
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_repeat"),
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
