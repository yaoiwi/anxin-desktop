package io.github.yaoiwi.anxinlauncher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderLog
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.7.2：子女设置里的「运行日志」查看窗。
 * 日志只存在应用私有目录（files/logs/anxin-log.txt），点「复制日志」可粘贴发给子女排查。
 */
@Composable
internal fun ElderLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var content by remember { mutableStateOf(ElderLog.readAll(context, 24_000)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text("运行日志", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
            Spacer(Modifier.height(4.dp))
            Text(
                "自动记录手机型号、系统 / ROM 与微信版本，以及点微信语音 / 视频磁贴后的每一步；" +
                    "只保存在本机（files/logs/anxin-log.txt），不上传。",
                fontSize = 12.sp, lineHeight = 17.sp, color = SettingsSubInk,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SettingsHintBg)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                Text(content, fontSize = 11.sp, lineHeight = 16.sp, color = SettingsInk)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                AppButton(text = "清空", onClick = {
                    ElderLog.clear(context)
                    content = ElderLog.readAll(context, 24_000)
                    Toast.makeText(context, "日志已清空，下次点微信磁贴会重新记录", Toast.LENGTH_SHORT).show()
                })
                Spacer(Modifier.width(8.dp))
                AppButton(text = "复制日志", onClick = {
                    val full = ElderLog.readAll(context, 160_000)
                    try {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("安心桌面运行日志", full))
                        Toast.makeText(context, "日志已复制，可粘贴发给子女排查", Toast.LENGTH_SHORT).show()
                    } catch (_: Throwable) {
                        Toast.makeText(context, "复制失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                })
                Spacer(Modifier.width(8.dp))
                AppButton(text = "关闭", onClick = onDismiss)
            }
        }
    }
}
