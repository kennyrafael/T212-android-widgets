package app.portfoliochart

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var save: Button
    private lateinit var refresh: Button
    private lateinit var remove: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val store = Store.get(this)
        status = findViewById(R.id.status_text)
        save = findViewById(R.id.save_button)
        refresh = findViewById(R.id.refresh_button)
        remove = findViewById(R.id.remove_button)
        val key = findViewById<EditText>(R.id.key_field)
        val secret = findViewById<EditText>(R.id.secret_field)
        val demo = findViewById<CheckBox>(R.id.demo_box)
        val metric = findViewById<RadioGroup>(R.id.metric_group)

        save.setOnClickListener {
            val entered = Credentials(
                key.text.toString().trim(),
                secret.text.toString().trim(),
                demo.isChecked,
            )
            if (entered.key.isEmpty() || entered.secret.isEmpty()) {
                status.text = getString(R.string.missing_fields)
            } else {
                work {
                    Refresher.connect(applicationContext, entered)
                    runOnUiThread {
                        key.text.clear()
                        secret.text.clear()
                    }
                }
            }
        }

        metric.check(if (store.profitMode) R.id.metric_profit else R.id.metric_value)
        metric.setOnCheckedChangeListener { _, id ->
            store.profitMode = id == R.id.metric_profit
            Refresher.drawAll(this)
            showStatus()
        }

        refresh.setOnClickListener { work { Refresher.run(applicationContext) } }

        remove.setOnClickListener {
            store.credentials = null
            store.problem = null
            store.dividendProblem = null
            RefreshJob.cancel(this)
            Refresher.drawAll(this)
            showStatus()
            status.text = getString(R.string.key_removed)
        }

        findViewById<Button>(R.id.pin_chart_button).setOnClickListener { pin(ChartWidget::class.java) }
        findViewById<Button>(R.id.pin_dividends_button).setOnClickListener { pin(DividendWidget::class.java) }
    }

    private fun pin(widget: Class<*>) {
        val manager = AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported ||
            !manager.requestPinAppWidget(ComponentName(this, widget), null, null)
        ) {
            status.text = getString(R.string.cannot_pin)
        }
    }

    override fun onResume() {
        super.onResume()
        if (Store.get(this).credentials != null) RefreshJob.schedule(this)
        showStatus()
    }

    /** Runs [task] off the main thread with the buttons off, then shows how it went. */
    private fun work(task: () -> Unit) {
        listOf(save, refresh, remove).forEach { it.isEnabled = false }
        status.text = getString(R.string.testing)
        thread {
            val failure = try {
                task()
                null
            } catch (e: Exception) {
                e.message ?: "Something went wrong"
            }
            runOnUiThread {
                save.isEnabled = true
                showStatus()
                if (failure != null) status.text = failure
            }
        }
    }

    private fun showStatus() {
        val store = Store.get(this)
        val hasKey = store.credentials != null
        refresh.isEnabled = hasKey
        remove.isEnabled = hasKey
        val samples = store.samples()
        val last = samples.lastOrNull()
        status.text = when {
            !hasKey -> getString(R.string.no_key)
            last == null -> store.problem ?: getString(R.string.testing)
            else -> {
                val amount = if (store.profitMode) last.profit else last.value
                val problem = store.problem?.let { "\nLast try: $it" } ?: ""
                val dividends = store.dividendProblem?.let { "\nDividends: $it" } ?: ""
                Format.money(amount, store.currency) + " at " + Format.moment(last.t) +
                    "\nTracking since " + Format.day(samples.first().t) + problem + dividends
            }
        }
    }
}
