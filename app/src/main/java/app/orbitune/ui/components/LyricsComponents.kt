package app.orbitune.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.RepeatMode
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import kotlin.math.roundToInt

fun isLightBackdropColor(color: Color): Boolean =
    ColorUtils.calculateLuminance(color.toArgb()) > 0.42

fun formatRemainingMillis(positionMs: Long, durationMs: Long): String {
    val rem = (durationMs - positionMs).coerceAtLeast(0L)
    return "-${formatMillis(rem)}"
}

/**
 * Minimalist 1-line synced lyric preview used in Now Playing portrait.
 * Card-free: blends cleanly onto the cover-matched backdrop with adaptive light/dark contrast.
 */
@Composable
fun SingleLineSyncedLyricText(
    lyricsState: LyricsState,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    isLightBackdrop: Boolean = false,
    lyricTextScale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val activeLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
    val lineKey = activeLine?.let { "${lyricsState.activeLineIndex}_${it.startMs}" }
        ?: if (lyricsState.isLoading) "loading" else "empty"

    val inkPrimary = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val inkMuted = if (isLightBackdrop) Color(0xFF14161B).copy(alpha = 0.48f) else Color(0xFF9EA5B3)
    val activeGlow = Shadow(
        color = if (isLightBackdrop) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f),
        offset = Offset.Zero,
        blurRadius = if (isLightBackdrop) 8f else 14f,
    )
    val fontSizeSp = (15f * lyricTextScale.coerceIn(0.8f, 1.35f)).sp

    AnimatedContent(
        targetState = lineKey,
        transitionSpec = {
            (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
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
                    fontSize = (14f * lyricTextScale).sp,
                    color = inkMuted,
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
                                color = if (isLit) inkPrimary else inkMuted,
                                fontWeight = fontWeight,
                                shadow = if (isLit) activeGlow else null,
                            ),
                        ) {
                            append(word.text)
                        }
                    }
                }
                Text(
                    text = annotated,
                    fontFamily = fontFamily,
                    fontSize = fontSizeSp,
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
                        fontSize = fontSizeSp,
                        color = inkPrimary,
                        shadow = activeGlow,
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
                    fontSize = fontSizeSp,
                    color = inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            else -> {
                Text(
                    text = if (lyricsState.plainFallback != null) s.tapFullLyrics else s.lyricsLabel,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = (14f * lyricTextScale).sp,
                    color = inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Smooth minimalist synced lyrics panel (Ref Image 2 + Landscape mode):
 * - Smooth spring GPU scale + smooth color transition on active line
 * - Active word + already-passed words in active line stay lit/glowing; inactive dimmed
 * - Supports inline translated subtitle & optional romanization beneath each lyric line
 * - Top & bottom translucent atmospheric fade/blur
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
    bottomInsetPadding: Dp = 36.dp,
    isLightBackdrop: Boolean = false,
    lyricTextScale: Float = 1.0f,
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()

    LaunchedEffect(lyricsState.activeLineIndex, lyricsState.lines.size) {
        val idx = lyricsState.activeLineIndex
        if (idx >= 0 && idx < lyricsState.lines.size) {
            listState.animateScrollToItem(
                index = (idx - 1).coerceAtLeast(0),
                scrollOffset = if (idx > 0) 28 else 0,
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
                        0.0f to Color.Transparent,
                        0.07f to Color.Black,
                        0.82f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else {
        Modifier
    }

    val scaleClamped = lyricTextScale.coerceIn(0.75f, 1.45f)
    val baseFontSize = (if (compactMode) 18.5f else 23.0f) * scaleClamped
    val primaryInk = if (isLightBackdrop) Color(0xFF14161B) else Color.White
    val inactiveInk = if (isLightBackdrop) Color(0xFF14161B).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.42f)

    Box(modifier = modifier) {
        when {
            lyricsState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrbiTuneLogoLoader(
                        size = if (compactMode) 48.dp else 64.dp,
                        label = s.fetchingSyncedLyrics,
                        tint = primaryInk,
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
                        start = if (compactMode) 14.dp else 26.dp,
                        end = if (compactMode) 14.dp else 26.dp,
                        top = if (compactMode) 16.dp else 30.dp,
                        bottom = bottomInsetPadding + 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode) 14.dp else 22.dp),
                ) {
                    itemsIndexed(lyricsState.lines, key = { idx, line -> "ly_${idx}_${line.startMs}" }) { idx, line ->
                        val isActive = idx == lyricsState.activeLineIndex
                        SyncedLyricLineItem(
                            line = line,
                            isActive = isActive,
                            activeWordIndex = if (isActive) lyricsState.activeWordIndex else -1,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            baseFontSizeSp = baseFontSize,
                            primaryInk = primaryInk,
                            inactiveInk = inactiveInk,
                            isLightBackdrop = isLightBackdrop,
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
                            start = if (compactMode) 14.dp else 26.dp,
                            end = if (compactMode) 14.dp else 26.dp,
                            top = 20.dp,
                            bottom = bottomInsetPadding + 32.dp,
                        ),
                ) {
                    Text(
                        text = lyricsState.plainFallback,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = baseFontSize.sp,
                        lineHeight = (baseFontSize * 1.42f).sp,
                        color = primaryInk.copy(alpha = 0.88f),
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
                        color = inactiveInk,
                    )
                }
            }
        }

        if (bottomBlurEnabled) {
            BottomFrostedBlurOverlay(
                tintColor = blurTintColor,
                height = if (compactMode) 48.dp else 68.dp,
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
    baseFontSizeSp: Float,
    primaryInk: Color,
    inactiveInk: Color,
    isLightBackdrop: Boolean,
    onClick: () -> Unit,
) {
    val activeScale by animateFloatAsState(
        targetValue = if (isActive) 1.05f else 0.985f,
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "lyric_gpu_scale",
    )
    val animatedNonWordColor by animateColorAsState(
        targetValue = if (isActive) primaryInk else inactiveInk,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "lyric_line_color",
    )
    val glowShadow = remember(isLightBackdrop) {
        Shadow(
            color = if (isLightBackdrop) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f),
            offset = Offset.Zero,
            blurRadius = if (isLightBackdrop) 8f else 14f,
        )
    }
    val lineHeightSp: TextUnit = (baseFontSizeSp * 1.24f).sp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = activeScale
                scaleY = activeScale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp),
    ) {
        if (isActive && line.words.isNotEmpty()) {
            val annotated = buildAnnotatedString {
                line.words.forEachIndexed { wIdx, word ->
                    val isLitInActiveLine = wIdx <= activeWordIndex
                    withStyle(
                        SpanStyle(
                            color = if (isLitInActiveLine) primaryInk else inactiveInk,
                            fontWeight = fontWeight,
                            shadow = if (isLitInActiveLine) glowShadow else null,
                        ),
                    ) {
                        append(word.text)
                    }
                }
            }
            Text(
                text = annotated,
                fontFamily = fontFamily,
                fontSize = baseFontSizeSp.sp,
                lineHeight = lineHeightSp,
            )
        } else {
            Text(
                text = line.text,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = if (isActive) fontWeight else FontWeight.SemiBold,
                    fontSize = baseFontSizeSp.sp,
                    lineHeight = lineHeightSp,
                    color = animatedNonWordColor,
                    shadow = if (isActive) glowShadow else null,
                ),
            )
        }

        if (!line.romanizedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = line.romanizedText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (baseFontSizeSp * 0.62f).sp,
                lineHeight = (baseFontSizeSp * 0.80f).sp,
                color = if (isActive) primaryInk.copy(alpha = 0.68f) else inactiveInk.copy(alpha = 0.85f),
            )
        }

        if (!line.translatedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = line.translatedText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (baseFontSizeSp * 0.66f).sp,
                lineHeight = (baseFontSizeSp * 0.86f).sp,
                color = if (isActive) primaryInk.copy(alpha = 0.72f) else inactiveInk.copy(alpha = 0.82f),
            )
        }
    }
}

