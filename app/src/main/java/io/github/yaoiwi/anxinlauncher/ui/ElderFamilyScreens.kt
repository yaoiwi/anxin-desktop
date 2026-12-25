package io.github.yaoiwi.anxinlauncher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.FamilyAvatars
import io.github.yaoiwi.anxinlauncher.FamilyContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text

/**
 * 拨号：
 *  - 默认（[direct] = false，读取 ElderPrefs.directDial 默认值）跳系统拨号盘（ACTION_DIAL），老人按一下绿色拨号键即可拨出；
 *  - 只有子女在设置里开启「一键直拨」并已授予 CALL_PHONE 时才走 ACTION_CALL 直接呼出；
 *  - 直接呼出失败（权限被撤/厂商限制）自动回落系统拨号盘，保证电话一定能打。
 */
internal fun dialPhone(context: Context, rawPhone: String, direct: Boolean = ElderPrefs(context).directDial): Boolean {
    val phone = ElderFamily.normalizePhone(rawPhone)
    if (!ElderFamily.isValidPhone(phone)) {
        Toast.makeText(context, "号码不对，请联系子女检查", Toast.LENGTH_SHORT).show()
        return false
    }
    // v0.12.0：记录从安心桌面发起拨号，挂断后 15 分钟内自动回桌面
    io.github.yaoiwi.anxinlauncher.ElderCallReturn.markLaunchedFromHome(context)
    if (direct && context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
        try {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", phone, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // v0.7.3：沿用系统默认电话卡，避免双卡每次弹窗选卡
            io.github.yaoiwi.anxinlauncher.ElderCallSim.applyDefaultSim(context, callIntent)
            context.startActivity(callIntent)
            return true
        } catch (_: Throwable) { /* 回落拨号盘 */ }
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // v0.7.3：未开启一键直拨时也把系统默认卡带给拨号盘，减少二次选卡
    io.github.yaoiwi.anxinlauncher.ElderCallSim.applyDefaultSim(context, intent)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到拨号应用，请手动拨打 $phone", Toast.LENGTH_LONG).show()
        false
    } catch (_: Throwable) {
        Toast.makeText(context, "打开拨号失败，请手动拨打 $phone", Toast.LENGTH_LONG).show()
        false
    }
}

