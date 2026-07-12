package io.github.liukscot.breathe

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ClampImplausibleEndTest {

    private val start = Instant.parse("2026-07-11T14:51:00Z")

    @Test
    fun `session under threshold is left untouched`() {
        val end = start.plus(Duration.ofMinutes(5))
        assertEquals(end, clampImplausibleEnd(start, end))
    }

    @Test
    fun `session at the app's max allowed duration (10 min) is left untouched`() {
        val end = start.plus(Duration.ofMinutes(10))
        assertEquals(end, clampImplausibleEnd(start, end))
    }

    @Test
    fun `session at exactly the threshold is clamped`() {
        val end = start.plus(MAX_PLAUSIBLE_SESSION)
        assertEquals(start.plus(CLAMPED_SESSION_LENGTH), clampImplausibleEnd(start, end))
    }

    @Test
    fun `session like the reported bug (1h5min) is clamped to 1 minute`() {
        val end = start.plus(Duration.ofHours(1).plusMinutes(5))
        assertEquals(start.plus(Duration.ofMinutes(1)), clampImplausibleEnd(start, end))
    }
}
