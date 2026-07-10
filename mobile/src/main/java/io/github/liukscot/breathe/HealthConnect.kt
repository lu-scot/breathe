package io.github.liukscot.breathe

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.ZoneId

const val TAG = "Breathe"

/** Permesso di scrittura per le sessioni di respirazione in Health Connect. */
val MINDFULNESS_PERMISSION: String =
    HealthPermission.getWritePermission(MindfulnessSessionRecord::class)

/** Permesso di lettura (solo per verificare che i record ci siano davvero). */
val MINDFULNESS_READ_PERMISSION: String =
    HealthPermission.getReadPermission(MindfulnessSessionRecord::class)

/** Il client, oppure null se Health Connect non è utilizzabile su questo dispositivo. */
fun healthConnectClientOrNull(context: Context): HealthConnectClient? {
    val status = HealthConnectClient.getSdkStatus(context)
    Log.i(TAG, "Health Connect sdkStatus=$status (AVAILABLE=${HealthConnectClient.SDK_AVAILABLE})")
    return if (status == HealthConnectClient.SDK_AVAILABLE) {
        HealthConnectClient.getOrCreate(context)
    } else {
        null
    }
}

/** Registra una sessione di respiro come record mindfulness (tipo "breathing"). */
suspend fun HealthConnectClient.logBreathing(start: Instant, end: Instant) {
    val zone = ZoneId.systemDefault().rules
    try {
        insertRecords(
            listOf(
                MindfulnessSessionRecord(
                    startTime = start,
                    startZoneOffset = zone.getOffset(start),
                    endTime = end,
                    endZoneOffset = zone.getOffset(end),
                    mindfulnessSessionType = MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_BREATHING,
                    title = "Breathe",
                    metadata = Metadata.activelyRecorded(device = Device(type = Device.TYPE_WATCH)),
                )
            )
        )
        Log.i(TAG, "Mindfulness session written: $start .. $end")
    } catch (e: Exception) {
        Log.e(TAG, "Failed to write mindfulness session", e)
        throw e
    }
}

/** Rilegge da HC le sessioni mindfulness delle ultime 24h e le stampa (verifica). */
suspend fun HealthConnectClient.readRecentBreathing() {
    try {
        val resp = readRecords(
            ReadRecordsRequest(
                recordType = MindfulnessSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(
                    Instant.now().minusSeconds(24 * 3600),
                    Instant.now(),
                ),
            )
        )
        Log.i(TAG, "Read-back: ${resp.records.size} sessioni mindfulness nelle ultime 24h")
        resp.records.forEach {
            Log.i(TAG, "  -> ${it.startTime}..${it.endTime} type=${it.mindfulnessSessionType} origin=${it.metadata.dataOrigin.packageName}")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Read-back fallito", e)
    }
}
