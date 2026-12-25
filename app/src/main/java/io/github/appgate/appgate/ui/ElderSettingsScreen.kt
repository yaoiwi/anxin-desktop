package io.github.appgate.appgate.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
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
import io.github.appgate.appgate.BuildConfig
import io.github.appgate.appgate.ElderBackup
import io.github.appgate.appgate.ElderFamily
import io.github.appgate.appgate.ElderFamilyStore
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderHomeActivity
import io.github.appgate.appgate.ElderInfoCardStore
import io.github.appgate.appgate.ElderMedsStore
import io.github.appgate.appgate.ElderMedAlarm
import io.github.appgate.appgate.ElderPrefs
import io.github.appgate.appgate.ElderTileStore
import io.github.appgate.appgate.WeChatCallAccessibilityService
import io.github.appgate.appgate.WeChatCallLauncher
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 设置页配色跟随 ElderTheme 的语义色板，深色模式下与长辈桌面保持同一套色阶。
private val SettingsBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.bg
private val SettingsInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.ink
private val SettingsSubInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.subInk
private val SettingsAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.accent
private val SettingsAccentFill: Color
    @Composable @ReadOnlyComposable get() = elderColors.accentFill
private val SettingsOnAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.onAccent
private val SettingsDivider: Color
    @Composable @ReadOnlyComposable get() = elderColors.hairline
private val SettingsHintBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.hintBg
private val SettingsSegmentOff: Color
    @Composable @ReadOnlyComposable get() = elderColors.segmentOff

private fun loadTileSnapshot(context: Context): ElderTileStore.Snapshot =
    try { ElderTileStore(context).load() } catch (_: Exception) { ElderTileStore.Snapshot(ElderGuard.DEFAULT_TILES, emptyMap()) }

