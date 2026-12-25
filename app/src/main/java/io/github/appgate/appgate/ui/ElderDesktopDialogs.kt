package io.github.appgate.appgate.ui

import androidx.compose.foundation.background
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
import io.github.appgate.appgate.InstalledApp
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
                "4~8 位数字。设置后进入「安心桌面」子女设置需输此密码；长辈桌面本身不受影响，「返回原桌面」也永远可直接点。",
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

/** 查询可加入磁贴的应用（非系统应用，按名称排序；纯本地 PackageManager，不联网） */
private fun querySelectableApps(context: android.content.Context): List<InstalledApp> {
    val pm = context.packageManager
    return try {
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(0)
            .asSequence()
            .filter { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { InstalledApp(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
            .toList()
    } catch (_: Exception) { emptyList() }
}

/**
 * 桌面磁贴管理：最多 12 个，顺序即桌面顺序，用「上移」调整（不拖拽，位置可控可预期）。
 * 独立于防护模块：保存回调由设置页写回本 App 的 config.json。
 */
@Composable
fun ElderTilesDialog(
    initialTiles: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(initialTiles.toList()) }

    LaunchedEffect(Unit) {
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { querySelectableApps(context) }
        loading = false
    }

    val labelOf: (String) -> String = { key ->
        if (ElderGuard.isActionKey(key)) ElderGuard.tileLabel(key) { it }
        else apps.firstOrNull { it.packageName == key }?.label
            ?: try {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(key, 0)).toString()
            } catch (_: Exception) { key }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp).clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface).padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("安心桌面磁贴（${selected.size}/${ElderGuard.MAX_TILES}）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "磁贴位置固定，顺序就是桌面上的先后顺序。用「上移」调整位置；桌面只显示已安装且能打开的项目。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                // 已选列表（带顺序调整）
                items(selected, key = { "sel_$it" }) { key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(labelOf(key), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(if (ElderGuard.isActionKey(key)) "内置快捷功能" else key, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        if (selected.indexOf(key) > 0) {
                            AppButton(text = "上移", onClick = {
                                val i = selected.indexOf(key)
                                if (i > 0) {
                                    val m = selected.toMutableList()
                                    val tmp = m[i - 1]; m[i - 1] = m[i]; m[i] = tmp
                                    selected = m
                                }
                            })
                        }
                        AppButton(text = "移除", onClick = { selected = selected - key })
                    }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Text("添加磁贴", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    TextField(value = query, onValueChange = { query = it }, label = "搜索应用名或包名", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                }
                // 候选：内置动作 + 已安装应用（未添加的）
                val q = query.trim().lowercase()
                val actionCandidates = listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_SMS, ElderGuard.ACTION_CAMERA)
                    .filter { it !in selected }
                    .filter { q.isEmpty() || labelOf(it).contains(q) }
                val appCandidates = apps.filter { it.packageName !in selected }
                    .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                    .take(40)
                val canAddMore = selected.size < ElderGuard.MAX_TILES
                if (!canAddMore) {
                    item {
                        Text("已达 ${ElderGuard.MAX_TILES} 个上限，先移除不需要的再添加。",
                            fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
                items(actionCandidates + appCandidates.map { it.packageName }, key = { "cand_$it" }) { key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            Text(labelOf(key), fontSize = 14.sp)
                            Text(if (ElderGuard.isActionKey(key)) "快捷功能" else key, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        AppButton(text = "添加", enabled = canAddMore, onClick = { selected = selected + key })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "恢复默认", onClick = { selected = ElderGuard.DEFAULT_TILES.toList() })
                Spacer(Modifier.width(8.dp))
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "保存", onClick = {
                    onSave(selected.toList())
                    onDismiss()
                })
            }
        }
    }
}
