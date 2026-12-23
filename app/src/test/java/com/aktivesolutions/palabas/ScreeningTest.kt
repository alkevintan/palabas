package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.drive.Video
import com.aktivesolutions.palabas.ui.clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ScreeningTest {
    private val screening = Screening()
    private fun videos(vararg titles: String) = titles.map { Video(it, "https://x/$it", 1) }
    private fun now() = screening.programme.value.now?.video?.title
    private fun next() = screening.programme.value.next.map { it.video.title }

    @Test fun playInterruptsAndKeepsTheQueue() {
        screening.play(videos("a", "b"))
        screening.play(videos("c", "d"))
        assertEquals("c", now())
        assertEquals(listOf("d", "b"), next())
    }

    @Test fun queueStartsWhenNothingIsOn() {
        screening.enqueue(videos("a", "b"))
        assertEquals("a", now())
        screening.enqueue(videos("c"))
        assertEquals(listOf("b", "c"), next())
    }

    @Test fun advanceRunsOut() {
        screening.play(videos("a", "b"))
        screening.advance(screening.programme.value.now)
        assertEquals("b", now())
        screening.advance(screening.programme.value.now)
        assertEquals(null, now())
    }

    @Test fun aLateEndingDoesNotSkipTheNewVideo() {
        screening.play(videos("a"))
        val old = screening.programme.value.now
        screening.play(videos("b"))
        screening.advance(old)
        assertEquals("b", now())
    }

    @Test fun stopKeepsTheQueueAndItCanResume() {
        screening.play(videos("a", "b"))
        screening.stop()
        assertEquals(null, now())
        assertEquals(listOf("b"), next())
        screening.advance(null)
        assertEquals("b", now())
    }

    @Test fun sameVideoAgainIsANewShowing() {
        screening.play(videos("a"))
        val first = screening.programme.value.now!!.id
        screening.play(videos("a"))
        assertNotEquals(first, screening.programme.value.now!!.id)
    }

    @Test fun clocks() {
        assertEquals("0:00", clock(-5))
        assertEquals("1:05", clock(65_000))
        assertEquals("1:02:03", clock(3_723_000))
    }
}
