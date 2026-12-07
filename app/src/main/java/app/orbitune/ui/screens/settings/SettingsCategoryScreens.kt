package app.orbitune.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.data.backup.BackupManager
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.EqualizerState
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.AppLanguage
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import app.orbitune.ui.components.NowPlayingCustomizerSections
import app.orbitune.ui.theme.LocalOrbiTuneColors
import kotlinx.coroutines.launch

@Composable
internal fun SettingsSubpageHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_subpage_back"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = s.back,
                tint = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
fun ViewSettingsScreen(
    prefs: OrbiTunePreferences,
    themeMode: AppThemeMode,
    nowPlayingConfig: NowPlayingConfig,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_view_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryView,
                subtitle = s.viewSettingsDesc,
                onBack = onBack,
            )
        }

        items(AppThemeMode.entries) { mode ->
            val selected = mode == themeMode
            val swatchPrimary = when (mode) {
                AppThemeMode.WHITE -> Color(0xFFFFFFFF)
                AppThemeMode.CHARCOAL -> Color(0xFF252830)
                AppThemeMode.DARK_ORIGINAL -> Color(0xFF101216)
                AppThemeMode.AMOLED -> Color(0xFF000000)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) colors.accent else colors.divider,
                        shape = RoundedCornerShape(22.dp),
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { scope.launch { prefs.setThemeMode(mode) } }
                    .testTag("theme_option_${mode.name.lowercase()}"),
                shape = RoundedCornerShape(22.dp),
                color = if (selected) colors.accentSoft else colors.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(swatchPrimary)
                            .border(1.5.dp, colors.divider, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.themeLabel(mode),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = s.themeSubtitle(mode),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = s.customizePlayerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                NowPlayingCustomizerSections(
                    prefs = prefs,
                    config = nowPlayingConfig,
                )
            }
        }
    }
}

@Composable
fun QualitySettingsScreen(
    prefs: OrbiTunePreferences,
    audioQuality: AudioQuality,
    eqState: EqualizerState,
    sleepTimerState: SleepTimerState,
    bottomContentPadding: Dp,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_quality_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryQuality,
                subtitle = s.qualitySettingsDesc,
                onBack = onBack,
            )
        }

        items(AudioQuality.entries) { quality ->
            val selected = quality == audioQuality
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) colors.accent else colors.divider,
                        shape = RoundedCornerShape(22.dp),
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { scope.launch { prefs.setAudioQuality(quality) } }
                    .testTag("quality_option_${quality.name.lowercase()}"),
                shape = RoundedCornerShape(22.dp),
                color = if (selected) colors.accentSoft else colors.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.qualityLabel(quality),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = s.qualityDescription(quality),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    if (selected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = s.audioToolsSection,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsGroupCard {
                SettingsCategoryRow(
                    icon = Icons.Filled.Equalizer,
                    iconTint = Color(0xFF5A9DF8),
                    title = s.equalizerTitle,
                    subtitle = if (eqState.enabled) s.eqStatusEnabled else s.eqStatusOff,
                    testTag = "settings_equalizer_button",
                    onClick = onOpenEqualizer,
                )
                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 64.dp))
                SettingsCategoryRow(
                    icon = Icons.Filled.Bedtime,
                    iconTint = Color(0xFFBF5AF2),
                    title = s.sleepTimerTitle,
                    subtitle = if (sleepTimerState.isActive) s.timerActiveShort else null,
                    testTag = "settings_sleep_timer_button",
                    onClick = onOpenSleepTimer,
                )
            }
        }
    }
}

@Composable
fun LanguageSettingsScreen(
    prefs: OrbiTunePreferences,
    currentLanguage: AppLanguage,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    val filteredLanguages = remember(filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            AppLanguage.entries
        } else {
            AppLanguage.entries.filter { lang ->
                lang.nativeName.lowercase().contains(q) ||
                    lang.englishName.lowercase().contains(q) ||
                    lang.code.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_language_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryLanguage,
                subtitle = s.languageSettingsDesc,
                onBack = onBack,
            )
        }

        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text(s.languageFilterPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = s.clear)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.divider,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_search_input"),
            )
        }

        if (filteredLanguages.isEmpty()) {
            item {
                Text(
                    text = s.languageNoMatch,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            items(filteredLanguages, key = { it.code }) { lang ->
                val selected = lang == currentLanguage
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(20.dp),
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { scope.launch { prefs.setAppLanguage(lang) } }
                        .testTag("language_option_${lang.code}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) colors.accentSoft else colors.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${lang.englishName} (${lang.code.uppercase()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackupSettingsScreen(
    backupManager: BackupManager,
    favoritesCount: Int,
    historyCount: Int,
    playlistsCount: Int,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportToUri(uri, openDestError = s.backupOpenDestFailed)
                    .onSuccess { count ->
                        Toast.makeText(
                            context,
                            formatLocalized(s.backupExportedFmt, count),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            it.message ?: s.backupExportFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.importFromUri(uri, merge = true, readError = s.backupReadFailed)
                    .onSuccess { b ->
                        Toast.makeText(
                            context,
                            formatLocalized(s.backupImportedFmt, b.favorites.size, b.playlists.size),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            it.message ?: s.backupImportFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_backup_screen"),
        contentPadding = PaddingValues(top = 8.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SettingsSubpageHeader(
                title = s.settingsCategoryBackup,
                subtitle = formatLocalized(s.backupSummaryFmt, favoritesCount, playlistsCount, historyCount),
                onBack = onBack,
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = s.backupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = s.backupDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("orbitune-backup.json") },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_button"),
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.exportLabel)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_button"),
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.importLabel)
                        }
                    }
                }
            }
        }
    }
}
