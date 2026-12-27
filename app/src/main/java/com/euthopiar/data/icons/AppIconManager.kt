package com.euthopiar.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

data class AppIconOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val accentHex: String,
    val assetPath: String,
    val aliasClassName: String,
) {
    val accentColor: Color
        get() = try {
            Color(android.graphics.Color.parseColor(accentHex))
        } catch (_: Throwable) {
            Color.White
        }
}

/** Launcher icons. Only the free icons ship in this fork. */
object AppIconManager {

    const val DEFAULT_ICON_ID = "default"

    val allIcons: List<AppIconOption> = listOf(
        AppIconOption(
            id = "default",
            label = "Obsidian",
            subtitle = "Signature smoked glass",
            accentHex = "#B8C2D1",
            assetPath = "app_icons/icon_obsidian.png",
            aliasClassName = "com.euthopiar.MainActivityAliasDefault",
        ),
        AppIconOption(
            id = "arctic_slate",
            label = "Arctic Slate",
            subtitle = "Titanium mist sheen",
            accentHex = "#A8BED6",
            assetPath = "app_icons/icon_arctic_slate.png",
            aliasClassName = "com.euthopiar.MainActivityAliasArcticSlate",
        ),
        AppIconOption(
            id = "midnight_sapphire",
            label = "Midnight Sapphire",
            subtitle = "Cinema cobalt glow",
            accentHex = "#5484FF",
            assetPath = "app_icons/icon_midnight_sapphire.png",
            aliasClassName = "com.euthopiar.MainActivityAliasMidnightSapphire",
        ),
    )

    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun findById(id: String?): AppIconOption? {
        val clean = id?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return allIcons.first()
        return allIcons.firstOrNull { it.id == clean }
    }

    fun isAliasInstalled(context: Context, option: AppIconOption): Boolean {
        return runCatching {
            val component = ComponentName(context.packageName, option.aliasClassName)
            context.packageManager.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS)
            true
        }.getOrDefault(false)
    }

    fun availableIcons(context: Context): List<AppIconOption> = allIcons

    fun getActiveIconId(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in allIcons) {
            if (!isAliasInstalled(context, icon)) continue
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon.id
            }
        }
        return DEFAULT_ICON_ID
    }

    /**
     * Enables the target `<activity-alias>` FIRST before disabling sibling aliases so the
     * launcher always keeps a valid entry point and avoids blanking the home-screen shortcut.
     */
    fun applyAppIcon(context: Context, requestedId: String): Boolean {
        val target = findById(requestedId) ?: allIcons.first()
        if (!isAliasInstalled(context, target)) return false
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            val targetComponent = ComponentName(pkg, target.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            for (icon in allIcons) {
                if (icon.id == target.id || !isAliasInstalled(context, icon)) continue
                val other = ComponentName(pkg, icon.aliasClassName)
                val current = pm.getComponentEnabledSetting(other)
                if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        other,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    fun loadPreviewBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        val decoded = runCatching {
            context.applicationContext.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (decoded != null) {
            bitmapCache[assetPath] = decoded
        }
        return decoded
    }
}
