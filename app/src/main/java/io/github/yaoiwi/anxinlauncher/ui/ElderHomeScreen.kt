package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderBattery
import io.github.yaoiwi.anxinlauncher.ElderBatteryWatch
import io.github.yaoiwi.anxinlauncher.ElderBrightness
import io.github.yaoiwi.anxinlauncher.ElderCallTab
import io.github.yaoiwi.anxinlauncher.ElderDualAppLogic
import io.github.yaoiwi.anxinlauncher.ElderCallSim
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderHomeWarnings
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderLog
import io.github.yaoiwi.anxinlauncher.ElderLunar
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderMissedCalls
import io.github.yaoiwi.anxinlauncher.ElderMissedReminders
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderReminders
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsActivity
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.ElderTorch
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.MissedCall
import io.github.yaoiwi.anxinlauncher.PackageLaunchTarget
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WeChatCallMode
import io.github.yaoiwi.anxinlauncher.WxDialFailureLogic
import io.github.yaoiwi.anxinlauncher.launchPackageTarget
import io.github.yaoiwi.anxinlauncher.queryLaunchableApps
import io.github.yaoiwi.anxinlauncher.queryPackageLaunchTargets
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}


/** v0.10.0：打开子女设置并直达某个面板（未完成向导时由设置页跳到对应步骤） */
private fun openSettingsPanel(context: Context, panel: String) {
    try {
        context.startActivity(
            Intent(context, ElderSettingsActivity::class.java)
                .putExtra(ElderGuard.EXTRA_SETTINGS_PANEL, panel)
        )
    } catch (_: Throwable) {
        toast(context, "打不开子女设置，请再试一次")
    }
}

/** v0.5.5：报时失败时明确提示原因，不再静默无声 */
private fun speakTime(context: Context, nowMillis: Long) {
    ElderSpeech.speak(context, ElderSpeech.timeAnnouncement(nowMillis)) { reason ->
        Toast.makeText(context, "报时失败：$reason", Toast.LENGTH_LONG).show()
    }
}

private enum class HomeOverlay {
    NONE, FAMILY, SOS, WX_CALL, INFO_CARD, NIGHT,
    MISSED, CALL,
}

/** 内置动作与名称解析（与 PackageManager 打交道，放 UI 层，纯过滤逻辑在 ElderGuard 单测） */
internal fun elderTileLabel(context: Context, key: String): String =
    ElderGuard.tileLabel(key) { pkg ->
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }
    }