/**
 * Aesthetic bottom frosted blur / atmospheric haze layer.
 */
@Composable
fun BottomFrostedBlurOverlay(
    tintColor: Color,
    height: Dp = 68.dp,
    modifier: Modifier = Modifier,
) {
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(20.dp)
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
                            tintColor.copy(alpha = 0.45f),
                            tintColor.copy(alpha = 0.86f),
                        ),
                    ),
                ),
        )
    }
}

/**
 * Minimalist Apple Music-style Transport Row (Ref Images 1 & 2):
 * Clean crisp icons (Shuffle, FastRewind, Pause/Play, FastForward, Repeat/RepeatOne) without heavy circles.
 */
@Composable
fun MinimalTransportRow(
    playerState: PlayerUiState,
    inkColor: Color,
    accentColor: Color,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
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
                tint = if (playerState.shuffleEnabled) inkColor else inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(54.dp)
                .testTag("now_playing_prev"),
        ) {
            Icon(
                imageVector = Icons.Filled.FastRewind,
                contentDescription = s.previous,
                tint = inkColor,
                modifier = Modifier.size(36.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
        ) {
            if (playerState.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = inkColor,
                )
            } else {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playerState.isPlaying) s.pause else s.play,
                    tint = inkColor,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(54.dp)
                .testTag("now_playing_next"),
        ) {
            Icon(
                imageVector = Icons.Filled.FastForward,
                contentDescription = s.next,
                tint = inkColor,
                modifier = Modifier.size(36.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_repeat"),
        ) {
            Icon(
                imageVector = if (playerState.repeatMode == RepeatMode.ONE) {
                    Icons.Filled.RepeatOne
                } else {
                    Icons.Filled.Repeat
                },
                contentDescription = s.repeat,
                tint = if (playerState.repeatMode != RepeatMode.OFF) inkColor else inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Interactive hardware STREAM_MUSIC Volume slider + Bluetooth / output route badge (Ref Images 1 & 2).
 */
@Composable
fun PlayerVolumeBar(
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val audioManager = remember {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }

    fun readVolumeFraction(): Float {
        if (audioManager == null) return 0.5f
        return runCatching {
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
            cur.toFloat() / max.toFloat()
        }.getOrDefault(0.5f)
    }

    fun hasExternalBluetoothOrHeadset(): Boolean {
        if (audioManager == null) return false
        return runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
        }.getOrDefault(false)
    }

    var volumeFraction by remember { mutableFloatStateOf(readVolumeFraction()) }
    var isBluetoothOrHeadset by remember { mutableStateOf(hasExternalBluetoothOrHeadset()) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }

    DisposableEffect(audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!dragging) {
                    volumeFraction = readVolumeFraction()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                isBluetoothOrHeadset = hasExternalBluetoothOrHeadset()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                isBluetoothOrHeadset = hasExternalBluetoothOrHeadset()
            }
        }
        runCatching { audioManager?.registerAudioDeviceCallback(callback, null) }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
        }
    }

    fun applyVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        volumeFraction = clamped
        if (audioManager != null) {
            runCatching {
                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = (clamped * max).roundToInt().coerceIn(0, max)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }
    }

    val animatedVol by animateFloatAsState(
        targetValue = volumeFraction,
        animationSpec = tween(durationMillis = if (dragging) 0 else 120),
        label = "volume_fraction",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeDown,
            contentDescription = s.volumeCd,
            tint = inkColor.copy(alpha = 0.58f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        applyVolumeFraction(offset.x / barWidthPx)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            applyVolumeFraction(offset.x / barWidthPx)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            applyVolumeFraction(change.position.x / barWidthPx)
                        },
                    )
                },
        ) {
            val h = 4.dp.toPx()
            val y = (size.height - h) / 2f
            val r = h / 2f
            drawRoundRect(
                color = inkColor.copy(alpha = 0.22f),
                topLeft = Offset(0f, y),
                size = Size(size.width, h),
                cornerRadius = CornerRadius(r, r),
            )
            val fillW = (size.width * animatedVol).coerceIn(0f, size.width)
            drawRoundRect(
                color = inkColor.copy(alpha = 0.84f),
                topLeft = Offset(0f, y),
                size = Size(fillW, h),
                cornerRadius = CornerRadius(r, r),
            )
            drawCircle(
                color = inkColor,
                radius = 5.5.dp.toPx(),
                center = Offset(fillW.coerceIn(5.5.dp.toPx(), size.width - 5.5.dp.toPx()), size.height / 2f),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = s.volumeCd,
            tint = inkColor.copy(alpha = 0.58f),
            modifier = Modifier.size(18.dp),
        )
        if (isBluetoothOrHeadset) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Bluetooth,
                contentDescription = s.bluetoothAudio,
                tint = inkColor.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
        } else {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Headphones,
                contentDescription = s.deviceSpeaker,
                tint = inkColor.copy(alpha = 0.42f),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * 4-Icon Minimalist Bottom Action Bar (Ref Images 1 & 2):
 * Lyrics (with active pill when active) • Queue • Share • Sleep Timer
 */
@Composable
fun PlayerBottomActionBar(
    inkColor: Color,
    isLyricsActive: Boolean,
    sleepTimerActive: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isLyricsActive) inkColor.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(onClick = onToggleLyrics)
                .testTag(if (isLyricsActive) "full_lyrics_close" else "now_playing_lyrics_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Lyrics,
                contentDescription = if (isLyricsActive) s.closeLyricsCd else s.openFullLyricsCd,
                tint = if (isLyricsActive) inkColor else inkColor.copy(alpha = 0.62f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onOpenQueue,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_queue_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = s.openQueueCd,
                tint = inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onOpenShare,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_share_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = s.share,
                tint = inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(21.dp),
            )
        }

        IconButton(
            onClick = onOpenSleepTimer,
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_sleep_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Bedtime,
                contentDescription = s.sleepTimerTitle,
                tint = if (sleepTimerActive) inkColor else inkColor.copy(alpha = 0.65f),
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
