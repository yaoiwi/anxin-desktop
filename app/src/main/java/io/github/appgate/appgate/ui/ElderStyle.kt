package io.github.appgate.appgate.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 长辈界面统一配色：白底近黑字、高对比；颜色只作辅助，所有状态都同时有文字说明 */
internal val ElderBg = Color(0xFFF4F5F7)
internal val ElderCard = Color(0xFFFFFFFF)
internal val ElderInk = Color(0xFF111111)
internal val ElderSubInk = Color(0xFF2B2F36)
internal val ElderAccent = Color(0xFF1565C0)
internal val ElderOnAccent = Color(0xFFFFFFFF)
internal val ElderDanger = Color(0xFFC62828)
internal val ElderOnDanger = Color(0xFFFFFFFF)
internal val ElderHairline = Color(0xFFE6E8EC)
internal val ElderHintBg = Color(0xFFE8F1FB)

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
