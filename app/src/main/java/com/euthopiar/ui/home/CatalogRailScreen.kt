package com.euthopiar.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.StreamingProvider
import com.euthopiar.core.util.TmdbHomeDiscoveryClient
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.ui.components.EuthopiarBackButton
import com.euthopiar.ui.components.EuthopiarStickyHeaderBar
import com.euthopiar.ui.components.LocalCardScaleMode
import com.euthopiar.ui.components.MediaCard
import com.euthopiar.ui.theme.AppHeadingFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarHeaderTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextTertiary
import com.euthopiar.ui.theme.gpuStaggeredEntrance
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Lightweight in-memory handoff keeping route arguments tiny and opening the Catalog Rail sub-page
 * instantaneously with the already-loaded preview items (zero blank flash).
 */
object CatalogRailSession {
    @Volatile
    var payload: Payload? = null

    data class Payload(
        val key: String,
        val title: String,
        val initialItems: List<MediaItem>,
        val provider: StreamingProvider,
        val presets: List<ContentRegionPreset>
    )
}

/**
 * Dedicated full-screen Catalog Rail explorer pushed laterally from Home when tapping any
 * expandable rail header (`Title ›`) or trailing `View more` card. Keeps Home serene and fast.
 */
@Composable
fun CatalogRailScreen(
    routeKey: String,
    fallbackTitle: String,
    fallbackProviderId: String,
    onBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val session = remember(routeKey) {
        CatalogRailSession.payload?.takeIf { it.key == routeKey }
    }
    val title = session?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
    val provider = session?.provider
        ?: StreamingProvider.entries.firstOrNull { it.id == fallbackProviderId }
        ?: StreamingProvider.ALL
    val presets = session?.presets ?: listOf(ContentRegionPreset.GLOBAL)

    val canPaginate = remember(title, provider, presets) {
        TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow(title, provider, presets) != null
    }

    var items by remember(routeKey) {
        mutableStateOf(
            session?.initialItems
                ?.distinctBy { "${it.type.name}|${it.id}" }
                .orEmpty()
        )
    }
    var currentPage by remember(routeKey) { mutableIntStateOf(if (items.isNotEmpty()) 1 else 0) }
    var isLoading by remember(routeKey) { mutableStateOf(false) }
    var isExhausted by remember(routeKey) { mutableStateOf(!canPaginate) }
    var loadError by remember(routeKey) { mutableStateOf<String?>(null) }
    var retryToken by remember(routeKey) { mutableIntStateOf(0) }

    val gridState = rememberLazyGridState()
    val hazeState = rememberHazeState()
    val isAmoled = LocalAmoledMode.current
    val screenBg = if (isAmoled) EuthopiarColors.AmoledBackground else EuthopiarColors.Background
    val windowDimensions = rememberWindowDimensions()
    val density = LocalDensity.current
    val reduceMotion = LocalReduceMotion.current
    val revealedKeys = remember(routeKey) { mutableSetOf<Any>() }

    // Fetch next page when opening empty or when scrolling within 6 tiles of the end
    val shouldFetchMore by remember(isExhausted, isLoading, canPaginate) {
        derivedStateOf {
            if (!canPaginate || isExhausted || isLoading) return@derivedStateOf false
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            items.isEmpty() || (total > 0 && lastVisible >= total - 6)
        }
    }

    LaunchedEffect(shouldFetchMore, currentPage, retryToken) {
        if (!shouldFetchMore || isLoading || isExhausted) return@LaunchedEffect
        val nextPage = currentPage + 1
        if (nextPage > TmdbHomeDiscoveryClient.MAX_EXPANDED_PAGES) {
            isExhausted = true
            return@LaunchedEffect
        }
        isLoading = true
        loadError = null
        try {
            val fetched = TmdbHomeDiscoveryClient.fetchMoreItemsForRow(
                rowTitle = title,
                provider = provider,
                presets = presets,
                page = nextPage
            )
            if (fetched.isEmpty()) {
                if (items.isEmpty()) {
                    loadError = "Couldn't load titles right now"
                } else {
                    isExhausted = true
                }
            } else {
                val seen = items.mapTo(HashSet()) { "${it.type.name}|${it.id}" }
                val added = fetched.filter { seen.add("${it.type.name}|${it.id}") }
                currentPage = nextPage
                if (added.isNotEmpty()) {
                    items = items + added
                } else if (nextPage >= 2) {
                    isExhausted = true
                }
                if (nextPage >= TmdbHomeDiscoveryClient.MAX_EXPANDED_PAGES) {
                    isExhausted = true
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            if (items.isEmpty()) loadError = "Couldn't load titles right now"
        } finally {
            isLoading = false
        }
    }

    val headerScrollFraction by remember {
        derivedStateOf {
            val px = if (gridState.firstVisibleItemIndex == 0) {
                gridState.firstVisibleItemScrollOffset.toFloat()
            } else {
                1000f
            }
            EuthopiarHeaderTokens.scrollRevealFraction(
                scrollOffsetPx = px,
                distancePx = with(density) { 80.dp.toPx() }
            )
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerBarH = EuthopiarHeaderTokens.barHeight(windowDimensions.isCompactHeight)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val providerLogoRes = streamingProviderLogoRes(provider)
    val adaptiveCardMode = if (windowDimensions.widthDp < 440.dp) CardScaleMode.COMPACT else LocalCardScaleMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(screenBg)
        ) {
            CompositionLocalProvider(LocalCardScaleMode provides adaptiveCardMode) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = if (windowDimensions.isWideViewport) 140.dp else 104.dp),
                    contentPadding = PaddingValues(
                        start = windowDimensions.horizontalMargin,
                        end = windowDimensions.horizontalMargin,
                        top = statusTop + headerBarH + 14.dp,
                        bottom = navBottom + 28.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> "${item.type.name}_${item.id}" },
                        contentType = { _, _ -> "rail_grid_card" }
                    ) { index, item ->
                        MediaCard(
                            item = item,
                            onClick = { onMediaClick(item) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (!reduceMotion && index < 12) {
                                        Modifier.gpuStaggeredEntrance(
                                            key = "cr_${routeKey}_${item.type.name}_${item.id}",
                                            index = index % 6,
                                            revealedKeys = revealedKeys
                                        )
                                    } else Modifier
                                )
                        )
                    }

                    if (isLoading) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "rail_loading_footer") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = EuthopiarColors.TextWhite72,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    } else if (loadError != null && items.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "rail_error_state") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp)
                            ) {
                                Text(
                                    text = loadError.orEmpty(),
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 14.sp,
                                    color = TextTertiary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                            onClick = {
                                                loadError = null
                                                retryToken++
                                            }
                                        )
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_retry),
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    } else if (isExhausted && items.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "rail_end_footer") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_all_loaded, items.size),
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextTertiary
                                )
                            }
                        }
                    }
                }
            }
        }

        EuthopiarStickyHeaderBar(
            visible = true,
            glassFraction = { headerScrollFraction },
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                EuthopiarBackButton(
                    onClick = onBack
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontFamily = AppHeadingFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (items.isNotEmpty()) {
                        Text(
                            text = "${items.size} titles",
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = TextTertiary,
                            maxLines = 1
                        )
                    }
                }
                if (providerLogoRes != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Image(
                        painter = painterResource(id = providerLogoRes),
                        contentDescription = provider.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = Dimens.HairlineWidth,
                                color = Color.White.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(8.dp)
                            )
                    )
                }
            }
        }
    }
}
