package com.hichamkm.hichamtv

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hichamkm.hichamtv.data.Repository
import com.hichamkm.hichamtv.data.SOURCES
import java.util.concurrent.TimeUnit

class App : Application() {
    val repository by lazy { Repository(this) }

    fun setAutoRefresh(enabled: Boolean) {
        repository.autoRefresh = enabled
        val work = WorkManager.getInstance(this)
        if (!enabled) { work.cancelUniqueWork("refresh"); return }
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        work.enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = (applicationContext as App).repository
        val failed = SOURCES.count { repository.download(it) != null }
        return if (failed == SOURCES.size) Result.retry() else Result.success()
    }
}
