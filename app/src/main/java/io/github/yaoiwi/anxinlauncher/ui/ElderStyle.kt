package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAppTileIcons
import io.github.yaoiwi.anxinlauncher.ElderGuard

/**
 * 长辈界面配色语义。浅色与深色共用同一组语义 key，页面里不再直接写死色值。
 *
 * `accent` 用于深色底上的文字/图标（需要较亮），`accentFill` 用于按钮、选中块等填充底色
 * （需要配白字仍有足够对比度）；`danger` / `dangerFill` 同理。
 * 深色模式对正文与卡片保持 10:1 以上对比度，对强调色保持 5:1 以上。
 */
@Immutable
internal data class ElderPalette(
    val bg: Color,
    val card: Color,
    val ink: Color,
    val subInk: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccent: Color,
    val danger: Color,
    val dangerFill: Color,
    val onDanger: Color,
    val hairline: Color,
    val hintBg: Color,
    val segmentOff: Color,
    val muted: Color,
)

internal val LightElderPalette = ElderPalette(
    bg = Color(0xFFF4F5F7),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF111111),
    subInk = Color(0xFF2B2F36),
    accent = Color(0xFF1565C0),
    accentFill = Color(0xFF1565C0),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFC62828),
    dangerFill = Color(0xFFC62828),
    onDanger = Color(0xFFFFFFFF),
    hairline = Color(0xFFE6E8EC),
    hintBg = Color(0xFFE8F1FB),
    segmentOff = Color(0xFFE9ECF1),
    muted = Color(0xFF9AA0A6),
)

internal val DarkElderPalette = ElderPalette(
    bg = Color(0xFF111315),
    card = Color(0xFF1C2026),
    ink = Color(0xFFF3F5F8),
    subInk = Color(0xFFC9D1DC),
    accent = Color(0xFF8FB8FF),
    accentFill = Color(0xFF2563EB),
    onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFFF8F8F),
    dangerFill = Color(0xFFC62828),
    onDanger = Color(0xFFFFFFFF),
    hairline = Color(0xFF2B313A),
    hintBg = Color(0xFF16283C),
    segmentOff = Color(0xFF2A3039),
    muted = Color(0xFF5A6370),
)

internal val LocalElderPalette = staticCompositionLocalOf { LightElderPalette }

internal val elderColors: ElderPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalElderPalette.current

// 兼容页面里按语义直接引用的简写；全部随 LocalElderPalette 切换，不在页面里写死颜色。
internal val ElderBg: Color
    @Composable @ReadOnlyComposable get() = elderColors.bg
internal val ElderCard: Color
    @Composable @ReadOnlyComposable get() = elderColors.card
internal val ElderInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.ink
internal val ElderSubInk: Color
    @Composable @ReadOnlyComposable get() = elderColors.subInk
internal val ElderAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.accent
internal val ElderAccentFill: Color
    @Composable @ReadOnlyComposable get() = elderColors.accentFill
internal val ElderOnAccent: Color
    @Composable @ReadOnlyComposable get() = elderColors.onAccent
internal val ElderDanger: Color
    @Composable @ReadOnlyComposable get() = elderColors.danger
internal val ElderDangerFill: Color
    @Composable @ReadOnlyComposable get() = elderColors.dangerFill
internal val ElderOnDanger: Color
    @Composable @ReadOnlyComposable get() = elderColors.onDanger
internal val ElderSegmentOff: Color
    @Composable @ReadOnlyComposable get() = elderColors.segmentOff
internal val ElderMuted: Color
    @Composable @ReadOnlyComposable get() = elderColors.muted

/**
 * 长辈桌面字号档位：0 标准 / 1 大 / 2 特大。
 * 只影响长辈桌面（首页、家人页、求助页）的文字与卡片高度，不改系统字体，也不影响子女设置页。
 */
internal object ElderFontTier {
    const val STANDARD = 0
    const val LARGE = 1
    const val XLARGE = 2

    fun clamp(value: Int): Int = value.coerceIn(STANDARD, XLARGE)

    fun scale(value: Int): Float = when (clamp(value)) {
        LARGE -> 1.16f
        XLARGE -> 1.32f
        else -> 1f
    }

    fun label(value: Int): String = when (clamp(value)) {
        LARGE -> "大"
        XLARGE -> "特大"
        else -> "标准"
    }
}

internal fun tierSp(baseSp: Int, tier: Int): TextUnit = (baseSp * ElderFontTier.scale(tier)).sp
internal fun tierSp(baseSp: Float, tier: Int): TextUnit = (baseSp * ElderFontTier.scale(tier)).sp

