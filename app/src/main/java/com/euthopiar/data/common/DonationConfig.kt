package com.euthopiar.data.common

/**
 * Global donation configuration and constants for Euthopiar.
 */
object DonationConfig {
    const val BUY_ME_A_COFFEE_URL = "https://buymeacoffee.com/TheARCreactorGUY"
    const val RAZORPAY_SUPPORT_URL = ""
    const val COOLDOWN_MS = 24L * 60L * 60L * 1000L

    fun isRazorpayConfigured(): Boolean = RAZORPAY_SUPPORT_URL.isNotBlank()

    fun buildBmacUrl(): String = BUY_ME_A_COFFEE_URL

    fun buildRazorpayUrl(email: String? = null): String {
        val base = RAZORPAY_SUPPORT_URL.trim()
        if (base.isEmpty()) return ""
        val cleanEmail = email?.trim().orEmpty()
        if (cleanEmail.isEmpty()) return base
        val sep = if ('?' in base) '&' else '?'
        return "${base}${sep}email=${java.net.URLEncoder.encode(cleanEmail, "UTF-8")}"
    }
}
