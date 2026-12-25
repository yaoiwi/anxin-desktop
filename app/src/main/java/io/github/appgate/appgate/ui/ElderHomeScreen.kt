package io.github.appgate.appgate.ui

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.appgate.appgate.ElderFamily
import io.github.appgate.appgate.ElderFamilyStore
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderInfoCardStore
import io.github.appgate.appgate.ElderLunar
import io.github.appgate.appgate.ElderMeds
import io.github.appgate.appgate.ElderMedsStore
import io.github.appgate.appgate.ElderSettingsActivity
import io.github.appgate.appgate.ElderSpeech
import io.github.appgate.appgate.ElderTileStore
import io.github.appgate.appgate.ElderTorch
import io.github.appgate.appgate.FamilyContact
import io.github.appgate.appgate.WeChatCallLauncher
import io.github.appgate.appgate.WeChatCallMode
import io.github.appgate.appgate.queryLaunchableApps
import io.github.appgate.appgate.readPickedPhoneNumber
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SOS_HOLD_MS = 2_000L

private enum class HomeOverlay { NONE, FAMILY, SOS, WX_VOICE, WX_VIDEO, INFO_CARD, NIGHT }

/** 内置动作与名称解析（与 PackageManager 打交道，放 UI 层，纯过滤逻辑在 ElderGuard 单测） */
internal fun elderTileLabel(context: Context, key: String): String =
    ElderGuard.tileLabel(key) { pkg ->
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }
    }

