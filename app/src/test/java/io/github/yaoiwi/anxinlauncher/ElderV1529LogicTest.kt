package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.15.29：默认首页磁贴按用户真机确认重设为 6 项，其余一律不放默认位。
 * 顺序与截图一致：微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫。
 */
class ElderV1529LogicTest {
    private val expected = listOf(
        ElderGuard.ACTION_WX_CALL,
        "com.ss.android.ugc.aweme",
        ElderGuard.ACTION_FAMILY,
        ElderGuard.ACTION_DIAL,
        ElderGuard.ACTION_WX_SCAN,
        ElderGuard.ACTION_ALIPAY_SCAN,
    )

    @Test
    fun defaultTiles_areExactSixInConfirmedOrder() {
        assertEquals(expected, ElderGuard.DEFAULT_TILES)
        assertEquals(6, ElderGuard.DEFAULT_TILES.size)
        assertEquals(ElderGuard.DEFAULT_TILES, ElderGuard.DEFAULT_TILES.distinct())
    }

    @Test
    fun defaultTiles_haveLabels() {
        val labels = ElderGuard.DEFAULT_TILES.map { ElderGuard.tileLabel(it) { "抖音" } }
        assertEquals(
            listOf("微信通话", "抖音", "家人", "打电话", "微信扫一扫", "支付宝扫一扫"),
            labels,
        )
    }

    @Test
    fun defaultTiles_haveIconsAndColors() {
        val douyin = ElderAppTileIcons.specFor("com.ss.android.ugc.aweme")
        assertNotNull(douyin)
        assertEquals("@lawn/tiktok", douyin!!.mark)
        assertEquals(0xFF000000L, douyin.bgHex)

        val actionKeys = expected.filter { ElderGuard.isActionKey(it) }
        assertEquals(5, actionKeys.size)
        for (key in actionKeys) {
            assertTrue("missing tile badge: $key", ElderGuard.tileBadge(key).isNotBlank())
        }
        // 系统动作中仅打电话走图标包，其余默认项保留手绘语义图形
        assertEquals("@lawn/sys_dialer", ElderLawnicons.forSystemAction(ElderGuard.ACTION_DIAL))
        assertNull(ElderLawnicons.forSystemAction(ElderGuard.ACTION_WX_CALL))
        assertNull(ElderLawnicons.forSystemAction(ElderGuard.ACTION_WX_SCAN))
        assertNull(ElderLawnicons.forSystemAction(ElderGuard.ACTION_ALIPAY_SCAN))
        assertNull(ElderLawnicons.forSystemAction(ElderGuard.ACTION_FAMILY))
    }

    @Test
    fun defaultTiles_layoutAsUniformTwoColumnsThreeRows() {
        val placements = ElderStartScreenLogic.placements(
            keys = ElderGuard.DEFAULT_TILES,
            sizeMode = ElderStartScreenLogic.SIZE_UNIFORM,
        )
        assertEquals(6, placements.size)
        assertEquals(listOf(0, 2, 0, 2, 0, 2), placements.map { it.col })
        assertEquals(listOf(0, 0, 2, 2, 4, 4), placements.map { it.row })
        assertTrue(placements.all { it.spanCols == 2 && it.spanRows == 2 })
    }
}
