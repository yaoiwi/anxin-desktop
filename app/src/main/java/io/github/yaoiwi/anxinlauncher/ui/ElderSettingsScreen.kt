package io.github.yaoiwi.anxinlauncher.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.BuildConfig
import io.github.yaoiwi.anxinlauncher.ElderBackup
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderCredits
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderHealthCheck
import io.github.yaoiwi.anxinlauncher.ElderHourlyChime
import io.github.yaoiwi.anxinlauncher.ElderHomeActivity
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderMedAlarm
import io.github.yaoiwi.anxinlauncher.ElderMissedCalls
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderReminder
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderRemoteSms
import io.github.yaoiwi.anxinlauncher.ElderSettingsKeywords as K
import io.github.yaoiwi.anxinlauncher.ElderSettingsSearch
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.WeChatCallAccessibilityService
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WxProbeOutcome
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 设置页配色跟随 ElderTheme 的语义色板，深色模式下与长辈桌面保持同一套色阶。
internal val SettingsBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.bg
internal val SettingsInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.ink
internal val SettingsSubInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.subInk
internal val SettingsAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.accent
internal val SettingsAccentFill: Color
    @Composable @ReadOnlyComposable get() = elderColors.accentFill
internal val SettingsOnAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.onAccent
internal val SettingsDivider: Color
    @Composable @ReadOnlyComposable get() = elderColors.hairline
internal val SettingsHintBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.hintBg
internal val SettingsSegmentOff: Color
    @Composable @ReadOnlyComposable get() = elderColors.segmentOff

private fun loadTileSnapshot(context: Context): ElderTileStore.Snapshot =
    try { ElderTileStore(context).load() } catch (_: Exception) { ElderTileStore.Snapshot(ElderGuard.DEFAULT_TILES, emptyMap()) }

