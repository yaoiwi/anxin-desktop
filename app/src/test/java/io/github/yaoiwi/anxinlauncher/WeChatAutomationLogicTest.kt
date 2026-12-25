package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.1：微信自动找人的页面识别纯逻辑（标题 / 「+」 / 底部入口 / 无结果提示） */
class WeChatAutomationLogicTest {

    @Test
    fun `聊天标题允许多人数后缀_不做前缀误配`() {
        assertTrue(WeChatUiLogic.matchesChatTitle("妈妈", "妈妈"))
        assertTrue(WeChatUiLogic.matchesChatTitle(" 妈妈 ", "妈妈"))
        assertTrue(WeChatUiLogic.matchesChatTitle("妈妈(2)", "妈妈"))
        assertTrue(WeChatUiLogic.matchesChatTitle("妈妈（3）", "妈妈"))
        assertFalse(WeChatUiLogic.matchesChatTitle("妈妈群", "妈妈"))
        assertFalse(WeChatUiLogic.matchesChatTitle("大女儿", "女儿"))
        assertFalse(WeChatUiLogic.matchesChatTitle("", "妈妈"))
        assertFalse(WeChatUiLogic.matchesChatTitle("妈妈", "  "))
        assertTrue(WeChatUiLogic.matchesContactName("老妈(1)", "老妈"))
        assertFalse(WeChatUiLogic.matchesContactName("老妈的朋友", "老妈"))
    }

    @Test
    fun `加号按钮识别覆盖常见文案_不误伤相册等其他入口`() {
        assertTrue(WeChatUiLogic.isAttachButton("+", null))
        assertTrue(WeChatUiLogic.isAttachButton(null, "+"))
        assertTrue(WeChatUiLogic.isAttachButton(null, "更多功能按钮"))
        assertTrue(WeChatUiLogic.isAttachButton(null, "更多"))
        assertTrue(WeChatUiLogic.isAttachButton("更多选项", null))
        assertFalse(WeChatUiLogic.isAttachButton("相册", null))
        assertFalse(WeChatUiLogic.isAttachButton(null, "更多功能按钮 已展开"))
        assertFalse(WeChatUiLogic.isAttachButton(null, null))
    }

    @Test
    fun `底部主入口与搜索无结果提示只认明确文案`() {
        assertTrue(WeChatUiLogic.isMainTabLabel("微信"))
        assertTrue(WeChatUiLogic.isMainTabLabel("通讯录"))
        assertTrue(WeChatUiLogic.isMainTabLabel(" 发现 "))
        assertTrue(WeChatUiLogic.isMainTabLabel("我"))
        assertFalse(WeChatUiLogic.isMainTabLabel("朋友圈"))
        assertFalse(WeChatUiLogic.isMainTabLabel(null))

        assertTrue(WeChatUiLogic.hasNoResultHint(listOf("没有找到相关的联系人")))
        assertTrue(WeChatUiLogic.hasNoResultHint(listOf("搜索", "无搜索结果")))
        assertTrue(WeChatUiLogic.hasNoResultHint(listOf("未找到相关结果")))
        // 聊天消息里出现泛泛的「没有找到」不能被当成搜索无结果，避免提前换名字/误报
        assertFalse(WeChatUiLogic.hasNoResultHint(listOf("我刚才没有找到钥匙")))
        assertFalse(WeChatUiLogic.hasNoResultHint(listOf("妈妈", "微信语音")))
    }

    @Test
    fun `页面返回按钮只认明确文案`() {
        assertTrue(WeChatUiLogic.isBackButton(null, "返回"))
        assertTrue(WeChatUiLogic.isBackButton("返回", null))
        assertTrue(WeChatUiLogic.isBackButton(null, " 返回 "))
        assertTrue(WeChatUiLogic.isBackButton(null, "Back"))
        assertTrue(WeChatUiLogic.isBackButton("转到上一层级", null))
        assertFalse(WeChatUiLogic.isBackButton("返回首页", null))
        assertFalse(WeChatUiLogic.isBackButton("撤回了一条消息", null))
        assertFalse(WeChatUiLogic.isBackButton(null, null))
    }

    @Test
    fun `系统权限弹窗包名识别`() {
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.android.permissioncontroller"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.google.android.permissioncontroller"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.android.packageinstaller"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.miui.securitycenter"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.lbe.security.miui"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.coloros.securitypermission"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.vivo.permissionmanager"))
        assertTrue(WeChatUiLogic.isPermissionDialogPackage("com.huawei.systemmanager"))
        assertFalse(WeChatUiLogic.isPermissionDialogPackage("com.tencent.mm"))
        assertFalse(WeChatUiLogic.isPermissionDialogPackage("io.github.yaoiwi.anxinlauncher"))
        assertFalse(WeChatUiLogic.isPermissionDialogPackage(null))
        assertFalse(WeChatUiLogic.isPermissionDialogPackage(""))
    }
}
