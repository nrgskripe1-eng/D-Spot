package com.mika.data.loginsync

import com.mika.domain.data.model.browse.album.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * What travels inside the LAN pairing payload. The transport only moves bytes; these types define
 * the explicitly selected sign-ins and user library data. Settings, API keys and proxy credentials
 * are never included in the library snapshot.
 */

internal val loginSyncJson = Json { ignoreUnknownKeys = true }

@Serializable
internal data class LoginBundle(
    val youtube: YouTubeLogin? = null,
    val spotifySpDc: String? = null,
    val discordToken: String? = null,
    val lastfm: LastfmLogin? = null,
    val library: DeviceLibrarySnapshot? = null,
)

/** Portable library state exchanged during an explicit same-network sync. Media files stay local. */
@Serializable
internal data class DeviceLibrarySnapshot(
    val searchHistory: List<String> = emptyList(),
    val songs: List<SyncSong> = emptyList(),
    val likedSongIds: List<String> = emptyList(),
    val downloadedSongIds: List<String> = emptyList(),
    val playlists: List<SyncPlaylist> = emptyList(),
    val queue: List<Track> = emptyList(),
)

@Serializable
internal data class SyncSong(
    val videoId: String,
    val title: String,
    val artistNames: List<String> = emptyList(),
    val albumId: String? = null,
    val albumName: String? = null,
    val duration: String = "0:00",
    val durationSeconds: Int = 0,
    val isAvailable: Boolean = true,
    val isExplicit: Boolean = false,
    val likeStatus: String = "",
    val thumbnail: String? = null,
    val videoType: String = "",
    val category: String? = null,
)

@Serializable
internal data class SyncPlaylist(
    val title: String,
    val thumbnail: String? = null,
    val tracks: List<String> = emptyList(),
)

@Serializable
internal data class YouTubeLogin(
    val accounts: List<GoogleAccountWire>,
    val cookie: String,
    val pageId: String?,
    val authUser: Int,
    val dataSyncId: String,
)

/** GoogleAccountEntity on the wire — the Room entity itself is not serializable. */
@Serializable
internal data class GoogleAccountWire(
    val email: String,
    val name: String,
    val thumbnailUrl: String,
    val pageId: String?,
    val authUser: Int,
    val cache: String?,
    val isUsed: Boolean,
    val netscapeCookie: String?,
)

@Serializable
internal data class LastfmLogin(
    val sessionKey: String,
    val username: String,
)

/** Service names rather than the domain enum, so the payload does not depend on its class shape. */
@Serializable
internal data class LoginSyncAck(
    val services: List<String>,
    /** The desktop's merged copy lets the phone receive desktop-only changes too. */
    val library: DeviceLibrarySnapshot? = null,
)
