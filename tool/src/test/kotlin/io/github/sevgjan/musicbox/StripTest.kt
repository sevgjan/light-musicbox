package io.github.sevgjan.musicbox

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StripTest {
    @Test
    fun combCoversTwoOctavesOfCMajor() {
        assertEquals(60, Strip.midi(0))
        assertEquals(72, Strip.midi(7))
        assertEquals(84, Strip.midi(14))
        assertEquals("G4", Strip.name(4))
    }

    @Test
    fun togglePunchesAndUnpunches() {
        val s = Strip(1, "t", rows = 12)
        val punched = s.toggle(3, 5)
        assertTrue(punched.has(3, 5))
        assertEquals(listOf(5), punched.notesAt(3))
        assertFalse(punched.toggle(3, 5).has(3, 5))
    }

    @Test
    fun rowsWrapBothWays() {
        val s = Strip(1, "t", rows = 12).toggle(0, 2)
        assertEquals(listOf(2), s.notesAt(12))
        assertEquals(listOf(2), s.notesAt(-12))
        assertEquals(11, s.wrap(-1))
    }

    @Test
    fun bundledTunesFitTheirBarsAndComb() {
        for (t in Tunes.all()) {
            assertEquals(0, t.rows % t.bar, t.name)
            assertTrue(t.holes.all { it / Strip.NOTES < t.rows && it % Strip.NOTES in 0 until Strip.NOTES }, t.name)
            assertTrue(t.holes.size > 20, t.name)
        }
        assertEquals(64, Tunes.ode(2).rows)
        assertEquals(96, Tunes.twinkle(3).rows)
    }

    @Test
    fun tempoFollowsCranking() {
        // Eighth-note rows every 250 ms = 4 rows/s = 120 quarter notes a minute.
        val t = listOf(0L, 250, 500, 750, 1000)
        assertEquals(120, Tempo.bpm(t, now = 1000))
        assertNull(Tempo.bpm(listOf(0L, 250), now = 250))
        assertNull(Tempo.bpm(t, now = 5000))
    }

    @Test
    fun renderLengthMatchesRows() {
        val s = Tunes.lullaby(1)
        val pcm = Render.strip(s, rate = 8000, bpm = 120) { FloatArray(10) { 0.1f } }
        assertEquals(48 * 2000 + (8000 * 1.6).toInt(), pcm.size)
        assertEquals("ode-to-joy", Render.fileName("Ode to Joy!"))
    }
}
