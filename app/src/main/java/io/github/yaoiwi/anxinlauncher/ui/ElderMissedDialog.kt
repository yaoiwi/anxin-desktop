package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.MissedReminderItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.8.0：首页「今天有 N 项还没确认」横幅点开后的弹窗。
 * 逐项确认：吃药点「已服用」、日程点「知道了」；确认后该项立即消失，全部确认完弹窗自动关闭。
 * 「今天不再提示」只把当天横幅收起来，不替老人确认任何一项。
 */
@Composable
internal fun ElderMissedDialog(
    items: List<MissedReminderItem>,
    onConfirmMed: (MissedReminderItem) -> Unit,
    onConfirmReminder: (MissedReminderItem) -> Unit,
    onLater: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("今天还没确认的提醒", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "这些提醒到点时可能没弹出来（关机、静音或被系统拦截）。确认过就不再提示：",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(items, key = { it.kind + "|" + it.id }) { item ->
                    val isMed = item.kind == MissedReminderItem.KIND_MED
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (isMed) "吃药" else "日程") + " · " + item.time,
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                            Text(item.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(8.dp))
                        AppButton(
                            text = if (isMed) "已服用" else "知道了",
                            onClick = { if (isMed) onConfirmMed(item) else onConfirmReminder(item) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "今天不再提示", onClick = onLater)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "关闭", onClick = onDismiss)
            }
        }
    }
}
