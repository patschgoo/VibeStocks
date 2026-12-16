package com.vibestocks.app.widget

import com.vibestocks.core.tx
import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vibestocks.app.data.Repository
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Keeps the widgets fresh with as little work as possible: once a day, early in the morning (after the
 * nightly list is published around 05:00 in Europe), it downloads that list if the app hasn't already
 * and rebuilds the widgets' file. Nothing runs while no widget is placed.
 */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!WidgetStore.anyPlaced(ctx)) {
            WidgetWork.cancelDaily(ctx)
            return Result.success()
        }
        if (inputData.getBoolean(KEY_DOWNLOAD, false)) {
            // The app downloads the list itself when it is older than 6 hours; do the same.
            runCatching { Repository(ctx).downloadRanking() }.onFailure { Log.w(tx("VibeStocks"), "widgets: list download failed", it) }
        }
        return runCatching { WidgetStore.rebuild(ctx) }
            .fold({ Result.success() }, { e -> Log.w(tx("VibeStocks"), "widgets: rebuild failed", e); Result.retry() })
    }

    companion object {
        const val KEY_DOWNLOAD = "download"
    }
}

object WidgetWork {
    private const val DAILY = "widgets-daily"
    private const val NOW = "widgets-now"
    /** Local time of the daily refresh. */
    private val AT: LocalTime = LocalTime.of(6, 30)

    /** Starts the daily refresh if it isn't scheduled yet (called when a widget is placed and when the app opens). */
    fun ensureDaily(context: Context) {
        if (!WidgetStore.anyPlaced(context)) return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(AT)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val req = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(24, TimeUnit.HOURS, 2, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_DOWNLOAD to true))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancelDaily(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY)
    }

    /**
     * Rebuilds the widgets soon from what is saved, without a download: after the app got a new list,
     * the watchlist changed, or a widget was placed or set up. Does nothing while no widget is placed.
     */
    fun rebuildSoon(context: Context, force: Boolean = false) {
        if (!force && !WidgetStore.anyPlaced(context)) return
        val req = OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
    }
}
