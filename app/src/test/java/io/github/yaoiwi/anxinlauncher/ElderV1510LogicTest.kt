package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.10：「打电话」内置通讯录 + 拨号键盘纯逻辑 */
class ElderV1510LogicTest {

    private fun person(name: String, phone: String, photo: String = "") =
        ElderCallPerson(id = name + phone, name = name, phone = phone, photoUri = photo)

    @Test
    fun `磁贴入口决定初始页_打电话进联系人_大字拨号进键盘`() {
        assertEquals(ElderCallTab.CONTACTS, ElderCallContactsLogic.initialTabForTile(ElderGuard.ACTION_DIAL))
        assertEquals(ElderCallTab.DIALPAD, ElderCallContactsLogic.initialTabForTile(ElderGuard.ACTION_DIALPAD))
    }

    @Test
    fun `清洗去重_格式化号码并去重_非法号码剔除_空名给默认`() {
        val out = ElderCallContactsLogic.cleanPeople(
            listOf(
                person(" 张三 ", "138-0013-8000", " content://photo/1 "),
                person("重号张三", "13800138000"),
                person("", "010 1234 5678"),
                person("太短", "12"),
                person("空号", ""),
            ),
        )
        assertEquals(2, out.size)
        assertEquals("张三", out[0].name)
        assertEquals("13800138000", out[0].phone)
        assertEquals("content://photo/1", out[0].photoUri)
        assertEquals(ElderFamily.DEFAULT_NAME, out[1].name)
    }

    @Test
    fun `搜索匹配姓名或号码数字_忽略空格横线与大小写`() {
        val list = listOf(person("李医生", "13912345678"), person("Aunt Mary", "020 8888 6666"))
        assertEquals(1, ElderCallContactsLogic.filterAndSort(list, "李医", emptyList()).size)
        assertEquals(1, ElderCallContactsLogic.filterAndSort(list, "aunt m", emptyList()).size)
        assertEquals(1, ElderCallContactsLogic.filterAndSort(list, "139 1234", emptyList()).size)
        assertEquals(1, ElderCallContactsLogic.filterAndSort(list, "8888-6666", emptyList()).size)
        assertTrue(ElderCallContactsLogic.filterAndSort(list, "  ", emptyList()).size == 2)
        assertTrue(ElderCallContactsLogic.filterAndSort(list, "不存在", emptyList()).isEmpty())
    }

    @Test
    fun `排序置顶在最前且按置顶先后_其余非置顶排后面`() {
        val list = listOf(
            person("王五", "13800000003"),
            person("赵六", "13800000004"),
            person("张三", "13800000001"),
            person("李四", "13800000002"),
        )
        val sorted = ElderCallContactsLogic.filterAndSort(
            list,
            "",
            listOf("138-0000-0004", "13800000003", "13800000004"),
        )
        assertEquals(listOf("13800000004", "13800000003"), sorted.take(2).map { it.phone })
        assertEquals(4, sorted.size)
        val rest = sorted.drop(2).map { it.phone }
        assertTrue(rest.toSet() == setOf("13800000001", "13800000002"))
    }

    @Test
    fun `置顶编码往返_去重去非法并封顶_新增置顶幂等切换`() {
        val raw = listOf(" 138-0013-8000 ", "13800138000", "abc", "", "+86 10086") +
            (1..30).map { "139000000${it.toString().padStart(2, '0')}" }
        val clean = ElderCallContactsLogic.sanitizePins(raw)
        assertEquals(ElderCallContactsLogic.MAX_PINNED, clean.size)
        assertEquals("13800138000", clean.first())
        assertEquals(clean, ElderCallContactsLogic.decodePins(ElderCallContactsLogic.encodePins(clean)))
        assertTrue(ElderCallContactsLogic.decodePins(null).isEmpty())
        assertTrue(ElderCallContactsLogic.decodePins("  \n ").isEmpty())

        val pinnedOnce = ElderCallContactsLogic.withPinned(listOf("13700000000"), "13600136000")
        val pinnedTwice = ElderCallContactsLogic.withPinned(pinnedOnce, "13600136000")
        assertEquals(pinnedOnce, pinnedTwice)
        assertEquals(listOf("13600136000", "13700000000"), pinnedOnce)

        val toggledOff = ElderCallContactsLogic.togglePin(pinnedOnce, "13600136000")
        assertFalse(toggledOff.contains("13600136000"))
        assertEquals(listOf("13700000000"), toggledOff)
        assertEquals(pinnedOnce, ElderCallContactsLogic.togglePin(listOf("13700000000"), "13600136000"))
    }

    @Test
    fun `设为桌面家人状态_区分已存在已满非法与可添加`() {
        val family = listOf(FamilyContact(id = "1", name = "儿子", phone = "13800138000"))
        assertEquals(
            ElderCallContactsLogic.FamilyAddState.ALREADY_ADDED,
            ElderCallContactsLogic.familyAddState(family, "138-0013-8000"),
        )
        assertEquals(
            ElderCallContactsLogic.FamilyAddState.INVALID_PHONE,
            ElderCallContactsLogic.familyAddState(family, "1"),
        )
        assertEquals(
            ElderCallContactsLogic.FamilyAddState.READY,
            ElderCallContactsLogic.familyAddState(family, "13900139000"),
        )
        val full = (1..ElderFamily.MAX_CONTACTS).map {
            FamilyContact(id = "$it", name = "家人$it", phone = "1390000000$it")
        }
        assertEquals(
            ElderCallContactsLogic.FamilyAddState.FULL,
            ElderCallContactsLogic.familyAddState(full, "13800138001"),
        )
        assertEquals("设为桌面家人", ElderCallContactsLogic.familyAddButtonText(ElderCallContactsLogic.FamilyAddState.READY))
    }
}
