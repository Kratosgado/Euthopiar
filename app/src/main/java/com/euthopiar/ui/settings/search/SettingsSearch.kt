package com.euthopiar.ui.settings.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.settings.models.SettingsCategory
import com.euthopiar.ui.settings.models.SettingsPage
import com.euthopiar.ui.settings.models.SettingsSearchEntry
import com.euthopiar.ui.theme.*

fun getAllSettingsSearchEntries(): List<SettingsSearchEntry> = listOf(
    // Playback
    SettingsSearchEntry(
        id = "stream_quality",
        title = "Default Stream Quality",
        description = "Set preferred resolution (Auto, 1080p, 720p, 480p)",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("resolution", "quality", "1080p", "4k", "auto"),
        icon = Icons.Outlined.HighQuality
    ),
    SettingsSearchEntry(
        id = "buffer_size",
        title = "Video Buffer Size",
        description = "Adjust pre-loaded memory buffer (clamped to device RAM)",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("buffer", "ram", "memory", "preload", "lag", "stutter"),
        icon = Icons.Outlined.Storage
    ),
    SettingsSearchEntry(
        id = "seek_interval",
        title = "Seek Interval",
        description = "Double tap forward/backward skip duration (5s, 10s, 15s, 30s)",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("seek", "skip", "fast forward", "rewind", "double tap"),
        icon = LucideIcons.FastForward
    ),
    SettingsSearchEntry(
        id = "auto_play_next",
        title = "Auto-Play Next Episode",
        description = "Automatically queue next chapter when episode concludes",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("autoplay", "next", "binge", "episode"),
        icon = Icons.Outlined.PlayCircleOutline
    ),
    SettingsSearchEntry(
        id = "auto_skip_intro",
        title = "Auto-Skip Intro",
        description = "Skip title and opening sequence credits automatically",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("skip", "intro", "opening", "credits"),
        icon = Icons.Outlined.SkipNext
    ),
    SettingsSearchEntry(
        id = "subtitles",
        title = "Subtitles & Captions Styling",
        description = "Customize caption presets, font, color, edge outline, backdrop, animation, and placement",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf(
            "subtitles", "captions", "font", "size", "color", "opensubtitles",
            "animation", "fade", "slide", "wipe", "placement", "position", "top", "bottom",
            "align", "height", "offset", "outline", "shadow", "glass", "preset"
        ),
        icon = Icons.Outlined.Subtitles
    ),
    SettingsSearchEntry(
        id = "hardware_accel",
        title = "Hardware Video Acceleration",
        description = "GPU decoding acceleration for HEVC and 4K streams (restart required)",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("hardware", "gpu", "decoder", "tunneling", "acceleration", "hevc"),
        icon = Icons.Outlined.Speed
    ),
    SettingsSearchEntry(
        id = "audio_passthrough",
        title = "Audio Passthrough",
        description = "Direct digital bitstream multichannel pass-through to AV receiver",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("audio", "sound", "passthrough", "surround", "dolby", "atmos", "dts", "receiver", "bitstream"),
        icon = Icons.Outlined.Cable
    ),

    // Appearance
    SettingsSearchEntry(
        id = "app_language",
        title = "App Language",
        description = "Switch display language across English, Hindi, Spanish, Portuguese, Arabic, French, Indonesian, or Turkish",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("language", "locale", "hindi", "spanish", "arabic", "french", "portuguese", "indonesian", "turkish", "english", "rtl", "translation"),
        icon = Icons.Outlined.Language
    ),
    SettingsSearchEntry(
        id = "catalog_region",
        title = "Catalog Regions",
        description = "Blend up to 4 countries or languages into your Home feed",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("region", "country", "language", "catalog", "blend", "multi", "india", "korea", "japan", "content", "discovery"),
        icon = Icons.Outlined.Public
    ),
    SettingsSearchEntry(
        id = "typography_fonts",
        title = "Typography & Fonts",
        description = "Switch between Cinema Mix, Inter Classic, JetBrains, Serif, or import .ttf/.otf files",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("font", "typography", "typeface", "inter", "jetbrains", "oswald", "serif", "custom", "ttf", "otf", "text size", "scale", "normalize"),
        icon = Icons.Outlined.TextFields
    ),
    SettingsSearchEntry(
        id = "section_header_style",
        title = "Section Header Style",
        description = "Switch catalog section ornamentation (Accent bar, Eyebrow, Rule line)",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("header", "section", "accent bar", "eyebrow", "rule line", "divider", "ornamentation"),
        icon = Icons.Outlined.Widgets
    ),
    SettingsSearchEntry(
        id = "amoled_black",
        title = "AMOLED True Black",
        description = "Pure pitch-black background with zero atmospheric color haze for OLED displays",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("amoled", "black", "oled", "true black", "pitch black", "haze", "contrast"),
        icon = Icons.Outlined.LightMode
    ),
    SettingsSearchEntry(
        id = "card_scale",
        title = "Card Scale Size",
        description = "Adjust home catalog poster card dimensions (Compact, Balanced, Large)",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("card", "scale", "poster", "size", "compact", "large"),
        icon = LucideIcons.AspectRatio
    ),

    SettingsSearchEntry(
        id = "top10_style",
        title = "Top 10 Row Style",
        description = "Switch between poster-tinted bleed and frosted acrylic glass tab",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("top 10", "ranking", "trending", "tab", "tint"),
        icon = Icons.Outlined.FormatListNumbered
    ),
    SettingsSearchEntry(
        id = "media_details_layout",
        title = "Media Details Layout",
        description = "Choose Classic, Monograph, Poster Ledger, Screening Room, or Key Art layout",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("details", "layout", "classic", "monograph", "poster", "poster ledger", "screening", "screening room", "key art", "key-art", "hero"),
        icon = LucideIcons.AspectRatio
    ),
    SettingsSearchEntry(
        id = "long_press_style",
        title = "Long-Press Sheet Style",
        description = "Select preview style: Hero peek, Glass menu, Tinted resume, Trailer card, Pill actions, Reaction list",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("long press", "dropdown", "sheet", "hero peek", "trailer", "reaction"),
        icon = Icons.Outlined.TouchApp
    ),
    SettingsSearchEntry(
        id = "reduce_motion",
        title = "Reduce Motion",
        description = "Disable fluid spring animations and transitions for performance",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("motion", "animation", "reduce", "speed", "smooth"),
        icon = Icons.Outlined.MotionPhotosOff
    ),
    SettingsSearchEntry(
        id = "haptic_feedback",
        title = "Haptic Feedback",
        description = "Enable or disable tactile vibration on taps, toggles, and gestures",
        category = SettingsCategory.General,
        page = SettingsPage.Appearance,
        keywords = listOf("haptic", "vibration", "vibrate", "feedback", "tactile", "buzz"),
        icon = Icons.Outlined.Vibration
    ),
    SettingsSearchEntry(
        id = "audio_decoder",
        title = "Audio Decoder (Auto / System / FFmpeg)",
        description = "Switch audio decoding engine for unsupported AC3, EAC3, DTS, or TrueHD tracks",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("audio", "codec", "ffmpeg", "dts", "ac3", "eac3", "truehd", "unsupported", "sound", "decoder"),
        icon = Icons.Outlined.GraphicEq
    ),
    SettingsSearchEntry(
        id = "preferred_audio_language",
        title = "Default Audio Language",
        description = "Set your preferred default audio language (English, Hindi, etc.)",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("audio language", "english", "default language", "track", "dub"),
        icon = Icons.Outlined.RecordVoiceOver
    ),
    SettingsSearchEntry(
        id = "preferred_subtitle_language",
        title = "Default Subtitle Language",
        description = "Set your preferred default subtitle language or keep subtitles off",
        category = SettingsCategory.General,
        page = SettingsPage.Playback,
        keywords = listOf("subtitle language", "captions", "english", "default subtitles", "off"),
        icon = Icons.Outlined.Subtitles
    ),

    // Integrations
    SettingsSearchEntry(
        id = "trakt",
        title = "Trakt.tv Scrobbling",
        description = "Sync watching history, progress and ratings with Trakt",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Integrations,
        keywords = listOf("trakt", "scrobble", "sync", "history", "account"),
        icon = Icons.Outlined.CloudSync
    ),
    SettingsSearchEntry(
        id = "simkl",
        title = "Simkl Watchlist Sync",
        description = "Synchronize TV and movie watchlists with Simkl",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Integrations,
        keywords = listOf("simkl", "sync", "watchlist", "tracking"),
        icon = Icons.Outlined.Sync
    ),
    SettingsSearchEntry(
        id = "debrid",
        title = "Debrid Cloud Services",
        description = "Configure Real-Debrid, AllDebrid and TorBox for high-speed streaming",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Integrations,
        keywords = listOf("debrid", "real-debrid", "alldebrid", "torbox", "premium", "api key"),
        icon = Icons.Outlined.Bolt
    ),
    SettingsSearchEntry(
        id = "tv_companion",
        title = "Euthopiar TV Companion",
        description = "Pair Android TV over Wi-Fi, control playback, type with phone keyboard and push addons",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.TvCompanion,
        keywords = listOf("tv", "cast", "remote", "pair", "companion", "handoff", "keyboard", "pin"),
        icon = Icons.Outlined.Tv
    ),

    // Plugins & Scrapers
    SettingsSearchEntry(
        id = "plugins",
        title = "Plugins & Repositories",
        description = "Manage scraping repositories, community sources, live tester and priority",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Plugins,
        keywords = listOf("plugins", "addons", "scrapers", "repositories", "sources", "manifest"),
        icon = Icons.Outlined.Extension
    ),
    SettingsSearchEntry(
        id = "smart_failover",
        title = "Smart Provider Failover",
        description = "Auto-switch to next healthy provider if a video source stalls or fails",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Plugins,
        keywords = listOf("failover", "smart failover", "fallback", "stall", "auto switch", "stream fail"),
        icon = Icons.Outlined.Sync
    ),
    SettingsSearchEntry(
        id = "p2p_streams",
        title = "Allow / Disable P2P Streams",
        description = "Include or hide BitTorrent and magnet swarm sources across providers & addons",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Plugins,
        keywords = listOf("p2p", "torrent", "magnet", "disable p2p", "direct streams", "swarm"),
        icon = Icons.Outlined.Hub
    ),

    // Storage & Cache
    SettingsSearchEntry(
        id = "storage_cache",
        title = "Clear Cache & Storage",
        description = "Clear image disk cache, HTTP network cache and manage downloaded videos",
        category = SettingsCategory.Advanced,
        page = SettingsPage.Storage,
        keywords = listOf("storage", "cache", "clear", "disk", "clean", "downloads"),
        icon = Icons.Outlined.DeleteSweep
    ),
    SettingsSearchEntry(
        id = "auto_cache_cleanup",
        title = "Automatic Cache Cleanup & Limit",
        description = "Configure max cache ceiling, retention period, and P2P exit pruning",
        category = SettingsCategory.Advanced,
        page = SettingsPage.Storage,
        keywords = listOf("auto clean", "cache limit", "eviction", "stale cache", "p2p cache", "storage"),
        icon = Icons.Outlined.AutoDelete
    ),
    SettingsSearchEntry(
        id = "wifi_only_downloads",
        title = "Wi-Fi Only Downloads",
        description = "Prevent media downloading when operating on cellular data",
        category = SettingsCategory.Advanced,
        page = SettingsPage.Storage,
        keywords = listOf("wifi", "cellular", "data", "download", "mobile", "network", "offline"),
        icon = Icons.Outlined.Wifi
    ),
    SettingsSearchEntry(
        id = "download_directory",
        title = "Download Directory",
        description = "Configure custom storage location on device for offline saved media",
        category = SettingsCategory.Advanced,
        page = SettingsPage.Storage,
        keywords = listOf("directory", "folder", "path", "storage", "downloads", "location", "offline"),
        icon = Icons.Outlined.Download
    ),
    SettingsSearchEntry(
        id = "config_backup",
        title = "Export & Import Configuration",
        description = "Backup your app settings and plugin repositories safely",
        category = SettingsCategory.Advanced,
        page = SettingsPage.Storage,
        keywords = listOf("backup", "export", "import", "restore", "json"),
        icon = Icons.Outlined.FileDownload
    ),

    // About
    SettingsSearchEntry(
        id = "app_updates",
        title = "Application Updates",
        description = "Check for new GitHub releases, view changelog and install APK updates",
        category = SettingsCategory.About,
        page = SettingsPage.Updates,
        keywords = listOf("update", "upgrade", "version", "github", "release", "apk", "changelog"),
        icon = Icons.Outlined.SystemUpdateAlt
    ),
    SettingsSearchEntry(
        id = "about_euthopiar",
        title = "About Euthopiar",
        description = "App version, open-source licenses, GitHub repository and acknowledgments",
        category = SettingsCategory.About,
        page = SettingsPage.About,
        keywords = listOf("about", "version", "licenses", "github", "euthopiar"),
        icon = Icons.Outlined.Info
    ),
    SettingsSearchEntry(
        id = "licenses",
        title = "Open-Source Licenses",
        description = "Third-party open-source software libraries, legal credits and notices",
        category = SettingsCategory.About,
        page = SettingsPage.About,
        keywords = listOf("license", "licenses", "open source", "credits", "notices", "apache", "mit"),
        icon = Icons.Outlined.Description
    ),
    SettingsSearchEntry(
        id = "privacy",
        title = "Privacy & Security",
        description = "Zero ads or analytics, anonymous opt-out crash logs and local storage",
        category = SettingsCategory.About,
        page = SettingsPage.About,
        keywords = listOf("privacy", "security", "telemetry", "tracking", "data", "local keys", "analytics"),
        icon = Icons.Outlined.Security
    ),
    SettingsSearchEntry(
        id = "creator_gifts",
        title = "Creator Gift Box",
        description = "Unwrap creator gifts, redeem gift codes, supporter perks & Premium Cosmetics",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Gifts,
        keywords = listOf("gift", "gifts", "code", "redeem", "cosmetics", "supporter", "patreon", "kofi", "github"),
        icon = Icons.Outlined.CardGiftcard
    ),
    SettingsSearchEntry(
        id = "bmac_supporters_wall",
        title = "Supporters Wall",
        description = "View Members and supporters helping keep Euthopiar free and ad-free",
        category = SettingsCategory.Ecosystem,
        page = SettingsPage.Supporters,
        keywords = listOf("members", "donators", "supporters", "wall", "patreon", "kofi", "github"),
        icon = Icons.Outlined.Coffee
    ),
    SettingsSearchEntry(
        id = "support_euthopiar",
        title = "Support Euthopiar",
        description = "Support via Ko-fi, Patreon, or GitHub Sponsors to keep Euthopiar free",
        category = SettingsCategory.About,
        page = SettingsPage.About,
        keywords = listOf("donate", "patreon", "support", "sponsor", "contribution", "tip", "kofi", "github"),
        icon = Icons.Outlined.Coffee
    ),
    SettingsSearchEntry(
        id = "help_bug_report",
        title = "Report a Bug",
        description = "Send a bug report with auto-attached device, OS, version & plugin diagnostics",
        category = SettingsCategory.About,
        page = SettingsPage.HelpFeedback,
        keywords = listOf("bug", "issue", "crash", "broken", "error", "report", "problem", "fix"),
        icon = Icons.Outlined.BugReport
    ),
    SettingsSearchEntry(
        id = "help_feature_request",
        title = "Request a Feature",
        description = "Submit a feature idea directly to Discord #feature-requests with community voting",
        category = SettingsCategory.About,
        page = SettingsPage.HelpFeedback,
        keywords = listOf("feature", "idea", "suggestion", "request", "roadmap", "upvote"),
        icon = Icons.Outlined.Lightbulb
    ),
    SettingsSearchEntry(
        id = "help_support_ticket",
        title = "Private Support Tickets",
        description = "Open a private 1-on-1 support ticket and track replies directly inside the app",
        category = SettingsCategory.About,
        page = SettingsPage.HelpFeedback,
        keywords = listOf("ticket", "support", "help", "contact", "reply", "receipt", "billing", "discord"),
        icon = Icons.Outlined.SupportAgent
    ),
    SettingsSearchEntry(
        id = "help_crash_reporting",
        title = "Automatic Crash Reporting",
        description = "Toggle anonymous crash stack trace reporting with zero PII",
        category = SettingsCategory.About,
        page = SettingsPage.HelpFeedback,
        keywords = listOf("crash", "telemetry", "diagnostics", "stack", "logs", "privacy", "automatic"),
        icon = Icons.Outlined.Shield
    )
)

