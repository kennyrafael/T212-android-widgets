package app.portfoliochart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class SeriesTest {
    private val day = 86_400_000L
    private val hour = 3_600_000L
    private val now = 1_800_000_000_000L
    private val lisbon = ZoneId.of("Europe/Lisbon")

    @Test fun nothingSavedGivesNoChart() =
        assertNull(Series.build(emptyList(), Period.M1, false, now))

    @Test fun firstReadingIsFlat() {
        val d = Series.build(listOf(Sample(now, 1000.0, 50.0)), Period.M1, false, now)!!
        assertEquals(1, d.points.size)
        assertEquals(0.0, d.change, 1e-9)
        assertEquals(now, d.since)
    }

    @Test fun startsFromTheLastValueBeforeThePeriod() {
        val s = listOf(
            Sample(now - 20 * day, 500.0, 0.0),
            Sample(now - 8 * day, 1000.0, 0.0),
            Sample(now - 2 * day, 1200.0, 0.0),
            Sample(now, 1100.0, 0.0),
        )
        val d = Series.build(s, Period.W1, false, now)!!
        assertEquals(now - 7 * day, d.points.first().t)
        assertEquals(100.0, d.change, 1e-9)
        assertEquals(10.0, d.percent!!, 1e-9)
        assertEquals(1000.0, d.low, 1e-9)
        assertEquals(1200.0, d.high, 1e-9)
        assertNull(d.since)
    }

    @Test fun shortHistoryNamesItsStart() {
        val s = listOf(Sample(now - 3 * day, 1000.0, 0.0), Sample(now, 900.0, 0.0))
        val d = Series.build(s, Period.Y1, false, now)!!
        assertEquals(now - 3 * day, d.since)
        assertEquals(-10.0, d.percent!!, 1e-9)
    }

    @Test fun aDepositDoesNotCountAsProfit() {
        val s = listOf(Sample(now - day, 1000.0, 40.0), Sample(now, 2010.0, 50.0))
        val d = Series.build(s, Period.W1, true, now)!!
        assertEquals(10.0, d.change, 1e-9)
        assertNull(d.percent)
    }

    @Test fun oldDaysKeepOnlyTheirLastReading() {
        val times = (0 until 24 * 30).map { now - it * hour }.sorted()
        val gone = Series.toPrune(times, now, lisbon).toSet()
        val kept = times.filter { it !in gone }
        assertEquals(24 * 8 + 1, kept.count { it >= now - 8 * day })
        val old = kept.filter { it < now - 8 * day }
        val days = old.map { java.time.Instant.ofEpochMilli(it).atZone(lisbon).toLocalDate() }
        assertEquals(days.distinct(), days)
        assertEquals(emptyList<Long>(), Series.toPrune(kept, now, lisbon))
    }
}
