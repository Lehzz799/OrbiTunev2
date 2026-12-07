package app.orbitune.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.SyncedLyricsPanel
import app.orbitune.ui.theme.PlayerFontManager

@Composable
fun FullLyricsScreen(
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    nowPlayingConfig: NowPlayingConfig,
    onSeekTo: (Long) -> Unit,
    onOpenCustomizer: () -> Unit,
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

    BackHandler(onBack = onClose)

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
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_lyrics_close"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = s.closeLyricsCd, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: s.lyricsLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = resolvedFont.fontFamily,
                        fontWeight = resolvedFont.fontWeight,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track?.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = resolvedFont.fontFamily,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onOpenCustomizer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_lyrics_customize_button"),
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = s.customizePlayerCd, tint = Color.White)
                }
            }

            SyncedLyricsPanel(
                lyricsState = lyricsState,
                fontFamily = resolvedFont.fontFamily,
                fontWeight = resolvedFont.fontWeight,
                bottomBlurEnabled = nowPlayingConfig.bottomBlurEnabled,
                blurTintColor = c2,
                onSeekTo = onSeekTo,
                compactMode = false,
                bottomInsetPadding = 44.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}
