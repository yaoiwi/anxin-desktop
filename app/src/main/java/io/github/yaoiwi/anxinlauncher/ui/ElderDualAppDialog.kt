package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import io.github.yaoiwi.anxinlauncher.ElderDualAppLogic
import io.github.yaoiwi.anxinlauncher.PackageLaunchTarget
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 选项标签列表（顺序与传入 targets 一致），抽出便于单测与复用 */
internal fun dualOptionLabels(appLabel: String, targets: List<PackageLaunchTarget>): List<String> =
    targets.mapIndexed { index, t ->
        val dualOrdinal = targets.subList(0, index).count { !it.isCurrentUser }
        ElderDualAppLogic.optionTitle(appLabel, t.isCurrentUser, dualOrdinal)
    }

@Composable
internal fun DualAppChooserDialog(
    appLabel: String,
    targets: List<PackageLaunchTarget>,
    currentChoiceValue: String?,
    onSelect: (PackageLaunchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    val titles = dualOptionLabels(appLabel, targets)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text("选择默认打开的「$appLabel」", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(
                "检测到双开/分身应用。选好后，以后点桌面图标会直接进入你选的这个，不再询问。",
                fontSize = 14.sp, lineHeight = 20.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            targets.forEachIndexed { index, t ->
                val selected = ElderDualAppLogic.matchesChoice(currentChoiceValue, t.userId, t.userSerial, t.className)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) MiuixTheme.colorScheme.primaryContainer
                            else MiuixTheme.colorScheme.surfaceVariant,
                        )
                        .clickable { onSelect(t) }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(titles.getOrElse(index) { appLabel }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (selected) "✓ 当前默认（点一下立即打开）"
                        else if (t.isCurrentUser) "手机主空间里的账号"
                        else "分身/双开空间里的独立账号",
                        fontSize = 13.sp,
                        color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "以后想换：长按桌面这张卡片 → 编辑 → 双开默认应用里重选。",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
            }
        }
    }
}
