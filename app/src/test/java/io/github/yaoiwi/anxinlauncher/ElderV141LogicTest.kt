package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.14.1：大小混排 2D 拼图（不再只是上下排列）与磁贴几何回归测试 */
class ElderV141LogicTest {

    private val screenshotKeys = listOf(
        ElderGuard.ACTION_DIAL,          // 打电话 → 大方块 2×2
        ElderGuard.ACTION_ALIPAY_SCAN,   // 支付宝扫一扫（6字） → 宽条 2×1
        ElderGuard.ACTION_FAMILY,        // 家人 → 大方块 2×2
        ElderGuard.ACTION_WX_SCAN,       // 微信扫一扫（5字） → 宽条 2×1
        ElderGuard.ACTION_CAMERA,        // 拍照 → 小方 1×1
        ElderGuard.ACTION_WX_CALL,       // 微信通话 → 宽条 2×1
        "com.tencent.mm",                // 微信 → 大方块 2×2
        ElderGuard.ACTION_TORCH,         // 手电筒 → 小方 1×1
        ElderGuard.ACTION_BRIGHTNESS,    // 亮度 → 小方 1×1
    )

    @Test
    fun screenshotKeys_mixedLayout_isRealMosaicNotVerticalStack() {
        val labels = screenshotKeys.associateWith {
            ElderGuard.tileLabel(it) { k -> k }
        }.mapValues { it.value.length }

        val (boxes, totalH) = ElderStartScreenLogic.layoutBoxes(
            keys = screenshotKeys,
            sizeMode = ElderStartScreenLogic.SIZE_MIXED,
            labelLengths = labels,
            containerWidthDp = 328f,
            gapDp = 6f,
        )
        assertEquals(screenshotKeys, boxes.map { it.key })
        assertTrue(totalH > 0f)

        // 必须同时存在三种尺寸形态：1×1 小方、2×1 横宽条、2×2 大方块
        assertTrue(boxes.any { it.spanCols == 1 && it.spanRows == 1 })
        assertTrue(boxes.any { it.spanCols == 2 && it.spanRows == 1 })
        assertTrue(boxes.any { it.spanCols == 2 && it.spanRows == 2 })

        // 宽条必须是横向矩形（宽明显大于高），大方块和小方必须近似正方形
        for (b in boxes) {
            when (b.spanRows) {
                1 -> if (b.spanCols == 2) assertTrue(b.widthDp > b.heightDp * 1.8f)
            }
            if (b.spanCols == b.spanRows) {
                assertEquals(b.widthDp, b.heightDp, 0.01f)
            }
        }

        // 存在不同列但纵向区间重叠的卡片（左右并排），且纵向同一水平带里不是单一全宽条
        var sideBySidePairs = 0
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]; val b = boxes[j]
            val overlapY = a.yDp < b.yDp + b.heightDp - 0.5f && b.yDp < a.yDp + a.heightDp - 0.5f
            val overlapX = a.xDp < b.xDp + b.widthDp - 0.5f && b.xDp < a.xDp + a.widthDp - 0.5f
            assertFalse("屏幕矩形重叠：${a.key} vs ${b.key}", overlapX && overlapY)
            assertTrue(b.xDp + b.widthDp <= 328f + 0.5f)
            assertTrue(a.xDp + a.widthDp <= 328f + 0.5f)
            if (overlapY && !overlapX) sideBySidePairs++
        }
        assertTrue("混排必须有多组左右并排磁贴", sideBySidePairs >= 3)
    }

    @Test
    fun uniformVsMixed_haveClearlyDifferentRhythm() {
        val u = ElderStartScreenLogic.placements(screenshotKeys, ElderStartScreenLogic.SIZE_UNIFORM)
        val m = ElderStartScreenLogic.placements(screenshotKeys, ElderStartScreenLogic.SIZE_MIXED)
        assertTrue(u.all { it.spanCols == 2 && it.spanRows == 2 })
        // 统一模式严格每行 2 块等高：第 0/1 块同 y，第 2/3 块同 y
        assertEquals(u[0].row, u[1].row)
        assertEquals(u[2].row, u[3].row)
        assertTrue(m.map { it.resolvedSpan }.toSet().size >= 3)
    }

    @Test
    fun randomOverrides_neverOverlapOrOverflowAcrossManyLayouts() {
        val pool = listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l")
        val spans = listOf(0, 1, 2, 3)
        // 可复现伪随机（固定种子线性同余）
        var seed = 20261226L
        fun nextInt(n: Int): Int {
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            return (seed % n).toInt()
        }
        repeat(300) {
            val count = 1 + nextInt(12)
            val keys = pool.take(count).shuffled(java.util.Random(seed))
            val ov = keys.associateWith { spans[nextInt(spans.size)] }.filterValues { it != 0 }
            val lens = keys.associateWith { nextInt(9) }
            val tier = nextInt(3)
            val boxes = ElderStartScreenLogic.placements(keys, 1, ov, lens, tier)
            assertEquals(keys.toSet(), boxes.map { it.key }.toSet())
            for (i in boxes.indices) {
                val a = boxes[i]
                assertTrue(a.col >= 0 && a.col + a.spanCols <= ElderStartScreenLogic.GRID_COLUMNS)
                for (j in i + 1 until boxes.size) {
                    val b = boxes[j]
                    val ox = a.col < b.col + b.spanCols && b.col < a.col + a.spanCols
                    val oy = a.row < b.row + b.spanRows && b.row < a.row + a.spanRows
                    assertFalse("随机排布重叠", ox && oy)
                }
            }
            val (_, h) = ElderStartScreenLogic.layoutBoxes(
                keys, 1, ov, lens, tier, containerWidthDp = 300f + nextInt(80),
            )
            assertTrue(h.isFinite() && h > 0f)
        }
    }

    @Test
    fun emptyAndFallbackAndDefaultsBehave() {
        assertTrue(ElderStartScreenLogic.placements(emptyList(), 1).isEmpty())
        assertEquals(ElderStartScreenLogic.SPAN_WIDE, ElderStartScreenLogic.defaultSpanFor(ElderStartScreenLogic.FALLBACK_FAMILY_KEY))
        assertEquals(ElderStartScreenLogic.SPAN_SMALL, ElderStartScreenLogic.defaultSpanFor(ElderGuard.ACTION_CAMERA))
        assertEquals(ElderStartScreenLogic.SPAN_LARGE, ElderStartScreenLogic.defaultSpanFor("com.tencent.mm"))
        assertEquals("小方", ElderStartScreenLogic.spanLabel(1))
        assertEquals("宽条", ElderStartScreenLogic.spanLabel(2))
        assertEquals("大方块", ElderStartScreenLogic.spanLabel(3))
    }
}
