package io.github.yaoiwi.anxinlauncher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderDialSpeech
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.MissedCall
import top.yukonga.miuix.kmp.basic.Text

/** 未接来电大字列表：点一下直接回拨，点「全部已读」清空提醒 */
@Composable
internal fun MissedCallsOverlay(
    calls: List<MissedCall>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    onMarkRead: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val family = remember { try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() } }
    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("未接来电", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (calls.isEmpty()) "最近没有未接来电" else "点一位家人名字，直接回拨给他",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (calls.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                        .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
                        .background(if (wpTiles) ElderWpTiles.back else ElderCard),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "放心，没有漏接的电话",
                        fontSize = tierSp(22, fontTier),
                        color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                    )
                }
            } else {
                for (c in calls.take(12)) {
                    val name = family.firstOrNull { ElderFamily.normalizePhone(it.phone) == c.number }?.name
                        ?: c.number
                    // v0.7.0：Windows 磁贴主题下，未接来电行改为红色纯平磁贴色块，白字
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = if (wpTiles) 4.dp else 5.dp)
                            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 20.dp))
                            .background(if (wpTiles) ElderWpTiles.danger else ElderCard)
                            .clickable { onDial(c.number) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                name,
                                fontSize = tierSp(23, fontTier),
                                fontWeight = FontWeight.Bold,
                                color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                                maxLines = 1,
                            )
                            Text(
                                "${io.github.yaoiwi.anxinlauncher.ElderMissedCalls.formatTime(c.lastAtMs)} · 未接 ${c.count} 次",
                                fontSize = 14.sp,
                                color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                            )
                        }
                        Text(
                            "回拨",
                            fontSize = tierSp(19, fontTier),
                            fontWeight = FontWeight.Bold,
                            color = if (wpTiles) ElderWpTiles.onTile else ElderAccent,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (calls.isNotEmpty()) {
            BigActionButton(
                text = "全部已读",
                fontTier = fontTier,
                background = if (wpTiles) ElderWpTiles.go else ElderAccentFill,
                contentColor = if (wpTiles) ElderWpTiles.onTile else ElderOnAccent,
                corner = if (wpTiles) 0.dp else 20.dp,
                onClick = onMarkRead,
            )
            Spacer(Modifier.height(10.dp))
        }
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

/** 内置大字拨号盘：3x4 大按键，点「拨打」按当前一键直拨设置呼出 */
@Composable
internal fun DialPadOverlay(
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("大字拨号", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(10.dp))
        DialPadPanel(
            fontTier = fontTier,
            wpTiles = wpTiles,
            onDial = onDial,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.height(10.dp))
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

/** 拨号盘主体（号码框 + 3x4 按键 + 删除/拨打），供独立拨号页与「打电话」页内标签共用 */
@Composable
internal fun DialPadPanel(
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var number by remember { mutableStateOf("") }
    val context = LocalContext.current
    // 离开拨号面板时停止报号，避免退到桌面或切回联系人还在读数字
    DisposableEffect(Unit) { onDispose { ElderSpeech.stop() } }
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(if (wpTiles) 0.dp else 20.dp))
                .background(if (wpTiles) ElderWpTiles.back else ElderCard)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = number.ifEmpty { "请输入电话号码" },
                fontSize = tierSp(34, fontTier),
                fontWeight = FontWeight.Bold,
                color = if (number.isEmpty()) {
                    if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
                } else if (wpTiles) ElderWpTiles.onTile else ElderInk,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..3) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0..2) {
                        val k = keys[row * 3 + col]
                        Box(
                            modifier = Modifier.weight(1f).fillMaxSize()
                                .clip(RoundedCornerShape(if (wpTiles) 0.dp else 20.dp))
                                .background(if (wpTiles) ElderWpTiles.dial else ElderCard)
                                // v0.12.0：按一下数字读一下，看不清屏幕也能核对号码
                                .clickable {
                                    if (number.length < 20) {
                                        number += k
                                        ElderSpeech.speak(context, ElderDialSpeech.keyText(k))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                k,
                                fontSize = tierSp(36, fontTier),
                                fontWeight = FontWeight.Bold,
                                color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 20.dp))
                    .background(if (wpTiles) ElderWpTiles.key else ElderCard)
                    .clickable { number = number.dropLast(1) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "删一位",
                    fontSize = tierSp(20, fontTier),
                    fontWeight = FontWeight.SemiBold,
                    color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                )
            }
            Box(
                modifier = Modifier.weight(1.5f).height(bigButtonHeightDp(fontTier))
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 20.dp))
                    .background(if (wpTiles) ElderWpTiles.go else ElderAccentFill)
                    .clickable(enabled = number.isNotEmpty()) { onDial(number) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "拨打 ✓",
                    fontSize = tierSp(24, fontTier),
                    fontWeight = FontWeight.Bold,
                    color = if (wpTiles) ElderWpTiles.onTile else ElderOnAccent,
                )
            }
        }
    }
}

/** 与 BigActionButton 同款的全宽大按钮，颜色可指定（用于强调主操作） */
@Composable
internal fun BigActionButtonColored(
    text: String,
    fontTier: Int,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = tierSp(22, fontTier), fontWeight = FontWeight.Bold, color = fg)
    }
}
