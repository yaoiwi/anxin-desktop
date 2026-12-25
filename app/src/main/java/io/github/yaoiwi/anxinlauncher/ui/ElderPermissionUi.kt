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
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 单条权限说明 + 状态 + 单独允许按钮（首次向导与设置页「权限管理」共用） */
@Composable
internal fun ElderPermissionRow(
    item: ElderPermissions.Item,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                item.title + if (granted) "  ✓" else "",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                item.reason,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(8.dp))
        AppButton(
            text = if (granted) "已允许" else "允许",
            enabled = !granted,
            onClick = onGrant,
        )
    }
    Spacer(Modifier.height(6.dp))
}

/** 设置页「权限管理」弹窗：随时回顾用途、补齐授权 */
@Composable
internal fun ElderPermissionGuideDialog(
    items: List<ElderPermissions.Item>,
    status: Map<String, Boolean>,
    onGrantAll: () -> Unit,
    onGrantItem: (ElderPermissions.Item) -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("权限管理", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "每项权限都可以单独允许或拒绝；不给权限，打电话、微信、家人、手电筒等基础功能仍可正常使用。",
                fontSize = 13.sp, lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(items, key = { it.key }) { item ->
                    ElderPermissionRow(
                        item = item,
                        granted = ElderPermissions.isGranted(item, status),
                        onGrant = { onGrantItem(item) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AppButton(text = "一次允许全部", modifier = Modifier.fillMaxWidth(), onClick = onGrantAll)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppButton(text = "去系统设置", onClick = onOpenAppSettings)
                Spacer(Modifier.weight(1f))
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }
}