private fun launchElderTile(context: Context, key: String) {
    val intent: Intent = when (key) {
        ElderGuard.ACTION_DIAL -> Intent(Intent.ACTION_DIAL, "tel:".toUri())
        ElderGuard.ACTION_SMS -> Intent(Intent.ACTION_SENDTO, "smsto:".toUri())
        ElderGuard.ACTION_CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        else -> context.packageManager.getLaunchIntentForPackage(key)
            ?: Intent(Intent.ACTION_VIEW).apply { setPackage(key) }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // v0.7.3：「打电话」磁贴也沿用系统默认电话卡，避免双卡弹窗
    if (key == ElderGuard.ACTION_DIAL) {
        ElderCallSim.applyDefaultSim(context, intent)
        // v0.12.0：从桌面打开拨号盘也记一次，挂断后自动回桌面
        io.github.yaoiwi.anxinlauncher.ElderCallReturn.markLaunchedFromHome(context)
    }
    val pm = context.packageManager
    val canOpen = try { intent.resolveActivity(pm) != null } catch (_: Exception) { true }
    if (!canOpen) {
        Toast.makeText(context, "这个应用暂时打不开，请联系子女", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "找不到对应的应用，请联系子女", Toast.LENGTH_SHORT).show()
    } catch (t: Throwable) {
        Toast.makeText(context, "打开失败：${t.message ?: "未知原因"}", Toast.LENGTH_SHORT).show()
    }
}

/** 返回原桌面：直接拉起另一个 HOME 桌面 Activity；找不到就跳系统默认应用设置页。绝不锁死。 */
internal fun returnToOriginalLauncher(context: Context) {
    val pm = context.packageManager
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val candidates: List<Pair<String, String>> = try {
        pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY).map {
            it.activityInfo.packageName to it.activityInfo.name
        }
    } catch (_: Exception) { emptyList() }
    val fallback = ElderGuard.pickFallbackLauncher(candidates, context.packageName)
    if (fallback != null) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setComponent(ComponentName(fallback.first, fallback.second))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Toast.makeText(context, "已回到原桌面；若不再使用长辈桌面，可在系统「默认桌面」里更换", Toast.LENGTH_LONG).show()
            return
        } catch (_: Throwable) { /* 回落到系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun ElderHomeScreen(
    configuredTiles: List<String>,
    tileLabels: Map<String, String>,
    tileColors: Map<String, Int>,
    fontTier: Int,
    darkMode: Boolean,
    homeStyle: Int,
    refreshTick: Int,
    onRefreshTiles: () -> Unit,
    crashNotice: String? = null,
    onCrashNoticeDismiss: () -> Unit = {},
) {
    val context = LocalContext.current
    val familyStore = remember { ElderFamilyStore(context) }
    val tileStore = remember { ElderTileStore(context) }
    val prefs = remember { ElderPrefs(context) }
    var overlay by remember { mutableStateOf(HomeOverlay.NONE) }
    var callInitialTab by remember { mutableStateOf(ElderCallTab.CONTACTS) }
    var contacts by remember { mutableStateOf<List<FamilyContact>>(emptyList()) }
    var missedCalls by remember { mutableStateOf<List<MissedCall>>(emptyList()) }
    var cardEditKey by remember { mutableStateOf<String?>(null) }
    var wxGuide by remember { mutableStateOf<Pair<String, WeChatCallMode>?>(null) }
    // v0.15.3：求助页自动短信状态（初始 + 基带回执异步更新）与微信自动拨号失败常驻提示
    var sosSmsStatus by remember { mutableStateOf<ElderSosSms.SosSmsStatus?>(null) }
    var wxFailNoticeAt by remember { mutableLongStateOf(0L) }

    // v0.15.31：由每秒轮询偏好改为「首帧检查 + 偏好变更事件」，无障碍服务写入失败状态时立即弹出
    val refreshWxFailNotice: () -> Unit = {
        try {
            val at = prefs.wxDialFailureAtMs
            wxFailNoticeAt = if (WxDialFailureLogic.shouldShowNotice(
                    at, prefs.wxDialFailureDismissedAtMs, System.currentTimeMillis(),
                )
            ) at else 0L
        } catch (_: Throwable) {}
    }
    LaunchedEffect(Unit) { refreshWxFailNotice() }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ElderPrefs.KEY_WX_DIAL_FAILURE_AT || key == ElderPrefs.KEY_WX_DIAL_FAILURE_DISMISSED) {
                refreshWxFailNotice()
            }
        }
        prefs.registerPrefsListener(listener)
        onDispose { prefs.unregisterPrefsListener(listener) }
    }

    DisposableEffect(Unit) {
        ElderSosSms.onStatusUpdate = { st -> sosSmsStatus = st }
        onDispose { ElderSosSms.onStatusUpdate = null }
    }
    var qrGuideKey by remember { mutableStateOf<String?>(null) }
    // v0.7.9：二级页「添加联系人」直接复用家人管理弹窗；设置过 PIN 时先验证
    var showFamilyEdit by remember { mutableStateOf(false) }
    var showFamilyPin by remember { mutableStateOf(false) }
    // v0.8.0：首页长按卡片编辑前先验证 PIN（设置过 PIN 且不在 5 分钟免密期时）
    var pendingEditKey by remember { mutableStateOf<String?>(null) }
    var showEditPin by remember { mutableStateOf(false) }
    // v0.13.0：上次崩溃提示条点开后，用运行日志弹窗展示记录（不用再进子女设置）
    var showCrashLog by remember { mutableStateOf(false) }
    // v0.10.0：安装后第一次进入桌面，先提醒子女把「权限」和「保活」配好（只弹一次）
    var showFirstRun by remember {
        mutableStateOf(ElderKeepAlive.shouldPromptFirstRun(prefs.setupWizardDone, prefs.firstRunPromptShown))
    }

    // v0.7.0：Windows 磁贴主题下，二级页面（家人 / 微信 / 求助 / 信息卡 / 未接来电 / 打电话通讯录与拨号盘）同步使用磁贴色块
    val wpTiles = ElderHomeStyle.clamp(homeStyle) == ElderHomeStyle.WINDOWS

    val openOverlay: (HomeOverlay) -> Unit = { target ->
        contacts = if (target == HomeOverlay.NONE) emptyList() else familyStore.load()
        if (target == HomeOverlay.MISSED) {
            val seen = prefs.missedSeenAtMs
            missedCalls = ElderMissedCalls.query(context, seen)
            prefs.missedSeenAtMs = System.currentTimeMillis()
        }
        overlay = target
    }
    val closeOverlay = {
        overlay = HomeOverlay.NONE
        sosSmsStatus = null
        onRefreshTiles()
    }
    // v0.7.3：双卡拨号沿用系统默认电话卡。首次在双卡机上拨号时说明并申请一次「读取电话状态」；
    // 无论允许与否都继续拨号（拒绝时回落到系统原有选卡流程），之后不再重复打扰。
    var pendingDial by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pendingDialClosesOverlay by remember { mutableStateOf(false) }
    val simPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingDial
        pendingDial = null
        ElderLog.log(context, "CALLSIM", "电话状态授权结果 granted=$granted；${ElderCallSim.describeForLog(context)}")
        if (pending != null) {
            if (!granted) {
                Toast.makeText(context, "未允许读取电话状态，双卡可能仍会询问用哪张卡", Toast.LENGTH_SHORT).show()
            }
            if (pending.first.isEmpty()) {
                launchElderTile(context, ElderGuard.ACTION_DIAL)
            } else {
                val ok = dialPhone(context, pending.first, pending.second)
                if (ok && pendingDialClosesOverlay) closeOverlay()
            }
        }
        pendingDialClosesOverlay = false
    }
    val startDial: (String, Boolean, Boolean) -> Unit = { number, direct, closeAfter ->
        if (ElderCallSim.mayNeedPermission(context) && !prefs.simPermissionPrompted) {
            prefs.simPermissionPrompted = true
            pendingDial = number to direct
            pendingDialClosesOverlay = closeAfter
            simPermissionLauncher.launch(android.Manifest.permission.READ_PHONE_STATE)
        } else {
            val ok = dialPhone(context, number, direct)
            if (ok && closeAfter) closeOverlay()
        }
    }
    /** 仅作兜底保留：用户在「打电话」页明确点「打开系统拨号盘」时才跳系统空拨号盘 */
    val openSystemDialer: () -> Unit = {
        if (ElderCallSim.mayNeedPermission(context) && !prefs.simPermissionPrompted) {
            prefs.simPermissionPrompted = true
            pendingDial = "" to prefs.directDial
            pendingDialClosesOverlay = false
            simPermissionLauncher.launch(android.Manifest.permission.READ_PHONE_STATE)
        } else {
            launchElderTile(context, ElderGuard.ACTION_DIAL)
        }
    }

    /** v0.6.0 紧急求助入口移到家人页底部：先按需发自动求助短信（含冷却保护），再打开求助页 */
    val openSos: () -> Unit = {
        val family = familyStore.load()
        contacts = family
        val address = try { ElderInfoCardStore(context).load().address } catch (_: Throwable) { "" }
        sosSmsStatus = try {
            ElderSosSms.send(
                context, family, address,
                selectedIdsRaw = prefs.sosRecipientIds,
                autoSmsEnabled = prefs.sosAutoSms,
            )
        } catch (_: Throwable) {
            ElderSosSms.SosSmsStatus("求助短信发送出现异常，请直接点下方家人电话拨打", isError = true)
        }
        openOverlay(HomeOverlay.SOS)
    }

    // v0.7.1：优先用微信备注名搜；没填或与姓名不一致时，搜不到会自动改用家人姓名再搜一次
    val startWx: (FamilyContact, WeChatCallMode) -> Unit = { c, mode ->
        val primary = ElderFamily.wechatSearchName(c)
        val alt = c.name.trim().takeIf { it.isNotEmpty() && it != primary }
        if (WeChatCallLauncher.startCall(context, primary, mode, alt, fallbackPhone = c.phone)) {
            closeOverlay()
        } else {
            wxGuide = primary to mode
        }
    }

    // 长辈页打开时，系统返回键先回到桌面，不直接把桌面退到后台
    BackHandler(enabled = overlay != HomeOverlay.NONE) { closeOverlay() }
    // v0.12.0：已经在桌面时按返回键只提示，不退出（参考银杏 OldLauncher）
    BackHandler(enabled = overlay == HomeOverlay.NONE) {
        Toast.makeText(context, "已经是桌面了", Toast.LENGTH_SHORT).show()
    }

    ElderTheme(dark = darkMode) {
        Box(modifier = Modifier.fillMaxSize().background(ElderBg)) {
            Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                when (overlay) {
                    HomeOverlay.FAMILY -> FamilyOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { startDial(it, prefs.directDial, false) },
                        onOpenSos = openSos,
                        onBack = closeOverlay,
                    )
                    HomeOverlay.SOS -> SosOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        // 紧急求助页强制走拨号盘确认，不受「一键直拨」开关影响，避免误触直接呼出 120/110/119
                        onDial = { startDial(it, false, false) },
                        infoCard = remember { ElderInfoCardStore(context).load() },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        smsStatus = sosSmsStatus,
                        onBack = closeOverlay,
                    )
                    HomeOverlay.INFO_CARD -> InfoCardOverlay(
                        card = remember { ElderInfoCardStore(context).load() },
                        contacts = contacts,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { startDial(it, prefs.directDial, false) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.WX_CALL -> {
                        WxChooserOverlay(
                            contacts = contacts,
                            fontTier = fontTier,
                            wpTiles = wpTiles,
                            onPick = { c, mode -> startWx(c, mode) },
                            onBack = closeOverlay,
                        )
                    }
                    HomeOverlay.NIGHT -> NightLightOverlay(onBack = closeOverlay)
                    HomeOverlay.MISSED -> MissedCallsOverlay(
                        calls = missedCalls,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { startDial(it, prefs.directDial, false) },
                        onMarkRead = {
                            missedCalls = emptyList()
                            prefs.missedSeenAtMs = System.currentTimeMillis()
                            onRefreshTiles()
                            toast(context, "未接来电已全部标记已读")
                        },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.CALL -> CallHubOverlay(
                        initialTab = callInitialTab,
                        fontTier = fontTier,
                        wpTiles = wpTiles,
                        onDial = { number ->
                            startDial(number, prefs.directDial, true)
                        },
                        onOpenSystemDialer = openSystemDialer,
                        onBack = closeOverlay,
                    )
                    HomeOverlay.NONE -> HomeContent(
                        configuredTiles = configuredTiles,
                        tileLabels = tileLabels,
                        tileColors = tileColors,
                        fontTier = fontTier,
                        homeStyle = homeStyle,
                        refreshTick = refreshTick,
                        onOpenFamily = { openOverlay(HomeOverlay.FAMILY) },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        onOpenWx = { openOverlay(HomeOverlay.WX_CALL) },
                        onOpenNight = { openOverlay(HomeOverlay.NIGHT) },
                        onOpenMissed = { openOverlay(HomeOverlay.MISSED) },
                        onOpenCallTab = { targetTab ->
                            callInitialTab = targetTab
                            openOverlay(HomeOverlay.CALL)
                        },
                        onDial = { startDial(it, prefs.directDial, false) },
                        onOpenQrGuide = { key -> qrGuideKey = key },
                        onStartWxPerson = { c, voice ->
                            startWx(c, if (voice) WeChatCallMode.VOICE else WeChatCallMode.VIDEO)
                        },
                        onEditCard = { key ->
                            // v0.13.0：锁定桌面布局后，长按卡片不再进入编辑（防老人误改卡片）
                            if (prefs.lockHomeLayout) {
                                Toast.makeText(
                                    context,
                                    "桌面已锁定。要改卡片，请让子女到「子女设置 → 桌面 → 锁定桌面布局」关闭",
                                    Toast.LENGTH_LONG,
                                ).show()
                            } else if (prefs.needsGate()) {
                                pendingEditKey = key
                                showEditPin = true
                            } else {
                                cardEditKey = key
                            }
                        },
                        onRefreshTiles = onRefreshTiles,
                        crashNotice = crashNotice,
                        onOpenCrashLog = {
                            onCrashNoticeDismiss()
                            showCrashLog = true
                        },
                    )
                }
            }
        }

        // v0.10.0：第一次进入桌面时，提醒子女先做「权限」和「保活」两件事
        if (showFirstRun) {
            val dismissFirstRun: () -> Unit = {
                prefs.firstRunPromptShown = true
                showFirstRun = false
            }
            Dialog(onDismissRequest = dismissFirstRun, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(20.dp),
                ) {
                    Text("第一次使用，请子女帮忙设置", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "为了让老人用着稳定，先完成两件事：\n" +
                            "1. 给权限：按用途允许拨号、未接来电、吃药提醒等；\n" +
                            "2. 做保活：设为默认桌面、忽略电池优化、允许自启动，避免被系统清理。\n\n" +
                            "点下面按钮进入子女设置，向导会一步步带你完成。",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppButton(
                            text = "去设置权限",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                dismissFirstRun()
                                openSettingsPanel(context, ElderGuard.PANEL_PERMISSIONS)
                            },
                        )
                        AppButton(
                            text = "去设置保活",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                dismissFirstRun()
                                openSettingsPanel(context, ElderGuard.PANEL_KEEPALIVE)
                            },
                        )
                        AppButton(text = "稍后再说", modifier = Modifier.fillMaxWidth(), onClick = dismissFirstRun)
                    }
                }
            }
        }

        // v0.15.3：微信自动拨号最终失败后回到桌面展示的大字常驻说明（不自动消失，可一键改打普通电话）
        if (wxFailNoticeAt > 0L) {
            val msg = prefs.wxDialFailureMsg
            val phone = prefs.wxDialFailurePhone
            val contactName = prefs.wxDialFailureContact.ifBlank { "家人" }
            val dismissFail: () -> Unit = {
                prefs.dismissWxDialFailure()
                wxFailNoticeAt = 0L
            }
            Dialog(onDismissRequest = dismissFail, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(22.dp),
                ) {
                    Text("微信电话没打通", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ElderDanger)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "$msg\n\n可以点下面按钮直接打普通电话给「$contactName」，或点「知道了」。",
                        fontSize = 19.sp, lineHeight = 28.sp, color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ElderFamily.isValidPhone(phone)) {
                            AppButton(
                                text = "打普通电话给$contactName",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    dismissFail()
                                    startDial(phone, prefs.directDial, false)
                                },
                            )
                        }
                        AppButton(text = "知道了", modifier = Modifier.fillMaxWidth(), onClick = dismissFail)
                    }
                }
            }
        }

        // 微信无障碍引导弹窗：只有未开启无障碍时出现；也允许「先只打开微信」的降级路径
        val guide = wxGuide
        if (guide != null) {
            val target = guide.first
            val mode = guide.second
            Dialog(onDismissRequest = { wxGuide = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(20.dp),
                ) {
                    Text("给「$target」打微信${mode.label}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "微信没有对外开放直接拨打电话的接口。开启一次「微信通话助手」（系统无障碍服务）后，点卡片就能自动打开微信、找到对方并拨出。",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "开启步骤：\n1. 点下面「去开启微信通话助手」\n2. 在列表找到「安心桌面 · 微信通话助手」，打开开关（从旧版升级后要关一下再重新打开）\n3. 返回安心桌面，再点一次这张卡片即可",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppButton(
                            text = "去开启微信通话助手",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                WeChatCallLauncher.openAccessibilitySettings(context)
                            },
                        )
                        AppButton(
                            text = "先只打开微信（手动找人）",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                closeOverlay()
                                WeChatCallLauncher.openWeChatHome(context)
                            },
                        )
                        AppButton(text = "取消", modifier = Modifier.fillMaxWidth(), onClick = { wxGuide = null })
                    }
                }
            }
        }

        // v0.5.0 收款码/扫一扫无障碍引导弹窗
        val guideKey = qrGuideKey
        if (guideKey != null) {
            val appName = ElderQrLauncher.appName(guideKey)
            ElderHelperGuideDialog(
                title = "开启「${appName}快捷助手」",
                body = "打开「微信通话助手」（系统无障碍服务）后，点「${ElderGuard.tileLabel(guideKey) { it }}」磁贴就能自动找到对应入口，不用在菜单里翻。\n\n只点「我 / 服务 / 收付款 / 二维码收款 / 扫一扫」这类正向入口，绝不碰支付确认、转账或挂断按钮；30 秒内没找到会自动停手。",
                onOpenSettings = {
                    qrGuideKey = null
                    WeChatCallLauncher.openAccessibilitySettings(context)
                },
                onOpenApp = {
                    qrGuideKey = null
                    closeOverlay()
                    ElderQrLauncher.openApp(context, guideKey)
                },
                onDismiss = { qrGuideKey = null },
            )
        }

        // 首页长按卡片 → 编辑 / 排序 / 删除弹窗（直接读写 config.json 并立即刷新桌面）
        val editKey = cardEditKey
        if (editKey != null && editKey in configuredTiles) {
            val idx = configuredTiles.indexOf(editKey)
            val saveNow: (List<String>, Map<String, String>) -> Unit = { t, l ->
                tileStore.save(t, l)
                onRefreshTiles()
            }
            ElderCardEditDialog(
                tileKey = editKey,
                label = elderCardLabel(context, editKey, tileLabels),
                positionIndex = idx,
                totalCount = configuredTiles.size,
                labels = tileLabels,
                onRenameLabel = { newLabel ->
                    saveNow(configuredTiles, ElderGuard.updateTileLabel(tileLabels, editKey, newLabel))
                },
                onEditPersonPhone = { newPhone ->
                    val newKey = ElderGuard.callPersonKey(newPhone)
                    if (newKey == null) "号码需要 3~20 位数字" else {
                        val nextTiles = ElderGuard.replaceTile(configuredTiles, editKey, newKey)
                        val oldName = tileLabels[editKey].orEmpty()
                        val nextLabels = (tileLabels - editKey).let { m ->
                            if (oldName.isNotBlank()) m + (newKey to oldName) else m
                        }
                        saveNow(nextTiles, nextLabels)
                        cardEditKey = newKey
                        null
                    }
                },
                onBindWxPerson = { cid ->
                    // 通用「微信通话」绑定某位家人时默认生成视频专属卡（v0.10.1）；个人语音卡保持语音
                    val voice = ElderGuard.wxPersonTarget(editKey)?.first ?: false
                    val newKey = if (cid == null) {
                        ElderGuard.ACTION_WX_CALL
                    } else ElderGuard.wxPersonKey(voice, cid) ?: editKey
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onReplaceKey = { newKey ->
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onColorChange = { idx ->
                    tileStore.saveColor(editKey, idx)
                    onRefreshTiles()
                },
                spanSize = prefs.tileSpanOverride(editKey),
                onSpanSizeChange = { spVal ->
                    prefs.setTileSpanOverride(editKey, spVal)
                    onRefreshTiles()
                },
                onMove = { delta -> saveNow(ElderGuard.moveTile(configuredTiles, editKey, delta), tileLabels) },
                onDelete = if (configuredTiles.size > 1) {
                    {
                        saveNow(ElderGuard.removeTile(configuredTiles, editKey), tileLabels - editKey)
                        cardEditKey = null
                    }
                } else null,
                onDismiss = { cardEditKey = null },
            )
        }

        // v0.7.9：二级页「添加联系人」→ 复用「管理家人」弹窗；设置 PIN 时先验证
        if (showFamilyEdit) {
            ElderFamilyDialog(
                onDismiss = {
                    showFamilyEdit = false
                    contacts = familyStore.load()
                    onRefreshTiles()
                },
                onCountChanged = { contacts = familyStore.load() },
            )
        }
        if (showFamilyPin) {
            ElderPinVerifyDialog(
                onVerified = {
                    showFamilyPin = false
                    showFamilyEdit = true
                },
                onDismiss = { showFamilyPin = false },
            )
        }
        // v0.8.0：首页长按卡片编辑前的 PIN 验证（同一套失败计数与 5 分钟免密期）
        if (showEditPin) {
            ElderPinVerifyDialog(
                title = "修改卡片前验证子女密码",
                hintText = "输入 PIN 后可改名、调顺序或删除卡片",
                onVerified = {
                    showEditPin = false
                    val key = pendingEditKey
                    pendingEditKey = null
                    if (key != null) cardEditKey = key
                },
                onDismiss = {
                    showEditPin = false
                    pendingEditKey = null
                },
            )
        }
        // v0.13.0：上次意外退出的记录，点提示条后在这里查看（只读本机日志）
        if (showCrashLog) {
            ElderLogDialog(onDismiss = { showCrashLog = false })
        }
    }
}