private fun launchElderTile(context: Context, key: String) {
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
    tileLabels: Map<String, String>,
    fontTier: Int,
    darkMode: Boolean,
    homeStyle: Int,
    refreshTick: Int,
    onRefreshTiles: () -> Unit,
) {
    val context = LocalContext.current
    val familyStore = remember { ElderFamilyStore(context) }
    val tileStore = remember { ElderTileStore(context) }
    var overlay by remember { mutableStateOf(HomeOverlay.NONE) }
    var contacts by remember { mutableStateOf<List<FamilyContact>>(emptyList()) }
    var cardEditKey by remember { mutableStateOf<String?>(null) }
    var wxGuide by remember { mutableStateOf<Pair<String, WeChatCallMode>?>(null) }

    val openOverlay: (HomeOverlay) -> Unit = { target ->
        contacts = if (target == HomeOverlay.NONE) emptyList() else familyStore.load()
        overlay = target
    }
    val closeOverlay = {
        overlay = HomeOverlay.NONE
        onRefreshTiles()
    }

    val startWx: (String, WeChatCallMode) -> Unit = { name, mode ->
        if (WeChatCallLauncher.startCall(context, name, mode)) {
            closeOverlay()
        } else {
            wxGuide = name to mode
        }
    }

    // 长辈页打开时，系统返回键先回到桌面，不直接把桌面退到后台
    BackHandler(enabled = overlay != HomeOverlay.NONE) { closeOverlay() }

    ElderTheme(dark = darkMode) {
        Box(modifier = Modifier.fillMaxSize().background(ElderBg)) {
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
                        // 紧急求助页强制走拨号盘确认，不受「一键直拨」开关影响，避免误触直接呼出 120/110/119
                        onDial = { dialPhone(context, it, direct = false) },
                        infoCard = remember { ElderInfoCardStore(context).load() },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.INFO_CARD -> InfoCardOverlay(
                        card = remember { ElderInfoCardStore(context).load() },
                        contacts = contacts,
                        fontTier = fontTier,
                        onDial = { dialPhone(context, it) },
                        onBack = closeOverlay,
                    )
                    HomeOverlay.WX_VOICE, HomeOverlay.WX_VIDEO -> {
                        val mode = if (overlay == HomeOverlay.WX_VOICE) WeChatCallMode.VOICE else WeChatCallMode.VIDEO
                        WxChooserOverlay(
                            contacts = contacts,
                            mode = mode,
                            fontTier = fontTier,
                            onPick = { c -> startWx(ElderFamily.wechatSearchName(c), mode) },
                            onBack = closeOverlay,
                        )
                    }
                    HomeOverlay.NIGHT -> NightLightOverlay(onBack = closeOverlay)
                    HomeOverlay.NONE -> HomeContent(
                        configuredTiles = configuredTiles,
                        tileLabels = tileLabels,
                        fontTier = fontTier,
                        homeStyle = homeStyle,
                        refreshTick = refreshTick,
                        onOpenFamily = { openOverlay(HomeOverlay.FAMILY) },
                        onOpenSos = { openOverlay(HomeOverlay.SOS) },
                        onOpenInfoCard = { openOverlay(HomeOverlay.INFO_CARD) },
                        onOpenWx = { mode -> openOverlay(if (mode == WeChatCallMode.VOICE) HomeOverlay.WX_VOICE else HomeOverlay.WX_VIDEO) },
                        onOpenNight = { openOverlay(HomeOverlay.NIGHT) },
                        onStartWxPerson = { c, voice ->
                            startWx(ElderFamily.wechatSearchName(c), if (voice) WeChatCallMode.VOICE else WeChatCallMode.VIDEO)
                        },
                        onEditCard = { key -> cardEditKey = key },
                        onRefreshTiles = onRefreshTiles,
                    )
                }
            }
        }

        // 微信无障碍引导弹窗：只有未开启无障碍时出现；也允许「先只打开微信」的降级路径
        val guide = wxGuide
        if (guide != null) {
            val target = guide.first
            val mode = guide.second
            Dialog(onDismissRequest = { wxGuide = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surface).padding(20.dp),
                ) {
                    Text("给「$target」打微信${mode.label}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "微信没有对外开放直接拨打电话的接口。开启一次「微信通话助手」（系统无障碍服务）后，点卡片就能自动打开微信、找到对方并拨出。",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "开启步骤：\n1. 点下面「去开启微信通话助手」\n2. 在列表找到「安心桌面 · 微信通话助手」，打开开关\n3. 返回安心桌面，再点一次这张卡片即可",
                        fontSize = 14.sp, lineHeight = 22.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppButton(
                            text = "去开启微信通话助手",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                WeChatCallLauncher.openAccessibilitySettings(context)
                            },
                        )
                        AppButton(
                            text = "先只打开微信（手动找人）",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                wxGuide = null
                                closeOverlay()
                                WeChatCallLauncher.openWeChatHome(context)
                            },
                        )
                        AppButton(text = "取消", modifier = Modifier.fillMaxWidth(), onClick = { wxGuide = null })
                    }
                }
            }
        }

        // 首页长按卡片 → 编辑 / 排序 / 删除弹窗（直接读写 config.json 并立即刷新桌面）
        val editKey = cardEditKey
        if (editKey != null && editKey in configuredTiles) {
            val idx = configuredTiles.indexOf(editKey)
            val saveNow: (List<String>, Map<String, String>) -> Unit = { t, l ->
                tileStore.save(t, l)
                onRefreshTiles()
            }
            ElderCardEditDialog(
                tileKey = editKey,
                label = elderCardLabel(context, editKey, tileLabels),
                positionIndex = idx,
                totalCount = configuredTiles.size,
                labels = tileLabels,
                onRenameLabel = { newLabel ->
                    saveNow(configuredTiles, ElderGuard.updateTileLabel(tileLabels, editKey, newLabel))
                },
                onEditPersonPhone = { newPhone ->
                    val newKey = ElderGuard.callPersonKey(newPhone)
                    if (newKey == null) "号码需要 3~20 位数字" else {
                        val nextTiles = ElderGuard.replaceTile(configuredTiles, editKey, newKey)
                        val oldName = tileLabels[editKey].orEmpty()
                        val nextLabels = (tileLabels - editKey).let { m ->
                            if (oldName.isNotBlank()) m + (newKey to oldName) else m
                        }
                        saveNow(nextTiles, nextLabels)
                        cardEditKey = newKey
                        null
                    }
                },
                onBindWxPerson = { cid ->
                    val voice = ElderGuard.wxPersonTarget(editKey)?.first ?: (editKey != ElderGuard.ACTION_WX_VIDEO)
                    val newKey = if (cid == null) {
                        if (voice) ElderGuard.ACTION_WX_VOICE else ElderGuard.ACTION_WX_VIDEO
                    } else ElderGuard.wxPersonKey(voice, cid) ?: editKey
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onReplaceKey = { newKey ->
                    saveNow(ElderGuard.replaceTile(configuredTiles, editKey, newKey), tileLabels - editKey)
                    cardEditKey = newKey
                },
                onMove = { delta -> saveNow(ElderGuard.moveTile(configuredTiles, editKey, delta), tileLabels) },
                onDelete = if (configuredTiles.size > 1) {
                    {
                        saveNow(ElderGuard.removeTile(configuredTiles, editKey), tileLabels - editKey)
                        cardEditKey = null
                    }
                } else null,
                onDismiss = { cardEditKey = null },
            )
        }
    }
}

