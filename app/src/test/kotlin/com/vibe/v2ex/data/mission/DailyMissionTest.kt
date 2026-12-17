package com.vibe.v2ex.data.mission

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneId

class DailyMissionTest {

    @Test
    fun claimableButtonYieldsOnceAndCoins() {
        val html = """
            <div class="box"><div class="cell">
              <input type="button" class="super normal button" value="领取 X 铜币"
                onclick="location.href = '/mission/daily/redeem?once=73541';" />
            </div><div class="cell">已连续登录 12 天</div></div>
        """.trimIndent().replace("X", "23")
        assertEquals(
            DailyMissionPage.Claimable(once = "73541", coins = 23),
            DailyMissionParser.parse(html, "/mission/daily"),
        )
    }

    @Test
    fun claimableLinkWithoutCoins() {
        val html = """<a href="/mission/daily/redeem?once=1024">领取</a>"""
        assertEquals(
            DailyMissionPage.Claimable(once = "1024", coins = null),
            DailyMissionParser.parse(html, "/mission/daily"),
        )
    }

    @Test
    fun claimedPageWithStreak() {
        val html = """
            <div class="cell"><span class="gray"><li class="fa fa-ok-sign"></li>&nbsp;每日登录奖励已领取</span></div>
            <div class="cell">已连续登录 108 天</div>
        """.trimIndent()
        assertEquals(DailyMissionPage.Claimed(streakDays = 108), DailyMissionParser.parse(html, "/mission/daily"))
    }

    @Test
    fun justRedeemedMessageCountsAsClaimed() {
        val html = """<div class="message">已成功领取每日登录奖励</div>"""
        assertEquals(DailyMissionPage.Claimed(streakDays = null), DailyMissionParser.parse(html, "/mission/daily"))
    }

    @Test
    fun signinRedirectIsSignedOut() {
        assertEquals(DailyMissionPage.SignedOut, DailyMissionParser.parse("<form></form>", "/signin"))
        assertEquals(DailyMissionPage.SignedOut, DailyMissionParser.parse("", "/2fa"))
    }

    @Test
    fun unrelatedPageIsUnknown() {
        assertEquals(DailyMissionPage.Unknown, DailyMissionParser.parse("<h1>502 Bad Gateway</h1>", "/mission/daily"))
    }

    @Test
    fun periodSplitsBeijingDayAtEight() {
        fun key(y: Int, mo: Int, d: Int, h: Int, mi: Int, zone: String = "Asia/Shanghai") =
            DailyMissionPeriod.keyAt(ZonedDateTime.of(y, mo, d, h, mi, 0, 0, ZoneId.of(zone)).toInstant().toEpochMilli())

        assertEquals("2026-12-17-a", key(2026, 12, 17, 0, 0))
        assertEquals("2026-12-17-a", key(2026, 12, 17, 7, 59))
        assertEquals("2026-12-17-b", key(2026, 12, 17, 8, 0))
        assertEquals("2026-12-17-b", key(2026, 12, 17, 23, 59))
        // 设备时区不影响：UTC 16:00 = 北京次日 0 点。
        assertEquals("2026-12-18-a", key(2026, 12, 17, 16, 0, zone = "UTC"))
    }
}
