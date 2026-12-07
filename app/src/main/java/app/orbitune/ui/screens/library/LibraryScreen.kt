package app.orbitune.ui.screens.library

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.local.LocalAudioRepository
import app.orbitune.data.model.DownloadTaskState
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.Track
import app.orbitune.data.model.UserAccountState
import app.orbitune.ui.components.TrackListRow
import app.orbitune.ui.theme.LocalOrbiTuneColors
import coil.compose.AsyncImage
import com.lehzz.unduh.DownloadedSong
import com.lehzz.unduh.MusicDownloader
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String) {
    ALL("Semua"),
    DOWNLOADS("Unduhan"),
    LOCAL("Lokal"),
    FAVORITES("Favorit"),
    PLAYLISTS("Playlist"),
    HISTORY("Riwayat"),
}

@Composable
fun LibraryScreen(
    ytManager: YouTubeClientManager,
    localAudioRepository: LocalAudioRepository,
    musicDownloader: MusicDownloader,
    accountState: UserAccountState,
    favorites: List<Track>,
    history: List<Track>,
    playlists: List<PlaylistUi>,
    downloads: List<DownloadedSong>,
    activeDownloads: Map<String, DownloadTaskState>,
    currentTrackId: String?,
    bottomContentPadding: Dp,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCreatePlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenLocalPlaylist: (Long) -> Unit,
    onOpenYtPlaylist: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(LibraryTab.ALL) }
    var localTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var hasAudioPerm by remember { mutableStateOf(localAudioRepository.hasAudioPermission()) }
    var ytPlaylists by remember { mutableStateOf<List<PlaylistItem>>(emptyList()) }

    val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            scope.launch { localTracks = localAudioRepository.loadLocalSongs() }
        }
    }

    LaunchedEffect(hasAudioPerm) {
        if (hasAudioPerm) {
            localTracks = localAudioRepository.loadLocalSongs()
        }
    }

    LaunchedEffect(accountState.isLoggedIn) {
        if (accountState.isLoggedIn) {
            ytManager.getLibraryPlaylists().onSuccess { ytPlaylists = it }
        } else {
            ytPlaylists = emptyList()
        }
    }

    val downloadedTracks = remember(downloads) {
        downloads.map { d ->
            Track(
                id = d.videoId,
                title = d.title,
                artist = d.artist,
                durationSec = d.durationSeconds,
                thumbnailUrl = "https://i.ytimg.com/vi/${d.videoId}/hqdefault.jpg",
            )
        }
    }
    val downloadedIds = remember(downloads) { downloads.mapTo(HashSet()) { it.videoId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
            .testTag("library_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                Text(
                    text = "${favorites.size} favorit • ${downloads.size} unduhan • ${localTracks.size} lokal",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            IconButton(
                onClick = onCreatePlaylist,
                modifier = Modifier.size(48.dp).testTag("library_create_playlist_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Buat playlist baru", tint = colors.accent)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                FilterChip(
                    selected = tab == selectedTab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accent,
                    ),
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (selectedTab) {
                LibraryTab.ALL -> {
                    val combined = (downloadedTracks + favorites + localTracks).distinctBy { it.id }
                    if (combined.isNotEmpty()) {
                        item {
                            QuickPlayHeader(
                                countLabel = "${combined.size} lagu tersedia offline & favorit",
                                onPlayAll = { onPlayQueue(combined, 0) },
                                onShuffleAll = { onPlayQueue(combined.shuffled(), 0) },
                            )
                        }
                        itemsIndexed(combined, key = { _, t -> "all_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(combined, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onDownload = { onDownload(track) },
                                onDeleteDownload = { onDeleteDownload(track.id) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onOpenArtist = onOpenArtist,
                                onOpenAlbum = onOpenAlbum,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    } else {
                        item {
                            EmptyLibraryCard(
                                message = "Belum ada lagu di Library. Sukai lagu, unduh musik, atau izinkan akses audio perangkat.",
                                actionLabel = if (!hasAudioPerm) "Pindai Audio Lokal" else null,
                                onAction = { audioLauncher.launch(audioPerm) },
                            )
                        }
                    }
                }

                LibraryTab.DOWNLOADS -> {
                    item {
                        val sizeMb = String.format(java.util.Locale.US, "%.1f MB", musicDownloader.totalSizeBytes() / (1024f * 1024f))
                        Text(
                            text = "Cache Unduhan ($sizeMb)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        )
                    }

                    if (activeDownloads.isNotEmpty()) {
                        items(activeDownloads.values.toList(), key = { "dl_act_${it.videoId}" }) { task ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(task.artist, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (task.progress >= 0f) {
                                            LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
                                        }
                                    }
                                    IconButton(onClick = { onCancelDownload(task.videoId) }) {
                                        Icon(Icons.Filled.Cancel, contentDescription = "Batalkan", tint = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    if (downloadedTracks.isEmpty() && activeDownloads.isEmpty()) {
                        item {
                            EmptyLibraryCard(message = "Belum ada lagu yang diunduh untuk pemutaran offline.")
                        }
                    } else {
                        itemsIndexed(downloadedTracks, key = { _, t -> "dl_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = true,
                                onClick = { onPlayQueue(downloadedTracks, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onDeleteDownload = { onDeleteDownload(track.id) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }

                LibraryTab.LOCAL -> {
                    if (!hasAudioPerm) {
                        item {
                            EmptyLibraryCard(
                                message = "Izinkan akses file audio untuk menampilkan dan memutar musik yang tersimpan di HP Anda.",
                                actionLabel = "Izinkan Akses Audio",
                                onAction = { audioLauncher.launch(audioPerm) },
                            )
                        }
                    } else if (localTracks.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                message = "Tidak ditemukan file audio di penyimpanan perangkat.",
                                actionLabel = "Pindai Ulang",
                                onAction = { scope.launch { localTracks = localAudioRepository.loadLocalSongs() } },
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickPlayHeader(
                                    countLabel = "${localTracks.size} lagu di perangkat",
                                    onPlayAll = { onPlayQueue(localTracks, 0) },
                                    onShuffleAll = { onPlayQueue(localTracks.shuffled(), 0) },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { scope.launch { localTracks = localAudioRepository.loadLocalSongs() } }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Pindai ulang", tint = colors.accent)
                                }
                            }
                        }
                        itemsIndexed(localTracks, key = { _, t -> "loc_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                onClick = { onPlayQueue(localTracks, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }

                LibraryTab.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        item { EmptyLibraryCard(message = "Belum ada lagu favorit. Ketuk ikon hati saat memutar lagu.") }
                    } else {
                        item {
                            QuickPlayHeader(
                                countLabel = "${favorites.size} lagu disukai",
                                onPlayAll = { onPlayQueue(favorites, 0) },
                                onShuffleAll = { onPlayQueue(favorites.shuffled(), 0) },
                            )
                        }
                        itemsIndexed(favorites, key = { _, t -> "fav_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(favorites, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onDownload = { onDownload(track) },
                                onDeleteDownload = { onDeleteDownload(track.id) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onOpenArtist = onOpenArtist,
                                onOpenAlbum = onOpenAlbum,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Playlist Lokal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            TextButton(onClick = onCreatePlaylist) { Text("+ Buat Baru", color = colors.accent) }
                        }
                    }

                    if (playlists.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                message = "Belum ada playlist lokal.",
                                actionLabel = "Buat Playlist",
                                onAction = onCreatePlaylist,
                            )
                        }
                    } else {
                        items(playlists, key = { "pl_${it.id}" }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .border(1.dp, colors.divider, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenLocalPlaylist(pl.id) }
                                    .testTag("local_playlist_${pl.id}"),
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.accentSoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!pl.coverUrl.isNullOrBlank()) {
                                            AsyncImage(model = pl.coverUrl, contentDescription = pl.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = colors.accent)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                        Text("${pl.trackCount} lagu", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus playlist", tint = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    if (accountState.isLoggedIn && ytPlaylists.isNotEmpty()) {
                        item {
                            Text(
                                text = "Playlist Akun YouTube Music",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                            )
                        }
                        items(ytPlaylists, key = { "ytpl_${it.id}" }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenYtPlaylist(pl.id) },
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = pl.thumbnail,
                                        contentDescription = pl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                        Text(pl.songCountText ?: "YouTube Music", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.HISTORY -> {
                    if (history.isEmpty()) {
                        item { EmptyLibraryCard(message = "Riwayat pemutaran masih kosong.") }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${history.size} riwayat terbaru", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                TextButton(onClick = onClearHistory) { Text("Bersihkan", color = colors.accent) }
                            }
                        }
                        itemsIndexed(history, key = { _, t -> "h_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isDownloaded = track.id in downloadedIds,
                                downloadTask = activeDownloads[track.id],
                                onClick = { onPlayQueue(history, idx) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onDownload = { onDownload(track) },
                                onDeleteDownload = { onDeleteDownload(track.id) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onOpenArtist = onOpenArtist,
                                onOpenAlbum = onOpenAlbum,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPlayHeader(
    countLabel: String,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = countLabel,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onShuffleAll,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Acak")
            }
            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Putar")
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalOrbiTuneColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