/** 家人头像：有本地照片显示照片，否则显示姓名首字（大色块 + 白字） */
@Composable
internal fun FamilyAvatar(
    contact: FamilyContact,
    size: Dp,
    textSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val file = remember(contact.avatarFile) { FamilyAvatars.file(context, contact.avatarFile) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = contact.avatarFile) {
        value = if (file == null) null else withContext(Dispatchers.IO) {
            try { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() } catch (_: Throwable) { null }
        }
    }
    val bmp = bitmap
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (bmp == null) elderAvatarColor(contact.name) else ElderSegmentOff),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = ElderFamily.avatarText(contact.name),
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/** 整行大按钮：返回桌面 / 我没事，返回桌面 */
@Composable
internal fun BigActionButton(
    text: String,
    fontTier: Int,
    modifier: Modifier = Modifier,
    background: Color = ElderAccentFill,
    contentColor: Color = ElderOnAccent,
    corner: Dp = 20.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(corner))
            .background(background)
            .clickable(onClickLabel = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = tierSp(22, fontTier),
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * 家人页（长辈桌面内全屏浮层）：大头像 + 姓名 + 号码，点整张卡片即拨号（默认进拨号盘，开启一键直拨后直接呼出）。
 * 参考乐龄桌面 / BaldPhone 的「亲情联系人」：只放最常打的几个人，不做搜索、不做列表层级。
 */
@Composable
internal fun FamilyOverlay(
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    onOpenSos: () -> Unit,
    onAddContact: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ElderBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("家人", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (contacts.isEmpty()) "还没有添加家人" else "点一下卡片，即可拨打这位家人",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(14.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
                    .background(if (wpTiles) ElderWpTiles.back else ElderCard)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "还没有家人",
                        fontSize = tierSp(28, fontTier),
                        fontWeight = FontWeight.Bold,
                        color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "点下面「添加联系人」，添加后会显示在这里，点一下就能拨号。\n也可以请子女在「子女设置 → 管理家人」里添加。",
                        fontSize = tierSp(17, fontTier),
                        lineHeight = tierSp(27, fontTier),
                        color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    AppButton(text = "添加联系人", onClick = onAddContact)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 12.dp),
            ) {
                items(contacts, key = { it.id }) { contact ->
                    FamilyContactCard(contact, fontTier, wpTiles) { onDial(contact.phone) }
                }
                // v0.7.9：网格末尾轻量「添加联系人」磁贴，不抢真人卡片的主操作
                item(key = "__add_contact__") {
                    AddContactTile(fontTier = fontTier, wpTiles = wpTiles, onClick = onAddContact)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // v0.6.0 紧急求助从首页移到家人页底部：老人找家人时就在同一页，仍要长按 2 秒，避免误触
        SosHoldButton(
            modifier = Modifier.fillMaxWidth().height(bigButtonHeightDp(fontTier)),
            fontTier = fontTier,
            corner = if (wpTiles) 0.dp else 20.dp,
            onTrigger = onOpenSos,
        )
        Spacer(Modifier.height(10.dp))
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

/** v0.7.9：家人二级页 / 微信选人页网格末尾的轻量添加入口 */
@Composable
internal fun AddContactTile(fontTier: Int, wpTiles: Boolean, onClick: () -> Unit) {
    val cardHeight = when (fontTier) {
        ElderFontTier.XLARGE -> 206.dp
        ElderFontTier.LARGE -> 194.dp
        else -> 182.dp
    }
    val shape = RoundedCornerShape(if (wpTiles) 0.dp else 24.dp)
    val ink = if (wpTiles) ElderWpTiles.onTile else ElderAccent
    val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(shape)
            .background(if (wpTiles) ElderWpTiles.back else ElderCard)
            .border(1.5.dp, if (wpTiles) ElderWpTiles.onTileMuted else ElderAccent.copy(alpha = 0.55f), shape)
            .clickable(onClickLabel = "添加联系人", onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("＋", fontSize = tierSp(40, fontTier), fontWeight = FontWeight.Bold, color = ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "添加联系人",
            fontSize = tierSp(21, fontTier),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "添加后显示在这里",
            fontSize = tierSp(13, fontTier),
            color = subInk,
            maxLines = 1,
        )
    }
}

@Composable
private fun FamilyContactCard(contact: FamilyContact, fontTier: Int, wpTiles: Boolean, onClick: () -> Unit) {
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
    // v0.7.0：Windows 磁贴主题下，家人卡片改为纯平色块（家人口板色 + 白字），与首页磁贴一致
    val bg = if (wpTiles) ElderWpTiles.familyColor(contact.name) else ElderCard
    val ink = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    val hint = if (wpTiles) ElderWpTiles.onTile else ElderAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 24.dp))
            .background(bg)
            .clickable(onClickLabel = "给${contact.name}拨号", onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        FamilyAvatar(contact = contact, size = avatar, textSize = tierSp(28, fontTier))
        Spacer(Modifier.height(6.dp))
        Text(
            text = contact.name,
            fontSize = tierSp(24, fontTier),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
        )
        Text(
            text = contact.phone,
            fontSize = tierSp(12, fontTier),
            color = subInk,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text("点一下拨号", fontSize = tierSp(14, fontTier), fontWeight = FontWeight.SemiBold, color = hint)
    }
}

/**
 * 紧急求助页：120 / 110 / 119 三个大按钮 + 家人快速拨号 + 明显退出按钮。
 * 防误触：入口（家人页底部）需要长按约 2 秒；进来后还要再点一次号码才会打开拨号盘，不会自动拨出。
 */
@Composable
internal fun SosOverlay(
    contacts: List<FamilyContact>,
    fontTier: Int,
    wpTiles: Boolean,
    onDial: (String) -> Unit,
    infoCard: io.github.yaoiwi.anxinlauncher.ElderInfoCard = io.github.yaoiwi.anxinlauncher.ElderInfoCard(),
    onOpenInfoCard: (() -> Unit)? = null,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ElderBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("紧急求助", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderDanger)
        Spacer(Modifier.height(4.dp))
        Text(
            "点一下号码，打开拨号界面后按绿色拨号键",
            fontSize = tierSp(15, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmergencyNumberCard("120", "急救", fontTier, wpTiles, Modifier.weight(1f)) { onDial("120") }
            EmergencyNumberCard("110", "报警", fontTier, wpTiles, Modifier.weight(1f)) { onDial("110") }
            EmergencyNumberCard("119", "火警", fontTier, wpTiles, Modifier.weight(1f)) { onDial("119") }
        }

        Spacer(Modifier.height(14.dp))
        // 信息卡入口：只有子女填写过内容才显示（血型/病史对急救人员最有用）
        if (onOpenInfoCard != null && !io.github.yaoiwi.anxinlauncher.ElderInfoCards.isEmpty(infoCard)) {
            BigActionButton(
                text = "查看信息卡（住址 / 病史）",
                fontTier = fontTier,
                background = if (wpTiles) ElderWpTiles.info else ElderCard,
                contentColor = if (wpTiles) ElderWpTiles.onTile else ElderInk,
                corner = if (wpTiles) 0.dp else 20.dp,
                onClick = onOpenInfoCard,
            )
            Spacer(Modifier.height(10.dp))
        }
        Text("联系家人", fontSize = tierSp(20, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(8.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
                    .background(if (wpTiles) ElderWpTiles.back else ElderCard)
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "还没有添加家人。\n请子女在「子女设置 → 家人」里添加，之后这里会显示家人的大按钮。",
                    fontSize = tierSp(17, fontTier),
                    lineHeight = tierSp(26, fontTier),
                    color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (wpTiles) 8.dp else 10.dp),
            ) {
                items(contacts, key = { it.id }) { contact ->
                    SosContactRow(contact, fontTier, wpTiles) { onDial(contact.phone) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        BigActionButton(
            text = "我没事，返回桌面",
            fontTier = fontTier,
            background = if (wpTiles) ElderWpTiles.back else ElderAccentFill,
            contentColor = if (wpTiles) ElderWpTiles.onTile else ElderOnAccent,
            corner = if (wpTiles) 0.dp else 20.dp,
            onClick = onBack,
        )
    }
}

@Composable
private fun EmergencyNumberCard(
    number: String,
    label: String,
    fontTier: Int,
    wpTiles: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val height = when (fontTier) {
        ElderFontTier.XLARGE -> 142.dp
        ElderFontTier.LARGE -> 132.dp
        else -> 122.dp
    }
    Column(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
            .background(if (wpTiles) ElderWpTiles.danger else ElderCard)
            .clickable(onClickLabel = "拨打${number}${label}", onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = number,
            fontSize = tierSp(34, fontTier),
            fontWeight = FontWeight.Bold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderDanger,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = tierSp(18, fontTier),
            fontWeight = FontWeight.SemiBold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderInk,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "点击拨号",
            fontSize = tierSp(12, fontTier),
            color = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk,
        )
    }
}

@Composable
private fun SosContactRow(contact: FamilyContact, fontTier: Int, wpTiles: Boolean, onClick: () -> Unit) {
    val rowHeight = when (fontTier) {
        ElderFontTier.XLARGE -> 104.dp
        ElderFontTier.LARGE -> 98.dp
        else -> 92.dp
    }
    val avatar = when (fontTier) {
        ElderFontTier.XLARGE -> 66.dp
        ElderFontTier.LARGE -> 62.dp
        else -> 58.dp
    }
    val bg = if (wpTiles) ElderWpTiles.familyColor(contact.name) else ElderCard
    val ink = if (wpTiles) ElderWpTiles.onTile else ElderInk
    val subInk = if (wpTiles) ElderWpTiles.onTileMuted else ElderSubInk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(RoundedCornerShape(if (wpTiles) 0.dp else 22.dp))
            .background(bg)
            .clickable(onClickLabel = "给${contact.name}拨号", onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamilyAvatar(contact = contact, size = avatar, textSize = tierSp(26, fontTier))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name,
                fontSize = tierSp(24, fontTier),
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 1,
            )
            Text(
                text = contact.phone,
                fontSize = tierSp(15, fontTier),
                color = subInk,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "拨号",
            fontSize = tierSp(20, fontTier),
            fontWeight = FontWeight.Bold,
            color = if (wpTiles) ElderWpTiles.onTile else ElderAccent,
        )
    }
}
