package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri

import android.content.ActivityNotFoundException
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderInfoCard
import io.github.yaoiwi.anxinlauncher.ElderInfoCards
import io.github.yaoiwi.anxinlauncher.FamilyContact
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 一键导航回家（零权限）：用 geo: URI 调起任意地图 App 搜索家庭住址。
 * 不做 resolveActivity 预检（Android 11+ 未声明 query 时预检不可靠），直接 try/catch 兜底。
 */
internal fun openHomeNavigation(context: Context, rawAddress: String): Boolean {
    val address = rawAddress.trim()
    if (address.isEmpty()) return false
    val intent = Intent(Intent.ACTION_VIEW, ("geo:0,0?q=" + Uri.encode(address)).toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到地图应用，请把住址抄在信息卡背面", Toast.LENGTH_LONG).show()
        false
    } catch (_: Throwable) {
        Toast.makeText(context, "打开地图失败，请把住址抄在信息卡背面", Toast.LENGTH_LONG).show()
        false
    }
}

/**
 * 紧急信息卡浮层（长辈桌面内全屏）：大字姓名/住址/血型/病史/过敏/常用药 + 一键导航回家
 * + 家人快速拨号。给路人、急救人员看的页面，字段只有子女在子女设置里能填。
 */
@Composable
internal fun InfoCardOverlay(
    card: ElderInfoCard,
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val rows = remember(card) {
        listOfNotNull(
            "血型" to card.bloodType,
            "慢性病 / 病史" to card.diseases,
            "过敏" to card.allergies,
            "常用药" to card.medications,
            "备注" to card.note,
        ).filter { it.second.isNotBlank() }
    }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("信息卡", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            "突发情况时，请帮我联系下面的家人",
            fontSize = tierSp(15, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // —— 姓名 / 住址 / 导航 ——
            Column(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
                    .background(if (wpTiles) ElderWpTiles.info else ElderCard)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                val ink = if (wpTiles) ElderWpTiles.onTile else ElderInk
                val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
                if (card.name.isNotBlank()) {
                    Text(card.name, fontSize = tierSp(28, fontTier), fontWeight = FontWeight.Bold, color = ink)
                    Spacer(Modifier.height(8.dp))
                }
                if (card.address.isNotBlank()) {
                    Text("家庭住址", fontSize = tierSp(13, fontTier), color = subInk)
                    Spacer(Modifier.height(2.dp))
                    Text(card.address, fontSize = tierSp(20, fontTier), fontWeight = FontWeight.SemiBold, lineHeight = tierSp(28, fontTier), color = ink)
                    Spacer(Modifier.height(10.dp))
                    BigActionButton(
                        text = "导航回家",
                        fontTier = fontTier,
                        background = if (wpTiles) ElderWpTiles.warn else ElderAccentFill,
                        contentColor = if (wpTiles) ElderWpTiles.onWarn else ElderOnAccent,
                        corner = if (wpTiles) 0.dp else 20.dp,
                        onClick = { openHomeNavigation(context, card.address) },
                    )
                }
                if (card.name.isBlank() && card.address.isBlank()) {
                    Text(
                        "信息卡还没有填写。\n请子女在「子女设置 → 紧急信息卡」里填好姓名、住址和健康信息。",
                        fontSize = tierSp(17, fontTier),
                        lineHeight = tierSp(26, fontTier),
                        color = subInk,
                    )
                }
            }

            // —— 健康信息（只显示填了的字段）——
            if (rows.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
                        .background(if (wpTiles) ElderWpTiles.back else ElderCard)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    rows.forEach { (label, value) ->
                        Text(
                            label,
                            fontSize = tierSp(13, fontTier),
                            color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            value,
                            fontSize = tierSp(19, fontTier),
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = tierSp(27, fontTier),
                            color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            // —— 家人快速拨号 ——
            if (contacts.isNotEmpty()) {
                Text("联系家人", fontSize = tierSp(20, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
                contacts.forEach { contact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (fontTier == ElderFontTier.XLARGE) 92.dp else 84.dp)
                            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
                            .background(if (wpTiles) ElderWpTiles.familyColor(contact.name) else ElderCard)
                            .clickable(onClickLabel = "给${contact.name}拨号") { onDial(contact.phone) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FamilyAvatar(contact = contact, size = if (fontTier == ElderFontTier.XLARGE) 58.dp else 54.dp, textSize = tierSp(24, fontTier))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                contact.name,
                                fontSize = tierSp(22, fontTier),
                                fontWeight = FontWeight.Bold,
                                color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                                maxLines = 1,
                            )
                            Text(
                                contact.phone,
                                fontSize = tierSp(14, fontTier),
                                color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                                maxLines = 1,
                            )
                        }
                        Text(
                            "拨号",
                            fontSize = tierSp(18, fontTier),
                            fontWeight = FontWeight.Bold,
                            color = if (wpTiles) ElderWpTiles.onTile else ElderAccent,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        BigActionButton(
            text = "返回桌面",
            fontTier = fontTier,
            background = if (wpTiles) ElderWpTiles.back else ElderAccentFill,
            contentColor = if (wpTiles) ElderWpTiles.onTile else ElderOnAccent,
            corner = if (wpTiles) 0.dp else 20.dp,
            onClick = onBack,
        )
    }
}

/**
 * 紧急信息卡编辑弹窗（子女设置里用）：7 个字段全部选填，
 * 留空的字段在长辈桌面的信息卡上不显示。
 */
@Composable
internal fun ElderInfoCardDialog(
    initial: ElderInfoCard,
    onSave: (ElderInfoCard) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var address by remember { mutableStateOf(initial.address) }
    var bloodType by remember { mutableStateOf(initial.bloodType) }
    var diseases by remember { mutableStateOf(initial.diseases) }
    var allergies by remember { mutableStateOf(initial.allergies) }
    var medications by remember { mutableStateOf(initial.medications) }
    var note by remember { mutableStateOf(initial.note) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("紧急信息卡", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "走失或突发状况时给路人/急救人员看。全部选填，留空的字段不会显示在信息卡上；只存在这台手机里，不联网。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                TextField(value = name, onValueChange = { name = it.take(12) }, label = "姓名", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = address, onValueChange = { address = it.take(80) }, label = "家庭住址（可一键导航回家）", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = bloodType, onValueChange = { bloodType = it.take(12) }, label = "血型", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = diseases, onValueChange = { diseases = it.take(120) }, label = "慢性病 / 病史", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = allergies, onValueChange = { allergies = it.take(120) }, label = "药物 / 食物过敏", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = medications, onValueChange = { medications = it.take(120) }, label = "常用药", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextField(value = note, onValueChange = { note = it.take(120) }, label = "其他备注", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(
                    "提示：桌面添加「信息卡」磁贴后，老人点开就能看到；紧急求助页也会出现「查看信息卡」入口。",
                    fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "保存", onClick = {
                    onSave(
                        ElderInfoCards.sanitize(
                            ElderInfoCard(name, address, bloodType, diseases, allergies, medications, note)
                        )
                    )
                    onDismiss()
                })
            }
        }
    }
}

/** 信息卡是否值得给入口：任一字段非空即显示（纯函数透传，便于 UI 判断） */
internal fun hasInfoCardContent(card: ElderInfoCard): Boolean = !ElderInfoCards.isEmpty(card)
