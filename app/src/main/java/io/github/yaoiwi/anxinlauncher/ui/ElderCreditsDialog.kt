package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import io.github.yaoiwi.anxinlauncher.ElderCredit
import io.github.yaoiwi.anxinlauncher.ElderCredits
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 开源致谢：点一项用系统浏览器打开项目仓库；打不开（无浏览器）时把地址显示出来 */
internal fun openCreditLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        Toast.makeText(context, "项目地址：$url", Toast.LENGTH_LONG).show()
    }
}

/**
 * v0.7.8：设置页只留「开源致谢」一个入口，点进来在这里看全部项目。
 * 分「直接使用的开源库」与「参考与借鉴的项目」两组，每条都可点击打开仓库。
 */
@Composable
internal fun ElderCreditsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text("开源致谢", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = SettingsInk)
            Spacer(Modifier.height(4.dp))
            Text(
                "共 ${ElderCredits.projects.size} 个开源项目：下列库与项目有的直接随应用使用，有的在设计与方案上给了重要参考。" +
                    "点任意一项即可用浏览器打开其主页 / 源码仓库。",
                fontSize = 12.sp, lineHeight = 17.sp, color = SettingsSubInk,
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                CreditGroup(
                    title = "直接使用的开源库与工具（${ElderCredits.libraries.size}）",
                    items = ElderCredits.libraries,
                    onClick = { credit -> openCreditLink(context, credit.url) },
                )
                Spacer(Modifier.height(14.dp))
                CreditGroup(
                    title = "参考与借鉴的开源项目（${ElderCredits.references.size}）",
                    items = ElderCredits.references,
                    onClick = { credit -> openCreditLink(context, credit.url) },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "感谢以上开源项目作者与社区的无私分享；没有这些公开作品，安心桌面的适老化与微信辅助功能难以做成。" +
                        "本项目同样以 GPL-3.0 开源。",
                    fontSize = 12.sp, lineHeight = 18.sp, color = SettingsSubInk,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "关闭", onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun CreditGroup(
    title: String,
    items: List<ElderCredit>,
    onClick: (ElderCredit) -> Unit,
) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { credit ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SettingsHintBg)
                    .clickable { onClick(credit) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            credit.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsInk,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.padding(start = 6.dp))
                        Text(credit.license, fontSize = 11.sp, color = SettingsAccent)
                        Spacer(Modifier.padding(start = 4.dp))
                        Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SettingsAccent)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(credit.note, fontSize = 12.sp, lineHeight = 17.sp, color = SettingsSubInk)
                    Spacer(Modifier.height(4.dp))
                    Text(credit.url, fontSize = 11.sp, lineHeight = 15.sp, color = SettingsAccent)
                }
            }
        }
    }
}
