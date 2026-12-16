package com.springrain.wintergreen.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.springrain.wintergreen.SpringRainApp
import java.util.concurrent.TimeUnit

/**
 * 自主社群排程器：每 30 分鐘喚醒一次（需網路），由 InteractionOrchestrator 依
 * 模式、時段、冷卻時間、每日上限、免打擾時段與模式主動程度決定是否行動。
 */
class AutonomousBehaviorWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SpringRainApp).container
        return runCatching {
            container.orchestrator.runAutonomous(force = false)
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val PERIODIC = "autonomous_behavior"
        private const val ONESHOT = "autonomous_behavior_now"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AutonomousBehaviorWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)

        fun runOnce(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(ONESHOT, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<AutonomousBehaviorWorker>().build())
        }
    }
}
