package com.euthopiar.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors

/**
 * Full-screen source picker shown before playback when "Choose source before playing" is on.
 *
 * Selecting a row starts that source. "Play best" starts the top-ranked source once, and
 * "Always auto-start" does the same and turns the preference off for future plays.
 */
@Composable
fun PlayerSourcePicker(
    title: String,
    subtitle: String?,
    servers: List<ServerSourceOption>,
    isSearching: Boolean,
    onSelectServer: (ServerSourceOption) -> Unit,
    onDownloadServer: (ServerSourceOption) -> Unit,
    onPlayBest: () -> Unit,
    onAlwaysAutoStart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            // Swallow touches so the gesture layer underneath stays idle.
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Dimens.spacing12)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .clip(CircleShape)
                        .playerPressable(
                            role = Role.Button,
                            onClickLabel = "Back",
                            onClick = onBack
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                }
                Spacer(modifier = Modifier.size(Dimens.spacing8))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose a source",
                        style = PlayerTokens.SheetHeadline.copy(fontSize = 18.sp, lineHeight = 22.sp),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val label = listOfNotNull(title.takeIf { it.isNotBlank() }, subtitle?.takeIf { it.isNotBlank() })
                        .joinToString(" · ")
                    if (label.isNotBlank()) {
                        Text(
                            text = label,
                            style = PlayerTokens.SheetSubtitle,
                            color = EuthopiarColors.TextWhite72,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.spacing8),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                PickerPill(
                    text = "Play best",
                    isPrimary = true,
                    enabled = servers.isNotEmpty(),
                    onClick = onPlayBest
                )
                PickerPill(
                    text = "Always auto-start",
                    isPrimary = false,
                    enabled = true,
                    onClick = onAlwaysAutoStart
                )
            }

            if (servers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSearching) {
                        SearchingFooter(count = 0)
                    }
                }
            } else {
                SourcesListContent(
                    servers = servers,
                    selectedServer = null,
                    isSearching = isSearching,
                    onSelectServer = onSelectServer,
                    onDownloadServer = onDownloadServer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PickerPill(
    text: String,
    isPrimary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(Dimens.chipHeight)
            .clip(PlayerTokens.RadiusPill)
            .then(
                if (isPrimary) Modifier.background(Color.White.copy(alpha = if (enabled) 1f else 0.4f))
                else Modifier.videoOverlayGlass(shape = PlayerTokens.RadiusPill)
            )
            .playerPressable(
                isWhiteElement = isPrimary,
                role = Role.Button,
                onClickLabel = text,
                onClick = { if (enabled) onClick() }
            )
            .padding(horizontal = Dimens.spacing16),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = PlayerTokens.PillText,
            color = if (isPrimary) PlayerTokens.LabelDark else Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}
