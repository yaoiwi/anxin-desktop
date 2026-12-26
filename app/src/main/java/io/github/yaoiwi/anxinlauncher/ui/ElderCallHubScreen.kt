package io.github.yaoiwi.anxinlauncher.ui

import android.Manifest
import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.yaoiwi.anxinlauncher.ElderCallContactsLogic
import io.github.yaoiwi.anxinlauncher.ElderCallPerson
import io.github.yaoiwi.anxinlauncher.ElderCallTab
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderPermissions
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.FamilyContact
import io.github.yaoiwi.anxinlauncher.readPickedPhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text

/** 通讯录「置顶常用」只存规范化号码列表（顺序有意义），单独 prefs 文件，不进备份。 */
internal class ElderCallPinStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_call_pins", Context.MODE_PRIVATE)

    fun load(): List<String> =
        ElderCallContactsLogic.decodePins(sp.getString("pinnedPhonesV1", ""))

    fun save(pins: List<String>): List<String> {
        val clean = ElderCallContactsLogic.sanitizePins(pins)
        sp.edit { putString("pinnedPhonesV1", ElderCallContactsLogic.encodePins(clean)) }
        return clean
    }
}

internal object ElderDeviceContacts {
    private val WITH_PHOTO = arrayOf(
        ContactsContract.CommonDataKinds.Phone._ID,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.Contacts.PHOTO_URI,
    )
    private val BASIC = WITH_PHOTO.dropLast(1).toTypedArray()

    private fun queryPhones(cr: ContentResolver, projection: Array<String>) = cr.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        projection,
        null,
        null,
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
    )

    /** 实时读系统通讯录电话行（需调用方确认已有 READ_CONTACTS），不写入任何本地文件 */
    fun loadAll(context: Context): List<ElderCallPerson> {
        val cr = context.contentResolver
        val cursor = try {
            queryPhones(cr, WITH_PHOTO)
        } catch (_: Throwable) {
            queryPhones(cr, BASIC)
        } ?: return emptyList()
        val out = ArrayList<ElderCallPerson>()
        cursor.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = c.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
            if (numIdx < 0) return emptyList()
            while (c.moveToNext()) {
                val phone = c.getString(numIdx).orEmpty()
                val id = if (idIdx >= 0) c.getLong(idIdx).toString() else phone
                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                val photo = if (photoIdx >= 0) c.getString(photoIdx).orEmpty() else ""
                out.add(ElderCallPerson(id = id, name = name, phone = phone, photoUri = photo))
            }
        }
        return ElderCallContactsLogic.cleanPeople(out)
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** 解码通讯录头像 URI，先算边界再采样，避免超大原图撑爆内存 */
    fun loadPhoto(context: Context, photoUri: String, maxPx: Int = 192): ImageBitmap? {
        if (photoUri.isBlank()) return null
        return try {
            val uri = photoUri.toUri()
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = cr.openInputStream(uri) ?: return null
            try {
                BitmapFactory.decodeStream(boundsStream, null, bounds)
            } finally {
                boundsStream.close()
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmapStream = cr.openInputStream(uri) ?: return null
            return try {
                BitmapFactory.decodeStream(bitmapStream, null, opts)?.asImageBitmap()
            } finally {
                bitmapStream.close()
            }
        } catch (_: Throwable) { null }
    }
}

@Composable
private fun HubActionButton(
    text: String,
    fontTier: Int,
    background: Color,
    contentColor: Color,
    corner: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(corner))
            .background(if (enabled) background else background.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = tierSp(21, fontTier),
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CallContactAvatar(name: String, photoUri: String, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            ElderDeviceContacts.loadPhoto(context, photoUri)
        }
    }
    val bmp = bitmap
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (bmp != null) ElderSegmentOff else elderAvatarColor(name)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            androidx.compose.foundation.Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = ElderFamily.avatarText(name),
                fontSize = tierSp(22, 0),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

