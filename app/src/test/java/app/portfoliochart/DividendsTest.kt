package app.portfoliochart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DividendsTest {
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val now = ms("2026-12-24T18:00:00Z")
    private fun ms(text: String) = Instant.parse(text).toEpochMilli()
    private fun paid(on: String, amount: Double) = Dividend(on + amount, ms(on), "X", amount)

    @Test fun sumsByMonthAndLeavesOutOlderOnes() {
        val year = Dividends.year(
            listOf(
                paid("2026-12-01T00:00:00Z", 2.0),
                paid("2026-12-20T09:00:00Z", 3.5),
                paid("2026-01-01T00:00:00Z", 1.0),
                paid("2025-12-31T23:00:00Z", 99.0),
            ),
            now, lisbon,
        )
        assertEquals(12, year.totals.size)
        assertEquals(5.5, year.thisMonth, 1e-9)
        assertEquals(1.0, year.totals.first(), 1e-9)
        assertEquals(6.5, year.total, 1e-9)
    }

    @Test fun readsDates() {
        assertEquals(ms("2026-03-05T10:00:00Z"), Dividends.time("2026-03-05T12:00:00.000+02:00"))
        assertEquals(ms("2026-03-05T00:00:00Z"), Dividends.time("2026-03-05"))
        assertNull(Dividends.time("soon"))
    }

    @Test fun findsTheNextPage() {
        assertEquals("1760346100000", Dividends.cursor("/api/v0/equity/history/dividends?limit=50&cursor=1760346100000"))
        assertEquals("7", Dividends.cursor("cursor=7&limit=50"))
        assertNull(Dividends.cursor(null))
    }
}
