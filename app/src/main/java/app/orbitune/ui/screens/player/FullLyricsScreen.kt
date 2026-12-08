package app.orbitune.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.orbitune.core.LyricsTranslator
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.NowPlayingCoverStyle
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.MinimalTransportRow
import app.orbitune.ui.components.PlayerBottomActionBar
import app.orbitune.ui.components.PlayerVolumeBar
import app.orbitune.ui.components.StyledPlayerSeekBar
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.formatRemainingMillis
import app.orbitune.ui.components.isLightBackdropColor
import app.orbitune.ui.components.shareTrack
import app.orbitune.ui.theme.PlayerFontManager
import coil.compose.AsyncImage
import kotlin.math.roundToLong

@Composable
fun FullLyricsScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    spectrumBands: List<Float>,
    sleepTimerActive: Boolean,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onUpdateConfig: (NowPlayingConfig) -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenShareLyricCard: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val track = playerState.currentTrack

    val resolvedFont = remember(
        nowPlayingConfig.fontPreset,
        nowPlayingConfig.fontWeightLevel,
        nowPlayingConfig.customFontPath,
    ) {
        PlayerFontManager.resolveFont(context, nowPlayingConfig)
    }

    var showSyncPopup by remember { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    var shareMenuExpanded by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    val primaryTarget = playerState.gradientColors.getOrElse(0) { Color(0xFF1F3B5C) }
    val midTarget = playerState.gradientColors.getOrElse(1) { Color(0xFF3E6CA6) }
    val deepTarget = playerState.gradientColors.getOrElse(2) { Color(0xFF122033) }

    val c1 by animateColorAsState(primaryTarget, animationSpec = tween(700), label = "lyr_c1")
    val c2 by animateColorAsState(midTarget, animationSpec = tween(700), label = "lyr_c2")
    val c3 by animateColorAsState(deepTarget, animationSpec = tween(700), label = "lyr_c3")

    val useLight = remember(c1, nowPlayingConfig.nowPlayingCoverStyle) {
        nowPlayingConfig.nowPlayingCoverStyle == NowPlayingCoverStyle.FULL_BLEED_TOP && isLightBackdropColor(c1)
    }
    val inkColor = if (useLight) Color(0xFF14161B) else Color.White
    val subInkColor = inkColor.copy(alpha = 0.68f)
    val mainScale = nowPlayingConfig.mainTextScale.coerceIn(0.8f, 1.35f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (useLight) {
                    Brush.verticalGradient(listOf(c1, c2.copy(alpha = 0.94f), c1))
                } else {
                    Brush.verticalGradient(listOf(c1, c3, Color(0xFF0A0D14)))
                },
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("full_lyrics_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (lyricsState.isTranslating) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = inkColor,
                    trackColor = inkColor.copy(alpha = 0.14f),
                )
            }

            // Minimalist Scrolling Synced Lyrics Area (Ref Image 2)
            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = resolvedFont.fontFamily,
                fontWeight = resolvedFont.fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = if (useLight) c1 else c3,
                onSeekTo = onSeekTo,
                compactMode = false,
                bottomInsetPadding = 22.dp,
                isLightBackdrop = useLight,
                lyricTextScale = nowPlayingConfig.lyricTextScale,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            // Persistent Minimalist Bottom Deck (Exact Match to Ref Image 2)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
            ) {
                // Mini Track Row + Translate + Offset + More
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(inkColor.copy(alpha = 0.12f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!track?.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track!!.thumbnailUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = subInkColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onClose),
                    ) {
                        Text(
                            text = track?.title ?: s.lyricsLabel,
                            fontSize = (16f * mainScale).sp,
                            fontFamily = resolvedFont.fontFamily,
                            fontWeight = resolvedFont.fontWeight,
                            color = inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artist ?: "",
                            fontSize = (13f * mainScale).sp,
                            fontFamily = resolvedFont.fontFamily,
                            color = subInkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Translation Toggle Pill
                    IconButton(
                        onClick = {
                            onUpdateConfig(
                                nowPlayingConfig.copy(
                                    lyricsTranslationEnabled = !nowPlayingConfig.lyricsTranslationEnabled,
                                ),
                            )
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("lyrics_translate_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = s.translateLyricsTitle,
                            tint = if (nowPlayingConfig.lyricsTranslationEnabled) inkColor else inkColor.copy(alpha = 0.44f),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // Sync Offset & Quick Options
                    IconButton(
                        onClick = { showSyncPopup = true },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("lyrics_sync_offset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = s.syncOffsetTitle,
                            tint = if (nowPlayingConfig.lyricsSyncOffsetMs != 0L) inkColor else inkColor.copy(alpha = 0.56f),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { moreExpanded = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("full_lyrics_more_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = s.moreMenuCd,
                                tint = inkColor.copy(alpha = 0.78f),
                            )
                        }
                        DropdownMenu(
                            expanded = moreExpanded,
                            onDismissRequest = { moreExpanded = false },
                        ) {
                            if (lyricsState.lines.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(s.shareLyricCard) },
                                    leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
                                    onClick = {
                                        moreExpanded = false
                                        onOpenShareLyricCard()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(s.settingsCategoryLyrics) },
                                leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null) },
                                onClick = {
                                    moreExpanded = false
                                    onOpenLyricsSettings()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.customizePlayerTitle) },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                onClick = {
                                    moreExpanded = false
                                    onOpenCustomizer()
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val dur = playerState.durationMs.coerceAtLeast(1L)
                val pos = playerState.positionMs.coerceIn(0L, dur)
                StyledPlayerSeekBar(
                    style = nowPlayingConfig.seekBarStyle,
                    positionMs = pos,
                    durationMs = dur,
                    isPlaying = playerState.isPlaying,
                    spectrumBands = spectrumBands,
                    accentColor = c2,
                    inkColor = inkColor,
                    onSeekTo = onSeekTo,
                    barHeight = 26.dp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatMillis(pos),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = resolvedFont.fontFamily,
                        color = subInkColor,
                    )
                    Text(
                        text = formatRemainingMillis(pos, dur),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = resolvedFont.fontFamily,
                        color = subInkColor,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                MinimalTransportRow(
                    playerState = playerState,
                    inkColor = inkColor,
                    accentColor = c2,
                    onToggleShuffle = onToggleShuffle,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat,
                )

                Spacer(modifier = Modifier.height(8.dp))

                PlayerVolumeBar(inkColor = inkColor)

                Spacer(modifier = Modifier.height(6.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    PlayerBottomActionBar(
                        inkColor = inkColor,
                        isLyricsActive = true,
                        sleepTimerActive = sleepTimerActive,
                        onToggleLyrics = onClose,
                        onOpenQueue = onOpenQueue,
                        onOpenShare = { shareMenuExpanded = true },
                        onOpenSleepTimer = onOpenSleepTimer,
                    )
                    DropdownMenu(
                        expanded = shareMenuExpanded,
                        onDismissRequest = { shareMenuExpanded = false },
                    ) {
                        if (track != null) {
                            DropdownMenuItem(
                                text = { Text(s.shareSongLink) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    shareTrack(context, track, s)
                                },
                            )
                        }
                        if (lyricsState.lines.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(s.shareLyricCard) },
                                leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
                                onClick = {
                                    shareMenuExpanded = false
                                    onOpenShareLyricCard()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSyncPopup) {
        QuickLyricsToolsDialog(
            config = nowPlayingConfig,
            onUpdateConfig = onUpdateConfig,
            onOpenFullLyricsSettings = {
                showSyncPopup = false
                onOpenLyricsSettings()
            },
            onDismiss = { showSyncPopup = false },
        )
    }
}

@Composable
private fun QuickLyricsToolsDialog(
    config: NowPlayingConfig,
    onUpdateConfig: (NowPlayingConfig) -> Unit,
    onOpenFullLyricsSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalAppStrings.current
    val offsetSec = config.lyricsSyncOffsetMs / 1000f

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = s.syncOffsetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatLocalized(s.syncOffsetFmt, offsetSec),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Slider(
                    value = offsetSec.coerceIn(-2.0f, 2.0f),
                    onValueChange = { value ->
                        val snapped = (value * 10f).roundToLong() * 100L
                        onUpdateConfig(config.copy(lyricsSyncOffsetMs = snapped))
                    },
                    valueRange = -2.0f..2.0f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.romanizationTitle, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = config.lyricsRomanizationEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(lyricsRomanizationEnabled = it)) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${s.translationTargetLangTitle}: ${LyricsTranslator.languageLabel(config.lyricsTranslationLang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = { onUpdateConfig(config.copy(lyricsSyncOffsetMs = 0L)) },
                    ) {
                        Text(s.resetOffset)
                    }
                    Row {
                        TextButton(onClick = onOpenFullLyricsSettings) {
                            Text(s.settingsCategoryLyrics)
                        }
                        TextButton(onClick = onDismiss) {
                            Text(s.close)
                        }
                    }
                }
            }
        }
    }
}
