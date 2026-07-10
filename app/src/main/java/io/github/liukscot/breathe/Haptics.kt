package io.github.liukscot.breathe

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

// Ritmo di respirazione: 6 respiri/min, espirazione più lunga per rilassare.
const val INHALE_MS = 4_000L
const val EXHALE_MS = 6_000L
const val CYCLE_MS = INHALE_MS + EXHALE_MS

// ponytail: la resa aptica cambia da orologio a orologio — questi sono i knob da tarare a mano.
const val TICK_MS = 4L           // durata di un singolo tick: minimo, appena un tocco
const val FIRST_GAP_MS = 320L    // primo tick: leggermente più staccato dal resto
const val START_GAP_MS = 260L    // pausa tra tick a inizio inspirazione (ritmo lento)
const val PEAK_GAP_MS = 60L      // pausa al picco (ritmo veloce)
const val END_GAP_MS = 220L      // pausa a fine inspirazione, dopo la frenata
const val PEAK_AT = 0.8f         // picco più tardi → la fase veloce dura meno, poi frena
const val AMPL_MIN = 45          // intensità dei tick ai bordi della campana (deboli)
const val AMPL_MAX = 125         // intensità al picco (ben percepibile, non aggressiva)
const val TAIL_TICKS = 2         // due tick lenti di "chiusura" sulla discesa
const val TAIL_GAP_MS = 320L     // pausa dei tick di chiusura: più larga delle altre

/** Un tick della raffica: pausa che lo precede + intensità. */
data class Tick(val gapMs: Long, val amplitude: Int)

/**
 * Raffica dell'inspirazione a "campana": tick deboli e radi all'inizio che
 * diventano più forti e fitti fino a [PEAK_AT], poi discesa rapida con tick
 * sempre più deboli e distanziati ([TAIL_TICKS]). L'espirazione è silenzio.
 */
fun inhaleTicks(inhaleMs: Long = INHALE_MS): List<Tick> {
    fun lerp(a: Long, b: Long, f: Float) = (a + (b - a) * f).toLong()
    fun lerpI(a: Int, b: Int, f: Float) = (a + (b - a) * f).toInt()

    val ticks = mutableListOf<Tick>()
    // Riserva spazio per primo tick + coda, così tutto resta dentro l'inspirazione.
    val tailReserve = TAIL_TICKS * (TAIL_GAP_MS + TICK_MS)
    val bodyMs = inhaleMs - (FIRST_GAP_MS + TICK_MS) - tailReserve

    ticks += Tick(FIRST_GAP_MS, AMPL_MIN)
    var t = 0L
    while (true) {
        val f = t.toFloat() / bodyMs
        val (gap, ampl) = if (f < PEAK_AT) {
            val p = f / PEAK_AT // 0..1 in salita
            lerp(START_GAP_MS, PEAK_GAP_MS, p) to lerpI(AMPL_MIN, AMPL_MAX, p)
        } else {
            val p = (f - PEAK_AT) / (1f - PEAK_AT) // 0..1 in discesa
            lerp(PEAK_GAP_MS, END_GAP_MS, p) to lerpI(AMPL_MAX, AMPL_MIN, p)
        }
        if (t + gap + TICK_MS > bodyMs) break
        ticks += Tick(gap, ampl)
        t += gap + TICK_MS
    }
    // Coda in discesa: intensità che continua a calare verso AMPL_MIN.
    repeat(TAIL_TICKS) { i ->
        val p = (i + 1).toFloat() / (TAIL_TICKS + 1)
        ticks += Tick(TAIL_GAP_MS, lerpI(AMPL_MIN * 2, AMPL_MIN, p))
    }
    return ticks
}

/** Waveform di un'inspirazione: [pausa, tick, pausa, tick, ...]. */
fun inhaleEffect(): VibrationEffect {
    val ticks = inhaleTicks()
    val timings = LongArray(ticks.size * 2)
    val amplitudes = IntArray(ticks.size * 2)
    ticks.forEachIndexed { i, tick ->
        timings[2 * i] = tick.gapMs
        timings[2 * i + 1] = TICK_MS
        amplitudes[2 * i + 1] = tick.amplitude
    }
    return VibrationEffect.createWaveform(timings, amplitudes, -1)
}

fun Context.vibrator(): Vibrator =
    (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
