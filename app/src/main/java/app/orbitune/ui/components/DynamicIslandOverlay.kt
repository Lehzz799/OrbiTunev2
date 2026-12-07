package app.orbitune.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.Track
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import coil.compose.AsyncImage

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
        durationSec = 215,
        thumbnailUrl = "",
    )
    var expanded by remember { mutableStateOf(false) }

    val accent1 = Color(config.accentColorArgb)
    val accent2 = Color(config.accentSecondaryArgb)
    val textColor = Color(config.fontColorArgb)

    val backgroundBrush = when (config.style) {
        DynamicIslandStyle.IOS_CLASSIC -> Brush.linearGradient(
            listOf(Color(0xFF0A0B0E), Color(0xFF13151B)),
        )
        DynamicIslandStyle.GRADIENT_DUO -> Brush.linearGradient(
            listOf(accent1.copy(alpha = 0.92f), accent2.copy(alpha = 0.88f)),
        )
        DynamicIslandStyle.LIQUID_GLASS -> Brush.linearGradient(
            listOf(
                Color(0xE8141A26),
                accent1.copy(alpha = 0.42f),
                Color(0xE810141E),
            ),
        )
        DynamicIslandStyle.VINYL_NEON -> Brush.linearGradient(
            listOf(
                Color(0xF50B0E17),
                Color(0xF5192338),
                accent1.copy(alpha = 0.35f),
            ),
        )
    }

    val borderBrush = when (config.style) {
        DynamicIslandStyle.VINYL_NEON -> Brush.linearGradient(listOf(accent1, accent2))
        DynamicIslandStyle.LIQUID_GLASS -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.45f), accent2.copy(alpha = 0.4f)),
        )
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f)))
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

    val activeLineText = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)?.text
        ?: if (previewOnly && realTrack == null) s.diSampleLyricLine else null

    val containerModifier = if (previewOnly) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 6.dp, start = 16.dp, end = 16.dp)
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        val baseWidth = if (expanded) 390.dp else 236.dp
        val scaledWidth = (baseWidth.value * config.scale).dp

        Surface(
            modifier = Modifier
                .widthIn(max = scaledWidth)
                .then(if (expanded) Modifier.fillMaxWidth() else Modifier)
                .animateContentSize()
                .border(1.dp, borderBrush, RoundedCornerShape(if (expanded) 28.dp else 24.dp))
                .clip(RoundedCornerShape(if (expanded) 28.dp else 24.dp))
                .clickable { expanded = !expanded }
                .testTag("dynamic_island"),
            shape = RoundedCornerShape(if (expanded) 28.dp else 24.dp),
            color = Color.Transparent,
            shadowElevation = 14.dp,
        ) {
            Box(
                modifier = Modifier
                    .background(backgroundBrush)
                    .padding(horizontal = if (expanded) 16.dp else 12.dp, vertical = if (expanded) 14.dp else 8.dp),
            ) {
                AnimatedContent(targetState = expanded, label = "island_mode") { isExpanded ->
                    if (!isExpanded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (config.showVinylDisc) {
                                VinylMiniDisc(
                                    imageUrl = track.thumbnailUrl,
                                    rotation = if (playerState.isPlaying || previewOnly) vinylAngle else 0f,
                                    sizeDp = (26f * config.scale).toInt().coerceIn(22, 34),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = textColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (config.showMiniLyrics && !activeLineText.isNullOrBlank()) {
                                    Text(
                                        text = activeLineText,
                                        color = accent2,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (config.showSpectrum) {
                                SpectrumVisualizerBar(
                                    bands = spectrumBands.take(6),
                                    barColor = accent2,
                                    modifier = Modifier
                                        .width(30.dp)
                                        .height(16.dp),
                                )
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (config.showVinylDisc) {
                                    VinylMiniDisc(
                                        imageUrl = track.thumbnailUrl,
                                        rotation = if (playerState.isPlaying || previewOnly) vinylAngle else 0f,
                                        sizeDp = (48f * config.scale).toInt().coerceIn(40, 60),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        color = textColor,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        color = textColor.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (!previewOnly) {
                                    IconButton(
                                        onClick = {
                                            expanded = false
                                            onOpenNowPlaying()
                                        },
                                        modifier = Modifier.size(40.dp).testTag("dynamic_island_open_player"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInFull,
                                            contentDescription = s.diOpenPlayerCd,
                                            tint = textColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { expanded = false },
                                    modifier = Modifier.size(40.dp).testTag("dynamic_island_collapse"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = s.close,
                                        tint = textColor.copy(alpha = 0.75f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (config.showMiniLyrics && !activeLineText.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = activeLineText,
                                    color = accent2,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (config.showSpectrum) {
                                Spacer(modifier = Modifier.height(8.dp))
                                SpectrumVisualizerBar(
                                    bands = spectrumBands,
                                    barColor = accent2,
                                    secondaryColor = accent1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp),
                                )
                            }

                            val dur = if (realTrack != null) playerState.durationMs.coerceAtLeast(1L) else 215_000L
                            val pos = if (realTrack != null) playerState.positionMs.coerceIn(0L, dur) else 72_000L
                            Slider(
                                value = pos.toFloat() / dur.toFloat(),
                                onValueChange = { frac -> if (realTrack != null) onSeekTo((frac * dur).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = accent2,
                                    activeTrackColor = accent2,
                                    inactiveTrackColor = textColor.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier.fillMaxWidth().height(26.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatMillis(pos),
                                    color = textColor.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = onSkipPrevious,
                                        modifier = Modifier.size(44.dp).testTag("island_prev"),
                                    ) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = s.previous, tint = textColor)
                                    }
                                    IconButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(accent1.copy(alpha = 0.35f))
                                            .testTag("island_play_pause"),
                                    ) {
                                        Icon(
                                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (playerState.isPlaying) s.pause else s.play,
                                            tint = textColor,
                                        )
                                    }
                                    IconButton(
                                        onClick = onSkipNext,
                                        modifier = Modifier.size(44.dp).testTag("island_next"),
                                    ) {
                                        Icon(Icons.Filled.SkipNext, contentDescription = s.next, tint = textColor)
                                    }
                                }
                                Text(
                                    text = formatMillis(dur),
                                    color = textColor.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylMiniDisc(
    imageUrl: String,
    rotation: Float,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .rotate(rotation)
            .clip(CircleShape)
            .background(Color(0xFF121318))
            .border(1.5.dp, Color.White.copy(alpha = 0.32f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize(0.74f)
                    .clip(CircleShape),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
        Box(
            modifier = Modifier
                .size((sizeDp * 0.22f).dp)
                .clip(CircleShape)
                .background(Color(0xFF0A0B0E))
                .border(0.6.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        )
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
        val gap = (totalW / count) * 0.32f
        val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2f)
        val brush = Brush.verticalGradient(listOf(barColor, secondaryColor))

        bands.forEachIndexed { index, raw ->
            val level = raw.coerceIn(0.10f, 1.0f)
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
