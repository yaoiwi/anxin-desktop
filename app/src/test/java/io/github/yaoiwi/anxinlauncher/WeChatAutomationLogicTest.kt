package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `v0_7_4_搜索分区标题识别_带计数与未知分组`() {
        assertEquals(WeChatUiLogic.SECTION_CONTACTS, WeChatUiLogic.sectionKindOf("联系人"))
        assertEquals(WeChatUiLogic.SECTION_CONTACTS, WeChatUiLogic.sectionKindOf(" 联系人 "))
        assertEquals(WeChatUiLogic.SECTION_CONTACTS, WeChatUiLogic.sectionKindOf("联系人(3)"))
        assertEquals(WeChatUiLogic.SECTION_CONTACTS, WeChatUiLogic.sectionKindOf("联系人（12）"))
        assertEquals(WeChatUiLogic.SECTION_OTHER, WeChatUiLogic.sectionKindOf("聊天记录"))
        assertEquals(WeChatUiLogic.SECTION_OTHER, WeChatUiLogic.sectionKindOf("聊天记录 8"))
        assertEquals(WeChatUiLogic.SECTION_OTHER, WeChatUiLogic.sectionKindOf("群聊"))
        assertEquals(WeChatUiLogic.SECTION_OTHER, WeChatUiLogic.sectionKindOf("公众号"))
        // 普通联系人名/未知分组不归入任何已知分区，仍走原有「取最靠上」逻辑
        assertNull(WeChatUiLogic.sectionKindOf("妈妈"))
        assertNull(WeChatUiLogic.sectionKindOf(""))
        assertNull(WeChatUiLogic.sectionKindOf(null))
    }

    @Test
    fun `v0_7_4_搜索结果优先联系人分区_只在非联系人分区时不点`() {
        // 联系人分区在聊天记录下面也能认出来
        val cands = listOf(
            WeChatUiLogic.ContactCandidate(top = 500, section = WeChatUiLogic.SECTION_OTHER),
            WeChatUiLogic.ContactCandidate(top = 900, section = WeChatUiLogic.SECTION_CONTACTS),
        )
        assertEquals(1, WeChatUiLogic.chooseContactCandidateIndex(cands))
        // 同属联系人分区取最靠上
        val two = listOf(
            WeChatUiLogic.ContactCandidate(top = 900, section = WeChatUiLogic.SECTION_CONTACTS),
            WeChatUiLogic.ContactCandidate(top = 400, section = WeChatUiLogic.SECTION_CONTACTS),
        )
        assertEquals(1, WeChatUiLogic.chooseContactCandidateIndex(two))
        // 只在聊天记录/群聊等分区：宁可不点，避免拨错人
        val onlyOther = listOf(
            WeChatUiLogic.ContactCandidate(top = 400, section = WeChatUiLogic.SECTION_OTHER),
            WeChatUiLogic.ContactCandidate(top = 700, section = WeChatUiLogic.SECTION_OTHER),
        )
        assertNull(WeChatUiLogic.chooseContactCandidateIndex(onlyOther))
        // 识别不到分区（老版本/改版）：保持原行为取最靠上
        val unknown = listOf(
            WeChatUiLogic.ContactCandidate(top = 600, section = null),
            WeChatUiLogic.ContactCandidate(top = 300, section = null),
        )
        assertEquals(1, WeChatUiLogic.chooseContactCandidateIndex(unknown))
        // 同时有联系人分区与未知候选：优先联系人分区
        val mixed = listOf(
            WeChatUiLogic.ContactCandidate(top = 200, section = null),
            WeChatUiLogic.ContactCandidate(top = 500, section = WeChatUiLogic.SECTION_CONTACTS),
        )
        assertEquals(1, WeChatUiLogic.chooseContactCandidateIndex(mixed))
        assertNull(WeChatUiLogic.chooseContactCandidateIndex(emptyList()))
    }

    @Test
    fun `v0_7_4_二级弹层出现后排除已点过的旧菜单项`() {
        val targets = listOf(
            WeChatUiLogic.MenuTarget("视频通话", "[700,1500][900,1600]"),
            WeChatUiLogic.MenuTarget("视频通话", "[200,900][500,1000]"),
        )
        // 排除上次点过的旧面板项，只剩二级弹层里的新项
        val fresh = WeChatUiLogic.filterFreshMenuTargets(
            targets, "视频通话", "[700,1500][900,1600]",
        )
        assertEquals(listOf(WeChatUiLogic.MenuTarget("视频通话", "[200,900][500,1000]")), fresh)
        // 文案不同（如语音模式找「语音通话」）不过滤
        assertEquals(2, WeChatUiLogic.filterFreshMenuTargets(targets, "语音通话", "[700,1500][900,1600]").size)
        // 没有上次点击记录时全部保留
        assertEquals(2, WeChatUiLogic.filterFreshMenuTargets(targets, null, null).size)
        // 唯一候选就是上次点过的位置 → 过滤为空（上层据此等待/恢复，不再重复点旧项）
        val onlyOld = listOf(WeChatUiLogic.MenuTarget("视频通话", "[700,1500][900,1600]"))
        assertTrue(WeChatUiLogic.filterFreshMenuTargets(onlyOld, "视频通话", "[700,1500][900,1600]").isEmpty())
    }

    @Test
    fun `v0_7_5_搜索入口可容忍非精确占位文案`() {
        assertTrue(WeChatUiLogic.matchesSearchEntryLoose("搜索", null))
        assertTrue(WeChatUiLogic.matchesSearchEntryLoose("搜索内容", null))
        assertTrue(WeChatUiLogic.matchesSearchEntryLoose(" 搜索聊天记录 ", null))
        assertTrue(WeChatUiLogic.matchesSearchEntryLoose(null, "点这里搜索"))
        assertFalse(WeChatUiLogic.matchesSearchEntryLoose("微信", "通讯录"))
        assertFalse(WeChatUiLogic.matchesSearchEntryLoose(null, null))
        assertFalse(WeChatUiLogic.matchesSearchEntryLoose("", ""))
    }

    @Test
    fun `v0_7_5_搜索页提交项识别_不把正文误判成搜索`() {
        assertTrue(WeChatUiLogic.isSearchSubmitLabel("搜索「妈妈」", "妈妈"))
        assertTrue(WeChatUiLogic.isSearchSubmitLabel("搜索“妈妈”", "妈妈"))
        assertTrue(WeChatUiLogic.isSearchSubmitLabel("搜索 妈妈", "妈妈"))
        assertTrue(WeChatUiLogic.isSearchSubmitLabel("搜索妈妈", "妈妈"))
        assertFalse(WeChatUiLogic.isSearchSubmitLabel("搜索", "妈妈"))
        assertFalse(WeChatUiLogic.isSearchSubmitLabel("聊天记录里提到妈妈", "妈妈"))
        assertFalse(WeChatUiLogic.isSearchSubmitLabel("搜索公众号", "妈妈"))
        assertFalse(WeChatUiLogic.isSearchSubmitLabel(null, "妈妈"))
        assertFalse(WeChatUiLogic.isSearchSubmitLabel("搜索妈妈", "  "))
    }

    @Test
    fun `v0_7_5_最常使用等标题不再当成非联系人分区拦截`() {
        assertNull(WeChatUiLogic.sectionKindOf("最常使用"))
        assertNull(WeChatUiLogic.sectionKindOf("搜索指定内容"))
        assertEquals(WeChatUiLogic.SECTION_OTHER, WeChatUiLogic.sectionKindOf("聊天记录"))
        assertEquals(WeChatUiLogic.SECTION_CONTACTS, WeChatUiLogic.sectionKindOf("联系人"))
    }

    @Test
    fun `v0_7_5_无障碍服务组件类名保持微信兼容值`() {
        assertEquals(
            "com.google.android.accessibility.selecttospeak.SelectToSpeakService",
            WeChatCallLauncher.ACCESSIBILITY_SERVICE_CLASS,
        )
        assertTrue(WeChatCallLauncher.ACCESSIBILITY_SERVICE_CLASS.endsWith("SelectToSpeakService"))
    }

    @Test
    fun `v0_7_5_拨出中识别覆盖更多微信提示文案`() {
        assertTrue(WeChatUiLogic.isInCall(listOf("等待对方接听")))
        assertTrue(WeChatUiLogic.isInCall(listOf("正在等待对方接受邀请")))
        assertTrue(WeChatUiLogic.isInCall(listOf("邀请对方中")))
        assertTrue(WeChatUiLogic.isInCall(listOf("对方忙线中")))
        assertTrue(WeChatUiLogic.isInCall(listOf("正在呼叫")))
        assertFalse(WeChatUiLogic.isInCall(listOf("语音通话", "视频通话")))
    }

    @Test
    fun `v0_7_6_附件面板识别_通话入口或至少两个常见入口`() {
        // 出现通话入口即认为「+」面板已展开
        assertTrue(WeChatUiLogic.isAttachPanelOpen(setOf("视频通话")))
        assertTrue(WeChatUiLogic.isAttachPanelOpen(setOf("语音通话", "相册")))
        // 或同时出现两个面板常见入口（新版微信把语音收在「视频通话」里时的面板）
        assertTrue(WeChatUiLogic.isAttachPanelOpen(setOf("相册", "拍摄", "位置")))
        assertTrue(WeChatUiLogic.isAttachPanelOpen(setOf("文件", "音乐")))
        // 单个通用词不算，避免聊天记录里出现「文件」「转账」被误判成面板已开
        assertFalse(WeChatUiLogic.isAttachPanelOpen(emptySet()))
        assertFalse(WeChatUiLogic.isAttachPanelOpen(setOf("文件")))
        assertFalse(WeChatUiLogic.isAttachPanelOpen(setOf("相册")))
        assertFalse(WeChatUiLogic.isAttachPanelOpen(setOf("聊天记录", "转账给我")))
    }
}
