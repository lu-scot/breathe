package io.github.liukscot.breathe

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.Wearable
import java.time.Instant

const val TAG = "Breathe"
const val SESSION_PATH = "/breathe/session"

/**
 * Manda al telefono (via Wearable Data Layer) start/end di una sessione conclusa.
 * Il companion sul telefono la scrive in Health Connect. Fire-and-forget: se il
 * telefono non è raggiungibile la sessione semplicemente non viene registrata.
 */
fun sendSessionToPhone(context: Context, start: Instant, end: Instant) {
    val payload = "${start.toEpochMilli()},${end.toEpochMilli()}".toByteArray()
    val messageClient = Wearable.getMessageClient(context)
    Wearable.getNodeClient(context).connectedNodes
        .addOnSuccessListener { nodes ->
            if (nodes.isEmpty()) {
                Log.w(TAG, "Nessun nodo connesso: sessione non inviata al telefono")
            }
            for (node in nodes) {
                messageClient.sendMessage(node.id, SESSION_PATH, payload)
                    .addOnSuccessListener { Log.i(TAG, "Sessione inviata a ${node.displayName}") }
                    .addOnFailureListener { Log.e(TAG, "Invio a ${node.displayName} fallito", it) }
            }
        }
        .addOnFailureListener { Log.e(TAG, "Impossibile elencare i nodi connessi", it) }
}
