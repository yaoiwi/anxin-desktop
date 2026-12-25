package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.11.0：深色模式三态（跟随系统 / 浅色 / 深色）纯逻辑与备份兼容。
 */
class ElderV11LogicTest {

    @Test
    fun `深色模式_规范化_未知值回落跟随系统`() {
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderGuard.normalizeDarkMode(null))
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderGuard.normalizeDarkMode(""))
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderGuard.normalizeDarkMode("auto"))
        assertEquals(ElderGuard.DARK_MODE_LIGHT, ElderGuard.normalizeDarkMode(" LIGHT "))
        assertEquals(ElderGuard.DARK_MODE_DARK, ElderGuard.normalizeDarkMode("Dark"))
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderGuard.normalizeDarkMode("system"))
    }

    @Test
    fun `深色模式_跟随系统随系统深浅色切换_手动固定优先`() {
        // 跟随系统：系统深色才深色
        assertTrue(ElderGuard.isDarkTheme(ElderGuard.DARK_MODE_SYSTEM, systemDark = true))
        assertFalse(ElderGuard.isDarkTheme(ElderGuard.DARK_MODE_SYSTEM, systemDark = false))
        // 手动浅色：系统深色也不变
        assertFalse(ElderGuard.isDarkTheme(ElderGuard.DARK_MODE_LIGHT, systemDark = true))
        // 手动深色：系统浅色也保持深色
        assertTrue(ElderGuard.isDarkTheme(ElderGuard.DARK_MODE_DARK, systemDark = false))
        // 未知值等同跟随系统
        assertTrue(ElderGuard.isDarkTheme("???", systemDark = true))
        assertFalse(ElderGuard.isDarkTheme("???", systemDark = false))
    }

    @Test
    fun `深色模式_旧版布尔迁移与显示文案`() {
        // 旧版没设过 -> 跟随系统；明确开/关过的沿用
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderGuard.migrateLegacyDarkMode(hasLegacy = false, legacyValue = false))
        assertEquals(ElderGuard.DARK_MODE_DARK, ElderGuard.migrateLegacyDarkMode(hasLegacy = true, legacyValue = true))
        assertEquals(ElderGuard.DARK_MODE_LIGHT, ElderGuard.migrateLegacyDarkMode(hasLegacy = true, legacyValue = false))
        // 选项名与摘要
        assertEquals("跟随系统", ElderGuard.darkModeLabel(ElderGuard.DARK_MODE_SYSTEM))
        assertEquals("浅色", ElderGuard.darkModeLabel(ElderGuard.DARK_MODE_LIGHT))
        assertEquals("深色", ElderGuard.darkModeLabel(ElderGuard.DARK_MODE_DARK))
        assertEquals("跟随系统（当前深色）", ElderGuard.darkModeSummary(ElderGuard.DARK_MODE_SYSTEM, systemDark = true))
        assertEquals("跟随系统（当前浅色）", ElderGuard.darkModeSummary(ElderGuard.DARK_MODE_SYSTEM, systemDark = false))
        assertEquals("深色", ElderGuard.darkModeSummary(ElderGuard.DARK_MODE_DARK, systemDark = false))
    }

    @Test
    fun `深色模式_备份三态往返且旧备份布尔仍可导入`() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(darkModeMode = ElderGuard.DARK_MODE_SYSTEM),
        )
        val json = ElderBackup.build(data, "2026-12-26 10:00")
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, json.getJSONObject("prefs").getString("darkModeMode"))
        assertFalse(json.getJSONObject("prefs").getBoolean("darkMode"))
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderBackup.parse(json.toString())!!.prefs.darkModeMode)

        // 旧版 v4 备份：只有 darkMode 布尔
        fun legacy(v: Boolean) = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE).put("version", 4)
            .put("prefs", JSONObject().put("darkMode", v))
        assertEquals(ElderGuard.DARK_MODE_DARK, ElderBackup.parse(legacy(true).toString())!!.prefs.darkModeMode)
        assertEquals(ElderGuard.DARK_MODE_LIGHT, ElderBackup.parse(legacy(false).toString())!!.prefs.darkModeMode)
        // 两者都没有：回落跟随系统
        val bare = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE).put("version", 4)
            .put("prefs", JSONObject())
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderBackup.parse(bare.toString())!!.prefs.darkModeMode)
        // 非法三态值：回落跟随系统，不抛错
        val bad = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE).put("version", ElderBackup.BACKUP_VERSION)
            .put("prefs", JSONObject().put("darkModeMode", "purple"))
        assertEquals(ElderGuard.DARK_MODE_SYSTEM, ElderBackup.parse(bad.toString())!!.prefs.darkModeMode)
    }
}
