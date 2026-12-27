package com.euthopiar.core.streams

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Logical metadata slot used both to order matched badges and to suppress only the
 * duplicate default text pills that the active badge pack actually replaces.
 */
enum class StreamBadgeSlot {
    RESOLUTION,
    QUALITY,
    HDR,
    CODEC,
    AUDIO,
    CHANNELS,
    LANGUAGE,
    SUBTITLE,
    PROVIDER,
    EDITION,
    CONTAINER,
    DEBRID,
    OTHER,
}

@Serializable
data class StreamBadgeGroupJson(
    val id: String = "",
    val name: String = "",
    val color: String? = null,
    val borderColor: String? = null,
    val isExpanded: Boolean = true,
)

@Serializable
data class StreamBadgeRuleJson(
    val type: String = "filter",
    val id: String = "",
    val name: String = "",
    val pattern: String = "",
    val tagColor: String? = null,
    val borderColor: String? = null,
    val textColor: String? = null,
    val tagStyle: String? = null,
    @SerialName("imageURL") val imageUrlUpper: String? = null,
    @SerialName("imageUrl") val imageUrlLower: String? = null,
    val isEnabled: Boolean = true,
    val groupId: String? = null,
) {
    val resolvedImageUrl: String?
        get() = (imageUrlUpper ?: imageUrlLower)?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
}

@Serializable
data class StreamBadgePackJson(
    val name: String? = null,
    val groups: List<StreamBadgeGroupJson> = emptyList(),
    val filters: List<StreamBadgeRuleJson> = emptyList(),
    val badges: List<StreamBadgeRuleJson> = emptyList(),
) {
    val allRules: List<StreamBadgeRuleJson>
        get() = if (filters.isNotEmpty()) filters else badges
}

/**
 * Lightweight, immutable badge descriptor attached directly to stream models when
 * stream lists are created or badge packs change — so Compose rows render in O(1)
 * with zero regex evaluation during scrolling.
 */
data class MatchedStreamBadge(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val tagColorHex: String?,
    val borderColorHex: String?,
    val textColorHex: String?,
    val tagStyle: String,
    val groupId: String,
    val slot: StreamBadgeSlot,
)

data class StreamBadgePackSummary(
    val url: String,
    val title: String,
    val ruleCount: Int,
    val enabledRuleCount: Int,
    val imageBadgeCount: Int,
    val coveredSlots: Set<StreamBadgeSlot>,
)
