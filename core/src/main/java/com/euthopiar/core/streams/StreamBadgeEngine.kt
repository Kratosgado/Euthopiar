package com.euthopiar.core.streams

import com.euthopiar.core.model.StreamSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Pre-compiled regex ruleset for Xperience, FR-Badges, and Nuvio/Fusion stream badge JSON packs.
 * Compile once off the main thread whenever the user adds, removes, or updates a badge pack;
 * never compile or scan regexes inside Compose rendering loops.
 */
class CompiledStreamBadgeRule(
    val id: String,
    val name: String,
    val regex: Regex,
    val imageUrl: String?,
    val tagColorHex: String?,
    val borderColorHex: String?,
    val textColorHex: String?,
    val tagStyle: String,
    val groupId: String,
    val slot: StreamBadgeSlot,
    val groupOrder: Int,
    val ruleOrder: Int,
) {
    fun toMatchedBadge(): MatchedStreamBadge = MatchedStreamBadge(
        id = id,
        name = name,
        imageUrl = imageUrl,
        tagColorHex = tagColorHex,
        borderColorHex = borderColorHex,
        textColorHex = textColorHex,
        tagStyle = tagStyle,
        groupId = groupId,
        slot = slot,
    )
}

class CompiledStreamBadgeRuleset(
    val version: Int = 0,
    val rules: List<CompiledStreamBadgeRule> = emptyList(),
    val coveredSlots: Set<StreamBadgeSlot> = emptySet(),
    val packSummaries: List<StreamBadgePackSummary> = emptyList(),
) {
    val isEmpty: Boolean get() = rules.isEmpty()

    companion object {
        val EMPTY = CompiledStreamBadgeRuleset()
    }
}

object StreamBadgeEngine {

