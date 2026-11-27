package com.repwise.app.sync

import android.content.Context
import android.content.SharedPreferences

/**
 * Records what the user deleted ("w:<startedAt>", "b:<metric>:<takenAt>", "r:<id>") so the deletion
 * reaches their other phones through the backup instead of the record coming back.
 * No-op until [init] (unit tests use the repository without it).
 */
object Tombstones {
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    }

    @Synchronized
    fun add(key: String) {
        val p = prefs ?: return
        p.edit().putStringSet("tombstones", all() + key).apply()
        BackupManager.instance?.changed()
    }

    @Synchronized
    fun all(): Set<String> = prefs?.getStringSet("tombstones", emptySet())?.toSet() ?: emptySet()

    @Synchronized
    fun replace(keys: Set<String>) {
        prefs?.edit()?.putStringSet("tombstones", keys)?.apply()
    }
}
