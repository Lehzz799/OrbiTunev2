package app.orbitune.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.i18n.LocalAppStrings

private val LyricInactiveGray = Color(0xFF9EA5B3)
private val LyricGlowShadow = Shadow(
    color = Color.White.copy(alpha = 0.68f),
    offset = Offset.Zero,
    blurRadius = 14f,
)

/**
 * 1-line synced lyric strip preview inside portrait Now Playing.
 * Active word and passed words in the same active line render white with a subtle glow;
 * upcoming words render gray.
 */
@Composable
fun SingleLineSyncedLyricText(
    lyricsState: LyricsState,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val activeLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
    val lineKey = activeLine?.let { "${lyricsState.activeLineIndex}_${it.startMs}" }
        ?: if (lyricsState.isLoading) "loading" else "empty"

    AnimatedContent(
        targetState = lineKey,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
        },
        modifier = modifier,
        label = "single_line_lyric_anim",
    ) { _ ->
        when {
            lyricsState.isLoading -> {
                Text(
                    text = s.loadingSyncedLyrics,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = 14.sp,
                    color = LyricInactiveGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            activeLine != null && activeLine.words.isNotEmpty() -> {
                val annotated = buildAnnotatedString {
                    activeLine.words.forEachIndexed { wIdx, word ->
                        val isLit = wIdx <= lyricsState.activeWordIndex
                        withStyle(
                            SpanStyle(
                                color = if (isLit) Color.White else LyricInactiveGray,
                                fontWeight = fontWeight,
                                shadow = if (isLit) LyricGlowShadow else null,
                            ),
                        ) {
                            append(word.text)
                        }
                    }
                }
                Text(
                    text = annotated,
                    fontFamily = fontFamily,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            activeLine != null -> {
                Text(
                    text = activeLine.text,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = 15.sp,
                        color = Color.White,
                        shadow = LyricGlowShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            lyricsState.lines.isNotEmpty() -> {
                Text(
                    text = lyricsState.lines.first().text,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = 15.sp,
                    color = LyricInactiveGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            else -> {
                Text(
                    text = if (lyricsState.plainFallback != null) s.tapFullLyrics else s.lyricsLabel,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = 14.sp,
                    color = LyricInactiveGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Scrollable full synced lyrics panel used in both FullLyricsScreen and Apple Music-style Landscape Mode.
 * Enforces:
 * - Active word + already-passed words in the SAME active line -> white with subtle glow.
 * - Inactive words & all non-active lines (past & future) -> gray.
 * - Active line smoothly enlarges slightly.
 * - Optional frosted blur fade along the bottom edge.
 */
@Composable
fun SyncedLyricsPanel(
    lyricsState: LyricsState,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    bottomBlurEnabled: Boolean,
    blurTintColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false,
    bottomInsetPadding: Dp = 44.dp,
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()

    LaunchedEffect(lyricsState.activeLineIndex, lyricsState.lines.size) {
        val idx = lyricsState.activeLineIndex
        if (idx >= 0 && idx < lyricsState.lines.size) {
            listState.animateScrollToItem(
                index = (idx - 1).coerceAtLeast(0),
                scrollOffset = 0,
            )
        }
    }

    val fadeEdgeModifier = if (bottomBlurEnabled) {
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.82f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else {
        Modifier
    }

    Box(modifier = modifier) {
        when {
            lyricsState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(
                        size = if (compactMode) 48.dp else 64.dp,
                        label = s.fetchingSyncedLyrics,
                        tint = Color.White,
                    )
                }
            }

            lyricsState.lines.isNotEmpty() -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(fadeEdgeModifier),
                    contentPadding = PaddingValues(
                        start = if (compactMode) 12.dp else 24.dp,
                        end = if (compactMode) 12.dp else 24.dp,
                        top = if (compactMode) 12.dp else 28.dp,
                        bottom = bottomInsetPadding + 36.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode) 14.dp else 18.dp),
                ) {
                    itemsIndexed(lyricsState.lines, key = { idx, line -> "ly_${idx}_${line.startMs}" }) { idx, line ->
                        val isActive = idx == lyricsState.activeLineIndex
                        SyncedLyricLineItem(
                            line = line,
                            isActive = isActive,
                            activeWordIndex = if (isActive) lyricsState.activeWordIndex else -1,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            inactiveFontSize = if (compactMode) 17.5f else 20.5f,
                            activeFontSize = if (compactMode) 20.5f else 23.8f,
                            onClick = { onSeekTo(line.startMs) },
                        )
                    }
                }
            }

            !lyricsState.plainFallback.isNullOrBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(fadeEdgeModifier)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = if (compactMode) 14.dp else 24.dp,
                            end = if (compactMode) 14.dp else 24.dp,
                            top = 16.dp,
                            bottom = bottomInsetPadding + 36.dp,
                        ),
                ) {
                    Text(
                        text = lyricsState.plainFallback,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = if (compactMode) 18.sp else 21.sp,
                        lineHeight = if (compactMode) 27.sp else 32.sp,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = s.lyricsUnavailable,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = 16.sp,
                        color = LyricInactiveGray,
                    )
                }
            }
        }

        if (bottomBlurEnabled) {
            BottomFrostedBlurOverlay(
                tintColor = blurTintColor,
                height = if (compactMode) 56.dp else 80.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun SyncedLyricLineItem(
    line: LyricLineUi,
    isActive: Boolean,
    activeWordIndex: Int,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    inactiveFontSize: Float,
    activeFontSize: Float,
    onClick: () -> Unit,
) {
    val animatedSizeSp by animateFloatAsState(
        targetValue = if (isActive) activeFontSize else inactiveFontSize,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "lyric_line_size",
    )
    val animatedNonWordColor by animateColorAsState(
        targetValue = if (isActive) Color.White else LyricInactiveGray,
        animationSpec = tween(durationMillis = 240),
        label = "lyric_line_color",
    )
    val lineHeightSp: TextUnit = (animatedSizeSp * 1.36f).sp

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
                    // Active word AND already-passed words in the SAME active line stay white with glow;
                    // upcoming words remain gray.
                    val isLitInActiveLine = wIdx <= activeWordIndex
                    withStyle(
                        SpanStyle(
                            color = if (isLitInActiveLine) Color.White else LyricInactiveGray,
                            fontWeight = fontWeight,
                            shadow = if (isLitInActiveLine) LyricGlowShadow else null,
                        ),
                    ) {
                        append(word.text)
                    }
                }
            }
            Text(
                text = annotated,
                fontFamily = fontFamily,
                fontSize = animatedSizeSp.sp,
                lineHeight = lineHeightSp,
            )
        } else {
            Text(
                text = line.text,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = animatedSizeSp.sp,
                    lineHeight = lineHeightSp,
                    color = animatedNonWordColor,
                    shadow = if (isActive) LyricGlowShadow else null,
                ),
            )
        }
    }
}

/**
 * Aesthetic bottom frosted blur / atmospheric haze layer.
 * Uses RenderEffect blur on Android 12+ layered over a deep translucent gradient scrim.
 */
@Composable
fun BottomFrostedBlurOverlay(
    tintColor: Color,
    height: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(22.dp)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            tintColor.copy(alpha = 0.55f),
                            Color(0xFF0A0D14).copy(alpha = 0.88f),
                        ),
                    ),
                ),
        )
    }
}
