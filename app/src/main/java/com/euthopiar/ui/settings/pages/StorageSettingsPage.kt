package com.euthopiar.ui.settings.pages

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.data.backup.BackupSummary
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.download.DownloadEngine
import com.euthopiar.download.DownloadRepository
import com.euthopiar.download.DownloadStorageVolume
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.settings.components.PlaybackV3SegmentedRow
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3DrawerHeaderRow
import com.euthopiar.ui.settings.components.SettingsV3DrawerWell
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatBytesSplit(bytes: Long): Pair<String, String> = when {
    bytes <= 0L -> "0.00" to "MB"
    bytes < 1024L -> String.format(Locale.US, "%d", bytes) to "B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f", bytes / 1024f) to "KB"
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f", bytes / (1024f * 1024f)) to "MB"
    else -> String.format(Locale.US, "%.2f", bytes / (1024f * 1024f * 1024f)) to "GB"
}

/**
 * System Category V3 — Storage & cache.
 *
 * - Hero disk usage slab with stacked Cache / Downloads / Config bar, synchronized drain animation,
 *   and primary white "Clear all" pill.
 * - Cache maintenance slab with recessed auto-cleanup controls (Max cache limit + Delete stale after
 *   white segmented selectors), P2P exit cleanup, and collapsed Cache breakdown drawer.
 * - Downloads slab with Wi-Fi toggle and volume picker nav row.
 * - Backup & restore slab with Export / Import actions and inspection preview modal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageSettingsPage(
    onBack: () -> Unit,
    viewModel: StorageSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarController = LocalSnackbarController.current

    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsState()
    val cacheBreakdown by viewModel.cacheBreakdown.collectAsState()
    val clearingCategory by viewModel.clearingCategory.collectAsState()
    val autoCleanupEnabled by viewModel.autoCleanupEnabled.collectAsState()
    val maxCacheLimitMb by viewModel.maxCacheLimitMb.collectAsState()
    val cacheRetentionDays by viewModel.cacheRetentionDays.collectAsState()
    val autoClearP2pOnExit by viewModel.autoClearP2pOnExit.collectAsState()
    val lastAutoCleanTimestamp by viewModel.lastAutoCleanTimestamp.collectAsState()
    val lastAutoCleanReclaimedBytes by viewModel.lastAutoCleanReclaimedBytes.collectAsState()
    val downloadsSizeBytes by viewModel.downloadsSizeBytes.collectAsState()
    val configSizeBytes by viewModel.configSizeBytes.collectAsState()
    val customDownloadDir by viewModel.customDownloadDir.collectAsState()
    val isCalculating by viewModel.isCalculating.collectAsState()
    val isClearing by viewModel.isClearing.collectAsState()
    val wifiOnlyDownloads by viewModel.wifiOnlyDownloads.collectAsState()

    var showClearConfirmation by remember { mutableStateOf(false) }
    var showDownloadVolumeDialog by remember { mutableStateOf(false) }
    var availableDownloadVolumes by remember { mutableStateOf<List<DownloadStorageVolume>>(emptyList()) }
    var unwritablePathWarning by remember { mutableStateOf<String?>(null) }
    var isDrainAnimating by remember { mutableStateOf(false) }
    var startingDrainBytes by remember { mutableStateOf(0L) }
    var breakdownExpanded by rememberSaveable { mutableStateOf(false) }

    val backupUiState by viewModel.backupUiState.collectAsState()
    val isExporting = backupUiState is BackupUiState.Exporting
    val isImporting = backupUiState is BackupUiState.Inspecting || backupUiState is BackupUiState.Restoring

    LaunchedEffect(backupUiState) {
        val state = backupUiState
        if (state is BackupUiState.ExportSuccess) {
            snackbarController.show(state.message)
            viewModel.dismissBackupState()
        }
    }

    val animatedByteSize = remember { Animatable(cacheSizeBytes.toFloat().coerceAtLeast(0f)) }
    val trackPulseAlpha = remember { Animatable(0f) }

    LaunchedEffect(cacheSizeBytes) {
        if (!isDrainAnimating && !isClearing) {
            animatedByteSize.snapTo(cacheSizeBytes.toFloat())
        }
    }

    val (currentNumeral, currentUnit) = remember(animatedByteSize.value, isDrainAnimating) {
        if (isDrainAnimating) {
            val v = animatedByteSize.value
            if (startingDrainBytes >= 1024L * 1024L * 1024L) {
                val gbs = maxOf(0f, v) / (1024f * 1024f * 1024f)
                val unit = if (v <= 0.001f) "MB" else "GB"
                String.format(Locale.US, "%.2f", gbs) to unit
            } else {
                val mbs = maxOf(0f, v) / (1024f * 1024f)
                String.format(Locale.US, "%.2f", mbs) to "MB"
            }
        } else {
            formatBytesSplit(animatedByteSize.value.toLong().coerceAtLeast(0L))
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: Exception) {}
            val resolvedPath = DownloadEngine.resolveTreeUriToPath(uri)
            coroutineScope.launch {
                val isWritable = viewModel.isDirectoryWritable(resolvedPath)
                if (isWritable) {
                    viewModel.setCustomDownloadDir(resolvedPath)
                    snackbarController.show("Download directory updated")
                } else {
                    unwritablePathWarning = resolvedPath
                }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportConfiguration(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectBackup(uri)
        }
    }

    fun triggerCacheClear() {
        showClearConfirmation = false
        isDrainAnimating = true
        startingDrainBytes = animatedByteSize.value.toLong()

        coroutineScope.launch {
            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}

            viewModel.clearCacheSuspend()

            if (reduceMotion) {
                animatedByteSize.snapTo(0f)
                isDrainAnimating = false
            } else {
                val drainEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                launch {
                    animatedByteSize.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = drainEasing)
                    )
                }
                delay(220L)
                launch {
                    trackPulseAlpha.animateTo(
                        targetValue = 0.20f,
                        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)
                    )
                    trackPulseAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)
                    )
                }
                delay(200L)
                isDrainAnimating = false
            }

            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
            snackbarController.show("Cache cleared successfully")
        }
    }

    val retentionOptions = remember { listOf(3, 7, 14, 30) }
    val cacheLimitOptions = remember { listOf(250, 500, 1024, 2048) }
    val categoryEntries = remember {
        listOf(
            Triple(CacheCategory.IMAGES, "Images & artwork", "Posters, backdrops & logos"),
            Triple(CacheCategory.VIDEO_BUFFERS, "Video & stream buffers", "Playback & seek chunks"),
            Triple(CacheCategory.P2P_TORRENT, "P2P torrent cache", "BitTorrent pieces"),
            Triple(CacheCategory.METADATA_AND_TEMP, "Metadata & temp", "Catalog shards & APKs")
        )
    }

    val isCacheEmpty = animatedByteSize.value <= 0f && !isDrainAnimating && !isCalculating

    SettingsScaffold(
        title = "Storage & cache",
        onBack = onBack,
        modifier = modifier
    ) { _ ->
        Spacer(modifier = Modifier.height(4.dp))

        // Hero Disk Usage Slab
        SettingsV3Slab(isAmoled = isAmoled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.spacing16)
            ) {
                Text(
                    text = "Local disk usage",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingsV3Tokens.TextSecondary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isCalculating && cacheSizeBytes == 0L) "—" else "$currentNumeral $currentUnit",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                letterSpacing = (-0.6).sp,
                                color = SettingsV3Tokens.TextPrimary
                            ).tabularNumbers(),
                            maxLines = 1
                        )
                        Text(
                            text = if (isCalculating && cacheSizeBytes == 0L) "calculating" else "cached",
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = SettingsV3Tokens.TextMuted
                            ),
                            modifier = Modifier.padding(bottom = 4.dp),
                            maxLines = 1
                        )
                    }

                    val heroActionLoading = isDrainAnimating || isClearing || isCalculating
                    val heroActionEnabled = !isCacheEmpty && !heroActionLoading
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (heroActionEnabled || heroActionLoading) SettingsV3Tokens.ActiveWhite
                                else SettingsV3Tokens.well(isAmoled)
                            )
                            .border(
                                width = if (heroActionEnabled || heroActionLoading) 0.dp else 0.75.dp,
                                color = SettingsV3Tokens.Hairline,
                                shape = CircleShape
                            )
                            .pressable(
                                scaleDown = 0.96f,
                                enabled = heroActionEnabled,
                                role = Role.Button,
                                onClick = { showClearConfirmation = true }
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (heroActionLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = SettingsV3Tokens.DarkInk,
                                strokeWidth = 1.75.dp
                            )
                        } else {
                            Text(
                                text = if (isCacheEmpty) "Cleared" else "Clear all",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    color = if (heroActionEnabled) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextMuted
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Stacked bar (Cache / Downloads / Config) with synchronized drain + pulse
                val currentCache = animatedByteSize.value.toLong().coerceAtLeast(0L)
                val totalBytesSum = maxOf(currentCache + downloadsSizeBytes + configSizeBytes, 1024L * 1024L * 64L).toFloat()
                val cacheFraction = (currentCache.toFloat() / totalBytesSum).coerceIn(0f, 0.72f)
                val downloadsFraction = (downloadsSizeBytes.toFloat() / totalBytesSum).coerceIn(0f, 0.72f)
                val configFraction = (configSizeBytes.toFloat() / totalBytesSum).coerceIn(0.04f, 0.25f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gapPx = 3.dp.toPx()
                        val cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        var cursorX = 0f

                        if (cacheFraction > 0.005f) {
                            val w = (size.width * cacheFraction).coerceAtMost(size.width - cursorX)
                            if (w > 0f) {
                                drawRoundRect(
                                    color = Color(0xFFF5F5F7).copy(alpha = 0.92f),
                                    topLeft = Offset(cursorX, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = cornerRadius
                                )
                                cursorX += w + gapPx
                            }
                        }

                        if (downloadsFraction > 0.005f && cursorX < size.width) {
                            val w = (size.width * downloadsFraction).coerceAtMost(size.width - cursorX)
                            if (w > 0f) {
                                drawRoundRect(
                                    color = Color(0xFFEDEDF0).copy(alpha = 0.54f),
                                    topLeft = Offset(cursorX, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = cornerRadius
                                )
                                cursorX += w + gapPx
                            }
                        }

                        if (configFraction > 0f && cursorX < size.width) {
                            val w = (size.width * configFraction).coerceAtMost(size.width - cursorX)
                            if (w > 0f) {
                                drawRoundRect(
                                    color = Color(0xFFEDEDF0).copy(alpha = 0.28f),
                                    topLeft = Offset(cursorX, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = cornerRadius
                                )
                            }
                        }

                        if (trackPulseAlpha.value > 0.01f) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = trackPulseAlpha.value),
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = cornerRadius
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val (dlNumeral, dlUnit) = remember(downloadsSizeBytes) { formatBytesSplit(downloadsSizeBytes) }
                val (cfgNumeral, cfgUnit) = remember(configSizeBytes) { formatBytesSplit(configSizeBytes) }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DiskLegendItem(label = "Cache $currentNumeral $currentUnit", fillAlpha = 0.92f, hollow = false)
                    DiskLegendItem(label = "Downloads $dlNumeral $dlUnit", fillAlpha = 0.54f, hollow = false)
                    DiskLegendItem(label = "Config $cfgNumeral $cfgUnit", fillAlpha = 0.52f, hollow = true)
                }
            }
        }

        // 1 · Cache maintenance
        SettingsV3SectionLabel(title = "Cache maintenance")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Automatic cleanup",
                subtitle = "Prunes expired video & P2P chunks",
                checked = autoCleanupEnabled,
                onCheckedChange = { viewModel.setAutoCleanupEnabled(it) }
            )

            SettingsV3DrawerWell(isAmoled = isAmoled, expanded = autoCleanupEnabled) {
                PlaybackV3SegmentedRow(
                    title = "Max cache limit",
                    readout = if (maxCacheLimitMb >= 1024) "${maxCacheLimitMb / 1024} GB" else "$maxCacheLimitMb MB",
                    options = cacheLimitOptions,
                    selected = maxCacheLimitMb,
                    onSelected = { viewModel.setMaxCacheLimitMb(it) },
                    labelProvider = { if (it >= 1024) "${it / 1024}G" else "${it}M" }
                )

                SettingsV3Divider()

                val staleReadout = remember(lastAutoCleanTimestamp, lastAutoCleanReclaimedBytes) {
                    if (lastAutoCleanTimestamp > 0L) {
                        val (recNum, recUnit) = formatBytesSplit(lastAutoCleanReclaimedBytes)
                        val dateStr = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(lastAutoCleanTimestamp))
                        "Last: $dateStr · $recNum $recUnit"
                    } else null
                }

                PlaybackV3SegmentedRow(
                    title = "Delete stale after",
                    readout = staleReadout,
                    options = retentionOptions,
                    selected = cacheRetentionDays,
                    onSelected = { viewModel.setCacheRetentionDays(it) },
                    labelProvider = { "${it}d" }
                )
            }

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Clear P2P cache on exit",
                subtitle = "Drops torrent chunks after playback",
                checked = autoClearP2pOnExit,
                onCheckedChange = { viewModel.setAutoClearP2pOnExit(it) }
            )

            SettingsV3Divider()

            SettingsV3DrawerHeaderRow(
                title = "Cache breakdown",
                subtitle = "Images · Video · P2P · Temp",
                expanded = breakdownExpanded,
                onToggleExpand = { breakdownExpanded = !breakdownExpanded }
            )

            SettingsV3DrawerWell(isAmoled = isAmoled, expanded = breakdownExpanded) {
                categoryEntries.forEachIndexed { index, (category, label, desc) ->
                    val catBytes = cacheBreakdown.bytesFor(category)
                    val (catNum, catUnit) = formatBytesSplit(catBytes)
                    val isCatClearing = clearingCategory == category
                    val isCatEmpty = catBytes <= 0L && !isCatClearing && !isCalculating
                    val canClear = !isCatEmpty && !isCatClearing && !isClearing && !isCalculating

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = Dimens.spacing16, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = label,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$desc · $catNum $catUnit",
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = SettingsV3Tokens.TextMuted
                                ).tabularNumbers(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(SettingsV3Tokens.ControlFill)
                                .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                                .pressable(
                                    scaleDown = 0.95f,
                                    enabled = canClear,
                                    role = Role.Button,
                                    onClick = {
                                        viewModel.clearCacheCategory(category) { reclaimed ->
                                            val (rNum, rUnit) = formatBytesSplit(reclaimed)
                                            snackbarController.show("Cleared $label ($rNum $rUnit)")
                                        }
                                    }
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCatClearing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = SettingsV3Tokens.TextPrimary,
                                    strokeWidth = 1.5.dp
                                )
                            } else {
                                Text(
                                    text = if (isCatEmpty) "Empty" else "Clear",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = if (canClear) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.TextMuted
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (index < categoryEntries.lastIndex) {
                        SettingsV3Divider()
                    }
                }
            }
        }

        // 2 · Downloads
        SettingsV3SectionLabel(title = "Downloads")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Download over Wi-Fi only",
                checked = wifiOnlyDownloads,
                onCheckedChange = { viewModel.setWifiOnlyDownloads(it) }
            )

            SettingsV3Divider()

            val isCustomDir = !customDownloadDir.isNullOrBlank()
            val locationLabel = if (isCustomDir) "Custom" else "Internal"
            SettingsV3NavRow(
                title = "Download location",
                value = locationLabel,
                onClick = {
                    coroutineScope.launch {
                        availableDownloadVolumes = viewModel.getAvailableDownloadVolumes()
                        showDownloadVolumeDialog = true
                    }
                }
            )
        }

        // 3 · Backup & restore
        SettingsV3SectionLabel(title = "Backup & restore")
        SettingsV3Slab(isAmoled = isAmoled) {
            BackupActionRow(
                title = "Export configuration",
                loading = isExporting,
                enabled = !isExporting && !isImporting,
                onClick = {
                    val timestamp = System.currentTimeMillis() / 1000
                    exportLauncher.launch("euthopiar_backup_$timestamp.json")
                }
            )

            SettingsV3Divider()

            BackupActionRow(
                title = "Import configuration",
                loading = isImporting,
                enabled = !isImporting && !isExporting,
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                }
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))

        // Dialogs
        if (showClearConfirmation) {
            EuthopiarGlassDialog(
                title = "Clear all cache?",
                message = "This will free $currentNumeral $currentUnit of cached artwork, video buffers, P2P pieces, and temporary files. Your offline downloads and settings stay intact.",
                confirmText = "Clear all",
                dismissText = "Cancel",
                icon = Icons.Outlined.CleaningServices,
                onConfirm = { triggerCacheClear() },
                onDismiss = { showClearConfirmation = false }
            )
        }

        if (showDownloadVolumeDialog) {
            val activeDirPath = customDownloadDir ?: viewModel.defaultDownloadDir
            EuthopiarGlassDialog(
                title = "Download location",
                message = "Choose a verified writable storage volume for offline downloads.",
                confirmText = "Browse folder",
                dismissText = "Cancel",
                icon = Icons.Outlined.CheckCircleOutline,
                itemPreview = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableDownloadVolumes.forEach { volume ->
                            val isSelected = activeDirPath == volume.directory.absolutePath ||
                                (customDownloadDir.isNullOrBlank() && volume.isDefault)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) Color(0xFF19191E)
                                        else SettingsV3Tokens.well(isAmoled)
                                    )
                                    .border(
                                        width = if (isSelected) 1.dp else 0.75.dp,
                                        color = if (isSelected) SettingsV3Tokens.TextPrimary.copy(alpha = 0.24f)
                                        else SettingsV3Tokens.Hairline,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(role = Role.RadioButton) {
                                        val nextDir = if (volume.isDefault) null else volume.directory.absolutePath
                                        viewModel.setCustomDownloadDir(nextDir)
                                        showDownloadVolumeDialog = false
                                        snackbarController.show("Download storage set to ${volume.label}")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = if (volume.isDefault) "${volume.label} (Default)" else volume.label,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = SettingsV3Tokens.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DownloadRepository.formatBytes(volume.availableBytes)} free",
                                        style = TextStyle(
                                            fontFamily = AppSmallFontFamily,
                                            fontSize = 11.sp,
                                            color = SettingsV3Tokens.TextMuted
                                        ).tabularNumbers()
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(SettingsV3Tokens.ActiveWhite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircleOutline,
                                            contentDescription = "Selected",
                                            tint = SettingsV3Tokens.DarkInk,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .border(1.dp, SettingsV3Tokens.ChevronTint, CircleShape)
                                    )
                                }
                            }
                        }

                        if (!customDownloadDir.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.buttonHeight)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SettingsV3Tokens.well(isAmoled))
                                    .border(0.75.dp, SettingsV3Tokens.HairlineStrong, RoundedCornerShape(10.dp))
                                    .pressable(scaleDown = 0.98f, role = Role.Button, onClick = {
                                        viewModel.setCustomDownloadDir(null)
                                        showDownloadVolumeDialog = false
                                        snackbarController.show("Reset to default download location")
                                    }),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Reset to default location",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        color = SettingsV3Tokens.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                },
                onConfirm = {
                    showDownloadVolumeDialog = false
                    folderPickerLauncher.launch(null)
                },
                onDismiss = { showDownloadVolumeDialog = false }
            )
        }

        if (unwritablePathWarning != null) {
            EuthopiarGlassDialog(
                title = "Folder not supported",
                message = "Android restricts direct file and torrent writes to \"$unwritablePathWarning\".\n\nPlease select an app storage volume (Internal Storage or SD Card) instead.",
                confirmText = "Choose app storage",
                dismissText = "Dismiss",
                icon = Icons.Outlined.ErrorOutline,
                onConfirm = {
                    unwritablePathWarning = null
                    coroutineScope.launch {
                        availableDownloadVolumes = viewModel.getAvailableDownloadVolumes()
                        showDownloadVolumeDialog = true
                    }
                },
                onDismiss = { unwritablePathWarning = null }
            )
        }

        when (val state = backupUiState) {
            is BackupUiState.ReadyToRestore -> {
                EuthopiarGlassDialog(
                    title = "Restore configuration?",
                    message = "Restoring this backup will replace current settings, profiles, and repository configurations.",
                    confirmText = "Restore backup",
                    dismissText = "Cancel",
                    icon = Icons.Outlined.SettingsBackupRestore,
                    itemPreview = { BackupInspectionPreviewCard(state.inspection.summary, isAmoled) },
                    onConfirm = { viewModel.confirmRestore(state.inspection) },
                    onDismiss = { viewModel.dismissBackupState() }
                )
            }
            is BackupUiState.RestoreSuccess -> {
                EuthopiarGlassDialog(
                    title = "Backup restored",
                    message = "Configuration restored. Restart Euthopiar now to apply all changes.",
                    confirmText = "Restart now",
                    dismissText = "Later",
                    icon = Icons.Outlined.CheckCircleOutline,
                    onConfirm = { restartApp(context) },
                    onDismiss = { viewModel.dismissBackupState() }
                )
            }
            is BackupUiState.RestoreError -> {
                EuthopiarGlassDialog(
                    title = "Restore failed",
                    message = state.message,
                    confirmText = "Dismiss",
                    dismissText = null,
                    icon = Icons.Outlined.ErrorOutline,
                    onConfirm = { viewModel.dismissBackupState() }
                )
            }
            is BackupUiState.ExportError -> {
                EuthopiarGlassDialog(
                    title = "Export failed",
                    message = state.message,
                    confirmText = "Dismiss",
                    dismissText = null,
                    icon = Icons.Outlined.ErrorOutline,
                    onConfirm = { viewModel.dismissBackupState() }
                )
            }
            else -> {}
        }
    }
}

@Composable
private fun DiskLegendItem(
    label: String,
    fillAlpha: Float,
    hollow: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (hollow) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .border(1.dp, Color(0xFFEDEDF0).copy(alpha = fillAlpha), CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEDEDF0).copy(alpha = fillAlpha))
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.sp,
                color = SettingsV3Tokens.TextSecondary
            ).tabularNumbers(),
            maxLines = 1
        )
    }
}

@Composable
private fun BackupActionRow(
    title: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsV3Tokens.RowMinHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = if (enabled) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.TextMuted
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = SettingsV3Tokens.TextPrimary,
                strokeWidth = 1.7.dp
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = SettingsV3Tokens.ChevronTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BackupInspectionPreviewCard(
    summary: BackupSummary?,
    isAmoled: Boolean
) {
    if (summary == null) return

    val formattedDate = remember(summary.exportedAt) {
        if (summary.exportedAt > 0L) {
            SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault()).format(Date(summary.exportedAt))
        } else {
            "Unknown date"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SettingsV3Tokens.well(isAmoled))
            .border(0.75.dp, SettingsV3Tokens.Hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val headerTitle = if (!summary.deviceModel.isNullOrBlank()) {
                "Backup (${summary.deviceModel})"
            } else {
                "Backup snapshot"
            }
            Text(
                text = headerTitle,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = SettingsV3Tokens.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
            )
            Text(
                text = formattedDate,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.sp,
                    color = SettingsV3Tokens.TextMuted
                ).tabularNumbers()
            )
        }

        SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            BackupStatItem(label = "Settings", count = summary.preferencesCount)
            BackupStatItem(label = "Profiles", count = summary.profilesCount)
            BackupStatItem(label = "Sources", count = summary.repositoriesCount)
            BackupStatItem(label = "Addons", count = summary.addonsCount)
        }

        if (summary.playlistsCount > 0 || summary.savedContentCount > 0 || summary.historyCount > 0) {
            SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                BackupStatItem(label = "Playlists", count = summary.playlistsCount)
                BackupStatItem(label = "Saved", count = summary.savedContentCount)
                BackupStatItem(label = "History", count = summary.historyCount)
            }
        }
    }
}

@Composable
private fun BackupStatItem(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SettingsV3Tokens.TextPrimary
            ).tabularNumbers()
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.sp,
                color = SettingsV3Tokens.TextMuted
            )
        )
    }
}

private fun restartApp(context: android.content.Context) {
    try {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(context.packageName)
        val componentName = intent?.component
        val restartIntent = Intent.makeRestartActivityTask(componentName)
        context.startActivity(restartIntent)
        Runtime.getRuntime().exit(0)
    } catch (e: Exception) {
        android.util.Log.e("StorageSettings", "Failed to restart app: ${e.message}", e)
    }
}