@Composable
private fun HomeContent(
    configuredTiles: List<String>,
    tileLabels: Map<String, String>,
    tileColors: Map<String, Int>,
    fontTier: Int,
    homeStyle: Int,
    refreshTick: Int,
    onOpenFamily: () -> Unit,
    onOpenInfoCard: () -> Unit,
    onOpenWx: () -> Unit,
    onOpenNight: () -> Unit,
    onOpenMissed: () -> Unit,
    onOpenCallTab: (ElderCallTab) -> Unit,
    onDial: (String) -> Unit,
    onOpenQrGuide: (String) -> Unit,
    onStartWxPerson: (FamilyContact, Boolean) -> Unit,
    onEditCard: (String) -> Unit,
    onRefreshTiles: () -> Unit,
    crashNotice: String? = null,
    onOpenCrashLog: () -> Unit = {},
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // v0.4.3 / v0.5.0 三套磁贴主题：Windows 磁贴 / 简约卡片 / 大字单列
    val style = ElderHomeStyle.clamp(homeStyle)
    val wpStyle = style == ElderHomeStyle.WINDOWS
    val singleStyle = style == ElderHomeStyle.SINGLE
    LaunchedEffect(style) {
        while (true) {
            now = System.currentTimeMillis()
            // Windows 主题每秒刷新以驱动动态轮播；其他主题对齐到下一分钟边界，避免时钟慢十几秒
            delay(if (wpStyle) 1_000L else (60_000L - now % 60_000L + 100L))
        }
    }

    // v0.15.0：顶部天气（免 Key Open-Meteo，按子女设定的固定城市查询；默认关闭，未选城市不显示）
    var weatherReading by remember { mutableStateOf<io.github.yaoiwi.anxinlauncher.ElderWeatherLogic.WeatherReading?>(null) }
    // v0.15.3：三套主题都显示天气；key 加 refreshTick，从设置改完城市回来立即重读缓存。
    // v0.15.31：先读一次缓存立即显示；之后每 60 秒检查（是否真正联网仍由 30 分钟 TTL 与失败退避决定）
    LaunchedEffect(refreshTick) {
        weatherReading = try { io.github.yaoiwi.anxinlauncher.ElderWeather.cachedReading(context) } catch (_: Throwable) { null }
        while (true) {
            try {
                val r = io.github.yaoiwi.anxinlauncher.ElderWeather.refresh(context, force = false)
                weatherReading = r.reading
            } catch (_: Throwable) { /* 断网或异常时保持上一次天气，不打扰老人 */ }
            delay(60_000L)
        }
    }

    // v0.4.2 动态磁贴信息：家人数量、信息卡姓名、下次吃药时间（全部本地读取，不联网；
    // refreshTick 与时钟 tick 变化时重算，从吃药提醒页回来/改配置后立即更新）
    val familyList = remember(refreshTick) { ElderFamilyStore(context).load() }
    val infoCardName = remember(refreshTick) { ElderInfoCardStore(context).load().name }
    val medsAll = remember(refreshTick) { ElderMedsStore(context).load() }
    val remindersAll = remember(refreshTick) { ElderRemindersStore(context).load() }
    val prefs = remember { ElderPrefs(context) }
    // v0.12.0：首页低电量提醒（≤20% 红条 + 语音播报一次，≤10% 再提醒一次）
    var batteryLevel by remember { mutableIntStateOf(-1) }
    var batteryCharging by remember { mutableStateOf(false) }
    var batteryTier by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val app = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                batteryLevel = pct
                batteryCharging = charging
                batteryTier = ElderBattery.tier(pct, charging)
                val announceTier = ElderBatteryWatch.onReading(pct, charging)
                if (announceTier > 0 && pct >= 0) {
                    ElderSpeech.speak(app, ElderBattery.speechText(pct, announceTier))
                }
            }
        }
        try {
            ContextCompat.registerReceiver(
                app, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Throwable) {}
        onDispose {
            try { app.unregisterReceiver(receiver) } catch (_: Throwable) {}
        }
    }
    // v0.12.0：异常才出现的问题提示条（保活没做好时才显示）
    val setupIssues = remember(refreshTick, now / 60_000) {
        try { ElderHomeWarnings.issues(ElderKeepAlive.status(context)) } catch (_: Throwable) { emptyList() }
    }
    // v0.13.0：回桌面时检查助手是否掉线：无障碍（仅当桌面有微信/扫码卡片且系统里确实开启过）、
    // 短信看护的通知使用权；掉线才提示，点一下直达对应系统设置
    var stateTick by remember { mutableIntStateOf(0) }
    var showMissedDialog by remember { mutableStateOf(false) }
    var showTodayDialog by remember { mutableStateOf(false) }
    val todayKey = ElderMissedReminders.todayKey(now)
    val lastUpdateAtMs = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime } catch (_: Throwable) { 0L }
    }
    // v0.15.4：磁盘/系统设置查询按 15~30 秒桶做 remember key，避免 Windows 主题每秒轮询通话记录与偏好文件
    val serviceWarnings = remember(refreshTick, configuredTiles, now / 15_000L, stateTick) {
        try {
            val nowWall = System.currentTimeMillis()
            val elapsedRt = SystemClock.elapsedRealtime()
            val procStartElapsed = try { android.os.Process.getStartElapsedRealtime() } catch (_: Throwable) { 0L }
            ElderHomeWarnings.serviceWarnings(
                needsWeChatHelper = ElderHomeWarnings.needsWeChatHelper(configuredTiles),
                accessibilityEnabledInSettings = WeChatCallLauncher.isAccessibilityEnabledInSettings(context),
                accessibilityConnected = WeChatCallLauncher.isAccessibilityConnected(context),
                remoteSmsOn = prefs.remoteSms,
                notificationAccess = ElderRemoteSms.hasNotificationAccess(context),
                sosSmsOn = prefs.sosAutoSms,
                smsPermissionGranted = ElderSosSms.hasSmsPermission(context),
                inReconnectGrace = ElderHomeWarnings.isWithinReconnectGrace(
                    msSinceBoot = elapsedRt,
                    msSinceProcessStart = (elapsedRt - procStartElapsed).coerceAtLeast(0L),
                    msSinceUpdate = if (lastUpdateAtMs > 0L) nowWall - lastUpdateAtMs else -1L,
                ),
            )
        } catch (_: Throwable) {
            emptyList()
        }
    }
    val missedItems = remember(refreshTick, now / 30_000L, stateTick, medsAll, remindersAll) {
        val dateKey = ElderMissedReminders.todayKey(now)
        try {
            ElderMissedReminders.collect(
                meds = medsAll,
                takenTodayIds = ElderMedsStore(context).takenToday(dateKey),
                reminders = remindersAll,
                ackedKeys = ElderPrefs(context).reminderAckKeys(),
                nowMillis = now,
            )
        } catch (_: Throwable) { emptyList() }
    }
    val showMissedBanner = missedItems.isNotEmpty() && !showMissedDialog &&
        prefs.missedBannerDismissedDay != todayKey
    // v0.9.0：备份超期提醒（超过 7 天没导出，或已有数据但从未导出）——点一下去子女设置导出
    val backupOverdue = remember(refreshTick, now / 60_000L, familyList, medsAll, remindersAll, infoCardName) {
        val hasData = familyList.isNotEmpty() || medsAll.isNotEmpty() ||
            remindersAll.isNotEmpty() || infoCardName.isNotBlank()
        try { ElderBackupHint.shouldRemind(prefs.lastBackupAtMs, now, hasData) } catch (_: Throwable) { false }
    }
    val nextMedLine = remember(medsAll, now / 30_000L) {
        if (medsAll.isEmpty()) {
            null
        } else {
            val dateKey = java.time.LocalDate.now().toString()
            val taken = ElderMedsStore(context).takenToday(dateKey)
            val pending = medsAll.filter { it.id !in taken }
            when (val m = pending.minByOrNull { ElderMeds.nextFireAt(it.time, now) ?: Long.MAX_VALUE }) {
                null -> "今日药已服完"
                else -> "下次吃药 ${m.time} ${m.name}"
            }
        }
    }
    val nextMedPair = remember(medsAll, now / 30_000L) {
        val taken = ElderMedsStore(context).takenToday(java.time.LocalDate.now().toString())
        val pending = medsAll.filter { it.id !in taken }
        pending.minByOrNull { ElderMeds.nextFireAt(it.time, now) ?: Long.MAX_VALUE }
            ?.let { it.time to it.name }
    }
    val medsAllDone = medsAll.isNotEmpty() && nextMedPair == null
    val nextReminderObj = remember(remindersAll, now / 30_000L) { ElderReminders.soonest(remindersAll, now)?.first }
    val nextReminderLine = remember(remindersAll, now / 30_000L) {
        ElderReminders.soonest(remindersAll, now)?.let { (r, _) ->
            "下个提醒 ${r.title} ${r.time}"
        }
    }
    val missedCount = remember(refreshTick, now / 15_000L) {
        val granted = context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) ElderMissedCalls.query(context, prefs.missedSeenAtMs).size else 0
    }
    // 「找联系人」磁贴：调起系统通讯录选择器挑号码（免 READ_CONTACTS），返回后按当前设置拨号
    val contactPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val pair = uri?.let { try { readPickedPhoneNumber(context, it) } catch (_: Throwable) { null } }
        if (pair != null) {
            onDial(pair.second)
        } else {
            Toast.makeText(context, "没选到电话号码，请重试", Toast.LENGTH_SHORT).show()
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(context, "已允许「发送短信」，紧急求助自动短信可正常发送", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "未允许发送短信权限，紧急求助自动短信将发不出", Toast.LENGTH_LONG).show()
        }
        onRefreshTiles()
    }

    val openContactPicker: () -> Unit = {
        try {
            contactPickLauncher.launch(
                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            )
        } catch (_: Throwable) {
            Toast.makeText(context, "没有找到通讯录应用，可直接点「打电话」", Toast.LENGTH_LONG).show()
        }
    }

    val installed = remember(configuredTiles, refreshTick) {
        queryLaunchableApps(context).map { it.packageName }.toSet()
    }
    val actions = remember(refreshTick) { availableElderActions(context) }
    val tiles = remember(configuredTiles, installed, actions) {
        ElderGuard.normalizeTiles(configuredTiles, installed, actions)
    }

    // v0.15.9：双开/分身应用首次点击选默认并持久化，后续点击直达所选用户空间
    var dualPrompt by remember { mutableStateOf<Triple<String, String, List<PackageLaunchTarget>>?>(null) }
    val openPackageApp: (String) -> Unit = { pkg ->
        if (pkg.isBlank() || pkg.startsWith("@")) {
            launchElderTile(context, pkg)
        } else {
            val targets = try { queryPackageLaunchTargets(context, pkg) } catch (_: Throwable) { emptyList() }
            if (targets.size >= 2) {
                val savedVal = try { prefs.getDualChoiceValue(pkg) } catch (_: Throwable) { null }
                ElderLog.log(context, "AnxDualApp", "open pkg=$pkg saved=$savedVal targets=${targets.size} " +
                    targets.joinToString(";") { "userId=${it.userId}/serial=${it.userSerial}/cls=${it.className}" })
                val chosen = targets.getOrNull(
                    ElderDualAppLogic.pickTargetIndex(
                        savedVal,
                        targets.map { it.userId },
                        targets.map { it.userSerial },
                        targets.map { it.className },
                    ),
                )
                ElderLog.log(context, "AnxDualApp", "pick pkg=$pkg index=${chosen?.let { targets.indexOf(it) } ?: -1}")
                if (chosen != null) {
                    if (!launchPackageTarget(context, chosen, expectSystemDualPick = true)) {
                        toast(context, "默认的那个暂时打不开，可长按卡片编辑重选默认")
                    }
                } else {
                    dualPrompt = Triple(pkg, elderTileLabel(context, pkg), targets)
                }
            } else {
                launchElderTile(context, pkg)
            }
        }
    }
    val promptData = dualPrompt
    if (promptData != null) {
        DualAppChooserDialog(
            appLabel = promptData.second,
            targets = promptData.third,
            currentChoiceValue = null,
            onSelect = { target ->
                val saved = try {
                    prefs.setDualChoice(
                        promptData.first,
                        ElderDualAppLogic.SavedChoice(target.userId.toLong(), target.className),
                    )
                    true
                } catch (t: Throwable) {
                    ElderLog.log(context, "AnxDualApp", "save dual choice failed pkg=${promptData.first}: ${t.javaClass.simpleName} ${t.message}")
                    false
                }
                ElderLog.log(
                    context,
                    "AnxDualApp",
                    "picked pkg=${promptData.first} userId=${target.userId} serial=${target.userSerial} cls=${target.className} saved=$saved",
                )
                dualPrompt = null
                if (!launchPackageTarget(context, target, expectSystemDualPick = true)) {
                    toast(context, "这个应用暂时打不开，请确认它在系统里已开启")
                }
            },
            onDismiss = { dualPrompt = null },
        )
    }

    val handleTile: (String) -> Unit = { key ->
        when {
            key == ElderGuard.ACTION_TODAY -> {
                if (missedItems.isNotEmpty()) showMissedDialog = true else showTodayDialog = true
            }
            key == ElderGuard.ACTION_FAMILY -> onOpenFamily()
            key == ElderGuard.ACTION_WX_CALL || ElderGuard.isLegacyWxTile(key) -> onOpenWx()
            key == ElderGuard.ACTION_CONTACT_PICK -> openContactPicker()
            key == ElderGuard.ACTION_INFO -> onOpenInfoCard()
            key == ElderGuard.ACTION_NIGHT -> onOpenNight()
            key == ElderGuard.ACTION_BRIGHTNESS -> {
                // v0.12.0：屏幕亮度按 25% / 50% / 75% / 100% 循环，需「修改系统设置」权限
                if (!ElderBrightness.canWrite(context)) {
                    Toast.makeText(context, "请允许「修改系统设置」，再点一次亮度卡片", Toast.LENGTH_LONG).show()
                    ElderBrightness.openSettings(context)
                } else {
                    val next = ElderBrightness.toggle(context)
                    if (next == null) {
                        Toast.makeText(context, "调用亮度失败，请到系统设置里调亮度", Toast.LENGTH_SHORT).show()
                    } else {
                        val text = ElderBrightness.label(next)
                        Toast.makeText(context, "亮度已调到 $text", Toast.LENGTH_SHORT).show()
                        ElderSpeech.speak(context, "亮度 $text")
                    }
                }
            }
            key == ElderGuard.ACTION_TORCH -> {
                // 手电筒：点一下开、再点一下关；setTorchMode 免 CAMERA 权限
                when (ElderTorch.toggle(context)) {
                    true -> Toast.makeText(context, "手电筒已打开", Toast.LENGTH_SHORT).show()
                    false -> Toast.makeText(context, "手电筒已关闭", Toast.LENGTH_SHORT).show()
                    null -> Toast.makeText(context, "手电筒不可用（相机被占用或没有闪光灯）", Toast.LENGTH_SHORT).show()
                }
            }
            key == ElderGuard.ACTION_MISSED -> onOpenMissed()
            key == ElderGuard.ACTION_DIALPAD -> onOpenCallTab(ElderCallTab.DIALPAD)
            key == ElderGuard.ACTION_DIAL -> onOpenCallTab(ElderCallTab.CONTACTS)
            ElderGuard.isQrAction(key) -> {
                if (!ElderQrLauncher.start(context, key)) onOpenQrGuide(key)
            }
            ElderGuard.callPersonPhone(key) != null -> onDial(ElderGuard.callPersonPhone(key)!!)
            ElderGuard.wxPersonTarget(key) != null -> {
                val wx = ElderGuard.wxPersonTarget(key)!!
                val c = try {
                    ElderFamilyStore(context).load().firstOrNull { it.id == wx.second }
                } catch (_: Throwable) { null }
                if (c != null) {
                    onStartWxPerson(c, wx.first)
                } else {
                    Toast.makeText(context, "这位家人已被移除，请选其他家人", Toast.LENGTH_SHORT).show()
                    onOpenWx()
                }
            }
            else -> openPackageApp(key)
        }
    }

    val clockSize = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 58
        ElderFontTier.LARGE -> 56
        else -> 54
    }
    val dateSize = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 25
        ElderFontTier.LARGE -> 24
        else -> 22
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
    ) {
        // v0.5.3：时钟区独占整行，操作按钮另起一行——避免按钮与时钟文字争宽、遮挡「点一下报时」
        Column(modifier = Modifier.fillMaxWidth()) {
            if (wpStyle) {
                // v0.14.4 开始屏幕：顶部固定时间带（不滚动、不翻面），右上角只留「设置」
                StartClockHeader(
                    nowMillis = now,
                    fontTier = fontTier,
                    weather = weatherReading,
                    onOpenSettings = {
                        onRefreshTiles()
                        context.startActivity(Intent(context, ElderSettingsActivity::class.java))
                    },
                )
            } else {
            // 天气块与「点一下报时」分离；用真实容器宽度计算时间字号与天气规格，防窄屏/特大字体挤压
            val fontScaleNow = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val availW = maxWidth.value.toInt()
                val hasWeatherNow = weatherReading != null
                val nonWpSpec = remember(availW, fontScaleNow, hasWeatherNow) {
                    ElderStartScreenLogic.startHeaderSpec(availW, fontScaleNow, hasWeatherNow)
                }
                val nonWpClockSp = remember(availW, fontScaleNow, hasWeatherNow, clockSize) {
                    ElderStartScreenLogic.nonWindowsClockSp(clockSize, availW, fontScaleNow, hasWeatherNow)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClickLabel = "语音报时") { speakTime(context, now) },
                    ) {
                        Text(
                            text = SimpleDateFormat("HH:mm", locale).format(Date(now)),
                            fontSize = nonWpClockSp.sp,
                            lineHeight = (nonWpClockSp * 1.2f).sp,
                            fontWeight = FontWeight.Bold,
                            color = ElderInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = SimpleDateFormat("M月d日 EEE", Locale.CHINESE).format(Date(now)),
                            fontSize = dateSize.sp,
                            fontWeight = FontWeight.Medium,
                            color = ElderSubInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = remember(now / 60_000L) {
                                ElderLunar.desktopText(
                                    java.time.Instant.ofEpochMilli(now)
                                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                )
                            },
                            fontSize = (dateSize * 0.72f).sp,
                            fontWeight = FontWeight.Medium,
                            color = ElderSubInk,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    WeatherInlineBlock(
                        weather = weatherReading,
                        primarySp = nonWpSpec.weatherPrimarySp,
                        rangeSp = nonWpSpec.weatherRangeSp,
                        maxWidthDp = nonWpSpec.weatherMaxWidthDp.toFloat(),
                        compactText = nonWpSpec.compactWeatherText,
                        hideRange = nonWpSpec.hideWeatherRange,
                        endPaddingDp = 4f,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                if (nextMedLine != null) {
                    Text(
                        text = nextMedLine,
                        fontSize = (dateSize * 0.72f).sp,
                        fontWeight = FontWeight.Medium,
                        color = ElderAccent,
                        maxLines = 1,
                    )
                }
                if (nextReminderLine != null) {
                    Text(
                        text = nextReminderLine,
                        fontSize = (dateSize * 0.72f).sp,
                        fontWeight = FontWeight.Medium,
                        color = ElderSubInk,
                        maxLines = 1,
                    )
                }
                if (missedCount > 0) {
                    Text(
                        text = "有 $missedCount 个未接来电，点此回拨",
                        fontSize = (dateSize * 0.72f).sp,
                        fontWeight = FontWeight.Bold,
                        color = ElderDanger,
                        maxLines = 1,
                        modifier = Modifier.clickable { onOpenMissed() },
                    )
                }
                Text(
                    text = "🔊 点一下时间报时",
                    fontSize = 13.sp,
                    color = ElderSubInk,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))
            // v0.7.0：移除语音交互后只保留「子女设置」整行入口；Windows 磁贴主题下改为直角纯色块
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(if (wpStyle) 0.dp else 16.dp))
                    .background(if (wpStyle) ElderWpTiles.back else ElderCard)
                    .clickable(onClickLabel = "打开子女设置") {
                        onRefreshTiles()
                        context.startActivity(Intent(context, ElderSettingsActivity::class.java))
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "子女设置",
                    fontSize = tierSp(18, fontTier),
                    fontWeight = FontWeight.Bold,
                    color = if (wpStyle) ElderWpTiles.onTile else ElderAccent,
                    maxLines = 1,
                )
            }
            }
            // v0.12.0 低电量提醒：电量不足时在桌面顶部显示红条（平时不出现）
            if (batteryTier > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderBattery.bannerText(batteryLevel, batteryCharging),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.12.0 异常才出现的问题提示条：保活有项没做好时才显示，点一下直达保活检查
            if (setupIssues.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "去处理没设置好的项") {
                            openSettingsPanel(context, ElderGuard.PANEL_KEEPALIVE)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderHomeWarnings.banner(setupIssues),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.13.0：上次异常退出提示（只显示一次，点开查看本机运行日志）
            if (!crashNotice.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "查看运行日志") { onOpenCrashLog() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        crashNotice,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.13.0：助手掉线提示（无障碍 / 短信看护通知使用权被系统收回时），点一下去系统设置重新开启
            for (warning in serviceWarnings) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderDanger.copy(alpha = 0.12f))
                        .clickable(onClickLabel = "去重新开启") {
                            when (warning.target) {
                                ElderHomeWarnings.TARGET_ACCESSIBILITY ->
                                    WeChatCallLauncher.openAccessibilitySettings(context)
                                ElderHomeWarnings.TARGET_SMS_PERMISSION ->
                                    try {
                                        smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
                                    } catch (_: Throwable) {
                                        toast(context, "打不开权限申请弹窗，请到系统应用设置里允许「发送短信」")
                                    }
                                ElderHomeWarnings.TARGET_NOTIFICATION_ACCESS ->
                                    if (!ElderRemoteSms.openNotificationAccessSettings(context)) {
                                        Toast.makeText(
                                            context,
                                            "打不开通知使用权页面，请到系统设置 → 通知 → 通知使用权里开启",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        warning.text,
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderDanger,
                    )
                }
            }
            // v0.8.0：今天有到点超过 1 小时还没确认的吃药 / 日程提醒，提示一次，点开可确认
            if (showMissedBanner) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderAccent.copy(alpha = 0.14f))
                        .clickable(onClickLabel = "查看今天还没确认的提醒") { showMissedDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "今天有 ${missedItems.size} 项还没确认，点这里查看 ›",
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderAccent,
                    )
                }
            }
            // v0.9.0：备份超期提示（只提示、不挡操作），点一下进子女设置导出备份
            if (backupOverdue) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpStyle) 0.dp else 14.dp))
                        .background(ElderSubInk.copy(alpha = 0.10f))
                        .clickable(onClickLabel = "去子女设置导出备份") {
                            onRefreshTiles()
                            context.startActivity(Intent(context, ElderSettingsActivity::class.java))
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ElderBackupHint.bannerText(prefs.lastBackupAtMs, now),
                        fontSize = tierSp(15, fontTier),
                        fontWeight = FontWeight.SemiBold,
                        color = ElderSubInk,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (wpStyle) {
            // v0.14.1 Windows 开始屏幕：4 列基准 2D 紧凑拼图（小方 1×1、宽条 2×1、大方块 2×2），底部名称固定
            val labelMap = remember(tiles, tileLabels) {
                tiles.associateWith { elderCardLabel(context, it, tileLabels) }
            }
            val gridKeys = remember(tiles) { ElderStartScreenLogic.ensureFamilyTile(tiles) }
            val modeNow = prefs.tileSizeMode
            val spanOverridesNow = prefs.tileSpanOverrides()
            val rotateOn = prefs.liveTileRotate
            val familyNames = remember(familyList) { familyList.map { it.name } }
            val hasTodayInfo = nextMedPair != null || nextReminderObj != null || medsAllDone

            BoxWithConstraints(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
                val containerW = maxWidth.value
                val laidOut = remember(
                    gridKeys, modeNow, spanOverridesNow, labelMap, fontTier, containerW,
                ) {
                    ElderStartScreenLogic.layoutBoxes(
                        keys = gridKeys,
                        sizeMode = modeNow,
                        overrides = spanOverridesNow,
                        labelLengths = labelMap.mapValues { it.value.length },
                        fontTier = fontTier,
                        containerWidthDp = containerW,
                    )
                }
                val mosaicScroll = rememberScrollState()
                // v0.15.4：按真实纵向重叠关系合并成互不嵌套的行带，避免大小混排时高度被算小
                val mosaicRows = remember(laidOut.first) {
                    ElderStartScreenLogic.verticalBands(laidOut.first)
                }
                val mosaicTargetH = ElderStartScreenLogic.peekViewportHeightDp(maxHeight.value, mosaicRows)
                StartMosaicGrid(
                    boxes = laidOut.first,
                    totalHeight = laidOut.second.dp,
                    modifier = Modifier.height(mosaicTargetH.dp),
                    scrollState = mosaicScroll,
                ) { b ->
                    val isFallback = b.key == ElderStartScreenLogic.FALLBACK_FAMILY_KEY
                    val key = if (isFallback) ElderGuard.ACTION_FAMILY else b.key
                    val todayLive = if (isFallback) null else ElderStartScreenLogic.liveText(
                        key = ElderGuard.ACTION_TODAY,
                        missedCallCount = missedCount,
                        familyNames = familyNames,
                        nextMedTime = nextMedPair?.first,
                        nextMedName = nextMedPair?.second,
                        nextReminderTime = nextReminderObj?.time,
                        nextReminderTitle = nextReminderObj?.title,
                        medsAllDone = medsAllDone,
                    )
                    val live = if (isFallback) {
                        null
                    } else if (key == ElderGuard.ACTION_TODAY) {
                        todayLive
                    } else {
                        ElderStartScreenLogic.liveText(
                            key = key,
                            missedCallCount = missedCount,
                            familyNames = familyNames,
                            nextMedTime = null, nextMedName = null,
                            nextReminderTime = null, nextReminderTitle = null,
                            medsAllDone = medsAllDone,
                        )
                    }
                    val hasLive = !isFallback && if (key == ElderGuard.ACTION_TODAY) {
                        todayLive != null && hasTodayInfo
                    } else {
                        ElderStartScreenLogic.hasLiveContent(key, missedCount, familyNames, false)
                    }
                    StartTileCard(
                        tileKey = key,
                        label = if (isFallback) "家人" else (labelMap[key] ?: key),
                        height = b.heightDp.dp,
                        skin = startTileSkin(key, tileColors[key]),
                        fontTier = fontTier,
                        avatar = if (isFallback) null else tileAvatarContact(key, familyList),
                        sizeKind = b.resolvedSpan,
                        showLiveFace = isFallback || ElderStartScreenLogic.isLiveFaceVisible(
                            key, now, rotateOn, hasLive,
                        ),
                        live = live,
                        badgeCount = if (isFallback) 0 else ElderStartScreenLogic.badgeCount(
                            key, missedCount, missedItems.size,
                        ),
                        onClick = { if (isFallback) onOpenFamily() else handleTile(key) },
                        onLongClick = { if (isFallback) onOpenFamily() else onEditCard(key) },
                    )
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
                val gridCols = if (singleStyle) 1 else 2
                val cardRowHDp = (if (singleStyle) tileSingleHeightDp(fontTier) else tileClassicHeightDp(fontTier)).value
                // v0.15.6：所有主题底部都不再放「家人」大按钮；若家人磁贴被删则网格末尾兜底补一张
                val gridItems = remember(tiles) { ElderStartScreenLogic.ensureFamilyTile(tiles) }
                val rowCount = (gridItems.size + gridCols - 1) / gridCols
                val gridRows = remember(rowCount, cardRowHDp) {
                    (0 until rowCount).map { i ->
                        val top = i * (cardRowHDp + 14f)
                        top to (top + cardRowHDp)
                    }
                }
                val gridTargetH = ElderStartScreenLogic.peekViewportHeightDp(maxHeight.value, gridRows)
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridCols),
                    state = gridState,
                    modifier = Modifier.fillMaxWidth().height(gridTargetH.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(gridItems, key = { _, key -> key }) { _, rawKey ->
                        val isFallback = rawKey == ElderStartScreenLogic.FALLBACK_FAMILY_KEY
                        val key = if (isFallback) ElderGuard.ACTION_FAMILY else rawKey
                        val sub = tileSubInfo(key, familyList, infoCardName, missedCount)
                        if (singleStyle) {
                            ElderTileCard(
                                tileKey = key,
                                label = elderCardLabel(context, key, tileLabels),
                                wide = false,
                                single = true,
                                colorOverride = tileColors[key],
                                sub = sub,
                                avatar = tileAvatarContact(key, familyList),
                                fontTier = fontTier,
                                onClick = { if (isFallback) onOpenFamily() else handleTile(key) },
                                onLongClick = { if (isFallback) onOpenFamily() else onEditCard(key) },
                            )
                        } else {
                            ElderTileCardClassic(
                                tileKey = key,
                                label = elderCardLabel(context, key, tileLabels),
                                sub = sub,
                                avatar = tileAvatarContact(key, familyList),
                                fontTier = fontTier,
                                onClick = { if (isFallback) onOpenFamily() else handleTile(key) },
                                onLongClick = { if (isFallback) onOpenFamily() else onEditCard(key) },
                            )
                        }
                    }
                }
            }
        }
    }

    // v0.14.0：「今日提醒」磁贴点开看今天的药与日程（有未确认提醒时走上面的逐项确认弹窗）
    if (showTodayDialog) {
        val takenToday = remember(todayKey, stateTick, refreshTick) {
            try { ElderMedsStore(context).takenToday(todayKey) } catch (_: Throwable) { emptySet() }
        }
        Dialog(onDismissRequest = { showTodayDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ElderCard)
                    .padding(20.dp),
            ) {
                Text("今日提醒", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ElderInk)
                Spacer(Modifier.height(10.dp))
                if (medsAll.isEmpty() && remindersAll.isEmpty()) {
                    Text("今天还没有设置吃药或日程提醒", fontSize = 17.sp, color = ElderSubInk)
                }
                medsAll.forEach { m ->
                    val done = m.id in takenToday
                    Text(
                        "${m.time}  ${m.name}（${if (done) "已服用" else "未服用"}）",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (done) ElderSubInk else ElderInk,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                remindersAll.forEach { r ->
                    Text(
                        "${r.time}  ${r.title}",
                        fontSize = 18.sp,
                        color = ElderInk,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                AppButton(text = "知道了", modifier = Modifier.fillMaxWidth(), onClick = { showTodayDialog = false })
            }
        }
    }

    // v0.8.0：错过提醒弹窗：逐项确认（吃药→已服用，日程→知道了），或当天稍后再说
    if (showMissedDialog && missedItems.isNotEmpty()) {
        ElderMissedDialog(
            items = missedItems,
            onConfirmMed = { item ->
                try { ElderMedsStore(context).markTaken(item.id, todayKey) } catch (_: Throwable) {}
                stateTick++
            },
            onConfirmReminder = { item ->
                try { prefs.ackReminder(ElderMissedReminders.ackKey(todayKey, item.id), todayKey) } catch (_: Throwable) {}
                stateTick++
            },
            onLater = {
                prefs.missedBannerDismissedDay = todayKey
                showMissedDialog = false
                stateTick++
            },
            onDismiss = { showMissedDialog = false },
        )
    }
}
