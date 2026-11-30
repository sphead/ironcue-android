package com.repwise.app.telemetry

import android.content.Context
import android.os.Build
import com.repwise.app.auth.IroncueApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Anonymous usage numbers and crash reports — only after the user says yes.
 * A random install id (not linked to the account), the days the app is used, how many workouts are finished,
 * and crash stack traces. Nothing about workouts, weights, body or health.
 */
object Telemetry {
    /** null = not asked yet. */
    enum class Choice { YES, NO }

    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences("telemetry", Context.MODE_PRIVATE) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _choice = MutableStateFlow<Choice?>(null)
    val choice: StateFlow<Choice?> = _choice.asStateFlow()

    private val crashFile by lazy { File(app.filesDir, "last_crash.json") }

    private val version by lazy {
        runCatching {
            val i = app.packageManager.getPackageInfo(app.packageName, 0)
            "${i.versionName} (${if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else @Suppress("DEPRECATION") i.versionCode.toLong()})"
        }.getOrDefault("")
    }

    private val install: String
        get() = prefs.getString("install", null) ?: UUID.randomUUID().toString().replace("-", "").also {
            prefs.edit().putString("install", it).apply()
        }

    fun init(context: Context) {
        app = context.applicationContext
        _choice.value = prefs.getString("choice", null)?.let { runCatching { Choice.valueOf(it) }.getOrNull() }
        // Save a crash to disk (no network while crashing); it's sent on the next launch.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            if (_choice.value == Choice.YES) runCatching {
                crashFile.writeText(
                    JSONObject()
                        .put("kind", "crash")
                        .put("message", "${e.javaClass.name}: ${e.message.orEmpty()}".take(500))
                        .put("stack", e.stackTraceToString().take(8000))
                        .put("version", version)
                        .toString(),
                )
            }
            previous?.uncaughtException(thread, e)
        }
    }

    fun setChoice(yes: Boolean) {
        val was = _choice.value
        _choice.value = if (yes) Choice.YES else Choice.NO
        prefs.edit().putString("choice", _choice.value!!.name).apply()
        if (yes) appOpened()
        else if (was == Choice.YES) {
            // Turned off: delete what this install sent, and start fresh if turned on again.
            val id = install
            prefs.edit().remove("install").remove("lastPingDay").apply()
            runCatching { crashFile.delete() }
            scope.launch { post("/v1/t/forget", JSONObject().put("install", id)) }
        }
    }

    /** Once per day at most (plus a finished workout). Also sends a crash saved last time. */
    fun appOpened() {
        if (_choice.value != Choice.YES) return
        scope.launch {
            sendSavedCrash()
            val day = System.currentTimeMillis() / 86_400_000
            if (prefs.getLong("lastPingDay", -1) == day) return@launch
            if (ping(0)) prefs.edit().putLong("lastPingDay", day).apply()
        }
    }

    fun workoutFinished() {
        if (_choice.value != Choice.YES) return
        scope.launch {
            if (ping(1)) prefs.edit().putLong("lastPingDay", System.currentTimeMillis() / 86_400_000).apply()
        }
    }

    private fun ping(workouts: Int): Boolean = post(
        "/v1/t/ping",
        JSONObject().put("install", install).put("platform", "android").put("version", version).put("workouts", workouts),
    )

    private fun sendSavedCrash() {
        if (!crashFile.exists()) return
        val o = runCatching { JSONObject(crashFile.readText()) }.getOrNull()
        if (o == null) { crashFile.delete(); return }
        o.put("install", install).put("platform", "android")
            .put("os", "Android ${Build.VERSION.RELEASE}")
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        if (post("/v1/t/crash", o)) crashFile.delete()
    }

    private fun post(path: String, body: JSONObject): Boolean = runCatching {
        val conn = URL(IroncueApi.BASE + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            conn.responseCode in 200..299
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)
}
