package app.portfoliochart

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.ZoneId

data class Credentials(val key: String, val secret: String, val demo: Boolean)

/** Settings, the encrypted key, and the saved readings. */
class Store private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val db = History(context)

    /** Null when no key is saved, or when the phone can no longer decrypt it. */
    var credentials: Credentials?
        get() {
            val sealed = prefs.getString("credentials", null) ?: return null
            val parts = runCatching { Vault.decrypt(sealed) }.getOrNull()?.split("\n") ?: return null
            if (parts.size != 2) return null
            return Credentials(parts[0], parts[1], prefs.getBoolean("demo", false))
        }
        set(c) {
            val edit = prefs.edit()
            if (c == null) {
                edit.remove("credentials")
            } else {
                edit.putString("credentials", Vault.encrypt(c.key + "\n" + c.secret))
                edit.putBoolean("demo", c.demo)
            }
            edit.apply()
        }

    var profitMode: Boolean
        get() = prefs.getBoolean("profit", false)
        set(on) = prefs.edit().putBoolean("profit", on).apply()

    /** The last refresh problem in words, or null if it went well. */
    var problem: String?
        get() = prefs.getString("problem", null)
        set(text) = prefs.edit().putString("problem", text).apply()

    /** The same for dividends, which need their own permission on the key. */
    var dividendProblem: String?
        get() = prefs.getString("dividend_problem", null)
        set(text) = prefs.edit().putString("dividend_problem", text).apply()

    /** True once this account's whole dividend history has been read. */
    var dividendsComplete: Boolean
        get() = prefs.getBoolean("dividends_$account", false)
        set(done) = prefs.edit().putBoolean("dividends_$account", done).apply()

    val currency: String get() = prefs.getString("currency", null) ?: "EUR"

    private val account: String get() = prefs.getString("account", null) ?: ""

    fun period(widgetId: Int): Period {
        val name = prefs.getString("period_$widgetId", null)
        return Period.values().firstOrNull { it.name == name } ?: Period.M1
    }

    fun setPeriod(widgetId: Int, period: Period) =
        prefs.edit().putString("period_$widgetId", period.name).apply()

    fun forgetWidget(widgetId: Int) = prefs.edit().remove("period_$widgetId").apply()

    /** Each account keeps its own history, so practice and live never mix. */
    fun record(summary: Summary, demo: Boolean, now: Long) {
        val name = (if (demo) "demo-" else "live-") + summary.id
        prefs.edit()
            .putString("account", name)
            .putString("currency", summary.currency)
            .remove("problem")
            .apply()
        val row = ContentValues()
        row.put("account", name)
        row.put("t", now)
        row.put("value", summary.total)
        row.put("profit", summary.profit)
        val write = db.writableDatabase
        write.insertWithOnConflict("sample", null, row, SQLiteDatabase.CONFLICT_REPLACE)
        for (t in Series.toPrune(samples().map { it.t }, now, ZoneId.systemDefault())) {
            write.delete("sample", "account = ? AND t = ?", arrayOf(name, t.toString()))
        }
    }

    fun samples(): List<Sample> {
        val out = mutableListOf<Sample>()
        db.readableDatabase.rawQuery(
            "SELECT t, value, profit FROM sample WHERE account = ? ORDER BY t",
            arrayOf(account),
        ).use { c ->
            while (c.moveToNext()) out += Sample(c.getLong(0), c.getDouble(1), c.getDouble(2))
        }
        return out
    }

    /** Saves the payments, and returns how many of them were new. */
    fun addDividends(items: List<Dividend>): Int {
        val write = db.writableDatabase
        var added = 0
        for (d in items) {
            val row = ContentValues()
            row.put("account", account)
            row.put("ref", d.ref)
            row.put("t", d.paidOn)
            row.put("name", d.name)
            row.put("amount", d.amount)
            val id = write.insertWithOnConflict("dividend", null, row, SQLiteDatabase.CONFLICT_IGNORE)
            if (id != -1L) added++
        }
        return added
    }

    /** Newest first. */
    fun dividends(): List<Dividend> {
        val out = mutableListOf<Dividend>()
        db.readableDatabase.rawQuery(
            "SELECT ref, t, name, amount FROM dividend WHERE account = ? ORDER BY t DESC",
            arrayOf(account),
        ).use { c ->
            while (c.moveToNext()) {
                out += Dividend(c.getString(0), c.getLong(1), c.getString(2), c.getDouble(3))
            }
        }
        return out
    }

    private class History(context: Context) : SQLiteOpenHelper(context, "history.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE sample (account TEXT NOT NULL, t INTEGER NOT NULL, " +
                    "value REAL NOT NULL, profit REAL NOT NULL, PRIMARY KEY (account, t))",
            )
            db.execSQL(
                "CREATE TABLE dividend (account TEXT NOT NULL, ref TEXT NOT NULL, " +
                    "t INTEGER NOT NULL, name TEXT NOT NULL, amount REAL NOT NULL, " +
                    "PRIMARY KEY (account, ref))",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    companion object {
        @Volatile private var instance: Store? = null

        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
