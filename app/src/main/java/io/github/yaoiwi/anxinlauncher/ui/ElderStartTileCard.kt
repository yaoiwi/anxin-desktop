package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import top.yukonga.miuix.kmp.basic.Text

/**
 * v0.14.0：Windows 开始屏幕动态磁贴卡片。
 * 铁律：**底部名称区独立固定，不参与任何轮播/切换，永远显示卡片名称**；
 * 上半区在「图标正面」和「动态信息面」之间柔和淡入淡出。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StartTileCard(
    tileKey: String,
    label: String,
    height: Dp,
    skin: ElderTileSkin,
    fontTier: Int,
    avatar: io.github.yaoiwi.anxinlauncher.FamilyContact?,
    sub: String?,
    showLiveFace: Boolean,
    live: ElderStartScreenLogic.LiveText?,
    badgeCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(110),
        label = "startTilePress",
    )
    val bg = if (pressed) lerp(skin.bg, Color.White, 0.14f) else skin.bg
    val content = skin.content
    val compact = height < 120.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(bg)
            .combinedClickable(
                onClickLabel = "打开$label",
                onLongClickLabel = "编辑这张卡片",
                interactionSource = interaction,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            // —— 上半区：图标正面 / 动态信息面（底部名称不在这里面，永不被覆盖） ——
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = showLiveFace && live != null,
                    animationSpec = tween(450),
                    label = "startTileLive",
                ) { liveMode ->
                    if (liveMode && live != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = live.headline,
                                fontSize = when {
                                    live.headline.length <= 2 && !compact -> 42.sp
                                    compact -> 22.sp
                                    else -> 26.sp
                                },
                                fontWeight = FontWeight.Bold,
                                color = content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = live.body,
                                fontSize = if (compact) 12.sp else 15.sp,
                                lineHeight = if (compact) 15.sp else 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = content.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            when {
                                avatar != null -> FamilyAvatar(
                                    contact = avatar,
                                    size = if (compact) 44.dp else 56.dp,
                                    textSize = tierSp(22, fontTier),
                                )
                                ElderGuard.isActionKey(tileKey) ||
                                    tileKey == "com.tencent.mm" ||
                                    tileKey == "com.eg.android.AlipayGphone" -> StartTileGlyph(
                                    tileKey = tileKey,
                                    size = if (compact) 32.dp else 50.dp,
                                    tint = content,
                                )
                                else -> {
                                    // 普通第三方 App：白色直角底衬 + 彩色图标，干净好认
                                    Box(
                                        modifier = Modifier
                                            .size(if (compact) 42.dp else 54.dp)
                                            .background(Color.White.copy(alpha = 0.94f))
                                            .padding(if (compact) 5.dp else 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIcon(packageName = tileKey, size = if (compact) 32.dp else 40.dp)
                                    }
                                }
                            }
                            if (!sub.isNullOrBlank() && !compact) {
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = sub,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    color = content.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // —— 底部名称区：固定高度、常驻显示（像微信图标下写「微信」） ——
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 40.dp else 46.dp)
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = tierSp(if (compact) 19 else 22, fontTier),
                    lineHeight = tierSp(if (compact) 23 else 27, fontTier),
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // 右上角数字角标（只在上半区右上角，不挡底部名称）
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Color(0xFFD83B01))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ElderStartScreenLogic.badgeText(badgeCount),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

/** v0.14.0：开始屏幕顶部固定时间带——永远不随磁贴滚动、不翻面，点时间或「报时」语音报时 */
@Composable
internal fun StartClockHeader(
    nowMillis: Long,
    fontTier: Int,
    onSpeakTime: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().clickableNoRipple(onClick = onSpeakTime)) {
                Text(
                    text = java.text.SimpleDateFormat("HH:mm", locale).format(java.util.Date(nowMillis)),
                    fontSize = 52.sp,
                    lineHeight = 58.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElderInk,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                val dateStr = java.text.SimpleDateFormat("M月d日 EEE", locale).format(java.util.Date(nowMillis))
                val lunar = rememberLunarText(nowMillis)
                Text(
                    text = if (lunar.isNullOrBlank()) dateStr else "$dateStr · $lunar",
                    fontSize = tierSp(18, fontTier),
                    fontWeight = FontWeight.Medium,
                    color = ElderSubInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 96.dp),
                )
            }
            // 右上角「开始」细体字样 + 直角「报时 / 设置」小色块按钮
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "开始",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                    color = ElderSubInk,
                    modifier = Modifier.padding(end = 4.dp, bottom = 6.dp),
                )
                RowOfSmallButtons(onSpeakTime = onSpeakTime, onOpenSettings = onOpenSettings)
            }
        }
    }
}

@Composable
private fun rememberLunarText(nowMillis: Long): String? {
    val date = java.time.Instant.ofEpochMilli(nowMillis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return io.github.yaoiwi.anxinlauncher.ElderLunar.desktopText(date)
}

@Composable
private fun RowOfSmallButtons(onSpeakTime: () -> Unit, onOpenSettings: () -> Unit) {
    androidx.compose.foundation.layout.Row {
        Box(
            modifier = Modifier
                .height(34.dp)
                .background(ElderWpTiles.back)
                .clickableNoRipple(onClick = onSpeakTime)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("报时", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1)
        }
        Spacer(Modifier.size(6.dp))
        Box(
            modifier = Modifier
                .height(34.dp)
                .background(ElderWpTiles.back)
                .clickableNoRipple(onClick = onOpenSettings)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("设置", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1)
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))