    const val MAX_MANIFEST_BYTES = 2 * 1024 * 1024 // 2 MB cap prevents oversized manifest OOMs
    private const val MAX_RULES_PER_PACK = 600
    private const val MAX_TOTAL_RULES = 1200
    private const val MAX_MATCH_INPUT_CHARS = 1200
    private const val MAX_PATTERN_LENGTH = 600

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val GITHUB_REPO_RE = Regex(
        """^https?://(?:www\.)?github\.com/([^/\s]+)/([^/\s#?]+?)(?:\.git)?/?$""",
        RegexOption.IGNORE_CASE,
    )
    private val GITHUB_BLOB_RE = Regex(
        """^https?://(?:www\.)?github\.com/([^/\s]+)/([^/\s]+)/blob/([^/\s]+)/(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val SINGLE_PER_SLOT = setOf(
        StreamBadgeSlot.RESOLUTION,
        StreamBadgeSlot.QUALITY,
        StreamBadgeSlot.HDR,
        StreamBadgeSlot.CODEC,
        StreamBadgeSlot.CHANNELS,
        StreamBadgeSlot.CONTAINER,
        StreamBadgeSlot.PROVIDER,
        StreamBadgeSlot.DEBRID,
    )

    private val SLOT_ORDER = mapOf(
        StreamBadgeSlot.RESOLUTION to 0,
        StreamBadgeSlot.QUALITY to 1,
        StreamBadgeSlot.HDR to 2,
        StreamBadgeSlot.CODEC to 3,
        StreamBadgeSlot.AUDIO to 4,
        StreamBadgeSlot.CHANNELS to 5,
        StreamBadgeSlot.LANGUAGE to 6,
        StreamBadgeSlot.SUBTITLE to 7,
        StreamBadgeSlot.PROVIDER to 8,
        StreamBadgeSlot.EDITION to 9,
        StreamBadgeSlot.CONTAINER to 10,
        StreamBadgeSlot.DEBRID to 11,
        StreamBadgeSlot.OTHER to 12,
    )

    /**
     * Converts direct JSON URLs, GitHub blob URLs, or GitHub repo URLs (like FR-Badges)
     * into candidate raw JSON download URLs.
     */
    fun normalizeBadgeManifestUrls(rawUrl: String): List<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return emptyList()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return emptyList()
        }
        GITHUB_BLOB_RE.matchEntire(trimmed)?.let { m ->
            val (owner, repo, branch, path) = m.destructured
            return listOf("https://raw.githubusercontent.com/$owner/$repo/$branch/$path")
        }
        GITHUB_REPO_RE.matchEntire(trimmed)?.let { m ->
            val (owner, repo) = m.destructured
            return listOf(
                "https://raw.githubusercontent.com/$owner/$repo/main/badges.json",
                "https://raw.githubusercontent.com/$owner/$repo/master/badges.json",
            )
        }
        return listOf(trimmed)
    }

    /** Returns true if a URL looks like a stream-badge manifest rather than a Stremio addon. */
    fun looksLikeBadgePackUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase()
        if (lower.endsWith("/manifest.json") || lower.contains("/manifest.json?")) return false
        return lower.contains("/badges/") ||
            lower.endsWith("/badges.json") ||
            lower.contains("badges-") && lower.endsWith(".json") ||
            lower.contains("fr-badges")
    }

    /** Returns true if raw JSON matches the Xperience / FR-Badges / Fusion schema (not a Stremio manifest). */
    fun looksLikeBadgePackJson(rawJson: String): Boolean {
        val trimmed = rawJson.trimStart()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            val obj = json.parseToJsonElement(trimmed).jsonObject
            if ("resources" in obj && "id" in obj) return@runCatching false
            val hasFilters = obj["filters"]?.let { runCatching { it.jsonArray.isNotEmpty() }.getOrDefault(false) } == true
            val hasBadges = obj["badges"]?.let { runCatching { it.jsonArray.isNotEmpty() }.getOrDefault(false) } == true
            hasFilters || hasBadges
        }.getOrDefault(false)
    }

    fun parsePackJson(rawJson: String): Result<StreamBadgePackJson> = runCatching {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        val hasRuleArray = "filters" in obj || "badges" in obj
        require(hasRuleArray) { "Not a valid badge pack JSON (missing filters/badges array)." }
        json.decodeFromString(StreamBadgePackJson.serializer(), rawJson)
    }

    fun derivePackTitle(url: String, pack: StreamBadgePackJson): String {
        pack.name?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val cleanUrl = url.substringBefore("?").trimEnd('/')
        val lower = cleanUrl.lowercase()
        if (lower.contains("xperience-app.com")) return "Xperience Badges"
        if (lower.contains("fr-badges")) {
            val file = cleanUrl.substringAfterLast('/')
            val style = file.removePrefix("badges-").removeSuffix(".json")
                .takeIf { it.isNotBlank() && it != "badges" }
                ?.replace('-', ' ')
                ?.split(' ')
                ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
            return if (style != null) "FR-Badges ($style)" else "FR-Badges"
        }
        val segment = cleanUrl.substringAfterLast('/').removeSuffix(".json")
            .replace('-', ' ').replace('_', ' ').trim()
        return if (segment.isNotBlank()) {
            segment.split(' ').filter { it.isNotBlank() }
                .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
        } else {
            "Stream Badges"
        }
    }

    fun inferSlot(groupId: String?, groupName: String?, ruleId: String, ruleName: String): StreamBadgeSlot {
        val g = "${groupId.orEmpty()} ${groupName.orEmpty()}".lowercase()
        val r = "${ruleId} ${ruleName}".lowercase()
        return when {
            g.contains("resolution") || g == "gr " || r.startsWith("r-") || r.startsWith("res-") -> StreamBadgeSlot.RESOLUTION
            g.contains("visual") || g.contains("hdr") || g.contains("dynamic") || g.trim() == "gv" || r.startsWith("hdr") || r.contains("dolby-vision") -> StreamBadgeSlot.HDR
            g.contains("codec") || g.trim() == "gco" || r.startsWith("codec-") || r.startsWith("co-") -> StreamBadgeSlot.CODEC
            g.contains("channel") || g.trim() == "gc" || r.startsWith("ch-") || r.startsWith("channel-") -> StreamBadgeSlot.CHANNELS
            g.contains("audio") || g.trim() == "ga" || r.startsWith("audio-") || r.startsWith("a-") -> StreamBadgeSlot.AUDIO
            g.contains("subtitle") || g.contains("sub ") || r.startsWith("sub-") -> StreamBadgeSlot.SUBTITLE
            g.contains("language") || g.contains("lang") || r.startsWith("lang-") -> StreamBadgeSlot.LANGUAGE
            g.contains("provider") || g.contains("platform") || g.contains("service") || g.trim() == "gp" || r.startsWith("p-") -> StreamBadgeSlot.PROVIDER
            g.contains("edition") || g.contains("cut") || r.startsWith("edition-") -> StreamBadgeSlot.EDITION
            g.contains("container") || g.contains("format") || r.startsWith("container-") -> StreamBadgeSlot.CONTAINER
            g.contains("debrid") || r.startsWith("debrid-") -> StreamBadgeSlot.DEBRID
            g.contains("source") || g.contains("quality") || g.trim() == "gq" || r.startsWith("q-") || r.startsWith("source-") -> StreamBadgeSlot.QUALITY
            else -> StreamBadgeSlot.OTHER
        }
    }

    /**
     * Compiles all enabled packs once into a fast deduplicated ruleset with covered slots.
     * Later packs override earlier rules with the same `id`.
     */
    fun compilePacks(
        packsByUrl: List<Pair<String, StreamBadgePackJson>>,
        version: Int,
    ): CompiledStreamBadgeRuleset {
        if (packsByUrl.isEmpty()) return CompiledStreamBadgeRuleset.EMPTY

        val summaries = ArrayList<StreamBadgePackSummary>(packsByUrl.size)
        val mergedById = LinkedHashMap<String, CompiledStreamBadgeRule>()

        for ((url, pack) in packsByUrl) {
            val groupById = pack.groups.associateBy { it.id.trim().lowercase() }
            val groupOrderMap = pack.groups.mapIndexed { idx, g -> g.id.trim().lowercase() to idx }.toMap()
            val packSlots = LinkedHashSet<StreamBadgeSlot>()
            var enabledCount = 0
            var imageCount = 0

            val rules = pack.allRules.take(MAX_RULES_PER_PACK)
            rules.forEachIndexed { ruleIdx, rawRule ->
                if (!rawRule.isEnabled) return@forEachIndexed
                if (rawRule.pattern.isBlank() || rawRule.pattern.length > MAX_PATTERN_LENGTH) return@forEachIndexed
                if (rawRule.type.isNotBlank() && !rawRule.type.equals("filter", ignoreCase = true) && !rawRule.type.equals("badge", ignoreCase = true)) {
                    return@forEachIndexed
                }
                val compiled = runCatching { Regex(rawRule.pattern) }.getOrNull() ?: return@forEachIndexed
                val cleanId = rawRule.id.trim().ifBlank { "${url.hashCode()}_$ruleIdx" }
                val gId = rawRule.groupId?.trim().orEmpty()
                val gName = groupById[gId.lowercase()]?.name
                val slot = inferSlot(gId, gName, cleanId, rawRule.name)
                val imgUrl = rawRule.resolvedImageUrl
                if (imgUrl != null) imageCount++
                enabledCount++
                packSlots.add(slot)
                mergedById[cleanId] = CompiledStreamBadgeRule(
                    id = cleanId,
                    name = rawRule.name.trim().ifBlank { cleanId },
                    regex = compiled,
                    imageUrl = imgUrl,
                    tagColorHex = rawRule.tagColor?.trim(),
                    borderColorHex = rawRule.borderColor?.trim(),
                    textColorHex = rawRule.textColor?.trim(),
                    tagStyle = rawRule.tagStyle?.trim()?.lowercase().orEmpty().ifBlank { "bordered" },
                    groupId = gId,
                    slot = slot,
                    groupOrder = groupOrderMap[gId.lowercase()] ?: 99,
                    ruleOrder = ruleIdx,
                )
            }

            summaries.add(
                StreamBadgePackSummary(
                    url = url,
                    title = derivePackTitle(url, pack),
                    ruleCount = pack.allRules.size,
                    enabledRuleCount = enabledCount,
                    imageBadgeCount = imageCount,
                    coveredSlots = packSlots,
                )
            )
        }

        val orderedRules = mergedById.values
            .take(MAX_TOTAL_RULES)
            .sortedWith(compareBy<CompiledStreamBadgeRule>({ SLOT_ORDER[it.slot] ?: 99 }, { it.groupOrder }, { it.ruleOrder }))

        val covered = orderedRules.mapTo(LinkedHashSet()) { it.slot }
        return CompiledStreamBadgeRuleset(
            version = version,
            rules = orderedRules,
            coveredSlots = covered,
            packSummaries = summaries,
        )
    }

    /**
     * Evaluates pre-compiled rules against normalized stream metadata text.
     * Keep this strictly in background/list-building paths, never inside Compose draw/layout.
     */
    fun matchText(
        rawText: String,
        ruleset: CompiledStreamBadgeRuleset,
        maxBadges: Int = 8,
    ): List<MatchedStreamBadge> {
        if (ruleset.isEmpty || rawText.isBlank()) return emptyList()
        val bounded = if (rawText.length > MAX_MATCH_INPUT_CHARS) rawText.substring(0, MAX_MATCH_INPUT_CHARS) else rawText
        val out = ArrayList<MatchedStreamBadge>(maxBadges.coerceAtMost(8))
        val usedSingleSlots = HashSet<StreamBadgeSlot>()
        val usedNames = HashSet<String>()

        for (rule in ruleset.rules) {
            if (out.size >= maxBadges) break
            if (rule.slot in SINGLE_PER_SLOT && rule.slot in usedSingleSlots) continue
            val normName = rule.name.lowercase()
            if (normName in usedNames) continue
            val matched = runCatching { rule.regex.containsMatchIn(bounded) }.getOrDefault(false)
            if (!matched) continue
            out.add(rule.toMatchedBadge())
            usedNames.add(normName)
            if (rule.slot in SINGLE_PER_SLOT) {
                usedSingleSlots.add(rule.slot)
            }
        }
        return out
    }

    fun buildSourceMatchText(
        serverName: String,
        label: String,
        resolutionLabel: String,
        description: String?,
        hdrType: String?,
        codec: String?,
        audioFormat: String?,
        streamTypeBadge: String?,
        sourceType: String?,
        technicalTags: List<String>,
        addonNames: List<String>,
        streamSource: StreamSource,
    ): String = buildString(256) {
        append(serverName).append(' ')
        append(label).append(' ')
        append(resolutionLabel).append(' ')
        description?.let { append(it).append(' ') }
        streamSource.description?.let { append(it).append(' ') }
        streamSource.quality.let { if (it.isNotBlank()) append(it).append(' ') }
        streamSource.language?.let { append(it).append(' ') }
        streamSource.audioFormat?.let { append(it).append(' ') }
        hdrType?.let { append(it).append(' ') }
        codec?.let { append(it).append(' ') }
        audioFormat?.let { append(it).append(' ') }
        streamTypeBadge?.let { append(it).append(' ') }
        sourceType?.let { append(it).append(' ') }
        technicalTags.forEach { append(it).append(' ') }
        streamSource.tags.forEach { append(it).append(' ') }
        addonNames.forEach { append(it).append(' ') }
        streamSource.addonName?.let { append(it).append(' ') }
    }

    fun buildStreamItemMatchText(stream: StreamItem): String = buildString(256) {
        stream.name?.let { append(it).append(' ') }
        stream.title?.let { append(it).append(' ') }
        stream.description?.let { append(it).append(' ') }
        stream.filename?.let { append(it).append(' ') }
        stream.server?.let { append(it).append(' ') }
        stream.subServer?.let { append(it).append(' ') }
        append(stream.addonName).append(' ')
        stream.sourceName?.let { append(it).append(' ') }
        stream.quality?.let { append(it).append(' ') }
        stream.hdrType?.let { append(it).append(' ') }
        stream.codec?.let { append(it).append(' ') }
        stream.audioFormat?.let { append(it).append(' ') }
        stream.sourceType?.let { append(it).append(' ') }
        stream.tags.forEach { append(it).append(' ') }
        stream.audioLanguages.forEach { append(it).append(' ') }
    }

    /** Parses `#RGB`, `#RRGGBB`, `#AARRGGBB` into ARGB Int; returns null if transparent or invalid. */
    fun parseVisibleColorArgb(hex: String?): Int? {
        val trimmed = hex?.trim() ?: return null
        if (!trimmed.startsWith("#")) return null
        val clean = trimmed.removePrefix("#")
        val full = when (clean.length) {
            3 -> "FF${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
            6 -> "FF$clean"
            8 -> clean
            else -> return null
        }
        val value = full.toLongOrNull(16)?.toInt() ?: return null
        val alpha = (value ushr 24) and 0xFF
        return if (alpha == 0) null else value
    }
}
