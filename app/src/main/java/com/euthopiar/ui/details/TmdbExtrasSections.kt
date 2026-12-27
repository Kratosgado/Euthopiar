package com.euthopiar.ui.details

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.TmdbCollection
import com.euthopiar.core.model.TmdbCompany
import com.euthopiar.core.model.TmdbVideo
import com.euthopiar.ui.components.AppAsyncImage
import com.euthopiar.ui.components.PosterCard
import com.euthopiar.ui.theme.Accent
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextSecondary
import com.euthopiar.ui.theme.TextTertiary

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = AppTypography.titleMedium,
        color = TextPrimary,
        modifier = Modifier
            .padding(bottom = Dimens.spacing8)
            .semantics { heading() }
    )
}

/** Trailers, teasers, clips and behind-the-scenes videos, grouped by category. */
@Composable
internal fun VideosSection(
    videos: List<TmdbVideo>,
    onPlay: (TmdbVideo) -> Unit,
    modifier: Modifier = Modifier
) {
    if (videos.isEmpty()) return
    val grouped = remember(videos) { videos.groupBy { it.type }.toList() }
    var selected by remember(grouped) { mutableStateOf(grouped.first().first) }
    val current = grouped.firstOrNull { it.first == selected }?.second ?: grouped.first().second

    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle("Videos")
        if (grouped.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                contentPadding = PaddingValues(bottom = Dimens.spacing12)
            ) {
                items(grouped, key = { it.first }) { (type, list) ->
                    val isSelected = type == selected
                    Text(
                        text = "$type (${list.size})",
                        style = AppTypography.labelMedium,
                        color = if (isSelected) Color.Black else TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.12f))
                            .clickable { selected = type }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)) {
            items(current, key = { it.key }) { video -> VideoCard(video, onPlay) }
        }
    }
}

@Composable
private fun VideoCard(video: TmdbVideo, onPlay: (TmdbVideo) -> Unit) {
    Column(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = "Play ${video.name}") { onPlay(video) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
        ) {
            AppAsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.name,
                contentScale = ContentScale.Crop,
                titleForFallback = video.name,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
            }
        }
        Spacer(Modifier.height(Dimens.spacing4))
        Text(
            text = video.name,
            style = AppTypography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        video.seasonNumber?.let {
            Text(text = "Season $it", style = AppTypography.labelSmall, color = TextTertiary)
        }
    }
}

/** Studios (movies) or networks + studios (series), as logo tiles. */
@Composable
internal fun CompaniesSection(
    companies: List<TmdbCompany>,
    onClick: ((TmdbCompany) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (companies.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle("Production")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
            items(companies, key = { "${it.isNetwork}_${it.id}" }) { c ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .then(
                            if (onClick != null) Modifier.clickable(onClickLabel = "Browse ${c.name}") { onClick(c) }
                            else Modifier
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    if (c.logoUrl != null) {
                        // Logos are mostly dark/transparent PNGs; a light tile keeps them legible.
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.9f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            coil3.compose.AsyncImage(
                                model = c.logoUrl,
                                contentDescription = c.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(32.dp).width(80.dp)
                            )
                        }
                    } else {
                        Text(text = c.name, style = AppTypography.labelMedium, color = TextSecondary)
                    }
                }
            }
        }
    }
}

/** "Part of the X collection" rail with the other films in the franchise. */
@Composable
internal fun CollectionSection(
    collection: TmdbCollection,
    currentId: String,
    onClick: ((MediaItem) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(collection.name)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.posterGap)) {
            items(collection.items, key = { it.id }) { item ->
                PosterCard(
                    posterUrl = item.posterUrl,
                    title = item.title,
                    year = item.year,
                    rating = item.rating,
                    onClick = { if (item.id != currentId) onClick?.invoke(item) }
                )
            }
        }
    }
}

/** Dedicated "Videos" tab body. */

/** MDBList rating, tagline, studios, collection and title facts shown under the cast. */
@Composable
internal fun DetailsExtrasSection(
    extras: com.euthopiar.core.model.TmdbExtras?,
    userRating: Double?,
    onRate: (() -> Unit)?,
    onCompanyClick: ((com.euthopiar.core.model.TmdbCompany) -> Unit)?,
    onNavigateToMedia: ((com.euthopiar.core.model.MediaItem) -> Unit)?
) {
    if (extras == null && onRate == null) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16)
            .padding(bottom = Dimens.spacing20),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
    ) {
        if (onRate != null) {
            androidx.compose.material3.TextButton(onClick = onRate) {
                Text(
                    text = userRating?.let { "Your rating: ${it.toInt()}/10" } ?: "Rate this title",
                    style = AppTypography.labelLarge,
                    color = TextPrimary
                )
            }
        }
        extras?.let { x ->
            x.tagline?.let {
                Text(
                    text = "\u201C$it\u201D",
                    style = AppTypography.bodyMedium,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = TextSecondary
                )
            }
            if (x.companies.isNotEmpty()) CompaniesSection(x.companies, onClick = onCompanyClick)
            x.collection?.let { CollectionSection(it, currentId = x.tmdbId, onClick = onNavigateToMedia) }
            Column {
                x.status?.let { FactRow("Status", it) }
                x.releaseDate?.let { FactRow("Released", it) }
                x.lastAirDate?.let { FactRow("Last aired", it) }
                x.seasonCount?.let { count ->
                    val episodes = x.episodeCount?.let { ", $it episodes" }.orEmpty()
                    FactRow("Seasons", "$count$episodes")
                }
                x.originalLanguage?.let { FactRow("Original language", it) }
                x.spokenLanguages.takeIf { it.size > 1 }?.let { FactRow("Spoken languages", it.joinToString(", ")) }
                x.originCountries.takeIf { it.isNotEmpty() }?.let { FactRow("Country", it.joinToString(", ")) }
                x.budget?.let { FactRow("Budget", "$" + "%,d".format(it)) }
                x.revenue?.let { FactRow("Box office", "$" + "%,d".format(it)) }
            }
        }
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.spacing4),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16)
    ) {
        Text(text = label, style = AppTypography.bodyMedium, color = TextTertiary)
        Text(
            text = value,
            style = AppTypography.bodyMedium,
            color = TextPrimary,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
