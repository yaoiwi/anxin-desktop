package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.12.2 纯逻辑单测：微信扫一扫不再依赖不稳定的 scheme，改为正常启动微信后由无障碍点按 */
class ElderV122LogicTest {
    @Test
    fun `微信扫一扫不再使用weixin scheme`() {
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_SCAN))
        assertFalse(ElderQrUiLogic.canOpenWithoutAccessibility(ElderGuard.ACTION_WX_SCAN))
        // 收款码本来就没有 scheme，保持一致
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_RECEIVE_QR))
        // 支付宝两个入口仍走 scheme
        assertFalse(ElderQrUiLogic.packageOf(ElderGuard.ACTION_WX_SCAN).isNullOrEmpty())
    }
}
