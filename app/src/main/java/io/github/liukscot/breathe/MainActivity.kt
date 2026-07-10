package io.github.liukscot.breathe

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Picker
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.dynamicColorScheme
import androidx.wear.compose.material3.rememberPickerState
import java.time.Instant

const val MAX_MINUTES = 10
const val MIN_SCALE = 0.25f

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Material You: usa i colori dinamici del sistema (Wear OS 6+); altrimenti il tema di default.
            val dynamicScheme = dynamicColorScheme(this)
            if (dynamicScheme != null) {
                MaterialTheme(colorScheme = dynamicScheme) { BreatheApp() }
            } else {
                MaterialTheme { BreatheApp() }
            }
        }
    }
}

@Composable
fun BreatheApp() {
    val context = LocalContext.current
    var sessionMinutes by remember { mutableStateOf<Int?>(null) }

    val minutes = sessionMinutes
    if (minutes == null) {
        HomeScreen(onStart = { sessionMinutes = it })
    } else {
        SessionScreen(
            minutes = minutes,
            onComplete = { start, end ->
                // Ignora sessioni troppo brevi (aperte e chiuse subito): niente record spazzatura.
                // Il telefono companion scrive in Health Connect ciò che riceve.
                if (end.epochSecond - start.epochSecond >= 5) {
                    sendSessionToPhone(context, start, end)
                }
            },
            onDone = { sessionMinutes = null },
        )
    }
}

@Composable
fun HomeScreen(onStart: (Int) -> Unit) {
    val pickerState = rememberPickerState(initialNumberOfOptions = MAX_MINUTES)
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.title), color = MaterialTheme.colorScheme.primary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pickerDescription = stringResource(R.string.duration_picker)
            Picker(
                state = pickerState,
                contentDescription = { pickerDescription },
                modifier = Modifier.height(90.dp),
            ) { index ->
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                stringResource(R.string.minutes),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Button(onClick = { onStart(pickerState.selectedOptionIndex + 1) }) {
            Text(stringResource(R.string.start))
        }
    }
}

@Composable
fun SessionScreen(minutes: Int, onComplete: (Instant, Instant) -> Unit, onDone: () -> Unit) {
    val activity = LocalContext.current as ComponentActivity
    var inhaling by remember { mutableStateOf(true) }
    val scale = remember { Animatable(MIN_SCALE) }
    val start = remember { Instant.now() }

    // onComplete scatta a fine composizione (traguardo naturale, tap o schermo spento),
    // quindi la sessione viene registrata in ogni caso di terminazione.
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val vibrator = activity.vibrator()
        onDispose {
            vibrator.cancel()
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onComplete(start, Instant.now())
        }
    }

    LaunchedEffect(Unit) {
        val vibrator = activity.vibrator()
        val effect = inhaleEffect()
        val cycles = (minutes * 60_000L / CYCLE_MS).toInt().coerceAtLeast(1)
        repeat(cycles) {
            inhaling = true
            vibrator.vibrate(effect)
            scale.animateTo(1f, tween(INHALE_MS.toInt(), easing = FastOutSlowInEasing))
            inhaling = false
            vibrator.cancel()
            scale.animateTo(MIN_SCALE, tween(EXHALE_MS.toInt(), easing = LinearOutSlowInEasing))
        }
        onDone()
    }

    // ponytail: tap ovunque per terminare — niente conferma, è solo una sessione di respiro.
    Box(
        modifier = Modifier.fillMaxSize().clickable { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Text(
            stringResource(if (inhaling) R.string.inhale else R.string.exhale),
            color = if (inhaling) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.primary,
        )
    }
}