/**
 * Pure relevance scorer for Settings search so short queries (e.g. "sub") match
 * "Subtitles" instead of incidental words like "submit" inside descriptions.
 */
fun scoreSettingsSearchEntry(
    entry: SettingsSearchEntry,
    rawQuery: String,
    pageTitle: String = entry.page.name,
    categoryTitle: String = entry.category.name,
): Int {
    val q = rawQuery.trim().lowercase()
    if (q.isEmpty()) return 0

    val titleLower = entry.title.lowercase()
    val descLower = entry.description.lowercase()
    val pageLower = pageTitle.lowercase()
    val categoryLower = categoryTitle.lowercase()
    val keywordsLower = entry.keywords.map { it.lowercase() }
    val titleTokens = titleLower.split(SEARCH_TOKEN_REGEX).filter { it.isNotEmpty() }
    val queryWords = q.split(SEARCH_WORD_REGEX).filter { it.isNotEmpty() }

    return when {
        titleLower.startsWith(q) -> 60
        titleTokens.any { it.startsWith(q) } -> 50
        keywordsLower.any { it == q || it.startsWith(q) || it.split(' ').any { w -> w.startsWith(q) } } -> 40
        pageLower.startsWith(q) -> 30
        categoryLower.startsWith(q) -> 24
        queryWords.isNotEmpty() && queryWords.all { word ->
            titleLower.contains(word) ||
                pageLower.contains(word) ||
                keywordsLower.any { it.contains(word) }
        } -> 20
        q.length >= 4 && descLower.contains(q) -> 10
        else -> 0
    }
}

