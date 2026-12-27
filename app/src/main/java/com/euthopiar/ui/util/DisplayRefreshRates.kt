package com.euthopiar.ui.util

import android.app.Activity
import android.os.Build
import android.view.Display
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Clean-room display refresh rate helper supporting API 26–36.
 * Queries supported modes at the active physical resolution, resolves nearest matches safely
 * across restored preferences or different phones, and updates `preferredDisplayModeId`.
 */
object DisplayRefreshRates {

    private const val MIN_HZ = 48
    private const val MAX_HZ = 240

    private fun currentDisplay(activity: Activity): Display? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
    }.getOrNull()

    /**
     * Returns sorted distinct supported integer refresh rates (`50..240 Hz`) at the active
     * physical resolution (matching current width × height).
     */
    fun supportedRefreshRates(activity: Activity): List<Int> {
        val display = currentDisplay(activity) ?: return emptyList()
        return runCatching {
            val active = display.mode
            val modes = display.supportedModes
                .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
                .ifEmpty { display.supportedModes.toList() }
            modes.map { it.refreshRate.roundToInt() }
                .filter { it in MIN_HZ..MAX_HZ }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
    }

    /**
     * Resolves the best matching `Display.Mode.modeId` for [targetHz] (`0` = system Auto).
     */
    fun resolvePreferredModeId(activity: Activity, targetHz: Int): Int {
        if (targetHz <= 0) return 0
        val display = currentDisplay(activity) ?: return 0
        return runCatching {
            val active = display.mode
            val sameResModes = display.supportedModes
                .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
                .ifEmpty { display.supportedModes.toList() }
            sameResModes
                .filter { it.refreshRate.roundToInt() in MIN_HZ..MAX_HZ }
                .minByOrNull { abs(it.refreshRate - targetHz.toFloat()) }
                ?.modeId ?: 0
        }.getOrDefault(0)
    }

    /**
     * Applies [targetHz] (`0` = Auto) to the Activity window's `preferredDisplayModeId`.
     */
    fun applyRefreshRate(activity: Activity, targetHz: Int) {
        val window = activity.window ?: return
        val modeId = resolvePreferredModeId(activity, targetHz)
        runCatching {
            val lp: WindowManager.LayoutParams = window.attributes
            if (lp.preferredDisplayModeId != modeId) {
                lp.preferredDisplayModeId = modeId
                window.attributes = lp
            }
        }
    }
}
