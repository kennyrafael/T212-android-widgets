package app.portfoliochart

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

object Format {
    fun money(amount: Double, currency: String, decimals: Int = 2): String {
        val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
        runCatching { format.currency = Currency.getInstance(currency) }
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        return format.format(amount)
    }

    fun change(data: ChartData, currency: String): String {
        val sign = if (data.change < 0) "−" else "+"
        val amount = sign + money(abs(data.change), currency)
        val percent = data.percent ?: return amount
        return amount + String.format(Locale.getDefault(), " (%s%.2f%%)", sign, abs(percent))
    }

    fun day(t: Long): String = at(t, "d MMM")

    /** The time today, the date before that. */
    fun moment(t: Long): String {
        val zone = ZoneId.systemDefault()
        val sameDay = Instant.ofEpochMilli(t).atZone(zone).toLocalDate() == LocalDate.now(zone)
        return at(t, if (sameDay) "HH:mm" else "d MMM")
    }

    private fun at(t: Long, pattern: String): String =
        DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
            .format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))
}
