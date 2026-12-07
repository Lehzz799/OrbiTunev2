package app.orbitune.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orbitune.data.model.LandscapeLyricsSide
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.PlayerFontPreset
import app.orbitune.data.model.SeekBarStyle
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.PlayerFontManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingCustomizerBottomSheet(
    prefs: OrbiTunePreferences,
    config: NowPlayingConfig,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = s.customizePlayerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                TextButton(onClick = onDismiss) {
                    Text(s.close)
                }
            }

            NowPlayingCustomizerSections(
                prefs = prefs,
                config = config,
            )
        }
    }
}

@Composable
fun NowPlayingCustomizerSections(
    prefs: OrbiTunePreferences,
    config: NowPlayingConfig,
) {
    val context = LocalContext.current
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var pendingFontTarget by remember { mutableStateOf<PlayerFontPreset?>(null) }
    var fontReloadVersion by remember { mutableIntStateOf(0) }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val targetPreset = pendingFontTarget
        pendingFontTarget = null
        if (uri == null) return@rememberLauncherForActivityResult
        PlayerFontManager.importCustomFont(context, uri, targetPreset)
            .onSuccess { imported ->
                fontReloadVersion++
                scope.launch {
                    val updated = if (targetPreset != null && targetPreset != PlayerFontPreset.CUSTOM) {
                        config.copy(fontPreset = targetPreset)
                    } else {
                        config.copy(
                            fontPreset = PlayerFontPreset.CUSTOM,
                            customFontPath = imported.path,
                            customFontName = imported.displayName,
                        )
                    }
                    prefs.updateNowPlayingConfig(updated)
                }
                Toast.makeText(
                    context,
                    formatLocalized(s.fontImportSuccessFmt, imported.displayName),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            .onFailure {
                Toast.makeText(context, s.fontImportFailed, Toast.LENGTH_LONG).show()
            }
    }

    fun launchFontPickerFor(target: PlayerFontPreset?) {
        pendingFontTarget = target
        fontPickerLauncher.launch(
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-opentype",
                "application/octet-stream",
                "*/*",
            ),
        )
    }

    // 1. SeekBar Style Selector
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = s.seekBarStyleTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SeekBarStyle.entries.forEach { style ->
                val selected = config.seekBarStyle == style
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            scope.launch { prefs.updateNowPlayingConfig(config.copy(seekBarStyle = style)) }
                        }
                        .testTag("seekbar_style_${style.name.lowercase()}"),
                    color = if (selected) colors.accentSoft else colors.surfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = s.seekBarStyleLabel(style),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF141B29))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            StyledPlayerSeekBar(
                                style = style,
                                positionMs = 62_000L,
                                durationMs = 150_000L,
                                isPlaying = false,
                                spectrumBands = emptyList(),
                                onSeekTo = {},
                                interactive = false,
                                barHeight = 22.dp,
                            )
                        }
                    }
                }
            }
        }
    }

    HorizontalDivider(color = colors.divider)

    // 2. Text Weight Setting (Ketebalan Teks)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FormatSize, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = s.textWeightTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
            }
            Text(
                text = "${s.fontWeightLabel(config.fontWeightLevel)} (${config.fontWeightLevel})",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerFontManager.supportedWeightLevels.forEach { weightVal ->
                val selected = config.fontWeightLevel == weightVal
                FilterChip(
                    selected = selected,
                    onClick = {
                        scope.launch { prefs.updateNowPlayingConfig(config.copy(fontWeightLevel = weightVal)) }
                    },
                    label = { Text(s.fontWeightLabel(weightVal)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accent,
                    ),
                    modifier = Modifier.testTag("font_weight_$weightVal"),
                )
            }
        }
    }

    HorizontalDivider(color = colors.divider)

    // 3. Player & Lyrics Font Selector (Built-in 5 fonts + Default + Custom .ttf/.otf) with Live Preview
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = s.playerFontTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
        )

        PlayerFontPreset.entries.forEach { preset ->
            val selected = config.fontPreset == preset
            val resolved = remember(preset, config.fontWeightLevel, config.customFontPath, fontReloadVersion) {
                PlayerFontManager.resolveFont(
                    context = context,
                    preset = preset,
                    weightLevel = config.fontWeightLevel,
                    customFontPath = config.customFontPath,
                )
            }
            val isBuiltinSpecial = preset.resKey != null

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) colors.accent else colors.divider,
                        shape = RoundedCornerShape(18.dp),
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        if (preset == PlayerFontPreset.CUSTOM && config.customFontPath.isNullOrBlank()) {
                            launchFontPickerFor(PlayerFontPreset.CUSTOM)
                        } else {
                            scope.launch { prefs.updateNowPlayingConfig(config.copy(fontPreset = preset)) }
                        }
                    }
                    .testTag("font_preset_${preset.name.lowercase()}"),
                color = if (selected) colors.accentSoft else colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.fontPresetLabel(preset),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            val statusText = when {
                                preset == PlayerFontPreset.CUSTOM && !config.customFontName.isNullOrBlank() ->
                                    formatLocalized(s.fontUsingFileFmt, config.customFontName)
                                preset == PlayerFontPreset.CUSTOM ->
                                    s.fontPickCustomAction
                                isBuiltinSpecial && resolved.hasInstalledAsset ->
                                    s.fontInstalledBadge
                                isBuiltinSpecial ->
                                    formatLocalized(s.fontFallbackNoticeFmt, preset.resKey.orEmpty())
                                else -> null
                            }
                            if (!statusText.isNullOrBlank()) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (resolved.hasInstalledAsset) colors.accent else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (preset == PlayerFontPreset.CUSTOM || (isBuiltinSpecial && !resolved.hasInstalledAsset)) {
                                OutlinedButton(
                                    onClick = { launchFontPickerFor(preset) },
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (preset == PlayerFontPreset.CUSTOM) s.fontPickCustomAction else s.fontAssignToPresetAction,
                                        fontSize = 11.sp,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Individual live font preview text
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.background.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = s.fontPreviewSample,
                            fontFamily = resolved.fontFamily,
                            fontWeight = resolved.fontWeight,
                            fontSize = 16.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(color = colors.divider)

    // 4. Landscape Lyrics Side (Apple Music Style)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = s.landscapeLyricsSideTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LandscapeLyricsSide.entries.forEach { side ->
                val selected = config.landscapeLyricsSide == side
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            scope.launch { prefs.updateNowPlayingConfig(config.copy(landscapeLyricsSide = side)) }
                        }
                        .testTag("landscape_side_${side.name.lowercase()}"),
                    color = if (selected) colors.accentSoft else colors.surfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                            contentDescription = null,
                            tint = if (selected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = s.landscapeSideLabel(side),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    // 5. Bottom Blur Toggle
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.BlurOn, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = s.bottomBlurTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.bottomBlurDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = config.bottomBlurEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { prefs.updateNowPlayingConfig(config.copy(bottomBlurEnabled = enabled)) }
                },
                modifier = Modifier.testTag("bottom_blur_switch"),
            )
        }
    }
}
