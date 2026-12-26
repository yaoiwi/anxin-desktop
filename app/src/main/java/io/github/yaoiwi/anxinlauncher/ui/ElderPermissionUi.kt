package io.github.yaoiwi.anxinlauncher.ui

import android.os.Build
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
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
    fullScreenAllowed: Boolean,
    onOpenFullScreenSettings: () -> Unit,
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    item(key = "fullscreen_special") {
                        ElderSpecialPermissionRow(
                            title = "全屏提醒权限（安卓 14+）",
                            reason = "允许后吃药 / 日程提醒到点才会锁屏直接弹出全屏大字；关闭时只在通知栏横幅显示",
                            granted = fullScreenAllowed,
                            onGrant = onOpenFullScreenSettings,
                        )
                    }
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

/** 特殊应用访问权限（非运行时权限，需跳到系统单独授权页） */
@Composable
private fun ElderSpecialPermissionRow(
    title: String,
    reason: String,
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
                title + if (granted) "  ✓" else "",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                reason,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(8.dp))
        AppButton(
            text = if (granted) "已允许" else "去开启",
            enabled = !granted,
            onClick = onGrant,
        )
    }
    Spacer(Modifier.height(6.dp))
}

/**
 * v0.15.31：Android 14+ 全屏提醒权限提示条（吃药 / 日程弹窗共用）。
 * 未允许时提醒「只在通知栏横幅显示」，点一下直达系统「全屏通知」授权页；
 * 回到本页（ON_RESUME）自动复查，允许后提示自动消失。
 */
@Composable
internal fun FullScreenReminderHint(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(ElderKeepAlive.canUseFullScreenIntent(context)) }
    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = ElderKeepAlive.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    if (ElderKeepAlive.needsFullScreenPrompt(Build.VERSION.SDK_INT, allowed)) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("全屏提醒权限还没开", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "安卓 14 及以上需要允许，到点才会锁屏直接弹出全屏大字；现在只会在通知栏横幅提醒。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(8.dp))
            AppButton(text = "去开启", onClick = { ElderKeepAlive.openFullScreenIntentSettings(context) })
        }
        Spacer(Modifier.height(8.dp))
    }
}
