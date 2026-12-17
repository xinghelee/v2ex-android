package com.vibe.v2ex.data.mission

import android.content.Context
import android.webkit.WebSettings
import com.vibe.v2ex.data.datastore.SecureStore
import com.vibe.v2ex.data.datastore.SettingsDataStore
import com.vibe.v2ex.data.remote.WebSessionService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 自动签到的唯一入口。后台定时任务和「回到前台」都走这里：国产系统常把后台任务压着不跑，
 * 打开 App 时补一次才是真正兜底的那条路。同一时段确认过「已领取」就不再访问网络。
 */
@Singleton
class DailyMissionRunner @Inject constructor(
    private val settings: SettingsDataStore,
    private val secureStore: SecureStore,
    private val webSessionService: WebSessionService,
    private val notifier: DailyMissionNotifier,
    @ApplicationContext private val context: Context,
) {
    enum class Trigger {
        /** 回到前台：有节流，失败后 [FOREGROUND_RETRY_MILLIS] 内不再试。 */
        FOREGROUND,
        BACKGROUND,

        /** 刚打开开关：立即试一次，不节流。 */
        MANUAL,
    }

    enum class Outcome { SKIPPED, DONE, TRANSIENT_FAILURE, FAILURE }

    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 不随页面生命周期取消：签到请求发出去一半被打断，比多等几秒更糟。 */
    fun launch(trigger: Trigger) {
        scope.launch { run(trigger) }
    }

    suspend fun run(trigger: Trigger): Outcome = mutex.withLock {
        val prefs = settings.autoCheckin.first()
        if (!prefs.enabled || !secureStore.isWebSessionActive) return@withLock Outcome.SKIPPED
        val now = System.currentTimeMillis()
        val period = DailyMissionPeriod.keyAt(now)
        if (prefs.donePeriod == period) return@withLock Outcome.SKIPPED
        if (trigger == Trigger.FOREGROUND && now - prefs.lastAttemptAt in 0 until FOREGROUND_RETRY_MILLIS) {
            return@withLock Outcome.SKIPPED
        }

        val stamp = STAMP.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
        webSessionService.claimDailyMission(webViewUserAgent()).fold(
            onSuccess = { result ->
                settings.recordAutoCheckin(
                    attemptAt = now,
                    message = "${successText(result)} · $stamp",
                    donePeriod = period,
                )
                Outcome.DONE
            },
            onFailure = { error ->
                val transient = (error as? DailyMissionException)?.transient ?: true
                val message = error.message ?: "签到失败"
                val notify = !transient && prefs.failureNotifiedPeriod != period
                if (notify) notifier.notifyFailure(message)
                settings.recordAutoCheckin(
                    attemptAt = now,
                    message = "签到失败：$message · $stamp",
                    failureNotifiedPeriod = period.takeIf { notify },
                )
                if (transient) Outcome.TRANSIENT_FAILURE else Outcome.FAILURE
            },
        )
    }

    /** 网页登录用的就是 WebView 默认 UA（见 WebLoginScreen），签到请求要和它保持一致。 */
    private fun webViewUserAgent(): String? =
        runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()

    private fun successText(result: DailyMissionResult): String {
        val head = when (result) {
            is DailyMissionResult.Redeemed -> "已签到" + (result.coins?.let { "，领取 $it 铜币" } ?: "")
            is DailyMissionResult.AlreadyClaimed -> "今日已签到"
        }
        return head + (result.streakDays?.let { "，已连续登录 $it 天" } ?: "")
    }

    private companion object {
        const val FOREGROUND_RETRY_MILLIS = 30L * 60 * 1000
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    }
}
