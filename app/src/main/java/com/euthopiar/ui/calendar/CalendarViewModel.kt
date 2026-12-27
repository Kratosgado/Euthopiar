package com.euthopiar.ui.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.repository.ProviderRepository
import com.euthopiar.data.local.AppDatabase
import com.euthopiar.data.profile.ProfileManager
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class CalendarUiState(
    val today: LocalDate = LocalDate.now(),
    val days: Map<LocalDate, List<CalendarEntry>> = emptyMap(),
    val isLoading: Boolean = true
)

class CalendarViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = ProviderRepository.Default

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        observeFollowedShows()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeFollowedShows() {
        viewModelScope.launch {
            ProfileManager.getInstance(getApplication()).activeProfileId
                .flatMapLatest { profileId ->
                    combine(
                        database.watchlistDao().observeWatchlist(profileId),
                        database.playbackHistoryDao().observeHistory(null, profileId)
                    ) { saved, history ->
                        val shows = buildList {
                            history.forEach { item ->
                                val type = seriesType(item.mediaType) ?: return@forEach
                                add(CalendarShow(item.mediaId, item.title, item.posterUrl, type, item.provider))
                            }
                            saved.forEach { item ->
                                val type = seriesType(item.mediaType) ?: return@forEach
                                add(CalendarShow(item.mediaId, item.title, item.posterUrl, type))
                            }
                        }.distinctBy { it.mediaId }.take(CALENDAR_MAX_SHOWS)
                        val watched = history.filter { it.isCompleted }
                            .map { "${it.mediaId}:${it.seasonNumber}:${it.episodeNumber}" }
                            .toSet()
                        shows to watched
                    }
                }
                .distinctUntilChanged()
                .collectLatest { (shows, watched) -> load(shows, watched) }
        }
    }

    private fun seriesType(mediaType: String?): MediaType? = when (mediaType?.uppercase()) {
        MediaType.TV_SERIES.name, "TV", "SERIES" -> MediaType.TV_SERIES
        MediaType.ANIME.name -> MediaType.ANIME
        else -> null
    }

    /** Publishes each show's episodes as soon as they arrive. */
    private suspend fun load(shows: List<CalendarShow>, watched: Set<String>) = coroutineScope {
        val today = LocalDate.now()
        val entries = mutableListOf<CalendarEntry>()
        _uiState.update { it.copy(today = today, isLoading = shows.isNotEmpty()) }
        if (shows.isEmpty()) _uiState.value = CalendarUiState(today = today, isLoading = false)

        val gate = Semaphore(4)
        shows.map { show ->
            async {
                val found = gate.withPermit { fetchEntries(show, watched) }
                entries += found
                if (found.isNotEmpty()) {
                    _uiState.update { it.copy(days = groupByDay(entries, today)) }
                }
            }
        }.awaitAll()
        _uiState.value = CalendarUiState(today, groupByDay(entries, today), isLoading = false)
    }

    private suspend fun fetchEntries(show: CalendarShow, watched: Set<String>): List<CalendarEntry> {
        val detail = repository.getEpisodeSchedule(
            MediaItem(
                id = show.mediaId,
                title = show.title,
                url = "",
                posterUrl = show.posterUrl,
                type = show.type,
                provider = show.provider
            )
        ) ?: return emptyList()

        return detail.episodes.mapNotNull { episode ->
            // Season 0 holds specials, which would bury the regular schedule.
            if (episode.seasonNumber <= 0) return@mapNotNull null
            val date = parseReleaseDate(episode.releaseDate) ?: return@mapNotNull null
            CalendarEntry(
                show = show,
                season = episode.seasonNumber,
                episode = episode.episodeNumber,
                title = episode.title,
                thumbnail = episode.thumbnail,
                date = date,
                watched = "${show.mediaId}:${episode.seasonNumber}:${episode.episodeNumber}" in watched
            )
        }
    }
}
