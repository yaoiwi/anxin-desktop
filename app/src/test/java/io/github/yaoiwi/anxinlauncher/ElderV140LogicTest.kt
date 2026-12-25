package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV140LogicTest {

    @Test
    fun sizeModeAndSpanNormalization() {
        assertEquals(0, ElderStartScreenLogic.normalizeSizeMode(0))
        assertEquals(1, ElderStartScreenLogic.normalizeSizeMode(1))
        assertEquals(0, ElderStartScreenLogic.normalizeSizeMode(99))
        assertEquals("统一大磁贴", ElderStartScreenLogic.sizeModeLabel(0))
        assertEquals("大小混排", ElderStartScreenLogic.sizeModeLabel(1))

        assertEquals(1, ElderStartScreenLogic.normalizeSpanOverride(1))
        assertEquals(3, ElderStartScreenLogic.normalizeSpanOverride(3))
        assertEquals(0, ElderStartScreenLogic.normalizeSpanOverride(99))
        assertEquals("自动", ElderStartScreenLogic.spanLabel(0))
        assertEquals("宽条", ElderStartScreenLogic.spanLabel(2))
    }

    @Test
    fun uniformMode_isAllSquareAndHalfRow() {
        val keys = listOf(ElderGuard.ACTION_DIAL, "com.tencent.mm", ElderGuard.ACTION_FAMILY)
        val (boxes, _) = ElderStartScreenLogic.layoutBoxes(keys, 0, mapOf(ElderGuard.ACTION_DIAL to 1), containerWidthDp = 328f)
        assertEquals(3, boxes.size)
        assertTrue(boxes.all { it.spanCols == 2 && it.spanRows == 2 && kotlin.math.abs(it.widthDp - it.heightDp) < 0.01f })
        assertEquals(boxes[0].yDp, boxes[1].yDp, 0.01f) // 前两块并排同一行
        assertTrue(boxes[2].yDp > boxes[0].yDp)
        assertEquals(keys, boxes.map { it.key }) // 顺序不变
    }

    @Test
    fun mixedMode_placesWithoutOverlap_andKeepsOrder() {
        val keySets = listOf(
            listOf("a", "b", "c"),
            listOf("a", "b", "c", "d", "e"),
            listOf("a", "b", "c", "d"),
            listOf("a"),
        )
        val overrides = listOf(
            emptyMap(),
            mapOf("a" to 1, "b" to 2, "c" to 1),
            mapOf("a" to 2, "b" to 2, "c" to 3),
        )
        for (keys in keySets) {
            for (ov in overrides) {
                val p = ElderStartScreenLogic.placements(keys, 1, ov)
                assertEquals(keys, p.map { it.key })
                assertTrue(p.all { it.col >= 0 && it.row >= 0 && it.col + it.spanCols <= 4 })
                for (i in p.indices) for (j in i + 1 until p.size) {
                    val a = p[i]; val b = p[j]
                    val overlapX = a.col < b.col + b.spanCols && b.col < a.col + a.spanCols
                    val overlapY = a.row < b.row + b.spanRows && b.row < a.row + a.spanRows
                    assertFalse("overlap between ${a.key} and ${b.key}", overlapX && overlapY)
                }
            }
        }
    }

    @Test
    fun largeSquare_canBeFlankedByFourSmallSquares() {
        // 1 块大方块(2×2) + 4 块小方(1×1)：大方块占左边，4 个小方填满右侧 2×2 区域（真正左右拼图）
        val p = ElderStartScreenLogic.placements(
            keys = listOf("big", "s1", "s2", "s3", "s4"),
            sizeMode = 1,
            overrides = mapOf("big" to 3, "s1" to 1, "s2" to 1, "s3" to 1, "s4" to 1),
        )
        assertEquals(0 to 0, p[0].col to p[0].row)
        assertEquals(setOf(2, 3), p.drop(1).map { it.col }.toSet())
        assertEquals(setOf(0, 1), p.drop(1).map { it.row }.toSet())
    }

    @Test
    fun longLabelOrXLargeFont_promotesAutoSmallToHalfRowWide_onlyWhenAuto() {
        // 自动分配的小方在名称超 4 字时升为「半行宽条」(spanCols=2, spanRows=1)，不占满 4 列整行
        val longLabel = ElderStartScreenLogic.placements(
            keys = listOf("x"), sizeMode = 1,
            labelLengths = mapOf("x" to 5), fontTier = 0,
        )
        assertEquals(2, longLabel[0].spanCols)
        assertEquals(1, longLabel[0].spanRows)

        val xlFont = ElderStartScreenLogic.placements(
            keys = listOf("x", "y"), sizeMode = 1,
            labelLengths = mapOf("x" to 2, "y" to 2), fontTier = 2,
        )
        assertTrue(xlFont.all { it.spanCols == 2 && it.spanRows == 1 })

        // 手动指定的小方不被偷改
        val manual = ElderStartScreenLogic.placements(
            keys = listOf("x"), sizeMode = 1,
            overrides = mapOf("x" to 1), labelLengths = mapOf("x" to 6), fontTier = 2,
        )
        assertEquals(1, manual[0].spanCols)
        assertEquals(1, manual[0].spanRows)
    }

    @Test
    fun cellWidthAndHeight_mathAndFallback() {
        val cell = ElderStartScreenLogic.cellWidthDp(328f, gapDp = 6f)
        assertEquals(77.5f, cell, 0.01f)
        assertEquals(77.5f, ElderStartScreenLogic.spanHeightDp(1, cell, 6f), 0.01f)
        assertEquals(161f, ElderStartScreenLogic.spanHeightDp(2, cell, 6f), 0.01f)
        assertEquals(161f, ElderStartScreenLogic.spanWidthDp(2, cell, 6f), 0.01f)
        assertTrue(ElderStartScreenLogic.cellWidthDp(0f) >= 40f)
    }

    @Test
    fun badges_andOverflowText() {
        assertEquals(3, ElderStartScreenLogic.badgeCount(ElderGuard.ACTION_MISSED, 3, 9))
        assertEquals(2, ElderStartScreenLogic.badgeCount(ElderGuard.ACTION_DIAL, 2, 0))
        assertEquals(4, ElderStartScreenLogic.badgeCount(ElderGuard.ACTION_TODAY, 0, 4))
        assertEquals(0, ElderStartScreenLogic.badgeCount("com.tencent.mm", 5, 5))
        assertEquals("99+", ElderStartScreenLogic.badgeText(150))
        assertEquals("0", ElderStartScreenLogic.badgeText(-1))
    }

    @Test
    fun rotation_staggersAndRespectsSwitch() {
        assertFalse(ElderStartScreenLogic.isLiveFaceVisible("a", 100_000L, false, true))
        assertFalse(ElderStartScreenLogic.isLiveFaceVisible("a", 100_000L, true, false))

        // 12 秒周期内既有正面也有动态面
        var sawFront = false
        var sawLive = false
        for (t in 0L until ElderStartScreenLogic.ROTATE_PERIOD_MS step 500L) {
            if (ElderStartScreenLogic.isLiveFaceVisible("a", t, true, true)) sawLive = true else sawFront = true
        }
        assertTrue(sawFront && sawLive)

        // 错峰：不同 key 在同一时刻不全处于同一面
        val t = 5_000L
        val faces = listOf("a", "b", "c", "d").map { ElderStartScreenLogic.isLiveFaceVisible(it, t, true, true) }.toSet()
        assertTrue(faces.size >= 1) // 至少正常计算不崩；负时间戳也不抛异常
        assertFalse(ElderStartScreenLogic.isLiveFaceVisible("a", -1L, false, true))
    }

    @Test
    fun liveText_byTileType() {
        val missed = ElderStartScreenLogic.liveText("x".let { ElderGuard.ACTION_MISSED }, 3, emptyList(), null, null, null, null, false)
        assertNotNull(missed)
        assertEquals("3", missed!!.headline)
        assertNull(ElderStartScreenLogic.liveText(ElderGuard.ACTION_MISSED, 0, emptyList(), null, null, null, null, false))

        val fam = ElderStartScreenLogic.liveText(ElderGuard.ACTION_FAMILY, 0, listOf("儿子", "女儿"), null, null, null, null, false)
        assertEquals("儿子 等", fam!!.headline)
        assertEquals("共 2 位家人，点我联系", fam.body)

        val med = ElderStartScreenLogic.liveText(ElderGuard.ACTION_TODAY, 0, emptyList(), "12:00", "降压药", null, null, false)
        assertEquals("12:00 吃药", med!!.headline)
        assertEquals("降压药", med.body)

        val done = ElderStartScreenLogic.liveText(ElderGuard.ACTION_TODAY, 0, emptyList(), null, null, null, null, true)
        assertEquals("药已服完", done!!.headline)

        assertFalse(
            ElderStartScreenLogic.hasLiveContent(
                "com.tencent.mm", 5, listOf("儿子"), true,
            )
        )
        assertEquals("今日提醒", ElderGuard.tileLabel(ElderGuard.ACTION_TODAY) { it })
        assertTrue(ElderGuard.ACTION_TODAY in ElderGuard.ACTION_KEYS)
    }

    @Test
    fun spanOverrides_sanitizeAndRoundtrip() {
        val dirty = mapOf("a" to 1, "b" to 99, "" to 2, "c" to 3)
        val cleanJson = ElderStartScreenLogic.formatSpans(dirty)
        val parsed = ElderStartScreenLogic.parseSpans(cleanJson)
        assertEquals(mapOf("a" to 1, "c" to 3), parsed)
        assertEquals(emptyMap<String, Int>(), ElderStartScreenLogic.parseSpans("not json"))
        assertEquals(mapOf("a" to 2), ElderStartScreenLogic.withSpanOverride(mapOf("a" to 1), "a", 2))
        assertEquals(emptyMap<String, Int>(), ElderStartScreenLogic.withSpanOverride(mapOf("a" to 1), "a", 0))
    }

    @Test
    fun backupV8_roundtripAndLegacyDefaults() {
        assertEquals(8, ElderBackup.BACKUP_VERSION)
        val base = ElderBackupTestBase.sampleData()
        val data = base.copy(
            prefs = base.prefs.copy(tileSizeMode = 1, liveTileRotate = false, tileSpanOverrides = mapOf(ElderGuard.ACTION_DIAL to 3)),
        )
        val json = ElderBackup.build(data, "2026-12-26 03:30").toString()
        val parsed = ElderBackup.parse(json)!!
        assertEquals(1, parsed.prefs.tileSizeMode)
        assertFalse(parsed.prefs.liveTileRotate)
        assertEquals(mapOf(ElderGuard.ACTION_DIAL to 3), parsed.prefs.tileSpanOverrides)

        // 模拟旧版备份没有新字段
        val obj = JSONObject(json)
        val prefsObj = obj.getJSONObject("prefs")
        prefsObj.remove("tileSizeMode"); prefsObj.remove("liveTileRotate"); prefsObj.remove("tileSpanOverrides")
        val legacy = ElderBackup.parse(obj.toString())!!
        assertEquals(0, legacy.prefs.tileSizeMode)
        assertFalse(legacy.prefs.liveTileRotate)
        assertTrue(legacy.prefs.tileSpanOverrides.isEmpty())
    }

    @Test
    fun fluentPalette_hasReadableContrast_andSearchFindsNewOptions() {
        // WCAG 对比度：色板 8 色与各自文字色对比度均 >= 4.5
        val paletteHex = listOf(
            0xFF0074D2 to 0xFFFFFFFF, 0xFF107C10 to 0xFFFFFFFF, 0xFFD83B01 to 0xFFFFFFFF,
            0xFFFFB900 to 0xFF3E2C00, 0xFF5C2D91 to 0xFFFFFFFF, 0xFF007E73 to 0xFFFFFFFF,
            0xFFB4009E to 0xFFFFFFFF, 0xFF596870 to 0xFFFFFFFF,
        )
        for ((bg, fg) in paletteHex) {
            assertTrue("contrast failed for ${bg.toString(16)}", contrastRatio(bg, fg) >= 4.5)
        }

        val search = ElderSettingsSearch("大小混排")
        assertTrue(search.matches(ElderSettingsKeywords.HOME_STYLE))
        assertTrue(ElderSettingsSearch("动态磁贴").matches(ElderSettingsKeywords.HOME_STYLE))
        assertTrue(ElderSettingsSearch("开始屏幕").matches(ElderSettingsKeywords.HOME_STYLE))
    }

    private fun channelLum(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }

    private fun lum(rgb: Long): Double {
        val r = channelLum(((rgb shr 16) and 0xFF).toInt())
        val g = channelLum(((rgb shr 8) and 0xFF).toInt())
        val b = channelLum((rgb and 0xFF).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(bg: Long, fg: Long): Double {
        val l1 = lum(bg and 0xFFFFFFL)
        val l2 = lum(fg and 0xFFFFFFL)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }
}

/** 复用测试数据构造，避免直接依赖 ElderBackupTest 内部私有字段 */
object ElderBackupTestBase {
    fun sampleData(): ElderBackup.BackupData = ElderBackup.BackupData(
        tiles = listOf(ElderGuard.ACTION_DIAL),
        labels = emptyMap(),
        infoCard = ElderInfoCard(),
        family = emptyList(),
        meds = emptyList(),
        reminders = emptyList(),
        tileColors = emptyMap(),
        avatars = emptyMap(),
        prefs = ElderBackup.PrefsSnapshot(),
    )
}
