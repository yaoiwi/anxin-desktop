package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.15.24：磁贴全换 Lawnicons 统一白色线条图标（官方品牌色底 + 下方文字）；
 * 快手按用户要求使用库内海外版 Kwai 图标（@lawn/kwai）。
 */
class ElderV1524LogicTest {
    @Test
    fun kuaishou_usesLawniconsKwaiOverseasIcon() {
        val s = ElderAppTileIcons.specFor("com.smile.gifmaker")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@lawn/kwai", s.mark)
        assertEquals(0xFFFF5000L, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
        assertEquals(
            s,
            ElderAppTileIcons.specFor("com.kuaishou.nebula"),
        )
    }

    @Test
    fun lawnIcons_pathsAreValidAndRenderable() {
        assertEquals(61, ElderLawnicons.ICONS.size)
        for ((key, paths) in ElderLawnicons.ICONS) {
            assertTrue("empty paths: $key", paths.isNotEmpty())
            for (sp in paths) {
                assertTrue("path too short: $key", sp.d.length > 10)
                assertTrue("path must start with M: $key", sp.d.startsWith("M "))
                assertTrue(
                    "invalid chars in $key",
                    sp.d.all { it.isDigit() || it in "MmLlHhVvCcSsQqTtAaZz .,-" },
                )
                assertTrue("stroke width out of range: $key", sp.width > 0.5f && sp.width <= 2.5f)
            }
        }
    }

    @Test
    fun allLawnMarks_resolveToExistingIcons() {
        var count = 0
        for (spec in ElderAppTileIcons.allSpecs) {
            if (spec.mark.startsWith("@lawn/")) {
                val name = spec.mark.removePrefix("@lawn/")
                assertTrue("missing lawn icon: ${spec.packageName} -> $name", ElderLawnicons.ICONS.containsKey(name))
                assertEquals(0xFFFFFFFFL, spec.contentHex)
                count++
            }
        }
        assertTrue("expected at least 50 Lawnicons tiles, got $count", count >= 50)
    }
}
