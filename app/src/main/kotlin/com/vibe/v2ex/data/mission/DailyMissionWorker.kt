package com.vibe.v2ex.data.mission

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vibe.v2ex.data.datastore.SettingsDataStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class DailyMissionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runner: DailyMissionRunner,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        when (runner.run(DailyMissionRunner.Trigger.BACKGROUND)) {
            DailyMissionRunner.Outcome.TRANSIENT_FAILURE ->
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            else -> Result.success()
        }

    private companion object {
        const val MAX_RETRIES = 3
    }
}

/**
 * 开关打开就排一个周期任务。周期取 3 小时：已签过的时段 Runner 直接跳过、不碰网络，
 * 跑得勤一点只是让「新一天开始后多久签上」更短。
 */
@Singleton
class DailyMissionScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsDataStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start() {
        settings.autoCheckin
            .map { it.enabled }
            .distinctUntilChanged()
            .onEach(::apply)
            .catch { Log.w(TAG, "auto check-in settings stream failed", it) }
            .launchIn(scope)
    }

    private fun apply(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<DailyMissionWorker>(3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()
        // KEEP：冷启动不重新入队，免得每次打开 App 都把下次执行往后推。
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val TAG = "V2exCheckin"
        const val PERIODIC_WORK = "daily-mission"
    }
}
