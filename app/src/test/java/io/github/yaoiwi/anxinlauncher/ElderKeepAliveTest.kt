package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.10.0：保活（默认桌面 / 电池优化 / 自启动 / 后台限制 / 通知）纯逻辑单测 */
class ElderKeepAliveTest {

    @Test
    fun `品牌归类覆盖常见国产厂商并兜底其他`() {
        assertEquals(ElderKeepAlive.Vendor.XIAOMI, ElderKeepAlive.vendorOf("Xiaomi"))
        assertEquals(ElderKeepAlive.Vendor.XIAOMI, ElderKeepAlive.vendorOf("Redmi"))
        assertEquals(ElderKeepAlive.Vendor.XIAOMI, ElderKeepAlive.vendorOf("POCO"))
        assertEquals(ElderKeepAlive.Vendor.HUAWEI, ElderKeepAlive.vendorOf("HUAWEI"))
        assertEquals(ElderKeepAlive.Vendor.HUAWEI, ElderKeepAlive.vendorOf("HONOR"))
        assertEquals(ElderKeepAlive.Vendor.OPPO, ElderKeepAlive.vendorOf("OPPO"))
        assertEquals(ElderKeepAlive.Vendor.OPPO, ElderKeepAlive.vendorOf("OnePlus"))
        assertEquals(ElderKeepAlive.Vendor.OPPO, ElderKeepAlive.vendorOf("realme"))
        assertEquals(ElderKeepAlive.Vendor.VIVO, ElderKeepAlive.vendorOf("vivo"))
        assertEquals(ElderKeepAlive.Vendor.VIVO, ElderKeepAlive.vendorOf("iQOO"))
        assertEquals(ElderKeepAlive.Vendor.MEIZU, ElderKeepAlive.vendorOf("Meizu"))
        assertEquals(ElderKeepAlive.Vendor.SAMSUNG, ElderKeepAlive.vendorOf("samsung"))
        assertEquals(ElderKeepAlive.Vendor.OTHER, ElderKeepAlive.vendorOf("Google"))
        assertEquals(ElderKeepAlive.Vendor.OTHER, ElderKeepAlive.vendorOf(null))
    }

    @Test
    fun `各品牌自启动候选页面存在且格式合法`() {
        val expected = mapOf(
            ElderKeepAlive.Vendor.XIAOMI to "com.miui.securitycenter",
            ElderKeepAlive.Vendor.HUAWEI to "com.huawei.systemmanager",
            ElderKeepAlive.Vendor.OPPO to "com.coloros.safecenter",
            ElderKeepAlive.Vendor.VIVO to "com.iqoo.secure",
            ElderKeepAlive.Vendor.MEIZU to "com.meizu.safe",
            ElderKeepAlive.Vendor.SAMSUNG to "com.samsung.android.lool",
        )
        expected.forEach { (vendor, pkg) ->
            val list = ElderKeepAlive.autoStartCandidates(vendor)
            assertTrue("$vendor 应有候选页面", list.isNotEmpty())
            assertTrue("$vendor 候选应包含 $pkg", list.any { it.startsWith("$pkg/") })
            list.forEach { comp ->
                val parts = comp.split("/")
                assertEquals("组件格式应为 包名/类名：$comp", 2, parts.size)
                assertTrue(parts[0].startsWith("com."))
                assertTrue(parts[1].isNotBlank())
            }
        }
        assertTrue(ElderKeepAlive.autoStartCandidates(ElderKeepAlive.Vendor.OTHER).isEmpty())
    }

    @Test
    fun `品牌名称与自启动提示都面向用户可读`() {
        ElderKeepAlive.Vendor.values().forEach { vendor ->
            assertTrue(ElderKeepAlive.vendorName(vendor).isNotBlank())
            val hint = ElderKeepAlive.autoStartHint(vendor)
            assertTrue(hint.isNotBlank())
            assertTrue("提示应提到安心桌面：$hint", hint.contains("安心桌面"))
        }
    }

    @Test
    fun `保活清单反映各项状态并标记可选手动项`() {
        val ready = ElderKeepAlive.Status(
            isDefaultHome = true,
            batteryIgnored = true,
            backgroundRestricted = false,
            notificationsOn = true,
        )
        val items = ElderKeepAlive.checklist(ready)
        assertEquals(6, items.size)
        assertEquals(items.size, items.map { it.key }.toSet().size)
        val byKey = items.associateBy { it.key }
        assertTrue(byKey.getValue("home").done)
        assertTrue(byKey.getValue("battery").done)
        assertTrue(byKey.getValue("background").done)
        assertTrue(byKey.getValue("notifications").done)
        assertFalse(byKey.getValue("autostart").done)
        assertTrue(byKey.getValue("autostart").optional)
        assertFalse(byKey.getValue("recent").done)
        assertTrue(byKey.getValue("recent").optional)
        assertTrue(ElderKeepAlive.allReady(ready))

        val missing = ElderKeepAlive.Status(
            isDefaultHome = false,
            batteryIgnored = false,
            backgroundRestricted = true,
            notificationsOn = false,
        )
        val missingItems = ElderKeepAlive.checklist(missing).associateBy { it.key }
        assertFalse(missingItems.getValue("home").done)
        assertFalse(missingItems.getValue("battery").done)
        assertFalse(missingItems.getValue("background").done)
        assertFalse(missingItems.getValue("notifications").done)
        assertFalse(ElderKeepAlive.allReady(missing))
    }

    @Test
    fun `保活摘要列出待完成项且就绪后不再催办`() {
        val missing = ElderKeepAlive.Status(false, false, true, false)
        val text = ElderKeepAlive.summary(missing)
        assertTrue(text.contains("未设默认桌面"))
        assertTrue(text.contains("未忽略电池优化"))
        assertTrue(text.contains("被系统限制后台"))
        assertTrue(text.contains("未开通知"))

        val ready = ElderKeepAlive.Status(true, true, false, true)
        val okText = ElderKeepAlive.summary(ready)
        assertFalse(okText.contains("待完成"))
        assertTrue(okText.contains("就绪"))
    }

    @Test
    fun `首次提醒只在未完成向导且未提示过时出现`() {
        assertTrue(ElderKeepAlive.shouldPromptFirstRun(wizardDone = false, promptShown = false))
        assertFalse(ElderKeepAlive.shouldPromptFirstRun(wizardDone = false, promptShown = true))
        assertFalse(ElderKeepAlive.shouldPromptFirstRun(wizardDone = true, promptShown = false))
        assertFalse(ElderKeepAlive.shouldPromptFirstRun(wizardDone = true, promptShown = true))
    }
}
