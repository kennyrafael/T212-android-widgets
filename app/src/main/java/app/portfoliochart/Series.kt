package app.portfoliochart

import java.time.Instant
import java.time.ZoneId

/** One saved reading. Times are ms since 1970. */
data class Sample(val t: Long, val value: Double, val profit: Double)

data class Point(val t: Long, val y: Double)

enum class Period(val days: Int) { W1(7), M1(30), M3(91), Y1(365) }

/**
 * What the widget draws. [since] is set when there is less history than the
 * period asks for, so the widget can say so instead of implying a full period.
 */
data class ChartData(
    val points: List<Point>,
    val change: Double,
    val percent: Double?,
    val low: Double,
    val high: Double,
    val since: Long?,
)

object Series {
    private const val DAY = 86_400_000L

    /** Readings newer than this are all kept, so 1W has detail within the day. */
    private const val FULL_DETAIL_DAYS = 8

    /** [samples] in time order. Null when there is nothing to show. */
    fun build(samples: List<Sample>, period: Period, profit: Boolean, now: Long): ChartData? {
        if (samples.isEmpty()) return null
        val start = now - period.days * DAY
        fun y(s: Sample) = if (profit) s.profit else s.value

        val before = samples.lastOrNull { it.t <= start }
        val points = mutableListOf<Point>()
        // The last value known when the period began is its starting value.
        if (before != null) points += Point(start, y(before))
        samples.filter { it.t > start }.mapTo(points) { Point(it.t, y(it)) }

        val first = points.first().y
        val change = points.last().y - first
        return ChartData(
            points = points,
            change = change,
            // A percentage of a profit means little, and it breaks around zero.
            percent = if (!profit && first > 0) change / first * 100 else null,
            low = points.minOf { it.y },
            high = points.maxOf { it.y },
            since = if (before == null) points.first().t else null,
        )
    }

    /** Times to delete: beyond the detail window, only each day's last reading stays. */
    fun toPrune(times: List<Long>, now: Long, zone: ZoneId): List<Long> {
        val cutoff = now - FULL_DETAIL_DAYS * DAY
        return times.filter { it < cutoff }
            .groupBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            .values
            .flatMap { day -> day.sorted().dropLast(1) }
    }
}
