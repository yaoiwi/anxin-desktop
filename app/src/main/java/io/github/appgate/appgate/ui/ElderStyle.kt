package io.github.appgate.appgate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    ElderFontTier.LARGE -> 126.dp
    ElderFontTier.XLARGE -> 138.dp
    else -> 116.dp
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
