package app.orbitune.ui.screens.home

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.R
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.model.HomeFeed
import app.orbitune.data.model.Track
import app.orbitune.data.model.toTrackOrNull
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.components.SectionHeader
import app.orbitune.ui.components.YTItemCarouselCard
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.SilverBlueGlow
import coil.compose.AsyncImage
import com.maxrave.kotlinytmusicscraper.models.AlbumItem
import com.maxrave.kotlinytmusicscraper.models.ArtistItem
import com.maxrave.kotlinytmusicscraper.models.BrowseEndpoint
import com.maxrave.kotlinytmusicscraper.models.PlaylistItem
import com.maxrave.kotlinytmusicscraper.models.SongItem
import com.maxrave.kotlinytmusicscraper.models.VideoItem
import com.maxrave.kotlinytmusicscraper.models.YTItem
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    ytManager: YouTubeClientManager,
    recentHistory: List<Track>,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onPlayTrack: (Track) -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenBrowse: (BrowseEndpoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var homeFeed by remember { mutableStateOf<HomeFeed?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showRadioBuilder by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            isLoading = true
            homeFeed = ytManager.loadHomeFeed()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (homeFeed == null) reload()
    }

    fun handleYTItemClick(item: YTItem, shelfItems: List<YTItem>) {
        when (item) {
            is SongItem, is VideoItem -> {
                val tracks = shelfItems.mapNotNull { it.toTrackOrNull() }
                val idx = tracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                if (tracks.isNotEmpty()) {
                    onPlayQueue(tracks, idx)
                } else {
                    item.toTrackOrNull()?.let(onPlayTrack)
                }
            }
            is AlbumItem -> onOpenAlbum(item.browseId)
            is ArtistItem -> onOpenArtist(item.id)
            is PlaylistItem -> onOpenPlaylist(item.id)
        }
    }

    if (showRadioBuilder) {
        RadioBuilderSheet(
            ytManager = ytManager,
            recentVideoIds = recentHistory.filterNot { it.isLocal }.map { it.id },
            onDismiss = { showRadioBuilder = false },
            onStartRadioQueue = { tracks -> onPlayQueue(tracks, 0) },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.orbitune_icon),
                            contentDescription = "OrbiTune",
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "OrbiTune",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = s.homeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                IconButton(
                    onClick = { reload() },
                    modifier = Modifier.size(48.dp).testTag("home_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = s.homeRefreshCd,
                        tint = colors.textPrimary,
                    )
                }
            }
        }

        // Radio Builder Hero Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(SilverBlueGlow.copy(alpha = 0.55f), colors.divider)),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { showRadioBuilder = true }
                    .testTag("home_radio_builder_card"),
                shape = RoundedCornerShape(24.dp),
                color = colors.accentSoft,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radio,
                                contentDescription = null,
                                tint = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = s.radioBuilderTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = s.radioBuilderSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = s.radioBuilderOpenCd,
                        tint = colors.accent,
                    )
                }
            }
        }

        // Recently Played Section
        if (recentHistory.isNotEmpty()) {
            item {
                Column {
                    SectionHeader(title = s.recentlyPlayed)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(recentHistory.take(15), key = { "hist_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        val idx = recentHistory.indexOf(track).coerceAtLeast(0)
                                        onPlayQueue(recentHistory.take(25), idx)
                                    }
                                    .padding(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(118.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.surfaceElevated),
                                ) {
                                    AsyncImage(
                                        model = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && homeFeed == null) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrbiTuneLogoLoader(size = 72.dp, label = s.homeLoading)
                }
            }
        } else {
            val feed = homeFeed
            if (feed?.error != null && feed.mixedForYou.isEmpty() && feed.charts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = feed.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { reload() },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        ) {
                            Text(s.retry)
                        }
                    }
                }
            }

            // Mixed for You shelves
            if (feed != null) {
                items(feed.mixedForYou, key = { "shelf_${it.title}" }) { shelf ->
                    Column {
                        SectionHeader(title = shelf.title)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(shelf.items, key = { "${shelf.title}_${it.id}" }) { ytItem ->
                                YTItemCarouselCard(
                                    item = ytItem,
                                    onClick = { handleYTItemClick(ytItem, shelf.items) },
                                )
                            }
                        }
                    }
                }

                // SimpMusic Charts
                if (feed.charts.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.chartsTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(feed.charts, key = { "chart_${it.id}" }) { chart ->
                                    Surface(
                                        modifier = Modifier
                                            .width(188.dp)
                                            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { onOpenPlaylist(chart.playlistId) }
                                            .testTag("chart_card_${chart.id}"),
                                        shape = RoundedCornerShape(20.dp),
                                        color = colors.surface,
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(
                                                text = chart.country.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.accent,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = chart.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (chart.description.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = chart.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // New Releases
                if (feed.newReleases.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.newReleasesTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(feed.newReleases, key = { "rel_${it.id}" }) { album ->
                                    YTItemCarouselCard(
                                        item = album,
                                        onClick = { onOpenAlbum(album.browseId) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (feed.newMusicVideos.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.newMusicVideosTitle)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(feed.newMusicVideos, key = { "mv_${it.id}" }) { video ->
                                    YTItemCarouselCard(
                                        item = video,
                                        onClick = { handleYTItemClick(video, feed.newMusicVideos) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Mood & Genres
                if (feed.moodCategories.isNotEmpty()) {
                    item {
                        Column {
                            SectionHeader(title = s.moodAndGenresTitle)
                            feed.moodCategories.forEach { cat ->
                                Text(
                                    text = cat.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(cat.items, key = { "mood_${cat.title}_${it.title}" }) { mood ->
                                        Surface(
                                            modifier = Modifier
                                                .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { onOpenBrowse(mood.endpoint) },
                                            shape = RoundedCornerShape(16.dp),
                                            color = colors.surface,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(end = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(7.dp)
                                                        .height(44.dp)
                                                        .background(Color(mood.stripeColor)),
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = mood.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.textPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
