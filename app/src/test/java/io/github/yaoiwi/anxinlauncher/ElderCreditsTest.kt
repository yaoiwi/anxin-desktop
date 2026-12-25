package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.8：开源致谢清单与入口相关的纯逻辑校验 */
class ElderCreditsTest {

    @Test
    fun `v0_7_8_实际用到的开源库与参考项目都列入致谢且地址可点`() {
        val libraryNames = ElderCredits.libraries.map { it.name }.joinToString("|")
        // 直接依赖 / 构建测试工具都应在「使用的开源库」里
        listOf("Miuix", "Compose", "AndroidX", "Kotlin", "JSON-java", "JUnit", "Gradle", "Android Gradle Plugin")
            .forEach { key -> assertTrue("缺少实际使用的库：$key", libraryNames.contains(key)) }
        // 之前参考过的项目仍在
        assertTrue(ElderCredits.references.any { it.name.contains("奶奶的家") })
        assertTrue(ElderCredits.references.any { it.name == "Assists" })
        assertEquals(
            ElderCredits.libraries.size + ElderCredits.references.size,
            ElderCredits.projects.size,
        )
        // 每条都能点开：有 https 地址、名称 / 许可证 / 说明不为空，且没有重复地址
        assertTrue(ElderCredits.projects.all { it.url.startsWith("https://") })
        assertTrue(ElderCredits.projects.all {
            it.name.isNotBlank() && it.license.isNotBlank() && it.note.isNotBlank()
        })
        assertEquals(
            ElderCredits.projects.size,
            ElderCredits.projects.map { it.url }.distinct().size,
        )
    }
}
