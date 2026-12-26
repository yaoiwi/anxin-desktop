package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WxProbeOutcome
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.9.0：从 ElderSettingsScreen 拆出的公共部分——
 * 自检的「未开启 / 确认 / 结果」三个弹窗，以及设置页反复使用的 ActionRow / SectionDivider。
 */

@Composable
internal fun WxProbeNotReadyDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    switchAlreadyOn: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text(if (switchAlreadyOn) "微信通话助手正在连接" else "微信通话助手还没开启", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (switchAlreadyOn) {
                    "系统无障碍开关还开着，服务正在自动重连。刚开机或刚更新安装后通常 1~2 分钟内恢复，请先回桌面稍等再来自检；超过 5 分钟仍未连上，再去把开关关一次再打开。"
                } else {
                    "请先到系统设置 → 无障碍，把「安心桌面 · 微信通话助手」打开，再回来点「微信通话助手自检」。"
                },
                fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = if (switchAlreadyOn) "去无障碍查看" else "去开启", onClick = onOpenSettings)
            }
        }
    }
}

@Composable
internal fun WxProbeConfirmDialog(onDismiss: () -> Unit, onStart: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("开始微信通话助手自检？", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "将打开微信并停留最多约 8 秒：只读取界面文字，检查能否看到微信主页和搜索入口。不会输入文字、不会点任何按钮、不会搜人、不会拨出电话；结束后自动回到这里显示结果。",
                fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "开始检测", onClick = onStart)
            }
        }
    }
}

@Composable
internal fun WxProbeResultDialog(
    outcome: WxProbeOutcome,
    onDismiss: () -> Unit,
    onOpenWeChat: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("微信通话助手自检结果", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                outcome.describe(WeChatCallLauncher.weChatVersion(context)),
                fontSize = 14.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                // v0.9.0：自检失败给出降级动作：直接打开微信，由家属/老人手动拨打
                if (!outcome.ok) {
                    AppButton(text = "打开微信手动拨打", onClick = onOpenWeChat)
                    Spacer(Modifier.width(8.dp))
                }
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }
}

@Composable
internal fun ActionRow(title: String, summary: String, onClick: () -> Unit) {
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
internal fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(SettingsDivider),
    )
}
