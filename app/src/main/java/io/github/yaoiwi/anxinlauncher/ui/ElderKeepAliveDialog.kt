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
import io.github.yaoiwi.anxinlauncher.ElderKeepAlive
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.10.0：保活（保持运行）共用清单——设置页「保持运行」弹窗与首次向导第 2 步共用。
 * 系统能检测的项（默认桌面 / 电池优化 / 后台限制 / 通知）实时显示 ✓ 或按钮；
 * 检测不了的项（自启动 / 最近任务加锁）如实写明需要手动确认，不假装已完成。
 */
@Composable
internal fun KeepAliveChecklist(
    status: ElderKeepAlive.Status,
    onOpenDefaultHome: () -> Unit,
    onIgnoreBattery: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
) {
    val vendor = ElderKeepAlive.vendorOf(Build.MANUFACTURER)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ElderKeepAlive.checklist(status).forEach { item ->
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
                        item.title + if (item.done) "  ✓" else "",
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
                    if (item.key == "autostart") {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            ElderKeepAlive.autoStartHint(vendor),
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    item.done -> AppButton(text = "已完成", enabled = false, onClick = {})
                    item.key == "home" -> AppButton(text = "去设置", onClick = onOpenDefaultHome)
                    item.key == "battery" -> AppButton(text = "去忽略", onClick = onIgnoreBattery)
                    item.key == "autostart" -> AppButton(text = "去设置", onClick = onOpenAutoStart)
                    item.key == "background" || item.key == "notifications" ->
                        AppButton(text = "去开启", onClick = onOpenAppDetails)
                    item.key == "fullscreen" ->
                        AppButton(text = "去开启", onClick = onOpenFullScreenSettings)
                    else -> {}
                }
            }
        }
    }
}

/** 设置页「保持运行（保活检查）」弹窗：逐项检查并跳转系统页面 */
@Composable
internal fun ElderKeepAliveDialog(
    status: ElderKeepAlive.Status,
    onOpenDefaultHome: () -> Unit,
    onIgnoreBattery: () -> Unit,
    onOpenAutoStart: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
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
            Text("保持运行（保活检查）", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "安心桌面设为默认桌面后，系统会优先保留；再花 1 分钟把下面几项做好，" +
                    "国产手机的一键清理、省电模式才不容易把提醒和微信助手杀掉。" +
                    "所有设置都走系统自带页面，不 root、不常驻后台服务。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 410.dp)) {
                item {
                    KeepAliveChecklist(
                        status = status,
                        onOpenDefaultHome = onOpenDefaultHome,
                        onIgnoreBattery = onIgnoreBattery,
                        onOpenAutoStart = onOpenAutoStart,
                        onOpenAppDetails = onOpenAppDetails,
                        onOpenFullScreenSettings = onOpenFullScreenSettings,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            AppButton(text = "完成", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
