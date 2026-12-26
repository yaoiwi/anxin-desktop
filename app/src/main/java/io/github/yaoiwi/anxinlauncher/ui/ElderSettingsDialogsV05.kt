package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderReminder
import io.github.yaoiwi.anxinlauncher.ElderReminders
import io.github.yaoiwi.anxinlauncher.ReminderRepeat
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 通用提醒（复诊 / 缴费 / 生日）管理弹窗 */
@Composable
internal fun ElderRemindersDialog(
    initial: List<ElderReminder>,
    onSave: (List<ElderReminder>) -> Unit,
    onDismiss: () -> Unit,
) {
    var items by remember { mutableStateOf(initial) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("09:00") }
    var note by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf(ReminderRepeat.ONCE) }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("通用提醒（${items.size}/${ElderReminders.MAX_REMINDERS}）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "复诊、缴费、生日等日程，到点锁屏全屏大字提醒。仅一次填完整日期（2026-12-30），每月/每年填月日（12-30）。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            FullScreenReminderHint()
            Spacer(Modifier.height(2.dp))
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(items, key = { it.id }) { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${r.title} · ${r.time}" + if (r.date.isNotBlank()) " · ${r.date}" else "",
                                fontSize = 15.sp, fontWeight = FontWeight.Medium,
                            )
                            Text(
                                listOfNotNull(r.repeat.label, r.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                                fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        AppButton(text = "删除", onClick = { items = items.filterNot { it.id == r.id } })
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("添加一条提醒", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    TextField(value = title, onValueChange = { title = it.take(ElderReminders.TITLE_MAX) },
                        label = "提醒事项（如：复诊、交电费）", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("重复方式", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderRepeat.values().forEach { rep ->
                            val selected = rep == repeat
                            Box(
                                modifier = Modifier.weight(1f).height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MiuixTheme.colorScheme.primaryContainer else MiuixTheme.colorScheme.surfaceVariant)
                                    .clickable { repeat = rep },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(rep.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }
                    if (repeat != ReminderRepeat.DAILY) {
                        Spacer(Modifier.height(6.dp))
                        TextField(
                            value = date,
                            onValueChange = { date = it.take(10) },
                            label = if (repeat == ReminderRepeat.ONCE) "日期 yyyy-MM-dd（如 2026-12-30）" else "月日 MM-dd（如 12-30）",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    TextField(value = time, onValueChange = { time = it.take(5) }, label = "时间 HH:mm", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    // v0.9.0：早中晚快捷时间，点一下直接填好
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("08:00" to "早上 8 点", "12:00" to "中午 12 点", "18:00" to "傍晚 6 点", "21:00" to "晚上 9 点").forEach { (t, label) ->
                            Box(
                                modifier = Modifier.weight(1f).height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (time == t) MiuixTheme.colorScheme.primaryContainer else MiuixTheme.colorScheme.surfaceVariant)
                                    .clickable { time = t },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(label, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextField(value = note, onValueChange = { note = it.take(ElderReminders.NOTE_MAX) },
                        label = "备注（选填）", modifier = Modifier.fillMaxWidth())
                    if (err.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(err, fontSize = 12.sp, color = MiuixTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(8.dp))
                    AppButton(text = "添加提醒", onClick = {
                        val candidate = ElderReminder(
                            id = "rem:${System.currentTimeMillis()}",
                            title = title, date = date, time = time, note = note, repeat = repeat,
                        )
                        val clean = ElderReminders.sanitize(listOf(candidate))
                        when {
                            clean.isEmpty() -> err = "请填写事项、合法日期与 HH:mm 格式时间"
                            candidate.title.trim() in items.map { it.title } && candidate.time == items.firstOrNull { it.title == candidate.title.trim() }?.time ->
                                err = "相同事项与时间已在列表中"
                            items.size >= ElderReminders.MAX_REMINDERS -> err = "最多 ${ElderReminders.MAX_REMINDERS} 条提醒"
                            else -> {
                                items = items + clean
                                title = ""; date = ""; note = ""; err = ""
                            }
                        }
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "保存", onClick = { onSave(items); onDismiss() })
            }
        }
    }
}

/**
 * 首次启动子女向导（v0.10.0 起 7 步）：欢迎 → 给权限 → 保持运行（保活）→ 默认桌面 → 家人 → 磁贴 → PIN。
 * initialStep 支持从长辈桌面首次提醒直接跳到「给权限」（1）或「保活」（2）；可随时跳过。
 */
@Composable
internal fun ElderSetupWizardDialog(
    permissionItems: List<io.github.yaoiwi.anxinlauncher.ElderPermissions.Item>,
    permissionStatus: Map<String, Boolean>,
    keepAliveStatus: io.github.yaoiwi.anxinlauncher.ElderKeepAlive.Status,
    onGrantAllPermissions: () -> Unit,
    onGrantPermissionItem: (io.github.yaoiwi.anxinlauncher.ElderPermissions.Item) -> Unit,
    onOpenDefaultHome: () -> Unit,
    onIgnoreBattery: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenTiles: () -> Unit,
    onOpenPin: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
    initialStep: Int = 0,
) {
    val lastStep = 6
    var step by remember(initialStep) { mutableStateOf(initialStep.coerceIn(0, lastStep)) }
    val titles = listOf(
        "欢迎使用安心桌面",
        "第 1 步：给权限（可跳过）",
        "第 2 步：保持运行（保活）",
        "第 3 步：设为默认桌面",
        "第 4 步：添加家人",
        "第 5 步：挑桌面磁贴",
        "第 6 步：设置 PIN（可选）",
    )
    val bodies = listOf(
        "花 3 分钟，把长辈桌面配好：给权限 → 做保活 → 设默认桌面 → 加家人 → 挑大磁贴 → 设密码。以后老人按 Home 键就能直接进桌面。",
        "首次使用请按用途给权限：可一次全允许，也可只点需要的「允许」。不给权限不影响打电话、微信、家人等基础功能，以后在「权限管理」里随时补开。",
        "国产手机常会自动清理后台。请把下面几项做好：忽略电池优化、允许自启动，再在最近任务里锁定安心桌面，这样提醒和微信助手才不会被杀掉。设为默认桌面后系统也会优先保留本应用。",
        "设为默认桌面后，老人按 Home 键直接进入大字桌面，不用再找 App 图标。",
        "添加 2~6 位家人并填好微信备注名，老人就能一键打电话、打微信视频。",
        "默认有微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫；还能加收款码、付款码、吃药提醒、手电筒等，按习惯排顺序。",
        "设置 4~8 位数字密码，防止老人误改设置；长辈桌面本身永远不锁。也可以跳过。",
    )
    val actions: List<Pair<String, () -> Unit>> = listOf(
        "开始配置" to { step = 1 },
        "一次允许全部" to onGrantAllPermissions,
        "去忽略电池优化" to onIgnoreBattery,
        "去设默认桌面" to onOpenDefaultHome,
        "去添加家人" to onOpenFamily,
        "去挑磁贴" to onOpenTiles,
        "去设 PIN" to onOpenPin,
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(22.dp),
        ) {
            Text(titles[step], fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(bodies[step], fontSize = 15.sp, lineHeight = 24.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(16.dp))
            if (step == 0) {
                AppButton(text = "开始配置", modifier = Modifier.fillMaxWidth(), onClick = { step = 1 })
                Spacer(Modifier.height(8.dp))
                AppButton(text = "以后再说", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            } else {
                if (step == 1) {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(permissionItems, key = { it.key }) { item ->
                            ElderPermissionRow(
                                item = item,
                                granted = io.github.yaoiwi.anxinlauncher.ElderPermissions.isGranted(item, permissionStatus),
                                onGrant = { onGrantPermissionItem(item) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (step == 2) {
                    // v0.10.0 保活步骤：每项自带操作按钮，不再放主按钮，避免重复
                    LazyColumn(modifier = Modifier.heightIn(max = 330.dp)) {
                        item {
                            KeepAliveChecklist(
                                status = keepAliveStatus,
                                onOpenDefaultHome = onOpenDefaultHome,
                                onIgnoreBattery = onIgnoreBattery,
                                onOpenAutoStart = onOpenAutoStart,
                                onOpenAppDetails = onOpenAppDetails,
                                onOpenFullScreenSettings = onOpenFullScreenSettings,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (step != 2) {
                    // 每步只放一个主操作按钮，避免三个按钮挤一行被裁切
                    AppButton(
                        text = actions[step].first,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = step != 1 || permissionItems.any {
                            !io.github.yaoiwi.anxinlauncher.ElderPermissions.isGranted(it, permissionStatus)
                        },
                        onClick = actions[step].second,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(text = "跳过向导", onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    if (step < lastStep) {
                        AppButton(text = "下一步", onClick = { step += 1 })
                    } else {
                        AppButton(text = "完成配置", onClick = { onFinish(); onDismiss() })
                    }
                }
            }
        }
    }
}

/** 语音引擎诊断与系统设置入口（v0.7.0：只用于「点一下报时」的系统 TTS 排查） */
@Composable
internal fun ElderVoiceEngineDialog(
    diagnosis: String,
    hourlyChime: Boolean,
    onToggleHourlyChime: (Boolean) -> Unit,
    onOpenTtsSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("语音引擎设置", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("当前状态：$diagnosis", fontSize = 14.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                "点一下报时使用手机系统的文字转语音（TTS）引擎，不联网、不上传。报时没声音时，请到「文字转语音设置」选择或下载中文语音包，并确认媒体音量不是 0。",
                fontSize = 13.sp, lineHeight = 20.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            // v0.8.0：整点自动报时（可选，默认关闭，7:00–21:00 整点）
            Text("整点自动报时（可选）", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                if (hourlyChime) "已开启：每天 7:00–21:00 每个整点自动语音报时（仍可点时钟随时报时）"
                else "未开启（默认）：只在点时钟时报时。开启后每天 7:00–21:00 每个整点自动报时",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(6.dp))
            AppButton(
                text = if (hourlyChime) "关闭整点自动报时" else "开启整点自动报时",
                modifier = Modifier.fillMaxWidth(),
                onClick = { onToggleHourlyChime(!hourlyChime) },
            )
            Spacer(Modifier.height(12.dp))
            AppButton(text = "文字转语音设置（点一下报时）", modifier = Modifier.fillMaxWidth(), onClick = onOpenTtsSettings)
            Spacer(Modifier.height(8.dp))
            AppButton(text = "完成", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

/** 无障碍助手引导弹窗（微信通话 / 收款码 / 扫一扫共用一个入口） */
@Composable
internal fun ElderHelperGuideDialog(
    title: String,
    body: String,
    onOpenSettings: () -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(body, fontSize = 14.sp, lineHeight = 22.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppButton(text = "去开启无障碍助手", modifier = Modifier.fillMaxWidth(), onClick = onOpenSettings)
                AppButton(text = "先只打开应用（手动点）", modifier = Modifier.fillMaxWidth(), onClick = onOpenApp)
                AppButton(text = "取消", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }
}

/**
 * v0.8.1：默认电话卡选择弹窗。current：-1 跟随系统 / 0 卡1 / 1 卡2。
 * 拨号时优先用所选卡槽；该卡槽没插卡会自动回落到系统默认卡，不会拨不出去。
 */
@Composable
internal fun ElderSimPickDialog(
    current: Int,
    statusText: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("默认电话卡", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "双卡手机打电话统一用选中的卡，不再每次弹窗选卡。选中的卡槽没插卡时，会自动改用系统默认卡。",
                fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "当前：$statusText",
                fontSize = 13.sp, lineHeight = 19.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    -1 to "跟随系统默认卡",
                    0 to "卡1（SIM 1）",
                    1 to "卡2（SIM 2）",
                ).forEach { (slot, label) ->
                    val selected = current == slot
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MiuixTheme.colorScheme.primaryContainer
                                else MiuixTheme.colorScheme.surfaceVariant
                            )
                            .clickable(onClickLabel = label) { onPick(slot) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (selected) "●" else "○",
                            fontSize = 16.sp,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            label + if (selected) "（当前）" else "",
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "关闭", onClick = onDismiss)
            }
        }
    }
}