private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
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
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var pinEnabled by remember { mutableStateOf(prefs.pinEnabled && prefs.hasPin) }
    var showPinEdit by remember { mutableStateOf(false) }
    var showTiles by remember { mutableStateOf(false) }
    val initialSnap = remember { loadTileSnapshot(context) }
    var tiles by remember { mutableStateOf(initialSnap.tiles) }
    var tileLabels by remember { mutableStateOf(initialSnap.labels) }
    var directDial by remember { mutableStateOf(prefs.directDial) }
    var wxHelperOn by remember { mutableStateOf(WeChatCallLauncher.isAccessibilityConnected(context)) }
    // v0.4.1：吃药提醒 + 微信来电自动接听（声明在 ON_RESUME 观察器之前供其刷新）
    val medsStore = remember { ElderMedsStore(context) }
    var medsCount by remember { mutableStateOf(medsStore.load().size) }
    var wxAutoAnswer by remember { mutableStateOf(prefs.wxAutoAnswer) }
    val lifecycleOwner = context as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                wxHelperOn = WeChatCallLauncher.isAccessibilityConnected(context)
                directDial = prefs.directDial && context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED
                wxAutoAnswer = prefs.wxAutoAnswer
                medsCount = try { ElderMedsStore(context).load().size } catch (_: Throwable) { medsCount }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        prefs.directDial = granted
        directDial = granted
        toast(context, if (granted) "已开启一键直拨：点卡片直接呼出电话" else "未授予通话权限，保持「先填好号码、再按拨号键」")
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

    // 备份导出：走系统 SAF「新建文件」，免存储权限；文件名带时间戳
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val data = ElderBackup.BackupData(
                tiles = tiles,
                labels = tileLabels,
                infoCard = infoCard,
                family = familyStore.load(),
                meds = medsStore.load(),
                prefs = ElderBackup.PrefsSnapshot(
                    fontTier = ElderFontTier.clamp(fontTier),
                    darkMode = darkMode,
                    directDial = prefs.directDial,
                    wxAutoAnswer = prefs.wxAutoAnswer,
                    homeStyle = homeStyle,
                ),
            )
            val now = System.currentTimeMillis()
            val json = ElderBackup.build(
                data,
                exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(now)),
            ).toString()
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            toast(context, "备份已导出（PIN 与家人头像图片不在备份内）")
        } catch (_: Throwable) {
            toast(context, "导出失败，请重试或换一个位置保存")
        }
    }

    // 备份导入：先读取解析，确认覆盖后再应用（PIN 永远不被导入覆盖）
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val data = try {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            text?.let { ElderBackup.parse(it) }
        } catch (_: Throwable) { null }
        if (data == null) {
            toast(context, "不是有效的安心桌面备份文件")
        } else {
            pendingImport = data
        }
    }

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
            "独立长辈桌面：无 root 可用，不联网；选人走系统选择器免通讯录权限，一键直拨需手动开启并授权。",
            fontSize = 14.sp, color = SettingsSubInk,
        )
        Spacer(Modifier.height(14.dp))

        // 未开启 PIN 时给出提醒（默认不强制，避免第一次打开就被挡）
        if (!pinEnabled) {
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

        // —— 桌面 ——
        Text("桌面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = "设为默认桌面",
                    summary = "设为系统默认桌面后，按 Home 键就进入长辈桌面",
                    onClick = { openDefaultHomeSettings(context, roleLauncher) },
                )
                SectionDivider()
                ActionRow(
                    title = "预览长辈桌面",
                    summary = "先看看长辈看到的界面长什么样",
                    onClick = { context.startActivity(Intent(context, ElderHomeActivity::class.java)) },
                )
                SectionDivider()
                ActionRow(
                    title = "返回系统桌面",
                    summary = "临时切回手机原来的桌面；该出口放在这里，避免老人首屏误触离开",
                    onClick = { returnToOriginalLauncher(context) },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 磁贴 ——
        Text("桌面磁贴", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = "管理桌面磁贴",
                    summary = "当前 ${tiles.size} 个（最多 ${ElderGuard.MAX_TILES} 个），可改名、删除、调顺序；首页长按卡片也能直接编辑",
                    onClick = { showTiles = true },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 家人（v0.2.0） ——
        Text("家人", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = "管理家人",
                    summary = if (familyCount == 0) {
                        "还没有添加。添加后桌面「家人」磁贴、紧急求助页都能直接点；最多 ${ElderFamily.MAX_CONTACTS} 位"
                    } else {
                        "已添加 $familyCount 位（最多 ${ElderFamily.MAX_CONTACTS} 位）；只保存你挑选的家人，不需要通讯录权限"
                    },
                    onClick = { showFamily = true },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 紧急信息卡（v0.4.0） ——
        Text("紧急信息卡", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = if (io.github.appgate.appgate.ElderInfoCards.isEmpty(infoCard)) "填写紧急信息卡" else "编辑紧急信息卡（已填写）",
                    summary = "大字住址、血型、病史、过敏、常用药；住址支持一键导航回家。" +
                        "桌面添加「信息卡」磁贴即可点开，紧急求助页也会出现入口",
                    onClick = { showInfoCardEdit = true },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 吃药提醒（v0.4.1） ——
        Text("吃药提醒", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = if (medsCount == 0) "设置吃药提醒" else "管理吃药提醒（已设 $medsCount 种）",
                    summary = "每天定时在锁屏上全屏大字提醒，老人点「已服用」即可；可选药盒照片（“照着这盒吃”）",
                    onClick = { showMeds = true },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 通话与微信（v0.3.0） ——
        Text("通话与微信", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("一键直拨电话", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (directDial) "已开启：家人页/联系人卡/找联系人直接呼出（紧急求助页仍需按绿色拨号键确认）"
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
                            callPermissionLauncher.launch(android.Manifest.permission.CALL_PHONE)
                        }
                    })
                }
                SectionDivider()
                ActionRow(
                    title = if (wxHelperOn) "微信通话助手：已开启" else "微信通话助手：未开启",
                    summary = if (wxHelperOn) {
                        "点「微信语音 / 微信视频」卡片即可自动打开微信找人并拨出"
                    } else {
                        "微信语音/视频需要这个无障碍服务代点按钮；不开启时点卡片也能只打开微信手动拨"
                    },
                    onClick = {
                        wxHelperOn = WeChatCallLauncher.isAccessibilityConnected(context)
                        WeChatCallLauncher.openAccessibilitySettings(context)
                    },
                )
                if (wxHelperOn) {
                    SectionDivider()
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
                    SectionDivider()
                    ActionRow(
                        title = "关闭微信通话助手",
                        summary = "跳到系统无障碍设置，将「安心桌面 · 微信通话助手」开关关闭即可",
                        onClick = { WeChatCallLauncher.openAccessibilitySettings(context) },
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 长辈界面（v0.2.0） ——
        Text("长辈界面", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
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

                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SettingsDivider),
                )
                Spacer(Modifier.height(14.dp))

                Text("界面颜色", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                Spacer(Modifier.height(3.dp))
                Text(
                    "当前：${if (darkMode) "深色" else "浅色"}。只影响安心桌面、家人页、求助页、子女设置和 PIN 验证页，不改系统主题。",
                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(false to "浅色", true to "深色").forEach { (dark, label) ->
                        val selected = dark == darkMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) SettingsAccentFill else SettingsSegmentOff)
                                .clickable(enabled = !selected) { onDarkModeChange(dark) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (selected) "$label ✓" else label,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) SettingsOnAccent else SettingsInk,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SettingsDivider),
                )
                Spacer(Modifier.height(14.dp))

                // v0.4.3：磁贴主题——两种桌面风格可随时切换
                Text("磁贴主题", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
                Spacer(Modifier.height(3.dp))
                Text(
                    "当前：${ElderHomeStyle.label(homeStyle)}。Windows 磁贴：纯平大色块、大小混排、动态显示家人和吃药；简约卡片：白底圆角、一行一张，接近普通手机列表。",
                    fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(ElderHomeStyle.CLASSIC to "简约卡片", ElderHomeStyle.WINDOWS to "Windows 磁贴").forEach { (style, label) ->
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
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) SettingsOnAccent else SettingsInk,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— PIN ——
        Text("子女设置 PIN 保护", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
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
                SectionDivider()
                ActionRow(
                    title = "设置 / 修改 PIN 密码",
                    summary = if (prefs.hasPin) "已设置（4~8 位数字）；修改后下次进设置生效"
                    else "未设置密码（4~8 位数字）",
                    onClick = { showPinEdit = true },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // —— 备份与恢复（v0.4.0） ——
        Text("备份与恢复", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
        Spacer(Modifier.height(6.dp))
        AppCard {
            Column {
                ActionRow(
                    title = "导出备份",
                    summary = "把桌面卡片、信息卡、家人列表和界面偏好存成一个 JSON 文件（不含 PIN），换手机/备份用",
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                        exportLauncher.launch("安心桌面备份-$stamp.json")
                    },
                )
                SectionDivider()
                ActionRow(
                    title = "导入恢复",
                    summary = "从备份文件恢复卡片、信息卡、家人和界面偏好；会覆盖当前配置（PIN 不受影响）",
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    },
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        Text(
            "安心桌面 v${BuildConfig.VERSION_NAME} · GPL-3.0 开源 · 纯本地运行，不联网、免通讯录权限",
            fontSize = 12.sp, color = SettingsSubInk,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
    }
    if (showPinEdit) {
        ElderPinEditDialog(
            onSaved = {
                pinEnabled = true
                toast(context, "PIN 已保存并开启保护")
            },
            onDismiss = { showPinEdit = false },
        )
    }
    if (showTiles) {
        ElderTilesDialog(
            initialTiles = tiles,
            initialLabels = tileLabels,
            onSave = { newTiles, newLabels ->
                val saved = try { ElderTileStore(context).save(newTiles, newLabels) }
                catch (_: Throwable) { ElderTileStore.Snapshot(newTiles, newLabels) }
                tiles = saved.tiles
                tileLabels = saved.labels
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
                        (if (!io.github.appgate.appgate.ElderInfoCards.isEmpty(data.infoCard)) "、1 张信息卡" else "") +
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
                            familyStore.save(data.family)
                            familyCount = data.family.size
                            infoCard = infoCardStore.save(data.infoCard)
                            medsStore.save(data.meds)
                            medsCount = data.meds.size
                            ElderMedAlarm.scheduleNext(context)
                            prefs.wxAutoAnswer = data.prefs.wxAutoAnswer
                            WeChatCallAccessibilityService.instance?.setAutoAnswer(data.prefs.wxAutoAnswer)
                            wxAutoAnswer = data.prefs.wxAutoAnswer
                            prefs.fontTier = data.prefs.fontTier
                            fontTier = prefs.fontTier
                            prefs.homeStyle = data.prefs.homeStyle
                            homeStyle = prefs.homeStyle
                            prefs.directDial = data.prefs.directDial
                            directDial = data.prefs.directDial && context.checkSelfPermission(
                                android.Manifest.permission.CALL_PHONE
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (data.prefs.darkMode != darkMode) onDarkModeChange(data.prefs.darkMode)
                            toast(context, "已恢复备份：${saved.tiles.size} 张卡片、${data.family.size} 位家人")
                        } catch (_: Throwable) {
                            toast(context, "恢复失败，请重试")
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, summary: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
            Spacer(Modifier.height(3.dp))
            Text(summary, fontSize = 13.sp, lineHeight = 19.sp, color = SettingsSubInk)
        }
        Spacer(Modifier.padding(start = 8.dp))
        Text("›", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = SettingsAccent)
    }
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(SettingsDivider),
    )
}
