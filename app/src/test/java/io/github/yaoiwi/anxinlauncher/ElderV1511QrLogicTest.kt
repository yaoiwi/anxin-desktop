package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.11 微信扫一扫修复纯逻辑单测：菜单识别、取景页确认、右上角「+」与菜单项区域过滤 */
class ElderV1511QrLogicTest {
    private val w = 1080
    private val h = 2400

    @Test
    fun `微信加号菜单必须同时有发起群聊与添加朋友或收付款`() {
        assertTrue(ElderQrUiLogic.isWxPlusMenuOpen(listOf("发起群聊", "添加朋友", "扫一扫", "收付款")))
        assertTrue(ElderQrUiLogic.isWxPlusMenuOpen(listOf("发起群聊", "收付款", "我的二维码", " 扫一扫 ")))
        // 只有收付款页标题或聊天里的「发起群聊」四个字不能算菜单展开
        assertFalse(ElderQrUiLogic.isWxPlusMenuOpen(listOf("收付款", "二维码收款", "微信")))
        assertFalse(ElderQrUiLogic.isWxPlusMenuOpen(listOf("发起群聊", "微信", "通讯录", "发现", "我")))
        assertFalse(ElderQrUiLogic.isWxPlusMenuOpen(listOf("添加朋友", "收付款")))
    }

    @Test
    fun `新版取景页靠可点的扫一扫识物或翻译标签识别_发现页不误判`() {
        // 新版扫一扫取景页只有底部模式标签，没有「将二维码」提示文字
        assertTrue(
            ElderQrUiLogic.isWeChatScanPage(
                labels = listOf("扫一扫", "识物", "翻译", "相册"),
                clickableLabels = listOf("扫一扫", "识物", "翻译"),
            ),
        )
        // 经典取景提示仍认
        assertTrue(
            ElderQrUiLogic.isWeChatScanPage(
                labels = listOf("将二维码/条码放入框内，即可自动扫描"),
                clickableLabels = emptyList(),
            ),
        )
        // 发现页列表里有可点「扫一扫」，但没有识物/翻译，绝不能当成已到达取景页
        assertFalse(
            ElderQrUiLogic.isWeChatScanPage(
                labels = listOf("朋友圈", "视频号", "直播", "扫一扫", "摇一摇"),
                clickableLabels = listOf("朋友圈", "视频号", "直播", "扫一扫", "摇一摇"),
            ),
        )
        // 首页聊天列表里碰巧有「识物」字样，但「扫一扫」不可点，也不算到达
        assertFalse(
            ElderQrUiLogic.isWeChatScanPage(
                labels = listOf("微信", "识物", "扫一扫"),
                clickableLabels = listOf("微信"),
            ),
        )
    }

    @Test
    fun `右上角加号区域排除搜索图标正文加号与整栏容器`() {
        // 右上角 + 按钮（约 x 0.88w~0.97w, y 0.04h~0.08h）
        assertTrue(ElderQrUiLogic.isTopRightPlusBounds(950, 110, 1040, 200, w, h))
        // 左侧一点的搜索图标（约 x 0.72w~0.78w）不算
        assertFalse(ElderQrUiLogic.isTopRightPlusBounds(780, 110, 860, 200, w, h))
        // 横跨顶部的整条标题栏容器不算
        assertFalse(ElderQrUiLogic.isTopRightPlusBounds(0, 90, 1080, 260, w, h))
        // 聊天正文中间的「+」不算
        assertFalse(ElderQrUiLogic.isTopRightPlusBounds(980, 900, 1060, 980, w, h))
    }

    @Test
    fun `菜单项区域过滤假节点与底部同名行`() {
        // 0×0 未布局节点与整页容器一律排除
        assertFalse(ElderQrUiLogic.isValidTargetBounds(0, 0, 0, 0, w, h))
        assertFalse(ElderQrUiLogic.isValidTargetBounds(0, 0, w, h, w, h))
        assertFalse(ElderQrUiLogic.isValidTargetBounds(200, 2400, 500, 2550, w, h))

        // 菜单项文字（右上偏中）通过
        assertTrue(ElderQrUiLogic.isPlusMenuItemBounds(720, 520, 920, 600, w, h))
        // 底部 tab 或更靠下的同名行不算弹出菜单项
        assertFalse(ElderQrUiLogic.isPlusMenuItemBounds(700, 1700, 950, 1800, w, h))
    }

    @Test
    fun `旧步骤接口保持兼容_phaseAfterClick点后进入确认而非立即结束`() {
        val scan = ElderGuard.ACTION_WX_SCAN
        assertEquals(2, ElderQrUiLogic.phaseAfterClick(scan, 1, "扫一扫"))
        assertEquals(2, ElderQrUiLogic.stepCount(scan))
        // directUri 仍不走不稳定的 weixin://dl/scan
        assertEquals(null, ElderQrUiLogic.directUri(scan))
    }
}
