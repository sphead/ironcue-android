package com.repwise.app.health

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Mass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Optional Health Connect sync (off until the user turns it on in Account): Ironcue writes finished strength workouts
 * and bodyweight entries. Separately, and only if the user turns on "Count runs and rides" for their crew, it reads
 * running and cycling sessions (time and distance) to count them toward the crew goal.
 */
object HealthSync {
    private const val PREFS = "health"
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val permissions: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
    )

    fun init(context: Context) { app = context.applicationContext }

    /** Reading runs and rides, for the crew goal. */
    val cardioPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(androidx.health.connect.client.records.DistanceRecord::class),
    )

    fun cardioEnabled(ctx: Context = app): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("cardio", false)
    fun setCardioEnabled(ctx: Context, on: Boolean) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("cardio", on).apply()

    suspend fun cardioGranted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
            .contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))
    }.getOrDefault(false)

    /** A run or ride from another app (not Ironcue's own workouts). */
    data class Cardio(val sport: String, val startMs: Long, val endMs: Long, val distanceKm: Double?)

    private val RUNS = setOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)
    private val RIDES = setOf(ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY)

    /** Runs and rides since [sinceMs], each at least 10 minutes. Empty when off or not allowed. */
    suspend fun readCardio(ctx: Context, sinceMs: Long): List<Cardio> {
        if (!cardioEnabled(ctx) || !available(ctx) || !cardioGranted(ctx)) return emptyList()
        return runCatching {
            val client = HealthConnectClient.getOrCreate(ctx)
            val range = androidx.health.connect.client.time.TimeRangeFilter.after(Instant.ofEpochMilli(sinceMs))
            val sessions = client.readRecords(
                androidx.health.connect.client.request.ReadRecordsRequest(ExerciseSessionRecord::class, range, pageSize = 100),
            ).records
            sessions.filter { it.metadata.dataOrigin.packageName != ctx.packageName }.mapNotNull { r ->
                val sport = when (r.exerciseType) { in RUNS -> "run"; in RIDES -> "ride"; else -> return@mapNotNull null }
                val start = r.startTime.toEpochMilli()
                val end = r.endTime.toEpochMilli()
                if (end - start < 10 * 60_000L) return@mapNotNull null
                val km = runCatching {
                    client.aggregate(
                        androidx.health.connect.client.request.AggregateRequest(
                            setOf(androidx.health.connect.client.records.DistanceRecord.DISTANCE_TOTAL),
                            androidx.health.connect.client.time.TimeRangeFilter.between(r.startTime, r.endTime),
                        ),
                    )[androidx.health.connect.client.records.DistanceRecord.DISTANCE_TOTAL]?.inKilometers
                }.getOrNull()
                Cardio(sport, start, end, km?.takeIf { it > 0 })
            }
        }.getOrDefault(emptyList())
    }

    // ---- steps: shown on Home, only on this phone, never sent anywhere

    val stepsPermissions: Set<String> = setOf(HealthPermission.getReadPermission(androidx.health.connect.client.records.StepsRecord::class))

    fun stepsEnabled(ctx: Context = app): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("steps", false)
    fun setStepsEnabled(ctx: Context, on: Boolean) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("steps", on).apply()

    suspend fun stepsGranted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(stepsPermissions)
    }.getOrDefault(true)

    /** Steps for each of the last 7 days, today last. Null when off, not allowed, or not available. */
    suspend fun readSteps(ctx: Context): List<Long>? {
        if (!stepsEnabled(ctx) || !available(ctx)) return null
        return runCatching {
            val client = HealthConnectClient.getOrCreate(ctx)
            if (!client.permissionController.getGrantedPermissions().containsAll(stepsPermissions)) return null
            val total = androidx.health.connect.client.records.StepsRecord.COUNT_TOTAL
            val today = java.time.LocalDate.now()
            // Health Connect adds up phone and watch itself, without counting the same steps twice.
            val days = client.aggregateGroupByPeriod(
                androidx.health.connect.client.request.AggregateGroupByPeriodRequest(
                    setOf(total),
                    androidx.health.connect.client.time.TimeRangeFilter.between(today.minusDays(6).atStartOfDay(), today.plusDays(1).atStartOfDay()),
                    java.time.Period.ofDays(1),
                ),
            ).associate { it.startTime.toLocalDate() to (it.result[total] ?: 0L) }
            (6 downTo 0).map { (days[today.minusDays(it.toLong())] ?: 0L).coerceIn(0L, 200_000L) }
        }.getOrNull()
    }

    /** SDK_AVAILABLE, or needs installing/updating (Android 13 and older use the Health Connect app). */
    fun status(ctx: Context): Int = HealthConnectClient.getSdkStatus(ctx)

    fun available(ctx: Context) = status(ctx) == HealthConnectClient.SDK_AVAILABLE

    fun enabled(ctx: Context = app): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun setEnabled(ctx: Context, on: Boolean) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply()

    fun permissionContract() = PermissionController.createRequestPermissionResultContract()

    suspend fun granted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(permissions)
    }.getOrDefault(false)

    /** Opens the Play Store page for Health Connect (needed on Android 13 and older). */
    fun installIntent(ctx: Context): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata&url=healthconnect%3A%2F%2Fonboarding"))
            .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun ready(): Boolean = ::app.isInitialized && enabled(app) && available(app)

    fun saveWorkout(title: String, startMs: Long, endMs: Long) {
        if (!ready() || endMs <= startMs) return
        scope.launch {
            runCatching {
                val zone = ZoneId.systemDefault()
                val start = Instant.ofEpochMilli(startMs)
                val end = Instant.ofEpochMilli(endMs)
                HealthConnectClient.getOrCreate(app).insertRecords(
                    listOf(
                        ExerciseSessionRecord(
                            startTime = start, startZoneOffset = zone.rules.getOffset(start),
                            endTime = end, endZoneOffset = zone.rules.getOffset(end),
                            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                            title = title,
                            metadata = Metadata.manualEntry(),
                        ),
                    ),
                )
            }
        }
    }

    fun saveWeight(kg: Double, atMs: Long) {
        if (!ready()) return
        scope.launch {
            runCatching {
                val t = Instant.ofEpochMilli(atMs)
                HealthConnectClient.getOrCreate(app).insertRecords(
                    listOf(WeightRecord(time = t, zoneOffset = ZoneId.systemDefault().rules.getOffset(t), weight = Mass.kilograms(kg), metadata = Metadata.manualEntry())),
                )
            }
        }
    }
}

/** Health Connect's "why does Ironcue need this?" link: opens the privacy policy. */
class HealthRationaleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.repwise.app.legal.LegalText.PRIVACY_URL))) }
        finish()
    }
}
