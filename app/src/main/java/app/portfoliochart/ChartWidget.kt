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

class ChartWidget : AppWidgetProvider() {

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

    override fun onDeleted(context: Context, ids: IntArray) =
        ids.forEach { Store.get(context).forgetWidget(it) }

    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        when (intent.action) {
            PERIOD -> {
                val name = intent.getStringExtra("period")
                val period = Period.values().firstOrNull { it.name == name } ?: return
                Store.get(context).setPeriod(id, period)
                draw(context, manager, id)
            }
            REFRESH -> {
                draw(context, manager, id, updating = true)
                RefreshJob.runNow(context)
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val PERIOD = "app.portfoliochart.PERIOD"
        private const val REFRESH = "app.portfoliochart.REFRESH"

        private val CHIPS = mapOf(
            Period.W1 to R.id.p1w,
            Period.M1 to R.id.p1m,
            Period.M3 to R.id.p3m,
            Period.Y1 to R.id.p1y,
        )

        fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ChartWidget::class.java))

        fun drawAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            ids(context).forEach { draw(context, manager, it) }
        }

        private fun draw(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            updating: Boolean = false,
        ) {
            val store = Store.get(context)
            val views = RemoteViews(context.packageName, R.layout.widget_chart)
            val period = store.period(id)
            val samples = store.samples()
            val data = Series.build(samples, period, store.profitMode, System.currentTimeMillis())
            val hasKey = store.credentials != null

            views.setOnClickPendingIntent(android.R.id.background, openApp(context))
            views.setOnClickPendingIntent(R.id.refresh, tap(context, id, REFRESH, null))
            views.setViewVisibility(R.id.refresh, if (hasKey) View.VISIBLE else View.INVISIBLE)
            for ((p, chip) in CHIPS) {
                views.setInt(
                    chip,
                    "setBackgroundResource",
                    if (p == period) R.drawable.chip_on else R.drawable.chip_off,
                )
                views.setOnClickPendingIntent(chip, tap(context, id, PERIOD, p))
            }

            if (data == null) {
                showChange(views, R.id.change_flat, store.problem ?: context.getString(R.string.open_setup))
                views.setTextViewText(R.id.value, context.getString(R.string.app_name))
                views.setViewVisibility(R.id.chart, View.INVISIBLE)
                views.setViewVisibility(R.id.scale, View.INVISIBLE)
                views.setViewVisibility(R.id.periods, View.INVISIBLE)
                manager.updateAppWidget(id, views)
                return
            }

            val latest = data.points.last()
            val change = Format.change(data, store.currency)
            views.setTextViewText(R.id.value, Format.money(latest.y, store.currency))
            when {
                data.points.size < 2 ->
                    showChange(views, R.id.change_flat, "Tracking since " + Format.day(latest.t))
                else -> {
                    val row = when {
                        data.change > 0 -> R.id.change_up
                        data.change < 0 -> R.id.change_down
                        else -> R.id.change_flat
                    }
                    // Less history than the period asks for: name the real start.
                    val since = data.since?.let { " since " + Format.day(it) } ?: ""
                    showChange(views, row, change + since)
                }
            }
            views.setTextViewText(
                R.id.status,
                when {
                    updating -> context.getString(R.string.updating)
                    !hasKey -> "No key"
                    store.problem != null -> store.problem
                    else -> Format.moment(samples.last().t)
                },
            )

            val sameScale = data.high == data.low
            views.setTextViewText(R.id.high, Format.money(data.high, store.currency, 0))
            views.setTextViewText(R.id.low, if (sameScale) "" else Format.money(data.low, store.currency, 0))

            // Launchers report the portrait size as min width by max height.
            val density = context.resources.displayMetrics.density
            val options = manager.getAppWidgetOptions(id)
            val widgetWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 320
            val widgetHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 180
            val width = ((widgetWidth - 88).coerceIn(80, 700) * density).toInt()
            val height = ((widgetHeight - 112).coerceIn(24, 400) * density).toInt()
            val scale = minOf(1f, 1200f / width, 700f / height)
            views.setImageViewBitmap(
                R.id.chart,
                ChartBitmap.draw(data, (width * scale).toInt(), (height * scale).toInt(), density * scale),
            )
            views.setContentDescription(
                R.id.chart,
                "Chart, " + change + ", from " + Format.day(data.points.first().t) + " to " + Format.day(latest.t),
            )
            views.setViewVisibility(R.id.chart, View.VISIBLE)
            views.setViewVisibility(R.id.scale, View.VISIBLE)
            views.setViewVisibility(R.id.periods, View.VISIBLE)
            manager.updateAppWidget(id, views)
        }

        /** One view for each color, so that light and dark mode both stay right. */
        private fun showChange(views: RemoteViews, shown: Int, text: String) {
            for (row in listOf(R.id.change_up, R.id.change_down, R.id.change_flat)) {
                views.setViewVisibility(row, if (row == shown) View.VISIBLE else View.GONE)
            }
            views.setTextViewText(shown, text)
        }

        fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun tap(context: Context, id: Int, action: String, period: Period?): PendingIntent {
            val intent = Intent(context, ChartWidget::class.java)
                .setAction(action)
                // The address makes each widget's and each chip's intent its own.
                .setData(Uri.parse("widget://$id/$action/${period?.name}"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra("period", period?.name)
            return PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
