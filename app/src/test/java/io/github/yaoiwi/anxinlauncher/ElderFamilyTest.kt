package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.0 新增纯逻辑单测：家人联系人、PBKDF2 PIN、家人磁贴 */
class ElderFamilyTest {

    @Test
    fun `电话规范化_去空格横线括号_保留开头加号`() {
        assertEquals("13800138000", ElderFamily.normalizePhone(" 138 0013 8000 "))
        assertEquals("01088886666", ElderFamily.normalizePhone("010-8888-6666"))
        assertEquals("+8613800138000", ElderFamily.normalizePhone("+86 (138) 0013-8000"))
        // 中间的加号不是合法前缀，直接丢掉
        assertEquals("13800138000", ElderFamily.normalizePhone("138+00138000"))
        assertEquals("", ElderFamily.normalizePhone("   "))
    }

    @Test
    fun `电话校验_3到20位数字`() {
        assertTrue(ElderFamily.isValidPhone("120"))
        assertTrue(ElderFamily.isValidPhone("13800138000"))
        assertTrue(ElderFamily.isValidPhone("+8613800138000"))
        assertFalse(ElderFamily.isValidPhone("12"))
        assertFalse(ElderFamily.isValidPhone(""))
        assertFalse(ElderFamily.isValidPhone("123456789012345678901"))
        assertFalse(ElderFamily.isValidPhone("abc"))
    }

    @Test
    fun `头像占位_取姓名首字_空名回落家`() {
        assertEquals("妈", ElderFamily.avatarText(" 妈妈 "))
        assertEquals("张", ElderFamily.avatarText("张三"))
        assertEquals("家", ElderFamily.avatarText(""))
        assertEquals("家", ElderFamily.avatarText("   "))
    }

    @Test
    fun `家人清洗_去重保序_丢弃非法号码_空名补家人_上限6位`() {
        val raw = listOf(
            FamilyContact("a", " 妈妈 ", "138 0013 8000", ""),
            FamilyContact("b", "爸爸", "138-0013-8000", ""), // 与上一条同号，丢弃
            FamilyContact("c", "   ", "+86 138 0013 8001", ""),
            FamilyContact("d", "坏号码", "12", ""),
            FamilyContact("e", "急救", "120", ""),
        )
        val out = ElderFamily.sanitizeContacts(raw)
        assertEquals(listOf("妈妈", "家人", "急救"), out.map { it.name })
        assertEquals(listOf("13800138000", "+8613800138001", "120"), out.map { it.phone })
        assertEquals(listOf("a", "c", "e"), out.map { it.id })

        val many = (1..9).map { FamilyContact("id$it", "家人$it", "1380013800$it") }
        assertEquals(6, ElderFamily.sanitizeContacts(many).size)
        assertEquals(6, ElderFamily.addContact(many.take(6), many[6]).size)
    }

    @Test
    fun `家人序列化_往返保持一致_坏JSON回落空`() {
        val list = listOf(
            FamilyContact("a", "妈妈", "13800138000", "avatar_a.png"),
            FamilyContact("b", "爸爸", "+8613900139000", ""),
        )
        val json = ElderFamily.toJson(list)
        assertEquals(list, ElderFamily.fromJson(json))
        assertEquals(list, ElderFamily.fromJson(ElderFamily.toJson(list)))
        assertEquals(emptyList<FamilyContact>(), ElderFamily.fromJson(""))
        assertEquals(emptyList<FamilyContact>(), ElderFamily.fromJson("not-json"))
    }

    @Test
    fun `PIN慢哈希_pbkdf2测试向量与校验`() {
        // 与 Python hashlib.pbkdf2_hmac('sha256', b'1234', b'00ff', 1000, 32) 对齐
        val h = ElderGuard.hashPinPbkdf2("1234", "00ff", iterations = 1_000)
        assertEquals("c952b416a952602e3626b54cdd279b2a218e622acb3778781098109d40c9aa0f", h)
        assertTrue(ElderGuard.verifyPinPbkdf2("1234", "00ff", h, iterations = 1_000))
        assertFalse(ElderGuard.verifyPinPbkdf2("1235", "00ff", h, iterations = 1_000))
        assertFalse(ElderGuard.verifyPinPbkdf2("1234", "00fe", h, iterations = 1_000))
        assertFalse(ElderGuard.verifyPinPbkdf2("1234", "00ff", "", iterations = 1_000))
        // 默认 10 万轮：同 PIN 同盐结果稳定，换盐不同
        val slow = ElderGuard.hashPinPbkdf2("6688", "a1b2")
        assertEquals(slow, ElderGuard.hashPinPbkdf2("6688", "a1b2"))
        assertTrue(slow != ElderGuard.hashPin("6688", "a1b2"))
    }

    @Test
    fun `默认磁贴包含家人_标签与徽标为中文`() {
        assertTrue(ElderGuard.ACTION_FAMILY in ElderGuard.DEFAULT_TILES)
        assertTrue(ElderGuard.ACTION_FAMILY in ElderGuard.ACTION_KEYS)
        assertEquals("家人", ElderGuard.tileLabel(ElderGuard.ACTION_FAMILY) { "不该调用" })
        assertEquals("家", ElderGuard.tileBadge(ElderGuard.ACTION_FAMILY))
        assertEquals("话", ElderGuard.tileBadge(ElderGuard.ACTION_DIAL))
        assertEquals("信", ElderGuard.tileBadge(ElderGuard.ACTION_SMS))
        assertEquals("拍", ElderGuard.tileBadge(ElderGuard.ACTION_CAMERA))
    }

    @Test
    fun `磁贴过滤_家人动作可用时保留且不改顺序`() {
        val out = ElderGuard.normalizeTiles(
            listOf("com.tencent.mm", ElderGuard.ACTION_FAMILY, "com.not.installed", ElderGuard.ACTION_FAMILY),
            installedPkgs = setOf("com.tencent.mm"),
            availableActions = setOf(ElderGuard.ACTION_FAMILY),
        )
        assertEquals(listOf("com.tencent.mm", ElderGuard.ACTION_FAMILY), out)
    }

    @Test
    fun `发短信不在默认磁贴_但仍可手动添加`() {
        // v0.3.1：短信退出默认首页（易误触），保留为可选项
        assertTrue(ElderGuard.ACTION_SMS !in ElderGuard.DEFAULT_TILES)
        assertTrue(ElderGuard.ACTION_SMS in ElderGuard.ACTION_KEYS)
        assertEquals("发短信", ElderGuard.tileLabel(ElderGuard.ACTION_SMS) { "不该调用" })
        assertEquals("信", ElderGuard.tileBadge(ElderGuard.ACTION_SMS))
    }

    @Test
    fun `v0_7_7_换头像文件名带时间戳且过滤特殊字符`() {
        val a = ElderFamily.avatarFileName("m1abc", 1_700_000_000_000L)
        val b = ElderFamily.avatarFileName("m1abc", 1_700_000_000_001L)
        assertEquals("avatar_m1abc_1700000000000.png", a)
        assertTrue(a != b) // 每次换照片文件名不同，界面才会重新解码刷新
        assertEquals("avatar_family_1.png", ElderFamily.avatarFileName("", 1L))
        assertEquals("avatar_phone86138_2.png", ElderFamily.avatarFileName("phone:+86 138", 2L))
        assertTrue(a.endsWith(".png"))
    }
}
