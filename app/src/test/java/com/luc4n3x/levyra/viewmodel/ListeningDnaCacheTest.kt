package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.ListeningDna
import com.luc4n3x.levyra.domain.ListeningDnaPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningDnaCacheTest {
    @Test
    fun summaryExpiresOnHistoryClockZoneOrPeriodChanges() {
        val cache = ListeningDnaCache()
        val dna = ListeningDna(plays = 3)
        cache.put(dna, 5, 0, 500)
        assertEquals(dna, cache.get(dna.period, 5, 0, 600))
        assertNull(cache.get(ListeningDnaPeriod.AllTime, 5, 0, 600))
        assertNull(cache.get(dna.period, 6, 0, 600))
        assertNull(cache.get(dna.period, 5, 1, 600))
        assertNull(cache.get(dna.period, 5, 0, 400))
        assertNull(cache.get(dna.period, 5, 0, 60500))
        cache.clear()
        assertNull(cache.get(dna.period, 5, 0, 600))
    }
}
