package lv.porcija.app

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** Result callback usable from Java: status is "ok", "granted", "denied", "no_permission", "update_required", "unsupported" or "error". */
fun interface HealthCallback {
    fun onResult(status: String, steps: Long)
}

/** Reads step counts from Health Connect (where fitness-band apps such as Mi Fitness, Zepp, Samsung Health, Fitbit, Garmin write them). */
class HealthSteps(private val activity: ComponentActivity) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val perms = setOf(HealthPermission.getReadPermission(StepsRecord::class))
    private var pending: HealthCallback? = null
    /** Last error text, for showing in the app */
    var lastError: String = ""

    // must be registered while the activity is being created
    private val launcher: ActivityResultLauncher<Set<String>> =
        activity.registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
            val cb = pending
            pending = null
            cb?.onResult(if (granted.containsAll(perms)) "granted" else "denied", 0L)
        }

    fun availability(): String = when (HealthConnectClient.getSdkStatus(activity)) {
        HealthConnectClient.SDK_AVAILABLE -> "available"
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "update_required"
        else -> "unsupported"
    }

    fun connect(cb: HealthCallback) {
        val a = availability()
        if (a != "available") { cb.onResult(a, 0L); return }
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(activity)
                val have = client.permissionController.getGrantedPermissions()
                if (have.containsAll(perms)) {
                    cb.onResult("granted", 0L)
                } else {
                    pending = cb
                    launcher.launch(perms)
                }
            } catch (e: Exception) {
                lastError = (e.javaClass.simpleName + ": " + (e.message ?: "")).take(200)
                cb.onResult("error", 0L)
            }
        }
    }

    fun readSteps(day: String, cb: HealthCallback) {
        if (availability() != "available") { cb.onResult("unsupported", 0L); return }
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(activity)
                if (!client.permissionController.getGrantedPermissions().containsAll(perms)) {
                    cb.onResult("no_permission", 0L)
                    return@launch
                }
                val zone = ZoneId.systemDefault()
                val d = LocalDate.parse(day)
                val result = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(
                            d.atStartOfDay(zone).toInstant(),
                            d.plusDays(1).atStartOfDay(zone).toInstant()
                        )
                    )
                )
                var total = result[StepsRecord.COUNT_TOTAL]
                if (total == null) {
                    // no aggregate value: add up the raw records instead
                    val recs = client.readRecords(
                        ReadRecordsRequest(
                            StepsRecord::class,
                            TimeRangeFilter.between(d.atStartOfDay(zone).toInstant(), d.plusDays(1).atStartOfDay(zone).toInstant())
                        )
                    ).records
                    total = recs.sumOf { it.count }
                }
                lastError = ""
                cb.onResult("ok", total ?: 0L)
            } catch (e: Exception) {
                lastError = (e.javaClass.simpleName + ": " + (e.message ?: "")).take(200)
                cb.onResult("error", 0L)
            }
        }
    }
}
