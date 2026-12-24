package app.portfoliochart

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import kotlin.concurrent.thread

object Refresher {
    /** Trading 212 allows one of these requests every 5 seconds. */
    private const val MIN_GAP = 6_000L
    private var lastTry = 0L

    /** 20 dividend requests a minute are allowed. */
    private const val PAGE_GAP = 3_200L

    /** Fetches and saves everything, then redraws. Call it off the main thread. */
    @Synchronized
    fun run(context: Context) {
        val store = Store.get(context)
        val credentials = store.credentials
        if (credentials != null) {
            waitForTurn()
            try {
                store.record(Api.summary(credentials), credentials.demo, System.currentTimeMillis())
            } catch (e: ApiException) {
                store.problem = e.message
            }
            // Without a first reading there is no account to save dividends under.
            if (store.samples().isNotEmpty()) syncDividends(store, credentials)
        }
        drawAll(context)
    }

    /** Checks a new key, and saves it only if Trading 212 accepts it. */
    @Synchronized
    fun connect(context: Context, credentials: Credentials) {
        waitForTurn()
        val summary = Api.summary(credentials)
        val store = Store.get(context)
        store.credentials = credentials
        store.record(summary, credentials.demo, System.currentTimeMillis())
        RefreshJob.schedule(context)
        drawAll(context)
        syncDividends(store, credentials)
        drawAll(context)
    }

    fun drawAll(context: Context) {
        ChartWidget.drawAll(context)
        DividendWidget.drawAll(context)
    }

    /**
     * The first time this reads every page. After that it stops at the first
     * page that brings nothing new, which is usually the first one.
     */
    private fun syncDividends(store: Store, credentials: Credentials) {
        try {
            var cursor: String? = null
            while (true) {
                val page = Api.dividends(credentials, cursor)
                val added = store.addDividends(page.items)
                if (store.dividendsComplete && added == 0) break
                val next = page.cursor
                if (next == null || next == cursor || page.items.isEmpty()) break
                cursor = next
                Thread.sleep(PAGE_GAP)
            }
            store.dividendsComplete = true
            store.dividendProblem = null
        } catch (e: ApiException) {
            store.dividendProblem = e.message
        }
    }

    private fun waitForTurn() {
        val wait = lastTry + MIN_GAP - System.currentTimeMillis()
        if (wait in 1..MIN_GAP) Thread.sleep(wait)
        lastTry = System.currentTimeMillis()
    }
}

class RefreshJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            try {
                Refresher.run(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    // Stopped by the system: the next hourly run picks it up.
    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val HOURLY = 1
        private const val NOW = 2

        private fun builder(context: Context, id: Int) =
            JobInfo.Builder(id, ComponentName(context, RefreshJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

        /** Hourly, and again after a restart. Does nothing if it is already set. */
        fun schedule(context: Context) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (jobs.getPendingJob(HOURLY) != null) return
            jobs.schedule(
                builder(context, HOURLY).setPeriodic(60 * 60 * 1000L).setPersisted(true).build(),
            )
        }

        fun runNow(context: Context) {
            val job = builder(context, NOW)
            if (Build.VERSION.SDK_INT >= 31) job.setExpedited(true)
            context.getSystemService(JobScheduler::class.java).schedule(job.build())
        }

        fun cancel(context: Context) =
            context.getSystemService(JobScheduler::class.java).cancelAll()
    }
}
