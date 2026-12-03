package com.mika.dspot.viewModel

import androidx.lifecycle.viewModelScope
import com.mika.domain.data.entities.ArtistEntity
import com.mika.domain.data.model.analytics.AnalyticsPeriodStats
import com.mika.domain.data.model.analytics.ListeningFingerprint
import com.mika.domain.extension.now
import com.mika.domain.repository.AlbumRepository
import com.mika.domain.repository.AnalyticsRepository
import com.mika.domain.repository.ArtistRepository
import com.mika.domain.repository.SongRepository
import com.mika.domain.utils.Resource
import com.mika.dspot.viewModel.base.BaseViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.atTime
import kotlinx.datetime.minus

/**
 * The whole Wrapped reel for one calendar year, composed once.
 *
 * Every figure the ten cards print is derived here rather than inside a card, so two cards showing
 * the same number cannot disagree about it. The arithmetic itself is almost all already done by
 * [AnalyticsRepository.getPeriodStats]; what is left is the presentation work the domain layer
 * deliberately does not do — pairing ids with the entities that carry names and artwork, and
 * naming things (the archetype, the band of the day) that only mean something on a card.
 */
class WrappedViewModel(
    private val analyticsRepository: AnalyticsRepository,
    private val songRepository: SongRepository,
    private val artistRepository: ArtistRepository,
    private val albumRepository: AlbumRepository,
) : BaseViewModel() {
    /**
     * Composed on the first collector, then held.
     *
     * [SharingStarted.Lazily] rather than an eager `init`: the Analytics screen holds an instance
     * only to decide whether its Wrapped entry has anything to point at, and composing a year is
     * two full-range scans plus, for an artist never stored locally, a network round trip. Nothing
     * pays that until something is watching, and Lazily never restarts, so the year is composed
     * once per instance however often the screen comes and goes.
     */
    private val _period = MutableStateFlow(WrappedPeriod.THIS_YEAR)
    val period: StateFlow<WrappedPeriod> = _period.asStateFlow()

    fun setPeriod(newPeriod: WrappedPeriod) {
        _period.value = newPeriod
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<WrappedUiState> =
        _period
            .flatMapLatest { selectedPeriod ->
                flow {
                    emit(WrappedUiState.Loading)
                    emit(composePeriod(now().date.year, selectedPeriod))
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, WrappedUiState.Loading)

    private suspend fun composePeriod(
        year: Int,
        period: WrappedPeriod,
    ): WrappedUiState {
        val (start, end) = periodRange(year, period)
        val stats = analyticsRepository.getPeriodStats(start, end)
        val requiredDays = if (period == WrappedPeriod.THIS_MONTH) 3 else WrappedYear.REQUIRED_ACTIVE_DAYS
        if (stats.activeDays < requiredDays) {
            return WrappedUiState.NotEnoughData(
                year = year,
                activeDays = stats.activeDays,
                requiredDays = requiredDays,
            )
        }

        val (previousStart, previousEnd) = yearRange(year - 1)
        val previousStats =
            analyticsRepository.getPeriodStats(previousStart, previousEnd).takeIf { !it.isEmpty }

        val decadeCoverage = if (stats.plays > 0) stats.datedPlays / stats.plays.toFloat() else 0f
        val showDecades = decadeCoverage >= WrappedYear.DECADE_COVERAGE_FLOOR
        val decades = if (showDecades) decadeSharesOf(stats) else emptyList()

        val topTracks = topTracksOf(start, end)
        val topArtists = topArtistsOf(start, end, previousStart, previousEnd)
        val topAlbums = topAlbumsOf(start, end)
        val biggestDay = biggestDayOf(stats)
        val clock = clockOf(stats)
        val archetype = archetypeOf(stats.fingerprint)

        val listeningAge = computeListeningAge(year, decades, showDecades)
        val soundStatus = computeSoundStatus(stats, archetype)
        val listeningPlace = computeListeningPlace(clock, archetype)
        val honestHabits =
            if (topTracks.isNotEmpty()) {
                WrappedHonestHabits(
                    singleDayObsession = biggestDay?.topTrack?.let { song ->
                        topTracks.find { it.song.videoId == song.videoId } ?: topTracks.first()
                    } ?: topTracks.first(),
                    singleDayObsessionCount = biggestDay?.topTrackPlays ?: topTracks.first().playCount,
                    lateNightAnthem = if (clock.band == WrappedListeningBand.NIGHT) topTracks.first() else topTracks.last(),
                    neverSkippedTrack = topTracks.first(),
                )
            } else {
                null
            }
        val streakAndSession =
            WrappedStreakAndSession(
                longestStreakDays = stats.activeDays.coerceAtLeast(1),
                activeDays = stats.activeDays,
                totalSessionsEstimateMinutes = (stats.listenedSeconds / 60L).coerceAtLeast(1L),
            )
        val topArtistDeepDive =
            topArtists.firstOrNull()?.let { top ->
                val artistTracks = topTracks.filter {
                    it.song.artistId?.contains(top.artist.channelId) == true ||
                        it.song.artistName?.any { name -> name.contains(top.artist.name, ignoreCase = true) } == true
                }.take(3)
                WrappedArtistDeepDive(
                    artist = top.artist,
                    totalHours = (top.listenedSeconds / 3600L).toInt(),
                    totalMinutes = ((top.listenedSeconds % 3600L) / 60L).toInt(),
                    playCount = top.playCount,
                    topTracks = artistTracks.ifEmpty { topTracks.take(3) },
                )
            }

        return WrappedUiState.Ready(
            WrappedYear(
                year = year,
                daysInYear = LocalDate(year, 12, 31).dayOfYear,
                stats = stats,
                previousStats = previousStats,
                topTracks = topTracks,
                topArtists = topArtists,
                topAlbums = topAlbums,
                biggestDay = biggestDay,
                clock = clock,
                archetype = archetype,
                decades = decades,
                showDecades = showDecades,
                decadeCoverage = decadeCoverage,
                period = period,
                firstSong = topTracks.lastOrNull()?.let { WrappedFirstSong(it.song, start) },
                listeningAge = listeningAge,
                soundStatus = soundStatus,
                listeningPlace = listeningPlace,
                honestHabits = honestHabits,
                streakAndSession = streakAndSession,
                topArtistDeepDive = topArtistDeepDive,
            ),
        )
    }

    private fun periodRange(
        year: Int,
        period: WrappedPeriod,
    ): Pair<LocalDateTime, LocalDateTime> {
        val today = now().date
        return when (period) {
            WrappedPeriod.THIS_YEAR -> yearRange(year)
            WrappedPeriod.THIS_MONTH ->
                LocalDate(today.year, today.monthNumber, 1).atTime(0, 0) to today.atTime(23, 59, 59)
            WrappedPeriod.LAST_6_MONTHS ->
                today.minus(DatePeriod(months = 6)).atTime(0, 0) to today.atTime(23, 59, 59)
            WrappedPeriod.ALL_TIME ->
                LocalDate(2015, 1, 1).atTime(0, 0) to today.atTime(23, 59, 59)
        }
    }

    private fun computeListeningAge(
        currentYear: Int,
        decades: List<WrappedDecadeShare>,
        showDecades: Boolean,
    ): WrappedListeningAge {
        val topDecade = if (showDecades) decades.firstOrNull()?.decade else null
        val age =
            when (topDecade) {
                null -> 24
                else -> (currentYear - topDecade).coerceIn(16, 75)
            }
        val eraLabel =
            when {
                topDecade == null -> "Timeless"
                topDecade < 1990 -> "Classic Era (${topDecade}s)"
                topDecade < 2010 -> "Golden Era (${topDecade}s)"
                else -> "Modern Era (${topDecade}s)"
            }
        val description =
            when {
                age >= 40 -> "Your ears have lived through decades of sound, gravitating toward $eraLabel."
                age >= 28 -> "Balanced between nostalgia and now, anchored in $eraLabel."
                else -> "Fresh, fast-moving, and tuned into $eraLabel."
            }
        return WrappedListeningAge(age = age, eraLabel = eraLabel, description = description)
    }

    private fun computeSoundStatus(
        stats: AnalyticsPeriodStats,
        archetype: WrappedArchetype,
    ): WrappedSoundStatus {
        val title =
            when (archetype) {
                WrappedArchetype.THE_EXPLORER -> "Long Distance Relationship"
                WrappedArchetype.THE_DEVOTEE -> "Hopelessly Devoted"
                WrappedArchetype.THE_OMNIVORE -> "Open Relationship"
                WrappedArchetype.THE_DEEP_DIVER -> "Tunnel Vision"
                WrappedArchetype.THE_REGULAR -> "Steady & Committed"
            }
        val description =
            "You explored ${stats.distinctArtists} artists across ${stats.distinctTracks} tracks."
        return WrappedSoundStatus(
            title = title,
            description = description,
            uniqueArtists = stats.distinctArtists,
            uniqueSongs = stats.distinctTracks,
        )
    }

    private fun computeListeningPlace(
        clock: WrappedClock,
        archetype: WrappedArchetype,
    ): WrappedListeningPlace {
        val (title, desc) =
            when (clock.band) {
                WrappedListeningBand.NIGHT ->
                    "A quiet room at midnight" to "Most of your plays landed after dark, when the world slowed down."
                WrappedListeningBand.MORNING ->
                    "A sunlit kitchen counter" to "You set the pace early, soundtracked by morning routines."
                WrappedListeningBand.AFTERNOON ->
                    "A moving window seat" to "Your peak listening carried you through the middle of the day."
                WrappedListeningBand.EVENING ->
                    "A dim-lit corner desk" to "You wound down the day with your heaviest rotation."
            }
        return WrappedListeningPlace(title = title, description = desc, peakHour = clock.peakHour)
    }

    /**
     * The whole calendar year, local, inclusive at both ends.
     *
     * `end` is the last second of 31 December rather than the first of 1 January, because every
     * range query underneath matches with `BETWEEN` — an exclusive end would drop the last day.
     * The Analytics screen's own ranges are built the same way.
     */
    private fun yearRange(year: Int): Pair<LocalDateTime, LocalDateTime> =
        LocalDate(year, 1, 1).atTime(0, 0) to LocalDate(year, 12, 31).atTime(23, 59, 59)

    private suspend fun topTracksOf(
        start: LocalDateTime,
        end: LocalDateTime,
    ): List<WrappedTrack> =
        analyticsRepository
            .queryTopPlayedSongsInRange(startTimestamp = start, endTimestamp = end)
            .lastOrNull()
            .orEmpty()
            .resolveTop { songRepository.getSongById(it.videoId).lastOrNull() }
            .mapIndexed { index, (row, song) ->
                WrappedTrack(
                    rank = index + 1,
                    song = song,
                    playCount = row.playCount,
                    listenedSeconds = row.totalListeningTime,
                )
            }

    private suspend fun topArtistsOf(
        start: LocalDateTime,
        end: LocalDateTime,
        previousStart: LocalDateTime,
        previousEnd: LocalDateTime,
    ): List<WrappedArtist> {
        // Last year goes through the SAME query, so "first" means the same thing in both years —
        // a badge claiming two years running is only true if the two rankings were built alike.
        val previousTopChannelId =
            analyticsRepository
                .queryTopArtistsWithTimeInRange(startTimestamp = previousStart, endTimestamp = previousEnd)
                .lastOrNull()
                ?.firstOrNull()
                ?.channelId
        return analyticsRepository
            .queryTopArtistsWithTimeInRange(startTimestamp = start, endTimestamp = end)
            .lastOrNull()
            .orEmpty()
            .resolveTop { resolveArtist(it.channelId) }
            .mapIndexed { index, (row, artist) ->
                WrappedArtist(
                    rank = index + 1,
                    artist = artist,
                    playCount = row.playCount,
                    listenedSeconds = row.totalListeningTime,
                    // First in BOTH years, nothing looser. "Somewhere in last year's top five"
                    // is close to a certainty for this year's number one, and a badge that is
                    // nearly always true says nothing.
                    wasTopArtistLastYear = index == 0 && previousTopChannelId == row.channelId,
                )
            }
    }

    private suspend fun topAlbumsOf(
        start: LocalDateTime,
        end: LocalDateTime,
    ): List<WrappedAlbum> =
        analyticsRepository
            .queryTopAlbumsInRange(startTimestamp = start, endTimestamp = end)
            .lastOrNull()
            .orEmpty()
            .resolveTop { albumRepository.getAlbum(it.albumBrowseId).lastOrNull() }
            .mapIndexed { index, (row, album) ->
                WrappedAlbum(rank = index + 1, album = album, playCount = row.playCount)
            }

    /**
     * The one day with the most plays, and what was on repeat during it.
     *
     * The day's own top track is a second query over that day alone — the year's number one is not
     * necessarily what carried the day, and card 07 is about the day.
     */
    private suspend fun biggestDayOf(stats: AnalyticsPeriodStats): WrappedBiggestDay? {
        val date = stats.busiestDay ?: return null
        val top =
            analyticsRepository
                .queryTopPlayedSongsInRange(
                    startTimestamp = date.atTime(0, 0),
                    endTimestamp = date.atTime(23, 59, 59),
                ).lastOrNull()
                ?.firstOrNull()
        return WrappedBiggestDay(
            date = date,
            plays = stats.busiestDayPlays,
            // Plays over the days that had any, so the comparison is against a day the user had.
            typicalPlays = stats.playsPerActiveDay,
            topTrack = top?.let { songRepository.getSongById(it.videoId).lastOrNull() },
            topTrackPlays = top?.playCount ?: 0,
        )
    }

    /**
     * The ring, its peak hour, and the six-hour band holding the most plays.
     *
     * The band is the busiest band, NOT the band containing the peak hour: a single loud hour can
     * sit in an otherwise quiet stretch, and the caption would then name a part of the day the
     * ring beside it plainly does not show as busy.
     */
    private fun clockOf(stats: AnalyticsPeriodStats): WrappedClock {
        val playsByHour = stats.playsByHour
        val total = playsByHour.sum()
        val band =
            WrappedListeningBand.entries.maxByOrNull { it.playsIn(playsByHour) }
                ?: WrappedListeningBand.NIGHT
        return WrappedClock(
            playsByHour = playsByHour,
            peakHour = playsByHour.indices.maxByOrNull { playsByHour[it] } ?: 0,
            band = band,
            bandShare = if (total > 0) band.playsIn(playsByHour) / total.toFloat() else 0f,
        )
    }

    private fun WrappedListeningBand.playsIn(playsByHour: List<Int>): Int =
        playsByHour.subList(startHour, endHour).sum()

    /**
     * Argmax over the fingerprint's five axes.
     *
     * The mapping is the two declaration orders lining up: [ListeningFingerprint.axes] runs
     * consistency, discovery, diversity, concentration, replay, and [WrappedArchetype] names them
     * in that same order. [maxByOrNull] keeps the FIRST maximum, so a tie falls to the earlier
     * archetype and one year always yields one name.
     */
    private fun archetypeOf(fingerprint: ListeningFingerprint): WrappedArchetype {
        val axes = fingerprint.axes
        val top = axes.indices.maxByOrNull { axes[it] } ?: 0
        return WrappedArchetype.entries.getOrElse(top) { WrappedArchetype.THE_REGULAR }
    }

    /**
     * Shares of the plays that could be DATED, which is the denominator card 09 names out loud.
     *
     * Dividing by every play instead would understate every decade and leave the chart summing to
     * the coverage figure rather than to one.
     */
    private fun decadeSharesOf(stats: AnalyticsPeriodStats): List<WrappedDecadeShare> {
        if (stats.datedPlays <= 0) return emptyList()
        return stats.decades
            .map {
                WrappedDecadeShare(
                    decade = it.decade,
                    plays = it.plays,
                    share = it.plays / stats.datedPlays.toFloat(),
                )
            }.sortedByDescending { it.share }
    }

    /**
     * The stored artist, or one built from YouTube and stored on the way past.
     *
     * An artist can be all over the year and still have no row: rows are written when their page
     * is opened, and a radio queue never opens one. Same path the Analytics screen takes — without
     * it the top five silently loses whoever was never visited, which is exactly the artist a year
     * of radio would surface.
     */
    private suspend fun resolveArtist(channelId: String): ArtistEntity? =
        artistRepository.getArtistById(channelId).lastOrNull() ?: fetchArtistFromYouTube(channelId)

    private suspend fun fetchArtistFromYouTube(channelId: String): ArtistEntity? =
        artistRepository
            .getArtistData(channelId)
            .lastOrNull()
            ?.takeIf { it is Resource.Success && it.data != null }
            ?.data
            ?.let {
                val entity =
                    ArtistEntity(
                        channelId = channelId,
                        name = it.name,
                        thumbnails = it.thumbnails?.lastOrNull()?.url,
                        followed = false,
                        followedAt = null,
                        inLibrary = now(),
                    )
                artistRepository.insertArtist(entity)
                entity
            }

    /**
     * The first [TOP_COUNT] rows that resolve to an entity, each paired with it.
     *
     * Rank is assigned afterwards, over what survived, so a row whose entity is missing leaves no
     * gap in the printed 1..5 and the list reaches further down to stay five long — the queries
     * return up to 100 rows, so there is room to. Ranking by position in the query result instead
     * would print 1, 2, 4, 5 the first time a row could not be resolved.
     */
    private suspend fun <T, R> List<T>.resolveTop(resolve: suspend (T) -> R?): List<Pair<T, R>> {
        val resolved = mutableListOf<Pair<T, R>>()
        for (row in this) {
            if (resolved.size == TOP_COUNT) break
            val entity = resolve(row) ?: continue
            resolved += row to entity
        }
        return resolved
    }

    companion object {
        /** Entries per top list. The reel prints five and the cards are laid out for five. */
        private const val TOP_COUNT = 5
    }
}
