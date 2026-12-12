package com.repwise.app.legal

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Records that the user accepted the current terms (version + time) and completed the health check.
 * Individual health-check answers are NOT stored (data minimization): only whether medical clearance
 * was recommended and acknowledged.
 */
class LegalStore(context: Context) {
    private val prefs = context.getSharedPreferences("legal", Context.MODE_PRIVATE)

    private val _accepted = MutableStateFlow(prefs.getString("version", null) == LegalText.VERSION)
    /** True when the CURRENT version of the terms has been accepted. */
    val accepted: StateFlow<Boolean> = _accepted.asStateFlow()

    private val _healthDone = MutableStateFlow(prefs.getBoolean("health_done", false))
    val healthCheckDone: StateFlow<Boolean> = _healthDone.asStateFlow()

    private val _clearanceAdvised = MutableStateFlow(prefs.getBoolean("clearance_advised", false))
    /** Health check recommended seeing a doctor (user acknowledged it). */
    val clearanceAdvised: StateFlow<Boolean> = _clearanceAdvised.asStateFlow()

    private val _before = MutableStateFlow(prefs.getString("version", null) != null || prefs.getBoolean("accepted_before", false))
    /** Accepted SOME version before (here or on the account). A newer version is then asked in the app, not at setup. */
    val acceptedBefore: StateFlow<Boolean> = _before.asStateFlow()

    /** The account accepted an older version on another install. */
    fun markAcceptedBefore() {
        prefs.edit().putBoolean("accepted_before", true).apply()
        _before.value = true
    }

    val acceptedAt: Long get() = prefs.getLong("accepted_at", 0L)

    fun accept() {
        prefs.edit()
            .putString("version", LegalText.VERSION)
            .putLong("accepted_at", System.currentTimeMillis())
            .putBoolean("age_confirmed", true)
            .putBoolean("accepted_before", true)
            .apply()
        _accepted.value = true
        _before.value = true
    }

    /** This account already accepted the current terms (on another install): no need to ask again. */
    fun acceptedOnAccount() {
        if (_accepted.value) { markSynced(); return }
        accept()
        markSynced()
    }

    /** Whether the server has the current acceptance on the account. */
    val synced: Boolean get() = prefs.getString("synced_version", null) == LegalText.VERSION
    fun markSynced() { prefs.edit().putString("synced_version", LegalText.VERSION).apply() }

    fun completeHealthCheck(clearanceAdvised: Boolean) {
        prefs.edit()
            .putBoolean("health_done", true)
            .putBoolean("clearance_advised", clearanceAdvised)
            .putLong("health_done_at", System.currentTimeMillis())
            .apply()
        _healthDone.value = true
        _clearanceAdvised.value = clearanceAdvised
    }

    fun resetHealthCheck() {
        prefs.edit().remove("health_done").remove("clearance_advised").apply()
        _healthDone.value = false
        _clearanceAdvised.value = false
    }

    fun clear() {
        prefs.edit().clear().apply()
        _accepted.value = false
        _before.value = false
        _healthDone.value = false
        _clearanceAdvised.value = false
    }
}
