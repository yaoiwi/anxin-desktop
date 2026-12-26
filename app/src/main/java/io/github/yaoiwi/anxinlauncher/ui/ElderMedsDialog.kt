package io.github.yaoiwi.anxinlauncher.ui

import android.app.TimePickerDialog
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderMed
import io.github.yaoiwi.anxinlauncher.ElderMedAlarm
import io.github.yaoiwi.anxinlauncher.ElderMedPhotos
import io.github.yaoiwi.anxinlauncher.ElderMeds
import io.github.yaoiwi.anxinlauncher.ElderMedsStore
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar
import java.util.UUID

/**
 * 吃药提醒管理弹窗（子女设置 → 吃药提醒，v0.4.1）：
 * 录入药名 + 每天服药时间（系统时间选择器），可选药盒照片和备注；
 * 任何改动立即保存并重排闹钟。最多 ${ElderMeds.MAX_MEDS} 种药。
 */
@Composable
internal fun ElderMedsDialog(
    onChanged: (List<ElderMed>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { ElderMedsStore(context) }
    var meds by remember { mutableStateOf(store.load()) }
    var name by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("08:00") }
    var note by remember { mutableStateOf("") }
    var photoFile by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    // 通知权限（API 33+ 运行时申请）：加第一种药时请求一次
    val notifyPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) toast(context, "没给通知权限，到点提醒可能不会弹出；可在系统设置里再开")
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val id = UUID.randomUUID().toString().replace("-", "").take(8)
        val saved = ElderMedPhotos.importFromUri(context, id, uri)
        if (saved != null) photoFile = saved
        else toast(context, "照片没保存上，可以不选照片直接保存")
    }

    fun persist(next: List<ElderMed>) {
        meds = store.save(next)
        ElderMedAlarm.scheduleNext(context)
        onChanged(meds)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 660.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("吃药提醒（${meds.size}/${ElderMeds.MAX_MEDS}）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "到点会在锁屏上全屏弹出大字提醒，老人点「已服用」即可。药名和时间都在这里改。",
                fontSize = 12.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            FullScreenReminderHint()
            Spacer(Modifier.height(2.dp))

            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                if (meds.isEmpty()) {
                    item {
                        Text(
                            "还没有添加药物。\n填写下面的药名和时间，点「添加」即可。",
                            fontSize = 14.sp, lineHeight = 22.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                items(meds, key = { it.id }) { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MedThumb(m.photoFile)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "每天 ${m.time}" + if (m.note.isNotBlank()) " · ${m.note}" else "",
                                fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        AppButton(text = "删除", onClick = {
                            ElderMedPhotos.delete(context, m.photoFile)
                            persist(meds.filterNot { it.id == m.id })
                        })
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            TextField(
                value = name,
                onValueChange = { name = it.take(ElderMeds.NAME_MAX) },
                label = "药名（如：降压药）",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.secondaryContainer)
                        .clickable {
                            val parts = time.split(":")
                            val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
                            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                            TimePickerDialog(
                                context,
                                { _, hh, mm -> time = String.format("%02d:%02d", hh, mm) },
                                h, m, true,
                            ).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text("$time", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    TextField(
                        value = note,
                        onValueChange = { note = it.take(ElderMeds.NOTE_MAX) },
                        label = "备注（选填，如：饭后）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppButton(
                    text = if (photoFile.isBlank()) "选药盒照片（选填）" else "照片已选 ✓ 换一张",
                    onClick = { photoPicker.launch("image/*") },
                )
                Spacer(Modifier.width(10.dp))
                AppButton(text = "清除照片", onClick = { photoFile = "" })
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(error, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(text = "添加", onClick = {
                    val t = ElderMeds.normalizeTime(time)
                    if (name.isBlank()) {
                        error = "请填写药名"
                    } else if (t == null) {
                        error = "时间格式不对"
                    } else if (meds.size >= ElderMeds.MAX_MEDS) {
                        error = "最多 ${ElderMeds.MAX_MEDS} 种，先删掉不需要的"
                    } else {
                        error = ""
                        val med = ElderMed(
                            id = UUID.randomUUID().toString().replace("-", "").take(12),
                            name = name,
                            time = t,
                            note = note,
                            photoFile = photoFile,
                        )
                        if (meds.isEmpty()) requestNotifyIfNeeded(context, notifyPermission)
                        persist(meds + med)
                        toast(context, "已添加，每天 $t 提醒吃「${name.trim()}」")
                        name = ""; time = "08:00"; note = ""; photoFile = ""
                    }
                })
                Spacer(Modifier.width(8.dp))
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun MedThumb(photoFile: String) {
    val context = LocalContext.current
    val bmp = remember(photoFile) {
        if (photoFile.isBlank()) null
        else ElderMedPhotos.file(context, photoFile)?.let {
            try { android.graphics.BitmapFactory.decodeFile(it.absolutePath) } catch (_: Throwable) { null }
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape)
                .background(MiuixTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("药", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun requestNotifyIfNeeded(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<String>,
) {
    if (Build.VERSION.SDK_INT >= 33) {
        try {
            if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (_: Throwable) {}
    }
}

private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}
