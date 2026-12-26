package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.32：MIUI 双开系统选择框自动点选逻辑 + 微信扫一扫启动参数直达 */
class ElderV1532LogicTest {

    @Test
    fun miuiResolver_windowDetection() {
        assertTrue(ElderDualResolverLogic.isMiuiResolverWindow("com.miui.securitycore"))
        // 类名线索兜底（个别版本/窗口读取拿不到包名时）
        assertTrue(ElderDualResolverLogic.isMiuiResolverWindow(null, "com.miui.xspace.ui.activity.XSpaceResolveActivity"))
        assertFalse(ElderDualResolverLogic.isMiuiResolverWindow("com.tencent.mm"))
        assertFalse(ElderDualResolverLogic.isMiuiResolverWindow("com.tencent.mm", "com.tencent.mm.ui.LauncherUI"))
        assertFalse(ElderDualResolverLogic.isMiuiResolverWindow(null))
    }

    @Test
    fun pickLabel_choosesRememberedSpaceOnlyOnExactText() {
        val visible = listOf("请选择要使用的应用", "微信", "原始应用", "双开应用", "取消")
        assertEquals("双开应用", ElderDualResolverLogic.pickLabel(visible, wantDual = true))
        assertEquals("原始应用", ElderDualResolverLogic.pickLabel(visible, wantDual = false))
    }

    @Test
    fun pickLabel_acceptsVendorVariants() {
        assertEquals(
            "双开应用",
            ElderDualResolverLogic.pickLabel(listOf("主应用", "双开应用"), wantDual = true),
        )
        assertEquals(
            "主应用",
            ElderDualResolverLogic.pickLabel(listOf("主应用", "双开应用"), wantDual = false),
        )
        assertEquals(
            "分身应用",
            ElderDualResolverLogic.pickLabel(listOf("原始应用", "分身应用"), wantDual = true),
        )
        assertEquals(
            "原始应用",
            ElderDualResolverLogic.pickLabel(listOf("原始应用", "分身"), wantDual = false),
        )
    }

    @Test
    fun pickLabel_returnsNullWhenNotReadyOrUnrelatedDialog() {
        // 银行/权限等其它安全弹窗里出现「应用」字样时不能误点
        assertNull(ElderDualResolverLogic.pickLabel(listOf("请选择要使用的应用", "微信", "取消"), wantDual = true))
        assertNull(ElderDualResolverLogic.pickLabel(emptyList(), wantDual = false))
        assertNull(ElderDualResolverLogic.pickLabel(listOf("微信", "允许", "拒绝"), wantDual = false))
    }

    @Test
    fun pickWindowIsShortAndPositive() {
        assertTrue(ElderDualResolverLogic.PICK_WINDOW_MS in 3_000L..15_000L)
        assertTrue(ElderDualResolverLogic.PICK_TICK_MS in 100L..1_000L)
    }

    @Test
    fun wechatScanDirectEntry_usesShortcutExtraNotBrokenScheme() {
        // weixin://dl/scan 仍不采用（真机会卡加载页）
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_SCAN))
        // 但微信扫一扫现在有「启动参数直达」，无需无障碍也能打开
        assertEquals("LauncherUI.From.Scaner.Shortcut", ElderQrUiLogic.WX_SCAN_SHORTCUT_EXTRA)
        assertTrue(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_WX_SCAN))
        assertTrue(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_ALIPAY_SCAN))
        assertTrue(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_ALIPAY_RECEIVE_QR))
        // 微信收款码仍依赖无障碍步骤
        assertFalse(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.hasDirectEntry(ElderGuard.ACTION_DIAL))
    }
}
