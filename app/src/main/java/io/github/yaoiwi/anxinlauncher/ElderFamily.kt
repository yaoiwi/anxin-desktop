package io.github.yaoiwi.anxinlauncher

import androidx.core.graphics.scale

import androidx.core.net.toUri

import androidx.core.content.edit

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 家人联系人：只保存「姓名 + 电话 + 一张本地头像」。
 * 不申请 READ_CONTACTS：子女通过系统通讯录选择器只挑一位联系人，App 只拿到被选中的那一条；
 * 头像在建档时复制成本地 PNG，之后不再依赖通讯录 URI 权限。
 */
data class FamilyContact(
    val id: String,
    val name: String,
    val phone: String,
    val avatarFile: String = "",
    /** 微信里的备注名/昵称（选填；打微信语音视频时优先用它找人，不填则用姓名） */
    val wechatName: String = "",
)

object ElderFamily {
    const val MAX_CONTACTS = 6
    const val DEFAULT_NAME = "家人"

    /**
     * 规范化电话号码（纯函数）：只保留数字，以及位于开头的「+」。
     * 空格、横线、括号等写法差异统一掉，便于去重和直接拼 tel:。
     */
    fun normalizePhone(raw: String): String {
        val out = StringBuilder()
        for (c in raw.trim()) {
            if (c.isDigit()) out.append(c)
            else if (c == '+' && out.isEmpty()) out.append('+')
        }
        return out.toString()
    }

    /** 可用号码：3~20 位数字（含 110 / 120 等短号，也允许 +86 国际格式） */
    fun isValidPhone(raw: String): Boolean {
        val p = normalizePhone(raw)
        return p.count { it.isDigit() } in 3..20
    }

    /** 头像占位文字：取姓名第一个字符；没写名字时显示「家」 */
    fun avatarText(name: String): String =
        name.trim().firstOrNull()?.toString() ?: DEFAULT_NAME.first().toString()

    /**
     * v0.7.7：头像文件名。每次换照片都带新的时间戳（文件名变化 → 界面重新解码刷新图片）；
     * 只保留安全字符，避免联系人 id 里的特殊字符进入文件名。
     */
    fun avatarFileName(contactId: String, stamp: Long): String {
        val safe = contactId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(24).ifEmpty { "family" }
        return "avatar_${safe}_${stamp}.png"
    }

    /** 微信搜索联系人时用的名字：优先微信备注名，空则姓名（纯函数） */
    fun wechatSearchName(c: FamilyContact): String =
        c.wechatName.trim().ifEmpty { c.name.trim() }.ifEmpty { DEFAULT_NAME }

    /**
     * 清洗联系人列表（纯函数）：
     *  - 姓名去空白，空则用「家人」；
     *  - 电话规范化，非法号码丢弃；
     *  - 同号码去重（先出现的保留）；
     *  - 最多 [max] 位。
     */
    fun sanitizeContacts(raw: List<FamilyContact>, max: Int = MAX_CONTACTS): List<FamilyContact> {
        val out = LinkedHashMap<String, FamilyContact>()
        for (c in raw) {
            val phone = normalizePhone(c.phone)
            if (!isValidPhone(phone) || out.containsKey(phone)) continue
            val name = c.name.trim().ifEmpty { DEFAULT_NAME }.take(12)
            val id = c.id.trim().ifEmpty { "phone:$phone" }
            out[phone] = c.copy(id = id, name = name, phone = phone, wechatName = c.wechatName.take(32))
            if (out.size >= max) break
        }
        return out.values.toList()
    }

    /** 追加一位家人（纯函数）：自动去重、校验、封顶，结果可直接落盘 */
    fun addContact(current: List<FamilyContact>, contact: FamilyContact): List<FamilyContact> =
        sanitizeContacts(current + contact)

    /**
     * v0.8.0：调整家人顺序（纯函数）。把 [id] 对应的家人上移（delta=-1）或下移（delta=1），
     * 越界时保持原顺序；未找到 id 也原样返回。家人页、微信选人页、磁贴头像都按这份顺序显示。
     */
    fun moveContact(list: List<FamilyContact>, id: String, delta: Int): List<FamilyContact> {
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return list
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return list
        val out = list.toMutableList()
        val item = out.removeAt(from)
        out.add(to, item)
        return out
    }

    fun toJson(list: List<FamilyContact>): String {
        val arr = JSONArray()
        for (c in sanitizeContacts(list)) {
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("phone", c.phone)
                    .put("avatarFile", c.avatarFile)
                    .put("wechatName", c.wechatName)
            )
        }
        return arr.toString()
    }

    fun fromJson(text: String): List<FamilyContact> {
        if (text.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(text)
            val list = ArrayList<FamilyContact>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    FamilyContact(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        phone = o.optString("phone", ""),
                        avatarFile = o.optString("avatarFile", ""),
                        wechatName = o.optString("wechatName", ""),
                    )
                )
            }
            sanitizeContacts(list)
        } catch (_: Exception) { emptyList() }
    }
}

/** 家人列表本地存储（独立 SharedPreferences，不混进配置导出） */
class ElderFamilyStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_family", Context.MODE_PRIVATE)

    fun load(): List<FamilyContact> = ElderFamily.fromJson(sp.getString("contacts", "").orEmpty())

    /** 保存并返回清洗后的列表，调用方用返回值刷新界面即可 */
    fun save(list: List<FamilyContact>): List<FamilyContact> {
        val clean = ElderFamily.sanitizeContacts(list)
        sp.edit { putString("contacts", ElderFamily.toJson(clean)) }
        return clean
    }
}

