package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.ListeningDna
import com.luc4n3x.levyra.domain.ListeningDnaPeriod

internal class ListeningDnaCache {
    private data class Snapshot(val dna: ListeningDna, val revision: Long, val offset: Long, val time: Long)

    private val periods = mutableMapOf<ListeningDnaPeriod, Snapshot>()

    fun put(dna: ListeningDna, revision: Long, offset: Long, now: Long) {
        periods[dna.period] = Snapshot(dna, revision, offset, now)
    }

    fun get(period: ListeningDnaPeriod, revision: Long, offset: Long, now: Long): ListeningDna? =
        periods[period]?.takeIf {
            it.revision == revision && it.offset == offset && now - it.time in 0L until 60_000L &&
                (now + offset) / 86_400_000 == (it.time + offset) / 86_400_000
        }?.dna

    fun clear() = periods.clear()
}
