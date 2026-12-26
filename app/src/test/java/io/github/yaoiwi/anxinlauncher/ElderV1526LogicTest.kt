package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v0.15.28：恢复原始线宽——Lawnicons 各路径按原 SVG 描边宽度（原 stroke-width ÷ 8）
 * 逐条保留，手绘语义图形恢复主线宽 1.85 / 细线 1.6。
 * 仅打电话/发短信/联系人/拍照四个系统动作使用 Lawnicons 系统图标。
 */
class ElderV1526LogicTest {
    @Test
    fun lawniconsPaths_keepOriginalSvgStrokeWidths() {
        val histogram = HashMap<Float, Int>()
        var total = 0
        for ((key, paths) in ElderLawnicons.ICONS) {
            assertTrue("empty paths: $key", paths.isNotEmpty())
            for (sp in paths) {
                assertTrue("unexpected stroke in $key: ${sp.width}", sp.width in setOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f))
                histogram[sp.width] = (histogram[sp.width] ?: 0) + 1
                total++
            }
        }
        assertEquals(120, total)
        assertEquals(1, histogram[0.75f])
        assertEquals(15, histogram[1.0f])
        assertEquals(14, histogram[1.25f])
        assertEquals(86, histogram[1.5f])
        assertEquals(4, histogram[1.75f])
        // 细节层次保留：微博眼睛 0.75、轮廓 1.5；抖音 1.75
        assertEquals(listOf(1.5f, 1.25f, 1.0f, 0.75f), ElderLawnicons.ICONS["weibo"]!!.map { it.width })
        assertEquals(listOf(1.75f, 1.75f), ElderLawnicons.ICONS["tiktok"]!!.map { it.width })
    }

    @Test
    fun coreSystemActions_useLawniconsIcons() {
        assertEquals("@lawn/sys_dialer", ElderLawnicons.forSystemAction(ElderGuard.ACTION_DIAL))
        assertEquals("@lawn/sys_messages", ElderLawnicons.forSystemAction(ElderGuard.ACTION_SMS))
        assertEquals("@lawn/sys_contacts", ElderLawnicons.forSystemAction(ElderGuard.ACTION_CONTACT_PICK))
        assertEquals("@lawn/sys_camera", ElderLawnicons.forSystemAction(ElderGuard.ACTION_CAMERA))
    }

    @Test
    fun handDrawnGlyph_restoresOriginal185And16Stroke() {
        val f = File("src/main/java/io/github/yaoiwi/anxinlauncher/ui/ElderStartTileIcons.kt")
        assertTrue("source not found: ${f.absolutePath}", f.exists())
        val src = f.readText()
        assertTrue("expected 1.85f main stroke", src.contains("Stroke(width = 1.85f,"))
        assertTrue("expected 1.6f fine stroke", src.contains("Stroke(width = 1.6f,"))
        assertTrue("fine stroke must be used", src.contains("style = fine"))
        for (old in listOf("Stroke(width = 1.5f,", "Stroke(width = 1.25f,")) {
            assertTrue("legacy uniform stroke still present: $old", !src.contains(old))
        }
    }
}
