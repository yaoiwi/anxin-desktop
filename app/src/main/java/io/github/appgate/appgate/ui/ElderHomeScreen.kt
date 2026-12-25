package io.github.appgate.appgate.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.appgate.appgate.ElderFamilyStore
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderSettingsActivity
import io.github.appgate.appgate.FamilyContact
import io.github.appgate.appgate.queryLaunchableApps
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 长辈桌面（Launcher 入口层），v0.2.0：
 *  - 保留 0.1.0 的底层原则：2 列固定磁贴、单击直达、白底黑字高对比、大点击区、不拖拽、不联网；
 *  - 参考其他开源适老桌面补三件事：
 *      1) 家人页（乐龄桌面 / BaldPhone）：大头像卡片，点一下进拨号盘；
 *      2) 紧急求助（BaldPhone / Senioren）：左下角长按 2 秒进入，120/110/119 + 家人快速拨号；
 *      3) 三档字号（工信部适老化规范）：标准 / 大 / 特大，只改长辈桌面；
 *  - 底部常驻「紧急求助」（长按 2 秒）与「家人」；不把「返回原桌面」放在首屏，避免老人误触离开。
 *    需要切回系统桌面时，在「子女设置 → 桌面 → 返回系统桌面」里操作。
 *  - 不申请通讯录/通话权限：家人通过系统选择器逐个挑；拨号一律 ACTION_DIAL，由老人按绿色拨号键。
 *  - 顶部使用 safeDrawingPadding 避开状态栏、挖孔与手势条。
 */

private const val SOS_HOLD_MS = 2_000L

private enum class HomeOverlay { NONE, FAMILY, SOS }

/** 内置动作与名称解析（与 PackageManager 打交道，放 UI 层，纯过滤逻辑在 ElderGuard 单测） */
internal fun elderTileLabel(context: Context, key: String): String =
    ElderGuard.tileLabel(key) { pkg ->
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }
    }

private fun launchElderTile(context: Context, key: String) {
    if (key == ElderGuard.ACTION_FAMILY) return
    val intent: Intent = when (key) {
        ElderGuard.ACTION_DIAL -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))
        ElderGuard.ACTION_SMS -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        ElderGuard.ACTION_CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        else -> context.packageManager.getLaunchIntentForPackage(key)
            ?: Intent(Intent.ACTION_VIEW).apply { setPackage(key) }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val pm = context.packageManager
    val canOpen = try { intent.resolveActivity(pm) != null } catch (_: Exception) { true }
    if (!canOpen) {
        Toast.makeText(context, "这个应用暂时打不开，请联系子女", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "找不到对应的应用，请联系子女", Toast.LENGTH_SHORT).show()
    } catch (t: Throwable) {
        Toast.makeText(context, "打开失败：${t.message ?: "未知原因"}", Toast.LENGTH_SHORT).show()
    }
}

