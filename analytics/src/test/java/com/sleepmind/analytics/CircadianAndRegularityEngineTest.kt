package com.sleepmind.analytics

import com.sleepmind.analytics.CircadianAndRegularityEngine.NightWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircadianAndRegularityEngineTest {

    @Test
    fun `identical schedule yields SRI of 100`() {
        val nights = (1..7).map { d ->
            NightWindow("2026-12-0$d", isFreeDay = d >= 6, onsetMinFromNoon = 720, wakeMinFromNoon = 1170)
        }
        assertEquals(100.0, CircadianAndRegularityEngine.computeSri(nights), 0.01)
    }

    @Test
    fun `social jetlag computes circular midpoint shift`() {
        val nights = listOf(
            NightWindow("2026-12-14", false, 720, 1140), // midpoint 930 (03:30)
            NightWindow("2026-12-15", false, 720, 1140),
            NightWindow("2026-12-19", true, 780, 1260),  // midpoint 1020 (05:00)
            NightWindow("2026-12-20", true, 780, 1260)
        )
        val mctq = CircadianAndRegularityEngine.computeMctq(nights)
        assertEquals(90.0, mctq.socialJetlagMin, 0.01)
        assertTrue(mctq.msfScMinFromNoon < mctq.msfMinFromNoon)
    }

    @Test
    fun `caffeine decay halves every half-life`() {
        val rem = CircadianAndRegularityEngine.remainingCaffeineMg(100.0, hoursElapsed = 5.0, halfLifeHours = 5.0)
        assertEquals(50.0, rem, 0.01)
    }

    @Test
    fun `tag correlation stays locked below 5 yes and 5 no days`() {
        val nights = (1..10).map { i ->
            val tags = if (i <= 4) setOf("Late Caffeine") else emptySet()
            NightWindow("2026-12-${i.toString().padStart(2, '0')}", false, 720, 1140, tags = tags)
        }
        val locked = CircadianAndRegularityEngine.computeTagAssociations(nights, listOf("Late Caffeine")).first()
        assertFalse(locked.unlocked)
        assertNull(locked.deltaMinutes)

        val unlockedNights = nights + NightWindow("2026-12-11", false, 720, 1080, tags = setOf("Late Caffeine"))
        val unlocked = CircadianAndRegularityEngine.computeTagAssociations(unlockedNights, listOf("Late Caffeine")).first()
        assertTrue(unlocked.unlocked)
        assertNotNull(unlocked.deltaMinutes)
    }

    @Test
    fun `modified z-score flags extreme all-nighter outlier`() {
        val z = CircadianAndRegularityEngine.modifiedZScores(listOf(450.0, 460.0, 445.0, 455.0, 450.0, 180.0))
        assertTrue(kotlin.math.abs(z.last()) > 3.5)
    }
}