/**
 * Scores, filters (caller applies profile visibility), and groups search matches by parent [SettingsPage].
 */
fun rankAndGroupSettingsSearchEntries(
    entries: List<SettingsSearchEntry>,
    rawQuery: String,
    pageTitleProvider: (SettingsPage) -> String = { it.name },
    categoryTitleProvider: (SettingsCategory) -> String = { it.name },
    maxResults: Int = 16,
): List<Pair<SettingsPage, List<SettingsSearchEntry>>> {
    val q = rawQuery.trim()
    if (q.isEmpty()) return emptyList()

    val ranked = entries
        .mapNotNull { entry ->
            val score = scoreSettingsSearchEntry(
                entry = entry,
                rawQuery = q,
                pageTitle = pageTitleProvider(entry.page),
                categoryTitle = categoryTitleProvider(entry.category),
            )
            if (score > 0) entry to score else null
        }
        .sortedWith(compareByDescending<Pair<SettingsSearchEntry, Int>> { it.second }.thenBy { it.first.title.lowercase() })
        .take(maxResults)
        .map { it.first }

    val grouped = LinkedHashMap<SettingsPage, MutableList<SettingsSearchEntry>>()
    for (entry in ranked) {
        grouped.getOrPut(entry.page) { mutableListOf() }.add(entry)
    }
    return grouped.entries.map { it.key to it.value }
}