internal fun tileHeightDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 144.dp
    ElderFontTier.XLARGE -> 156.dp
    else -> 132.dp
}

/** v0.4.2 宽磁贴（第一张主磁贴，跨两列）高度：比方磁贴矮，接近 Windows Phone 2x1 磁贴比例 */
internal fun tileWideHeightDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 104.dp
    ElderFontTier.XLARGE -> 112.dp
    else -> 96.dp
}

/**
 * 磁贴图标反而随字号变大而略缩小：字号越大，两列布局里留给文字宽度越紧张，
 * 图标让出 6~10dp，保证「支付宝」「微信」这类 2~3 字标签在特大档仍能两行内放下。
 */
internal fun tileIconDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 50.dp
    ElderFontTier.XLARGE -> 44.dp
    else -> 54.dp
}

internal fun bigButtonHeightDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 72.dp
    ElderFontTier.XLARGE -> 76.dp
    else -> 68.dp
}

/** 头像占位底色：全部配白色文字，对比度均高于 4.5:1 */
private val ElderAvatarColors = listOf(
    Color(0xFF1565C0),
    Color(0xFF2E7D32),
    Color(0xFF6A1B9A),
    Color(0xFFAD1457),
    Color(0xFF00695C),
    Color(0xFF4527A0),
)

internal fun elderAvatarColor(name: String): Color =
    ElderAvatarColors[(name.hashCode() and 0x7fffffff) % ElderAvatarColors.size]

/**
 * v0.4.3 / v0.5.0 首页磁贴主题档位：
 *  0 = 简约卡片（白底圆角、一行一张，v0.4.1 及之前的样式）
 *  1 = Windows 磁贴（纯平色块、直角、大小混排、动态信息，v0.4.2 引入）
 *  2 = 大字单列（v0.5.0：整行一块超大磁贴，字最大、最好点）
 */
internal object ElderHomeStyle {
    const val CLASSIC = 0
    const val WINDOWS = 1
    const val SINGLE = 2

    fun clamp(value: Int): Int = value.coerceIn(CLASSIC, SINGLE)

    fun label(value: Int): String = when (clamp(value)) {
        CLASSIC -> "简约卡片"
        WINDOWS -> "Windows 开始屏幕"
        else -> "大字单列"
    }
}

/** 「大字单列」主题的整行磁贴高度（比两列方块更高，字更大） */
internal fun tileSingleHeightDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 162.dp
    ElderFontTier.XLARGE -> 178.dp
    else -> 146.dp
}

/** 简约卡片主题的卡片高度（恢复 v0.4.1 尺寸，横向一行一张） */
internal fun tileClassicHeightDp(tier: Int): Dp = when (ElderFontTier.clamp(tier)) {
    ElderFontTier.LARGE -> 126.dp
    ElderFontTier.XLARGE -> 138.dp
    else -> 116.dp
}

/**
 * v0.4.2 Windows Phone 磁贴风配色：语义固定色，不随深浅色模式变化。
 * 参考微软 Modern（Metro）设计语言：纯平色块、一类事一个颜色、白字（黄块配深字）。
 * 每组底色与其文字色的对比度均不低于 4.5:1。
 */
internal data class ElderTileSkin(val bg: Color, val content: Color)

/** v0.5.0 自定义磁贴色板：全部配白字（黄色配深字），对比度均 >= 4.5:1 */
internal val ElderTilePalette: List<ElderTileSkin> = listOf(
    ElderTileSkin(Color(0xFF0074D2), Color.White),        // 0 微软蓝
    ElderTileSkin(Color(0xFF107C10), Color.White),        // 1 微软绿
    ElderTileSkin(Color(0xFFD83B01), Color.White),        // 2 橙红
    ElderTileSkin(Color(0xFFFFB900), Color(0xFF3E2C00)),  // 3 琥珀黄（配深字）
    ElderTileSkin(Color(0xFF5C2D91), Color.White),        // 4 紫
    ElderTileSkin(Color(0xFF007E73), Color.White),        // 5 深青
    ElderTileSkin(Color(0xFFB4009E), Color.White),        // 6 玫红
    ElderTileSkin(Color(0xFF596870), Color.White),        // 7 石板灰
)

