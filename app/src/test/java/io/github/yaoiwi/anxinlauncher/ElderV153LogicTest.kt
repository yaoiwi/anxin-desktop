package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test

class ElderV153LogicTest {

    private val family = listOf(
        FamilyContact("a", "大女儿", "13800138000"),
        FamilyContact("b", "儿子", "13900139000"),
        FamilyContact("c", "二女儿", "13700137000"),
        FamilyContact("d", "老伴", "13600136000"),
        FamilyContact("e", "侄子", "13500135000"),
    )

    // ===== 5. 紧急短信接收人指定与回退 =====

    @Test
    fun sosRecipients_defaultUsesFirstThreeValidPhones() {
        val list = family + FamilyContact("bad", "坏号", "abc")
        assertEquals(
            listOf("13800138000", "13900139000", "13700137000"),
            ElderSosSms.recipients(list),
        )
    }

    @Test
    fun sosRecipients_explicitIdsUseSelectionOrderAndCapAtThree() {
        assertEquals(
            listOf("13600136000", "13800138000", "13500135000"),
            ElderSosSms.recipients(family, "d,a,e"),
        )
        // 去重、忽略不存在的 id、封顶 3 位
        val clean = ElderSosSms.sanitizeRecipientIds(listOf("b", "b", "ghost", "c", "d", "e"), family)
        assertEquals(listOf("b", "c", "d"), clean)
        assertEquals("d,b", ElderSosSms.formatRecipientIds(listOf("d", "b")))
        assertEquals(listOf("d", "b"), ElderSosSms.parseRecipientIds("d,b"))
    }

    @Test
    fun sosRecipients_fallsBackSafelyWhenSelectionEmptyOrInvalid() {
        // 未指定（空串）→ 默认前 3 位
        assertEquals(listOf("13800138000", "13900139000", "13700137000"), ElderSosSms.recipients(family, ""))
        // 指定的联系人后来被删了 → 回落默认前 3 位，而不是发不出去
        assertEquals(listOf("13800138000", "13900139000", "13700137000"), ElderSosSms.recipients(family, "ghost"))
        // 部分勾选有效 → 只发给有效勾选者
        assertEquals(listOf("13600136000"), ElderSosSms.recipients(family, "d,ghost"))
        // 勾了但手机号非法 → 回落默认
        val noPhone = listOf(FamilyContact("x", "坏号", "abc"))
        assertTrue(ElderSosSms.recipients(noPhone, "x").isEmpty())
    }

    @Test
    fun sosRecipientSummary_describesDefaultAndCustom() {
        assertTrue(ElderSosSms.recipientSummary(family, "").contains("默认发排序前 3 位"))
        assertTrue(ElderSosSms.recipientSummary(family, "b,a").contains("已指定 2 位：儿子、大女儿"))
        assertTrue(ElderSosSms.recipientSummary(emptyList(), "").contains("还没添加家人"))
    }

    // ===== 1. 求助页短信状态与权限提示 =====

    @Test
    fun sosInitialStatus_distinguishesOffNoPermissionNoTargetsAndSending() {
        val off = ElderSosSms.initialStatus(autoSmsEnabled = false, permissionGranted = true, targetCount = 0)
        assertFalse(off.isError)
        assertTrue(off.text.contains("未开启"))

        val noPerm = ElderSosSms.initialStatus(autoSmsEnabled = true, permissionGranted = false, targetCount = 2)
        assertTrue(noPerm.isError)
        assertTrue(noPerm.text.contains("权限未允许"))

        val noTargets = ElderSosSms.initialStatus(autoSmsEnabled = true, permissionGranted = true, targetCount = 0)
        assertTrue(noTargets.isError)
        assertTrue(noTargets.text.contains("手机号"))

        val sending = ElderSosSms.initialStatus(autoSmsEnabled = true, permissionGranted = true, targetCount = 3)
        assertFalse(sending.isError)
        assertTrue(sending.text.contains("3 位"))
    }

    @Test
    fun sosAfterResultsStatus_neverOverclaimsDelivery() {
        val ok = ElderSosSms.afterResultsStatus(3, 3, 0)
        assertFalse(ok.isError)
        assertTrue(ok.text.contains("已尝试给 3 位"))
        assertTrue(ok.text.contains("拨打电话确认"))

        val partial = ElderSosSms.afterResultsStatus(3, 2, 1)
        assertTrue(partial.isError)
        assertTrue(partial.text.contains("2/3"))

        val allFail = ElderSosSms.afterResultsStatus(2, 0, 2)
        assertTrue(allFail.isError)
        assertTrue(allFail.text.contains("未能发出"))

        // 超时标记存在表示仍有未确认项，须提示可能未发出；全部确认（无 timedOut）才报已提交
        assertTrue(ElderSosSms.afterResultsStatus(3, 3, 0, timedOut = true).isError)
        assertFalse(ElderSosSms.afterResultsStatus(3, 3, 0).isError)
    }

    @Test
    fun homeWarnings_flagsSosSmsPermissionLossWithDedicatedTarget() {
        val w = ElderHomeWarnings.serviceWarnings(
            needsWeChatHelper = false,
            accessibilityEnabledInSettings = false,
            accessibilityConnected = false,
            remoteSmsOn = false,
            notificationAccess = true,
            sosSmsOn = true,
            smsPermissionGranted = false,
        )
        assertEquals(1, w.size)
        assertEquals(ElderHomeWarnings.TARGET_SMS_PERMISSION, w[0].target)

        // 权限正常或开关没开时不提示
        assertTrue(
            ElderHomeWarnings.serviceWarnings(false, false, false, false, true, sosSmsOn = true, smsPermissionGranted = true).isEmpty()
        )
        assertTrue(
            ElderHomeWarnings.serviceWarnings(false, false, false, false, true, sosSmsOn = false, smsPermissionGranted = false).isEmpty()
        )
    }

