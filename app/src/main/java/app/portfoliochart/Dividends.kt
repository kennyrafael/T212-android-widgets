package app.portfoliochart

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/** One payment, in the account's currency. [ref] tells payments apart. */
data class Dividend(val ref: String, val paidOn: Long, val name: String, val amount: Double)

/** 12 months, oldest first; the last one is the current month. */
data class DividendYear(val months: List<YearMonth>, val totals: List<Double>) {
    val total: Double get() = totals.sum()
    val thisMonth: Double get() = totals.last()
}

object Dividends {
    fun year(all: List<Dividend>, now: Long, zone: ZoneId): DividendYear {
        fun month(t: Long) = YearMonth.from(Instant.ofEpochMilli(t).atZone(zone))
        val current = month(now)
        val months = (11L downTo 0L).map { current.minusMonths(it) }
        val sums = all.groupBy { month(it.paidOn) }.mapValues { (_, paid) -> paid.sumOf { it.amount } }
        return DividendYear(months, months.map { sums[it] ?: 0.0 })
    }

    /** Null if the text is no date. */
    fun time(text: String): Long? =
        runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDate.parse(text.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()

    /** The next page's cursor, or null on the last page. */
    fun cursor(nextPagePath: String?): String? =
        nextPagePath?.let { Regex("(?:^|[?&])cursor=([^&]+)").find(it)?.groupValues?.get(1) }
}
