package com.euthopiar.ui.home

import androidx.annotation.DrawableRes
import com.euthopiar.R
import com.euthopiar.core.model.StreamingProvider

@DrawableRes
internal fun streamingProviderLogoRes(provider: StreamingProvider): Int? = when (provider) {
    StreamingProvider.ALL -> null
    StreamingProvider.NETFLIX -> R.drawable.provider_netflix
    StreamingProvider.PRIME_VIDEO -> R.drawable.provider_prime
    StreamingProvider.JIOHOTSTAR -> R.drawable.provider_jiohotstar
    StreamingProvider.DISNEY_PLUS -> R.drawable.provider_disney
    StreamingProvider.HBO_MAX -> R.drawable.provider_hbomax
    StreamingProvider.APPLE_TV -> R.drawable.provider_appletv
    StreamingProvider.CRUNCHYROLL -> R.drawable.provider_crunchyroll
    StreamingProvider.HULU -> R.drawable.provider_hulu
    StreamingProvider.PARAMOUNT_PLUS -> R.drawable.provider_paramount
    StreamingProvider.PEACOCK -> R.drawable.provider_peacock
    StreamingProvider.ZEE5 -> R.drawable.provider_zee5
    StreamingProvider.SONYLIV -> R.drawable.provider_sonyliv
    StreamingProvider.MUBI -> R.drawable.provider_mubi
}
