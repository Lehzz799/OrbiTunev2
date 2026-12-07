package app.orbitune.ui.screens.account

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.data.backup.BackupManager
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.AudioQuality
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.SleepTimerState
import app.orbitune.data.model.UserAccountState
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(
    prefs: OrbiTunePreferences,
    backupManager: BackupManager,
    accountState: UserAccountState,
    themeMode: AppThemeMode,
    audioQuality: AudioQuality,
    dynamicIslandConfig: DynamicIslandConfig,
    sleepTimerState: SleepTimerState,
    bottomContentPadding: Dp,
    onOpenYouTubeLogin: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.exportToUri(uri)
                    .onSuccess { count ->
                        Toast.makeText(context, "Cadangan berhasil diekspor ($count item)", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, it.message ?: "Gagal mengekspor cadangan", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupManager.importFromUri(uri, merge = true)
                    .onSuccess { b ->
                        Toast.makeText(
                            context,
                            "Impor selesai: ${b.favorites.size} favorit & ${b.playlists.size} playlist",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(context, it.message ?: "Gagal mengimpor cadangan", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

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
        modifier = modifier.fillMaxSize().testTag("account_screen"),
        contentPadding = PaddingValues(top = 12.dp, start = 18.dp, end = 18.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Akun & Pengaturan",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
        }

        // Account Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!accountState.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = accountState.avatarUrl,
                                    contentDescription = accountState.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = accountState.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = accountState.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (accountState.isLoggedIn) {
                        OutlinedButton(
                            onClick = { scope.launch { prefs.clearYouTubeAccount() } },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("account_logout_button"),
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Keluar ke Mode Tamu")
                        }
                    } else {
                        Button(
                            onClick = onOpenYouTubeLogin,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.fillMaxWidth().testTag("account_ytm_login_button"),
                        ) {
                            Text("Masuk dengan YouTube Music (Cookie)")
                        }
                    }
                }
            }
        }

        // Theme Picker (White, Charcoal, Dark Original, AMOLED)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.accent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Tema Tampilan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = mode == themeMode
                            val previewColor = when (mode) {
                                AppThemeMode.WHITE -> Color(0xFFFFFFFF)
                                AppThemeMode.CHARCOAL -> Color(0xFF252830)
                                AppThemeMode.DARK_ORIGINAL -> Color(0xFF101216)
                                AppThemeMode.AMOLED -> Color(0xFF000000)
                            }
                            Surface(
                                modifier = Modifier
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) colors.accent else colors.divider,
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { scope.launch { prefs.setThemeMode(mode) } }
                                    .testTag("theme_option_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) colors.accentSoft else colors.surfaceElevated,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(previewColor)
                                            .border(1.dp, colors.divider, CircleShape),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Island Studio
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = colors.accent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Dynamic Island",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "Gaya, ukuran, warna & visualizer spektrum",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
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

                    if (dynamicIslandConfig.enabled) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Gaya Tampilan", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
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
                                    label = { Text(st.label) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Ukuran Island: ${(dynamicIslandConfig.scale * 100).roundToInt()}%",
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

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Warna Aksen", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            accentSwatches.forEach { argb ->
                                val selected = dynamicIslandConfig.accentColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) colors.textPrimary else colors.divider,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            scope.launch {
                                                prefs.updateDynamicIslandConfig(
                                                    dynamicIslandConfig.copy(
                                                        accentColorArgb = argb,
                                                        accentSecondaryArgb = argb,
                                                    ),
                                                )
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Warna Teks", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            fontSwatches.forEach { argb ->
                                val selected = dynamicIslandConfig.fontColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) colors.accent else colors.divider,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            scope.launch {
                                                prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(fontColorArgb = argb))
                                            }
                                        },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        SwitchOptionRow("Lirik Mini di Island", dynamicIslandConfig.showMiniLyrics) { v ->
                            scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showMiniLyrics = v)) }
                        }
                        SwitchOptionRow("Piringan Vinyl Berputar", dynamicIslandConfig.showVinylDisc) { v ->
                            scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showVinylDisc = v)) }
                        }
                        SwitchOptionRow("Spektrum Musik Real-Time", dynamicIslandConfig.showSpectrum) { v ->
                            scope.launch { prefs.updateDynamicIslandConfig(dynamicIslandConfig.copy(showSpectrum = v)) }
                        }
                    }
                }
            }
        }

        // Audio Quality & Playback Tools
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.HighQuality, contentDescription = null, tint = colors.accent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Kualitas Audio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AudioQuality.entries.forEach { q ->
                            FilterChip(
                                selected = audioQuality == q,
                                onClick = { scope.launch { prefs.setAudioQuality(q) } },
                                label = { Text(q.label) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenEqualizer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("account_equalizer_button"),
                        ) {
                            Icon(Icons.Filled.Equalizer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Equalizer")
                        }
                        OutlinedButton(
                            onClick = onOpenSleepTimer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("account_sleep_timer_button"),
                        ) {
                            Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (sleepTimerState.isActive) "Timer Aktif" else "Sleep Timer")
                        }
                    }
                }
            }
        }

        // Backup & Restore JSON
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
                        text = "Cadangan Data (Backup)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Ekspor atau impor daftar favorit, riwayat, dan playlist lokal sebagai file JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("orbitune-backup.json") },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.weight(1f).testTag("backup_export_button"),
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("backup_import_button"),
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Impor")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchOptionRow(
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
