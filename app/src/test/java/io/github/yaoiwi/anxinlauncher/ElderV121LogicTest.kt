package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.12.1 纯逻辑单测：微信扫一扫步骤修复、收款码不误停付款码页、支付宝可脱离无障碍直达 */
class ElderV121LogicTest {
    @Test
    fun `微信扫一扫_先找扫一扫_没有就点加号再点扫一扫`() {
        val scan = ElderGuard.ACTION_WX_SCAN
        // 首页若有「扫一扫」直接点；没有则点右上角「+」或它的无障碍描述
        assertEquals("扫一扫", ElderQrUiLogic.chooseStep(scan, 0, setOf("微信", "扫一扫", "发现", "我")))
        assertEquals("+", ElderQrUiLogic.chooseStep(scan, 0, setOf("微信", "+", "发现", "我")))
        assertEquals("更多功能按钮", ElderQrUiLogic.chooseStep(scan, 0, setOf("微信", "更多功能按钮")))
        // 弹出菜单后只点「扫一扫」
        assertEquals("扫一扫", ElderQrUiLogic.chooseStep(scan, 1, setOf("扫一扫", "发起群聊", "添加朋友")))
        assertEquals(2, ElderQrUiLogic.stepCount(scan))
    }

    @Test
    fun `微信扫一扫_点到扫一扫即完成_点加号进入下一步`() {
        val scan = ElderGuard.ACTION_WX_SCAN
        // 首页点了「+」→ 进入菜单阶段，仍需再点「扫一扫」
        assertEquals(1, ElderQrUiLogic.phaseAfterClick(scan, 0, "+"))
        assertEquals(1, ElderQrUiLogic.phaseAfterClick(scan, 0, "更多功能按钮"))
        // 无论首页还是菜单里点到「扫一扫」都直接完成，不再回头找「+」
        assertEquals(2, ElderQrUiLogic.phaseAfterClick(scan, 0, "扫一扫"))
        assertEquals(2, ElderQrUiLogic.phaseAfterClick(scan, 1, "扫一扫"))
        // 其他任务的步骤照常 +1
        assertEquals(1, ElderQrUiLogic.phaseAfterClick(ElderGuard.ACTION_WX_RECEIVE_QR, 0, "我"))
    }

    @Test
    fun `收款码到页判定不包含付款码文案`() {
        // 收付款页会同时出现「向商家付款」；不能因此提前停手把付款码当收款码
        assertFalse(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_RECEIVE_QR, listOf("收付款", "向商家付款", "使用零钱")))
        assertTrue(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_RECEIVE_QR, listOf("二维码收款", "保存图片")))
        assertFalse(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_ALIPAY_RECEIVE_QR, listOf("收付款", "向商家付钱")))
        assertTrue(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_ALIPAY_RECEIVE_QR, listOf("二维码收款")))
    }

    @Test
    fun `扫一扫到页判定与无障碍依赖区分`() {
        // 首页只有「扫一扫」按钮时不算到达；取景框提示出现才算
        assertFalse(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_SCAN, listOf("微信", "扫一扫", "+")))
        assertTrue(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_SCAN, listOf("将二维码/条码放入框内，即可自动扫描")))
        assertTrue(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_WX_SCAN, listOf("相册", "轻触照亮")))

        // 支付宝两个入口有可靠 scheme，无障碍没开也能直达；微信两个入口仍靠无障碍
        assertTrue(ElderQrUiLogic.canOpenWithoutAccessibility(ElderGuard.ACTION_ALIPAY_SCAN))
        assertTrue(ElderQrUiLogic.canOpenWithoutAccessibility(ElderGuard.ACTION_ALIPAY_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.canOpenWithoutAccessibility(ElderGuard.ACTION_WX_SCAN))
        assertFalse(ElderQrUiLogic.canOpenWithoutAccessibility(ElderGuard.ACTION_WX_RECEIVE_QR))
    }
}
