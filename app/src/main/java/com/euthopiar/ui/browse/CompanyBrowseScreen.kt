package com.euthopiar.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.util.TmdbBrowseApi
import com.euthopiar.ui.components.AppTabRow
import com.euthopiar.ui.components.PosterCard
import com.euthopiar.ui.theme.Accent
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Background
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextTertiary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BrowseListState(
    val items: List<MediaItem> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val failed: Boolean = false
)

class CompanyBrowseViewModel : ViewModel() {
    private val _movies = MutableStateFlow(BrowseListState())
    private val _tv = MutableStateFlow(BrowseListState())
    val movies: StateFlow<BrowseListState> = _movies.asStateFlow()
    val tv: StateFlow<BrowseListState> = _tv.asStateFlow()
    private var key: String? = null

    fun init(id: String, isNetwork: Boolean) {
        val k = "$id:$isNetwork"
        if (key == k) return
        key = k
        _movies.value = if (isNetwork) BrowseListState(hasMore = false) else BrowseListState()
        _tv.value = BrowseListState()
        loadMore(id, isNetwork, tv = false)
        loadMore(id, isNetwork, tv = true)
    }

    fun loadMore(id: String, isNetwork: Boolean, tv: Boolean) {
        val flow = if (tv) _tv else _movies
        val cur = flow.value
        if (cur.loading || !cur.hasMore) return
        flow.value = cur.copy(loading = true, failed = false)
        viewModelScope.launch {
            val result = TmdbBrowseApi.discover(id, isNetwork, tv, cur.page + 1)
            flow.value = if (result == null) {
                cur.copy(loading = false, failed = true, hasMore = false)
            } else {
                BrowseListState(
                    items = (cur.items + result.items).distinctBy { it.id },
                    page = result.page,
                    hasMore = result.hasMore
                )
            }
        }
    }
}

/** Titles from one production company or TV network. */
@Composable
fun CompanyBrowseScreen(
    companyId: String,
    name: String,
    isNetwork: Boolean,
    onBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CompanyBrowseViewModel = viewModel()
) {
    LaunchedEffect(companyId, isNetwork) { viewModel.init(companyId, isNetwork) }
    val movies by viewModel.movies.collectAsState()
    val tv by viewModel.tv.collectAsState()

    // Networks have no movies; hide empty tabs once their first load finished.
    val showMovies = movies.items.isNotEmpty() || movies.loading
    val showTv = tv.items.isNotEmpty() || tv.loading
    val tabs = buildList {
        if (showMovies) add("Movies")
        if (showTv) add("TV")
    }
    var selected by remember(tabs) { mutableIntStateOf(0) }
    val isTvTab = tabs.getOrNull(selected) == "TV"
    val state = if (isTvTab) tv else movies

    Box(modifier = modifier.fillMaxSize().background(Background)) {
        Column(name, tabs, selected, { selected = it }, onBack) {
            val listState = rememberLazyListState()
            val rows = state.items.chunked(3)
            LaunchedEffect(listState, rows.size, isTvTab) {
                androidx.compose.runtime.snapshotFlow {
                    listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                }.collect { last ->
                    if (last >= rows.size - 2) viewModel.loadMore(companyId, isNetwork, isTvTab)
                }
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(rows.size) { i ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.posterGap),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.spacing16, vertical = 6.dp)
                    ) {
                        rows[i].forEach { item ->
                            Box(Modifier.weight(1f)) {
                                PosterCard(
                                    posterUrl = item.posterUrl,
                                    title = item.title,
                                    onClick = { onMediaClick(item) },
                                    modifier = Modifier.fillMaxWidth(),
                                    width = Dp.Unspecified,
                                    rating = item.rating,
                                    year = item.year,
                                    type = item.type.name,
                                    id = item.id
                                )
                            }
                        }
                        repeat(3 - rows[i].size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(Dimens.spacing24), contentAlignment = Alignment.Center) {
                        when {
                            state.loading -> CircularProgressIndicator(color = Accent)
                            state.items.isEmpty() -> Text(
                                text = if (state.failed) "Couldn't load titles" else "No titles found",
                                style = AppTypography.bodyMedium,
                                color = TextTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Column(
    title: String,
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = Dimens.spacing16)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text(text = title, style = AppTypography.titleMedium, color = TextPrimary, maxLines = 1)
        }
        if (tabs.size > 1) {
            AppTabRow(
                tabs = tabs,
                selectedTabIndex = selected.coerceIn(0, tabs.lastIndex),
                onTabSelected = onSelect,
                modifier = Modifier.padding(horizontal = Dimens.spacing16)
            )
        }
        Spacer(Modifier.height(Dimens.spacing8))
        content()
    }
}
