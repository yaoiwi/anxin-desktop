package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import io.github.yaoiwi.anxinlauncher.ElderHealthCheck
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.15.0：家属配置清单弹窗——只列缺项（必要在前、建议在后），已完成项默认折叠可展开核对。
 */
@Composable
internal fun ElderFamilyChecklistDialog(
    checklist: io.github.yaoiwi.anxinlauncher.FamilyChecklist,
    onAction: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showDone by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("家属配置清单", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "先配齐必要 2 项就能给老人使用；只列出还没完成的项，已完成项默认收起。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                checklist.headline,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (checklist.pendingCount == 0) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "essential_header") {
                    Text(
                        "必要设置（${checklist.essentialDone}/${checklist.essentialTotal}）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsSubInk,
                    )
                }
                val essPending = checklist.essential.filter { !it.ok }
                if (essPending.isEmpty()) {
                    item(key = "essential_all_ok") {
                        CheckDoneLine("必要设置已全部完成")
                    }
                } else {
                    items(essPending, key = { "ess_" + it.key }) { item ->
                        CheckPendingRow(item, onAction)
                    }
                }

                item(key = "rec_header") {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "建议设置（已完成 ${checklist.recDone}/${checklist.recTotal}）",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsSubInk,
                    )
                }
                val recPending = checklist.recommended.filter { !it.ok }
                if (recPending.isEmpty()) {
                    item(key = "rec_all_ok") {
                        CheckDoneLine("建议项全部就绪")
                    }
                } else {
                    items(recPending, key = { "rec_" + it.key }) { item ->
                        CheckPendingRow(item, onAction)
                    }
                }

                item(key = "done_toggle") {
                    if (checklist.doneItems.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (showDone) "收起已完成的 ${checklist.doneItems.size} 项 ▴" else "查看已完成的 ${checklist.doneItems.size} 项 ▾",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDone = !showDone }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
                if (showDone) {
                    items(checklist.doneItems, key = { "done_" + it.key }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "✓ ${item.title}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                                if (item.key == "accessibility" && item.detail.contains("重连")) {
                                    Text(
                                        item.detail,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            AppButton(text = "完成", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

@Composable
private fun CheckDoneLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text("✓ $text", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.primary)
    }
}

@Composable
private fun CheckPendingRow(item: io.github.yaoiwi.anxinlauncher.ChecklistItem, onAction: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                item.detail,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (item.actionLabel.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            AppButton(text = item.actionLabel, onClick = { onAction(item.key) })
        }
    }
}
