package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.33：微信 / 支付宝付款码磁贴——启动参数 / scheme 直达、只监看不自动点按 */
class ElderV1533LogicTest {

    @Test
    fun payActions_registeredWithLabelsAndBadges() {
        assertEquals("微信付款码", ElderGuard.tileLabel(ElderGuard.ACTION_WX_PAY) { "x" })
        assertEquals("支付宝付款码", ElderGuard.tileLabel(ElderGuard.ACTION_ALIPAY_PAY) { "x" })
        assertEquals("付", ElderGuard.tileBadge(ElderGuard.ACTION_WX_PAY))
        assertEquals("付", ElderGuard.tileBadge(ElderGuard.ACTION_ALIPAY_PAY))
        assertTrue(ElderGuard.isQrAction(ElderGuard.ACTION_WX_PAY))
        assertTrue(ElderGuard.isQrAction(ElderGuard.ACTION_ALIPAY_PAY))
        assertTrue(ElderGuard.ACTION_WX_PAY in ElderGuard.ACTION_KEYS)
        assertTrue(ElderGuard.ACTION_ALIPAY_PAY in ElderGuard.ACTION_KEYS)
        // 付款码是可手动添加的动作，但不进入默认六项
        assertFalse(ElderGuard.ACTION_WX_PAY in ElderGuard.DEFAULT_TILES)
        assertFalse(ElderGuard.ACTION_ALIPAY_PAY in ElderGuard.DEFAULT_TILES)
        // 手绘线条图标，不映射到 Lawnicons 系统动作
        assertNull(ElderLawnicons.forSystemAction(ElderGuard.ACTION_WX_PAY))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_PAY))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_ALIPAY_PAY))
        // 大小混排里和扫一扫/收款码一样占宽条
        assertEquals(ElderStartScreenLogic.SPAN_WIDE, ElderStartScreenLogic.defaultSpanFor(ElderGuard.ACTION_WX_PAY))
        assertEquals(ElderStartScreenLogic.SPAN_WIDE, ElderStartScreenLogic.defaultSpanFor(ElderGuard.ACTION_ALIPAY_PAY))
    }

    @Test
    fun directEntries_payCodeUsesStableShortcutAndScheme() {
        // 支付宝付款码与收款码严格区分：20000056 只能用于付款码
        val alipayPay = ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_PAY)!!
        assertTrue(alipayPay.contains("saId=20000056"))
        val alipayReceive = ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_RECEIVE_QR)!!
        assertTrue(alipayReceive.contains("saId=20000123"))
        assertFalse(alipayReceive.contains("20000056"))
        // 微信付款码不走会失效的 scheme，改走微信 App Shortcuts 同款启动参数
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_PAY))
        assertEquals("com.tencent.mm.action.BIZSHORTCUT", ElderQrUiLogic.WX_PAY_SHORTCUT_ACTION)
        assertEquals("LauncherUI.Shortcut.LaunchType", ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_EXTRA)
        assertEquals("launch_type_offline_wallet", ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_VALUE)

        // 两个付款码都无需无障碍即可打开
        assertTrue(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_WX_PAY))
        assertTrue(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_ALIPAY_PAY))
        // 微信收款码仍只靠无障碍步骤
        assertFalse(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_RECEIVE_QR))

        assertEquals(ElderQrUiLogic.WECHAT_PKG, ElderQrUiLogic.packageOf(ElderGuard.ACTION_WX_PAY))
        assertEquals(ElderQrUiLogic.ALIPAY_PKG, ElderQrUiLogic.packageOf(ElderGuard.ACTION_ALIPAY_PAY))
    }

    @Test
    fun payCode_neverAutoClicksPaymentUi() {
        for (key in listOf(ElderGuard.ACTION_WX_PAY, ElderGuard.ACTION_ALIPAY_PAY)) {
            assertTrue(ElderQrUiLogic.isPayCode(key))
            assertEquals(0, ElderQrUiLogic.stepCount(key))
            assertTrue(ElderQrUiLogic.stepCandidates(key, 0).isEmpty())
            assertTrue(ElderQrUiLogic.stepCandidates(key, 1).isEmpty())
            // 到达标记：付款码专属文案
            val markers = ElderQrUiLogic.doneMarkers(key)
            assertTrue(markers.isNotEmpty())
            assertTrue(markers.any { it.contains("付款") || it.contains("商家") })
            assertTrue(ElderQrUiLogic.isAtTarget(key, listOf("向商家付款", "付款码")))
            assertFalse(ElderQrUiLogic.isAtTarget(key, listOf("微信", "通讯录", "发现", "我")))
            assertTrue(ElderQrUiLogic.successMessage(key).contains("付款码"))
            assertTrue(ElderQrUiLogic.successMessage(key).contains("金额"))
            assertTrue(ElderQrUiLogic.timeoutMessage(key).contains("收付款"))
        }
        // 收款码到达标记不能被付款码文案误触发（反之亦然）
        assertFalse(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_RECEIVE_QR, listOf("向商家付款", "付款码")))
        assertFalse(ElderQrUiLogic.isPayCode(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.isPayCode(ElderGuard.ACTION_WX_SCAN))
    }

    @Test
    fun payCode_tileHelperAndWarnings() {
        // 微信付款码纳入「微信通话助手」依赖提示（到达监看与提示需要无障碍）
        assertTrue(ElderHomeWarnings.needsWeChatHelper(listOf(ElderGuard.ACTION_WX_PAY)))
        assertFalse(ElderHomeWarnings.needsWeChatHelper(listOf(ElderGuard.ACTION_ALIPAY_PAY)))
    }
}