/**
 * Tight inline match highlighting without shifting character spacing.
 */
fun buildHighlightedSearchText(
    text: String,
    rawQuery: String,
    highlightBackground: Color = Color.White.copy(alpha = 0.16f),
    highlightForeground: Color = Color.White,
): AnnotatedString {
    val q = rawQuery.trim()
    if (q.isEmpty()) return AnnotatedString(text)

    val textLower = text.lowercase()
    val queryLower = q.lowercase()
    val firstIdx = textLower.indexOf(queryLower)
    if (firstIdx < 0) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        var start = firstIdx
        while (start >= 0 && start < text.length) {
            val end = (start + queryLower.length).coerceAtMost(text.length)
            addStyle(
                style = SpanStyle(
                    color = highlightForeground,
                    background = highlightBackground,
                ),
                start = start,
                end = end,
            )
            start = textLower.indexOf(queryLower, startIndex = end)
        }
    }
}

private val SEARCH_TOKEN_REGEX = Regex("[\\s&/(),.-]+")
private val SEARCH_WORD_REGEX = Regex("\\s+")

@Composable
fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    onSearchAction: (() -> Unit)? = null,
    placeholderText: String? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    var isFocused by remember { mutableStateOf(false) }
    val activeBorderColor = Color(0xFFEDEDF0).copy(alpha = 0.24f)
    val idleBorderColor = Color(0xFFEDEDF0).copy(alpha = 0.08f)
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) activeBorderColor else idleBorderColor,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 160, easing = Motion.EaseOutQuint)
        },
        label = "searchFieldBorder"
    )
    val idleFill = if (isAmoled) Color(0xFF111114) else Color(0xFF141419)
    val focusedFill = if (isAmoled) Color(0xFF19191E) else Color(0xFF1D1D24)
    val fillColor by animateColorAsState(
        targetValue = if (isFocused) focusedFill else idleFill,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = 160, easing = Motion.EaseOutQuint)
        },
        label = "searchFieldFill"
    )
    val searchShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(searchShape)
            .background(fillColor)
            .border(1.dp, borderColor, searchShape)
            .padding(start = Dimens.spacing12 + 2.dp, end = Dimens.spacing4),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = Color(0xFF8E8E98),
                modifier = Modifier.size(16.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholderText ?: stringResource(R.string.settings_search_short_placeholder),
                        style = AppTypography.bodyMedium.copy(
                            fontSize = 14.sp,
                            color = Color(0xFF6F6F7B)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val fieldModifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .onFocusChanged { state ->
                        isFocused = state.isFocused
                        onFocusChange?.invoke(state.isFocused)
                    }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = AppTypography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = Color(0xFFEDEDF0)
                    ),
                    cursorBrush = SolidColor(Color(0xFFEDEDF0)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction?.invoke() }),
                    modifier = fieldModifier
                )
            }

            if (query.isNotEmpty()) {
                val clearSearchDesc = stringResource(R.string.settings_search_clear_desc)
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            onClickLabel = clearSearchDesc,
                            onClick = { onQueryChange("") }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = clearSearchDesc,
                            tint = Color(0xFFEDEDF0),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(Dimens.spacing8))
            }
        }
    }
}
