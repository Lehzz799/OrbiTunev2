package app.orbitune.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.theme.SilverBlueGlow

@Composable
fun FullLyricsScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    onSeekTo: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val s = LocalAppStrings.current
    val track = playerState.currentTrack
    val listState = rememberLazyListState()

    BackHandler(onBack = onClose)

    LaunchedEffect(lyricsState.activeLineIndex) {
        val idx = lyricsState.activeLineIndex
        if (idx >= 0 && idx < lyricsState.lines.size) {
            listState.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }

    val c1 by animateColorAsState(
        targetValue = playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) },
        label = "lyr_c1",
    )
    val c2 by animateColorAsState(
        targetValue = playerState.gradientColors.getOrElse(2) { Color(0xFF122033) },
        label = "lyr_c2",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c1, c2, Color(0xFF0A0D14))))
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("full_lyrics_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp).testTag("full_lyrics_close"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = s.closeLyricsCd, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: s.lyricsLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track?.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            when {
                lyricsState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        OrbiTuneLogoLoader(
                            size = 64.dp,
                            label = s.fetchingSyncedLyrics,
                            tint = Color.White,
                        )
                    }
                }

                lyricsState.lines.isNotEmpty() -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        itemsIndexed(lyricsState.lines, key = { idx, line -> "fl_${idx}_${line.startMs}" }) { idx, line ->
                            val isActive = idx == lyricsState.activeLineIndex
                            val isPast = idx < lyricsState.activeLineIndex
                            SyncedLyricRow(
                                line = line,
                                isActive = isActive,
                                isPast = isPast,
                                activeWordIndex = if (isActive) lyricsState.activeWordIndex else -1,
                                onClick = { onSeekTo(line.startMs) },
                            )
                        }
                    }
                }

                !lyricsState.plainFallback.isNullOrBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                    ) {
                        Text(
                            text = lyricsState.plainFallback,
                            style = MaterialTheme.typography.titleLarge,
                            lineHeight = 32.sp,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = s.lyricsUnavailable,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricRow(
    line: LyricLineUi,
    isActive: Boolean,
    isPast: Boolean,
    activeWordIndex: Int,
    onClick: () -> Unit,
) {
    val baseAlpha = when {
        isActive -> 1f
        isPast -> 0.48f
        else -> 0.56f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        if (isActive && line.words.isNotEmpty()) {
            val annotated = buildAnnotatedString {
                line.words.forEachIndexed { wIdx, word ->
                    val wordColor = when {
                        wIdx < activeWordIndex -> Color.White
                        wIdx == activeWordIndex -> SilverBlueGlow
                        else -> Color.White.copy(alpha = 0.42f)
                    }
                    withStyle(
                        SpanStyle(
                            color = wordColor,
                            fontWeight = if (wIdx <= activeWordIndex) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                    ) {
                        append(word.text)
                    }
                }
            }
            Text(
                text = annotated,
                fontSize = 26.sp,
                lineHeight = 34.sp,
            )
        } else {
            Text(
                text = line.text,
                fontSize = if (isActive) 26.sp else 21.sp,
                lineHeight = if (isActive) 34.sp else 28.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = Color.White.copy(alpha = baseAlpha),
            )
        }
    }
}
