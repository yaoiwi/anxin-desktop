package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAppTileIcons
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderWeatherLogic
import io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text

/**
 * v0.14.1：Windows 开始屏幕动态磁贴卡片。
 * 铁律：**底部名称区独立固定，不参与任何轮播/切换，永远显示卡片名称**；
 * 上半区在「图标正面」和「动态信息面」之间柔和淡入淡出。
 * sizeKind：1 小方（1×1）、2 宽条（2×1）、3 大方块（2×2）。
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
    sizeKind: Int,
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

    val isSmall = sizeKind == ElderStartScreenLogic.SPAN_SMALL
    val isWide = sizeKind == ElderStartScreenLogic.SPAN_WIDE
    val hPad = if (isSmall) 4.dp else 10.dp
    val iconSize = when {
        isSmall -> 26.dp
        isWide -> 28.dp
        else -> 50.dp
    }
    val labelAreaH = when {
        isSmall -> 27.dp
        isWide -> 30.dp
        else -> 44.dp
    }
    val labelSp = when {
        isSmall -> 15
        isWide -> 18
        else -> 22
    }
    val labelTextSp = (labelSp * ElderFontTier.scale(fontTier)).coerceAtMost(
        if (isSmall) 18f else if (isWide) 21f else 26f,
    )
    val labelBottomPad = if (isSmall) 5.dp else if (isWide) 6.dp else 10.dp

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
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = hPad)) {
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
                        when {
                            isWide -> {
                                // 宽条高度紧凑：用一行短文案展示动态，避免两行挤在一起
                                val shortBody = live.body.take(5)
                                Text(
                                    text = if (shortBody.isBlank()) live.headline else "${live.headline} $shortBody",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            isSmall -> {
                                Text(
                                    text = live.headline.take(4),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = live.headline,
                                        fontSize = if (live.headline.length <= 2) 40.sp else 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = live.body,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = content.copy(alpha = 0.92f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        // 正面只放干净图标：不塞小字副标题，也不套白色方框
                        val customAppSpec = if (avatar == null) ElderAppTileIcons.specFor(tileKey) else null
                        when {
                            avatar != null -> FamilyAvatar(
                                contact = avatar,
                                size = if (isSmall || isWide) 30.dp else 56.dp,
                                textSize = tierSp(if (isSmall || isWide) 15 else 22, fontTier),
                                circleBg = Color.Black.copy(alpha = 0.24f),
                            )
                            customAppSpec != null -> CommonAppTileMark(
                                spec = customAppSpec,
                                size = if (isSmall) 42.dp else if (isWide) 44.dp else 58.dp,
                                tint = content,
                                bg = bg,
                            )
                            tileKey == "com.tencent.mm" || tileKey == "com.eg.android.AlipayGphone" ||
                                (!ElderGuard.isActionKey(tileKey) && ElderGuard.wxPersonTarget(tileKey) == null) -> {
                                AppIcon(
                                    packageName = tileKey,
                                    size = if (isSmall) 28.dp else if (isWide) 30.dp else 54.dp,
                                )
                            }
                            else -> StartTileGlyph(
                                tileKey = tileKey,
                                size = iconSize,
                                tint = content,
                                bg = bg,
                            )
                        }
                    }
                }
            }

            // —— 底部名称区：固定高度、常驻显示 ——
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(labelAreaH),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = labelTextSp.sp,
                    lineHeight = (labelTextSp + 3f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(labelBottomPad))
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

/**
 * v0.14.1 自定义 2D 拼图网格：每块磁贴按 PlacedBox 给出的精确 x/y/宽/高摆放。
 * 因为坐标和高度提前由纯函数算好，大方块旁边能紧挨着塞宽条和小方，不再受行高对齐限制。
 * 外层整块支持上下滑动，顶部时间带不参与滚动。
 */
@Composable
internal fun StartMosaicGrid(
    boxes: List<ElderStartScreenLogic.PlacedBox>,
    totalHeight: Dp,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    itemContent: @Composable (ElderStartScreenLogic.PlacedBox) -> Unit,
) {
    val scroll = scrollState
    val density = LocalDensity.current
    Layout(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll),
        content = {
            boxes.forEach { b -> itemContent(b) }
        },
    ) { measurables, constraints ->
        val placeables = measurables.mapIndexed { index, m ->
            val b = boxes[index]
            val wPx = with(density) { b.widthDp.dp.roundToPx() }.coerceAtLeast(1)
            val hPx = with(density) { b.heightDp.dp.roundToPx() }.coerceAtLeast(1)
            m.measure(Constraints.fixed(wPx, hPx))
        }
        val layoutHPx = with(density) { totalHeight.roundToPx() }
            .coerceAtLeast(0)
            .coerceAtLeast(constraints.minHeight)
        layout(constraints.maxWidth, layoutHPx) {
            placeables.forEachIndexed { index, p ->
                val b = boxes[index]
                val xPx = with(density) { b.xDp.dp.roundToPx() }
                val yPx = with(density) { b.yDp.dp.roundToPx() }
                p.place(x = xPx, y = yPx)
            }
        }
    }
}

