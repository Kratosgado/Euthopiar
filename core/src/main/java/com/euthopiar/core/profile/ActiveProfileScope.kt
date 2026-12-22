package com.euthopiar.core.profile

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * The active profile id, visible to modules that cannot depend on the app's ProfileManager.
 * ProfileManager publishes every switch here; per-profile storage (addons, plugins) follows it.
 */
object ActiveProfileScope {
    const val PRIMARY_ID = "default_user"

    private val _id = MutableStateFlow(PRIMARY_ID)
    val id: StateFlow<String> = _id.asStateFlow()

    fun set(profileId: String) {
        _id.value = profileId.ifBlank { PRIMARY_ID }
    }

    /** Id as it appears inside file and key names. */
    fun fileSafeId(profileId: String): String =
        if (profileId == PRIMARY_ID) PRIMARY_ID else profileId.replace(Regex("[^A-Za-z0-9_-]"), "_")

    /** Primary keeps the legacy name so existing installs need no migration. */
    fun scopedName(base: String, profileId: String): String =
        if (profileId == PRIMARY_ID) base else "${base}_${fileSafeId(profileId)}"

    fun scopedDir(parent: File, base: String, profileId: String): File = File(parent, scopedName(base, profileId))
}
