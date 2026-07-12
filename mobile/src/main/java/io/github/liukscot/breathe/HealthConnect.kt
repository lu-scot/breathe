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
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

const val TAG = "Breathe"

/** Oltre questa soglia una sessione non è respiro reale: è un bug di misurazione (visto anche nell'app Google
 *  ufficiale). Invece di perdere il record (delete) o falsare le statistiche, la accorciamo.
 *  10 min + 1 sec perché l'app (watch/MainActivity.kt MAX_MINUTES) permette sessioni fino a 10 min esatti. */
val MAX_PLAUSIBLE_SESSION: Duration = Duration.ofMinutes(10).plusSeconds(1)
val CLAMPED_SESSION_LENGTH: Duration = Duration.ofMinutes(1)

/** Se la sessione supera [MAX_PLAUSIBLE_SESSION], ritorna un endTime clampato a [CLAMPED_SESSION_LENGTH]; altrimenti [end] invariato. */
fun clampImplausibleEnd(start: Instant, end: Instant): Instant =
    if (Duration.between(start, end) >= MAX_PLAUSIBLE_SESSION) start.plus(CLAMPED_SESSION_LENGTH) else end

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
    val clampedEnd = clampImplausibleEnd(start, end)
    val zone = ZoneId.systemDefault().rules
    try {
        insertRecords(
            listOf(
                MindfulnessSessionRecord(
                    startTime = start,
                    startZoneOffset = zone.getOffset(start),
                    endTime = clampedEnd,
                    endZoneOffset = zone.getOffset(clampedEnd),
                    mindfulnessSessionType = MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_BREATHING,
                    title = "Breathe",
                    metadata = Metadata.activelyRecorded(device = Device(type = Device.TYPE_WATCH)),
                )
            )
        )
        if (clampedEnd != end) {
            Log.w(TAG, "Session $start..$end implausible, clamped to $start..$clampedEnd")
        } else {
            Log.i(TAG, "Mindfulness session written: $start .. $end")
        }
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