/** 仅供 Windows 磁贴主题使用：收录的常用应用用专属品牌底色（手动改色优先），其余两套主题继续用 elderTileSkin */
internal fun startTileSkin(key: String, colorOverride: Int? = null): ElderTileSkin {
    val spec = if (colorOverride != null) null else ElderAppTileIcons.specFor(key)
    return if (spec != null) ElderTileSkin(Color(spec.bgHex), Color(spec.contentHex))
    else elderTileSkin(key, colorOverride)
}

internal fun elderTileSkin(key: String, colorOverride: Int? = null): ElderTileSkin {
    if (colorOverride != null && colorOverride in ElderTilePalette.indices) {
        return ElderTilePalette[colorOverride]
    }
    return when {
    // 电话类：微软蓝
    key == ElderGuard.ACTION_DIAL || key == ElderGuard.ACTION_SMS ||
        key == ElderGuard.ACTION_CONTACT_PICK || ElderGuard.callPersonPhone(key) != null ->
        ElderTileSkin(Color(0xFF0074D2), Color.White)
    // 微信类：微软绿
    key == "com.tencent.mm" || key == ElderGuard.ACTION_WX_CALL || ElderGuard.isLegacyWxTile(key) ||
        ElderGuard.wxPersonTarget(key) != null ->
        ElderTileSkin(Color(0xFF107C10), Color.White)
    // 支付宝主包：微软蓝
    key == "com.eg.android.AlipayGphone" -> ElderTileSkin(Color(0xFF0074D2), Color.White)
    key == ElderGuard.ACTION_TODAY -> ElderTileSkin(Color(0xFF0074D2), Color.White)
    key == ElderGuard.ACTION_FAMILY -> ElderTileSkin(Color(0xFFD83B01), Color.White)   // 家人：橙红
    key == ElderGuard.ACTION_TORCH -> ElderTileSkin(Color(0xFFFFB900), Color(0xFF3E2C00)) // 手电筒：琥珀黄
    key == ElderGuard.ACTION_NIGHT -> ElderTileSkin(Color(0xFF5C2D91), Color.White)     // 夜灯：紫
    key == ElderGuard.ACTION_BRIGHTNESS -> ElderTileSkin(Color(0xFFFFB900), Color(0xFF3E2C00)) // 亮度：黄
    key == ElderGuard.ACTION_INFO -> ElderTileSkin(Color(0xFF007E73), Color.White)      // 信息卡：深青
    key == ElderGuard.ACTION_CAMERA -> ElderTileSkin(Color(0xFF596870), Color.White)    // 拍照：石板灰
    key == ElderGuard.ACTION_MISSED -> ElderTileSkin(Color(0xFFD83B01), Color.White)    // 未接来电：橙红
    key == ElderGuard.ACTION_DIALPAD -> ElderTileSkin(Color(0xFF0074D2), Color.White)   // 大字拨号：蓝
    key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_WX_SCAN ||
        key == ElderGuard.ACTION_WX_PAY ->
        ElderTileSkin(Color(0xFF107C10), Color.White)                                    // 微信收款码/扫一扫/付款码：绿
    key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_SCAN ||
        key == ElderGuard.ACTION_ALIPAY_PAY ->
        ElderTileSkin(Color(0xFF0074D2), Color.White)                                    // 支付宝收款码/扫一扫/付款码：蓝
    else -> ElderTileSkin(Color(0xFF596870), Color.White)                               // 其他普通应用：石板灰
    }
}

/**
 * v0.7.0：Windows 磁贴主题下，二级页面（家人 / 微信选人 / 紧急求助 / 信息卡 / 未接来电 / 拨号盘）
 * 与首页使用同一套纯平色块语义：直角、无阴影、白字（黄色块配深字）。
 * 非 Windows 主题时二级页面仍保持原来的白底圆角卡片。
 */
internal object ElderWpTiles {
    val onTile: Color = Color.White
    val onTileMuted: Color = Color(0xDBFFFFFF)
    val wx: Color = Color(0xFF007E43)
    val danger: Color = Color(0xFFC62828)
    val info: Color = Color(0xFF00838F)
    val dial: Color = Color(0xFF0D47A1)
    val back: Color = Color(0xFF37474F)
    val key: Color = Color(0xFF546E7A)
    val go: Color = Color(0xFF007E43)
    val warn: Color = Color(0xFFF9A825)
    val onWarn: Color = Color(0xFF3E2C00)
    val orange: Color = Color(0xFFD84315)

    /** 家人磁贴底色：沿用家人头像的 6 色板，配白字 */
    fun familyColor(name: String): Color = elderAvatarColor(name)
}
