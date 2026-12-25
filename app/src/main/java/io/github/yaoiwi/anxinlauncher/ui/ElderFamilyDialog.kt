package io.github.yaoiwi.anxinlauncher.ui

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.readPickedContact
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 子女设置 → 管理家人（最多 6 位）。
 * 添加方式：
 *  1) 从通讯录选择：拉起系统选择器只选一位，App 只读这一条（姓名 / 号码 / 头像），不需要 READ_CONTACTS；
 *  2) 手动输入：没有通讯录应用或不想授权时的兜底。
 * 保存即生效：长辈桌面的「家人」磁贴和紧急求助页下次打开就会显示。
 */
@Composable
fun ElderFamilyDialog(
    onDismiss: () -> Unit,
    onCountChanged: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { ElderFamilyStore(context) }
    var contacts by remember { mutableStateOf(store.load()) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var wechatName by remember { mutableStateOf("") }
    var editingWx by remember { mutableStateOf<FamilyContact?>(null) }
    var wxDraft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    /** v0.7.7：正在等相册选照片的那位家人 */
    var avatarTarget by remember { mutableStateOf<FamilyContact?>(null) }

    LaunchedEffect(contacts) { onCountChanged(contacts.size) }

    val addContact: (FamilyContact) -> Unit = { candidate ->
        val clean = candidate.copy(
            name = candidate.name.trim().ifEmpty { ElderFamily.DEFAULT_NAME },
            phone = ElderFamily.normalizePhone(candidate.phone),
        )
        when {
            contacts.size >= ElderFamily.MAX_CONTACTS -> {
                error = "最多添加 ${ElderFamily.MAX_CONTACTS} 位家人，先移除一位再添加"
                if (clean.avatarFile.isNotBlank()) FamilyAvatars.delete(context, clean.avatarFile)
            }
            !ElderFamily.isValidPhone(clean.phone) -> {
                error = "号码需要 3~20 位数字（例如 13800138000）"
                if (clean.avatarFile.isNotBlank()) FamilyAvatars.delete(context, clean.avatarFile)
            }
            contacts.any { it.phone == clean.phone } -> {
                error = "这个号码已经在家人里了"
                if (clean.avatarFile.isNotBlank()) FamilyAvatars.delete(context, clean.avatarFile)
            }
            else -> {
                val saved = store.save(contacts + clean)
                contacts = saved
                name = ""
                phone = ""
                wechatName = ""
                error = ""
                Toast.makeText(context, "已添加家人：${clean.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pickContact = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        if (uri == null) {
            error = "没选到联系人，请重试或手动输入"
            return@rememberLauncherForActivityResult
        }
        val picked = try { readPickedContact(context, uri) } catch (_: Throwable) { null }
        if (picked == null) {
            error = "没读到号码，请在下面手动输入姓名和号码"
        } else {
            addContact(picked)
        }
    }

    // v0.7.7：给家人换照片——系统相册/文件选择器只返回选中的那一张，复制成本地 256px 小图，不申请存储权限
    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val target = avatarTarget
        avatarTarget = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        val saved = try { FamilyAvatars.importFromUri(context, target.id, uri) } catch (_: Throwable) { null }
        if (saved == null) {
            error = "照片没保存上，请换一张图片（或重新拍照）再试"
        } else {
            if (target.avatarFile.isNotBlank() && target.avatarFile != saved) {
                FamilyAvatars.delete(context, target.avatarFile)
            }
            contacts = store.save(contacts.map { if (it.id == target.id) it.copy(avatarFile = saved) else it })
            error = ""
            Toast.makeText(context, "已换上「${target.name}」的照片", Toast.LENGTH_SHORT).show()
        }
    }

    val pickAvatar: (FamilyContact) -> Unit = { contact ->
        avatarTarget = contact
        try {
            avatarPicker.launch("image/*")
        } catch (_: Throwable) {
            avatarTarget = null
            error = "没有可用的相册或文件选择器"
        }
    }

    val openPicker: () -> Unit = {
        if (contacts.size >= ElderFamily.MAX_CONTACTS) {
            error = "最多添加 ${ElderFamily.MAX_CONTACTS} 位家人，先移除一位再添加"
        } else {
            try {
                pickContact.launch(
                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                )
            } catch (_: Throwable) {
                error = "没有可用的通讯录应用，请在下面手动输入姓名和号码"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text("家人（${contacts.size}/${ElderFamily.MAX_CONTACTS}）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "只保存你挑选的家人；不读取整本通讯录，也不需要通讯录权限。填上微信备注名后，「微信语音 / 微信视频」卡片就能直接找他。点家人头像或下面的「换照片」可从相册换一张照片（只存在本机）。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                if (contacts.isEmpty()) {
                    item {
                        Text(
                            "还没有家人。点下面「从通讯录选择」挑一位，或手动输入。",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
                items(contacts, key = { it.id }) { contact ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FamilyAvatar(
                                contact = contact,
                                size = 46.dp,
                                textSize = 20.sp,
                                modifier = Modifier.clip(CircleShape).clickable { pickAvatar(contact) },
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "换照片",
                                fontSize = 10.sp,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { pickAvatar(contact) }
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(contact.phone, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            Text(
                                if (contact.wechatName.isBlank()) "微信名：默认用「${contact.name}」" else "微信名：${contact.wechatName}",
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                            // v0.8.0：调整顺序（上移 / 下移），家人页、微信选人页、磁贴头像都按这个顺序
                            if (contacts.size > 1) {
                                val idx = contacts.indexOfFirst { it.id == contact.id }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (idx > 0) {
                                        Text(
                                            "↑ 上移",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    contacts = store.save(ElderFamily.moveContact(contacts, contact.id, -1))
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                    if (idx in 0 until contacts.size - 1) {
                                        Text(
                                            "↓ 下移",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    contacts = store.save(ElderFamily.moveContact(contacts, contact.id, 1))
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                        AppButton(text = "微信名", onClick = {
                            editingWx = contact
                            wxDraft = contact.wechatName
                        })
                        Spacer(Modifier.width(4.dp))
                        AppButton(text = "移除", onClick = {
                            FamilyAvatars.delete(context, contact.avatarFile)
                            contacts = store.save(contacts.filterNot { it.id == contact.id })
                            error = ""
                        })
                    }
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    AppButton(
                        text = if (contacts.size >= ElderFamily.MAX_CONTACTS) "已达 ${ElderFamily.MAX_CONTACTS} 位上限" else "从通讯录选择",
                        enabled = contacts.size < ElderFamily.MAX_CONTACTS,
                        onClick = openPicker,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("或手动输入", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    TextField(
                        value = name,
                        onValueChange = { name = it.take(12) },
                        label = "姓名（可不填，默认「家人」）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    TextField(
                        value = phone,
                        onValueChange = { phone = it.take(24) },
                        label = "手机或座机号码",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    TextField(
                        value = wechatName,
                        onValueChange = { wechatName = it.take(32) },
                        label = "微信备注名（选填，打微信电话用）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(error, fontSize = 13.sp, color = MiuixTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        AppButton(
                            text = "添加这位家人",
                            enabled = contacts.size < ElderFamily.MAX_CONTACTS && phone.isNotBlank(),
                            onClick = {
                                addContact(
                                    FamilyContact(
                                        id = "m" + System.currentTimeMillis().toString(36),
                                        name = name,
                                        phone = phone,
                                        wechatName = wechatName,
                                    )
                                )
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "完成", onClick = onDismiss)
            }
        }
    }

    val editing = editingWx
    if (editing != null) {
        Dialog(onDismissRequest = { editingWx = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier.fillMaxWidth(0.86f).clip(RoundedCornerShape(24.dp))
                    .background(MiuixTheme.colorScheme.surface).padding(20.dp),
            ) {
                Text("设置「${editing.name}」的微信名", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "填对方在微信里的备注名或昵称（和你微信通讯录里显示的一致最好找）。留空则默认用姓名「${editing.name}」。",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                TextField(
                    value = wxDraft,
                    onValueChange = { wxDraft = it.take(32) },
                    label = "微信备注名或昵称",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AppButton(text = "取消", onClick = { editingWx = null })
                    Spacer(Modifier.width(8.dp))
                    AppButton(text = "保存", onClick = {
                        val clean = wxDraft.take(32)
                        contacts = store.save(contacts.map {
                            if (it.id == editing.id) it.copy(wechatName = clean) else it
                        })
                        editingWx = null
                    })
                }
            }
        }
    }
}
