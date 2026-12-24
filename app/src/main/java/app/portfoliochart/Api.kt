package app.portfoliochart

import android.util.Base64
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Summary(val id: String, val currency: String, val total: Double, val profit: Double)

data class DividendPage(val items: List<Dividend>, val cursor: String?)

/** [message] is short enough for the widget. */
class ApiException(message: String) : Exception(message)

/** The two requests that this app makes. Both only read. */
object Api {
    fun summary(c: Credentials): Summary =
        parsed { parseSummary(get(c, "account/summary", "Key lacks account access")) }

    /** Up to 50 payments. Trading 212 allows 20 of these requests a minute. */
    fun dividends(c: Credentials, cursor: String?): DividendPage {
        val from = if (cursor == null) "" else "&cursor=$cursor"
        return parsed {
            parseDividends(get(c, "history/dividends?limit=50$from", "Key lacks dividends access"))
        }
    }

    private fun get(c: Credentials, path: String, forbidden: String): String {
        val host = if (c.demo) "demo.trading212.com" else "live.trading212.com"
        val connection = URL("https://$host/api/v0/equity/$path")
            .openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            // Never carry the key along to another address.
            connection.instanceFollowRedirects = false
            val pair = (c.key + ":" + c.secret).toByteArray()
            connection.setRequestProperty(
                "Authorization",
                "Basic " + Base64.encodeToString(pair, Base64.NO_WRAP),
            )
            connection.setRequestProperty("Accept", "application/json")
            when (val code = connection.responseCode) {
                200 -> Unit
                401 -> throw ApiException("Key refused")
                403 -> throw ApiException(forbidden)
                429 -> throw ApiException("Too many requests")
                else -> throw ApiException("Trading 212 error $code")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            throw ApiException("No connection")
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> parsed(read: () -> T): T = try {
        read()
    } catch (e: JSONException) {
        throw ApiException("Unexpected reply")
    }

    internal fun parseSummary(body: String): Summary {
        val json = JSONObject(body)
        val investments = json.getJSONObject("investments")
        return Summary(
            id = json.get("id").toString(),
            currency = json.getString("currency"),
            total = json.getDouble("totalValue"),
            profit = investments.getDouble("realizedProfitLoss") +
                investments.getDouble("unrealizedProfitLoss"),
        )
    }

    internal fun parseDividends(body: String): DividendPage {
        val json = JSONObject(body)
        val rows = json.getJSONArray("items")
        val items = mutableListOf<Dividend>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val paidOn = row.text("paidOn")
            val time = paidOn?.let(Dividends::time) ?: continue
            val ticker = row.text("ticker") ?: ""
            val amount = row.getDouble("amount")
            val name = row.optJSONObject("instrument")?.text("name") ?: ticker.substringBefore("_")
            val ref = listOf(row.text("reference"), ticker, paidOn, row.text("type"), amount)
                .joinToString("|")
            items += Dividend(ref, time, name, amount)
        }
        return DividendPage(items, Dividends.cursor(json.text("nextPagePath")))
    }

    private fun JSONObject.text(name: String): String? =
        if (isNull(name)) null else getString(name)
}