private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun openSystemSettings(context: Context, vararg actions: String) {
    for (action in actions) {
        try {
            context.startActivity(Intent(action))
            return
        } catch (_: Throwable) { /* 尝试下一个系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    } catch (_: Throwable) { /* 忽略 */ }
}

private fun openDefaultHomeSettings(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<Intent>,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        try {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                launcher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        } catch (_: Throwable) { /* 回落到系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

/**
 * 「安心桌面」子女设置页：只做长辈桌面相关配置（默认桌面 / 磁贴 / PIN）。
 * 与防护版「安心守护」完全解耦：本页不涉及 root、LSPosed、hosts、拦截开关。
 */
@Composable
fun ElderSettingsScreen(
    darkThemeMode: String,
    systemDark: Boolean,
    onDarkModeChange: (String) -> Unit,
    initialPanel: String? = null,
) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var pinEnabled by remember { mutableStateOf(prefs.pinEnabled && prefs.hasPin) }
    var showPinEdit by remember { mutableStateOf(false) }
    var showTiles by remember { mutableStateOf(false) }
    val initialSnap = remember { loadTileSnapshot(context) }
    var tiles by remember { mutableStateOf(initialSnap.tiles) }
    var tileLabels by remember { mutableStateOf(initialSnap.labels) }
    var tileColors by remember { mutableStateOf(initialSnap.colors) }
    var directDial by remember { mutableStateOf(prefs.directDial) }
    // v0.15.1：wxHelperOn 表示「系统无障碍开关是否开着」；wxHelperConnected 表示「服务当前是否已连上」
    var wxHelperOn by remember { mutableStateOf(WeChatCallLauncher.isAccessibilityEnabledInSettings(context)) }
    var wxHelperConnected by remember { mutableStateOf(WeChatCallLauncher.isAccessibilityConnected(context)) }
    // v0.4.1：吃药提醒 + 微信来电自动接听（声明在 ON_RESUME 观察器之前供其刷新）
    val medsStore = remember { ElderMedsStore(context) }
    var medsCount by remember { mutableStateOf(medsStore.load().size) }
    var wxAutoAnswer by remember { mutableStateOf(prefs.wxAutoAnswer) }
    // v0.8.0：微信通话助手状态（最近成功拨出时间）、自检弹窗与整点报时（声明在 ON_RESUME 观察器之前）
    var wxLastSuccessAt by remember { mutableStateOf(prefs.wxLastSuccessAtMs) }
    var showWxProbeConfirm by remember { mutableStateOf(false) }
    var showWxProbeNotReady by remember { mutableStateOf(false) }
    // 初始也检查一次未展示的自检结果（覆盖设置页被重建后首次进入的情况）
    var wxProbeOutcome by remember {
        mutableStateOf(
            try {
                val at = prefs.wxProbeResultAtMs
                if (at > prefs.wxProbeShownAtMs) {
                    prefs.wxProbeShownAtMs = at
                    WxProbeOutcome.parse(prefs.wxProbeResult)
                } else null
            } catch (_: Throwable) { null }
        )
    }
    var hourlyChime by remember { mutableStateOf(prefs.hourlyChime) }
    // v0.9.0：家人来电播报 / 提醒重复响铃 / 上次备份时间 / 返回系统桌面 PIN 防误退 / PIN 提示
    var announceCaller by remember { mutableStateOf(prefs.announceCaller) }
    // v0.11.1：陌生来电语音提醒 + 一键体检（报告在点击时重新计算）
    var warnStranger by remember { mutableStateOf(prefs.warnStranger) }
    var showHealthCheck by remember { mutableStateOf(false) }
    var familyChecklist by remember { mutableStateOf<io.github.yaoiwi.anxinlauncher.FamilyChecklist?>(null) }
    var showWeatherSettings by remember { mutableStateOf(false) }
    var weatherTick by remember { mutableStateOf(0) }
    var repeatUnconfirmed by remember { mutableStateOf(prefs.repeatUnconfirmed) }
    // v0.12.0：提醒语音 / 夜间勿扰 / 挂断回桌面 / 短信报平安
    var speakReminders by remember { mutableStateOf(prefs.speakReminders) }
    var quietHours by remember { mutableStateOf(prefs.quietHours) }
    var returnHomeAfterCall by remember { mutableStateOf(prefs.returnHomeAfterCall) }
    var remoteSms by remember { mutableStateOf(prefs.remoteSms) }
    var notificationAccess by remember { mutableStateOf(ElderRemoteSms.hasNotificationAccess(context)) }
    var showRemoteSms by remember { mutableStateOf(false) }
    var lastBackupAt by remember { mutableStateOf(prefs.lastBackupAtMs) }
    // v0.13.0：锁定桌面布局 / 设置页搜索 / 备份口令加密
    var lockLayout by remember { mutableStateOf(prefs.lockHomeLayout) }
    var tileSizeMode by remember { mutableStateOf(prefs.tileSizeMode) }
    var liveTileRotate by remember { mutableStateOf(prefs.liveTileRotate) }
    var settingsQuery by remember { mutableStateOf("") }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedText by remember { mutableStateOf<String?>(null) }
    var showExitPin by remember { mutableStateOf(false) }
    var pinHintSaved by remember { mutableStateOf(prefs.pinHint) }
    // v0.5.0：未接来电/SOS 自动短信/通用提醒/首次向导（v0.7.0 起移除语音交互）
    val remindersStore = remember { ElderRemindersStore(context) }
    var remindersCount by remember { mutableStateOf(remindersStore.load().size) }
    var sosAutoSms by remember { mutableStateOf(prefs.sosAutoSms) }
    var sosRecipientIds by remember { mutableStateOf(prefs.sosRecipientIds) }
    var showSosRecipients by remember { mutableStateOf(false) }
    var sosRecipientsTick by remember { mutableStateOf(0) }
    var showReminders by remember { mutableStateOf(false) }
    // v0.10.0：从长辈桌面「首次提醒」直达权限 / 保活（未完成向导时直接跳到对应步骤）
    val requestedPanel = initialPanel
    val wizardInitialStep = when {
        !prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_PERMISSIONS -> 1
        !prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_KEEPALIVE -> 2
        else -> 0
    }
    var showWizard by remember { mutableStateOf(!prefs.setupWizardDone) }
    var keepAliveStatus by remember { mutableStateOf(ElderKeepAlive.status(context)) }
    var showKeepAlive by remember {
        mutableStateOf(prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_KEEPALIVE)
    }
    // v0.5.4：首次使用权限引导（集中申请 + 设置页随时补开）
    var permissionVersion by remember { mutableStateOf(0) }
    val permissionItems = remember { ElderPermissions.itemsFor(Build.VERSION.SDK_INT) }
    val permissionStatus = remember(permissionVersion) {
        permissionItems.associate { it.permission to (
            context.checkSelfPermission(it.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) }
    }
    var showPermissionGuide by remember {
        mutableStateOf(prefs.setupWizardDone && requestedPanel == ElderGuard.PANEL_PERMISSIONS)
    }
    var showVoiceEngine by remember { mutableStateOf(false) }
    // v0.8.1：默认电话卡选择（-1 跟随系统 / 0 卡1 / 1 卡2）
    var showSimPick by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    // v0.7.8：开源致谢收进单独弹窗，设置页只留一个入口
    var showCredits by remember { mutableStateOf(false) }
    var callLogGranted by remember {
        mutableStateOf(context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    var smsGranted by remember {
        mutableStateOf(context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val remoteSmsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        smsGranted = granted
        toast(context, if (granted) "已允许发送短信，可回复家人「报平安」" else "未允许发送短信，报平安无法回复")
    }
    val lifecycleOwner = context as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                wxHelperOn = WeChatCallLauncher.isAccessibilityEnabledInSettings(context)
                wxHelperConnected = WeChatCallLauncher.isAccessibilityConnected(context)
                directDial = prefs.directDial && context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED
                wxAutoAnswer = prefs.wxAutoAnswer
                medsCount = try { ElderMedsStore(context).load().size } catch (_: Throwable) { medsCount }
                remindersCount = try { ElderRemindersStore(context).load().size } catch (_: Throwable) { remindersCount }
                sosAutoSms = prefs.sosAutoSms
                sosRecipientIds = prefs.sosRecipientIds
                sosRecipientsTick++
                callLogGranted = context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                smsGranted = context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                permissionVersion++
                // v0.8.0：刷新最近成功拨出时间、整点报时开关；自检完成回到本页时自动弹结果
                wxLastSuccessAt = prefs.wxLastSuccessAtMs
                hourlyChime = prefs.hourlyChime
                announceCaller = prefs.announceCaller
                warnStranger = prefs.warnStranger
                repeatUnconfirmed = prefs.repeatUnconfirmed
                speakReminders = prefs.speakReminders
                quietHours = prefs.quietHours
                returnHomeAfterCall = prefs.returnHomeAfterCall
                remoteSms = prefs.remoteSms
                notificationAccess = ElderRemoteSms.hasNotificationAccess(context)
                lastBackupAt = prefs.lastBackupAtMs
                lockLayout = prefs.lockHomeLayout
                tileSizeMode = prefs.tileSizeMode
                liveTileRotate = prefs.liveTileRotate
                pinHintSaved = prefs.pinHint
                keepAliveStatus = ElderKeepAlive.status(context)
                val probeAt = prefs.wxProbeResultAtMs
                if (probeAt > prefs.wxProbeShownAtMs) {
                    WxProbeOutcome.parse(prefs.wxProbeResult)?.let { wxProbeOutcome = it }
                    prefs.wxProbeShownAtMs = probeAt
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[android.Manifest.permission.CALL_PHONE] == true
        val simGranted = result[android.Manifest.permission.READ_PHONE_STATE] == true
        prefs.directDial = granted
        directDial = granted
        prefs.simPermissionPrompted = true
        permissionVersion++
        toast(
            context,
            when {
                granted && simGranted -> "已开启一键直拨：双卡按默认电话卡拨打，不再弹窗选卡"
                granted -> "已开启一键直拨；未允许读取电话状态，双卡可能仍会弹窗选卡"
                else -> "未授予通话权限，保持「先填好号码、再按拨号键」"
            },
        )
    }
    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        callLogGranted = granted
        toast(context, if (granted) "已授权读取通话记录，桌面可显示未接来电磁贴" else "未授权通话记录，未接来电提醒不会显示")
    }
    // v0.8.1：选择默认电话卡前先确认读取电话状态权限（识别卡槽用）
    val announcePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val ok = result[android.Manifest.permission.READ_PHONE_STATE] == true &&
            result[android.Manifest.permission.READ_CALL_LOG] == true
        permissionVersion++
        if (ok) {
            prefs.announceCaller = true
            announceCaller = true
            toast(context, "已开启家人来电播报：家人来电会报出姓名")
        } else {
            prefs.announceCaller = false
            announceCaller = false
            toast(context, "需要「读取电话状态」和「读取通话记录」才能识别来电号码，已保持关闭")
        }
    }
    // v0.11.1：陌生来电提醒（与家人播报共用读取来电号码的两项权限）
    val strangerPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val ok = result[android.Manifest.permission.READ_PHONE_STATE] == true &&
            result[android.Manifest.permission.READ_CALL_LOG] == true
        permissionVersion++
        if (ok) {
            prefs.warnStranger = true
            warnStranger = true
            toast(context, "已开启陌生来电提醒：非家人号码来电会播报「请小心」")
        } else {
            prefs.warnStranger = false
            warnStranger = false
            toast(context, "需要「读取电话状态」和「读取通话记录」才能识别来电号码，已保持关闭")
        }
    }
    val simPickPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionVersion++
        if (granted) {
            showSimPick = true
        } else {
            toast(context, "未允许读取电话状态，暂时无法识别卡1/卡2；可到「权限管理」补开后重试")
        }
    }
    val sosPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        smsGranted = result[android.Manifest.permission.SEND_SMS] == true
        val locGranted = result[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        prefs.sosAutoSms = smsGranted
        sosAutoSms = smsGranted
        toast(
            context,
            if (smsGranted) "已开启 SOS 自动求助短信${if (locGranted) "（含位置）" else "（无定位权限，将附家庭住址）"}"
            else "未授予短信权限，SOS 自动短信保持关闭",
        )
    }
    // v0.15.4：仅补修「发送短信」权限用——不改动 prefs.sosAutoSms 开关（拒绝权限不能把原本开着的 SOS 自动短信关掉）
    val sosPermRepairLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        smsGranted = granted
        permissionVersion++
        toast(
            context,
            if (granted) "已重新允许「发送短信」，求助短信权限恢复正常"
            else "未允许「发送短信」权限，紧急求助自动短信暂时发不出",
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val merged = permissionStatus + result
        val outcome = ElderPermissions.evaluate(Build.VERSION.SDK_INT, merged)
        prefs.directDial = outcome.directDial
        directDial = outcome.directDial
        prefs.sosAutoSms = outcome.sosAutoSms
        sosAutoSms = outcome.sosAutoSms
        callLogGranted = merged[android.Manifest.permission.READ_CALL_LOG] == true
        smsGranted = merged[android.Manifest.permission.SEND_SMS] == true
        permissionVersion++
        val activity = context as? androidx.activity.ComponentActivity
        val hardDenied = result.any { (perm, granted) ->
            !granted && activity?.shouldShowRequestPermissionRationale(perm) == false
        }
        toast(
            context,
            when {
                outcome.grantedCount == outcome.totalCount -> "权限已全部允许，可继续配置"
                hardDenied -> "有权限被设为「不再询问」，请点「权限管理 → 去系统设置」开启"
                else -> "已允许 ${outcome.grantedCount}/${outcome.totalCount} 项，其余可在「权限管理」补开"
            },
        )
    }
    val familyStore = remember { ElderFamilyStore(context) }
    var familyCount by remember { mutableStateOf(familyStore.load().size) }
    var fontTier by remember { mutableStateOf(prefs.fontTier) }
    var homeStyle by remember { mutableStateOf(prefs.homeStyle) }
    var showFamily by remember { mutableStateOf(false) }
    // v0.4.0：紧急信息卡 + 备份导入导出
    val infoCardStore = remember { ElderInfoCardStore(context) }
    var infoCard by remember { mutableStateOf(infoCardStore.load()) }
    var showInfoCardEdit by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<ElderBackup.BackupData?>(null) }
    var showMeds by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        toast(context, "若未切换成功，可到系统「默认应用 → 桌面」里选择「安心桌面」")
    }

    // 备份导出：走系统 SAF「新建文件」，免存储权限；文件名带时间戳。
    // v0.13.0：导出前可在弹窗里设 4~6 位口令加密（口令为空则明文导出）
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pw = exportPassword
        exportPassword = null
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val familyNow = familyStore.load()
            val data = ElderBackup.BackupData(
                tiles = tiles,
                labels = tileLabels,
                infoCard = infoCard,
                family = familyNow,
                meds = medsStore.load(),
                reminders = remindersStore.load(),
                tileColors = tileColors,
                // v0.8.0：家人头像随备份一起导出（只带小图 base64，坏文件自动跳过）
                avatars = try {
                    familyNow.mapNotNull { c ->
                        FamilyAvatars.readBase64(context, c.avatarFile)?.let { c.id to it }
                    }.toMap()
                } catch (_: Throwable) { emptyMap() },
                prefs = ElderBackup.PrefsSnapshot(
                    fontTier = ElderFontTier.clamp(fontTier),
                    darkModeMode = prefs.darkThemeMode,
                    directDial = prefs.directDial,
                    wxAutoAnswer = prefs.wxAutoAnswer,
                    homeStyle = homeStyle,
                    sosAutoSms = prefs.sosAutoSms,
                    sosRecipientIds = prefs.sosRecipientIds,
                    speakReminders = prefs.speakReminders,
                    quietHours = prefs.quietHours,
                    returnHomeAfterCall = prefs.returnHomeAfterCall,
                    lockHomeLayout = prefs.lockHomeLayout,
                    tileSizeMode = prefs.tileSizeMode,
                    liveTileRotate = prefs.liveTileRotate,
                    tileSpanOverrides = prefs.tileSpanOverrides(),
                    weatherEnabled = prefs.weatherEnabled,
                    weatherCityCode = prefs.weatherCityCode,
                    weatherCityName = prefs.weatherCityName,
                    weatherCityLat = prefs.weatherCityLat,
                    weatherCityLon = prefs.weatherCityLon,
                ),
            )
            val now = System.currentTimeMillis()
            val plain = ElderBackup.build(
                data,
                exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(now)),
            ).toString()
            val json = if (pw != null) {
                val encrypted = ElderBackup.encrypt(plain, pw)
                if (encrypted == null) {
                    toast(context, "加密失败，请重试")
                    return@rememberLauncherForActivityResult
                }
                encrypted
            } else {
                plain
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            // v0.9.0：记录导出时间，用于备份超期提醒
            prefs.lastBackupAtMs = System.currentTimeMillis()
            lastBackupAt = prefs.lastBackupAtMs
            toast(
                context,
                if (pw != null) "备份已加密导出（含家人头像；PIN 不在备份内；请记牢口令）"
                else "备份已导出（含家人头像；PIN 不在备份内）",
            )
        } catch (_: Throwable) {
            toast(context, "导出失败，请重试或换一个位置保存")
        }
    }

    // 备份导入：先读取解析，确认覆盖后再应用（PIN 永远不被导入覆盖）
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (_: Throwable) { null }
        when {
            text == null -> toast(context, "不是有效的安心桌面备份文件")
            // v0.13.0：口令加密的备份先弹口令输入，解开后再走确认导入
            ElderBackup.isEncrypted(text) -> pendingEncryptedText = text
            else -> {
                val data = ElderBackup.parse(text)
                if (data == null) toast(context, "不是有效的安心桌面备份文件") else pendingImport = data
            }
        }
    }

    @android.annotation.SuppressLint("UseKtx") // 显式 Uri.parse 清晰直观，此处无需引入额外扩展解析差异
    fun buildCurrentChecklist(): io.github.yaoiwi.anxinlauncher.FamilyChecklist {
        val canDial = try {
            android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:10086"))
                .resolveActivity(context.packageManager) != null
        } catch (_: Throwable) { true }
        val baseInput = ElderHealthCheck.Input(
        permissionGranted = permissionItems.count {
            context.checkSelfPermission(it.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
        },
        permissionTotal = permissionItems.size,
        keepAlive = ElderKeepAlive.status(context),
        accessibilityOn = try { WeChatCallLauncher.isAccessibilityEnabledInSettings(context) } catch (_: Throwable) { false },
        accessibilityConnecting = try {
            WeChatCallLauncher.isAccessibilityEnabledInSettings(context) && !WeChatCallLauncher.isAccessibilityConnected(context)
        } catch (_: Throwable) { false },
        wechatInstalled = WeChatCallLauncher.isWeChatInstalled(context),
        wechatVersion = WeChatCallLauncher.weChatVersion(context),
        lastBackupAtMs = prefs.lastBackupAtMs,
        hasBackupData = familyCount > 0 || medsCount > 0 || remindersCount > 0 ||
            !io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(infoCard),
        pinEnabled = prefs.pinEnabled && prefs.hasPin,
        sosSmsOn = prefs.sosAutoSms,
        sosSmsPermissionGranted = try {
            context.checkSelfPermission(android.Manifest.permission.SEND_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) { smsGranted },
            wizardDone = prefs.setupWizardDone,
            nowMs = System.currentTimeMillis(),
        )
        return io.github.yaoiwi.anxinlauncher.buildFamilyChecklist(
            baseInput,
            contactCount = try { ElderFamilyStore(context).load().size } catch (_: Throwable) { familyCount },
            canOpenDialer = canDial,
        )
    }

    fun weatherSummaryLine(): String {
        // 订阅 weatherTick 使设置/弹窗改完立即刷新本行文案
        val tick = weatherTick
        val _unused = tick
        if (!prefs.weatherEnabled) return "未开启（默认关闭）。点这里选城市并测试联网；免 Key，不读定位，不可点不播报"
        val city = prefs.weatherCityName.ifBlank { "未选城市" }
        val cached = try { io.github.yaoiwi.anxinlauncher.ElderWeather.cachedReading(context) } catch (_: Throwable) { null }
        val w = if (cached != null) "当前 ${io.github.yaoiwi.anxinlauncher.ElderWeatherLogic.primaryLine(cached)}（${io.github.yaoiwi.anxinlauncher.ElderWeatherLogic.rangeLine(cached)}）" else "等待首次刷新"
        return "已开启：$city · $w（点这里换城市 / 立即刷新测试）"
    }

    // v0.15.0：家属配置清单——必要 2 项 + 建议项，只列缺项，已完成折叠
    fun openHealthCheck() {
        familyChecklist = buildCurrentChecklist()
        showHealthCheck = true
    }

    // v0.13.0：设置页搜索——按分组标题与设置行关键词过滤；空白搜索词时所有内容原样显示
    val search = remember(settingsQuery) { ElderSettingsSearch(settingsQuery) }
    val allCommon = search.sectionAll(K.TITLE_COMMON)
    val sCommon = search.sectionVisible(K.TITLE_COMMON, K.COMMON_ROWS)
    val allDesktop = search.sectionAll(K.TITLE_DESKTOP)
    val sDesktop = search.sectionVisible(K.TITLE_DESKTOP, K.DESKTOP_ROWS)
    val allTiles = search.sectionAll(K.TITLE_TILES)
    val sTiles = search.sectionVisible(K.TITLE_TILES, K.TILE_ROWS)
    val allFamily = search.sectionAll(K.TITLE_FAMILY)
    val sFamily = search.sectionVisible(K.TITLE_FAMILY, K.FAMILY_ROWS)
    val allInfo = search.sectionAll(K.TITLE_INFO)
    val sInfo = search.sectionVisible(K.TITLE_INFO, K.INFO_ROWS)
    val allMeds = search.sectionAll(K.TITLE_MEDS)
    val sMeds = search.sectionVisible(K.TITLE_MEDS, K.MEDS_ROWS)
    val allAux = search.sectionAll(K.TITLE_AUX)
    val sAux = search.sectionVisible(K.TITLE_AUX, K.AUX_ROWS)
    val allCall = search.sectionAll(K.TITLE_CALL)
    // 微信通话助手未开启时不显示「自动接听 / 关闭助手」两行，搜索也不应把它们算进可见分组
    val visibleCallRows = remember(wxHelperOn) {
        if (wxHelperOn) K.CALL_ROWS
        else K.CALL_ROWS.filter { it != K.WX_AUTO_ANSWER && it != K.WX_DISABLE }
    }
    val sCall = search.sectionVisible(K.TITLE_CALL, visibleCallRows)
    val allRemote = search.sectionAll(K.TITLE_REMOTE)
    val sRemote = search.sectionVisible(K.TITLE_REMOTE, K.REMOTE_ROWS)
    val allLook = search.sectionAll(K.TITLE_LOOK)
    val sLook = search.sectionVisible(K.TITLE_LOOK, K.LOOK_ROWS)
    val allPin = search.sectionAll(K.TITLE_PIN)
    val sPin = search.sectionVisible(K.TITLE_PIN, K.PIN_ROWS)
    val allBackup = search.sectionAll(K.TITLE_BACKUP)
    val sBackup = search.sectionVisible(K.TITLE_BACKUP, K.BACKUP_ROWS)
    val allAbout = search.sectionAll(K.TITLE_ABOUT)
    val sAbout = search.sectionVisible(K.TITLE_ABOUT, K.ABOUT_ROWS)
    val anyResult = sCommon || sDesktop || sTiles || sFamily || sInfo || sMeds || sAux ||
        sCall || sRemote || sLook || sPin || sBackup || sAbout

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
        Text("安心桌面 · 子女设置", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = SettingsInk)
        Spacer(Modifier.height(4.dp))
        Text(
            "独立长辈桌面：无 root 可用，不联网；「打电话」内置联系人列表（授权读取）与拨号键盘，一键直拨需手动开启并授权。",
            fontSize = 14.sp, color = SettingsSubInk,
        )

        // v0.13.0：设置页搜索框（输入即过滤下方设置分组，清空恢复全部）
        Spacer(Modifier.height(12.dp))
        TextField(
            value = settingsQuery,
            onValueChange = { settingsQuery = it },
            label = "搜索设置（如：夜间勿扰、备份、权限、字号）",
            modifier = Modifier.fillMaxWidth(),
        )
        if (search.active) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (anyResult) "已按「${settingsQuery.trim()}」筛选，只显示相关设置"
                    else "没有找到相关设置，换个词试试",
                    fontSize = 13.sp,
                    color = SettingsSubInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "清空搜索",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsAccent,
                    modifier = Modifier
                        .clickable { settingsQuery = "" }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // 未开启 PIN 时给出提醒（默认不强制，避免第一次打开就被挡）；搜索时隐藏，让结果更集中
        if (!pinEnabled && !search.active) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SettingsHintBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column {
                    Text(
                        "还没开启 PIN 保护",
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "设置一个 4~8 位数字密码，进入设置页时需先验证。",
                        fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    AppButton(text = "设置 PIN 并开启保护", onClick = { showPinEdit = true })
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— v0.11.1 常用设置（置顶：子女最常处理的几项不用往下翻 30 多项） ——
        if (sCommon) {
            Text("常用设置", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    var shown = false
                    if (search.rowVisible(K.HEALTH, allCommon)) {
                        val preview = buildCurrentChecklist()
                        ActionRow(
                            title = "家属配置清单",
                            summary = preview.summaryLine + "（必要：联系人与打电话；已完成项自动收起）",
                            onClick = { openHealthCheck() },
                        )
                        shown = true
                    }
                    if (search.rowVisible(K.PERMISSIONS, allCommon)) {
                        if (shown) SectionDivider()
                        ActionRow(
                            title = "权限管理（已允许 ${permissionStatus.values.count { it }}/${permissionItems.size} 项）",
                            summary = "首次使用时逐项申请的权限都在这里；可单独允许或到系统设置里关闭",
                            onClick = { showPermissionGuide = true },
                        )
                        shown = true
                    }
                    if (search.rowVisible(K.KEEP_ALIVE, allCommon)) {
                        if (shown) SectionDivider()
                        ActionRow(
                            title = "保持运行（保活检查）",
                            summary = ElderKeepAlive.summary(keepAliveStatus),
                            onClick = {
                                keepAliveStatus = ElderKeepAlive.status(context)
                                showKeepAlive = true
                            },
                        )
                        shown = true
                    }
                    if (search.rowVisible(K.TILES, allCommon)) {
                        if (shown) SectionDivider()
                        ActionRow(
                            title = "管理桌面磁贴",
                            summary = "当前 ${tiles.size} 张，可不限数量添加、改名、删除、调顺序",
                            onClick = { showTiles = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— 桌面 ——
        if (sDesktop) {
            Text("桌面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    var shown = false
                    if (search.rowVisible(K.DEFAULT_HOME, allDesktop)) {
                        ActionRow(
                            title = "设为默认桌面",
                            summary = "设为系统默认桌面后，按 Home 键就进入长辈桌面",
                            onClick = { openDefaultHomeSettings(context, roleLauncher) },
                        )
                        shown = true
                    }
                    if (search.rowVisible(K.PREVIEW_HOME, allDesktop)) {
                        if (shown) SectionDivider()
                        ActionRow(
                            title = "预览长辈桌面",
                            summary = "先看看长辈看到的界面长什么样",
                            onClick = { context.startActivity(Intent(context, ElderHomeActivity::class.java)) },
                        )
                        shown = true
                    }
                    if (search.rowVisible(K.RETURN_SYSTEM, allDesktop)) {
                        if (shown) SectionDivider()
                        ActionRow(
                            title = "返回系统桌面",
                            summary = "临时切回手机原来的桌面；该出口放在这里，避免老人首屏误触离开（设了 PIN 时需先验证）",
                            onClick = {
                                if (prefs.needsGate()) showExitPin = true else returnToOriginalLauncher(context)
                            },
                        )
                        shown = true
                    }
                    // v0.13.0：锁定桌面布局（防老人长按误改卡片）
                    if (search.rowVisible(K.LOCK_LAYOUT, allDesktop)) {
                        if (shown) SectionDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("锁定桌面布局", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (lockLayout) "已锁定：桌面长按卡片不再进入编辑，老人不会误删或改乱卡片；要调整请先在这里关闭"
                                    else "未锁定（默认）：桌面长按卡片可编辑；开启后长按只提示「桌面已锁定」，防老人误改",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (lockLayout) "关闭" else "开启", onClick = {
                                val next = !lockLayout
                                prefs.lockHomeLayout = next
                                lockLayout = next
                                toast(
                                    context,
                                    if (next) "已锁定桌面：长按卡片不会进入编辑；要改卡片请回到这里关闭"
                                    else "已解锁桌面：回到桌面长按卡片可以编辑了",
                                )
                            })
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— 磁贴 ——
        if (sTiles) {
            Text("桌面磁贴", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    if (search.rowVisible(K.TILES, allTiles)) {
                        ActionRow(
                            title = "管理桌面磁贴",
                            summary = "当前 ${tiles.size} 张，可不限数量添加、改名、删除、调顺序；桌面可上下滑动，首页长按卡片也能直接编辑",
                            onClick = { showTiles = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— 家人（v0.2.0） ——
        if (sFamily) {
            Text("家人", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    if (search.rowVisible(K.FAMILY, allFamily)) {
                        ActionRow(
                            title = "管理家人",
                            summary = if (familyCount == 0) {
                                "还没有添加。添加后桌面「家人」磁贴、紧急求助页都能直接点；最多 ${ElderFamily.MAX_CONTACTS} 位"
                            } else {
                                "已添加 $familyCount 位（最多 ${ElderFamily.MAX_CONTACTS} 位）；点家人头像可换照片，不需要通讯录权限"
                            },
                            onClick = { showFamily = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— 紧急信息卡（v0.4.0） ——
        if (sInfo) {
            Text("紧急信息卡", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    if (search.rowVisible(K.INFO_CARD, allInfo)) {
                        ActionRow(
                            title = if (io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(infoCard)) "填写紧急信息卡" else "编辑紧急信息卡（已填写）",
                            summary = "大字住址、血型、病史、过敏、常用药；住址支持一键导航回家。" +
                                "桌面添加「信息卡」磁贴即可点开，紧急求助页也会出现入口",
                            onClick = { showInfoCardEdit = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // —— 吃药提醒（v0.4.1） ——
        if (sMeds) {
            Text("吃药提醒", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    if (search.rowVisible(K.MEDS, allMeds)) {
                        ActionRow(
                            title = if (medsCount == 0) "设置吃药提醒" else "管理吃药提醒（已设 $medsCount 种）",
                            summary = "每天定时在锁屏上全屏大字提醒，老人点「已服用」即可；可选药盒照片（“照着这盒吃”）",
                            onClick = { showMeds = true },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

                if (sAux) {
    // —— 长辈辅助（v0.5.0）——
            Text("长辈辅助", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                        var shown = false
                        if (search.rowVisible(K.PERMISSIONS, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "权限管理（已允许 ${permissionStatus.values.count { it }}/${permissionItems.size} 项）",
                            summary = "首次使用时逐项申请的权限都在这里；可单独允许或到系统设置里关闭",
                            onClick = { showPermissionGuide = true },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.KEEP_ALIVE, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "保持运行（保活检查）",
                            summary = ElderKeepAlive.summary(keepAliveStatus),
                            onClick = {
                                keepAliveStatus = ElderKeepAlive.status(context)
                                showKeepAlive = true
                            },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.MISSED, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = if (callLogGranted) "未接来电提醒：已就绪" else "未接来电提醒：点此授权",
                            summary = "授权后可在「管理桌面磁贴」加「未接来电」卡，桌面时钟下也会提示有几个漏接电话，点一下直接回拨",
                            onClick = {
                                if (!callLogGranted) callLogPermissionLauncher.launch(android.Manifest.permission.READ_CALL_LOG)
                                else toast(context, "已授权，去「管理桌面磁贴」添加「未接来电」卡片吧")
                            },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.SOS_SMS, allAux)) {
                            if (shown) SectionDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("紧急求助自动短信", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    when {
                                        sosAutoSms && !smsGranted -> "已开启但「发送短信」权限未允许（可能被系统收回）！短信发不出，请点右侧重新授权"
                                        sosAutoSms -> "已开启：长按 2 秒进紧急求助时，自动给指定最多 3 位家人发求助短信并附位置（无定位附住址）"
                                        else -> "未开启（默认）：仅打开紧急求助拨号页；开启需授权短信与粗略定位"
                                    },
                                    fontSize = 13.sp, lineHeight = 19.sp,
                                    color = if (sosAutoSms && !smsGranted) MiuixTheme.colorScheme.error else SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (sosAutoSms) "关闭" else "开启", onClick = {
                                if (sosAutoSms) {
                                    prefs.sosAutoSms = false
                                    sosAutoSms = false
                                    toast(context, "已关闭紧急求助自动短信")
                                } else {
                                    sosPermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.SEND_SMS,
                                            android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                        )
                                    )
                                }
                            })
                        }
                        ActionRow(
                            title = if (sosAutoSms && !smsGranted) "紧急短信接收人（注意：短信权限缺失）" else "紧急短信接收人",
                            summary = run {
                                val t = sosRecipientsTick
                                val _unused = t
                                try { io.github.yaoiwi.anxinlauncher.ElderSosSms.recipientSummary(familyStore.load(), sosRecipientIds) }
                                catch (_: Throwable) { "点这里选择最多 3 位接收求助短信的家人" }
                            },
                            onClick = { showSosRecipients = true },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.REMINDERS, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = if (remindersCount == 0) "通用提醒（复诊 / 缴费 / 生日）" else "管理通用提醒（已设 $remindersCount 条）",
                            summary = "按仅一次 / 每天 / 每月 / 每年重复，到点锁屏全屏大字提醒；与吃药提醒相互独立",
                            onClick = { showReminders = true },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.REPEAT_RING, allAux)) {
                            if (shown) SectionDivider()
                        // v0.9.0：提醒未确认重复响铃（吃药与日程共用）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("提醒没确认就重复响铃", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (repeatUnconfirmed) "已开启：吃药 / 日程响铃后，没点「已服用」或「知道了」就每 10 分钟再响一次，最多 3 次"
                                    else "未开启：每项提醒只响一次，错过后只在桌面顶部提示",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (repeatUnconfirmed) "关闭" else "开启", onClick = {
                                val next = !repeatUnconfirmed
                                prefs.repeatUnconfirmed = next
                                repeatUnconfirmed = next
                                toast(context, if (next) "已开启：提醒未确认会每 10 分钟再响，最多 3 次" else "已关闭：提醒只响一次")
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.SPEAK_REMINDERS, allAux)) {
                            if (shown) SectionDivider()
                        // v0.12.0：提醒到点语音播报（吃药 / 日程共用）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("提醒到点语音播报", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (speakReminders) "已开启：吃药 / 日程提醒弹出时朗读「该吃药了，请服用：降压药」或「日程提醒：复诊」"
                                    else "未开启：提醒只显示全屏大字，不朗读",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (speakReminders) "关闭" else "开启", onClick = {
                                val next = !speakReminders
                                prefs.speakReminders = next
                                speakReminders = next
                                toast(context, if (next) "已开启提醒语音播报" else "已关闭提醒语音播报")
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.QUIET_HOURS, allAux)) {
                            if (shown) SectionDivider()
                        // v0.12.0：夜间勿扰（22:00–07:00 推迟到早上 7:00）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("夜间勿扰（22:00–07:00）", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    io.github.yaoiwi.anxinlauncher.ElderQuietHours.summary(quietHours),
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (quietHours) "关闭" else "开启", onClick = {
                                val next = !quietHours
                                prefs.quietHours = next
                                quietHours = next
                                toast(context, if (next) "已开启夜间勿扰：夜里提醒推迟到早上 7:00" else "已关闭夜间勿扰：夜里提醒照常响铃")
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.VOICE_ENGINE, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "语音引擎与报时（点一下报时 / 整点自动报时）",
                            summary = ElderSpeech.diagnose(context) +
                                " · 整点自动报时：" + (if (hourlyChime) "已开启（7:00–21:00）" else "未开启"),
                            onClick = { showVoiceEngine = true },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.LOG, allAux)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "运行日志（手机型号 / 微信版本 / 自动拨打步骤）",
                            summary = "点微信语音 / 视频磁贴后卡住或退出时，可在这里查看、复制日志发给子女排查；只存本机、不上传",
                            onClick = { showLog = true },
                        )
            
                            shown = true
                        }
                    }
            }
            Spacer(Modifier.height(14.dp))
        }

                if (sCall) {
    // —— 通话与微信（v0.3.0） ——
            Text("通话与微信", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                        var shown = false
                        if (search.rowVisible(K.DIRECT_DIAL, allCall)) {
                            if (shown) SectionDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("一键直拨电话", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (directDial) "已开启：家人页/联系人卡/「打电话」页直接呼出，双卡按默认电话卡拨打（紧急求助页仍需按绿色拨号键确认）"
                                    else "未开启（默认）：自动打开系统拨号盘并填好号码，由老人按绿色拨号键确认",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (directDial) "关闭" else "开启", onClick = {
                                if (directDial) {
                                    prefs.directDial = false
                                    directDial = false
                                    toast(context, "已关闭一键直拨，恢复先打开拨号盘确认")
                                } else {
                                    callPermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.CALL_PHONE,
                                            android.Manifest.permission.READ_PHONE_STATE,
                                        )
                                    )
                                }
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.SIM, allCall)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "默认电话卡（双卡不再每次选卡）",
                            summary = io.github.yaoiwi.anxinlauncher.ElderCallSim.status(context) +
                                if (io.github.yaoiwi.anxinlauncher.ElderCallSim.hasPhoneState(context)) " · 点此选择卡1/卡2" else "",
                            onClick = {
                                // v0.8.1：可主动选择「跟随系统 / 卡1 / 卡2」，不再只能沿用系统默认卡
                                if (!io.github.yaoiwi.anxinlauncher.ElderCallSim.hasPhoneState(context)) {
                                    simPickPermissionLauncher.launch(android.Manifest.permission.READ_PHONE_STATE)
                                } else {
                                    showSimPick = true
                                }
                            },
                        )
                            shown = true
                        }
                        if (search.rowVisible(K.ANNOUNCE_CALLER, allCall)) {
                            if (shown) SectionDivider()
                        // v0.9.0：家人来电语音播报（只播报「管理家人」里的号码）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("家人来电语音播报", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (announceCaller) "已开启：家人打来电话时播报「XX 来电话了，快接电话」；只播报家人名单里的号码"
                                    else "未开启：来电时只响铃，不播报姓名",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (announceCaller) "关闭" else "开启", onClick = {
                                if (announceCaller) {
                                    prefs.announceCaller = false
                                    announceCaller = false
                                    toast(context, "已关闭来电语音播报")
                                } else {
                                    val ok = context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) ==
                                        android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                        context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                                        android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        prefs.announceCaller = true
                                        announceCaller = true
                                        toast(context, "已开启家人来电播报")
                                    } else {
                                        announcePermissionLauncher.launch(
                                            arrayOf(
                                                android.Manifest.permission.READ_PHONE_STATE,
                                                android.Manifest.permission.READ_CALL_LOG,
                                            )
                                        )
                                    }
                                }
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.WARN_STRANGER, allCall)) {
                            if (shown) SectionDivider()
                        // v0.11.1：陌生来电提醒（不在家人名单的号码也播报，提醒防诈骗）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("陌生来电语音提醒", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (warnStranger) "已开启：不在家人名单里的号码来电时播报「陌生号码来电话了，请小心，不要随便转账」"
                                    else "未开启：陌生号码来电只响铃，不播报",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (warnStranger) "关闭" else "开启", onClick = {
                                if (warnStranger) {
                                    prefs.warnStranger = false
                                    warnStranger = false
                                    toast(context, "已关闭陌生来电语音提醒")
                                } else {
                                    val ok = context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) ==
                                        android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                        context.checkSelfPermission(android.Manifest.permission.READ_CALL_LOG) ==
                                        android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        prefs.warnStranger = true
                                        warnStranger = true
                                        toast(context, "已开启陌生来电提醒")
                                    } else {
                                        strangerPermissionLauncher.launch(
                                            arrayOf(
                                                android.Manifest.permission.READ_PHONE_STATE,
                                                android.Manifest.permission.READ_CALL_LOG,
                                            )
                                        )
                                    }
                                }
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.RETURN_HOME_CALL, allCall)) {
                            if (shown) SectionDivider()
                        // v0.12.0：挂断电话自动回桌面（仅从安心桌面拨出的系统电话）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("挂断电话自动回桌面", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (returnHomeAfterCall) {
                                        val wxNote = if (wxHelperOn) "从桌面拨出的系统电话，以及本桌面发起或来电接通的微信语音/视频挂断后" else "从桌面拨出的系统电话挂断后（微信通话回桌面还需开启下方微信通话助手）"
                                        "已开启：${wxNote}自动回到桌面；若挂断前主动切去别的应用，不强行拉回"
                                    } else "未开启：挂断后停在原应用，需要老人自己回到桌面",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.padding(start = 8.dp))
                            AppButton(text = if (returnHomeAfterCall) "关闭" else "开启", onClick = {
                                val next = !returnHomeAfterCall
                                prefs.returnHomeAfterCall = next
                                returnHomeAfterCall = next
                                toast(context, if (next) "已开启：挂断电话后自动回桌面" else "已关闭：挂断电话后不自动回桌面")
                            })
                        }
                            shown = true
                        }
                        if (search.rowVisible(K.WX_HELPER, allCall)) {
                            if (shown) SectionDivider()
                        val wxVersionText = remember(wxHelperOn) { WeChatCallLauncher.weChatVersion(context) }
                        val wxLastSuccessText = remember(wxLastSuccessAt) {
                            if (wxLastSuccessAt > 0L) SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(wxLastSuccessAt))
                            else "还没有记录"
                        }
                        ActionRow(
                            title = when {
                                !wxHelperOn -> "微信通话助手：未开启"
                                wxHelperConnected -> "微信通话助手：已开启"
                                else -> "微信通话助手：已开启（连接中）"
                            },
                            summary = when {
                                !wxHelperOn ->
                                    "微信语音/视频、收款码与扫一扫共用；点这里去系统无障碍开启「安心桌面 · 微信通话助手」"
                                !wxHelperConnected ->
                                    "系统开关还开着，服务正在自动重连（刚开机或刚更新后稍等片刻即可，无需反复开关）· 最近成功拨出：$wxLastSuccessText"
                                else ->
                                    "微信 $wxVersionText · 最近成功拨出：$wxLastSuccessText · 点这里去系统无障碍设置"
                            },
                            onClick = {
                                wxHelperOn = WeChatCallLauncher.isAccessibilityEnabledInSettings(context)
                                wxHelperConnected = WeChatCallLauncher.isAccessibilityConnected(context)
                                WeChatCallLauncher.openAccessibilitySettings(context)
                            },
                        )
                        // v0.8.0：自检（只读不点、不拨出）：检测服务、微信版本与能否读取微信界面
                            shown = true
                        }
                        if (search.rowVisible(K.WX_PROBE, allCall)) {
                            if (shown) SectionDivider()
                        ActionRow(
                            title = "微信通话助手自检",
                            summary = "检查无障碍服务、微信版本与能否读取微信界面；只读不点按钮、不拨出，结束后自动返回并显示结果",
                            onClick = {
                                val connected = try { WeChatCallLauncher.isAccessibilityConnected(context) } catch (_: Throwable) { false }
                                wxHelperOn = try { WeChatCallLauncher.isAccessibilityEnabledInSettings(context) } catch (_: Throwable) { connected }
                                wxHelperConnected = connected
                                when {
                                    !connected -> showWxProbeNotReady = true
                                    !WeChatCallLauncher.isWeChatInstalled(context) -> toast(context, "还没有安装微信，请先安装微信")
                                    else -> showWxProbeConfirm = true
                                }
                            },
                        )
                            shown = true
                        }
                        if (wxHelperOn && (search.rowVisible(K.WX_AUTO_ANSWER, allCall) || search.rowVisible(K.WX_DISABLE, allCall))) {
                            if (search.rowVisible(K.WX_AUTO_ANSWER, allCall)) {
                                if (shown) SectionDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("微信来电自动接听", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        if (wxAutoAnswer) "已开启：子女打微信语音/视频过来会自动接听；只认「管理家人」里的微信备注名/姓名"
                                        else "未开启（默认）：来电仍需老人自己点绿色接听键；开启后只自动接听家人来电",
                                        fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                    )
                                }
                                Spacer(Modifier.padding(start = 8.dp))
                                AppButton(
                                    text = if (wxAutoAnswer) "关闭" else "开启",
                                    onClick = {
                                        val next = !wxAutoAnswer
                                        prefs.wxAutoAnswer = next
                                        WeChatCallAccessibilityService.instance?.setAutoAnswer(next)
                                        wxAutoAnswer = next
                                        toast(
                                            context,
                                            if (next) "已开启自动接听（需保持「微信通话助手」开启）"
                                            else "已关闭自动接听，来电恢复手动接听",
                                        )
                                    },
                                )
                            }
                                shown = true
                            }
                            if (search.rowVisible(K.WX_DISABLE, allCall)) {
                                if (shown) SectionDivider()
                            ActionRow(
                                title = "关闭微信通话助手",
                                summary = "跳到系统无障碍设置，将「安心桌面 · 微信通话助手」开关关闭即可",
                                onClick = { WeChatCallLauncher.openAccessibilitySettings(context) },
                            )
                
                                shown = true
                            }
                        }
                    }
            }
            Spacer(Modifier.height(14.dp))
        }

                if (sRemote) {
    // —— 远程看护（v0.12.0：短信报平安 / 找手机） ——
            Text("远程看护", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column {
                    if (search.rowVisible(K.REMOTE_SMS, allRemote)) {
                        ActionRow(
                            title = if (remoteSms) "短信报平安 / 找手机：已开启" else "短信报平安 / 找手机：未开启",
                            summary = when {
                                remoteSms && smsGranted && notificationAccess ->
                                    "家人发「报平安」自动回复电量、吃药确认与住址；发「找手机」响铃亮屏。只认家人号码"
                                remoteSms ->
                                    "已打开，但还缺${if (!smsGranted) "短信权限" else ""}${if (!smsGranted && !notificationAccess) "和" else ""}${if (!notificationAccess) "通知使用权" else ""}，点这里补齐"
                                else ->
                                    "家人发短信「报平安」自动回复电量、吃药情况与住址；发「找手机」响铃。需短信权限与通知使用权，默认关闭"
                            },
                            onClick = {
                                notificationAccess = ElderRemoteSms.hasNotificationAccess(context)
                                showRemoteSms = true
                            },
                        )

                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

                if (sLook) {
    // —— 长辈界面（v0.2.0） ——
            Text("长辈界面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            AppCard {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    var shownLook = false
                    if (search.rowVisible(K.FONT, allLook)) {
                                            Text("桌面字号", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                "当前：${ElderFontTier.label(fontTier)}。只放大长辈桌面（时钟、磁贴、家人页、求助页），不影响本页和系统字体。",
                                                fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                listOf(ElderFontTier.STANDARD, ElderFontTier.LARGE, ElderFontTier.XLARGE).forEach { tier ->
                                                    val selected = tier == ElderFontTier.clamp(fontTier)
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(if (selected) SettingsAccentFill else SettingsSegmentOff)
                                                            .clickable {
                                                                prefs.fontTier = tier
                                                                fontTier = tier
                                                                toast(context, "桌面字号已设为「${ElderFontTier.label(tier)}」，回桌面即生效")
                                                            },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = if (selected) "${ElderFontTier.label(tier)} ✓" else ElderFontTier.label(tier),
                                                            fontSize = 16.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) SettingsOnAccent else SettingsInk,
                                                        )
                                                    }
                                                }
                                            }
                        shownLook = true
                    }
                    if (search.rowVisible(K.DARK_MODE, allLook)) {
                        if (shownLook) {
                            Spacer(Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                            Spacer(Modifier.height(14.dp))
                        }
                        Text("界面颜色", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "当前：${ElderGuard.darkModeSummary(darkThemeMode, systemDark)}。跟随系统时会随手机深色模式自动切换，也可手动固定浅色或深色；只影响安心桌面、家人页、求助页、子女设置和 PIN 验证页，不改系统主题。",
                            fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                ElderGuard.DARK_MODE_SYSTEM to "跟随系统",
                                ElderGuard.DARK_MODE_LIGHT to "浅色",
                                ElderGuard.DARK_MODE_DARK to "深色",
                            ).forEach { (mode, label) ->
                                val selected = ElderGuard.normalizeDarkMode(darkThemeMode) == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) SettingsAccentFill else SettingsSegmentOff)
                                        .clickable(enabled = !selected) { onDarkModeChange(mode) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (selected) "$label ✓" else label,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) SettingsOnAccent else SettingsInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        shownLook = true
                    }
                    if (search.rowVisible(K.HOME_STYLE, allLook)) {
                        if (shownLook) {
                            Spacer(Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                            Spacer(Modifier.height(14.dp))
                        }
                        // v0.4.3：磁贴主题——两种桌面风格可随时切换
                        Text("磁贴主题", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "当前：${ElderHomeStyle.label(homeStyle)}。Windows 开始屏幕：顶部固定大时钟 + 纯平色块动态磁贴，底部名称常驻；简约卡片：白底圆角一行一张；大字单列：整行一块超大磁贴。长按卡片可换颜色、调单卡大小。",
                            fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                ElderHomeStyle.CLASSIC to "简约卡片",
                                ElderHomeStyle.WINDOWS to "Windows 磁贴",
                                ElderHomeStyle.SINGLE to "大字单列",
                            ).forEach { (style, label) ->
                                val selected = style == ElderHomeStyle.clamp(homeStyle)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) SettingsAccentFill else SettingsSegmentOff)
                                        .clickable {
                                            prefs.homeStyle = style
                                            homeStyle = style
                                            toast(context, "磁贴主题已设为「${ElderHomeStyle.label(style)}」，回桌面即生效")
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (selected) "$label ✓" else label,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) SettingsOnAccent else SettingsInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                        Spacer(Modifier.height(14.dp))

                        Text("磁贴大小", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "仅「Windows 开始屏幕」主题生效。默认「统一大磁贴」：每行两块等大正方形，整齐好认；也可选「大小混排」（小方、宽条、大方块交错拼图），或长按桌面磁贴单独定大小。",
                            fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "统一大磁贴", 1 to "大小混排").forEach { (modeVal, modeName) ->
                                val selected = tileSizeMode == modeVal
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) SettingsAccentFill else SettingsSegmentOff)
                                        .clickable {
                                            prefs.tileSizeMode = modeVal
                                            tileSizeMode = prefs.tileSizeMode
                                            toast(context, "磁贴大小已设为「${modeName}」，回桌面即生效")
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (selected) "$modeName ✓" else modeName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) SettingsOnAccent else SettingsInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("动态磁贴轮播", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (liveTileRotate) "已开启：吃药时间、未接来电、家人名字等会在磁贴上半区慢速切换；底部名称永远不动"
                                    else "已关闭（默认）：磁贴上半区固定显示图标，不自动翻面；需要看动态信息可点右边开启",
                                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            AppButton(text = if (liveTileRotate) "关闭" else "开启", onClick = {
                                val next = !liveTileRotate
                                prefs.liveTileRotate = next
                                liveTileRotate = next
                            })
                        }

                        shownLook = true
                    }
                    if (search.rowVisible(K.WEATHER, allLook)) {
                        if (shownLook) {
                            Spacer(Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SettingsDivider))
                            Spacer(Modifier.height(14.dp))
                        }
                        ActionRow(
                            title = "天气（显示在大时间旁）",
                            summary = weatherSummaryLine(),
                            onClick = { showWeatherSettings = true },
                        )
                        shownLook = true
                    }
            }
            }
            Spacer(Modifier.height(14.dp))
        }

                if (sPin) {
            // —— PIN ——
                    Text("子女设置 PIN 保护", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
                    Spacer(Modifier.height(6.dp))
                    AppCard {
                        Column {
                                var shown = false
                                if (search.rowVisible(K.PIN, allPin)) {
                                    if (shown) SectionDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                if (pinEnabled) "PIN 保护：已开启" else "PIN 保护：未开启",
                                                fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                if (pinEnabled) "进入本设置页需先输入密码；5 分钟内免重复输"
                                                else "设置 4~8 位数字密码，开启后进入本设置页需先验证",
                                                fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                            )
                                        }
                                        Spacer(Modifier.padding(start = 8.dp))
                                        if (pinEnabled) {
                                            AppButton(text = "关闭", onClick = {
                                                prefs.pinEnabled = false
                                                pinEnabled = false
                                                toast(context, "已关闭 PIN 保护（密码保留，随时可再开）")
                                            })
                                        } else {
                                            AppButton(text = "开启", onClick = {
                                                if (prefs.hasPin) {
                                                    prefs.pinEnabled = true
                                                    pinEnabled = true
                                                    toast(context, "已开启 PIN 保护")
                                                } else {
                                                    showPinEdit = true
                                                }
                                            })
                                        }
                                    }
                                    shown = true
                                }
                                if (search.rowVisible(K.PIN, allPin)) {
                                    if (shown) SectionDivider()
                                    ActionRow(
                                        title = "设置 / 修改 PIN 密码",
                                        summary = (if (prefs.hasPin) "已设置（4~8 位数字）" else "未设置密码（4~8 位数字）") +
                                            " · 密码提示：" + (if (pinHintSaved.isNotBlank()) pinHintSaved else "未设置（可顺手填一条帮自己回忆）"),
                                        onClick = { showPinEdit = true },
                                    )

                                    shown = true
                                }
                            }
                    }
                    Spacer(Modifier.height(14.dp))
        }

                if (sBackup) {
            // —— 备份与恢复（v0.4.0） ——
                    Text("备份与恢复", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
                    Spacer(Modifier.height(6.dp))
                    AppCard {
                        Column {
                                var shown = false
                                if (search.rowVisible(K.EXPORT_BACKUP, allBackup)) {
                                    if (shown) SectionDivider()
                                    ActionRow(
                                        title = "导出备份",
                                        summary = ElderBackupHint.exportSummary(lastBackupAt, System.currentTimeMillis()),
                                        onClick = { showExportDialog = true },
                                    )
                                    shown = true
                                }
                                if (search.rowVisible(K.IMPORT_BACKUP, allBackup)) {
                                    if (shown) SectionDivider()
                                    ActionRow(
                                        title = "导入恢复",
                                        summary = "从备份文件恢复卡片、信息卡、家人和界面偏好（加密备份会先问口令）；会覆盖当前配置（PIN 不受影响）",
                                        onClick = {
                                            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                                        },
                                    )

                                    shown = true
                                }
                            }
                    }
                    Spacer(Modifier.height(20.dp))

                            if (sAbout) {
                // —— v0.15.18：关于改为直接展示简介、主要功能与特色；开源致谢保留为入口，不放下载链接 ——
                        Text("关于", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
                        Spacer(Modifier.height(6.dp))
                        AppCard {
                            Column {
                                Text(
                                    "安心桌面 v${BuildConfig.VERSION_NAME}",
                                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "给长辈用的手机桌面：大字大图标、操作简单，子女负责配置，长辈只管用。",
                                    fontSize = 12.sp, lineHeight = 18.sp, color = SettingsSubInk,
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("主要功能", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "· 大字大图标磁贴桌面，Windows / 彩色 / 简约三套主题，字号与磁贴大小可调\n" +
                                        "· 打电话：内置通讯录、大按键拨号盘、一键直拨家人、挂断自动回桌面\n" +
                                        "· 微信：视频 / 语音通话一键直拨，扫一扫、收付款码自动修正到长辈能点开\n" +
                                        "· 家人：来电播报姓名，紧急求助一键给家人发位置短信，报平安\n" +
                                        "· 提醒：吃药喝水提醒、整点报时、夜间勿扰、未接来电提醒\n" +
                                        "· 工具：天气、手电筒、放大镜、收款码等常用磁贴",
                                    fontSize = 12.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("特色", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "· 纯本地运行：不上传数据、不联网，隐私留在手机里\n" +
                                        "· 权限按需申请：用到哪项才问哪项，不搞一次性全家桶授权\n" +
                                        "· 会说话：来电报姓名、按键有语音，减少长辈看不清、点错的问题\n" +
                                        "· 防误触：关键操作有确认，双开应用选一次就记住，以后直达\n" +
                                        "· 干净：GPL-3.0 开源，无广告、无推荐、无后台悄悄下载",
                                    fontSize = 12.sp, lineHeight = 19.sp, color = SettingsSubInk,
                                )
                                Spacer(Modifier.height(10.dp))
                                SectionDivider()
                                Spacer(Modifier.height(4.dp))
                                ActionRow(
                                    title = "开源致谢",
                                    summary = "用到的开源库与参考项目共 ${ElderCredits.projects.size} 个，点进去可逐项查看并打开项目主页",
                                    onClick = { showCredits = true },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
        }
        }

        Text(
            "安心桌面 v${BuildConfig.VERSION_NAME} · GPL-3.0 开源 · 纯本地运行，不联网、免通讯录权限",
            fontSize = 12.sp, color = SettingsSubInk,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }
    // v0.13.0：备份口令加密导出 / 加密信封导入
    if (showExportDialog) {
        ElderBackupExportDialog(
            onExport = { pwd ->
                showExportDialog = false
                exportPassword = pwd
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                exportLauncher.launch("安心桌面备份-$stamp.json")
            },
            onDismiss = { showExportDialog = false },
        )
    }
    pendingEncryptedText?.let { encText ->
        ElderBackupImportPasswordDialog(
            onDecrypt = { pwd ->
                val data = try { ElderBackup.parseEncrypted(encText, pwd) } catch (_: Throwable) { null }
                if (data != null) {
                    pendingEncryptedText = null
                    pendingImport = data
                    true
                } else false
            },
            onDismiss = { pendingEncryptedText = null },
        )
    }
    if (showPinEdit) {
        ElderPinEditDialog(
            onSaved = {
                pinEnabled = true
                pinHintSaved = prefs.pinHint
                toast(context, "PIN 已保存并开启保护")
            },
            onDismiss = { showPinEdit = false },
        )
    }
    // v0.9.0：返回系统桌面前的 PIN 验证（防老人误触离开桌面）
    if (showExitPin) {
        ElderPinVerifyDialog(
            title = "返回系统桌面需验证子女密码",
            hintText = "输入 PIN 后点「确认」返回系统桌面",
            onVerified = {
                showExitPin = false
                returnToOriginalLauncher(context)
            },
            onDismiss = { showExitPin = false },
        )
    }
    if (showTiles) {
        ElderTilesDialog(
            initialTiles = tiles,
            initialLabels = tileLabels,
            initialColors = tileColors,
            onSave = { newTiles, newLabels, newColors ->
                val saved = try { ElderTileStore(context).save(newTiles, newLabels, newColors) }
                catch (_: Throwable) { ElderTileStore.Snapshot(newTiles, newLabels, newColors) }
                tiles = saved.tiles
                tileLabels = saved.labels
                tileColors = saved.colors
                toast(context, "卡片已保存，回到长辈桌面即生效")
            },
            onDismiss = { showTiles = false },
        )
    }
    if (showFamily) {
        ElderFamilyDialog(
            onDismiss = { showFamily = false },
            onCountChanged = { familyCount = it },
        )
    }
    if (showInfoCardEdit) {
        ElderInfoCardDialog(
            initial = infoCard,
            onSave = {
                infoCard = infoCardStore.save(it)
                toast(context, "信息卡已保存")
            },
            onDismiss = { showInfoCardEdit = false },
        )
    }
    if (showMeds) {
        ElderMedsDialog(
            onChanged = { medsCount = it.size },
            onDismiss = { showMeds = false },
        )
    }
    if (showReminders) {
        ElderRemindersDialog(
            initial = remindersStore.load(),
            onSave = { list ->
                val saved = remindersStore.save(list)
                remindersCount = saved.size
                ElderReminderAlarm.scheduleNext(context)
                toast(context, "通用提醒已保存（${saved.size} 条）")
            },
            onDismiss = { showReminders = false },
        )
    }
    // v0.15.0：家属配置清单弹窗（只列缺项，已完成折叠）
    if (showHealthCheck) {
        familyChecklist?.let { checklist ->
    if (showSosRecipients) {
        ElderSosRecipientsDialog(
            contacts = try { familyStore.load() } catch (_: Throwable) { emptyList() },
            initialSelectedRaw = sosRecipientIds,
            onSave = { raw ->
                prefs.sosRecipientIds = raw
                sosRecipientIds = prefs.sosRecipientIds
                sosRecipientsTick++
                showSosRecipients = false
                toast(context, "已保存紧急短信接收人")
            },
            onDismiss = { showSosRecipients = false },
        )
    }

            ElderFamilyChecklistDialog(
                checklist = checklist,
                onAction = { key ->
                    showHealthCheck = false
                    when (key) {
                        "contacts" -> showFamily = true
                        "dial", "permissions" -> showPermissionGuide = true
                        "defaultHome" -> openDefaultHomeSettings(context, roleLauncher)
                        "keepalive" -> {
                            keepAliveStatus = ElderKeepAlive.status(context)
                            showKeepAlive = true
                        }
                        "accessibility" -> WeChatCallLauncher.openAccessibilitySettings(context)
                        "sosSms" -> sosPermRepairLauncher.launch(android.Manifest.permission.SEND_SMS)
                        "backup" -> {
                            exportPassword = null
                            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                            exportLauncher.launch("安心桌面备份-$stamp.json")
                        }
                        "pin" -> showPinEdit = true
                        "wizard" -> showWizard = true
                        else -> {}
                    }
                },
                onDismiss = {
                    showHealthCheck = false
                    wxHelperOn = WeChatCallLauncher.isAccessibilityEnabledInSettings(context)
                    wxHelperConnected = WeChatCallLauncher.isAccessibilityConnected(context)
                    keepAliveStatus = ElderKeepAlive.status(context)
                    weatherTick = weatherTick + 1
                },
            )
        }
    }
    if (showWeatherSettings) {
        ElderWeatherSettingsDialog(
            onChanged = { weatherTick = weatherTick + 1 },
            onDismiss = { showWeatherSettings = false; weatherTick = weatherTick + 1 },
        )
    }
    if (showKeepAlive) {
        ElderKeepAliveDialog(
            status = keepAliveStatus,
            onOpenDefaultHome = { openDefaultHomeSettings(context, roleLauncher) },
            onIgnoreBattery = {
                if (!ElderKeepAlive.requestIgnoreBatteryOptimization(context)) {
                    toast(context, "打不开电池优化页面，请到系统设置 → 电池 → 电池优化里把「安心桌面」设为「不限制」")
                }
            },
            onOpenAutoStart = {
                if (!ElderKeepAlive.openAutoStartSettings(context)) {
                    toast(context, "已打开应用信息页，请在里面找「自启动 / 后台管理」允许安心桌面")
                }
            },
            onOpenAppDetails = { ElderKeepAlive.openAppDetails(context) },
            onDismiss = { showKeepAlive = false },
        )
    }
    if (showPermissionGuide) {
        ElderPermissionGuideDialog(
            items = permissionItems,
            status = permissionStatus,
            onGrantAll = { permissionLauncher.launch(ElderPermissions.allPermissions(Build.VERSION.SDK_INT)) },
            onGrantItem = { permissionLauncher.launch(arrayOf(it.permission)) },
            onOpenAppSettings = { ElderPermissions.openAppSettings(context) },
            onDismiss = { showPermissionGuide = false },
        )
    }
    if (showVoiceEngine) {
        ElderVoiceEngineDialog(
            diagnosis = ElderSpeech.diagnose(context),
            hourlyChime = hourlyChime,
            onToggleHourlyChime = { next ->
                prefs.hourlyChime = next
                hourlyChime = next
                if (next) {
                    ElderHourlyChime.scheduleNext(context)
                    toast(context, "已开启整点自动报时（7:00–21:00 每个整点）")
                } else {
                    ElderHourlyChime.cancel(context)
                    toast(context, "已关闭整点自动报时")
                }
            },
            onOpenTtsSettings = {
                openSystemSettings(context, "android.settings.TTS_SETTINGS")
            },
            onDismiss = { showVoiceEngine = false },
        )
    }
    if (showSimPick) {
        ElderSimPickDialog(
            current = prefs.preferredSimSlot,
            statusText = io.github.yaoiwi.anxinlauncher.ElderCallSim.status(context),
            onPick = { slot ->
                prefs.preferredSimSlot = slot
                showSimPick = false
                toast(
                    context,
                    if (slot < 0) "默认电话卡：${io.github.yaoiwi.anxinlauncher.ElderCallSim.status(context)}"
                    else "已选卡${slot + 1}；${io.github.yaoiwi.anxinlauncher.ElderCallSim.status(context)}",
                )
            },
            onDismiss = { showSimPick = false },
        )
    }
    if (showLog) {
        ElderLogDialog(onDismiss = { showLog = false })
    }
    if (showCredits) {
        ElderCreditsDialog(onDismiss = { showCredits = false })
    }
    if (showWizard) {
        ElderSetupWizardDialog(
            permissionItems = permissionItems,
            permissionStatus = permissionStatus,
            keepAliveStatus = keepAliveStatus,
            onGrantAllPermissions = { permissionLauncher.launch(ElderPermissions.allPermissions(Build.VERSION.SDK_INT)) },
            onGrantPermissionItem = { permissionLauncher.launch(arrayOf(it.permission)) },
            onOpenDefaultHome = { openDefaultHomeSettings(context, roleLauncher) },
            onIgnoreBattery = {
                if (!ElderKeepAlive.requestIgnoreBatteryOptimization(context)) {
                    toast(context, "打不开电池优化页面，请到系统设置 → 电池 → 电池优化里把「安心桌面」设为「不限制」")
                }
            },
            onOpenAutoStart = {
                if (!ElderKeepAlive.openAutoStartSettings(context)) {
                    toast(context, "已打开应用信息页，请在里面找「自启动 / 后台管理」允许安心桌面")
                }
            },
            onOpenAppDetails = { ElderKeepAlive.openAppDetails(context) },
            onOpenFamily = { showFamily = true },
            onOpenTiles = { showTiles = true },
            onOpenPin = { showPinEdit = true },
            initialStep = wizardInitialStep,
            onFinish = {
                prefs.setupWizardDone = true
                showWizard = false
                toast(context, "配置完成，祝长辈用得顺手")
            },
            onDismiss = {
                prefs.setupWizardDone = true
                showWizard = false
            },
        )
    }
    if (showRemoteSms) {
        ElderRemoteSmsDialog(
            enabled = remoteSms,
            smsGranted = smsGranted,
            notificationAccess = notificationAccess,
            onRequestSms = { remoteSmsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS) },
            onOpenNotificationAccess = {
                if (!ElderRemoteSms.openNotificationAccessSettings(context)) {
                    toast(context, "打不开通知使用权页面，请到系统设置 → 通知 → 通知使用权里开启")
                }
            },
            onEnable = {
                prefs.remoteSms = true
                remoteSms = true
                toast(context, "已开启短信报平安 / 找手机，可让家人发一条「报平安」试一下")
            },
            onDisable = {
                prefs.remoteSms = false
                remoteSms = false
                toast(context, "已关闭短信报平安 / 找手机")
            },
            onDismiss = {
                showRemoteSms = false
                notificationAccess = ElderRemoteSms.hasNotificationAccess(context)
            },
        )
    }
    pendingImport?.let { data ->
        Dialog(onDismissRequest = { pendingImport = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                    .background(MiuixTheme.colorScheme.surface).padding(20.dp),
            ) {
                Text("确认导入备份？", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "将恢复 ${data.tiles.size} 张桌面卡片、${data.family.size} 位家人" +
                        (if (data.avatars.isNotEmpty()) "（含 ${data.avatars.size} 张头像）" else "") +
                        (if (!io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(data.infoCard)) "、1 张信息卡" else "") +
                        "，并覆盖当前配置。PIN 密码不受影响。",
                    fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AppButton(text = "取消", onClick = { pendingImport = null })
                    Spacer(Modifier.width(8.dp))
                    AppButton(text = "确认导入", onClick = {
                        pendingImport = null
                        try {
                            val saved = ElderTileStore(context).save(data.tiles, data.labels)
                            tiles = saved.tiles
                            tileLabels = saved.labels
                            // v0.8.0：家人头像一并恢复（坏图/无数据时保留原状，界面回落姓名首字）
                            val restoredFamily = data.family.map { c ->
                                val b64 = data.avatars[c.id]
                                val newFile = if (!b64.isNullOrBlank()) {
                                    try { FamilyAvatars.restoreFromBase64(context, c.id, b64) } catch (_: Throwable) { null }
                                } else null
                                if (newFile != null) {
                                    if (c.avatarFile.isNotBlank() && c.avatarFile != newFile) {
                                        FamilyAvatars.delete(context, c.avatarFile)
                                    }
                                    c.copy(avatarFile = newFile)
                                } else c
                            }
                            familyStore.save(restoredFamily)
                            familyCount = restoredFamily.size
                            infoCard = infoCardStore.save(data.infoCard)
                            medsStore.save(data.meds)
                            medsCount = data.meds.size
                            ElderMedAlarm.scheduleNext(context)
                            remindersStore.save(data.reminders)
                            remindersCount = data.reminders.size
                            ElderReminderAlarm.scheduleNext(context)
                            ElderTileStore(context).save(data.tiles, data.labels, data.tileColors)
                            tileColors = data.tileColors
                            prefs.sosAutoSms = data.prefs.sosAutoSms && smsGranted
                            sosAutoSms = prefs.sosAutoSms
                            prefs.sosRecipientIds = data.prefs.sosRecipientIds
                            sosRecipientIds = prefs.sosRecipientIds
                            sosRecipientsTick++
                            prefs.wxAutoAnswer = data.prefs.wxAutoAnswer
                            WeChatCallAccessibilityService.instance?.setAutoAnswer(data.prefs.wxAutoAnswer)
                            wxAutoAnswer = data.prefs.wxAutoAnswer
                            prefs.fontTier = data.prefs.fontTier
                            fontTier = prefs.fontTier
                            prefs.homeStyle = data.prefs.homeStyle
                            homeStyle = prefs.homeStyle
                            // v0.15.6：直拨无 CALL_PHONE 权限时 prefs 也要落 false，否则下次进来开关又显示开
                            val restoredDirect = data.prefs.directDial && context.checkSelfPermission(
                                android.Manifest.permission.CALL_PHONE
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            prefs.directDial = restoredDirect
                            directDial = restoredDirect
                            prefs.speakReminders = data.prefs.speakReminders
                            speakReminders = data.prefs.speakReminders
                            prefs.quietHours = data.prefs.quietHours
                            quietHours = data.prefs.quietHours
                            prefs.returnHomeAfterCall = data.prefs.returnHomeAfterCall
                            returnHomeAfterCall = data.prefs.returnHomeAfterCall
                            prefs.lockHomeLayout = data.prefs.lockHomeLayout
                            lockLayout = prefs.lockHomeLayout
                            prefs.tileSizeMode = data.prefs.tileSizeMode
                            tileSizeMode = prefs.tileSizeMode
                            prefs.liveTileRotate = data.prefs.liveTileRotate
                            liveTileRotate = prefs.liveTileRotate
                            prefs.weatherEnabled = data.prefs.weatherEnabled
                            prefs.weatherCityCode = data.prefs.weatherCityCode
                            prefs.weatherCityName = data.prefs.weatherCityName
                            prefs.weatherCityLat = data.prefs.weatherCityLat
                            prefs.weatherCityLon = data.prefs.weatherCityLon
                            weatherTick = weatherTick + 1
                            prefs.replaceTileSpanOverrides(data.prefs.tileSpanOverrides)
                            if (data.prefs.darkModeMode != prefs.darkThemeMode) onDarkModeChange(data.prefs.darkModeMode)
                            toast(context, "已恢复备份：${saved.tiles.size} 张卡片、${data.family.size} 位家人")
                        } catch (_: Throwable) {
                            toast(context, "恢复失败，请重试")
                        }
                    })
                }
            }
        }
    }

    // v0.9.0：自检相关弹窗抽到 ElderSettingsProbeDialogs.kt，本页只保留状态与触发
    if (showWxProbeNotReady) {
        WxProbeNotReadyDialog(
            switchAlreadyOn = wxHelperOn,
            onDismiss = { showWxProbeNotReady = false },
            onOpenSettings = {
                showWxProbeNotReady = false
                WeChatCallLauncher.openAccessibilitySettings(context)
            },
        )
    }
    if (showWxProbeConfirm) {
        WxProbeConfirmDialog(
            onDismiss = { showWxProbeConfirm = false },
            onStart = {
                showWxProbeConfirm = false
                val started = try {
                    WeChatCallAccessibilityService.instance?.startProbe() == true
                } catch (_: Throwable) { false }
                if (!started) {
                    toast(context, "微信通话助手未连接，请先到系统无障碍关闭再重新打开")
                    WeChatCallLauncher.openAccessibilitySettings(context)
                } else {
                    prefs.wxProbeRequestedAtMs = System.currentTimeMillis()
                    if (!WeChatCallLauncher.openWeChatHome(context)) {
                        toast(context, "微信打不开，请确认已安装微信后再试")
                    }
                }
            },
        )
    }
    wxProbeOutcome?.let { outcome ->
        WxProbeResultDialog(
            outcome = outcome,
            onDismiss = { wxProbeOutcome = null },
            onOpenWeChat = {
                wxProbeOutcome = null
                WeChatCallLauncher.openWeChatHome(context)
            },
        )
    }
}
