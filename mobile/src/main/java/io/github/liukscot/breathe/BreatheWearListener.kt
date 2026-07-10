package io.github.liukscot.breathe

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking
import java.time.Instant

const val SESSION_PATH = "/breathe/session"

/**
 * Riceve dal watch (via Wearable Data Layer) start/end di una sessione conclusa
 * e la scrive in Health Connect sul telefono, dove Google Health/Fitbit può leggerla.
 * onMessageReceived gira già su un thread di background, quindi runBlocking è ok.
 */
class BreatheWearListener : WearableListenerService() {

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != SESSION_PATH) return

        val parts = String(event.data).split(",")
        val start = parts.getOrNull(0)?.toLongOrNull()?.let(Instant::ofEpochMilli)
        val end = parts.getOrNull(1)?.toLongOrNull()?.let(Instant::ofEpochMilli)
        if (start == null || end == null) {
            Log.e(TAG, "Payload sessione non valido: ${String(event.data)}")
            return
        }

        val client = healthConnectClientOrNull(this)
        if (client == null) {
            Log.e(TAG, "Health Connect non disponibile: sessione non registrata")
            return
        }

        runBlocking {
            val granted = client.permissionController.getGrantedPermissions()
            if (MINDFULNESS_PERMISSION in granted) {
                runCatching { client.logBreathing(start, end) }
            } else {
                Log.w(TAG, "Permesso WRITE_MINDFULNESS mancante: apri l'app telefono per concederlo")
            }
        }
    }
}