@Composable
private fun HomeContent(
    configuredTiles: List<String>,
    tileLabels: Map<String, String>,
    fontTier: Int,
    homeStyle: Int,
    refreshTick: Int,
    onOpenFamily: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenInfoCard: () -> Unit,
    onOpenWx: (WeChatCallMode) -> Unit,
    onOpenNight: () -> Unit,
    onStartWxPerson: (FamilyContact, Boolean) -> Unit,
    onEditCard: (String) -> Unit,
    onRefreshTiles: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    // v0.4.2 动态磁贴信息：家人数量、信息卡姓名、下次吃药时间（全部本地读取，不联网；
    // refreshTick 与时钟 tick 变化时重算，从吃药提醒页回来/改配置后立即更新）
    val familyList = remember(refreshTick) { ElderFamilyStore(context).load() }
    val infoCardName = remember(refreshTick) { ElderInfoCardStore(context).load().name }
    val medsAll = remember(refreshTick) { ElderMedsStore(context).load() }
    val nextMedLine = remember(medsAll, now) {
        if (medsAll.isEmpty()) {
            null
        } else {
            val dateKey = java.time.LocalDate.now().toString()
            val taken = ElderMedsStore(context).takenToday(dateKey)
            val pending = medsAll.filter { it.id !in taken }
            when (val m = pending.minByOrNull { ElderMeds.nextFireAt(it.time, now) ?: Long.MAX_VALUE }) {
                null -> "今日药已服完"
                else -> "下次吃药 ${m.time} ${m.name}"
            }
        }
    }

    // 「找联系人」磁贴：调起系统通讯录选择器挑号码（免 READ_CONTACTS），返回后按当前设置拨号
    val contactPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val pair = uri?.let { try { readPickedPhoneNumber(context, it) } catch (_: Throwable) { null } }
        if (pair != null) {
            dialPhone(context, pair.second)
        } else {
            Toast.makeText(context, "没选到电话号码，请重试", Toast.LENGTH_SHORT).show()
        }
    }

    val openContactPicker: () -> Unit = {
        try {
            contactPickLauncher.launch(
                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            )
        } catch (_: Throwable) {
            Toast.makeText(context, "没有找到通讯录应用，可直接点「打电话」", Toast.LENGTH_LONG).show()
        }
    }

    val installed = remember(configuredTiles, refreshTick) {
        queryLaunchableApps(context).map { it.packageName }.toSet()
    }
    val actions = remember(refreshTick) { availableElderActions(context) }
    val tiles = remember(configuredTiles, installed, actions) {
        ElderGuard.normalizeTiles(configuredTiles, installed, actions)
    }

    val handleTile: (String) -> Unit = { key ->
        when {
            key == ElderGuard.ACTION_FAMILY -> onOpenFamily()
            key == ElderGuard.ACTION_WX_VOICE -> onOpenWx(WeChatCallMode.VOICE)
            key == ElderGuard.ACTION_WX_VIDEO -> onOpenWx(WeChatCallMode.VIDEO)
            key == ElderGuard.ACTION_CONTACT_PICK -> openContactPicker()
            key == ElderGuard.ACTION_INFO -> onOpenInfoCard()
            key == ElderGuard.ACTION_NIGHT -> onOpenNight()
            key == ElderGuard.ACTION_TORCH -> {
                // 手电筒：点一下开、再点一下关；setTorchMode 免 CAMERA 权限
                when (ElderTorch.toggle(context)) {
                    true -> Toast.makeText(context, "手电筒已打开", Toast.LENGTH_SHORT).show()
                    false -> Toast.makeText(context, "手电筒已关闭", Toast.LENGTH_SHORT).show()
                    null -> Toast.makeText(context, "手电筒不可用（相机被占用或没有闪光灯）", Toast.LENGTH_SHORT).show()
                }
            }
            ElderGuard.callPersonPhone(key) != null -> dialPhone(context, ElderGuard.callPersonPhone(key)!!)
            ElderGuard.wxPersonTarget(key) != null -> {
                val wx = ElderGuard.wxPersonTarget(key)!!
                val c = try {
                    ElderFamilyStore(context).load().firstOrNull { it.id == wx.second }
                } catch (_: Throwable) { null }
                if (c != null) {
                    onStartWxPerson(c, wx.first)
                } else {
                    Toast.makeText(context, "这位家人已被移除，请选其他家人", Toast.LENGTH_SHORT).show()
                    onOpenWx(if (wx.first) WeChatCallMode.VOICE else WeChatCallMode.VIDEO)
                }
            }
            else -> launchElderTile(context, key)
        }
    }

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
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    // v0.4.1：点一下时钟语音报时（本地 TTS，不联网），参考乐龄桌面的语音辅助
                    .clickable(onClickLabel = "语音报时") {
                        ElderSpeech.speak(context, ElderSpeech.timeAnnouncement(now))
                    },
            ) {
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
                Text(
                    // v0.4.1：农历（1900–2100 离线推算），超出范围自动隐藏
                    text = remember(now) {
                        ElderLunar.desktopText(
                            java.time.Instant.ofEpochMilli(now)
                                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        )
                    },
                    fontSize = (dateSize * 0.72f).sp,
                    fontWeight = FontWeight.Medium,
                    color = ElderSubInk,
                    maxLines = 1,
                )
                // v0.4.2 动态信息：配了药就常驻显示下一次吃药时间，不用点开就知道
                if (nextMedLine != null) {
                    Text(
                        text = nextMedLine,
                        fontSize = (dateSize * 0.72f).sp,
                        fontWeight = FontWeight.Medium,
                        color = ElderAccent,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "点一下报时",
                    fontSize = 13.sp,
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

        // v0.4.3 磁贴主题：Windows 磁贴（第一张跨两列宽主磁贴，纯平色块）/ 简约卡片（白底圆角一行一张）
        val wpStyle = ElderHomeStyle.clamp(homeStyle) == ElderHomeStyle.WINDOWS
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(tiles, key = { _, key -> key }, span = { index, _ ->
                GridItemSpan(if (wpStyle && index == 0 && tiles.size > 1) maxLineSpan else 1)
            }) { index, key ->
                if (wpStyle) {
                    ElderTileCard(
                        tileKey = key,
                        label = elderCardLabel(context, key, tileLabels),
                        wide = index == 0 && tiles.size > 1,
                        sub = tileSubInfo(key, familyList, infoCardName),
                        avatar = tileAvatarContact(key, familyList),
                        fontTier = fontTier,
                        onClick = { handleTile(key) },
                        onLongClick = { onEditCard(key) },
                    )
                } else {
                    ElderTileCardClassic(
                        tileKey = key,
                        label = elderCardLabel(context, key, tileLabels),
                        sub = tileSubInfo(key, familyList, infoCardName),
                        avatar = tileAvatarContact(key, familyList),
                        fontTier = fontTier,
                        onClick = { handleTile(key) },
                        onLongClick = { onEditCard(key) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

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
 * 微信语音/视频选人浮层：大头像网格，点一位家人即呼叫（语音或视频由进来的卡片决定）。
 * 不弹键盘、不让老人打字；家人和微信备注名都由子女提前在「管理家人」里配好。
 */
@Composable
private fun WxChooserOverlay(
    contacts: List<FamilyContact>,
    mode: WeChatCallMode,
    fontTier: Int,
    onPick: (FamilyContact) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("微信${mode.label}", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (contacts.isEmpty()) "还没有添加家人" else "点一位家人，自动打开微信给他打${mode.label}电话",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(14.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(ElderCard).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "还没有家人。\n请子女在「子女设置 → 管理家人」里添加家人，并填好微信备注名。",
                    fontSize = tierSp(20, fontTier),
                    lineHeight = tierSp(32, fontTier),
                    color = ElderInk,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(contacts, key = { it.id }) { c ->
                    val avatar = when (fontTier) {
                        ElderFontTier.XLARGE -> 72.dp
                        ElderFontTier.LARGE -> 68.dp
                        else -> 64.dp
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (fontTier == ElderFontTier.XLARGE) 210.dp else 186.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(ElderCard)
                            .clickable(onClickLabel = "微信${mode.label}给${c.name}") { onPick(c) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        FamilyAvatar(contact = c, size = avatar, textSize = tierSp(28, fontTier))
                        Spacer(Modifier.height(8.dp))
                        Text(c.name, fontSize = tierSp(24, fontTier), fontWeight = FontWeight.Bold, color = ElderInk, maxLines = 1)
                        Text(
                            "微信${mode.label}",
                            fontSize = tierSp(15, fontTier),
                            fontWeight = FontWeight.SemiBold,
                            color = ElderAccent,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        BigActionButton(text = "返回桌面", fontTier = fontTier, onClick = onBack)
    }
}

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
private fun ElderTileCardClassic(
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

/** 磁贴动态副标题：家人数量 / 信息卡姓名 / 快捷拨号 / 微信方式（纯函数，无状态） */
private fun tileSubInfo(key: String, family: List<FamilyContact>, infoName: String): String? = when {
    key == ElderGuard.ACTION_FAMILY -> if (family.isEmpty()) "还没有家人" else "共 ${family.size} 位家人"
    key == ElderGuard.ACTION_INFO -> if (infoName.isBlank()) "还没填写信息" else infoName
    ElderGuard.callPersonPhone(key) != null -> "快捷拨号"
    ElderGuard.wxPersonTarget(key) != null ->
        if (ElderGuard.wxPersonTarget(key)!!.first) "微信语音" else "微信视频"
    else -> null
}

/** 绑定了具体家人的微信磁贴直接显示头像（动态磁贴的一部分） */
private fun tileAvatarContact(key: String, family: List<FamilyContact>): FamilyContact? =
    ElderGuard.wxPersonTarget(key)?.let { target ->
        family.firstOrNull { it.id == target.second }
    }

/** 磁贴左上角的引导元素：家人头像 > 动作徽标大字 > 应用图标 */
@Composable
private fun TileLead(tileKey: String, avatar: FamilyContact?, wide: Boolean, fontTier: Int, content: Color) {
    if (avatar != null) {
        FamilyAvatar(contact = avatar, size = 52.dp, textSize = tierSp(24, fontTier))
    } else if (ElderGuard.isActionKey(tileKey)) {
        // WP 磁贴：徽标单字直接平铺在色块上，不再套圆底
        Text(
            text = ElderGuard.tileBadge(tileKey),
            fontSize = if (wide) tierSp(38, fontTier) else tierSp(46, fontTier),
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
private fun ElderTileCard(
    tileKey: String,
    label: String,
    sub: String?,
    avatar: FamilyContact?,
    wide: Boolean,
    fontTier: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val skin = elderTileSkin(tileKey)
    // v0.4.2 Windows Phone 磁贴风：纯平色块、直角、无阴影、无圆底；
    // 标签在左下（宽磁贴为居中横排），一眼看清「这是一块什么事」
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) tileWideHeightDp(fontTier) else tileHeightDp(fontTier))
            .background(skin.bg)
            .combinedClickable(
                onClickLabel = "打开$label",
                onLongClickLabel = "编辑这张卡片",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = if (wide) 10.dp else 14.dp),
    ) {
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TileLead(tileKey, avatar, wide = true, fontTier, skin.content)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label,
                        fontSize = tierSp(26, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = skin.content,
                        maxLines = 1,
                    )
                    if (sub != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = sub,
                            fontSize = 13.sp,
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
                    lineHeight = tierSp(29, fontTier),
                )
                if (sub != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = sub,
                        fontSize = 13.sp,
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
private fun NightLightOverlay(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    DisposableEffect(Unit) {
        val window = activity?.window
        val original = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.attributes = window?.attributes?.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window?.attributes?.apply { screenBrightness = original }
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
