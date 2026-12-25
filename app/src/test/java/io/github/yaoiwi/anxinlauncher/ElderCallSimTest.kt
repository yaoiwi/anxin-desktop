package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.7.3：双卡默认电话卡选择纯逻辑 */
class ElderCallSimTest {
    private val sim1 = ElderCallSim.Account(id = "1", subId = 1, slotIndex = 0)
    private val sim2 = ElderCallSim.Account(id = "2", subId = 2, slotIndex = 1)

    @Test
    fun `解析账户ID为订阅ID_非数字返回空`() {
        assertEquals(1, ElderCallSim.parseSubId("1"))
        assertEquals(12, ElderCallSim.parseSubId(" 12 "))
        assertNull(ElderCallSim.parseSubId("SIM1"))
        assertNull(ElderCallSim.parseSubId("-1"))
        assertNull(ElderCallSim.parseSubId(""))
    }

    @Test
    fun `系统默认通话卡优先于其他依据`() {
        val sel = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = "2",
            userSelectedId = "1",
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
        )
        assertEquals("2", sel?.accountId)
        assertEquals(1, sel?.slotIndex)
        assertEquals("系统默认通话卡", sel?.source)
    }

    @Test
    fun `默认通话卡为空时依次回落到已选卡与默认语音卡`() {
        val userSel = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = null,
            userSelectedId = "2",
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
        )
        assertEquals("2", userSel?.accountId)
        assertEquals("系统已选通话卡", userSel?.source)

        val voice = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = null,
            userSelectedId = null,
            defaultVoiceSubId = 1,
            defaultDataSubId = 2,
        )
        assertEquals("1", voice?.accountId)
        assertEquals("系统默认语音卡", voice?.source)
    }

    @Test
    fun `系统未设通话卡时回落到默认流量卡与第一个可用卡`() {
        val data = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = null,
            userSelectedId = null,
            defaultVoiceSubId = null,
            defaultDataSubId = 2,
        )
        assertEquals("2", data?.accountId)
        assertEquals("系统默认流量卡", data?.source)

        // 传反顺序，仍按卡槽 0 取第一张
        val first = ElderCallSim.pickDefault(
            accounts = listOf(sim2, sim1),
            defaultOutgoingId = null,
            userSelectedId = null,
            defaultVoiceSubId = null,
            defaultDataSubId = null,
        )
        assertEquals("1", first?.accountId)
        assertEquals(0, first?.slotIndex)
        assertEquals("首个可用电话卡（系统未设默认卡）", first?.source)
    }

    @Test
    fun `唯一电话卡直接使用_无卡返回空`() {
        val only = ElderCallSim.pickDefault(
            accounts = listOf(sim2),
            defaultOutgoingId = null,
            userSelectedId = null,
            defaultVoiceSubId = null,
            defaultDataSubId = null,
        )
        assertEquals("2", only?.accountId)
        assertEquals("唯一电话卡", only?.source)

        assertNull(
            ElderCallSim.pickDefault(
                accounts = emptyList(),
                defaultOutgoingId = "1",
                userSelectedId = null,
                defaultVoiceSubId = 1,
                defaultDataSubId = 1,
            )
        )
    }

    @Test
    fun `卡槽标签与空值说明`() {
        assertEquals("卡1", ElderCallSim.cardLabel(0))
        assertEquals("卡2", ElderCallSim.cardLabel(1))
        assertEquals("默认卡", ElderCallSim.cardLabel(null))
        assertEquals("默认卡", ElderCallSim.cardLabel(-1))
    }

    @Test
    fun `应用内指定卡槽优先于系统默认卡`() {
        // 系统默认是卡1，但子女在设置里指定了卡2 → 必须用卡2
        val picked2 = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = "1",
            userSelectedId = "1",
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
            preferredSlot = 1,
        )
        assertEquals("2", picked2?.accountId)
        assertEquals(1, picked2?.slotIndex)
        assertEquals("应用内指定", picked2?.source)

        val picked1 = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = "2",
            userSelectedId = "2",
            defaultVoiceSubId = 2,
            defaultDataSubId = 2,
            preferredSlot = 0,
        )
        assertEquals("1", picked1?.accountId)
        assertEquals(0, picked1?.slotIndex)
        assertEquals("应用内指定", picked1?.source)
    }

    @Test
    fun `指定卡槽没插卡或跟随系统时回落到系统默认卡`() {
        // 指定卡2但只有卡1：回落到系统默认通话卡，保证能拨出
        val fallback = ElderCallSim.pickDefault(
            accounts = listOf(sim1),
            defaultOutgoingId = "1",
            userSelectedId = null,
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
            preferredSlot = 1,
        )
        assertEquals("1", fallback?.accountId)
        assertEquals("系统默认通话卡", fallback?.source)

        // 指定卡2但卡2账户没有卡槽信息（slotIndex=null）：不误选，回落系统默认
        val unknownSlot = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2.copy(slotIndex = null)),
            defaultOutgoingId = "1",
            userSelectedId = null,
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
            preferredSlot = 1,
        )
        assertEquals("1", unknownSlot?.accountId)
        assertEquals("系统默认通话卡", unknownSlot?.source)

        // -1 / null 表示跟随系统：保持原有优先级
        val follow = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = "2",
            userSelectedId = null,
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
            preferredSlot = null,
        )
        assertEquals("2", follow?.accountId)
        assertEquals("系统默认通话卡", follow?.source)

        val followNeg = ElderCallSim.pickDefault(
            accounts = listOf(sim1, sim2),
            defaultOutgoingId = "2",
            userSelectedId = null,
            defaultVoiceSubId = 1,
            defaultDataSubId = 1,
            preferredSlot = -1,
        )
        assertEquals("2", followNeg?.accountId)
        assertEquals("系统默认通话卡", followNeg?.source)
    }
}
