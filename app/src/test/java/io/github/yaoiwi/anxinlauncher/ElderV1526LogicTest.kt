package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v0.15.26：全部图标线条宽度统一为 1.5（含 Lawnicons 图标包内原 0.75/1.0/1.25/1.75
 * 细节路径，以及手绘语义图形的 1.25 细线）。
 * 打电话/发短信/联系人/拍照四个系统动作确认使用 Lawnicons 系统图标。
 */
class ElderV1526LogicTest {
    @Test
    fun allLawniconsPaths_haveUniform15Stroke() {
        var total = 0
        for ((key, paths) in ElderLawnicons.ICONS) {
            assertTrue("empty paths: $key", paths.isNotEmpty())
            for (sp in paths) {
                assertEquals("non-1.5 stroke in $key: ${sp.d.take(40)}", 1.5f, sp.width, 0.0001f)
                total++
            }
        }
        assertEquals(120, total)
    }

    @Test
    fun coreSystemActions_useLawniconsIcons() {
        assertEquals("@lawn/sys_dialer", ElderLawnicons.forSystemAction(ElderGuard.ACTION_DIAL))
        assertEquals("@lawn/sys_messages", ElderLawnicons.forSystemAction(ElderGuard.ACTION_SMS))
        assertEquals("@lawn/sys_contacts", ElderLawnicons.forSystemAction(ElderGuard.ACTION_CONTACT_PICK))
        assertEquals("@lawn/sys_camera", ElderLawnicons.forSystemAction(ElderGuard.ACTION_CAMERA))
    }

    @Test
    fun handDrawnGlyph_usesOnly15Stroke() {
        val f = File("src/main/java/io/github/yaoiwi/anxinlauncher/ui/ElderStartTileIcons.kt")
        assertTrue("source not found: ${f.absolutePath}", f.exists())
        val src = f.readText()
        assertTrue("expected 1.5f stroke", src.contains("Stroke(width = 1.5f,"))
        for (old in listOf("Stroke(width = 1.85f", "Stroke(width = 1.6f", "Stroke(width = 1.25f")) {
            assertFalse("legacy stroke width still present: $old", src.contains(old))
        }
    }

    private fun assertFalse(message: String, condition: Boolean) {
        assertTrue(message, !condition)
    }
}
