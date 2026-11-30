package com.euthopiar.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.PersonCredit
import com.euthopiar.core.model.PersonDetail
import com.euthopiar.ui.components.AppAsyncImage
import com.euthopiar.ui.components.AppTabRow
import com.euthopiar.ui.components.ErrorState
import com.euthopiar.ui.components.PosterCard
import com.euthopiar.ui.theme.Accent
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Background
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextSecondary
import com.euthopiar.ui.theme.TextTertiary

/** Actor / crew page: photo, bio and filmography. Tapping a credit opens its details. */
@Composable
fun PersonScreen(
    personId: String,
    initialName: String?,
    onBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PersonViewModel = viewModel()
) {
    LaunchedEffect(personId) { viewModel.load(personId) }
    val state by viewModel.state.collectAsState()

    Box(modifier = modifier.fillMaxSize().background(Background)) {
        when (val s = state) {
            PersonUiState.Loading -> CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center)
            )
            PersonUiState.Error -> ErrorState(
                message = "Couldn't load ${initialName ?: "this person"}.",
                onRetry = { viewModel.load(personId, force = true) },
                modifier = Modifier.align(Alignment.Center)
            )
            is PersonUiState.Success -> PersonContent(s.person, onMediaClick)
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(Dimens.spacing8)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
        }
    }
}

@Composable
private fun PersonContent(person: PersonDetail, onMediaClick: (MediaItem) -> Unit) {
    var bioExpanded by remember { mutableStateOf(false) }
    val tabs = remember(person) {
        buildList {
            if (person.movieCredits.isNotEmpty()) add("Movies")
            if (person.tvCredits.isNotEmpty()) add("TV")
        }
    }
    var selectedTab by remember(person) { mutableStateOf(0) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = Dimens.spacing48, start = Dimens.spacing16, end = Dimens.spacing16)
            ) {
                AppAsyncImage(
                    model = person.profileUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    titleForFallback = person.name,
                    modifier = Modifier.size(140.dp).clip(CircleShape)
                )
                Spacer(Modifier.height(Dimens.spacing12))
                Text(
                    text = person.name,
                    style = AppTypography.headlineSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                val facts = listOfNotNull(
                    person.knownForDepartment,
                    person.birthday?.let { born ->
                        if (person.deathday != null) "$born – ${person.deathday}" else "Born $born"
                    },
                    person.placeOfBirth
                )
                facts.forEach {
                    Text(text = it, style = AppTypography.bodySmall, color = TextSecondary)
                }
            }
        }

        person.biography?.let { bio ->
            item {
                Text(
                    text = bio,
                    style = AppTypography.bodyMedium,
                    color = TextSecondary,
                    maxLines = if (bioExpanded) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { bioExpanded = !bioExpanded }
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16)
                )
            }
        }

        if (tabs.isEmpty()) {
            item {
                Text(
                    text = "No credits found",
                    style = AppTypography.bodyMedium,
                    color = TextTertiary,
                    modifier = Modifier.fillMaxWidth().padding(Dimens.spacing32)
                )
            }
        } else {
            item {
                AppTabRow(
                    tabs = tabs,
                    selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                    onTabSelected = { selectedTab = it },
                    modifier = Modifier.padding(horizontal = Dimens.spacing16)
                )
                Spacer(Modifier.height(Dimens.spacing12))
            }
            val credits = if (tabs.getOrNull(selectedTab) == "Movies") person.movieCredits else person.tvCredits
            // Rows of 3 keep a fixed-size poster grid inside a single scrolling list.
            items(credits.chunked(3)) { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.posterGap),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.spacing16, vertical = 6.dp)
                ) {
                    row.forEach { credit -> CreditCell(credit, onMediaClick, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            item { Spacer(Modifier.height(Dimens.spacing48)) }
        }
    }
}

@Composable
private fun CreditCell(credit: PersonCredit, onClick: (MediaItem) -> Unit, modifier: Modifier) {
    val item = credit.item
    Column(modifier = modifier) {
        PosterCard(
            posterUrl = item.posterUrl,
            title = item.title,
            onClick = { onClick(item) },
            modifier = Modifier.fillMaxWidth(),
            width = androidx.compose.ui.unit.Dp.Unspecified,
            rating = item.rating,
            year = item.year,
            type = item.type.name,
            id = item.id
        )
        credit.role?.let {
            Text(
                text = it,
                style = AppTypography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
