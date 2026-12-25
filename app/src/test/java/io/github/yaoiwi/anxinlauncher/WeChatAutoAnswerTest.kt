package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.4.1 微信来电自动接听判定：只接家人、绝不碰挂断按钮 */
class WeChatAutoAnswerTest {

    private fun screen(vararg texts: String): List<String> = texts.toList()

    @Test
    fun `来电页出现接听按钮才算来电`() {
        // 来电页同时有接听与挂断按钮
        assertTrue(WeChatUiLogic.isIncomingCall(screen("妈妈", "接听", "挂断")))
        assertTrue(WeChatUiLogic.isIncomingCall(screen("妈妈", "视频接听")))
        // 呼叫中页面（自己拨出）不算来电
        assertFalse(WeChatUiLogic.isIncomingCall(screen("妈妈", "正在呼叫…", "挂断")))
        assertFalse(WeChatUiLogic.isIncomingCall(screen("妈妈", "等待对方接受", "取消呼叫")))
        // 没有接听按钮不算
        assertFalse(WeChatUiLogic.isIncomingCall(screen("妈妈", "聊天中")))
    }

    @Test
    fun `仅家人来电才自动接听`() {
        val names = listOf("大女儿", "老伴儿")
        assertTrue(WeChatUiLogic.shouldAutoAnswer(screen("大女儿", "接听", "挂断"), names))
        assertTrue(WeChatUiLogic.shouldAutoAnswer(screen("微信备注名优先于姓名", "语音接听"), listOf("微信备注名优先于姓名")))
        // 非家人来电：不代接
        assertFalse(WeChatUiLogic.shouldAutoAnswer(screen("陌生推销", "接听", "挂断"), names))
        // 名字部分匹配不算（避免同前缀的陌生人被误接）
        assertFalse(WeChatUiLogic.shouldAutoAnswer(screen("大女儿推销员", "接听"), names))
        // 家人列表为空：整体关闭
        assertFalse(WeChatUiLogic.shouldAutoAnswer(screen("大女儿", "接听"), emptyList()))
    }

    @Test
    fun `挂断与提醒按钮不在代点名单里`() {
        // 防御性断言： decline 词绝不能进 ANSWER_LABELS
        WeChatUiLogic.DECLINE_LABELS.forEach { d ->
            assertTrue("「$d」不应出现在接听名单", d !in WeChatUiLogic.ANSWER_LABELS)
        }
        // 挂断按钮出现时即便匹配家人也不满足接听判定之外的需求（isInCall 用它判断呼叫中）
        assertTrue(WeChatUiLogic.isInCall(screen("正在呼叫", "挂断")))
    }
}
