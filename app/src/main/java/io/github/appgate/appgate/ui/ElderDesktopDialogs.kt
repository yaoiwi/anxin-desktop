package io.github.appgate.appgate.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderPrefs
import io.github.appgate.appgate.FamilyContact
import io.github.appgate.appgate.LaunchableApp
import io.github.appgate.appgate.queryLaunchableApps
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 设置 / 修改 PIN（输入两次确认，纯数字 4~8 位） */
@Composable
fun ElderPinEditDialog(onSaved: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(20.dp),
        ) {
            Text("设置子女密码（PIN）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "4~8 位数字。设置后进入「安心桌面」子女设置需输此密码；长辈桌面本身不受影响，老人正常使用不需要输入。需要切回系统桌面时，可在「子女设置 → 桌面 → 返回系统桌面」操作。",
                fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            TextField(value = p1, onValueChange = { p1 = it.filter { c -> c.isDigit() }.take(8) }, label = "输入 4~8 位数字密码", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            TextField(value = p2, onValueChange = { p2 = it.filter { c -> c.isDigit() }.take(8) }, label = "再输入一次确认", modifier = Modifier.fillMaxWidth())
            if (err.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(err, fontSize = 13.sp, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "保存并开启", onClick = {
                    when {
                        !ElderGuard.isValidPin(p1) -> err = "密码需为 4~8 位纯数字"
                        p1 != p2 -> err = "两次输入不一致，请重新确认"
                        else -> {
                            val prefs = ElderPrefs(context)
                            prefs.savePin(p1)
                            prefs.pinEnabled = true
                            // 刚设置完密码也视为已验证，避免子女立刻被挡在门外
                            ElderPrefs(context).verify(p1)
                            onSaved()
                            onDismiss()
                        }
                    }
                })
            }
        }
    }
}

/**
 * 查询可加入磁贴的应用：只列有启动入口的应用（含系统自带的相机、时钟、设置等），按名称排序。
 * 走 MAIN/LAUNCHER 查询，配合清单里的 <queries>，不需要 QUERY_ALL_PACKAGES 权限。
 */
private fun querySelectableApps(context: android.content.Context): List<LaunchableApp> =
    queryLaunchableApps(context)

/**
 * 桌面磁贴管理（v0.3.0）：最多 12 个，支持上移/下移、编辑名称与目标、删除，以及生成指定联系人拨号卡。
 * 独立于防护模块：保存回调由设置页写回本 App 的 config.json。
 */
