package io.github.appgate.appgate.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderSettingsActivity
import io.github.appgate.appgate.R
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 长辈桌面（Launcher 入口层）：与 AppGate 拦截层（应用内层）互补。
 * 设计原则（对齐工信部适老化规范）：
 *  - 高对比：全部文字用近黑 #111111，白底对比度 > 15:1（远超 4.5:1 要求），不靠颜色单独传状态；
 *  - 大字号大点击区：磁贴名 24sp、标题 22sp+、点击区 ≥ 96dp 高；
 *  - 单击直达、位置固定：不拖拽、不长按改布局、不轮播、不弹广告；
 *  - 零依赖：不跑 shell、不等 root、不联网，立刻可渲染；
 *  - 永不锁死：底部常驻显眼「返回原桌面」，「子女设置」走 PIN 门（ElderSettingsActivity）。
 */

private val ElderBg = Color(0xFFF4F5F7)
private val ElderCard = Color(0xFFFFFFFF)
private val ElderInk = Color(0xFF111111)
private val ElderSubInk = Color(0xFF2B2F36)
private val ElderAccent = Color(0xFF1565C0)
private val ElderOnAccent = Color(0xFFFFFFFF)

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
fun ElderHomeScreen(configuredTiles: List<String>, onRefreshTiles: () -> Unit) {
    val context = LocalContext.current
    MiuixTheme(controller = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Light) }) {
        SurfaceCompat {
            var now by remember { mutableStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    now = System.currentTimeMillis()
                    delay(15_000L)
                }
            }
            // 过滤未安装的磁贴，但不改变已保存列表顺序（位置固定）
            val installed = remember(configuredTiles) {
                try {
                    context.packageManager.getInstalledApplications(0).map { it.packageName }.toSet()
                } catch (_: Exception) { emptySet() }
            }
            val actions = remember {
                setOfNotNull(
                    if (canResolve(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))) ElderGuard.ACTION_DIAL else null,
                    if (canResolve(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))) ElderGuard.ACTION_SMS else null,
                    if (canResolve(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) ElderGuard.ACTION_CAMERA else null,
                )
            }
            val tiles = remember(configuredTiles, installed, actions) {
                ElderGuard.normalizeTiles(configuredTiles, installed, actions)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ElderBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                // 顶部：大时钟日期 + 子女设置入口（点进去经 ElderSettingsActivity 的 PIN 门）
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)),
                            fontSize = 54.sp, fontWeight = FontWeight.Bold, color = ElderInk,
                        )
                        Text(
                            text = SimpleDateFormat("M月d日 EEEE", Locale.CHINESE).format(Date(now)),
                            fontSize = 22.sp, fontWeight = FontWeight.Medium, color = ElderSubInk,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ElderCard)
                            .clickable {
                                onRefreshTiles()
                                context.startActivity(Intent(context, ElderSettingsActivity::class.java))
                            }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("子女设置", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ElderAccent)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 中部：2 列大磁贴，位置固定，单击直达
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(tiles, key = { it }) { key ->
                        ElderTileCard(key = key, label = elderTileLabel(context, key))
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 底部常驻安全出口：返回原桌面（永不禁用、永不隐藏）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ElderAccent)
                        .clickable { returnToOriginalLauncher(context) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("返回原桌面", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ElderOnAccent)
                }
            }
        }
    }
}

private fun canResolve(context: Context, intent: Intent): Boolean =
    try { intent.resolveActivity(context.packageManager) != null } catch (_: Exception) { false }

@Composable
private fun SurfaceCompat(content: @Composable () -> Unit) = content()

@Composable
private fun ElderTileCard(key: String, label: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ElderCard)
            .clickable { launchElderTile(context, key) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ElderGuard.isActionKey(key)) {
            val badge = when (key) {
                ElderGuard.ACTION_DIAL -> "话"
                ElderGuard.ACTION_SMS -> "信"
                else -> "拍"
            }
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(ElderAccent),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ElderOnAccent)
            }
        } else {
            AppIcon(packageName = key, size = 54.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ElderInk,
            maxLines = 2, lineHeight = 30.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
