package io.github.yaoiwi.anxinlauncher.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderBackupHint
import io.github.yaoiwi.anxinlauncher.ElderCallSim
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderInfoCardStore
import io.github.yaoiwi.anxinlauncher.ElderLog
import io.github.yaoiwi.anxinlauncher.ElderLunar
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import io.github.yaoiwi.anxinlauncher.ElderMissedCalls
import io.github.yaoiwi.anxinlauncher.ElderMissedReminders
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderReminderAlarm
import io.github.yaoiwi.anxinlauncher.ElderReminders
import io.github.yaoiwi.anxinlauncher.ElderRemindersStore
import io.github.yaoiwi.anxinlauncher.ElderSettingsActivity
import io.github.yaoiwi.anxinlauncher.ElderSosSms
import io.github.yaoiwi.anxinlauncher.ElderSpeech
import io.github.yaoiwi.anxinlauncher.ElderTileStore
import io.github.yaoiwi.anxinlauncher.ElderTorch
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.MissedCall
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.WeChatCallMode
import io.github.yaoiwi.anxinlauncher.queryLaunchableApps
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SOS_HOLD_MS = 2_000L

/**
 * v0.7.9：合并后的「微信通话」选人浮层；v0.10.1 起默认打视频、视频按钮在左（语音在右），
 * 点家人即拨出。
 * v0.14.3：去掉「（默认）」字样、磁贴内头像圆圈统一为同色系深色、移除「添加联系人」入口（防误触）。
 */
