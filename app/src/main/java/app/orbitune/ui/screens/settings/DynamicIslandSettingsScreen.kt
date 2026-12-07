package app.orbitune.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LyricsState
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.overlay.canDrawSystemOverlays
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.DynamicIslandOverlay
import app.orbitune.ui.theme.LocalOrbiTuneColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DynamicIslandSettingsScreen(
    prefs: OrbiTunePreferences,
    dynamicIslandConfig: DynamicIslandConfig,
    playerState: PlayerUiState,
    lyricsState: LyricsState,
    spectrumBands: List<Float>,
    bottomContentPadding: Dp,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasOverlayPerm by remember { mutableStateOf(canDrawSystemOverlays(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = canDrawSystemOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

    val accentSwatches = listOf(
        0xFF5A9DF8L,
        0xFF9AC5FFL,
        0xFF34C759L,
        0xFFFF375FL,
        0xFFFF9F0AL,
        0xFFBF5AF2L,
        0xFF64D2FFL,
        0xFFFFFFFFL,
    )
    val fontSwatches = listOf(
        0xFFFFFFFFL,
        0xFFE4EEFFL,
        0xFFFFF3C4L,
        0xFFC8F7D4L,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_dynamic_island_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.diTitle,
                subtitle = s.diSubtitle,
                onBack = onBack,
            )
        }

        // System Overlay Permission Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (hasOverlayPerm) colors.accent.copy(alpha = 0.5f) else colors.divider,
                        shape = RoundedCornerShape(22.dp),
                    ),
                shape = RoundedCornerShape(22.dp),
                color = if (hasOverlayPerm) colors.accentSoft else colors.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasOverlayPerm) Icons.Filled.CheckCircle else Icons.Filled.Layers,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.diOverlayPermTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (hasOverlayPerm) s.diOverlayPermGranted else s.diOverlayPermMissing,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    if (!hasOverlayPerm) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("di_grant_overlay_button"),
                        ) {
                            Text(s.diGrantOverlayPerm)
                        }
                    }
                }
            }
        }

        // Main Enable Toggle
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.diOutsideEnabledTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = s.diOutsideEnabledDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = dynamicIslandConfig.enabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(enabled = enabled))
                            }
                        },
                        modifier = Modifier.testTag("di_enable_switch"),
                    )
                }
            }
        }

        // Live Interactive Preview
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = s.diLivePreviewTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF141824), Color(0xFF20273B), Color(0xFF10131C)),
                                ),
                            )
                            .padding(vertical = 18.dp, horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DynamicIslandOverlay(
                            config = dynamicIslandConfig.copy(enabled = true),
                            playerState = playerState,
                            lyricsState = lyricsState,
                            spectrumBands = if (spectrumBands.any { it > 0.1f }) {
                                spectrumBands
                            } else {
                                listOf(0.35f, 0.72f, 0.55f, 0.88f, 0.48f, 0.66f, 0.42f, 0.76f)
                            },
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            onSeekTo = onSeekTo,
                            onOpenNowPlaying = {},
                            previewOnly = true,
                        )
                    }
                }
            }
        }

        // Style, Size, Colors & Toggles
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(s.diStyleSection, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DynamicIslandStyle.entries.forEach { st ->
                            FilterChip(
                                selected = dynamicIslandConfig.style == st,
                                onClick = {
                                    scope.launch {
                                        prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(style = st))
                                    }
                                },
                                label = { Text(s.islandStyleLabel(st)) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = formatLocalized(s.diScaleFmt, (dynamicIslandConfig.scale * 100).roundToInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                    )
                    Slider(
                        value = dynamicIslandConfig.scale,
                        onValueChange = { scale ->
                            scope.launch {
                                prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(scale = scale))
                            }
                        },
                        valueRange = 0.8f..1.3f,
                        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(s.diAccentPrimary, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    ColorSwatchRow(
                        swatches = accentSwatches,
                        selectedArgb = dynamicIslandConfig.accentColorArgb,
                        borderFallback = colors.divider,
                        activeRing = colors.textPrimary,
                    ) { argb ->
                        scope.launch {
                            prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(accentColorArgb = argb))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(s.diAccentSecondary, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    ColorSwatchRow(
                        swatches = accentSwatches,
                        selectedArgb = dynamicIslandConfig.accentSecondaryArgb,
                        borderFallback = colors.divider,
                        activeRing = colors.textPrimary,
                    ) { argb ->
                        scope.launch {
                            prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(accentSecondaryArgb = argb))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(s.diFontColor, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    ColorSwatchRow(
                        swatches = fontSwatches,
                        selectedArgb = dynamicIslandConfig.fontColorArgb,
                        borderFallback = colors.divider,
                        activeRing = colors.accent,
                    ) { argb ->
                        scope.launch {
                            prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(fontColorArgb = argb))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    IslandSwitchRow(s.diToggleMiniLyrics, dynamicIslandConfig.showMiniLyrics) { v ->
                        scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showMiniLyrics = v)) }
                    }
                    IslandSwitchRow(s.diToggleVinyl, dynamicIslandConfig.showVinylDisc) { v ->
                        scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showVinylDisc = v)) }
                    }
                    IslandSwitchRow(s.diToggleSpectrum, dynamicIslandConfig.showSpectrum) { v ->
                        scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showSpectrum = v)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    swatches: List<Long>,
    selectedArgb: Long,
    borderFallback: Color,
    activeRing: Color,
    onSelect: (Long) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        swatches.forEach { argb ->
            val selected = selectedArgb == argb
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) activeRing else borderFallback,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = if (argb == 0xFF000000L) Color.White else Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IslandSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
