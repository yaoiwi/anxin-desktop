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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.FamilyContact
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.15.3：紧急求助自动短信「指定接收人」选择弹窗——最多勾选 3 位；
 * 不指定（空串）时沿用家人排序最靠前的 3 位有手机号联系人。
 */
@Composable
internal fun ElderSosRecipientsDialog(
    contacts: List<FamilyContact>,
    initialSelectedRaw: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultIds = remember(contacts) { ElderSosSms.defaultRecipientContacts(contacts).map { it.id } }
    var selected by remember {
        val init = ElderSosSms.sanitizeRecipientIds(ElderSosSms.parseRecipientIds(initialSelectedRaw), contacts)
        mutableStateOf(init)
    }
    var limitHint by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("紧急短信接收人", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "最多选 3 位有手机号的家人。不选则自动发给家人排序最前 3 位；勾选时按勾选顺序发送。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "已选 ${selected.size} / ${ElderSosSms.MAX_RECIPIENTS} 位",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.primary,
            )
            if (contacts.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("还没有添加家人，请先到「家人 → 管理家人」里添加。", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(contacts, key = { it.id }) { c ->
                        val checked = c.id in selected
                        val enabled = checked || selected.size < ElderSosSms.MAX_RECIPIENTS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    if (checked) {
                                        selected = selected.filter { it != c.id }
                                        limitHint = null
                                    } else if (enabled) {
                                        selected = selected + c.id
                                        limitHint = null
                                    } else {
                                        limitHint = "最多只能选 3 位，请先取消一位再选"
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (checked) MiuixTheme.colorScheme.primary
                                        else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.25f)
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checked) Text("✓", fontSize = 15.sp, color = MiuixTheme.colorScheme.surface, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                                Text(c.phone, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }
                    }
                }
            }
            if (limitHint != null) {
                Spacer(Modifier.height(6.dp))
                Text(limitHint.orEmpty(), fontSize = 13.sp, color = MiuixTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            AppButton(
                text = "恢复默认（发排序前 ${defaultIds.size.coerceAtMost(3)} 位）",
                modifier = Modifier.fillMaxWidth(),
                onClick = { selected = emptyList(); limitHint = null },
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "保存", onClick = { onSave(ElderSosSms.formatRecipientIds(selected)) })
            }
        }
    }
}
