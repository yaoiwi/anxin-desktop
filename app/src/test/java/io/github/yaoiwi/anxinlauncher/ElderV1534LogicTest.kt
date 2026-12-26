package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.34：收款码启动参数直达——微信收款码直达收付款页后只点一次「二维码收款」，支付宝 scheme 双入口兜底 */
class ElderV1534LogicTest {

    @Test
    fun wxReceive_reusesOfflineWalletShortcut_andStillNeedsOneTap() {
        // 微信扫一扫、付款码、收款码共用同一套 App Shortcuts 启动参数；收款码直达的是「收付款」聚合页
        assertTrue(ElderQrUiLogic.usesWxOfflineWalletShortcut(ElderGuard.ACTION_WX_PAY))
        assertTrue(ElderQrUiLogic.usesWxOfflineWalletShortcut(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.usesWxOfflineWalletShortcut(ElderGuard.ACTION_WX_SCAN))
        assertFalse(ElderQrUiLogic.usesWxOfflineWalletShortcut(ElderGuard.ACTION_ALIPAY_RECEIVE_QR))
        assertEquals("com.tencent.mm.action.BIZSHORTCUT", ElderQrUiLogic.WX_PAY_SHORTCUT_ACTION)
        assertEquals("LauncherUI.Shortcut.LaunchType", ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_EXTRA)
        assertEquals("launch_type_offline_wallet", ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_VALUE)

        // 微信没有直达收款码页的公开参数：仍无 scheme，也不允许无障碍未开时只拉起收付款页（付款码）误报直达
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.isPayCode(ElderGuard.ACTION_WX_RECEIVE_QR))
    }

    @Test
    fun wxReceive_phase0_prefersQrReceiveEntryWhenAlreadyInWalletPage() {
        val key = ElderGuard.ACTION_WX_RECEIVE_QR
        val phase0 = ElderQrUiLogic.stepCandidates(key, 0)
        assertEquals("二维码收款", phase0.first())
        // 参数被忽略回到微信首页时仍保留原路入口
        assertTrue("我" in phase0)
        assertEquals("二维码收款", ElderQrUiLogic.chooseStep(key, 0, setOf("收付款", "向商家付款", "二维码收款", "群收款")))
        assertEquals("我", ElderQrUiLogic.chooseStep(key, 0, setOf("微信", "通讯录", "发现", "我")))
        // 原后续步骤不变
        assertEquals(4, ElderQrUiLogic.stepCount(key))
        assertEquals("收付款", ElderQrUiLogic.chooseStep(key, 2, setOf("服务", "收付款")))
        assertEquals("二维码收款", ElderQrUiLogic.chooseStep(key, 3, setOf("收付款", "二维码收款")))
    }

    @Test
    fun wxReceive_clickQrReceiveEntryDoesNotAdvanceOrClaimSuccessEarly() {
        val key = ElderGuard.ACTION_WX_RECEIVE_QR
        // 点「二维码收款」入口后原地等待页面校验（不是立刻算完成），没跳转会再点
        assertEquals(0, ElderQrUiLogic.phaseAfterClick(key, 0, "二维码收款"))
        assertEquals(3, ElderQrUiLogic.phaseAfterClick(key, 3, "二维码收款"))
        // 旧路径的「我」仍正常推进
        assertEquals(1, ElderQrUiLogic.phaseAfterClick(key, 0, "我"))
        assertEquals(2, ElderQrUiLogic.phaseAfterClick(key, 1, "服务"))
        assertEquals(3, ElderQrUiLogic.phaseAfterClick(key, 2, "收付款"))
    }

    @Test
    fun wxReceive_targetMarkers_excludeWalletEntry_requireReceivePageCopy() {
        val key = ElderGuard.ACTION_WX_RECEIVE_QR
        val markers = ElderQrUiLogic.doneMarkers(key)
        assertFalse(markers.any { it == "二维码收款" })
        assertTrue(markers.contains("保存收款码"))
        assertTrue(markers.contains("设置金额"))

        // 收付款聚合页（默认付款码）只有入口文案「二维码收款」，不能判到收款码页
        assertFalse(
            ElderQrUiLogic.isAtTarget(
                key,
                listOf("收付款", "向商家付款", "二维码收款", "群收款", "面对面红包"),
            ),
        )
        // 付款码页文案仍不能误判
        assertFalse(ElderQrUiLogic.isAtTarget(key, listOf("向商家付款", "付款码", "使用零钱")))
        // 真正的二维码收款页才判到达
        assertTrue(ElderQrUiLogic.isAtTarget(key, listOf("二维码收款", "保存收款码")))
        assertTrue(ElderQrUiLogic.isAtTarget(key, listOf("二维码收款", "设置金额", "收款小账本")))
        // 旧版按钮文案「保存图片」兼容
        assertTrue(ElderQrUiLogic.isAtTarget(key, listOf("二维码收款", "保存图片")))
    }

    @Test
    fun alipayDirectUris_haveSecondSchemeFallbackWithSameModuleIds() {
        // 主入口语义不变
        assertTrue(ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_RECEIVE_QR)!!.contains("saId=20000123"))
        assertTrue(ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_PAY)!!.contains("saId=20000056"))
        assertTrue(ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_SCAN)!!.contains("saId=10000007"))

        // 备用入口必须和主入口指向同一个功能，且使用另一种支付宝 scheme
        val receiveAlt = ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_ALIPAY_RECEIVE_QR).single()
        assertTrue(receiveAlt.startsWith("alipayqr://"))
        assertTrue(receiveAlt.contains("saId=20000123"))
        assertFalse(receiveAlt.contains("20000056"))

        val payAlt = ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_ALIPAY_PAY).single()
        assertTrue(payAlt.startsWith("alipayqr://"))
        assertTrue(payAlt.contains("saId=20000056"))

        val scanAlt = ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_ALIPAY_SCAN).single()
        assertTrue(scanAlt.startsWith("alipays://"))
        assertTrue(scanAlt.contains("saId=10000007"))

        // 微信入口没有 scheme 备用（走启动参数）
        assertTrue(ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_WX_RECEIVE_QR).isEmpty())
        assertTrue(ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_WX_PAY).isEmpty())
        assertTrue(ElderQrUiLogic.directUriFallbacks(ElderGuard.ACTION_WX_SCAN).isEmpty())
    }

    @Test
    fun wxReceive_messages_warnNotToShowPayCode() {
        val timeout = ElderQrUiLogic.timeoutMessage(ElderGuard.ACTION_WX_RECEIVE_QR)
        assertTrue(timeout.contains("二维码收款"))
        assertTrue(timeout.contains("付款码"))
        assertTrue(ElderQrUiLogic.successMessage(ElderGuard.ACTION_WX_RECEIVE_QR).contains("收款码"))
    }
}
