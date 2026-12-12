package app.slothandsteady.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacesTest {
    // Sub4's default: a 27:00 5K is about VDOT 35.
    @Test fun fiveKIn27MinutesIsAboutVdot35() {
        assertEquals(35.0, Paces.vdot(5000.0, 27.0), 0.5)
    }

    @Test fun raceTimeInvertsVdot() {
        val v = Paces.vdot(10_000.0, 52.5)
        assertEquals(52.5, Paces.raceMinutes(v, 10_000.0), 0.01)
    }

    @Test fun sub4MarathonNeedsAboutVdot38() {
        // Daniels' tables put a 4:00 marathon near VDOT 38.
        val v = Paces.vdot(42_195.0, 240.0)
        assertEquals(38.0, v, 0.6)
    }

    @Test fun zonesAreOrderedFromSlowToFast() {
        val v = 40.0
        val easy = Paces.easy(v)
        // pace in seconds per km: a bigger number is slower
        assertTrue(easy.start < easy.endInclusive)          // 70% vVDOT is the fast end of easy, 62% the slow end
        assertTrue(easy.start > Paces.threshold(v))         // threshold is faster than any easy pace
        assertTrue(Paces.threshold(v) > Paces.interval(v))
        assertTrue(Paces.interval(v) > Paces.repetition(v))
    }

    @Test fun formatsMinutesAndSeconds() {
        assertEquals("5:07", Paces.mmss(307.4))
        assertEquals("4:00", Paces.mmss(239.6))
    }
}
