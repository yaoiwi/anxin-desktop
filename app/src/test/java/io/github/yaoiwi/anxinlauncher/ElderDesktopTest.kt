package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 长辈桌面与 PIN 保护纯逻辑单测（不依赖 Android 框架） */
class ElderDesktopTest {

    @Test
    fun `PIN格式校验_4到8位纯数字`() {
        assertTrue(ElderGuard.isValidPin("1234"))
        assertTrue(ElderGuard.isValidPin("12345678"))
        assertFalse(ElderGuard.isValidPin("123"))
        assertFalse(ElderGuard.isValidPin("123456789"))
        assertFalse(ElderGuard.isValidPin("abcd"))
        assertFalse(ElderGuard.isValidPin("12a4"))
        assertFalse(ElderGuard.isValidPin(""))
    }

    @Test
    fun `PIN哈希校验_正确通过错误拒绝_空哈希不放行`() {
        val salt = ElderGuard.randomSaltHex()
        val hash = ElderGuard.hashPin("6688", salt)
        assertTrue(ElderGuard.verifyPin("6688", salt, hash))
        assertFalse(ElderGuard.verifyPin("6689", salt, hash))
        assertFalse(ElderGuard.verifyPin("6688", salt, ""))
        // 加盐：同 PIN 不同 salt 哈希不同
        assertTrue(ElderGuard.hashPin("6688", salt) != ElderGuard.hashPin("6688", ElderGuard.randomSaltHex()))
    }

    @Test
    fun `连续输错达到上限锁定1分钟_锁定中不叠加顺延`() {
        var st = ElderGuard.PinFailState(0, 0L)
        repeat(ElderGuard.PIN_MAX_FAILURES - 1) {
            st = ElderGuard.nextFailState(st, nowMs = 10_000L)
            assertEquals(0L, ElderGuard.lockoutRemainingMs(st, 10_000L))
        }
        // 第 5 次错误触发锁定
        st = ElderGuard.nextFailState(st, nowMs = 10_000L)
        assertEquals(ElderGuard.PIN_LOCKOUT_MS, ElderGuard.lockoutRemainingMs(st, 10_000L))
        // 锁定期内再错不顺延
        val during = ElderGuard.nextFailState(st, nowMs = 10_000L + 30_000L)
        assertEquals(st.lockUntilMs, during.lockUntilMs)
        assertEquals(30_000L, ElderGuard.lockoutRemainingMs(during, 10_000L + 30_000L))
        // 到期后恢复
        assertEquals(0L, ElderGuard.lockoutRemainingMs(during, during.lockUntilMs))
    }

    @Test
    fun `PIN门判定_开关未开或无密码或免密期内不拦截`() {
        val now = 1_000_000L
        assertFalse(ElderGuard.needsPinGate(false, true, 0L, now))
        assertFalse(ElderGuard.needsPinGate(true, false, 0L, now))
        assertFalse(ElderGuard.needsPinGate(true, true, now + 60_000L, now))
        assertTrue(ElderGuard.needsPinGate(true, true, 0L, now))
        // 刚好到期需要重新输
        assertTrue(ElderGuard.needsPinGate(true, true, now, now))
    }

    @Test
    fun `返回原桌面_跳过自己并取第一个有效候选`() {
        val candidates = listOf(
            "io.github.yaoiwi.anxinlauncher" to "io.github.yaoiwi.anxinlauncher.ElderHomeActivity",
            "" to "bad",
            "com.android.launcher3" to "com.android.launcher3.Launcher",
            "com.miui.home" to "com.miui.home.launcher.Launcher",
        )
        val picked = ElderGuard.pickFallbackLauncher(candidates, "io.github.yaoiwi.anxinlauncher")
        assertEquals("com.android.launcher3" to "com.android.launcher3.Launcher", picked)
        assertNull(ElderGuard.pickFallbackLauncher(listOf("io.github.yaoiwi.anxinlauncher" to "X"), "io.github.yaoiwi.anxinlauncher"))
    }

    @Test
    fun `磁贴规范化_去重保序_过滤未安装与不可用动作_限制上限`() {
        val installed = setOf("com.tencent.mm", "com.tencent.mobileqq")
        val actions = setOf(ElderGuard.ACTION_DIAL)
        val raw = listOf(
            ElderGuard.ACTION_DIAL, "com.tencent.mm", "com.tencent.mm",
            ElderGuard.ACTION_CAMERA, // 系统不可打开拍照 → 过滤
            "com.uninstalled.app",    // 未安装 → 过滤
            "com.tencent.mobileqq", "",
        )
        val out = ElderGuard.normalizeTiles(raw, installed, actions)
        assertEquals(listOf(ElderGuard.ACTION_DIAL, "com.tencent.mm", "com.tencent.mobileqq"), out)
        // 上限截取
        val capped = ElderGuard.normalizeTiles(listOf("a", "b", "c"), setOf("a", "b", "c"), emptySet(), max = 2)
        assertEquals(listOf("a", "b"), capped)
    }

    @Test
    fun `磁贴名称_内置动作用中文生活化标签`() {
        assertEquals("打电话", ElderGuard.tileLabel(ElderGuard.ACTION_DIAL) { "不该调用" })
        assertEquals("拍照", ElderGuard.tileLabel(ElderGuard.ACTION_CAMERA) { "不该调用" })
        assertEquals("微信", ElderGuard.tileLabel("com.tencent.mm") { "微信" })
    }

    @Test
    fun `配置迁移_老配置无磁贴字段用默认_空列表回落默认_往返保留顺序`() {
        val legacy = Config.fromJson(JSONObject().apply { put("v", 11); put("elderTiles", org.json.JSONArray(listOf("com.tencent.mm", "com.tencent.mm"))) })
        assertEquals(listOf("com.tencent.mm"), legacy.elderTiles)
        val empty = Config.fromJson(JSONObject().apply { put("v", 12); put("elderTiles", org.json.JSONArray()) })
        assertEquals(ElderGuard.DEFAULT_TILES, empty.elderTiles)
        val noField = Config.fromJson(JSONObject().apply { put("v", 11) })
        assertEquals(ElderGuard.DEFAULT_TILES, noField.elderTiles)
        val custom = Config().apply { elderTiles = mutableListOf("com.tencent.mm", ElderGuard.ACTION_DIAL) }
        assertEquals(custom.elderTiles, Config.fromJson(custom.toJson().toString()).elderTiles)
    }
}
