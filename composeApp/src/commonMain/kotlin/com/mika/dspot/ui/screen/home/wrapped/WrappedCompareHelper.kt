package com.mika.dspot.ui.screen.home.wrapped

import com.mika.dspot.viewModel.WrappedYear

data class WrappedCompareResult(
    val matchPercent: Int,
    val sharedArtists: List<String>,
    val sharedTracks: List<String>,
)

object WrappedCompareHelper {
    private const val PREFIX = "DSPOTWRAP1:"

    fun encode(wrapped: WrappedYear): String {
        val artists = wrapped.topArtists.joinToString(",") { it.artist.name.replace(",", " ") }
        val tracks = wrapped.topTracks.joinToString(",") { it.song.title.replace(",", " ") }
        return "$PREFIX${wrapped.year}|$artists|$tracks"
    }

    fun compare(
        mine: WrappedYear,
        friendCode: String,
    ): WrappedCompareResult? {
        if (!friendCode.startsWith(PREFIX)) return null
        val parts = friendCode.removePrefix(PREFIX).split("|")
        if (parts.size < 3) return null

        val friendArtists = parts[1].split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val friendTracks = parts[2].split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        val myArtists = mine.topArtists.map { it.artist.name }
        val myTracks = mine.topTracks.map { it.song.title }

        val sharedArtists = myArtists.filter { it in friendArtists }
        val sharedTracks = myTracks.filter { it in friendTracks }

        val totalPool = (myArtists.size + myTracks.size).coerceAtLeast(1)
        val matchPercent = (((sharedArtists.size + sharedTracks.size) * 100f) / totalPool).toInt().coerceIn(0, 100)

        return WrappedCompareResult(
            matchPercent = matchPercent,
            sharedArtists = sharedArtists,
            sharedTracks = sharedTracks,
        )
    }
}

