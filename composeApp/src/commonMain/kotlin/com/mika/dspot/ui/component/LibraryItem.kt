package com.mika.dspot.ui.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.mika.common.Config
import com.mika.domain.data.entities.AlbumEntity
import com.mika.domain.data.entities.ArtistEntity
import com.mika.domain.data.entities.LocalPlaylistEntity
import com.mika.domain.data.entities.PlaylistEntity
import com.mika.domain.data.entities.PodcastsEntity
import com.mika.domain.data.entities.SongEntity
import com.mika.domain.data.model.browse.album.Track
import com.mika.domain.data.model.searchResult.playlists.PlaylistsResult
import com.mika.domain.data.type.LibraryType
import com.mika.domain.data.type.PlaylistType
import com.mika.domain.data.type.RecentlyType
import com.mika.domain.mediaservice.handler.QueueData
import com.mika.domain.utils.connectArtists
import com.mika.domain.utils.toTrack
import com.mika.dspot.Platform
import com.mika.dspot.getPlatform
import com.mika.dspot.ui.component.selection.SongSelectionState
import com.mika.dspot.ui.icon.GraphicEq
import com.mika.dspot.ui.icon.PlayArrow
import com.mika.dspot.ui.icon.SimpIcons
import com.mika.dspot.ui.navigation.destination.list.AlbumDestination
import com.mika.dspot.ui.navigation.destination.list.ArtistDestination
import com.mika.dspot.ui.navigation.destination.list.LocalPlaylistDestination
import com.mika.dspot.ui.navigation.destination.list.PlaylistDestination
import com.mika.dspot.ui.navigation.destination.list.PodcastDestination
import com.mika.dspot.ui.theme.typo
import com.mika.dspot.viewModel.LibraryViewModel
import com.mika.dspot.viewModel.SharedViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.char
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.ExperimentalStdlibApi
import kotlin.time.Clock
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import dspot.composeapp.generated.resources.Res
import dspot.composeapp.generated.resources.most_played
import dspot.composeapp.generated.resources.no_favorite_playlists
import dspot.composeapp.generated.resources.no_playlists_downloaded
import dspot.composeapp.generated.resources.radio
import dspot.composeapp.generated.resources.recently_added
import com.mika.domain.mediaservice.handler.PlaylistType as DomainPlaylistType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryItem(
    state: LibraryItemState,
    viewModel: LibraryViewModel = koinViewModel(),
    sharedViewModel: SharedViewModel = koinInject(),
    navController: NavController,
    // Null means this row does not take part in multi-selection; the selection bar lives on the
    // hosting screen, so only a screen that shows one passes a state down.
    selectionState: SongSelectionState? = null,
) {
    var showBottomSheet by remember { mutableStateOf(false) }
    var songEntity by remember { mutableStateOf<SongEntity?>(null) }
    val title =
        when (state.type) {
            is LibraryItemType.RecentlyAdded -> stringResource(Res.string.recently_added)
            is LibraryItemType.CanvasSong -> stringResource(Res.string.most_played)
            else -> return
        }
    val noPlaylistTitle =
        when (state.type) {
            LibraryItemType.DownloadedPlaylist -> stringResource(Res.string.no_playlists_downloaded)
            LibraryItemType.FavoritePlaylist -> stringResource(Res.string.no_favorite_playlists)
            is LibraryItemType.RecentlyAdded -> stringResource(Res.string.recently_added)
            is LibraryItemType.CanvasSong -> stringResource(Res.string.most_played)
            else -> return
        }
    Box {
        if (showBottomSheet) {
            NowPlayingBottomSheet(
                onDismiss = {
                    showBottomSheet = false
                    songEntity = null
                },
                navController = navController,
                song = songEntity ?: return,
                onLibraryDelete = {
                    songEntity?.videoId?.let { viewModel.deleteSong(it) }
                },
            )
        }
        Column {
            Row(
                modifier = Modifier.padding(top = 15.dp, start = 10.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = typo().headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(35.dp)
                            .wrapContentHeight(align = Alignment.CenterVertically)
                            .weight(1f)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                animationMode = MarqueeAnimationMode.Immediately,
                            ).focusable(),
                )
            }
            Crossfade(targetState = state.isLoading, label = "Loading") { isLoading ->
                if (!isLoading) {
                    if (state.type is LibraryItemType.RecentlyAdded) {
                        val recentlyItems = state.data.filterIsInstance<RecentlyType>()
                        if (getPlatform() == Platform.Desktop) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val playbackColumnWidth = if (maxWidth < 1000.dp) 132.dp else 160.dp
                                val addedColumnWidth = if (maxWidth < 1000.dp) 156.dp else 190.dp
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    RecentlyAddedDesktopHeader(
                                        playbackColumnWidth = playbackColumnWidth,
                                        addedColumnWidth = addedColumnWidth,
                                    )
                                    recentlyItems.forEachIndexed { index, item ->
                                        val addedAt = item.recentlyAddedAt()
                                        val source = item.recentlyPlaybackSource()
                                        val rowNumber = index + 1
                                        val rowMetadata: @Composable () -> Unit = {
                                            RecentlyAddedDesktopMetadata(
                                                source = source,
                                                addedAt = addedAt,
                                                playbackColumnWidth = playbackColumnWidth,
                                                addedColumnWidth = addedColumnWidth,
                                            )
                                        }
                                        val rowNumberContent: @Composable () -> Unit = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = rowNumber.toString(),
                                                    style = typo().bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    modifier = Modifier.width(24.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                        }
                                        when (item.objectType()) {
                                            RecentlyType.Type.SONG -> {
                                                val song = item as SongEntity
                                                SongFullWidthItems(
                                                    songEntity = song,
                                                    isPlaying = song.videoId == state.type.playingVideoId,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    leadingContent = rowNumberContent,
                                                    rightView = rowMetadata,
                                                    onMoreClickListener = {
                                                        songEntity = song
                                                        showBottomSheet = true
                                                    },
                                                    onClickListener = {
                                                        viewModel.setQueueData(
                                                            QueueData.Data(
                                                                listTracks = arrayListOf(song.toTrack()),
                                                                firstPlayedTrack = song.toTrack(),
                                                                playlistId = "RDAMVM${song.videoId}",
                                                                playlistName = song.title,
                                                                playlistType = DomainPlaylistType.RADIO,
                                                                continuation = null,
                                                            ),
                                                        )
                                                        viewModel.loadMediaItem(
                                                            song,
                                                            type = Config.SONG_CLICK,
                                                            index = 0,
                                                        )
                                                    },
                                                    selectionMode = selectionState?.isActive == true,
                                                    isSelected = selectionState?.isSelected(song.videoId) == true,
                                                    onLongClick = selectionState?.let { sel -> { id: String -> sel.start(id) } },
                                                    onSelectToggle = selectionState?.let { sel -> { id: String -> sel.toggle(id) } },
                                                    onAddToQueue = { _ ->
                                                        sharedViewModel.addListToQueue(arrayListOf(song.toTrack()))
                                                    },
                                                )
                                            }

                                            RecentlyType.Type.ARTIST -> {
                                                val artist = item as? ArtistEntity ?: return@forEachIndexed
                                                ArtistFullWidthItems(
                                                    data = artist,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    leadingContent = rowNumberContent,
                                                    rightView = rowMetadata,
                                                    onClickListener = {
                                                        navController.navigate(ArtistDestination(channelId = artist.channelId))
                                                    },
                                                )
                                            }

                                            else -> {
                                                if (item is PlaylistType) {
                                                    PlaylistFullWidthItems(
                                                        data = item,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        leadingContent = rowNumberContent,
                                                        rightView = rowMetadata,
                                                        onClickListener = {
                                                            when (item) {
                                                                is AlbumEntity -> navController.navigate(AlbumDestination(item.browseId))
                                                                is PlaylistEntity -> navController.navigate(PlaylistDestination(item.id))
                                                                is PodcastsEntity -> navController.navigate(PodcastDestination(podcastId = item.podcastId))
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                recentlyItems.forEach { item ->
                                    when (item.objectType()) {
                                    RecentlyType.Type.SONG -> {
                                        SongFullWidthItems(
                                            songEntity = item as SongEntity,
                                            isPlaying = item.videoId == state.type.playingVideoId,
                                            modifier = Modifier,
                                            onMoreClickListener = {
                                                songEntity = item
                                                showBottomSheet = true
                                            },
                                            onClickListener = {
                                                viewModel.setQueueData(
                                                    QueueData.Data(
                                                        listTracks = arrayListOf(item.toTrack()),
                                                        firstPlayedTrack = item.toTrack(),
                                                        playlistId = "RDAMVM${item.videoId}",
                                                        playlistName = item.title,
                                                        playlistType = DomainPlaylistType.RADIO,
                                                        continuation = null,
                                                    ),
                                                )
                                                viewModel.loadMediaItem(
                                                    item,
                                                    type = Config.SONG_CLICK,
                                                    index = 0,
                                                )
                                            },
                                            selectionMode = selectionState?.isActive == true,
                                            isSelected = selectionState?.isSelected(item.videoId) == true,
                                            onLongClick =
                                                selectionState?.let { sel -> { id: String -> sel.start(id) } },
                                            onSelectToggle =
                                                selectionState?.let { sel -> { id: String -> sel.toggle(id) } },
                                            onAddToQueue = { videoId ->
                                                sharedViewModel.addListToQueue(
                                                    arrayListOf(item.toTrack()),
                                                )
                                            },
                                        )
                                    }

                                    RecentlyType.Type.ARTIST -> {
                                        ArtistFullWidthItems(
                                            data = item as? ArtistEntity ?: return@forEach,
                                            onClickListener = {
                                                navController.navigate(
                                                    ArtistDestination(
                                                        channelId = item.channelId,
                                                    ),
                                                )
                                            },
                                        )
                                    }

                                    else -> {
                                        if (item is PlaylistType) {
                                            PlaylistFullWidthItems(
                                                data = item,
                                                onClickListener = {
                                                    when (item) {
                                                        is AlbumEntity -> {
                                                            navController.navigate(
                                                                AlbumDestination(
                                                                    item.browseId,
                                                                ),
                                                            )
                                                        }

                                                        is PlaylistEntity -> {
                                                            navController.navigate(
                                                                PlaylistDestination(
                                                                    item.id,
                                                                ),
                                                            )
                                                        }

                                                        is PodcastsEntity -> {
                                                            navController.navigate(
                                                                PodcastDestination(
                                                                    podcastId = item.podcastId,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    } else if (state.type is LibraryItemType.CanvasSong) {
                        LazyRow(
                            Modifier.padding(
                                top = 10.dp,
                            ),
                        ) {
                            items(state.data) { item ->
                                val song = item as? SongEntity ?: return@items
                                val playSong = {
                                    val firstQueue: Track = song.toTrack()
                                    viewModel.setQueueData(
                                        QueueData.Data(
                                            listTracks = arrayListOf(firstQueue),
                                            firstPlayedTrack = firstQueue,
                                            playlistId = "RDAMVM${firstQueue.videoId}",
                                            playlistName = "\"${song.title}\" ${runBlocking { getString(Res.string.radio) }}",
                                            playlistType = DomainPlaylistType.RADIO,
                                            continuation = null,
                                        ),
                                    )
                                    viewModel.loadMediaItem(firstQueue, type = Config.SONG_CLICK)
                                }
                                val imageModel = ImageRequest
                                    .Builder(LocalPlatformContext.current)
                                    .data(item.canvasThumbUrl)
                                    .diskCachePolicy(CachePolicy.ENABLED)
                                    .diskCacheKey(item.canvasThumbUrl)
                                    .crossfade(true)
                                    .build()
                                if (getPlatform() == Platform.Desktop) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp).width(170.dp).clickable(onClick = playSong),
                                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                                    ) {
                                        AsyncImage(
                                            model = imageModel,
                                            placeholder = rememberHolderPainter(),
                                            error = rememberHolderPainter(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                        Text(
                                            text = song.title,
                                            style = typo().labelSmall,
                                            maxLines = 1,
                                            modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                                        )
                                        Text(
                                            text = song.artistName?.connectArtists().orEmpty(),
                                            style = typo().bodySmall,
                                            maxLines = 1,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                                        )
                                    }
                                } else {
                                    Box(
                                        Modifier.padding(horizontal = 10.dp).height(300.dp).width(170.dp).clickable(onClick = playSong),
                                    ) {
                                        AsyncImage(
                                            model = imageModel,
                                            placeholder = rememberHolderPainter(),
                                            error = rememberHolderPainter(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                        )
                                        Column(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp).align(Alignment.BottomStart),
                                        ) {
                                            Text(
                                                text = song.title,
                                                style = typo().labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                modifier = Modifier.fillMaxWidth().wrapContentHeight(align = Alignment.CenterVertically)
                                                    .basicMarquee(iterations = Int.MAX_VALUE, animationMode = MarqueeAnimationMode.Immediately).focusable(),
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                androidx.compose.animation.AnimatedVisibility(visible = song.isExplicit) {
                                                    ExplicitBadge(modifier = Modifier.size(20.dp).padding(end = 4.dp).weight(1f))
                                                }
                                                Text(
                                                    text = song.artistName?.connectArtists().orEmpty(),
                                                    style = typo().bodySmall,
                                                    maxLines = 1,
                                                    modifier = Modifier.weight(1f).wrapContentHeight(align = Alignment.CenterVertically)
                                                        .basicMarquee(iterations = Int.MAX_VALUE, animationMode = MarqueeAnimationMode.Immediately).focusable(),
                                                )
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (state.data.isNotEmpty()) {
                            LazyRow {
                                items(items = state.data) { item ->
                                    Box(modifier = Modifier.animateItem()) {
                                        HomeItemContentPlaylist(
                                            onClick = {
                                                when (item) {
                                                    is LocalPlaylistEntity -> {
                                                        navController.navigate(
                                                            LocalPlaylistDestination(
                                                                item.id,
                                                            ),
                                                        )
                                                    }

                                                    is PlaylistsResult -> {
                                                        navController.navigate(
                                                            PlaylistDestination(
                                                                item.browseId,
                                                                isYourYouTubePlaylist = true,
                                                            ),
                                                        )
                                                    }

                                                    is AlbumEntity -> {
                                                        navController.navigate(
                                                            AlbumDestination(
                                                                item.browseId,
                                                            ),
                                                        )
                                                    }

                                                    is PlaylistEntity -> {
                                                        navController.navigate(
                                                            PlaylistDestination(
                                                                item.id,
                                                            ),
                                                        )
                                                    }

                                                    is PodcastsEntity -> {
                                                        navController.navigate(
                                                            PodcastDestination(
                                                                podcastId = item.podcastId,
                                                            ),
                                                        )
                                                    }
                                                }
                                            },
                                            data = item as? PlaylistType ?: return@items,
                                            thumbSize = 125.dp,
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(130.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(noPlaylistTitle, style = typo().bodyMedium)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CenterLoadingBox(Modifier.wrapContentSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentlyAddedDesktopHeader(
    playbackColumnWidth: androidx.compose.ui.unit.Dp,
    addedColumnWidth: androidx.compose.ui.unit.Dp,
) {
    val headerColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(8.dp))
        Text("#", style = typo().labelSmall, color = headerColor, modifier = Modifier.width(24.dp))
        Spacer(Modifier.width(8.dp))
        Spacer(Modifier.width(48.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = "TITLE / ARTIST",
            style = typo().labelSmall,
            color = headerColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "PLAYBACK",
            style = typo().labelSmall,
            color = headerColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(playbackColumnWidth),
        )
        Text(
            text = "ADDED",
            style = typo().labelSmall,
            color = headerColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(addedColumnWidth),
        )
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun RecentlyAddedDesktopMetadata(
    source: RecentlyPlaybackSource?,
    addedAt: LocalDateTime?,
    playbackColumnWidth: androidx.compose.ui.unit.Dp,
    addedColumnWidth: androidx.compose.ui.unit.Dp,
) {
    val now = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    }
    Row(
        modifier = Modifier.width(playbackColumnWidth + addedColumnWidth + 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(playbackColumnWidth),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (source != null) {
                RecentlyPlaybackBadge(source)
            }
        }
        Text(
            text = addedAt?.let { it.formatRecentlyAdded(now) }.orEmpty(),
            style = typo().bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(addedColumnWidth),
        )
    }
}

@Composable
private fun RecentlyPlaybackBadge(source: RecentlyPlaybackSource) {
    val accent = source.accent
    Row(
        modifier = Modifier.clip(RoundedCornerShape(20.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (source == RecentlyPlaybackSource.SOUNDCLOUD) {
            Icon(
                imageVector = SimpIcons.GraphicEq,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp),
            )
        } else {
            Box(
                modifier = Modifier.size(width = 16.dp, height = 12.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SimpIcons.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = source.label,
            style = typo().labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private enum class RecentlyPlaybackSource(val label: String, val accent: Color) {
    YOUTUBE("YouTube", Color(0xFFFF4B45)),
    YOUTUBE_MUSIC("YouTube Music", Color(0xFFFF4B45)),
    SOUNDCLOUD("SoundCloud", Color(0xFFFF8A32)),
}

private fun RecentlyType.recentlyPlaybackSource(): RecentlyPlaybackSource? =
    when (this) {
        is SongEntity ->
            if (videoId.startsWith("sc_", ignoreCase = true)) {
                RecentlyPlaybackSource.SOUNDCLOUD
            } else {
                RecentlyPlaybackSource.YOUTUBE
            }

        is PlaylistEntity, is AlbumEntity, is PodcastsEntity -> RecentlyPlaybackSource.YOUTUBE_MUSIC
        else -> null
    }

private fun RecentlyType.recentlyAddedAt(): LocalDateTime? =
    when (this) {
        is SongEntity -> inLibrary
        is ArtistEntity -> inLibrary
        is AlbumEntity -> inLibrary
        is PlaylistEntity -> inLibrary
        is PodcastsEntity -> inLibrary
        else -> null
    }

@OptIn(ExperimentalStdlibApi::class)
private fun LocalDateTime.formatRecentlyAdded(now: LocalDateTime): String {
    val dateLabel =
        when (date) {
            now.date -> "Today"
            now.date.minus(DatePeriod(days = 1)) -> "Yesterday"
            else ->
                format(
                    LocalDateTime.Format {
                        monthName(MonthNames.ENGLISH_ABBREVIATED)
                        char(' ')
                        day()
                    },
                )
        }
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    val minuteText = minute.toString().padStart(2, '0')
    val meridiem = if (hour < 12) "AM" else "PM"
    return "$dateLabel · $hour12:$minuteText $meridiem"
}

sealed class LibraryItemType {
    data object CanvasSong : LibraryItemType()

    data class YouTubePlaylist(
        val isLoggedIn: Boolean,
        val onReload: () -> Unit = {},
    ) : LibraryItemType()

    data class LocalPlaylist(
        // Create new local playlist
        val onAddClick: (String) -> Unit,
    ) : LibraryItemType()

    data object FavoritePlaylist : LibraryItemType()

    data object DownloadedPlaylist : LibraryItemType()

    data object FavoritePodcasts : LibraryItemType()

    data class RecentlyAdded(
        val playingVideoId: String,
    ) : LibraryItemType()
}

data class LibraryItemState(
    val type: LibraryItemType,
    val data: List<LibraryType>,
    val isLoading: Boolean = true,
)
