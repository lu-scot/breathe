package io.github.liukscot.breathe

import org.junit.Assert.assertTrue
import org.junit.Test

class TickGapsTest {

    private val ticks = inhaleTicks()
    private val gaps = ticks.map { it.gapMs }

    @Test
    fun `ticks fit within inhale duration`() {
        val total = gaps.sum() + ticks.size * TICK_MS
        assertTrue("total $total exceeds $INHALE_MS", total <= INHALE_MS)
        assertTrue("expected many ticks, got ${ticks.size}", ticks.size > 10)
    }

    @Test
    fun `gaps shrink slowly then grow back near the end`() {
        val minIndex = gaps.indexOf(gaps.min())
        // il picco di velocità (gap minimo) deve stare oltre metà inspirazione...
        assertTrue("peak too early at $minIndex/${gaps.size}", minIndex > gaps.size / 2)
        // ...e dopo il picco il ritmo deve rallentare
        assertTrue("no slowdown after peak", gaps.last() > gaps[minIndex])
    }

    @Test
    fun `first tick is more spaced than the rest`() {
        assertTrue("first gap should be FIRST_GAP_MS", gaps.first() == FIRST_GAP_MS)
        assertTrue("first gap not more spaced than the second", gaps.first() > gaps[1])
    }

    @Test
    fun `body gaps stay within configured bounds`() {
        // Escludi il primo tick (staccato a parte) e la coda finale.
        val body = gaps.drop(1).dropLast(TAIL_TICKS)
        for (gap in body) {
            assertTrue("gap $gap out of bounds", gap in PEAK_GAP_MS..START_GAP_MS)
        }
    }

    @Test
    fun `tail closes with spaced ticks`() {
        val tail = gaps.takeLast(TAIL_TICKS)
        assertTrue("expected $TAIL_TICKS closing ticks", tail.size == TAIL_TICKS)
        assertTrue("closing ticks not spaced apart", tail.all { it == TAIL_GAP_MS && it > END_GAP_MS })
    }

    @Test
    fun `amplitude follows a bell curve`() {
        val ampls = ticks.map { it.amplitude }
        val peakIndex = ampls.indexOf(ampls.max())
        // parte debole, cresce fino al massimo, poi cala
        assertTrue("starts too strong", ampls.first() == AMPL_MIN)
        assertTrue("peak amplitude wrong", ampls.max() in (AMPL_MAX - 10)..AMPL_MAX)
        assertTrue("no rise before peak", ampls.take(peakIndex + 1).zipWithNext().all { (a, b) -> b >= a })
        // la coda deve scendere fino alla fine
        assertTrue("no fall after peak", ampls.subList(peakIndex, ampls.size).zipWithNext().all { (a, b) -> b <= a })
    }
}
