package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.12.0：短信「报平安 / 找手机」开启弹窗（默认关闭）。
 * 两个前提：短信权限（回复报平安）+ 通知使用权（读取系统默认短信应用的短信通知）。
 * 只认「管理家人」里的号码 / 姓名，陌生短信忽略；不联网、不上传。
 */
@Composable
internal fun ElderRemoteSmsDialog(
    enabled: Boolean,
    smsGranted: Boolean,
    notificationAccess: Boolean,
    onRequestSms: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("短信报平安 / 找手机", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "子女用「管理家人」里的手机号发一条短信：\n" +
                    "· 发「报平安」→ 自动回复电量、充电状态、今天吃药确认情况、家庭住址；\n" +
                    "· 发「找手机」→ 手机全屏亮起并响铃，老人点一下停止。\n" +
                    "只认家人号码，陌生人短信一律忽略；不联网、不上传。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))

            StepRow(
                title = "1. 允许发送短信（回复报平安）",
                done = smsGranted,
                actionLabel = if (smsGranted) "已允许" else "去允许",
                enabled = !smsGranted,
                onAction = onRequestSms,
            )
            Spacer(Modifier.height(8.dp))
            StepRow(
                title = "2. 开启通知使用权（读取系统短信通知）",
                done = notificationAccess,
                actionLabel = if (notificationAccess) "已开启" else "去开启",
                enabled = !notificationAccess,
                onAction = onOpenNotificationAccess,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "提示：Android 4.4 起普通应用收不到短信广播，只能读默认短信应用的通知，所以需要第 2 步；" +
                    "请保持短信应用的通知开启。若系统设置里找不到「安心桌面」或开关灰掉，到应用信息右上角 ⋮ → 允许受限设置。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (enabled) {
                    AppButton(text = "关闭", modifier = Modifier.weight(1f), onClick = onDisable)
                } else {
                    AppButton(
                        text = "启用",
                        modifier = Modifier.weight(1f),
                        enabled = smsGranted && notificationAccess,
                        onClick = onEnable,
                    )
                }
                AppButton(text = "完成", modifier = Modifier.weight(1f), onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun StepRow(
    title: String,
    done: Boolean,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title + if (done) "  ✓" else "",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        AppButton(text = actionLabel, enabled = enabled, onClick = onAction)
    }
}
