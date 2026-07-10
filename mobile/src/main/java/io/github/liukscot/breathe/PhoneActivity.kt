package io.github.liukscot.breathe

import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.runBlocking

/**
 * Unica schermata del companion telefono: chiede il permesso di scrittura mindfulness
 * a Health Connect. Serve solo una volta; poi il [BreatheWearListener] scrive in background.
 */
class PhoneActivity : ComponentActivity() {

    private val text by lazy {
        TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(60, 120, 60, 60)
        }
    }

    private val requestPermission = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted -> render(granted.contains(MINDFULNESS_PERMISSION)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(text)

        if (healthConnectClientOrNull(this) == null) {
            text.text = "Health Connect non è disponibile su questo telefono."
            return
        }
        // launch() è idempotente: se il permesso c'è già, il dialog si chiude subito con granted.
        requestPermission.launch(setOf(MINDFULNESS_PERMISSION, MINDFULNESS_READ_PERMISSION))
    }

    private fun render(granted: Boolean) {
        if (!granted) {
            text.text = "Permesso negato.\n\nRiapri l'app e concedi il permesso, altrimenti le sessioni non verranno registrate."
            return
        }
        text.text = "Permesso concesso.\n\nLe sessioni di respiro fatte sul watch verranno registrate qui in Health Connect."
        val client = healthConnectClientOrNull(this) ?: return
        // Verifica: rilegge e stampa nel log cosa c'è davvero in HC.
        Thread { runBlocking { client.readRecentBreathing() } }.start()
    }
}