/**
 * v0.15.10：「打电话」内置页（联系人 / 拨号键盘两个大切换，底部统一返回桌面）。
 * - 选联系人全程留在安心桌面；点「拨打」后按一键直拨设置直接呼出或预填到系统拨号盘，双卡沿用默认卡；
 * - 通讯录实时读取、不落库不进备份；拒绝授权时保留系统选人（免 READ_CONTACTS）与系统拨号盘兜底。
 */
@Composable
internal fun CallHubOverlay(
    initialTab: ElderCallTab,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    onOpenSystemDialer: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val familyStore = remember { ElderFamilyStore(context) }
    val pinStore = remember { ElderCallPinStore(context) }

    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var hasPermission by remember { mutableStateOf(ElderDeviceContacts.hasPermission(context)) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf("") }
    var allPeople by remember { mutableStateOf<List<ElderCallPerson>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var pins by remember { mutableStateOf(pinStore.load()) }
    var detailPerson by remember { mutableStateOf<ElderCallPerson?>(null) }
    var familyTick by remember { mutableIntStateOf(0) }
    var addingFamily by remember { mutableStateOf(false) }
    var showFamilyPin by remember { mutableStateOf(false) }
    var pendingFamilyPerson by remember { mutableStateOf<ElderCallPerson?>(null) }
    val scope = rememberCoroutineScope()

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) {
            refreshKey++
            loadError = ""
        } else {
            Toast.makeText(context, "未允许读取通讯录，可点系统选人（不用授权）或切到拨号键盘", Toast.LENGTH_LONG).show()
        }
    }

    val pickFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val pair = uri?.let { try { readPickedPhoneNumber(context, it) } catch (_: Throwable) { null } }
        if (pair != null) onDial(pair.second) else Toast.makeText(context, "没选到电话号码，请重试", Toast.LENGTH_SHORT).show()
    }

    val launchFallbackPicker: () -> Unit = {
        try {
            pickFallbackLauncher.launch(
                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI),
            )
        } catch (_: Throwable) {
            Toast.makeText(context, "没有找到通讯录应用，请切到「拨号键盘」手动拨号", Toast.LENGTH_LONG).show()
        }
    }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ElderDeviceContacts.hasPermission(context)
                if (granted != hasPermission) hasPermission = granted
                else if (granted) refreshKey++
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(hasPermission, refreshKey) {
        if (!hasPermission) {
            allPeople = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            try { Result.success(ElderDeviceContacts.loadAll(context)) } catch (t: Throwable) { Result.failure(t) }
        }
        loaded.fold(
            onSuccess = {
                allPeople = it
                loadError = ""
                loading = false
            },
            onFailure = { e ->
                loading = false
                if (e is SecurityException) hasPermission = false
                else loadError = "通讯录暂时读取失败，可点下方按钮重试"
            },
        )
    }

    val visiblePeople = remember(allPeople, query, pins) {
        ElderCallContactsLogic.filterAndSort(allPeople, query, pins)
    }

    val performAddFamily: (ElderCallPerson) -> Unit = { person ->
        val current = try { familyStore.load() } catch (_: Throwable) { emptyList() }
        val state = ElderCallContactsLogic.familyAddState(current, person.phone)
        if (state != ElderCallContactsLogic.FamilyAddState.READY || addingFamily) {
            Toast.makeText(context, ElderCallContactsLogic.familyAddButtonText(state), Toast.LENGTH_SHORT).show()
            detailPerson = null
        } else {
            addingFamily = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        val avatar = if (person.photoUri.isNotBlank()) {
                            FamilyAvatars.importFromUri(
                                context,
                                "callhub_${System.currentTimeMillis()}",
                                person.photoUri.toUri(),
                            )
                        } else null
                        val candidate = FamilyContact(
                            id = "p" + System.currentTimeMillis().toString(36),
                            name = person.name,
                            phone = person.phone,
                            avatarFile = avatar.orEmpty(),
                        )
                        familyStore.save(ElderFamily.addContact(current, candidate))
                    } catch (_: Throwable) { null }
                }
                addingFamily = false
                val ok = saved != null && familyStore.load().any {
                    ElderFamily.normalizePhone(it.phone) == ElderFamily.normalizePhone(person.phone)
                }
                if (ok) {
                    pins = pinStore.save(ElderCallContactsLogic.withPinned(pins, person.phone))
                    familyTick++
                    detailPerson = null
                    Toast.makeText(context, "已加入「家人」页，并置顶到最前", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "加入家人失败，请稍后再试", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val cardBg = if (wpTiles) ElderWpTiles.dial else ElderCard
    val cardInk = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val cardSub = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    val corner = if (wpTiles) 0.dp else 20.dp
    val secondaryBg = if (wpTiles) ElderWpTiles.key else ElderSegmentOff
    val secondaryInk = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val backBg = if (wpTiles) ElderWpTiles.back else ElderAccentFill
    val backInk = if (wpTiles) ElderWpTiles.onTile else ElderOnAccent

    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("打电话", fontSize = tierSp(30, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (tab == ElderCallTab.CONTACTS) {
                "点绿色「拨打」直接打；点名字可置顶或设为家人"
            } else {
                "大号数字按键，按一下读一下，核对后点拨打"
            },
            fontSize = tierSp(14, fontTier),
            color = ElderSubInk,
            maxLines = 2,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(58.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val tabs = listOf(ElderCallTab.CONTACTS to "联系人", ElderCallTab.DIALPAD to "拨号键盘")
            for ((itemTab, label) in tabs) {
                val selected = tab == itemTab
                val bg = when {
                    selected && wpTiles -> ElderWpTiles.dial
                    selected -> ElderAccentFill
                    wpTiles -> ElderWpTiles.back
                    else -> ElderCard
                }
                val fg = if (selected || wpTiles) {
                    if (selected && !wpTiles) ElderOnAccent else Color.White
                } else ElderInk
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(if (wpTiles) 0.dp else 16.dp))
                        .background(bg)
                        .clickable(onClickLabel = label) {
                            focusManager.clearFocus()
                            tab = itemTab
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = tierSp(22, fontTier), fontWeight = FontWeight.Bold, color = fg)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (tab == ElderCallTab.CONTACTS) {
            if (hasPermission) {
                val fieldInk = if (wpTiles) Color.White else ElderInk
                BasicTextField(
                    value = query,
                    onValueChange = { query = it.take(ElderCallContactsLogic.MAX_QUERY_LEN) },
                    singleLine = true,
                    textStyle = TextStyle(color = fieldInk, fontSize = tierSp(20, fontTier)),
                    cursorBrush = SolidColor(ElderAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(if (wpTiles) 0.dp else 16.dp))
                        .background(if (wpTiles) ElderWpTiles.back else ElderCard),
                    decorationBox = { inner ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.weight(1f).heightIn(min = 54.dp), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text("输入姓名或号码找一找", fontSize = tierSp(19, fontTier), color = cardSub)
                                }
                                inner()
                            }
                            if (query.isNotEmpty()) {
                                Box(
                                    modifier = Modifier.size(48.dp).clickable { query = "" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("×", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = fieldInk)
                                }
                            }
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !hasPermission -> {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    "在这里直接找联系人打电话",
                                    fontSize = tierSp(22, fontTier),
                                    fontWeight = FontWeight.Bold,
                                    color = cardInk,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "允许后只在本机读取通讯录里的姓名、头像和号码，不复制保存、不上传，也不会写进备份。也可以不给权限，直接用下面的免授权方式。",
                                    fontSize = tierSp(16, fontTier),
                                    lineHeight = tierSp(24, fontTier),
                                    color = cardSub,
                                )
                            }
                            HubActionButton(
                                text = "允许读取通讯录",
                                fontTier = fontTier,
                                background = ElderWpTiles.go,
                                contentColor = Color.White,
                                corner = corner,
                            ) {
                                try { permLauncher.launch(Manifest.permission.READ_CONTACTS) } catch (_: Throwable) {
                                    ElderPermissions.openAppSettings(context)
                                }
                            }
                            HubActionButton(
                                text = "不授权，从系统通讯录选人",
                                fontTier = fontTier,
                                background = secondaryBg,
                                contentColor = secondaryInk,
                                corner = corner,
                                onClick = launchFallbackPicker,
                            )
                            HubActionButton(
                                text = "打开系统拨号盘",
                                fontTier = fontTier,
                                background = secondaryBg,
                                contentColor = secondaryInk,
                                corner = corner,
                                onClick = onOpenSystemDialer,
                            )
                            HubActionButton(
                                text = "弹窗不出现？去系统应用设置开权限",
                                fontTier = 0,
                                background = ElderBg,
                                contentColor = ElderAccent,
                                corner = corner,
                                onClick = { ElderPermissions.openAppSettings(context) },
                            )
                        }
                    }
                    loading && allPeople.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(corner))
                                .background(cardBg)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("正在读取通讯录…", fontSize = tierSp(20, fontTier), color = cardInk)
                        }
                    }
                    loadError.isNotBlank() -> {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(corner))
                                .background(cardBg)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(loadError, fontSize = tierSp(18, fontTier), color = cardInk)
                            HubActionButton(
                                text = "重新读取通讯录",
                                fontTier = fontTier,
                                background = ElderWpTiles.go,
                                contentColor = Color.White,
                                corner = corner,
                            ) { refreshKey++ }
                            HubActionButton(
                                text = "切到拨号键盘",
                                fontTier = fontTier,
                                background = secondaryBg,
                                contentColor = secondaryInk,
                                corner = corner,
                            ) { tab = ElderCallTab.DIALPAD }
                        }
                    }
                    visiblePeople.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (query.isNotBlank()) "没找到「$query」，换个名字或号码试试" else "通讯录里还没有电话号码",
                                    fontSize = tierSp(20, fontTier),
                                    fontWeight = FontWeight.SemiBold,
                                    color = cardInk,
                                )
                            }
                            if (query.isNotBlank()) {
                                HubActionButton(
                                    text = "清空搜索，看全部联系人",
                                    fontTier = fontTier,
                                    background = secondaryBg,
                                    contentColor = secondaryInk,
                                    corner = corner,
                                ) { query = "" }
                            }
                            HubActionButton(
                                text = "从系统通讯录选人（免授权）",
                                fontTier = fontTier,
                                background = secondaryBg,
                                contentColor = secondaryInk,
                                corner = corner,
                                onClick = launchFallbackPicker,
                            )
                            HubActionButton(
                                text = "切到拨号键盘手动输入",
                                fontTier = fontTier,
                                background = ElderWpTiles.go,
                                contentColor = Color.White,
                                corner = corner,
                            ) { tab = ElderCallTab.DIALPAD }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(if (wpTiles) 6.dp else 10.dp),
                        ) {
                            items(visiblePeople, key = { it.phone }) { person ->
                                val isPinned = person.phone in pins
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(corner))
                                        .background(cardBg)
                                        .clickable(onClickLabel = "${person.name}，更多操作") { detailPerson = person }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CallContactAvatar(person.name, person.photoUri, size = 54.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isPinned) {
                                                Text("★ ", fontSize = tierSp(18, fontTier), color = if (wpTiles) Color(0xFFFFE082) else Color(0xFFB26A00))
                                            }
                                            Text(
                                                text = person.name,
                                                fontSize = tierSp(22, fontTier),
                                                fontWeight = FontWeight.Bold,
                                                color = cardInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = person.phone,
                                            fontSize = tierSp(15, fontTier),
                                            color = cardSub,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier.width(98.dp).height(58.dp)
                                            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 16.dp))
                                            .background(ElderWpTiles.go)
                                            .clickable(onClickLabel = "拨打${person.name}") { onDial(person.phone) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "拨打",
                                            fontSize = tierSp(21, fontTier),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                            item {
                                if (loading) {
                                    Text(
                                        "正在刷新通讯录…",
                                        fontSize = tierSp(14, fontTier),
                                        color = ElderSubInk,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            DialPadPanel(
                fontTier = fontTier,
                wpTiles = wpTiles,
                onDial = onDial,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))
        BigActionButton(
            text = "返回桌面",
            fontTier = fontTier,
            background = backBg,
            contentColor = backInk,
            corner = corner,
            onClick = onBack,
        )
    }

    val detail = detailPerson
    if (detail != null) {
        val currentFamily = remember(familyTick) {
            try { familyStore.load() } catch (_: Throwable) { emptyList() }
        }
        val isPinned = detail.phone in pins
        val addState = ElderCallContactsLogic.familyAddState(currentFamily, detail.phone)
        val dialogBg = if (wpTiles) Color(0xFF1E2933) else ElderCard
        val dialogInk = if (wpTiles) Color.White else ElderInk
        Dialog(
            onDismissRequest = { if (!addingFamily) detailPerson = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(0.92f)
                    .heightIn(max = 640.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(dialogBg)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(detail.name, fontSize = tierSp(26, fontTier), fontWeight = FontWeight.Bold, color = dialogInk)
                Text(detail.phone, fontSize = tierSp(20, fontTier), color = dialogInk)
                HubActionButton(
                    text = "拨打这个号码",
                    fontTier = fontTier,
                    background = ElderWpTiles.go,
                    contentColor = Color.White,
                    corner = corner,
                ) {
                    detailPerson = null
                    onDial(detail.phone)
                }
                HubActionButton(
                    text = if (isPinned) "取消置顶常用" else "置顶到最前面（常用）",
                    fontTier = fontTier,
                    background = secondaryBg,
                    contentColor = secondaryInk,
                    corner = corner,
                ) {
                    pins = pinStore.save(ElderCallContactsLogic.togglePin(pins, detail.phone))
                    detailPerson = null
                }
                HubActionButton(
                    text = if (addingFamily) "正在添加…" else ElderCallContactsLogic.familyAddButtonText(addState),
                    fontTier = fontTier,
                    background = secondaryBg,
                    contentColor = secondaryInk,
                    corner = corner,
                    enabled = addState == ElderCallContactsLogic.FamilyAddState.READY && !addingFamily,
                    onClick = {
                        if (ElderPrefs(context).needsGate()) {
                            pendingFamilyPerson = detail
                            showFamilyPin = true
                            detailPerson = null
                        } else {
                            performAddFamily(detail)
                        }
                    },
                )
                Text(
                    "设为家人后会出现在桌面「家人」页，紧急求助默认接收名单可能随之变化；不需要可点置顶，只排在通讯录前面。",
                    fontSize = tierSp(14, 0),
                    lineHeight = tierSp(20, 0),
                    color = dialogInk.copy(alpha = 0.8f),
                )
                HubActionButton(
                    text = "返回列表",
                    fontTier = fontTier,
                    background = backBg,
                    contentColor = backInk,
                    corner = corner,
                    enabled = !addingFamily,
                    onClick = { detailPerson = null },
                )
            }
        }
    }

    if (showFamilyPin) {
        ElderPinVerifyDialog(
            title = "设为桌面家人前验证子女密码",
            hintText = "输入 PIN 后确认是否加入「家人」页",
            onVerified = {
                showFamilyPin = false
                val p = pendingFamilyPerson
                pendingFamilyPerson = null
                if (p != null) performAddFamily(p)
            },
            onDismiss = {
                showFamilyPin = false
                pendingFamilyPerson = null
            },
        )
    }
}