@Composable
internal fun WxChooserOverlay(
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onPick: (FamilyContact, WeChatCallMode) -> Unit,
    onBack: () -> Unit,
) {
    var mode by remember { mutableStateOf(WeChatCallMode.VIDEO) }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("微信通话", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (contacts.isEmpty()) "还没有添加家人"
            else "先选打视频还是打语音，再点家人",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(10.dp))

        // v0.10.1：视频在左且默认选中；要用语音时点一下右边「打语音」再选人，不靠小图标或颜色单独传意
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
        ) {
            WxModeButton(
                label = "打视频",
                selected = mode == WeChatCallMode.VIDEO,
                fontTier = fontTier,
                wpTiles = wpTiles,
                modifier = Modifier.weight(1f),
                onClick = { mode = WeChatCallMode.VIDEO },
            )
            WxModeButton(
                label = "打语音",
                selected = mode == WeChatCallMode.VOICE,
                fontTier = fontTier,
                wpTiles = wpTiles,
                modifier = Modifier.weight(1f),
                onClick = { mode = WeChatCallMode.VOICE },
            )
        }
        Spacer(Modifier.height(12.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
                    .background(if (wpTiles) ElderWpTiles.back else ElderCard).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "还没有家人。\n请子女在「子女设置 → 管理家人」里添加联系人，\n添加后这里会显示家人头像，点一下就能打微信电话。",
                        fontSize = tierSp(19, fontTier),
                        lineHeight = tierSp(30, fontTier),
                        color = if (wpTiles) ElderWpTiles.onTileMuted else ElderInk,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
            ) {
                items(contacts, key = { it.id }) { c ->
                    val avatar = when (fontTier) {
                        ElderFontTier.XLARGE -> 72.dp
                        ElderFontTier.LARGE -> 68.dp
                        else -> 64.dp
                    }
                    val cardHeight = when (fontTier) {
                        ElderFontTier.XLARGE -> 206.dp
                        ElderFontTier.LARGE -> 194.dp
                        else -> 182.dp
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight)
                            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
                            .background(if (wpTiles) ElderWpTiles.wx else ElderCard)
                            .clickable(onClickLabel = "微信${mode.label}给${c.name}") { onPick(c, mode) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        FamilyAvatar(
                            contact = c,
                            size = avatar,
                            textSize = tierSp(28, fontTier),
                            circleBg = if (wpTiles) Color.Black.copy(alpha = 0.24f) else null,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            c.name,
                            fontSize = tierSp(24, fontTier),
                            fontWeight = FontWeight.Bold,
                            color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                            maxLines = 1,
                        )
                        Text(
                            if (mode.isVoice) "微信语音" else "微信视频",
                            fontSize = tierSp(15, fontTier),
                            fontWeight = FontWeight.SemiBold,
                            color = if (wpTiles) ElderWpTiles.onTileMuted else ElderAccent,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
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

@Composable
private fun WxModeButton(
    label: String,
    selected: Boolean,
    fontTier: Int,
    wpTiles: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        selected && wpTiles -> ElderWpTiles.wx
        selected -> ElderAccentFill
        wpTiles -> ElderWpTiles.back
        else -> ElderCard
    }
    val fg = when {
        selected && wpTiles -> ElderWpTiles.onTile
        selected -> ElderOnAccent
        wpTiles -> ElderWpTiles.onTileMuted
        else -> ElderSubInk
    }
    Box(
        modifier = modifier
            .height(if (fontTier == ElderFontTier.XLARGE) 62.dp else 56.dp)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 18.dp))
            .background(bg)
            .clickable(onClickLabel = if (selected) "$label，已选中" else "切换到$label", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            fontSize = tierSp(20, fontTier),
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SosHoldButton(
    modifier: Modifier,
    fontTier: Int,
    corner: Dp = 20.dp,
    onTrigger: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val trigger by rememberUpdatedState(onTrigger)

    LaunchedEffect(pressed) {
        if (!pressed) {
            progress = 0f
            return@LaunchedEffect
        }
        val start = SystemClock.uptimeMillis()
        while (true) {
            val elapsed = SystemClock.uptimeMillis() - start
            progress = (elapsed / SOS_HOLD_MS.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= SOS_HOLD_MS) {
                progress = 1f
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                trigger()
                break
            }
            delay(24L)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(ElderDangerFill)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                })
            }
            .semantics {
                role = Role.Button
                contentDescription = "紧急求助，长按两秒打开"
                onClick(label = "打开紧急求助") {
                    trigger()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(Color(0x40FFFFFF)),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "紧急求助",
                fontSize = tierSp(21, fontTier),
                fontWeight = FontWeight.Bold,
                color = ElderOnDanger,
                maxLines = 1,
            )
            Text(
                text = if (pressed) "继续按住…" else "长按 2 秒",
                fontSize = tierSp(12, fontTier),
                color = ElderOnDanger,
                maxLines = 1,
            )
        }
    }
}

/**
 * 简约卡片主题（v0.4.3 恢复 v0.4.1 样式）：白底圆角、一行一张；徽标走圆底，
 * 绑定家人的微信卡显示头像。动态副标题以小字跟在名称下面，两个主题能力一致。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ElderTileCardClassic(
    tileKey: String,
    label: String,
    sub: String?,
    avatar: FamilyContact?,
    fontTier: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val iconSize = tileIconDp(fontTier)
    val horizontalPadding = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 10.dp
        ElderFontTier.LARGE -> 12.dp
        else -> 14.dp
    }
    val gap = if (ElderFontTier.clamp(fontTier) == ElderFontTier.STANDARD) 12.dp else 10.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(tileClassicHeightDp(fontTier))
            .clip(RoundedCornerShape(24.dp))
            .background(ElderCard)
            .combinedClickable(
                onClickLabel = "打开$label",
                onLongClickLabel = "编辑这张卡片",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            avatar != null -> FamilyAvatar(contact = avatar, size = iconSize, textSize = tierSp(24, fontTier))
            ElderGuard.isActionKey(tileKey) -> {
                Box(
                    modifier = Modifier.size(iconSize).clip(CircleShape).background(ElderAccentFill),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ElderGuard.tileBadge(tileKey),
                        fontSize = (iconSize.value * 0.5f).sp,
                        fontWeight = FontWeight.Bold,
                        color = ElderOnAccent,
                        maxLines = 1,
                    )
                }
            }
            else -> AppIcon(packageName = tileKey, size = iconSize)
        }
        Spacer(Modifier.width(gap))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = tierSp(23, fontTier),
                fontWeight = FontWeight.Bold,
                color = ElderInk,
                maxLines = 2,
                lineHeight = tierSp(29, fontTier),
            )
            if (sub != null) {
                Text(
                    text = sub,
                    fontSize = 13.sp,
                    color = ElderSubInk,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 磁贴动态副标题：家人数量 / 信息卡姓名 / 未接来电 / 快捷拨号 / 微信方式（纯函数，无状态） */
internal fun tileSubInfo(
    key: String,
    family: List<FamilyContact>,
    infoName: String,
    missedCount: Int = 0,
): String? = when {
    key == ElderGuard.ACTION_FAMILY -> if (family.isEmpty()) "还没有家人" else "共 ${family.size} 位家人"
    key == ElderGuard.ACTION_INFO -> if (infoName.isBlank()) "还没填写信息" else infoName
    key == ElderGuard.ACTION_MISSED -> if (missedCount > 0) "$missedCount 个未接来电" else "暂无未接"
    key == ElderGuard.ACTION_DIALPAD -> "大字按键，点一下就拨"
    key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> "出示我的收款码"
    key == ElderGuard.ACTION_WX_SCAN || key == ElderGuard.ACTION_ALIPAY_SCAN -> "扫对方二维码"
    key == ElderGuard.ACTION_WX_PAY || key == ElderGuard.ACTION_ALIPAY_PAY -> "向商家出示付款码"
    ElderGuard.callPersonPhone(key) != null -> "快捷拨号"
    ElderGuard.wxPersonTarget(key) != null ->
        if (ElderGuard.wxPersonTarget(key)!!.first) "语音通话" else "视频通话"
    else -> null
}

/** 绑定了具体家人的微信磁贴直接显示头像（动态磁贴的一部分） */
internal fun tileAvatarContact(key: String, family: List<FamilyContact>): FamilyContact? =
    ElderGuard.wxPersonTarget(key)?.let { target ->
        family.firstOrNull { it.id == target.second }
    }

/** 磁贴左上角的引导元素：家人头像 > 动作徽标大字 > 应用图标 */
@Composable
private fun TileLead(tileKey: String, avatar: FamilyContact?, wide: Boolean, fontTier: Int, content: Color) {
    if (avatar != null) {
        FamilyAvatar(contact = avatar, size = 52.dp, textSize = tierSp(24, fontTier))
    } else if (ElderGuard.isActionKey(tileKey)) {
        // WP 磁贴：徽标单字直接平铺在色块上，不再套圆底。
        // 字号与标签保持同一量级，避免挤掉下方的动态副标题。
        Text(
            text = ElderGuard.tileBadge(tileKey),
            fontSize = if (wide) tierSp(30, fontTier) else tierSp(34, fontTier),
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1,
        )
    } else {
        AppIcon(packageName = tileKey, size = tileIconDp(fontTier))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ElderTileCard(
    tileKey: String,
    label: String,
    sub: String?,
    avatar: FamilyContact?,
    wide: Boolean,
    single: Boolean = false,
    colorOverride: Int? = null,
    fontTier: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val skin = elderTileSkin(tileKey, colorOverride)
    val horizontal = wide || single
    // v0.4.2 Windows 磁贴风 + v0.5.0 大字单列：纯平色块、直角、无阴影、无圆底
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(
                if (single) tileSingleHeightDp(fontTier)
                else if (wide) tileWideHeightDp(fontTier)
                else tileHeightDp(fontTier)
            )
            .background(skin.bg)
            .combinedClickable(
                onClickLabel = "打开$label",
                onLongClickLabel = "编辑这张卡片",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (horizontal) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TileLead(tileKey, avatar, wide = true, fontTier, skin.content)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label,
                        fontSize = tierSp(if (single) 32 else 26, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = skin.content,
                        maxLines = 1,
                    )
                    if (sub != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = sub,
                            fontSize = if (single) 15.sp else 13.sp,
                            color = skin.content.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                TileLead(tileKey, avatar, wide = false, fontTier, skin.content)
                Spacer(Modifier.weight(1f))
                Text(
                    text = label,
                    fontSize = tierSp(23, fontTier),
                    fontWeight = FontWeight.Bold,
                    color = skin.content,
                    maxLines = 2,
                    lineHeight = tierSp(27, fontTier),
                )
                if (sub != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = sub,
                        fontSize = 12.sp,
                        color = skin.content.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 夜灯浮层（v0.4.1，参考乐龄桌面/BaldPhone）：全屏暖光，晚上起夜当柔光灯用。
 * - 暖琥珀色不刺眼，比手电筒柔、比摸黑亮；
 * - 期间保持亮屏、亮度拉满（暖色下不晃眼）；
 * - 退出时恢复原亮度，不留下系统层副作用。
 */
@Composable
internal fun NightLightOverlay(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    DisposableEffect(Unit) {
        val window = activity?.window
        val original = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window.attributes.apply { screenBrightness = original }
        }
    }
    BackHandler(enabled = true) { onBack() }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFFE8964F)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🌙", fontSize = 96.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "夜灯已点亮",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4A2E52),
            )
            Text(
                "按住手机或放在床头；不用了点下面按钮关掉",
                fontSize = 17.sp,
                color = Color(0xFF6B4472),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF4A2E52))
                .clickable(onClickLabel = "关闭夜灯") { onBack() }
                .padding(horizontal = 48.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("关闭夜灯", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE3B8))
        }
    }
}
