package app.portfoliochart

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** 12 months of dividends as bars, and the latest payments under them. */
class DividendWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { draw(context, manager, it) }
        if (Store.get(context).credentials != null) RefreshJob.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) = draw(context, manager, id)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != REFRESH) return super.onReceive(context, intent)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        draw(context, AppWidgetManager.getInstance(context), id, updating = true)
        RefreshJob.runNow(context)
    }

    private class Row(val row: Int, val name: Int, val date: Int, val paid: Int)

    companion object {
        private const val REFRESH = "app.portfoliochart.REFRESH_DIVIDENDS"

        private val MONTHS = listOf(
            R.id.m0, R.id.m1, R.id.m2, R.id.m3, R.id.m4, R.id.m5,
            R.id.m6, R.id.m7, R.id.m8, R.id.m9, R.id.m10, R.id.m11,
        )
        private val ROWS = listOf(
            Row(R.id.row0, R.id.name0, R.id.date0, R.id.paid0),
            Row(R.id.row1, R.id.name1, R.id.date1, R.id.paid1),
            Row(R.id.row2, R.id.name2, R.id.date2, R.id.paid2),
            Row(R.id.row3, R.id.name3, R.id.date3, R.id.paid3),
        )

        fun drawAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, DividendWidget::class.java))
                .forEach { draw(context, manager, it) }
        }

        private fun draw(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            updating: Boolean = false,
        ) {
            val store = Store.get(context)
            val hasKey = store.credentials != null
            val views = RemoteViews(context.packageName, R.layout.widget_dividends)
            views.setOnClickPendingIntent(android.R.id.background, ChartWidget.openApp(context))
            views.setOnClickPendingIntent(R.id.refresh, refresh(context, id))
            views.setViewVisibility(R.id.refresh, if (hasKey) View.VISIBLE else View.INVISIBLE)

            val all = store.dividends()
            if (all.isEmpty() && !store.dividendsComplete) {
                views.setTextViewText(R.id.value, context.getString(R.string.dividends_name))
                views.setTextViewText(
                    R.id.summary,
                    when {
                        !hasKey -> context.getString(R.string.open_setup)
                        else -> store.dividendProblem ?: store.problem
                            ?: context.getString(R.string.dividends_loading)
                    },
                )
                views.setViewVisibility(R.id.bars, View.INVISIBLE)
                views.setViewVisibility(R.id.months, View.INVISIBLE)
                manager.updateAppWidget(id, views)
                return
            }

            val year = Dividends.year(all, System.currentTimeMillis(), ZoneId.systemDefault())
            val summary = if (year.totals.all { it == 0.0 }) {
                context.getString(R.string.dividends_none)
            } else {
                "last 12 months, " + Format.money(year.thisMonth, store.currency) + " this month"
            }
            views.setTextViewText(R.id.value, Format.money(year.total, store.currency))
            views.setTextViewText(R.id.summary, summary)
            views.setTextViewText(
                R.id.status,
                when {
                    updating -> context.getString(R.string.updating)
                    !hasKey -> "No key"
                    else -> store.dividendProblem
                        ?: if (store.dividendsComplete) "" else context.getString(R.string.updating)
                },
            )

            val density = context.resources.displayMetrics.density
            val options = manager.getAppWidgetOptions(id)
            val widgetWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 320
            val widgetHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 180

            // The bars keep 60 dp; what is left over goes to the latest payments.
            val room = ((widgetHeight - 94 - 60) / 24).coerceIn(0, ROWS.size)
            val shown = minOf(room, all.size)
            ROWS.forEachIndexed { i, row ->
                views.setViewVisibility(row.row, if (i < shown) View.VISIBLE else View.GONE)
                if (i < shown) {
                    views.setTextViewText(row.name, all[i].name)
                    views.setTextViewText(row.date, Format.day(all[i].paidOn))
                    views.setTextViewText(row.paid, Format.money(all[i].amount, store.currency))
                }
            }

            val width = ((widgetWidth - 32).coerceIn(80, 700) * density).toInt()
            val height = ((widgetHeight - 94 - 24 * shown).coerceIn(24, 400) * density).toInt()
            val scale = minOf(1f, 1200f / width, 700f / height)
            views.setImageViewBitmap(
                R.id.bars,
                ChartBitmap.bars(year.totals, (width * scale).toInt(), (height * scale).toInt(), density * scale),
            )
            views.setContentDescription(
                R.id.bars,
                year.months.zip(year.totals).filter { it.second != 0.0 }.joinToString {
                    it.first.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " +
                        Format.money(it.second, store.currency)
                }.ifEmpty { context.getString(R.string.dividends_none) },
            )
            MONTHS.forEachIndexed { i, view ->
                val letter = year.months[i].month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                views.setTextViewText(view, letter.take(1).uppercase())
            }
            views.setViewVisibility(R.id.bars, View.VISIBLE)
            views.setViewVisibility(R.id.months, View.VISIBLE)
            manager.updateAppWidget(id, views)
        }

        private fun refresh(context: Context, id: Int): PendingIntent {
            val intent = Intent(context, DividendWidget::class.java)
                .setAction(REFRESH)
                .setData(Uri.parse("widget://$id/$REFRESH"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            return PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