/** 返回原桌面：直接拉起另一个 HOME 桌面 Activity；找不到就跳系统默认应用设置页。绝不锁死。 */
internal fun returnToOriginalLauncher(context: Context) {
    val pm = context.packageManager
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val candidates: List<Pair<String, String>> = try {
        pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY).map {
            it.activityInfo.packageName to it.activityInfo.name
        }
    } catch (_: Exception) { emptyList() }
    val fallback = ElderGuard.pickFallbackLauncher(candidates, context.packageName)
    if (fallback != null) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setComponent(ComponentName(fallback.first, fallback.second))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Toast.makeText(context, "已回到原桌面；若不再使用长辈桌面，可在系统「默认桌面」里更换", Toast.LENGTH_LONG).show()
            return
        } catch (_: Throwable) { /* 回落到系统设置页 */ }
    }
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun ElderHomeScreen(
    configuredTiles: List<String>,
    fontTier: Int,
    refreshTick: Int,
    onRefreshTiles: () -> Unit,
) {
    val context = LocalContext.current
    val familyStore = remember { ElderFamilyStore(context) }
    var overlay by remember { mutableStateOf(HomeOverlay.NONE) }
    var contacts by remember { mutableStateOf<List<FamilyContact>>(emptyList()) }

    val openOverlay: (HomeOverlay) -> Unit = { target ->
        contacts = if (target == HomeOverlay.NONE) emptyList() else familyStore.load()
        overlay = target
    }
    val closeOverlay = {
        overlay = HomeOverlay.NONE
        onRefreshTiles()
    }

    // 长辈页打开时，系统返回键先回到桌面，不直接把桌面退到后台
    BackHandler(enabled = overlay != HomeOverlay.NONE) { closeOverlay() }

    MiuixTheme(controller = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Light) }) {
        Box(modifier = Modifier.fillMaxSize().background(ElderBg)) {
            // 内容统一避开状态栏、挖孔、手势条；外层背景仍铺满全屏
            Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                when (overlay) {
                    HomeOverlay.FAMILY -> FamilyOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        onDial = { dialPhone(context, it) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.SOS -> SosOverlay(
                        contacts = contacts,
                        fontTier = fontTier,
                        onDial = { dialPhone(context, it) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.NONE -> HomeContent(
                        configuredTiles = configuredTiles,
                        fontTier = fontTier,
                        refreshTick = refreshTick,
                        onOpenFamily = { openOverlay(HomeOverlay.FAMILY) },
                        onOpenSos = { openOverlay(HomeOverlay.SOS) },
                        onRefreshTiles = onRefreshTiles,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    configuredTiles: List<String>,
    fontTier: Int,
    refreshTick: Int,
    onOpenFamily: () -> Unit,
    onOpenSos: () -> Unit,
    onRefreshTiles: () -> Unit,
) {
    val context = LocalContext.current
    // 系统语言变化时 LocalConfiguration 会触发重组，时间格式随之更新（避免 lint 的 NonObservableLocale）
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    // 只认「有启动入口」的应用：不用 QUERY_ALL_PACKAGES，也不会出现点了没反应的死磁贴
    val installed = remember(configuredTiles, refreshTick) {
        queryLaunchableApps(context).map { it.packageName }.toSet()
    }
    val actions = remember(refreshTick) {
        setOfNotNull(
            if (canResolve(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))) ElderGuard.ACTION_DIAL else null,
            if (canResolve(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))) ElderGuard.ACTION_SMS else null,
            if (canResolve(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) ElderGuard.ACTION_CAMERA else null,
            ElderGuard.ACTION_FAMILY, // 家人页是内置界面，始终可用
        )
    }
    // 过滤未安装/不可用的磁贴，但不改变已保存列表顺序（位置固定）
    val tiles = remember(configuredTiles, installed, actions) {
        ElderGuard.normalizeTiles(configuredTiles, installed, actions)
    }

    // 时钟与「子女设置」同排：特大字时略收一点时钟字号，保证 360dp 宽屏不挤
    val clockSize = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 58
        ElderFontTier.LARGE -> 56
        else -> 54
    }
    val dateSize = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 25
        ElderFontTier.LARGE -> 24
        else -> 22
    }
    val settingsTextSize = when (ElderFontTier.clamp(fontTier)) {
        ElderFontTier.XLARGE -> 24
        ElderFontTier.LARGE -> 23
        else -> 22
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
    ) {
        // 顶部：大时钟日期 + 子女设置入口（点进去经 ElderSettingsActivity 的 PIN 门）
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = SimpleDateFormat("HH:mm", locale).format(Date(now)),
                    fontSize = clockSize.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElderInk,
                    maxLines = 1,
                )
                Text(
                    text = SimpleDateFormat("M月d日 EEE", Locale.CHINESE).format(Date(now)),
                    fontSize = dateSize.sp,
                    fontWeight = FontWeight.Medium,
                    color = ElderSubInk,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElderCard)
                    .clickable(onClickLabel = "打开子女设置") {
                        onRefreshTiles()
                        context.startActivity(Intent(context, ElderSettingsActivity::class.java))
                    }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("子女设置", fontSize = settingsTextSize.sp, fontWeight = FontWeight.Bold, color = ElderAccent, maxLines = 1)
            }
        }

        Spacer(Modifier.height(12.dp))

        // 中部：2 列大磁贴，位置固定，单击直达
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(tiles, key = { it }) { key ->
                ElderTileCard(
                    tileKey = key,
                    label = elderTileLabel(context, key),
                    fontTier = fontTier,
                    onOpenFamily = onOpenFamily,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 底部常驻操作：紧急求助（长按 2 秒）+ 家人（进入大头像联系人页）
        val buttonHeight = bigButtonHeightDp(fontTier)
        val sosWidth = when (ElderFontTier.clamp(fontTier)) {
            ElderFontTier.XLARGE -> 128.dp
            ElderFontTier.LARGE -> 125.dp
            else -> 122.dp
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SosHoldButton(
                modifier = Modifier.width(sosWidth).height(buttonHeight),
                fontTier = fontTier,
                onTrigger = onOpenSos,
            )
            Spacer(Modifier.width(12.dp))
            BigActionButton(
                text = "家人",
                fontTier = fontTier,
                modifier = Modifier.weight(1f),
                onClick = onOpenFamily,
            )
        }
    }
}

/**
 * 紧急求助入口：必须按住约 2 秒才触发，中途松手即取消（防误触）。
 * 进度用按钮底色从左到右填充表示；读屏用户双击可直接打开求助页（只开页面，不拨号）。
 */
@Composable
private fun SosHoldButton(
    modifier: Modifier,
    fontTier: Int,
    onTrigger: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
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
            .clip(RoundedCornerShape(20.dp))
            .background(ElderDanger)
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

private fun canResolve(context: Context, intent: Intent): Boolean =
    try { intent.resolveActivity(context.packageManager) != null } catch (_: Exception) { false }

@Composable
private fun ElderTileCard(
    tileKey: String,
    label: String,
    fontTier: Int,
    onOpenFamily: () -> Unit,
) {
    val context = LocalContext.current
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
            .height(tileHeightDp(fontTier))
            .clip(RoundedCornerShape(24.dp))
            .background(ElderCard)
            .clickable(onClickLabel = "打开$label") {
                if (tileKey == ElderGuard.ACTION_FAMILY) onOpenFamily() else launchElderTile(context, tileKey)
            }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ElderGuard.isActionKey(tileKey)) {
            Box(
                modifier = Modifier.size(iconSize).clip(CircleShape).background(ElderAccent),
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
        } else {
            AppIcon(packageName = tileKey, size = iconSize)
        }
        Spacer(Modifier.width(gap))
        Text(
            text = label,
            fontSize = tierSp(24, fontTier),
            fontWeight = FontWeight.Bold,
            color = ElderInk,
            maxLines = 3,
            lineHeight = tierSp(30, fontTier),
            modifier = Modifier.weight(1f),
        )
    }
}
