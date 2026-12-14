package com.cyzer.cyzercalendar.ui.screens.calendar

import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence

data class PositionedBlock(
    val occurrence: EventOccurrence,
    val startMinute: Int,   // minutes from 00:00
    val endMinute: Int,
    val column: Int,        // 0-based lane within its overlap cluster
    val columnCount: Int    // total lanes in that cluster
)

object DayLayout {
    /** Lay out timed (non-all-day) occurrences for a single day into overlap columns. */
    fun layout(dayOccurrences: List<EventOccurrence>): List<PositionedBlock> {
        val timed = dayOccurrences
            .filter { occ ->
                !occ.event.isAllDay &&
                occ.event.endMinuteOfDay > occ.event.startMinuteOfDay &&   // reject zero/negative duration
                (occ.event.endMinuteOfDay - occ.event.startMinuteOfDay) >= 15 // reject sub-15-min degenerate rows
            }
            .map {
                val s = it.event.startMinuteOfDay.coerceIn(0, 1439)
                val e = it.event.endMinuteOfDay.coerceIn(s + 15, 1440)   // floor at 15 min
                Triple(it, s, e)
            }
            .sortedWith(compareBy({ it.second }, { it.third }))

        val result = mutableListOf<PositionedBlock>()
        var cluster = mutableListOf<Triple<EventOccurrence, Int, Int>>()
        var clusterEnd = -1

        fun flush() {
            if (cluster.isEmpty()) return
            // greedy column assignment within cluster
            val colEnds = mutableListOf<Int>() // end minute per column
            val assigned = IntArray(cluster.size)
            cluster.forEachIndexed { i, (_, s, e) ->
                var placed = -1
                for (c in colEnds.indices) { if (s >= colEnds[c]) { placed = c; colEnds[c] = e; break } }
                if (placed == -1) { colEnds.add(e); placed = colEnds.size - 1 }
                assigned[i] = placed
            }
            val count = colEnds.size
            cluster.forEachIndexed { i, (occ, s, e) ->
                result.add(PositionedBlock(occ, s, e, assigned[i], count))
            }
            cluster = mutableListOf(); clusterEnd = -1
        }

        for (t in timed) {
            val (_, s, e) = t
            if (cluster.isNotEmpty() && s >= clusterEnd) flush()
            cluster.add(t); clusterEnd = maxOf(clusterEnd, e)
        }
        flush()
        return result
    }
}