/** 头像文件：存放在应用私有目录 files/family_avatars 下，最大 256px，不联网、不外传 */
object FamilyAvatars {
    private const val DIR = "family_avatars"
    private const val MAX_PX = 256

    fun file(context: Context, name: String): File? {
        if (name.isBlank()) return null
        val f = File(File(context.filesDir, DIR), name)
        return f.takeIf { it.isFile && it.length() > 0L }
    }

    /** 把系统选择器返回的头像 URI 复制成本地 PNG；失败返回 null（界面用姓名首字兜底） */
    fun importFromUri(context: Context, contactId: String, uri: Uri): String? {
        return try {
            val cr = context.contentResolver
            // v0.7.7：先只读尺寸再按 inSampleSize 解码，相册里的大照片（几千万像素）不会把内存撑爆
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PX) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val src = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            if (src.width <= 0 || src.height <= 0) { src.recycle(); return null }
            val scaled = scaleDown(src, MAX_PX)
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val name = ElderFamily.avatarFileName(contactId, System.currentTimeMillis())
            File(dir, name).outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (scaled !== src) scaled.recycle()
            src.recycle()
            name
        } catch (_: Throwable) { null }
    }

    private fun scaleDown(src: Bitmap, max: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= max && h <= max) return src
        val ratio = max.toFloat() / maxOf(w, h)
        return src.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    /** v0.8.0：把本地头像读成 base64（写进备份）；文件不存在或过大返回 null */
    fun readBase64(context: Context, name: String): String? {
        val f = file(context, name) ?: return null
        return try {
            if (f.length() <= 0L || f.length() > MAX_B64_BYTES) return null
            Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
        } catch (_: Throwable) { null }
    }

    /**
     * v0.8.0：从备份的 base64 恢复头像，写成新的本地 PNG 并返回文件名；坏数据或过大返回 null。
     * 先按 base64 解码后的字节做尺寸校验（仅允许不超过 512px 的方形/矩形图），避免坏备份撑爆内存。
     */
    fun restoreFromBase64(context: Context, contactId: String, base64: String): String? {
        if (base64.isBlank() || base64.length > MAX_B64_CHARS) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            if (bytes.isEmpty() || bytes.size > MAX_B64_BYTES) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            if (bounds.outWidth > MAX_PX * 2 || bounds.outHeight > MAX_PX * 2) return null
            val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            if (src.width <= 0 || src.height <= 0) { src.recycle(); return null }
            val scaled = scaleDown(src, MAX_PX)
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val name = ElderFamily.avatarFileName(contactId, System.currentTimeMillis())
            File(dir, name).outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (scaled !== src) scaled.recycle()
            src.recycle()
            name
        } catch (_: Throwable) { null }
    }

    fun delete(context: Context, name: String) {
        if (name.isNotBlank()) File(File(context.filesDir, DIR), name).delete()
    }

    /** v0.8.0：单张头像备份体积上限（256px PNG 解码前原始字节 / base64 字符数） */
    const val MAX_B64_BYTES = 700_000
    const val MAX_B64_CHARS = 940_000
}

/**
 * 读取用户在系统通讯录选择器里选中的那一位联系人。
 * 只读返回 URI 指向的单条数据；号码为空或非法时返回 null。
 */
fun readPickedContact(context: Context, uri: Uri): FamilyContact? {
    val cr = context.contentResolver

    // 首选带头像 URI 的投影；个别机型/通讯录实现不支持 photo_uri 时回落到两列
    val withPhoto = try {
        queryContactRow(
            cr, uri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.Contacts.PHOTO_URI,
            ),
        )
    } catch (_: Exception) { null }
    val row = withPhoto ?: try {
        queryContactRow(
            cr, uri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
        )
    } catch (_: Exception) { null } ?: return null

    val name = row.getOrNull(0) ?: ""
    val number = row.getOrNull(1) ?: ""
    val photoUri = row.getOrNull(2)
    val phone = ElderFamily.normalizePhone(number)
    if (!ElderFamily.isValidPhone(phone)) return null
    val id = UUID.randomUUID().toString().replace("-", "").take(12)
    val avatar = photoUri?.takeIf { it.isNotBlank() }?.let {
        FamilyAvatars.importFromUri(context, id, it.toUri())
    }.orEmpty()
    val label = name.trim().ifEmpty { phone }
    return FamilyContact(id = id, name = label, phone = phone, avatarFile = avatar)
}

/**
 * 只读选择器返回的那一条「姓名 + 号码」（不导入头像文件，适合临时选人拨号/生成拨号卡）。
 * 不申请 READ_CONTACTS，不遍历通讯录。
 */
fun readPickedPhoneNumber(context: Context, uri: Uri): Pair<String, String>? {
    val row = try {
        queryContactRow(
            context.contentResolver,
            uri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
        )
    } catch (_: Exception) { null } ?: return null
    val phone = ElderFamily.normalizePhone(row.getOrNull(1) ?: "")
    if (!ElderFamily.isValidPhone(phone)) return null
    val name = row.getOrNull(0)?.trim()?.take(12)?.ifEmpty { phone } ?: phone
    return name to phone
}

/** 读取选择器返回的单行联系人数据，并确保 Cursor 一定关闭；列不存在时由调用方回落 */
private fun queryContactRow(cr: ContentResolver, uri: Uri, projection: Array<String>): Array<String?>? {
    var cursor: Cursor? = null
    return try {
        cursor = cr.query(uri, projection, null, null, null)
        val c = cursor
        if (c != null && c.moveToFirst()) {
            Array(projection.size) { i -> if (c.isNull(i)) null else c.getString(i) }
        } else null
    } finally {
        cursor?.close()
    }
}
