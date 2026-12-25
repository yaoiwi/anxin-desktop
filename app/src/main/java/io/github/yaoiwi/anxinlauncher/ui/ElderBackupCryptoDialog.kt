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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackup
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.13.0：导出备份前选择是否用口令加密。
 * 口令留空 = 明文导出（旧版本也能导入）；填 4~6 位数字 = 加密导出（导入时需输入同一口令）。
 */
@Composable
fun ElderBackupExportDialog(
    onExport: (passwordOrNull: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("导出备份", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "备份里有住址、病史、用药和家人头像。通过微信发给子女时，可以设一个 4~6 位数字口令加密，" +
                    "导入时需输入同一口令；口令不填则直接导出（旧版本也能导入）。",
                fontSize = 13.sp, lineHeight = 20.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                value = p1,
                onValueChange = { p1 = it.filter { c -> c.isDigit() }.take(ElderBackup.PASSWORD_MAX_LEN) },
                label = "口令（可选，4~6 位数字；不填则不加密）",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            TextField(
                value = p2,
                onValueChange = { p2 = it.filter { c -> c.isDigit() }.take(ElderBackup.PASSWORD_MAX_LEN) },
                label = "再输入一次口令确认",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "口令只用于本次加密，不会保存；忘记口令将无法恢复这份备份，请让子女记牢或另存一份明文备份。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (err.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(err, fontSize = 13.sp, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "导出", onClick = {
                    when {
                        p1.isEmpty() && p2.isEmpty() -> onExport(null)
                        !ElderBackup.isValidPassword(p1) -> err = "口令需为 4~6 位纯数字（或留空不加密）"
                        p1 != p2 -> err = "两次输入不一致，请重新确认"
                        else -> onExport(p1)
                    }
                })
            }
        }
    }
}

/**
 * v0.13.0：导入加密备份时输入口令。
 * [onDecrypt] 返回 true 表示解密并解析成功（由父级负责关闭本弹窗与继续确认导入）；false 表示口令不对或文件损坏。
 */
@Composable
fun ElderBackupImportPasswordDialog(
    onDecrypt: (password: String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var pwd by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("输入备份口令", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "这份备份已用口令加密。请输入导出时设置的 4~6 位数字口令，解密后还会让你确认一次再覆盖当前配置。",
                fontSize = 13.sp, lineHeight = 20.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                value = pwd,
                onValueChange = { pwd = it.filter { c -> c.isDigit() }.take(ElderBackup.PASSWORD_MAX_LEN) },
                label = "备份口令（4~6 位数字）",
                modifier = Modifier.fillMaxWidth(),
            )
            if (err.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(err, fontSize = 13.sp, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "解锁", onClick = {
                    when {
                        pwd.isEmpty() -> err = "请输入口令"
                        onDecrypt(pwd) -> Unit
                        else -> err = "口令不对，或备份文件已损坏，请重试"
                    }
                })
            }
        }
    }
}