    @Test
    fun familyChecklist_listsSosPermissionOnlyWhenSosEnabled() {
        val base = ElderHealthCheck.Input(
            permissionGranted = 6, permissionTotal = 6,
            keepAlive = ElderKeepAlive.Status(
                isDefaultHome = true, batteryIgnored = true,
                backgroundRestricted = false, notificationsOn = true,
            ),
            accessibilityOn = true,
            wechatInstalled = true, wechatVersion = "8.0.50",
            lastBackupAtMs = 1_800_000_000_000L, hasBackupData = true,
            pinEnabled = true, wizardDone = true, nowMs = 1_800_000_000_000L,
            sosSmsOn = true, sosSmsPermissionGranted = false,
        )
        val cl = buildFamilyChecklist(base, contactCount = 2, canOpenDialer = true)
        val item = cl.recommended.firstOrNull { it.key == "sosSms" }
        assertTrue(item != null && !item.ok && item.actionLabel == "去允许")
        assertEquals(1, cl.recPendingCount)

        val okCl = buildFamilyChecklist(base.copy(sosSmsPermissionGranted = true), 2, true)
        assertTrue(okCl.recommended.first { it.key == "sosSms" }.ok)
        assertEquals(0, okCl.recPendingCount)

        val offCl = buildFamilyChecklist(base.copy(sosSmsOn = false), 2, true)
        assertTrue(offCl.recommended.none { it.key == "sosSms" })
    }

    @Test
    fun backup_roundTripsSosRecipientIdsAndLegacyDefaultsEmpty() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_FAMILY),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = family,
            prefs = ElderBackup.PrefsSnapshot(sosAutoSms = true, sosRecipientIds = "c,a"),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-26").toString())!!
        assertEquals("c,a", parsed.prefs.sosRecipientIds)
        assertEquals(listOf("13700137000", "13800138000"), ElderSosSms.recipients(parsed.family, parsed.prefs.sosRecipientIds))

        val legacy = ElderBackup.parse(
            JSONObject().put("type", ElderBackup.BACKUP_TYPE).put("version", 8).toString()
        )!!
        assertEquals("", legacy.prefs.sosRecipientIds)
    }

    // ===== 2. 微信自动拨号失败兜底规则 =====

    @Test
    fun wxFailureNotice_showsOnlyFreshUndismissedFailure() {
        val t0 = 1_800_000_000_000L
        assertTrue(WxDialFailureLogic.shouldShowNotice(t0, 0L, t0 + 3_000L))
        // 已点掉这条提示后不再弹
        assertFalse(WxDialFailureLogic.shouldShowNotice(t0, t0, t0 + 4_000L))
        // 超过有效期不弹旧失败
        assertFalse(WxDialFailureLogic.shouldShowNotice(t0, 0L, t0 + WxDialFailureLogic.NOTICE_MAX_AGE_MS + 1L))
        assertFalse(WxDialFailureLogic.shouldShowNotice(0L, 0L, t0))
    }

    @Test
    fun wxFailurePullHome_pullsOnlyFromWeChatOrHomeNotOtherApps() {
        assertTrue(WxDialFailureLogic.shouldPullHomeAfterFailure("com.tencent.mm", "own", "com.tencent.mm"))
        assertTrue(WxDialFailureLogic.shouldPullHomeAfterFailure("own", "own", "com.tencent.mm"))
        assertTrue(WxDialFailureLogic.shouldPullHomeAfterFailure(null, "own", "com.tencent.mm"))
        assertFalse(WxDialFailureLogic.shouldPullHomeAfterFailure("com.ss.android.ugc.aweme", "own", "com.tencent.mm"))
    }

    // ===== 4. 首屏半截磁贴露出高度计算 =====

    @Test
    fun peekHeight_keepsViewportWhenAllFitsOrNaturalPeekExists() {
        val rows = listOf(0f to 132f, 146f to 278f, 292f to 424f, 438f to 570f)
        // 全部放得下：不收缩
        assertEquals(600f, ElderStartScreenLogic.peekViewportHeightDp(600f, rows), 0.01f)
        // 视口 340：第 3 行 top=292，露出 48dp（36%）在 22%~86% 区间内 → 原样保留
        assertEquals(340f, ElderStartScreenLogic.peekViewportHeightDp(340f, rows), 0.01f)
    }

    @Test
    fun peekHeight_snapsFlushSliverToPreviousRowBottomOrShowsHalfRow() {
        val rows = listOf(0f to 132f, 146f to 278f, 292f to 424f)
        // 视口 302：第 3 行 top=292，只露出 10dp（<22%）→ 对齐到上一行底 278（不再叠加底部提示胶囊）
        assertEquals(278f, ElderStartScreenLogic.peekViewportHeightDp(302f, rows), 0.01f)
        // 视口 418：第 3 行几乎排满到底（露 126/132 ≈ 95% > 86%）→ 收到露出 55% 行高
        assertEquals(292f + 0.55f * 132f, ElderStartScreenLogic.peekViewportHeightDp(418f, rows), 0.01f)
        // 首行就几乎排满且后续还有内容时不产生负高度
        val out = ElderStartScreenLogic.peekViewportHeightDp(400f, listOf(0f to 200f, 210f to 410f, 420f to 620f))
        assertTrue(out > 0f)
    }
}
