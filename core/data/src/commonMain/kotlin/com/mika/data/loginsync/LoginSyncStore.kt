package com.mika.data.loginsync

import com.mika.data.db.datasource.LocalDataSource
import com.mika.data.io.fileDir
import com.mika.domain.data.entities.GoogleAccountEntity
import com.mika.domain.data.entities.DownloadState
import com.mika.domain.data.entities.LocalPlaylistEntity
import com.mika.domain.data.entities.QueueEntity
import com.mika.domain.data.entities.SearchHistory
import com.mika.domain.data.entities.SongEntity
import com.mika.domain.data.model.browse.album.Track
import com.mika.domain.data.model.loginsync.LoginSyncService
import com.mika.domain.manager.DataStoreManager
import com.mika.domain.manager.DataStoreManager.Values.TRUE
import com.mika.domain.repository.CommonRepository
import com.mika.logger.Logger
import kotlinx.coroutines.flow.first

/** Reads and merges this device's selected sign-ins and library data for an explicit LAN pairing. */
internal class LoginSyncStore(
    private val dataStore: DataStoreManager,
    private val localDataSource: LocalDataSource,
    private val commonRepository: CommonRepository,
) {
    suspend fun signedIn(): List<LoginSyncService> =
        buildList {
            if (dataStore.loggedIn.first() == TRUE && dataStore.cookie.first().isNotEmpty()) add(LoginSyncService.YOUTUBE)
            if (dataStore.spdc.first().isNotEmpty()) add(LoginSyncService.SPOTIFY)
            if (dataStore.discordToken.first().isNotEmpty()) add(LoginSyncService.DISCORD)
            if (dataStore.lastfmSessionKey.first().isNotEmpty()) add(LoginSyncService.LASTFM)
            add(LoginSyncService.LIBRARY)
        }

    suspend fun bundle(services: Set<LoginSyncService>): LoginBundle =
        LoginBundle(
            youtube =
                if (LoginSyncService.YOUTUBE in services) {
                    YouTubeLogin(
                        accounts = localDataSource.getGoogleAccounts().map { it.toWire() },
                        cookie = dataStore.cookie.first(),
                        pageId = dataStore.pageId.first().ifEmpty { null },
                        authUser = dataStore.authUser.first(),
                        dataSyncId = dataStore.dataSyncId.first(),
                    )
                } else {
                    null
                },
            spotifySpDc = if (LoginSyncService.SPOTIFY in services) dataStore.spdc.first() else null,
            discordToken = if (LoginSyncService.DISCORD in services) dataStore.discordToken.first() else null,
            lastfm =
                if (LoginSyncService.LASTFM in services) {
                    LastfmLogin(dataStore.lastfmSessionKey.first(), dataStore.lastfmUsername.first())
                } else {
                    null
                },
            library = if (LoginSyncService.LIBRARY in services) librarySnapshot() else null,
        )

    /** Writes [bundle] over this device's sign-ins and returns the services it carried. */
    suspend fun restore(bundle: LoginBundle): List<LoginSyncService> =
        buildList {
            bundle.youtube?.let {
                restoreYouTube(it)
                add(LoginSyncService.YOUTUBE)
            }
            bundle.spotifySpDc?.takeIf { it.isNotEmpty() }?.let { spDc ->
                dataStore.setSpdc(spDc)
                // A personal token minted for the previous sp_dc would otherwise stay in use until it
                // expires — the same reset the Spotify logout does.
                dataStore.setSpotifyPersonalToken("")
                dataStore.setSpotifyPersonalTokenExpires(0)
                add(LoginSyncService.SPOTIFY)
            }
            bundle.discordToken?.takeIf { it.isNotEmpty() }?.let {
                dataStore.setDiscordToken(it)
                add(LoginSyncService.DISCORD)
            }
            bundle.lastfm?.takeIf { it.sessionKey.isNotEmpty() }?.let {
                dataStore.setLastfmSession(sessionKey = it.sessionKey, username = it.username)
                add(LoginSyncService.LASTFM)
            }
            bundle.library?.let {
                applyLibrarySnapshot(it)
                add(LoginSyncService.LIBRARY)
            }
        }

    /** Captures only user-owned state; cached formats, credentials, analytics and media files stay local. */
    suspend fun librarySnapshot(): DeviceLibrarySnapshot {
        val liked = buildList {
            var offset = 0
            while (true) {
                val page = localDataSource.getLikedSongs(limit = 100, offset = offset)
                addAll(page)
                if (page.size < 100) break
                offset += page.size
            }
        }
        val downloaded = buildList {
            var offset = 0
            while (true) {
                val page = localDataSource.getDownloadedSongs(limit = 100, offset = offset)
                addAll(page)
                if (page.size < 100) break
                offset += page.size
            }
        }
        val playlists = buildList {
            var offset = 0
            while (true) {
                val page = localDataSource.getAllLocalPlaylists(limit = 100, offset = offset)
                addAll(page)
                if (page.size < 100) break
                offset += page.size
            }
        }
        val queue = localDataSource.getQueue().firstOrNull()?.listTrack.orEmpty()
        val referencedIds =
            (liked.map { it.videoId } + downloaded.map { it.videoId } + playlists.flatMap { it.tracks.orEmpty() } + queue.map { it.videoId })
                .distinct()
        val referencedSongs = referencedIds.chunked(900).flatMap { localDataSource.getSongByListVideoIdFull(it) }
        val queueSongs = queue.map { it.toSyncSong() }
        val allSongs = (referencedSongs.map { it.toSyncSong() } + queueSongs).distinctBy { it.videoId }

        return DeviceLibrarySnapshot(
            searchHistory = localDataSource.getSearchHistory().map { it.query },
            songs = allSongs,
            likedSongIds = liked.map { it.videoId },
            downloadedSongIds = downloaded.map { it.videoId },
            playlists = playlists.map { SyncPlaylist(it.title, it.thumbnail, it.tracks.orEmpty()) },
            queue = queue,
        )
    }

    /** Merges a peer's library without clearing local state or claiming its downloads exist here. */
    suspend fun applyLibrarySnapshot(snapshot: DeviceLibrarySnapshot) {
        snapshot.songs.distinctBy { it.videoId }.forEach { localDataSource.insertSong(it.toEntity()) }
        snapshot.searchHistory.distinct().forEach { localDataSource.insertSearchHistory(SearchHistory(it)) }
        snapshot.likedSongIds.distinct().forEach { localDataSource.updateLiked(liked = 1, videoId = it) }

        val localPlaylists = buildList {
            var offset = 0
            while (true) {
                val page = localDataSource.getAllLocalPlaylists(limit = 100, offset = offset)
                addAll(page)
                if (page.size < 100) break
                offset += page.size
            }
        }
        val existingKeys = localPlaylists.map { it.title to it.tracks.orEmpty().toSet() }.toMutableSet()
        snapshot.playlists.forEach { playlist ->
            val key = playlist.title to playlist.tracks.toSet()
            if (key !in existingKeys) {
                val validTrackIds = playlist.tracks.distinct().filter { localDataSource.getSong(it) != null }
                if (validTrackIds.isNotEmpty()) {
                    localDataSource.insertLocalPlaylistWithTracks(
                        LocalPlaylistEntity(title = playlist.title, thumbnail = playlist.thumbnail, tracks = validTrackIds),
                        validTrackIds,
                    )
                    existingKeys += key
                }
            }
        }

        // Queue is ephemeral shared intent, so the desktop copy wins if it already has one. The
        // caller receives a fresh host snapshot to merge back onto the phone.
        if (localDataSource.getQueue().isEmpty() && snapshot.queue.isNotEmpty()) {
            localDataSource.recoverQueue(QueueEntity(queueId = 0L, listTrack = snapshot.queue))
        }
        // Keep the peer's download inventory visible to future sync UI without marking files as
        // locally downloaded. Actual media has to be downloaded separately on each device.
        dataStore.putString(
            REMOTE_DOWNLOADS_KEY,
            snapshot.downloadedSongIds.distinct().joinToString("\n"),
        )
    }

    /**
     * Mirrors SettingsViewModel.setUsedAccount. Order matters: the account rows go in BEFORE the
     * cookie, because CommonRepositoryImpl rewrites the yt-dlp cookie file from the used account the
     * moment the cookie changes — written the other way round it would write the old account's file.
     */
    private suspend fun restoreYouTube(login: YouTubeLogin) {
        localDataSource.getGoogleAccounts().forEach { localDataSource.updateGoogleAccountUsed(it.email, false) }
        login.accounts.forEach { localDataSource.insertGoogleAccount(it.toEntity()) }
        val used = login.accounts.firstOrNull { it.isUsed }
        dataStore.putString("AccountName", used?.name.orEmpty())
        dataStore.putString("AccountThumbUrl", used?.thumbnailUrl.orEmpty())
        used?.netscapeCookie?.let { commonRepository.writeTextToFile(it, "${fileDir()}/ytdlp-cookie.txt") }
        if (login.dataSyncId.isNotEmpty()) dataStore.setDataSyncId(login.dataSyncId)
        dataStore.setCookie(login.cookie, login.pageId, login.authUser)
        dataStore.setLoggedIn(true)
        Logger.i("Auth", "YouTube: signed in through Login Sync, ${login.accounts.size} account(s)")
    }
}