/**
 * v0.15.0：开始屏幕顶部固定时间带——只保留大时间、可选天气块（纯展示不可点）与「设置」入口。
 * 按用户要求去掉「点大时间 / 日期语音报时」，顶部除「设置」外任何位置点了都无反应。
 */
@Composable
internal fun StartClockHeader(
    nowMillis: Long,
    fontTier: Int,
    weather: ElderWeatherLogic.WeatherReading? = null,
    onOpenSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val fontScale = LocalDensity.current.fontScale
    val dateStr = java.text.SimpleDateFormat("M月d日 EEE", locale).format(java.util.Date(nowMillis))
    val lunarFull = rememberLunarText(nowMillis).orEmpty()
    val lunarShort = lunarFull.substringBefore(" · ") // 去掉「· 马年」后缀，防止日期行末尾被挤成省略号
    val dateLine = if (lunarShort.isBlank()) dateStr else "$dateStr · $lunarShort"

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        val availableWidthDp = maxWidth.value.toInt()
        // v0.15.1：按容器真实可用宽度与系统字体缩放自动降时间字号、收窄天气块
        val spec = remember(availableWidthDp, fontScale, weather != null) {
            ElderStartScreenLogic.startHeaderSpec(availableWidthDp, fontScale, weather != null)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = java.text.SimpleDateFormat("HH:mm", locale).format(java.util.Date(nowMillis)),
                fontSize = spec.timeSp.sp,
                lineHeight = (spec.timeSp * 1.25f).sp,
                fontWeight = FontWeight.Bold,
                color = ElderInk,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f),
            )
            WeatherInlineBlock(
                weather = weather,
                primarySp = spec.weatherPrimarySp,
                rangeSp = spec.weatherRangeSp,
                maxWidthDp = spec.weatherMaxWidthDp.toFloat(),
                compactText = spec.compactWeatherText,
                hideRange = spec.hideWeatherRange,
                endPaddingDp = 10f,
            )
            HeaderSmallButton(text = "设置", onClick = onOpenSettings)
        }
        Text(
            text = dateLine,
            fontSize = (17f * ElderFontTier.scale(fontTier)).coerceAtMost(20f).sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Medium,
            color = ElderSubInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }
}

@Composable
private fun HeaderSmallButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(33.dp)
            .background(ElderWpTiles.back)
            .clickableNoRipple(onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun rememberLunarText(nowMillis: Long): String? {
    val date = java.time.Instant.ofEpochMilli(nowMillis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return io.github.yaoiwi.anxinlauncher.ElderLunar.desktopText(date)
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

/**
 * v0.15.3：可复用的顶部天气块——纯展示（不带任何 clickable、不播报），高温暖红/低温深蓝/雨雪雨蓝。
 * Windows 开始屏幕与「简约卡片 / 大字单列」主题共用。
 */
@Composable
internal fun WeatherInlineBlock(
    weather: ElderWeatherLogic.WeatherReading?,
    primarySp: Float,
    rangeSp: Float,
    maxWidthDp: Float,
    modifier: Modifier = Modifier,
    compactText: Boolean = false,
    hideRange: Boolean = false,
    endPaddingDp: Float = 4f,
) {
    if (weather == null) return
    val weatherColor = when (ElderWeatherLogic.tempEmphasis(weather)) {
        ElderWeatherLogic.TempEmphasis.HOT -> Color(0xFFC62828)
        ElderWeatherLogic.TempEmphasis.COLD -> Color(0xFF1565C0)
        ElderWeatherLogic.TempEmphasis.PRECIP -> Color(0xFF0277BD)
        ElderWeatherLogic.TempEmphasis.NONE -> ElderInk
    }
    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier
            .widthIn(max = maxWidthDp.dp)
            .padding(end = endPaddingDp.dp),
    ) {
        Text(
            text = if (compactText) ElderWeatherLogic.compactPrimaryLine(weather) else ElderWeatherLogic.primaryLine(weather),
            fontSize = primarySp.sp,
            lineHeight = (primarySp * 1.25f).sp,
            fontWeight = FontWeight.Bold,
            color = weatherColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (!hideRange) {
            Text(
                text = ElderWeatherLogic.rangeLine(weather),
                fontSize = rangeSp.sp,
                lineHeight = (rangeSp * 1.3f).sp,
                fontWeight = FontWeight.Medium,
                color = ElderSubInk,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
