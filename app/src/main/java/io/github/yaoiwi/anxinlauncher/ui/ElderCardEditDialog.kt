package io.github.yaoiwi.anxinlauncher.ui

import androidx.core.net.toUri

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.yaoiwi.anxinlauncher.ElderDualAppLogic
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderLog
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderQrLauncher
import io.github.yaoiwi.anxinlauncher.ElderTorch
import io.github.yaoiwi.anxinlauncher.LaunchableApp
import io.github.yaoiwi.anxinlauncher.WeChatCallLauncher
import io.github.yaoiwi.anxinlauncher.queryLaunchableApps
import io.github.yaoiwi.anxinlauncher.queryPackageLaunchTargets
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun canResolveIntent(context: Context, intent: Intent): Boolean =
    try { intent.resolveActivity(context.packageManager) != null } catch (_: Exception) { false }

/** 当前系统能打开的内置动作集合（与桌面过滤、候选列表共用同一判定） */
internal fun availableElderActions(context: Context): Set<String> {
    val wxInstalled = WeChatCallLauncher.isWeChatInstalled(context)
    return setOfNotNull(
        if (canResolveIntent(context, Intent(Intent.ACTION_DIAL, "tel:".toUri()))) ElderGuard.ACTION_DIAL else null,
        if (canResolveIntent(context, Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))) ElderGuard.ACTION_CONTACT_PICK else null,
        if (wxInstalled) ElderGuard.ACTION_WX_CALL else null,
        ElderGuard.ACTION_INFO,
        ElderGuard.ACTION_NIGHT,
        ElderGuard.ACTION_BRIGHTNESS,
        if (ElderTorch.hasFlash(context)) ElderGuard.ACTION_TORCH else null,
        if (canResolveIntent(context, Intent(Intent.ACTION_SENDTO, "smsto:".toUri()))) ElderGuard.ACTION_SMS else null,
        if (canResolveIntent(context, Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) ElderGuard.ACTION_CAMERA else null,
        ElderGuard.ACTION_FAMILY,
        // v0.5.0：未接来电、大字拨号盘，以及按安装情况出现的收款码/扫一扫
        ElderGuard.ACTION_MISSED,
        ElderGuard.ACTION_DIALPAD,
        ElderGuard.ACTION_TODAY,
        if (WeChatCallLauncher.isWeChatInstalled(context)) ElderGuard.ACTION_WX_RECEIVE_QR else null,
        if (WeChatCallLauncher.isWeChatInstalled(context)) ElderGuard.ACTION_WX_SCAN else null,
        if (WeChatCallLauncher.isWeChatInstalled(context)) ElderGuard.ACTION_WX_PAY else null,
        if (ElderQrLauncher.isInstalled(context, ElderGuard.ACTION_ALIPAY_RECEIVE_QR)) ElderGuard.ACTION_ALIPAY_RECEIVE_QR else null,
        if (ElderQrLauncher.isInstalled(context, ElderGuard.ACTION_ALIPAY_SCAN)) ElderGuard.ACTION_ALIPAY_SCAN else null,
        if (ElderQrLauncher.isInstalled(context, ElderGuard.ACTION_ALIPAY_PAY)) ElderGuard.ACTION_ALIPAY_PAY else null,
    )
}

/** 卡片完整默认名称：自定义标签覆盖在外层处理，这里处理参数化个人卡与家人姓名 */
internal fun elderCardDefaultLabel(context: Context, key: String): String {
    val wx = ElderGuard.wxPersonTarget(key)
    if (wx != null) {
        val contact = try {
            ElderFamilyStore(context).load().firstOrNull { it.id == wx.second }
        } catch (_: Throwable) { null }
        // v0.8.0：专属卡主标题直接显示家人姓名，副标题再写「语音通话 / 视频通话」
        return if (contact != null) contact.name.take(12) else (if (wx.first) "微信语音" else "微信视频")
    }
    return elderTileLabel(context, key)
}

