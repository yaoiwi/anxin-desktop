package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.4.0：紧急信息卡清洗/序列化 + 备份构建/解析（纯 JVM，不依赖 Android 框架）。
 */
class ElderBackupTest {

    @Test
    fun `信息卡_字段截断与序列化往返`() {
        val card = ElderInfoCard(
            name = "  王秀兰  ",
            address = "北京市朝阳区幸福小区 3 号楼 2 单元 501 室（楼下有花园）" + "补充说明".repeat(50),
            bloodType = "A 型",
            diseases = "高血压、糖尿病",
            allergies = "青霉素过敏",
            medications = "降压药每天早上一片",
            note = "听力不太好，请大声说话",
        )
        val clean = ElderInfoCards.sanitize(card)
        assertTrue(clean.name == "王秀兰")
        assertTrue(clean.address.length <= 80)
        // JSON 往返不丢内容
        val round = ElderInfoCards.fromJson(ElderInfoCards.toJson(clean))
        assertEquals(clean, round)
        // 空卡判定
        assertTrue(ElderInfoCards.isEmpty(ElderInfoCard()))
        assertFalse(ElderInfoCards.isEmpty(clean))
    }

    @Test
    fun `备份_构建后解析字段完整`() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL, "com.tencent.mm", ElderGuard.ACTION_INFO, ElderGuard.ACTION_TORCH),
            labels = mapOf("com.tencent.mm" to "微信", ElderGuard.ACTION_INFO to "我的信息卡"),
            infoCard = ElderInfoCard(name = "王秀兰", address = "北京市朝阳区幸福小区", bloodType = "A 型"),
            family = listOf(FamilyContact(id = "f1", name = "大女儿", phone = "13800138000", wechatName = "女儿")),
            prefs = ElderBackup.PrefsSnapshot(fontTier = 2, darkModeMode = ElderGuard.DARK_MODE_DARK, directDial = true),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-25 15:00").toString())
        assertTrue(parsed != null)
        assertEquals(data.tiles, parsed!!.tiles)
        assertEquals(data.labels, parsed.labels)
        assertEquals(data.infoCard, parsed.infoCard)
        assertEquals(1, parsed.family.size)
        assertEquals("13800138000", parsed.family[0].phone)
        assertEquals(2, parsed.prefs.fontTier)
        assertEquals(ElderGuard.DARK_MODE_DARK, parsed.prefs.darkModeMode)
        assertTrue(parsed.prefs.directDial)
        // v0.4.3：磁贴主题随备份往返
        assertEquals(1, parsed.prefs.homeStyle)
    }

    @Test
    fun `备份_旧版本备份缺homeStyle字段回落Windows磁贴`() {
        val json = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 2)
            .put("prefs", JSONObject().put("fontTier", 1))
        val parsed = ElderBackup.parse(json.toString())
        assertTrue(parsed != null)
        assertEquals(1, parsed!!.prefs.fontTier)
        assertEquals(1, parsed.prefs.homeStyle) // 缺字段回落 1（Windows 磁贴）
        // 越界值钳制（v0.5.0 三档主题 0..2）
        val bad = parsed.copy(prefs = parsed.prefs.copy(homeStyle = 9))
        val re = ElderBackup.parse(ElderBackup.build(bad, "2026-12-25").toString())
        assertEquals(2, re!!.prefs.homeStyle)
    }

    @Test
    fun `备份_类型不符或损坏的JSON返回null`() {
        assertNull(ElderBackup.parse("这不是JSON"))
        assertNull(ElderBackup.parse("""{"type":"别的备份","version":1}"""))
        assertNull(ElderBackup.parse("""{"type":"${ElderBackup.BACKUP_TYPE}","tiles":""")) // 截断的损坏 JSON
        // 合法类型但缺字段：磁贴空列表回落默认，不产生空桌面
        val weak = ElderBackup.parse("""{"type":"${ElderBackup.BACKUP_TYPE}","version":${ElderBackup.BACKUP_VERSION}}""")
        assertTrue(weak != null)
        assertEquals(ElderGuard.DEFAULT_TILES, weak!!.tiles)
        assertTrue(weak.family.isEmpty())
    }

    @Test
    fun `备份_导入清洗_非法号码被丢弃_标签截断_磁贴去重封顶`() {
        val data = ElderBackup.BackupData(
            tiles = List(30) { "pkg$it" } + "pkg0", // 31 项重复，去重后 30 张，不封顶
            labels = mapOf("pkg0" to "  这是一个特别特别特别特别特别长的名字  "),
            infoCard = ElderInfoCard(),
            family = listOf(
                FamilyContact(id = "a", name = "有效", phone = "13800138000"),
                FamilyContact(id = "b", name = "无效", phone = "abc"),   // 非法号码 -> 丢弃
                FamilyContact(id = "c", name = "重复", phone = "13800138000"), // 同号去重
            ),
            prefs = ElderBackup.PrefsSnapshot(fontTier = 9, darkModeMode = ElderGuard.DARK_MODE_LIGHT, directDial = false), // 字号越界钳制
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-25").toString())
        assertTrue(parsed != null)
        assertEquals(30, parsed!!.tiles.size)
        assertTrue(parsed.tiles.toSet().size == parsed.tiles.size)
        assertEquals(12, parsed.labels["pkg0"]?.length)
        assertEquals(1, parsed.family.size)
        assertEquals(2, parsed.prefs.fontTier)
    }

    @Test
    fun `信息卡存储的配置字段随Config往返`() {
        val cfg = Config().apply {
            elderInfoCard = ElderInfoCard(name = "王秀兰", address = "北京市朝阳区幸福小区")
        }
        val round = Config.fromJson(cfg.toJson().toString())
        assertEquals(cfg.elderInfoCard, round.elderInfoCard)
        // 老配置没有该字段：回落空卡，不影响其余字段
        val legacy = Config.fromJson(JSONObject().apply { put("v", 12) })
        assertTrue(ElderInfoCards.isEmpty(legacy.elderInfoCard))
    }
}
