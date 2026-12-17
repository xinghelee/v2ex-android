package com.vibe.v2ex.data.mission

import org.jsoup.Jsoup
import java.time.Instant
import java.time.ZoneId

/** `/mission/daily` 页面当前的状态。 */
sealed interface DailyMissionPage {
    /** 还没领：[once] 是领取链接上的一次性令牌，[coins] 是按钮上写的铜币数（读不到为 null）。 */
    data class Claimable(val once: String, val coins: Int?) : DailyMissionPage

    data class Claimed(val streakDays: Int?) : DailyMissionPage

    /** 被重定向去登录 / 两步验证：网页会话已失效。 */
    data object SignedOut : DailyMissionPage

    /** 页面结构认不出来（改版、错误页），不能当成「已领」也不能乱点。 */
    data object Unknown : DailyMissionPage
}

/** 一次签到的最终结果。 */
sealed interface DailyMissionResult {
    val streakDays: Int?

    data class Redeemed(val coins: Int?, override val streakDays: Int?) : DailyMissionResult

    data class AlreadyClaimed(override val streakDays: Int?) : DailyMissionResult
}

/**
 * 签到失败。[transient] = 网络抖动这类下次自然会好的问题，不打扰用户；
 * 其余（会话失效、Cloudflare 拦截、页面认不出）需要用户知道。
 */
class DailyMissionException(message: String, val transient: Boolean) : Exception(message)

object DailyMissionParser {
    private val REDEEM_ONCE = Regex("""/mission/daily/redeem\?once=(\d+)""")
    private val COINS = Regex("""领取\s*(\d+)\s*铜币""")
    private val STREAK = Regex("""已连续登录\s*(\d+)\s*天""")

    fun parse(html: String, finalPath: String): DailyMissionPage {
        if (finalPath == "/signin" || finalPath.startsWith("/2fa")) return DailyMissionPage.SignedOut
        // 领取按钮是 `onclick="location.href = '/mission/daily/redeem?once=…'"`，也兼容做成链接的写法。
        REDEEM_ONCE.find(html)?.let { match ->
            val coins = Jsoup.parse(html)
                .select("input[onclick*=/mission/daily/redeem], a[href*=/mission/daily/redeem]")
                .firstNotNullOfOrNull { el -> COINS.find(el.attr("value").ifBlank { el.text() }) }
                ?.groupValues?.get(1)?.toIntOrNull()
            return DailyMissionPage.Claimable(once = match.groupValues[1], coins = coins)
        }
        val text = Jsoup.parse(html).text()
        val streak = STREAK.find(text)?.groupValues?.get(1)?.toIntOrNull()
        if (text.contains("每日登录奖励已领取") || text.contains("已成功领取每日登录奖励")) {
            return DailyMissionPage.Claimed(streak)
        }
        return DailyMissionPage.Unknown
    }
}

/**
 * 「这一轮签过了没有」的键。V2EX 每日任务的重置时刻没有公开文档，北京时间 0 点和 8 点
 * （UTC 0 点）都有人说，所以把一天按北京时间 8 点切成两段：任何一段里确认过「已领取」
 * 就跳过这一段。重置点无论是哪一个，都不会漏签，代价只是每天最多多看一次页面。
 */
object DailyMissionPeriod {
    private val BEIJING: ZoneId = ZoneId.of("Asia/Shanghai")

    fun keyAt(epochMillis: Long): String {
        val time = Instant.ofEpochMilli(epochMillis).atZone(BEIJING)
        val half = if (time.hour < 8) "a" else "b"
        return "${time.toLocalDate()}-$half"
    }
}
