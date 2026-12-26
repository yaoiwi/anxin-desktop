package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.15.25：系统内置动作磁贴与常用应用磁贴统一 Lawnicons 线条风格（主线宽 1.5）。
 * v0.15.27 起仅电话/短信/联系人/拍照使用 Lawnicons 系统图标，其余系统动作恢复手绘。
 */
class ElderV1525LogicTest {
    @Test
    fun systemActions_resolveToLawniconsIcons() {
        val mapped = mapOf(
            ElderGuard.ACTION_DIAL to "@lawn/sys_dialer",
            ElderGuard.ACTION_SMS to "@lawn/sys_messages",
            ElderGuard.ACTION_CONTACT_PICK to "@lawn/sys_contacts",
            ElderGuard.ACTION_CAMERA to "@lawn/sys_camera",
        )
        for ((key, expected) in mapped) {
            assertEquals(key, expected, ElderLawnicons.forSystemAction(key))
            assertNotNull(key, ElderLawnicons.ICONS[expected.removePrefix("@lawn/")])
        }
        // 联系人专属拨号键与打电话同图标
        assertEquals(
            "@lawn/sys_dialer",
            ElderLawnicons.forSystemAction(ElderGuard.callPersonKey("13800138000")!!),
        )
    }

    @Test
    fun semanticActions_keepHandDrawnGlyphs() {
        val kept = listOf(
            ElderGuard.ACTION_TORCH,
            ElderGuard.ACTION_NIGHT,
            ElderGuard.ACTION_INFO,
            ElderGuard.ACTION_WX_RECEIVE_QR,
            ElderGuard.ACTION_ALIPAY_RECEIVE_QR,
            ElderGuard.ACTION_TODAY,
            ElderGuard.ACTION_MISSED,
            ElderGuard.ACTION_DIALPAD,
            ElderGuard.ACTION_BRIGHTNESS,
            ElderGuard.ACTION_WX_SCAN,
            ElderGuard.ACTION_ALIPAY_SCAN,
            ElderGuard.ACTION_FAMILY,
            ElderGuard.ACTION_WX_CALL,
            "@mark/wx",
        )
        for (key in kept) {
            assertNull("should keep hand-drawn glyph: $key", ElderLawnicons.forSystemAction(key))
        }
    }

    @Test
    fun systemIcons_shareLawniconsStrokeWidth() {
        val sysKeys = listOf("sys_dialer", "sys_messages", "sys_contacts", "sys_camera")
        for (key in sysKeys) {
            val paths = ElderLawnicons.ICONS[key]
            assertNotNull("missing system icon: $key", paths)
            assertTrue("empty paths: $key", paths!!.isNotEmpty())
            for (sp in paths) {
                assertTrue("path must start with M: $key", sp.d.startsWith("M "))
                assertTrue("stroke out of range: $key", sp.width >= 1f && sp.width <= 1.75f)
            }
        }
        // 主线条宽与 Lawnicons 应用图标一致（1.5）
        assertEquals(1.5f, ElderLawnicons.ICONS["sys_dialer"]!!.first().width)
        assertEquals(1.5f, ElderLawnicons.ICONS["wechat"]!!.last().width)
    }
}