private fun com.mika.domain.data.entities.SongEntity.toSyncSong() =
    SyncSong(
        videoId = videoId,
        title = title,
        artistNames = artistName.orEmpty(),
        albumId = albumId,
        albumName = albumName,
        duration = duration,
        durationSeconds = durationSeconds,
        isAvailable = isAvailable,
        isExplicit = isExplicit,
        likeStatus = likeStatus,
        thumbnail = thumbnails,
        videoType = videoType,
        category = category,
    )

private fun Track.toSyncSong() =
    SyncSong(
        videoId = videoId,
        title = title,
        artistNames = artists.orEmpty().mapNotNull { it.name },
        albumId = album?.id,
        albumName = album?.name,
        duration = duration ?: "0:00",
        durationSeconds = durationSeconds ?: 0,
        isAvailable = isAvailable,
        isExplicit = isExplicit,
        likeStatus = likeStatus.orEmpty(),
        thumbnail = thumbnails?.firstOrNull()?.url,
        videoType = videoType.orEmpty(),
        category = category,
    )

private fun SyncSong.toEntity() =
    SongEntity(
        videoId = videoId,
        albumId = albumId,
        albumName = albumName,
        artistName = artistNames,
        duration = duration,
        durationSeconds = durationSeconds,
        isAvailable = isAvailable,
        isExplicit = isExplicit,
        likeStatus = likeStatus,
        thumbnails = thumbnail,
        title = title,
        videoType = videoType,
        category = category,
        resultType = null,
        liked = false,
        downloadState = DownloadState.STATE_NOT_DOWNLOADED,
    )

private const val REMOTE_DOWNLOADS_KEY = "device_sync_remote_downloaded_song_ids"

private fun GoogleAccountEntity.toWire() = GoogleAccountWire(email, name, thumbnailUrl, pageId, authUser, cache, isUsed, netscapeCookie)

private fun GoogleAccountWire.toEntity() =
    GoogleAccountEntity(
        email = email,
        name = name,
        thumbnailUrl = thumbnailUrl,
        pageId = pageId,
        authUser = authUser,
        cache = cache,
        isUsed = isUsed,
        netscapeCookie = netscapeCookie,
    )
