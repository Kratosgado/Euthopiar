package com.euthopiar.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.EntitlementSnapshot
import com.euthopiar.data.gifts.GiftManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconManagerEntitlementTest {

    @Test
    fun enforceEntitlementIfNeeded_revertsOsPersistedPremiumAliasWhenCleared() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkg = context.packageName
        val defaultOption = AppIconManager.allIcons.first { it.id == AppIconManager.DEFAULT_ICON_ID }
        val premiumOption = AppIconManager.premiumIcons.first()

        // Ensure aliases exist in Robolectric PackageManager shadow
        val shadowPm = shadowOf(pm)
        shadowPm.addActivityIfNotPresent(ComponentName(pkg, defaultOption.aliasClassName))
        shadowPm.addActivityIfNotPresent(ComponentName(pkg, premiumOption.aliasClassName))

        // Simulate user having previously equipped a premium icon before clearing app data
        assertTrue(AppIconManager.applyAppIcon(context, premiumOption.id))
        assertEquals(premiumOption.id, AppIconManager.getActiveIconId(context))

        // Empty entitlements (cleared DataStore / logged-out launch) must revert OS launcher alias to default
        AppIconManager.enforceEntitlementIfNeeded(context, EntitlementSnapshot.EMPTY)
        assertEquals(AppIconManager.DEFAULT_ICON_ID, AppIconManager.getActiveIconId(context))
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            pm.getComponentEnabledSetting(ComponentName(pkg, defaultOption.aliasClassName))
        )
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            pm.getComponentEnabledSetting(ComponentName(pkg, premiumOption.aliasClassName))
        )

        // Meanwhile a verified entitlement owning that app icon keeps it intact
        assertTrue(AppIconManager.applyAppIcon(context, premiumOption.id))
        val activeEntitlement = EntitlementSnapshot(
            userId = "user-1",
            cosmeticsBySlot = mapOf(
                CosmeticSlot.APP_ICON to listOf(
                    com.euthopiar.core.gifts.UnlockedCosmeticItem(
                        slot = CosmeticSlot.APP_ICON,
                        key = premiumOption.cosmeticKey!!,
                        label = premiumOption.label,
                    )
                )
            ),
        )
        AppIconManager.enforceEntitlementIfNeeded(context, activeEntitlement)
        assertEquals(premiumOption.id, AppIconManager.getActiveIconId(context))
    }

    @Test
    fun shouldRevertIconOnEmptyDiskState_onlyRevertsOnConfirmedEmptyWithoutIoError() {
        assertTrue(GiftManager.shouldRevertIconOnEmptyDiskState(hadIoError = false, storedUser = null))
        assertTrue(GiftManager.shouldRevertIconOnEmptyDiskState(hadIoError = false, storedUser = "   "))
        assertFalse(GiftManager.shouldRevertIconOnEmptyDiskState(hadIoError = true, storedUser = null))
        assertFalse(GiftManager.shouldRevertIconOnEmptyDiskState(hadIoError = true, storedUser = "user-1"))
        assertFalse(GiftManager.shouldRevertIconOnEmptyDiskState(hadIoError = false, storedUser = "user-1"))
    }
}
