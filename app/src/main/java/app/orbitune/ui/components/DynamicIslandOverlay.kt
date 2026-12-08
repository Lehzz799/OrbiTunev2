package app.orbitune.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.Track
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import coil.compose.AsyncImage
import kotlin.math.roundToInt

/**
 * Minimalist Dynamic Island Compose capsule & live Settings preview matching Ref Images 3, 4, 5.
 * - Collapsed pill: rounded-square artwork on left + compact spectrum bars on right
 * - Expanded default: rounded-square artwork + Title/Artist + spectrum, elapsed/bar/-remaining,
 *   centered transport + bottom-right Lyrics button
 * - Expanded + Lyrics toggled ON: hides timestamps and displays progressive white/muted lyric line
 *   above the capsule progress bar.
 */
@Composable
fun DynamicIslandOverlay(
    config: DynamicIslandConfig,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    spectrumBands: List<Float>,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenNowPlaying: () -> Unit,
    previewOnly: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val realTrack = playerState.currentTrack
    if (!previewOnly && (!config.enabled || realTrack == null)) return

    val track = realTrack ?: Track(
        id = "preview_sample",
        title = s.diSampleSongTitle,
        artist = s.diSampleSongArtist,
        durationSec = 242,
        thumbnailUrl = "",
    )
    var expanded by remember { mutableStateOf(false) }
    var showIslandLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(config.showMiniLyrics) {
        if (!config.showMiniLyrics) showIslandLyrics = false
    }
    LaunchedEffect(expanded) {
        if (!expanded) showIslandLyrics = false
    }

    val accent1 = Color(config.accentColorArgb)
    val accent2 = Color(config.accentSecondaryArgb)
    val textColor = Color(config.fontColorArgb)

    val backgroundBrush = when (config.style) {
        DynamicIslandStyle.IOS_CLASSIC -> Brush.linearGradient(
            listOf(Color(0xFF060709), Color(0xFF0B0C10)),
        )
        DynamicIslandStyle.GRADIENT_DUO -> Brush.linearGradient(
            listOf(accent1.copy(alpha = 0.94f), accent2.copy(alpha = 0.90f)),
        )
        DynamicIslandStyle.LIQUID_GLASS -> Brush.linearGradient(
            listOf(
                Color(0xF20B0D12),
                accent1.copy(alpha = 0.24f),
                Color(0xF207090D),
            ),
        )
        DynamicIslandStyle.VINYL_NEON -> Brush.linearGradient(
            listOf(
                Color(0xF7080A10),
                Color(0xF7131B2C),
                accent1.copy(alpha = 0.28f),
            ),
        )
    }

    val borderBrush = when (config.style) {
        DynamicIslandStyle.VINYL_NEON -> Brush.linearGradient(listOf(accent1, accent2))
        DynamicIslandStyle.LIQUID_GLASS -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.28f), accent2.copy(alpha = 0.24f)),
        )
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f)))
    }

    val vinylTransition = rememberInfiniteTransition(label = "vinyl_spin")
    val vinylAngle by vinylTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angle",
    )

    val cornerDp by animateDpAsState(
        targetValue = if (expanded) 28.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "island_corner",
    )
    val targetWidth by animateDpAsState(
        targetValue = ((if (expanded) 348f else 208f) * config.scale).dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "island_width",
    )

    val containerModifier = if (previewOnly) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 6.dp, start = 16.dp, end = 16.dp)
    }

    val isVinylMode = config.style == DynamicIslandStyle.VINYL_NEON && config.showVinylDisc
    val dur = if (realTrack != null) playerState.durationMs.coerceAtLeast(1L) else 242_000L
    val pos = if (realTrack != null) playerState.positionMs.coerceIn(0L, dur) else 227_000L

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = targetWidth)
                .then(if (expanded) Modifier.fillMaxWidth() else Modifier.width(targetWidth))
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                )
                .border(1.dp, borderBrush, RoundedCornerShape(cornerDp))
                .clip(RoundedCornerShape(cornerDp))
                .clickable { expanded = !expanded }
                .testTag("dynamic_island"),
            shape = RoundedCornerShape(cornerDp),
            color = Color.Transparent,
            shadowElevation = 16.dp,
        ) {
            Box(
                modifier = Modifier
                    .background(backgroundBrush)
                    .padding(
                        horizontal = if (expanded) 18.dp else 10.dp,
                        vertical = if (expanded) 16.dp else 8.dp,
                    ),
            ) {
                AnimatedContent(
                    targetState = expanded,
                    transitionSpec = {
                        fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(150))
                    },
                    label = "island_mode",
                ) { isExpanded ->
                    if (!isExpanded) {
                        // Ref Image 4: Minimalist pill with rounded-square art left + spectrum right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (config.showVinylDisc) {
                                IslandArtworkThumb(
                                    imageUrl = track.thumbnailUrl,
                                    vinylMode = isVinylMode,
                                    rotation = if ((playerState.isPlaying || previewOnly) && isVinylMode) vinylAngle else 0f,
                                    sizeDp = (28f * config.scale).toInt().coerceIn(24, 34),
                                    cornerDp = 9,
                                )
                            } else {
                                Spacer(modifier = Modifier.size(28.dp))
                            }

                            if (config.showSpectrum) {
                                SpectrumVisualizerBar(
                                    bands = spectrumBands.take(5),
                                    barColor = accent2,
                                    secondaryColor = accent1,
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(16.dp),
                                )
                            }
                        }
                    } else {
                        // Ref Images 3 & 5: Sleek expanded card
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (config.showVinylDisc) {
                                    IslandArtworkThumb(
                                        imageUrl = track.thumbnailUrl,
                                        vinylMode = isVinylMode,
                                        rotation = if ((playerState.isPlaying || previewOnly) && isVinylMode) vinylAngle else 0f,
                                        sizeDp = (48f * config.scale).toInt().coerceIn(40, 56),
                                        cornerDp = 12,
                                        modifier = if (!previewOnly) {
                                            Modifier
                                                .clickable {
                                                    expanded = false
                                                    onOpenNowPlaying()
                                                }
                                                .testTag("dynamic_island_open_player")
                                        } else {
                                            Modifier
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (!previewOnly) {
                                                Modifier.clickable {
                                                    expanded = false
                                                    onOpenNowPlaying()
                                                }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Text(
                                        text = track.title,
                                        color = textColor,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        color = textColor.copy(alpha = 0.68f),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (config.showSpectrum) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    SpectrumVisualizerBar(
                                        bands = spectrumBands.take(5),
                                        barColor = accent2,
                                        secondaryColor = accent1,
                                        modifier = Modifier
                                            .width(30.dp)
                                            .height(20.dp),
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = showIslandLyrics && config.showMiniLyrics,
                                transitionSpec = {
                                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                                },
                                label = "island_lyrics_toggle",
                            ) { lyricsOpen ->
                                if (lyricsOpen) {
                                    // Ref Image 5: Progressive 1-line synced lyric above capsule seekbar
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        IslandProgressiveLyricLine(
                                            lyricsState = lyricsState,
                                            positionMs = pos,
                                            sampleLyric = s.diSampleLyricLine,
                                            fallbackText = lyricsState.plainFallback?.lineSequence()?.firstOrNull()
                                                ?: s.lyricsUnavailable,
                                            litColor = textColor,
                                            mutedColor = textColor.copy(alpha = 0.36f),
                                            previewOnly = previewOnly && realTrack == null,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        IslandCapsuleSeekBar(
                                            positionMs = pos,
                                            durationMs = dur,
                                            activeColor = if (config.style == DynamicIslandStyle.IOS_CLASSIC) textColor else accent2,
                                            trackColor = textColor.copy(alpha = 0.22f),
                                            onSeekTo = { if (realTrack != null) onSeekTo(it) },
                                        )
                                    }
                                } else {
                                    // Ref Image 3: elapsed | capsule seekbar | -remaining
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = formatMillis(pos),
                                            color = textColor.copy(alpha = 0.64f),
                                            fontSize = 11.5.sp,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        IslandCapsuleSeekBar(
                                            positionMs = pos,
                                            durationMs = dur,
                                            activeColor = if (config.style == DynamicIslandStyle.IOS_CLASSIC) textColor else accent2,
                                            trackColor = textColor.copy(alpha = 0.22f),
                                            onSeekTo = { if (realTrack != null) onSeekTo(it) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = formatRemainingMillis(pos, dur),
                                            color = textColor.copy(alpha = 0.64f),
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Bottom row: centered transport + bottom-right Lyrics icon (Ref Images 3 & 5)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(modifier = Modifier.size(40.dp))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = onSkipPrevious,
                                        modifier = Modifier.size(42.dp).testTag("island_prev"),
                                    ) {
                                        Icon(
                                            Icons.Filled.SkipPrevious,
                                            contentDescription = s.previous,
                                            tint = textColor,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .testTag("island_play_pause"),
                                    ) {
                                        Icon(
                                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (playerState.isPlaying) s.pause else s.play,
                                            tint = textColor,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = onSkipNext,
                                        modifier = Modifier.size(42.dp).testTag("island_next"),
                                    ) {
                                        Icon(
                                            Icons.Filled.SkipNext,
                                            contentDescription = s.next,
                                            tint = textColor,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                if (config.showMiniLyrics) {
                                    IconButton(
                                        onClick = { showIslandLyrics = !showIslandLyrics },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("dynamic_island_lyrics_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lyrics,
                                            contentDescription = s.lyricsLabel,
                                            tint = if (showIslandLyrics) textColor else textColor.copy(alpha = 0.56f),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(40.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandProgressiveLyricLine(
    lyricsState: LyricsState,
    positionMs: Long,
    sampleLyric: String,
    fallbackText: String,
    litColor: Color,
    mutedColor: Color,
    previewOnly: Boolean,
) {
    if (previewOnly && lyricsState.lines.isEmpty()) {
        val cut = (sampleLyric.length * 0.72f).roundToInt().coerceIn(0, sampleLyric.length)
        val previewAnnotated = buildAnnotatedString {
            withStyle(SpanStyle(color = litColor, fontWeight = FontWeight.Bold)) {
                append(sampleLyric.substring(0, cut))
            }
            withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Bold)) {
                append(sampleLyric.substring(cut))
            }
        }
        Text(
            text = previewAnnotated,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }

    val activeIdx = lyricsState.activeLineIndex
    val activeLine = lyricsState.lines.getOrNull(activeIdx) ?: lyricsState.lines.firstOrNull()
    if (activeLine == null) {
        Text(
            text = fallbackText,
            color = mutedColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }

    if (activeIdx < 0) {
        Text(
            text = activeLine.text,
            color = mutedColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }

    val annotated = if (activeLine.words.isNotEmpty()) {
        buildAnnotatedString {
            activeLine.words.forEachIndexed { wIdx, w ->
                withStyle(
                    SpanStyle(
                        color = if (wIdx <= lyricsState.activeWordIndex) litColor else mutedColor,
                        fontWeight = FontWeight.Bold,
                    ),
                ) {
                    append(w.text)
                }
            }
        }
    } else {
        val text = activeLine.text
        val nextStart = lyricsState.lines.getOrNull(activeIdx + 1)?.startMs ?: (activeLine.startMs + 4200L)
        val spanMs = (nextStart - activeLine.startMs).coerceIn(800L, 9000L)
        val frac = ((positionMs - activeLine.startMs).toFloat() / spanMs.toFloat()).coerceIn(0.08f, 1.0f)
        val cut = (text.length * frac).roundToInt().coerceIn(0, text.length)
        buildAnnotatedString {
            if (cut > 0) {
                withStyle(SpanStyle(color = litColor, fontWeight = FontWeight.Bold)) {
                    append(text.substring(0, cut))
                }
            }
            if (cut < text.length) {
                withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Bold)) {
                    append(text.substring(cut))
                }
            }
        }
    }

    Text(
        text = annotated,
        fontSize = 13.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun IslandCapsuleSeekBar(
    positionMs: Long,
    durationMs: Long,
    activeColor: Color,
    trackColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val frac = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeDur) {
                detectTapGestures { offset ->
                    val targetFrac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    onSeekTo((targetFrac * safeDur).toLong())
                }
            }
            .pointerInput(safeDur) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val targetFrac = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                    onSeekTo((targetFrac * safeDur).toLong())
                }
            },
    ) {
        val barH = 4.dp.toPx()
        val y = (size.height - barH) / 2f
        val r = barH / 2f
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, y),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(r, r),
        )
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(0f, y),
            size = Size((size.width * frac).coerceIn(0f, size.width), barH),
            cornerRadius = CornerRadius(r, r),
        )
    }
}

@Composable
private fun IslandArtworkThumb(
    imageUrl: String,
    vinylMode: Boolean,
    rotation: Float,
    sizeDp: Int,
    cornerDp: Int,
    modifier: Modifier = Modifier,
) {
    val shape = if (vinylMode) CircleShape else RoundedCornerShape(cornerDp.dp)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .then(if (vinylMode) Modifier.rotate(rotation) else Modifier)
            .clip(shape)
            .background(Color(0xFF1A1C22)),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = if (vinylMode) Modifier.fillMaxSize(0.76f).clip(CircleShape) else Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size((sizeDp * 0.45f).dp),
            )
        }
        if (vinylMode) {
            Box(
                modifier = Modifier
                    .size((sizeDp * 0.22f).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0B0E))
                    .border(0.6.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}

@Composable
fun SpectrumVisualizerBar(
    bands: List<Float>,
    barColor: Color,
    secondaryColor: Color = barColor.copy(alpha = 0.65f),
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val count = bands.size.coerceAtLeast(1)
        val totalW = size.width
        val gap = (totalW / count) * 0.36f
        val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2.2f)
        val brush = Brush.verticalGradient(listOf(barColor, secondaryColor))

        bands.forEachIndexed { index, raw ->
            val level = raw.coerceIn(0.18f, 1.0f)
            val barH = size.height * level
            val x = index * (barW + gap)
            val y = (size.height - barH) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