internal fun elderCardLabel(context: Context, key: String, labels: Map<String, String>): String =
    ElderGuard.effectiveTileLabel(key, labels) { elderCardDefaultLabel(context, it) }

/**
 * 单张卡片编辑弹窗（首页长按卡片与子女设置磁贴管理共用）。
 * 父组件每次从当前列表重算 label / positionIndex 传入，因此移动、改名、替换后弹窗里显示的位置和名字立即刷新。
 */
@Composable
internal fun ElderCardEditDialog(
    tileKey: String,
    label: String,
    positionIndex: Int,
    totalCount: Int,
    labels: Map<String, String>,
    onRenameLabel: (String) -> Unit,
    onEditPersonPhone: (newPhone: String) -> String?,
    onBindWxPerson: (contactId: String?) -> Unit,
    onReplaceKey: (String) -> Unit,
    /** v0.5.0：按色板序号改这张磁贴的颜色；null 恢复默认 */
    onColorChange: (Int?) -> Unit,
    /** v0.14.0：单卡尺寸覆盖（0 自动 / 1 小方 / 2 宽条 / 3 大方块）；为 null 时不显示尺寸区 */
    spanSize: Int = 0,
    onSpanSizeChange: ((Int) -> Unit)? = null,
    onMove: (Int) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) } // 0 主菜单 1 改名/改号 2 更换目标
    var draftLabel by remember { mutableStateOf("") }
    var draftPhone by remember { mutableStateOf("") }
    var draftQuery by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }
    val family = remember(tileKey) { try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() } }
    val isCallPerson = ElderGuard.callPersonPhone(tileKey) != null
    val isWxTile = ElderGuard.isWeChatKey(tileKey)

    LaunchedEffect(mode) {
        if (mode == 2 && apps.isEmpty()) {
            loadingApps = true
            apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { queryLaunchableApps(context) }
            loadingApps = false
        }
    }

    val actionSet = remember { availableElderActions(context) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                if (positionIndex >= 0) "第 ${positionIndex + 1} / $totalCount 张 · 从左到右、从上到下排列" else "编辑这张卡片",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))

            when (mode) {
                0 -> LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AppButton(
                                text = if (isCallPerson) "改名称 / 号码" else "修改名称",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    draftLabel = label
                                    draftPhone = ElderGuard.callPersonPhone(tileKey).orEmpty()
                                    error = ""
                                    mode = 1
                                },
                            )
                            AppButton(
                                text = "更换应用/功能",
                                modifier = Modifier.weight(1f),
                                onClick = { draftQuery = ""; mode = 2 },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AppButton(
                                text = "前移一位",
                                modifier = Modifier.weight(1f),
                                enabled = positionIndex > 0,
                                onClick = { onMove(-1) },
                            )
                            AppButton(
                                text = "后移一位",
                                modifier = Modifier.weight(1f),
                                enabled = positionIndex >= 0 && positionIndex < totalCount - 1,
                                onClick = { onMove(1) },
                            )
                        }
                    }

                    // v0.5.0：磁贴自定义颜色（Windows 磁贴 / 大字单列主题生效）
                    item {
                        Spacer(Modifier.height(14.dp))
                        Text("磁贴颜色", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "挑一个底色，让这张卡片在桌面上更显眼（简约卡片主题下不显示底色）。",
                            fontSize = 12.sp, lineHeight = 18.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            ElderTilePalette.forEachIndexed { idx, skin ->
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(skin.bg)
                                        .clickable { onColorChange(idx) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("✓", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = skin.content)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        AppButton(text = "恢复默认颜色", onClick = { onColorChange(null) })
                    }

                    // v0.15.9：双开/分身应用默认打开哪个空间，可在编辑里重选或清除默认
                    val dualTargetsList = if (!tileKey.startsWith("@")) {
                        try { queryPackageLaunchTargets(context, tileKey) } catch (_: Throwable) { emptyList() }
                    } else emptyList()
                    if (dualTargetsList.size >= 2) {
                        item {
                            val dualTargets = dualTargetsList
                            val dualPrefs = remember { ElderPrefs(context) }
                            var choiceVal by remember(tileKey) { mutableStateOf(dualPrefs.getDualChoiceValue(tileKey)) }
                            var showChooser by remember(tileKey) { mutableStateOf(false) }
                            val labels = dualOptionLabels(label, dualTargets)
                            val matchedIndex = ElderDualAppLogic.pickTargetIndex(
                                choiceVal,
                                dualTargets.map { it.userId },
                                dualTargets.map { it.userSerial },
                                dualTargets.map { it.className },
                            )
                            Spacer(Modifier.height(14.dp))
                            Text("双开默认应用", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (matchedIndex >= 0) "当前默认：${labels.getOrElse(matchedIndex) { label }}"
                                else "还没选默认：下次点这张卡片时会先让你选一次。",
                                fontSize = 12.sp, lineHeight = 18.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AppButton(
                                    text = if (matchedIndex >= 0) "重选默认" else "现在选一个",
                                    modifier = Modifier.weight(1f),
                                    onClick = { showChooser = true },
                                )
                                AppButton(
                                    text = "清除默认",
                                    modifier = Modifier.weight(1f),
                                    enabled = matchedIndex >= 0,
                                    onClick = {
                                        dualPrefs.setDualChoice(tileKey, null)
                                        choiceVal = null
                                        ElderLog.log(context, "AnxDualApp", "edit clear default pkg=$tileKey")
                                    },
                                )
                            }
                            if (showChooser) {
                                DualAppChooserDialog(
                                    appLabel = label,
                                    targets = dualTargets,
                                    currentChoiceValue = choiceVal,
                                    onSelect = { target ->
                                        dualPrefs.setDualChoice(
                                            tileKey,
                                            ElderDualAppLogic.SavedChoice(target.userId.toLong(), target.className),
                                        )
                                        choiceVal = dualPrefs.getDualChoiceValue(tileKey)
                                        ElderLog.log(context, "AnxDualApp", "edit pick pkg=$tileKey userId=${target.userId} serial=${target.userSerial} cls=${target.className} saved=$choiceVal")
                                        showChooser = false
                                        android.widget.Toast.makeText(
                                            context,
                                            "已保存默认，下次点桌面图标直接打开它",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onDismiss = { showChooser = false },
                                )
                            }
                        }
                    }

                    val onSpanChange = onSpanSizeChange
                    if (onSpanChange != null) {
                        item {
                            var currentSpan by remember(tileKey, spanSize) { mutableIntStateOf(spanSize) }
                            Spacer(Modifier.height(12.dp))
                            Text("磁贴大小（Windows 开始屏幕主题）", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "小方＝约 1/4 宽小正方形；宽条＝半行宽横向长条；大方块＝半行宽大正方形。「自动」会按用途搭配（名称超 4 字用宽条）；手动选小方则固定为小方。",
                                fontSize = 12.sp, lineHeight = 18.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    0 to "自动",
                                    1 to "小方",
                                    2 to "宽条",
                                    3 to "大方块",
                                ).forEach { (spVal, spName) ->
                                    val current = io.github.yaoiwi.anxinlauncher.ElderStartScreenLogic
                                        .normalizeSpanOverride(currentSpan)
                                    val selected = current == spVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant)
                                            .clickable { currentSpan = spVal; onSpanChange(spVal) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (selected) "$spName ✓" else spName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) androidx.compose.ui.graphics.Color.White else MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isWxTile) {
                        item {
                            Spacer(Modifier.height(14.dp))
                            Text("微信通话对象", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "选「每次点开选人」则点卡片后先选打视频还是打语音，再挑家人头像；选某位家人则一键直达给他打微信视频（语音专属卡在磁贴管理里单独添加）。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        val boundTarget = ElderGuard.wxPersonTarget(tileKey)
                        item {
                            WxChoiceRow(
                                title = "每次点开后选人",
                                selected = boundTarget == null,
                                onClick = { onBindWxPerson(null) },
                            )
                        }
                        items(family, key = { "wxbind_" + it.id }) { c ->
                            // 通用「微信通话」绑定某位家人时默认生成视频专属卡（v0.10.1）；已是个人语音卡的保持语音
                            val voice = ElderGuard.wxPersonTarget(tileKey)?.first ?: false
                            WxChoiceRow(
                                title = "${c.name}（${c.wechatName.trim().ifEmpty { c.name }}）",
                                selected = boundTarget?.let { it.first == voice && it.second == c.id } == true,
                                onClick = { onBindWxPerson(c.id) },
                            )
                        }
                    }

                    if (onDelete != null) {
                        item {
                            Spacer(Modifier.height(14.dp))
                            if (!confirmDelete) {
                                AppButton(text = "从首页删除这张卡片", onClick = { confirmDelete = true })
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MiuixTheme.colorScheme.surfaceVariant)
                                        .padding(12.dp),
                                ) {
                                    Text(
                                        "确定删除「$label」吗？以后还可在「子女设置 → 管理桌面磁贴」加回来。",
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AppButton(text = "确定删除", onClick = { onDelete(); onDismiss() })
                                        AppButton(text = "再想想", onClick = { confirmDelete = false })
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> Column {
                    TextField(
                        value = draftLabel,
                        onValueChange = { draftLabel = it.take(12) },
                        label = "卡片名称（最多 12 字，留空恢复默认）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isCallPerson) {
                        Spacer(Modifier.height(10.dp))
                        TextField(
                            value = draftPhone,
                            onValueChange = { draftPhone = it.take(24) },
                            label = "电话号码",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (error.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(error, fontSize = 13.sp, color = MiuixTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        AppButton(text = "返回", onClick = { mode = 0 })
                        Spacer(Modifier.width(8.dp))
                        AppButton(text = "保存", onClick = {
                            if (isCallPerson && draftPhone.trim() != ElderGuard.callPersonPhone(tileKey)) {
                                val err = onEditPersonPhone(draftPhone)
                                if (err != null) {
                                    error = err
                                    return@AppButton
                                }
                            }
                            onRenameLabel(draftLabel)
                            mode = 0
                        })
                    }
                }

                2 -> Column(modifier = Modifier.weight(1f, fill = false)) {
                    TextField(
                        value = draftQuery,
                        onValueChange = { draftQuery = it },
                        label = "搜索应用名、包名或功能（如微信通话）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (loadingApps) {
                        Text("正在加载应用…", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    val q = draftQuery.trim().lowercase()
                    val actionCandidates = ElderGuard.ACTION_KEYS
                        .filter { it in actionSet && it != tileKey }
                        .filter { q.isEmpty() || elderCardLabel(context, it, labels).lowercase().contains(q) }
                    val appCandidates = apps.filter { it.packageName != tileKey && it.packageName !in actionCandidates }
                        .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                        .take(80)
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(actionCandidates + appCandidates.map { it.packageName }, key = { "rep_" + it }) { key ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(elderCardLabel(context, key, labels), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (ElderGuard.isActionKey(key)) "内置快捷功能" else key,
                                        fontSize = 11.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                AppButton(text = "换成这个", onClick = {
                                    onReplaceKey(key)
                                    mode = 0
                                })
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        AppButton(text = "返回", onClick = { mode = 0 })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun WxChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MiuixTheme.colorScheme.primaryContainer else MiuixTheme.colorScheme.surfaceVariant)
            .clickable(enabled = !selected, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Text(
                (if (selected) "✓ " else "") + title,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
