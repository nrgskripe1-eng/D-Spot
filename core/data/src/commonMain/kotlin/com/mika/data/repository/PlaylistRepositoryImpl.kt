package com.mika.data.repository

import com.mika.data.db.datasource.LocalDataSource
import com.mika.data.extension.getFullDataFromDB
import com.mika.data.mapping.toListTrack
import com.mika.data.mapping.toTrack
import com.mika.data.mapping.toYouTubeWatchEndpoint
import com.mika.data.parser.parseLibraryPlaylist
import com.mika.data.parser.parseNextLibraryPlaylist
import com.mika.data.parser.parsePlaylistData
import com.mika.data.soundcloud.SC_ID_PREFIX
import com.mika.data.soundcloud.SoundCloudClient
import com.mika.domain.data.entities.ArtistEntity
import com.mika.domain.data.entities.PlaylistEntity
import com.mika.domain.data.entities.SetVideoIdEntity
import com.mika.domain.data.entities.SongEntity
import com.mika.domain.data.entities.YourYouTubePlaylistList
import com.mika.domain.data.model.browse.album.Track
import com.mika.domain.data.model.browse.playlist.Author
import com.mika.domain.data.model.browse.playlist.PlaylistBrowse
import com.mika.domain.data.model.searchResult.playlists.PlaylistsResult
import com.mika.domain.data.model.searchResult.songs.Thumbnail
import com.mika.domain.data.type.ChartItem
import com.mika.domain.data.type.PlaylistType
import com.mika.domain.extension.now
import com.mika.domain.manager.DataStoreManager
import com.mika.domain.repository.PlaylistRepository
import com.mika.domain.utils.Resource
import com.mika.domain.utils.isRadioMix
import com.mika.domain.utils.toTrack
import com.mika.kotlinytmusicscraper.YouTube
import com.mika.kotlinytmusicscraper.models.MusicShelfRenderer
import com.mika.kotlinytmusicscraper.models.SongItem
import com.mika.kotlinytmusicscraper.models.WatchEndpoint
import com.mika.kotlinytmusicscraper.pages.NextPage
import com.mika.kotlinytmusicscraper.parser.getPlaylistContinuation
import com.mika.kotlinytmusicscraper.parser.getPlaylistRadioEndpoint
import com.mika.kotlinytmusicscraper.parser.getPlaylistShuffleEndpoint
import com.mika.logger.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime

internal class PlaylistRepositoryImpl(
    private val dataStoreManager: DataStoreManager,
    private val localDataSource: LocalDataSource,
    private val youTube: YouTube,
) : PlaylistRepository {
    private val soundCloudClient by lazy { SoundCloudClient() }
    override fun getAllPlaylists(limit: Int): Flow<List<PlaylistEntity>> =
        flow {
            emit(localDataSource.getAllPlaylists(limit))
        }.flowOn(Dispatchers.Default)

    override fun getPlaylist(id: String): Flow<PlaylistEntity?> =
        flow {
            emit(localDataSource.getPlaylist(id))
        }.flowOn(Dispatchers.Default)

    override fun getLikedPlaylists(): Flow<List<PlaylistEntity>> =
        flow {
            emit(
                getFullDataFromDB { limit, offset ->
                    localDataSource.getLikedPlaylists(limit, offset)
                },
            )
        }.flowOn(Dispatchers.Default)

    override suspend fun insertPlaylist(playlistEntity: PlaylistEntity) =
        withContext(Dispatchers.Default) { localDataSource.insertPlaylist(playlistEntity) }

    override suspend fun insertAndReplacePlaylist(playlistEntity: PlaylistEntity) =
        withContext(Dispatchers.Default) {
            val oldPlaylist = getPlaylist(playlistEntity.id).firstOrNull()
            if (oldPlaylist != null) {
                localDataSource.insertAndReplacePlaylist(
                    playlistEntity.copy(
                        downloadState = oldPlaylist.downloadState,
                        liked = oldPlaylist.liked,
                    ),
                )
            } else {
                localDataSource.insertAndReplacePlaylist(playlistEntity)
            }
        }

    override suspend fun insertRadioPlaylist(playlistEntity: PlaylistEntity) =
        withContext(Dispatchers.Default) { localDataSource.insertRadioPlaylist(playlistEntity) }

    override suspend fun updatePlaylistLiked(
        playlistId: String,
        likeStatus: Int,
    ) = withContext(Dispatchers.Main) {
        localDataSource.updatePlaylistLiked(
            likeStatus,
            playlistId,
        )
    }

    override suspend fun updatePlaylistInLibrary(
        inLibrary: LocalDateTime,
        playlistId: String,
    ) = withContext(Dispatchers.Main) {
        localDataSource.updatePlaylistInLibrary(
            inLibrary,
            playlistId,
        )
    }

    override suspend fun updatePlaylistDownloadState(
        playlistId: String,
        downloadState: Int,
    ) = withContext(Dispatchers.Main) {
        localDataSource.updatePlaylistDownloadState(
            downloadState,
            playlistId,
        )
    }

    override fun getAllDownloadedPlaylist(): Flow<List<PlaylistType>> =
        flow { emit(localDataSource.getAllDownloadedPlaylist()) }.flowOn(Dispatchers.Default)

    override fun getAllDownloadingPlaylist(): Flow<List<PlaylistType>> =
        flow { emit(localDataSource.getAllDownloadingPlaylist()) }.flowOn(Dispatchers.Default)

    private suspend fun insertSetVideoId(setVideoId: SetVideoIdEntity) = withContext(Dispatchers.Default) { localDataSource.insertSetVideoId(setVideoId) }

    override fun getRadio(
        radioId: String,
        defaultDescription: String,
        radioString: String,
        viewString: String,
        originalTrack: SongEntity?,
        artist: ArtistEntity?,
    ): Flow<Resource<Pair<PlaylistBrowse, String?>>> =
        if (radioId.isRadioMix()) {
            getRDATRadioData(radioId, viewString)
        } else {
            flow {
                runCatching {
                    youTube
                        .next(endpoint = WatchEndpoint(playlistId = radioId))
                        .onSuccess { next ->
                            Logger.w("Radio", "Title: ${next.title}")
                            val data: ArrayList<SongItem> = arrayListOf()
                            data.addAll(next.items)
                            var continuation = next.continuation
                            Logger.w("Radio", "data: ${data.size}")
                            var count = 0
                            while (continuation != null && count < 3) {
                                youTube
                                    .next(
                                        endpoint = WatchEndpoint(playlistId = radioId),
                                        continuation = continuation,
                                    ).onSuccess { nextContinue ->
                                        data.addAll(nextContinue.items)
                                        continuation = nextContinue.continuation
                                        if (data.size >= 50) {
                                            count = 3
                                        }
                                        Logger.w("Radio", "data: ${data.size}")
                                        count++
                                    }.onFailure {
                                        count = 3
                                    }
                            }
                            val listTrackResult = data.toListTrack()
                            if (originalTrack != null) {
                                listTrackResult.add(0, originalTrack.toTrack())
                            }
                            Logger.w("Repository", "data: ${data.size}")
                            val playlistBrowse =
                                PlaylistBrowse(
                                    author = Author(id = "", name = "YouTube Music"),
                                    description =
                                    defaultDescription,
                                    duration = "",
                                    durationSeconds = 0,
                                    id = radioId,
                                    privacy = "PRIVATE",
                                    thumbnails =
                                        listOf(
                                            Thumbnail(
                                                544,
                                                originalTrack?.thumbnails ?: artist?.thumbnails ?: "",
                                                544,
                                            ),
                                        ),
                                    title = "${originalTrack?.title ?: artist?.name} $radioString",
                                    trackCount = listTrackResult.size,
                                    tracks = listTrackResult,
                                    year = now().year.toString(),
                                )
                            Logger.w("Repository", "playlistBrowse: $playlistBrowse")
                            emit(Resource.Success<Pair<PlaylistBrowse, String?>>(Pair(playlistBrowse, continuation)))
                        }.onFailure { exception ->
                            exception.printStackTrace()
                            emit(Resource.Error<Pair<PlaylistBrowse, String?>>(exception.message.toString()))
                        }
                }
            }.flowOn(Dispatchers.Default)
        }

    override fun getRDATRadioData(
        radioId: String,
        viewString: String,
    ): Flow<Resource<Pair<PlaylistBrowse, String?>>> =
        flow<Resource<Pair<PlaylistBrowse, String?>>> {
            runCatching {
                val id =
                    if (radioId.startsWith("VL")) {
                        radioId
                    } else {
                        "VL$radioId"
                    }
                youTube
                    .customQuery(browseId = id, setLogin = true)
                    .onSuccess { result ->
                        val listContent: ArrayList<MusicShelfRenderer.Content> = arrayListOf()
                        val data: List<MusicShelfRenderer.Content>? =
                            result.contents
                                ?.singleColumnBrowseResultsRenderer
                                ?.tabs
                                ?.get(
                                    0,
                                )?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.get(
                                    0,
                                )?.musicPlaylistShelfRenderer
                                ?.contents
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.secondaryContents
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicPlaylistShelfRenderer
                                    ?.contents
                        if (data != null) {
                            Logger.d("Data", "data: $data")
                            Logger.d("Data", "data size: ${data.size}")
                            listContent.addAll(data)
                        }
                        val header =
                            result.header?.musicDetailHeaderRenderer
                                ?: result.header?.musicEditablePlaylistDetailHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicResponsiveHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicEditablePlaylistDetailHeaderRenderer
                                    ?.header
                                    ?.musicResponsiveHeaderRenderer
                        Logger.d("Header", "header: $header")
                        val finalContinueParam =
                            result.getPlaylistContinuation()
                        Logger.d("Repository", "playlist data: ${listContent.size}")
                        Logger.d("Repository", "continueParam: $finalContinueParam")
//                        else {
//                            var listTrack = playlistBrowse.tracks.toMutableList()
                        Logger.d("Repository", "playlist final data: ${listContent.size}")
                        if (finalContinueParam != null) {
                            parsePlaylistData(header, listContent, radioId, viewString)?.let { playlist ->
                                emit(
                                    Resource.Success(
                                        Pair(
                                            playlist.copy(
                                                author = Author("", "YouTube Music"),
                                            ),
                                            finalContinueParam,
                                        ),
                                    ),
                                )
                            } ?: emit(Resource.Error("Can't parse data"))
                        } else {
                            emit(Resource.Error("Continue param is null"))
                        }
                    }.onFailure { e ->
                        Logger.e("Playlist Data", e.message ?: "Error")
                        emit(Resource.Error(e.message.toString()))
                    }
            }
        }.flowOn(Dispatchers.Default)

    override fun getFullPlaylistData(
        playlistId: String,
        viewString: String,
    ): Flow<Resource<PlaylistBrowse>> =
        flow {
            runCatching {
                var id = ""
                id +=
                    if (!playlistId.startsWith("VL")) {
                        "VL$playlistId"
                    } else {
                        playlistId
                    }
                Logger.d("getPlaylistData", "playlist id: $id")
                youTube
                    .customQuery(browseId = id, setLogin = true)
                    .onSuccess { result ->
                        val listContent: ArrayList<Track> = arrayListOf()
                        val data: List<MusicShelfRenderer.Content>? =
                            result.contents
                                ?.singleColumnBrowseResultsRenderer
                                ?.tabs
                                ?.get(
                                    0,
                                )?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.get(
                                    0,
                                )?.musicPlaylistShelfRenderer
                                ?.contents
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.secondaryContents
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicPlaylistShelfRenderer
                                    ?.contents
                        if (data != null) {
                            Logger.d("getPlaylistData", "data: $data")
                            Logger.d("getPlaylistData", "data size: ${data.size}")
                        }
                        val header =
                            result.header?.musicDetailHeaderRenderer
                                ?: result.header?.musicEditablePlaylistDetailHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicResponsiveHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicEditablePlaylistDetailHeaderRenderer
                                    ?.header
                                    ?.musicResponsiveHeaderRenderer
                        Logger.d("getPlaylistData", "header: $header")
                        var continueParam =
                            result.getPlaylistContinuation()
                        var count = 0
                        Logger.d("getPlaylistData", "playlist data: ${listContent.size}")
                        Logger.d("getPlaylistData", "continueParam: $continueParam")
//                        else {
//                            var listTrack = playlistBrowse.tracks.toMutableList()
                        while (continueParam != null) {
                            youTube
                                .customQuery(
                                    browseId = null,
                                    continuation = continueParam,
                                    setLogin = true,
                                ).onSuccess { values ->
                                    Logger.d("getPlaylistData", "continue: $continueParam")
                                    Logger.d(
                                        "getPlaylistData",
                                        "values: ${values.onResponseReceivedActions}",
                                    )
                                    val dataMore: List<SongItem> =
                                        values.onResponseReceivedActions
                                            ?.firstOrNull()
                                            ?.appendContinuationItemsAction
                                            ?.continuationItems
                                            ?.apply {
                                                Logger.w("getPlaylistData", "dataMore: ${this.size}")
                                            }?.mapNotNull {
                                                NextPage.fromMusicResponsiveListItemRenderer(
                                                    it.musicResponsiveListItemRenderer ?: return@mapNotNull null,
                                                )
                                            } ?: emptyList()
                                    listContent.addAll(dataMore.map { it.toTrack() })
                                    continueParam =
                                        values.getPlaylistContinuation()
                                    count++
                                }.onFailure {
                                    Logger.e("getPlaylistData", "Error: ${it.message}")
                                    continueParam = null
                                    count++
                                }
                        }
                        Logger.d("getPlaylistData", "playlist final data: ${listContent.size}")
                        parsePlaylistData(header, data ?: emptyList(), playlistId, viewString)?.let { playlist ->
                            emit(
                                Resource.Success<PlaylistBrowse>(
                                    playlist.copy(
                                        tracks =
                                            playlist.tracks.toMutableList().apply {
                                                addAll(listContent)
                                            },
                                        trackCount = (playlist.trackCount + listContent.size),
                                    ),
                                ),
                            )
                        } ?: emit(Resource.Error<PlaylistBrowse>("Error"))
                    }.onFailure { e ->
                        Logger.e("getPlaylistData", e.message ?: "Error")
                        emit(Resource.Error<PlaylistBrowse>(e.message.toString()))
                    }
            }
        }.flowOn(Dispatchers.Default)

    override fun getPlaylistData(
        playlistId: String,
        viewString: String,
    ): Flow<Resource<Pair<PlaylistBrowse, String?>>> =
        flow {
            if (playlistId.startsWith(SC_ID_PREFIX)) {
                val scPlaylist = runCatching { soundCloudClient.getPlaylistBrowse(playlistId) }.getOrNull()
                if (scPlaylist != null) {
                    emit(Resource.Success<Pair<PlaylistBrowse, String?>>(Pair(scPlaylist, null)))
                } else {
                    emit(Resource.Error<Pair<PlaylistBrowse, String?>>("Failed to load playlist"))
                }
                return@flow
            }
            if (playlistId.startsWith("sp_pl_") || playlistId.startsWith("sp_al_")) {
                val spType = if (playlistId.startsWith("sp_pl_")) "playlist" else "album"
                val spId = playlistId.removePrefix("sp_pl_").removePrefix("sp_al_")
                val browse = runCatching {
                    val client = HttpClient()
                    val html = try {
                        client.get("https://open.spotify.com/embed/$spType/$spId").bodyAsText()
                    } finally {
                        client.close()
                    }
                    val nextDataJson = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""")
                        .find(html)?.groupValues?.getOrNull(1) ?: return@runCatching null
                    val root = kotlinx.serialization.json.Json.parseToJsonElement(nextDataJson) as? kotlinx.serialization.json.JsonObject
                    val entity = ((((root?.get("props") as? kotlinx.serialization.json.JsonObject)
                        ?.get("pageProps") as? kotlinx.serialization.json.JsonObject)
                        ?.get("state") as? kotlinx.serialization.json.JsonObject)
                        ?.get("data") as? kotlinx.serialization.json.JsonObject)
                        ?.get("entity") as? kotlinx.serialization.json.JsonObject
                        ?: return@runCatching null
                    val title = (entity["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?: (entity["title"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?: "Spotify $spType"
                    val ownerName = (entity["subtitle"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?.takeIf { it.isNotBlank() }
                        ?: "Spotify"
                    val ownerUri = ((entity["owner"] as? kotlinx.serialization.json.JsonObject)
                        ?.get("uri") as? kotlinx.serialization.json.JsonPrimitive)?.content
                    var ownerId = ownerUri?.substringAfterLast(":")?.takeIf { it.isNotBlank() }
                        ?.let { "sp_user_$it" } ?: ""
                    if (ownerId.isEmpty() && spType == "playlist") {
                        ownerId = runCatching {
                            val pageClient = HttpClient()
                            try {
                                val pageHtml = pageClient.get("https://open.spotify.com/playlist/$spId").bodyAsText()
                                val uid = Regex("""(?:spotify:user:|/user/)([a-zA-Z0-9._-]+)""")
                                    .find(pageHtml)?.groupValues?.getOrNull(1)
                                uid?.takeIf { it.isNotBlank() }?.let { "sp_user_$it" } ?: ""
                            } finally {
                                pageClient.close()
                            }
                        }.getOrDefault("")
                    }
                    val coverUrl = ((entity["coverArt"] as? kotlinx.serialization.json.JsonObject)
                        ?.get("sources") as? kotlinx.serialization.json.JsonArray)
                        ?.firstOrNull()?.let { (it as? kotlinx.serialization.json.JsonObject)?.get("url") }
                        ?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
                    val trackList = entity["trackList"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching null
                    fun cleanTitle(s: String): String =
                        s.lowercase()
                            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
                            .replace(Regex("""\s*-\s*(?:\d{4}\s+)?remaster(?:ed)?.*$"""), " ")
                            .replace(Regex("""\s+"""), " ")
                            .trim()
                    val queries = trackList.mapNotNull { item ->
                        val obj = item as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
                        val t = (obj["title"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
                        val sub = (obj["subtitle"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
                        val durSec = (obj["duration"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toLongOrNull()?.div(1000)?.toInt()
                        listOf("$t $sub".trim(), cleanTitle(t), sub.lowercase(), durSec?.toString() ?: "")
                    }
                    val unwantedWords = listOf(
                        "live", "cover", "slowed", "reverb", "karaoke", "instrumental",
                        "remix", "mix", "edit", "tribute", "radio edit", "radio", "dub",
                        "made famous", "style of", "originally performed", "english ver", "english version",
                        "trap", "sped up", "nightcore", "hardtekk", "vocal", "orchestra", "kidz bop",
                    )
                    val semaphore = kotlinx.coroutines.sync.Semaphore(4)
                    val matchedTracks = coroutineScope {
                        queries.map { parts ->
                            val q = parts[0]
                            val spTitleClean = parts[1]
                            val spRawLower = q.lowercase()
                            val artistLower = parts[2]
                            val targetDur = parts[3].toIntOrNull()
                            async(Dispatchers.IO) {
                                semaphore.acquire()
                                try {
                                    runCatching {
                                    val firstArtist = artistLower.split(",").first().trim()
                                    val cleanQuery = if (firstArtist.isNotBlank()) "$spTitleClean $firstArtist".trim() else q
                                    val candidates = youTube.search(cleanQuery, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                                        ?.items?.filterIsInstance<SongItem>().orEmpty()
                                    val artistMatched = if (firstArtist.isNotBlank()) {
                                        candidates.filter { item ->
                                            item.artists.joinToString(" ") { it.name }.lowercase().contains(firstArtist)
                                        }
                                    } else {
                                        candidates
                                    }
                                    var bestScore = Int.MIN_VALUE
                                    var bestItem: SongItem? = null
                                    for (item in artistMatched) {
                                        var score = 0
                                        val ytTitleClean = cleanTitle(item.title)
                                        if (spTitleClean.isNotBlank() && ytTitleClean.isNotBlank()) {
                                            if (ytTitleClean == spTitleClean) score += 25
                                            else if (ytTitleClean.contains(spTitleClean) || spTitleClean.contains(ytTitleClean)) score += 15
                                            else continue
                                        }
                                        val ytTitleLower = item.title.lowercase()
                                        val itemArtists = item.artists.joinToString(" ") { it.name }.lowercase()
                                        if (unwantedWords.any { w -> (w in ytTitleLower || w in itemArtists) && w !in spRawLower }) {
                                            continue
                                        }
                                        val ytBrackets = Regex("""\(([^)]+)\)|\[([^\]]+)]""").findAll(ytTitleLower)
                                            .mapNotNull { m -> (m.groupValues[1].ifBlank { m.groupValues[2] }).trim().takeIf { it.isNotBlank() } }
                                            .toList()
                                        if (ytBrackets.any { it !in spRawLower && !it.startsWith("feat") && !it.startsWith("ft.") }) {
                                            score -= 25
                                        }
                                        val itemDur = item.duration
                                        if (targetDur != null && itemDur != null) {
                                            val diff = kotlin.math.abs(itemDur - targetDur)
                                            if (diff <= 5) score += 10
                                            else if (diff <= 15) score += 5
                                        }
                                        val firstArtist = artistLower.split(",").first().trim()
                                        if (firstArtist.isNotBlank()) {
                                            if (itemArtists.contains(firstArtist)) score += 15 else score -= 35
                                        }
                                        if (score > bestScore) {
                                            bestScore = score
                                            bestItem = item
                                        }
                                    }
                                    if (bestScore < 10 && spTitleClean.isNotBlank() && spTitleClean != q.lowercase()) {
                                        val retryCandidates = youTube.search(spTitleClean, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                                            ?.items?.filterIsInstance<SongItem>().orEmpty()
                                        val retryFiltered = if (firstArtist.isNotBlank()) {
                                            retryCandidates.filter { item ->
                                                item.artists.joinToString(" ") { it.name }.lowercase().contains(firstArtist)
                                            }
                                        } else {
                                            retryCandidates
                                        }
                                        for (item in retryFiltered) {
                                            var score = 0
                                            val ytTitleClean = cleanTitle(item.title)
                                            if (spTitleClean.isNotBlank() && ytTitleClean.isNotBlank()) {
                                                if (ytTitleClean == spTitleClean) score += 25
                                                else if (ytTitleClean.contains(spTitleClean) || spTitleClean.contains(ytTitleClean)) score += 15
                                                else continue
                                            }
                                            val ytTitleLower = item.title.lowercase()
                                            val itemArtists = item.artists.joinToString(" ") { it.name }.lowercase()
                                            if (unwantedWords.any { w -> (w in ytTitleLower || w in itemArtists) && w !in spRawLower }) {
                                                continue
                                            }
                                            val itemDur = item.duration
                                            if (targetDur != null && itemDur != null) {
                                                val diff = kotlin.math.abs(itemDur - targetDur)
                                                if (diff <= 5) score += 10
                                                else if (diff <= 15) score += 5
                                            }
                                            val firstArtistRetry = artistLower.split(",").first().trim()
                                            if (firstArtistRetry.isNotBlank()) {
                                                if (itemArtists.contains(firstArtistRetry)) score += 15 else score -= 35
                                            }
                                            if (score > bestScore) {
                                                bestScore = score
                                                bestItem = item
                                            }
                                        }
                                    }
                                    var fallbackTrack = bestItem?.toTrack()
                                    if (fallbackTrack == null) {
                                        val vidItems =
                                            youTube.search(cleanQuery, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()
                                                ?.items?.filterIsInstance<com.mika.kotlinytmusicscraper.models.VideoItem>().orEmpty()
                                        val firstArtistVid = artistLower.split(",").first().trim()
                                        val bestVid =
                                            vidItems.firstOrNull { item ->
                                                val t = item.title.lowercase()
                                                val a = item.artists.orEmpty().joinToString(" ") { it.name }.lowercase()
                                                val bad = unwantedWords.any { w -> !spRawLower.contains(w) && (t.contains(w) || a.contains(w)) }
                                                val titleOk = t == spTitleClean || t.contains(spTitleClean) || spTitleClean.contains(t)
                                                !bad && titleOk && (firstArtistVid.isBlank() || a.contains(firstArtistVid) || t.contains(firstArtistVid))
                                            } ?: vidItems.firstOrNull { item ->
                                                val t = item.title.lowercase()
                                                val a = item.artists.orEmpty().joinToString(" ") { it.name }.lowercase()
                                                val bad = unwantedWords.any { w -> !spRawLower.contains(w) && (t.contains(w) || a.contains(w)) }
                                                !bad && (t == spTitleClean || t.contains(spTitleClean) || spTitleClean.contains(t))
                                            }
                                        fallbackTrack = bestVid?.toTrack()
                                    }
                                    fallbackTrack
                                }.getOrNull()
                                } finally {
                                    semaphore.release()
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                    PlaylistBrowse(
                        author = Author(id = ownerId, name = ownerName),
                        description = "${matchedTracks.size} tracks",
                        duration = "",
                        durationSeconds = matchedTracks.sumOf { it.durationSeconds ?: 0 },
                        id = playlistId,
                        privacy = "PUBLIC",
                        thumbnails = coverUrl?.let { listOf(Thumbnail(height = 640, url = it, width = 640)) } ?: emptyList(),
                        title = title,
                        trackCount = matchedTracks.size,
                        tracks = matchedTracks,
                        year = "",
                    )
                }.getOrNull()
                if (browse != null) {
                    emit(Resource.Success<Pair<PlaylistBrowse, String?>>(Pair(browse, null)))
                } else {
                    emit(Resource.Error<Pair<PlaylistBrowse, String?>>("Could not load Spotify $spType"))
                }
                return@flow
            }
            runCatching {
                var id = ""
                id +=
                    if (!playlistId.startsWith("VL")) {
                        "VL$playlistId"
                    } else {
                        playlistId
                    }
                Logger.d("getPlaylistData", "playlist id: $id")
                youTube
                    .customQuery(browseId = id, setLogin = true)
                    .onSuccess { result ->
                        val listContent: ArrayList<Track> = arrayListOf()
                        val data: List<MusicShelfRenderer.Content>? =
                            result.contents
                                ?.singleColumnBrowseResultsRenderer
                                ?.tabs
                                ?.get(
                                    0,
                                )?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.get(
                                    0,
                                )?.musicPlaylistShelfRenderer
                                ?.contents
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.secondaryContents
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicPlaylistShelfRenderer
                                    ?.contents
                        if (data != null) {
                            Logger.d("getPlaylistData", "data: $data")
                            Logger.d("getPlaylistData", "data size: ${data.size}")
                        }
                        val header =
                            result.header?.musicDetailHeaderRenderer
                                ?: result.header?.musicEditablePlaylistDetailHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicResponsiveHeaderRenderer
                                ?: result.contents
                                    ?.twoColumnBrowseResultsRenderer
                                    ?.tabs
                                    ?.get(0)
                                    ?.tabRenderer
                                    ?.content
                                    ?.sectionListRenderer
                                    ?.contents
                                    ?.get(0)
                                    ?.musicEditablePlaylistDetailHeaderRenderer
                                    ?.header
                                    ?.musicResponsiveHeaderRenderer
                        Logger.d("getPlaylistData", "header: $header")
                        val continueParam =
                            result.getPlaylistContinuation()
                        val radioEndpoint =
                            result.getPlaylistRadioEndpoint()
                        val shuffleEndpoint =
                            result.getPlaylistShuffleEndpoint()
                        Logger.d("getPlaylistData", "Endpoint: $radioEndpoint $shuffleEndpoint")
                        try {
                            parsePlaylistData(header, data ?: emptyList(), playlistId, viewString)?.let { playlist ->
                                emit(
                                    Resource.Success<Pair<PlaylistBrowse, String?>>(
                                        Pair(
                                            playlist.copy(
                                                tracks =
                                                    playlist.tracks.toMutableList().apply {
                                                        addAll(listContent)
                                                    },
                                                trackCount = (playlist.trackCount + listContent.size),
                                                shuffleEndpoint = shuffleEndpoint?.toYouTubeWatchEndpoint(),
                                                radioEndpoint = radioEndpoint?.toYouTubeWatchEndpoint(),
                                            ),
                                            continueParam,
                                        ),
                                    ),
                                )
                            } ?: emit(
                                Resource.Error<
                                    Pair<PlaylistBrowse, String?>,
                                >("Error"),
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                            emit(
                                Resource.Error<
                                    Pair<PlaylistBrowse, String?>,
                                >(e.message.toString()),
                            )
                        }
                    }.onFailure { e ->
                        Logger.e("getPlaylistData", e.message ?: "Error")
                        emit(
                            Resource.Error<
                                Pair<PlaylistBrowse, String?>,
                            >(e.message.toString()),
                        )
                    }
            }
        }.flowOn(Dispatchers.Default)

    override fun getLibraryPlaylist(): Flow<List<PlaylistsResult>?> =
        flow {
            youTube
                .getLibraryPlaylists()
                .onSuccess { data ->
                    val input =
                        data.contents
                            ?.singleColumnBrowseResultsRenderer
                            ?.tabs
                            ?.get(
                                0,
                            )?.tabRenderer
                            ?.content
                            ?.sectionListRenderer
                            ?.contents
                            ?.get(
                                0,
                            )?.gridRenderer
                            ?.items
                    val listItem = mutableListOf<PlaylistsResult>()
                    if (input.isNullOrEmpty()) {
                        Logger.w("Library", "No playlists found")
                        emit(null)
                        return@onSuccess
                    }
                    listItem.addAll(
                        parseLibraryPlaylist(input),
                    )
                    var continuation =
                        data.contents
                            ?.singleColumnBrowseResultsRenderer
                            ?.tabs
                            ?.firstOrNull()
                            ?.tabRenderer
                            ?.content
                            ?.sectionListRenderer
                            ?.contents
                            ?.firstOrNull()
                            ?.gridRenderer
                            ?.continuations
                            ?.firstOrNull()
                            ?.nextContinuationData
                            ?.continuation
                    while (continuation != null) {
                        youTube
                            .nextYouTubePlaylists(continuation)
                            .onSuccess { nextData ->
                                continuation = nextData.second
                                Logger.w("Library", "continuation: $continuation")
                                val nextInput = nextData.first
                                listItem.addAll(
                                    parseNextLibraryPlaylist(nextInput),
                                )
                            }.onFailure { exception ->
                                exception.printStackTrace()
                                Logger.e("Library", "Error: ${exception.message}")
                                continuation = null
                            }
                    }
                    if (listItem.isNotEmpty()) {
                        emit(listItem)
                        val account = localDataSource.getUsedGoogleAccount()
                        val isNeeded =
                            dataStoreManager.keepYouTubePlaylistOffline.first() == DataStoreManager.TRUE &&
                                dataStoreManager.loggedIn.first() == DataStoreManager.TRUE && account != null
                        if (isNeeded) {
                            insertYourYouTubePlaylist(
                                YourYouTubePlaylistList(
                                    emailPageId = "${account.email}_${account.pageId ?: ""}",
                                    listBrowseIds = listItem.map { it.browseId },
                                ),
                            )
                        }
                    } else {
                        emit(null)
                    }
                }.onFailure { e ->
                    Logger.e("Library", "Error: ${e.message}")
                    e.printStackTrace()
                    val account = localDataSource.getUsedGoogleAccount()
                    val isNeeded =
                        dataStoreManager.keepYouTubePlaylistOffline.first() == DataStoreManager.TRUE &&
                            dataStoreManager.loggedIn.first() == DataStoreManager.TRUE && account != null
                    if (isNeeded) {
                        val list =
                            getYourYouTubePlaylistList("${account.email}_${account.pageId ?: ""}")
                                .lastOrNull()
                        if (list != null) {
                            emit(
                                list.listBrowseIds.mapNotNull { id ->
                                    getPlaylist(id).lastOrNull()?.let {
                                        PlaylistsResult(
                                            author = it.author ?: "",
                                            browseId = it.id,
                                            category = "",
                                            itemCount = "${ it.trackCount }",
                                            resultType = "",
                                            thumbnails =
                                                listOf(
                                                    Thumbnail(
                                                        width = 544,
                                                        url = it.thumbnails,
                                                        height = 544,
                                                    ),
                                                ),
                                            title = it.title,
                                        )
                                    }
                                },
                            )
                        } else {
                            emit(null)
                        }
                    } else {
                        emit(null)
                    }
                }
        }.flowOn(Dispatchers.Default)

    override fun getMixedForYou(): Flow<List<PlaylistsResult>?> =
        flow {
            youTube
                .getMixedForYou()
                .onSuccess { data ->
                    val input =
                        data.contents
                            ?.singleColumnBrowseResultsRenderer
                            ?.tabs
                            ?.get(
                                0,
                            )?.tabRenderer
                            ?.content
                            ?.sectionListRenderer
                            ?.contents
                            ?.get(
                                0,
                            )?.gridRenderer
                            ?.items
                    val listItem = mutableListOf<PlaylistsResult>()
                    if (input.isNullOrEmpty()) {
                        Logger.w("Mixed For You", "No playlists found")
                        emit(null)
                        return@onSuccess
                    }
                    listItem.addAll(
                        parseLibraryPlaylist(input),
                    )
                    var continuation =
                        data.contents
                            ?.singleColumnBrowseResultsRenderer
                            ?.tabs
                            ?.firstOrNull()
                            ?.tabRenderer
                            ?.content
                            ?.sectionListRenderer
                            ?.contents
                            ?.firstOrNull()
                            ?.gridRenderer
                            ?.continuations
                            ?.firstOrNull()
                            ?.nextContinuationData
                            ?.continuation
                    while (continuation != null) {
                        youTube
                            .nextYouTubePlaylists(continuation)
                            .onSuccess { nextData ->
                                continuation = nextData.second
                                Logger.w("Mixed For You", "continuation: $continuation")
                                val nextInput = nextData.first
                                listItem.addAll(
                                    parseNextLibraryPlaylist(nextInput),
                                )
                            }.onFailure { exception ->
                                exception.printStackTrace()
                                Logger.e("Mixed For You", "Error: ${exception.message}")
                                continuation = null
                            }
                    }
                    if (listItem.isNotEmpty()) {
                        emit(listItem)
                    } else {
                        emit(null)
                    }
                }
        }.flowOn(Dispatchers.Default)

    override fun updateYourYouTubePlaylistTitle(
        playlistId: String,
        newTitle: String,
    ): Flow<Resource<String>> =
        flow {
            youTube
                .editPlaylist(playlistId, newTitle)
                .onSuccess {
                    emit(Resource.Success(it.toString()))
                }.onFailure {
                    emit(Resource.Error<String>(it.message ?: "Unknown error"))
                }
        }.flowOn(Dispatchers.Default)

    override suspend fun insertYourYouTubePlaylist(yourYouTubePlaylist: YourYouTubePlaylistList) =
        withContext(Dispatchers.Default) {
            localDataSource.insertYourYouTubePlaylist(yourYouTubePlaylist)
        }

    override suspend fun deleteAllYourYouTubePlaylist() =
        withContext(Dispatchers.Default) {
            localDataSource.deleteAllYourYouTubePlaylist()
        }

    override fun getYourYouTubePlaylistList(emailPageId: String): Flow<YourYouTubePlaylistList?> =
        flow {
            emit(localDataSource.getYourYouTubePlaylistList(emailPageId))
        }.flowOn(Dispatchers.Default)

    override fun getChartPlaylist(): Flow<Resource<List<ChartItem>>> =
        flow {
            youTube
                .getDSpotChart()
                .onSuccess { response ->
                    val data = response.data?.filterNotNull() ?: emptyList()
                    val result =
                        data.mapNotNull {
                            ChartItem(
                                name = it.name ?: return@mapNotNull null,
                                ytPlaylistId = it.youtubePlaylistId ?: return@mapNotNull null,
                                cover = it.cover,
                            )
                        }
                    emit(Resource.Success(result))
                }.onFailure { exception ->
                    exception.printStackTrace()
                    emit(Resource.Error<List<ChartItem>>(exception.message ?: "Unknown error"))
                }
        }.flowOn(Dispatchers.Default)
}