@Composable
fun ElderTilesDialog(
    initialTiles: List<String>,
    initialLabels: Map<String, String>,
    initialColors: Map<String, Int> = emptyMap(),
    onSave: (List<String>, Map<String, String>, Map<String, Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var selected by remember { mutableStateOf(initialTiles.toList()) }
    var labels by remember { mutableStateOf(initialLabels) }
    var colors by remember { mutableStateOf(initialColors) }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var hint by remember { mutableStateOf("") }
    val canAddMore = selected.size < ElderGuard.MAX_TILES

    LaunchedEffect(Unit) {
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { querySelectableApps(context) }
    }

    val actionSet = remember { availableElderActions(context) }
    val labelOf: (String) -> String = { key -> elderCardLabel(context, key, labels) }

    val addTile: (String, String?) -> Unit = { key, customName ->
        when {
            key in selected -> hint = "「${labelOf(key)}」已经在桌面上了"
            selected.size >= ElderGuard.MAX_TILES -> hint = "已达 ${ElderGuard.MAX_TILES} 张上限，先删除不需要的卡片"
            else -> {
                selected = selected + key
                if (!customName.isNullOrBlank()) labels = ElderGuard.updateTileLabel(labels, key, customName)
                hint = ""
            }
        }
    }

    val pickPersonCard = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val picked = uri?.let {
            try {
                val pair = io.github.appgate.appgate.readPickedPhoneNumber(context, it)
                pair?.let { (n, p) -> FamilyContact(id = "pick", name = n, phone = p) }
            } catch (_: Throwable) { null }
        }
        val key = picked?.let { ElderGuard.callPersonKey(it.phone) }
        if (picked != null && key != null) addTile(key, picked.name)
        else hint = "没读到这位联系人的号码，可换一位重试"
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 700.dp).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("桌面卡片（${selected.size}/${ElderGuard.MAX_TILES}）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "顺序就是桌面从左到右、从上到下的顺序。点「编辑」可改名、换应用、绑定微信家人；长按首页卡片也能直接编辑。至少保留 1 张。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                itemsIndexed(selected, key = { _, k -> "sel_$k" }) { index, key ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(labelOf(key), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    if (labels.containsKey(key)) "原名：${elderCardDefaultLabel(context, key)}" else if (ElderGuard.isActionKey(key)) "内置快捷功能" else key,
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            CompactChip("编辑", true) { editingKey = key }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactChip("上移", index > 0) {
                                selected = ElderGuard.moveTile(selected, key, -1)
                            }
                            CompactChip("下移", index < selected.size - 1) {
                                selected = ElderGuard.moveTile(selected, key, 1)
                            }
                            CompactChip("删除", selected.size > 1) {
                                selected = ElderGuard.removeTile(selected, key)
                                labels = labels - key
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    // v0.4.3：搜索框提到最上面——输入应用名/包名/功能即可从全部应用里挑，不用在长列表里翻
                    Text("搜索并添加卡片", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    TextField(value = query, onValueChange = { query = it }, label = "输入应用名、包名或功能（如：微信）", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("添加指定联系人拨号卡", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("挑一位通讯录联系人，生成一张写着 TA 名字的专属拨号卡，老人点一下就拨给 TA。", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.height(6.dp))
                    AppButton(
                        text = if (canAddMore) "从通讯录挑一位生成卡片" else "已满 12 张",
                        enabled = canAddMore,
                        onClick = {
                            try {
                                pickPersonCard.launch(android.content.Intent(android.content.Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                            } catch (_: Throwable) { hint = "没有找到系统通讯录选择器" }
                        },
                    )
                    if (hint.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(hint, fontSize = 12.sp, color = MiuixTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(12.dp))
                }

                val q = query.trim().lowercase()
                val actionCandidates = ElderGuard.ACTION_KEYS
                    .filter { it in actionSet && it !in selected }
                    .filter { q.isEmpty() || labelOf(it).lowercase().contains(q) }
                val appCandidates = apps.filter { it.packageName !in selected }
                    .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                    .take(100)
                if (!canAddMore) {
                    item {
                        Text("已达 ${ElderGuard.MAX_TILES} 张上限，先删除不需要的再添加。",
                            fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
                items(actionCandidates + appCandidates.map { it.packageName }, key = { "cand_$it" }) { key ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(labelOf(key), fontSize = 14.sp)
                            Text(
                                when {
                                    key == ElderGuard.ACTION_CONTACT_PICK -> "点开选通讯录里的人再拨号"
                                    key == ElderGuard.ACTION_WX_VOICE || key == ElderGuard.ACTION_WX_VIDEO -> "点开选家人头像；可用「编辑」绑定固定家人"
                                    key == ElderGuard.ACTION_MISSED -> "显示漏接的电话，点一下直接回拨"
                                    key == ElderGuard.ACTION_DIALPAD -> "内置大字数字键盘，不靠系统小键盘"
                                    key == ElderGuard.ACTION_VOICE_FIND -> "按住说话找家人或功能（需麦克风权限）"
                                    key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> "一键出示我的收款码给对方扫"
                                    key == ElderGuard.ACTION_WX_SCAN || key == ElderGuard.ACTION_ALIPAY_SCAN -> "一键打开扫一扫，扫对方二维码"
                                    ElderGuard.isActionKey(key) -> "内置快捷功能"
                                    else -> key
                                },
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        AppButton(text = "添加", enabled = canAddMore, onClick = { addTile(key, null) })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "恢复默认", onClick = {
                    selected = ElderGuard.DEFAULT_TILES.toList()
                    labels = emptyMap()
                })
                Spacer(Modifier.width(6.dp))
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(6.dp))
                AppButton(text = "保存", onClick = {
                    onSave(selected.toList(), labels, colors)
                    onDismiss()
                })
            }
        }
    }

    val currentEditKey = editingKey
    if (currentEditKey != null && currentEditKey in selected) {
        val idx = selected.indexOf(currentEditKey)
        ElderCardEditDialog(
            tileKey = currentEditKey,
            label = labelOf(currentEditKey),
            positionIndex = idx,
            totalCount = selected.size,
            labels = labels,
            onRenameLabel = { newLabel -> labels = ElderGuard.updateTileLabel(labels, currentEditKey, newLabel) },
            onEditPersonPhone = { newPhone ->
                val newKey = ElderGuard.callPersonKey(newPhone)
                if (newKey == null) "号码需要 3~20 位数字" else {
                    selected = ElderGuard.replaceTile(selected, currentEditKey, newKey)
                    labels = (labels - currentEditKey).let {
                        val custom = labels[currentEditKey].orEmpty().ifEmpty { "联系人" }
                        ElderGuard.updateTileLabel(it, newKey, custom)
                    }
                    editingKey = newKey
                    null
                }
            },
            onBindWxPerson = { cid ->
                val voice = ElderGuard.wxPersonTarget(currentEditKey)?.first ?: (currentEditKey == ElderGuard.ACTION_WX_VOICE)
                val newKey = if (cid == null) {
                    if (voice) ElderGuard.ACTION_WX_VOICE else ElderGuard.ACTION_WX_VIDEO
                } else ElderGuard.wxPersonKey(voice, cid) ?: currentEditKey
                selected = ElderGuard.replaceTile(selected, currentEditKey, newKey)
                labels = labels - currentEditKey
                editingKey = newKey
            },
            onReplaceKey = { newKey ->
                selected = ElderGuard.replaceTile(selected, currentEditKey, newKey)
                labels = labels - currentEditKey
                colors = colors - currentEditKey
                editingKey = newKey
            },
            onColorChange = { idx ->
                colors = if (idx == null) colors - currentEditKey else colors + (currentEditKey to idx)
            },
            onMove = { delta -> selected = ElderGuard.moveTile(selected, currentEditKey, delta) },
            onDelete = if (selected.size > 1) {
                {
                    selected = ElderGuard.removeTile(selected, currentEditKey)
                    labels = labels - currentEditKey
                    editingKey = null
                }
            } else null,
            onDismiss = { editingKey = null },
        )
    }
}

@Composable
private fun CompactChip(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) MiuixTheme.colorScheme.secondaryContainer else MiuixTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 13.sp,
            color = if (enabled) MiuixTheme.colorScheme.onSecondaryContainer else MiuixTheme.colorScheme.disabledOnSurface,
        )
    }
}
