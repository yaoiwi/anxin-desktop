package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.11.1 纯逻辑单测：扫码 scheme 修复 / 陌生来电提醒 / 一键体检 */
class ElderV111LogicTest {
    private val family = listOf(
        FamilyContact(id = "f1", name = "大女儿", phone = "13800138000", wechatName = "女儿"),
    )
    private val dayMs = 24 * 60 * 60 * 1000L

    @Test
    fun `支付宝收款码不再指向付款码`() {
        val scan = ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_SCAN)!!
        assertTrue(scan.contains("10000007"))
        val receive = ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_RECEIVE_QR)!!
        assertTrue(receive.contains("20000123"))
        assertFalse(receive.contains("20000056"))
        // 微信收款码没有可靠 scheme，仍然走无障碍
        assertEquals(null, ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_RECEIVE_QR))
    }

    @Test
    fun `陌生来电提醒_家人优先与开关与隐藏号码`() {
        assertTrue(ElderCallerAnnouncer.shouldWarnStranger("01088886666", family, warnStranger = true))
        assertFalse(ElderCallerAnnouncer.shouldWarnStranger("13800138000", family, warnStranger = true))
        assertFalse(ElderCallerAnnouncer.shouldWarnStranger("01088886666", family, warnStranger = false))
        // 隐藏号码 / 无效号码不播
        assertEquals("", ElderCallerAnnouncer.strangerAnnouncement(null))
        assertEquals("", ElderCallerAnnouncer.strangerAnnouncement(""))
        assertEquals("", ElderCallerAnnouncer.strangerAnnouncement("110"))
        assertEquals(ElderCallerAnnouncer.STRANGER_TEXT, ElderCallerAnnouncer.strangerAnnouncement("010-8888-6666"))

        // 家人命中：开家人播报就报姓名，否则即使开陌生提醒也不误报
        assertEquals("大女儿来电话了，快接电话", ElderCallerAnnouncer.announcementFor("13800138000", family, true, true))
        assertEquals("", ElderCallerAnnouncer.announcementFor("13800138000", family, false, true))
        // 陌生号码：受 warnStranger 控制
        assertEquals(ElderCallerAnnouncer.STRANGER_TEXT, ElderCallerAnnouncer.announcementFor("01088886666", family, true, true))
        assertEquals("", ElderCallerAnnouncer.announcementFor("01088886666", family, true, false))
        // 无号码不播
        assertEquals("", ElderCallerAnnouncer.announcementFor(null, family, true, true))
    }

    private fun healthyInput(now: Long = 1_800_000_000_000L) = ElderHealthCheck.Input(
        permissionGranted = 6,
        permissionTotal = 6,
        keepAlive = ElderKeepAlive.Status(
            isDefaultHome = true,
            batteryIgnored = true,
            backgroundRestricted = false,
            notificationsOn = true,
        ),
        accessibilityOn = true,
        wechatInstalled = true,
        wechatVersion = "8.0.50",
        lastBackupAtMs = now - dayMs,
        hasBackupData = true,
        pinEnabled = true,
        wizardDone = true,
        nowMs = now,
    )

    @Test
    fun `一键体检_全部就绪`() {
        val report = ElderHealthCheck.build(healthyInput())
        assertTrue(report.allOk)
        assertEquals(7, report.total)
        assertEquals(7, report.done)
        assertTrue(report.headline.contains("体检通过"))
        assertEquals(
            listOf("permissions", "keepalive", "accessibility", "wechat", "backup", "pin", "wizard"),
            report.items.map { it.key },
        )
        assertTrue(report.items.all { it.actionLabel.isEmpty() })
    }

    @Test
    fun `一键体检_各项未就绪与按钮文案`() {
        val now = 1_800_000_000_000L
        val report = ElderHealthCheck.build(
            ElderHealthCheck.Input(
                permissionGranted = 2,
                permissionTotal = 6,
                keepAlive = ElderKeepAlive.Status(
                    isDefaultHome = false,
                    batteryIgnored = false,
                    backgroundRestricted = true,
                    notificationsOn = false,
                ),
                accessibilityOn = false,
                wechatInstalled = false,
                wechatVersion = "",
                lastBackupAtMs = 0L,
                hasBackupData = true,
                pinEnabled = false,
                wizardDone = false,
                nowMs = now,
            )
        )
        assertFalse(report.allOk)
        assertEquals(7, report.pending.size)
        val map = report.items.associateBy { it.key }
        assertTrue(map.getValue("permissions").detail.contains("2/6"))
        assertTrue(map.getValue("keepalive").detail.contains("待完成"))
        assertTrue(map.getValue("wechat").detail.contains("未安装"))
        assertTrue(map.getValue("backup").detail.contains("还没有导出"))
        assertEquals("去允许", map.getValue("permissions").actionLabel)
        assertEquals("去检查", map.getValue("keepalive").actionLabel)
        assertEquals("去开启", map.getValue("accessibility").actionLabel)
        assertEquals("去导出", map.getValue("backup").actionLabel)
        assertEquals("去设置", map.getValue("pin").actionLabel)
        assertEquals("去向导", map.getValue("wizard").actionLabel)
        assertTrue(report.headline.contains("7 项"))
    }

    @Test
    fun `一键体检_备份边界_无数据不提醒_超七天提醒`() {
        val now = 1_800_000_000_000L
        val base = healthyInput(now)
        // 无数据且从未备份：不算问题
        val noData = ElderHealthCheck.build(base.copy(lastBackupAtMs = 0L, hasBackupData = false))
        assertTrue(noData.items.first { it.key == "backup" }.ok)
        // 6 天前：OK；7 天整：提醒
        val sixDays = ElderHealthCheck.build(base.copy(lastBackupAtMs = now - 6 * dayMs))
        assertTrue(sixDays.items.first { it.key == "backup" }.ok)
        val sevenDays = ElderHealthCheck.build(base.copy(lastBackupAtMs = now - 7 * dayMs))
        assertFalse(sevenDays.items.first { it.key == "backup" }.ok)
        assertTrue(sevenDays.items.first { it.key == "backup" }.detail.contains("7 天"))
    }
}
