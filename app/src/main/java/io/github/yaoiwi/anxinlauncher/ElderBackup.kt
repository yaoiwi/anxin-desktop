package io.github.yaoiwi.anxinlauncher

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 长辈桌面配置备份（v0.4.0）：把磁贴顺序/名称、紧急信息卡、家人列表和界面偏好
 * 打包成一个 JSON 文件，走系统 SAF 选择器导出/导入（免存储权限）。
 *
 * 安全边界：
 *  - PIN 及其哈希【不进备份】——防止备份文件泄露 PIN，也避免误导入把新手机锁死；
 *    导入只恢复桌面/界面/家人，本机 PIN 保持不变。
 *  - v0.8.0 起家人头像也随备份走（avatars: 联系人 id -> base64 小图），换机恢复后头像直接还原；
 *    导入时校验大小与图片头，坏图自动跳过回落姓名首字。
 * 全部纯函数，便于 JVM 单测。
 */
object ElderBackup {
    const val BACKUP_TYPE = "anxin-elder-backup"
    /** v9（0.15.0）新增天气开关与所选城市（不含缓存与 PIN）；旧备份缺字段回落默认值 */
    const val BACKUP_VERSION = 9
    /** 单张头像 base64 上限（与 FamilyAvatars.MAX_B64_CHARS 对齐，纯逻辑层防坏备份） */
    const val MAX_AVATAR_B64_CHARS = 940_000

    /** 随备份一起恢复的界面偏好（不含 PIN） */
    data class PrefsSnapshot(
        val fontTier: Int = 0,
        /** v0.11.0：深色模式 system / light / dark；旧备份没有此字段时按 darkMode 布尔转换 */
        val darkModeMode: String = ElderGuard.DARK_MODE_SYSTEM,
        val directDial: Boolean = false,
        val wxAutoAnswer: Boolean = false,
        /** v0.4.3：磁贴主题 0 简约卡片 / 1 Windows 磁贴 / 2 大字单列；旧备份缺字段回落 Windows 磁贴 */
        val homeStyle: Int = ElderGuard.DEFAULT_HOME_STYLE,
        /** v0.5.0：SOS 自动短信开关（权限需在新设备上重新授予） */
        val sosAutoSms: Boolean = false,
        /** v0.15.3：指定 SOS 紧急短信接收人 id 列表（逗号分隔，最多 3 位；旧备份缺省空串沿用默认） */
        val sosRecipientIds: String = "",
        /** v0.12.0：提醒语音播报 / 夜间勿扰 / 挂断电话自动回桌面 */
        val speakReminders: Boolean = true,
        val quietHours: Boolean = true,
        val returnHomeAfterCall: Boolean = true,
        /** v0.13.0：锁定桌面布局（防老人误改卡片）；旧备份缺字段回落关闭 */
        val lockHomeLayout: Boolean = false,
        /** v0.14.0：磁贴大小模式（0 统一大磁贴 / 1 大小混排）、动态轮播、单卡尺寸覆盖 */
        val tileSizeMode: Int = 0,
        val liveTileRotate: Boolean = false,
        val tileSpanOverrides: Map<String, Int> = emptyMap(),
        /** v0.15.0：天气开关与固定城市（坐标为该城市中心点，非实时 GPS） */
        val weatherEnabled: Boolean = false,
        val weatherCityCode: Int = 0,
        val weatherCityName: String = "",
        val weatherCityLat: Double = 0.0,
        val weatherCityLon: Double = 0.0,
    )

    data class BackupData(
        val tiles: List<String>,
        val labels: Map<String, String>,
        val infoCard: ElderInfoCard,
        val family: List<FamilyContact>,
        val prefs: PrefsSnapshot,
        val meds: List<ElderMed> = emptyList(),
        /** v0.5.0：通用提醒（复诊/缴费/生日） */
        val reminders: List<ElderReminder> = emptyList(),
        /** v0.5.0：磁贴自定义配色（key -> 0..7） */
        val tileColors: Map<String, Int> = emptyMap(),
        /** v0.8.0：家人头像 base64（联系人 id -> PNG 小图），只保留在 family 里存在的 id */
        val avatars: Map<String, String> = emptyMap(),
    )

    /** 构建备份 JSON（exportedAt 传"yyyy-MM-dd HH:mm"即可，仅用于人看） */
    fun build(data: BackupData, exportedAt: String): JSONObject {
        val labelsObj = JSONObject()
        data.labels.forEach { (k, v) -> labelsObj.put(k, v) }
        val colorsObj = JSONObject()
        data.tileColors.forEach { (k, v) -> colorsObj.put(k, v) }
        return JSONObject()
            .put("type", BACKUP_TYPE)
            .put("version", BACKUP_VERSION)
            .put("exportedAt", exportedAt)
            .put(
                "prefs",
                JSONObject()
                    .put("fontTier", data.prefs.fontTier)
                    // 旧版 App 只认 darkMode 布尔：明确深色时为 true，其余 false；新版读 darkModeMode
                    .put(
                        "darkMode",
                        ElderGuard.normalizeDarkMode(data.prefs.darkModeMode) == ElderGuard.DARK_MODE_DARK,
                    )
                    .put("darkModeMode", ElderGuard.normalizeDarkMode(data.prefs.darkModeMode))
                    .put("directDial", data.prefs.directDial)
                    .put("wxAutoAnswer", data.prefs.wxAutoAnswer)
                    .put("homeStyle", data.prefs.homeStyle)
                    .put("sosAutoSms", data.prefs.sosAutoSms)
                    .put("sosRecipientIds", data.prefs.sosRecipientIds)
                    .put("speakReminders", data.prefs.speakReminders)
                    .put("quietHours", data.prefs.quietHours)
                    .put("returnHomeAfterCall", data.prefs.returnHomeAfterCall)
                    .put("lockHomeLayout", data.prefs.lockHomeLayout)
                    .put("tileSizeMode", ElderStartScreenLogic.normalizeSizeMode(data.prefs.tileSizeMode))
                    .put("liveTileRotate", data.prefs.liveTileRotate)
                    .put("tileSpanOverrides", JSONObject(ElderStartScreenLogic.formatSpans(data.prefs.tileSpanOverrides)))
                    .put("weatherEnabled", data.prefs.weatherEnabled)
                    .put("weatherCityCode", data.prefs.weatherCityCode)
                    .put("weatherCityName", data.prefs.weatherCityName)
                    .put("weatherCityLat", data.prefs.weatherCityLat)
                    .put("weatherCityLon", data.prefs.weatherCityLon),
            )
            .put("tiles", JSONArray(sanitizeTiles(data.tiles)))
            .put("tileLabels", labelsObj)
            .put("tileColors", colorsObj)
            .put("infoCard", ElderInfoCards.toJson(data.infoCard))
            .put("family", JSONArray(ElderFamily.toJson(data.family)))
            .put("meds", JSONArray(ElderMeds.toJson(data.meds)))
            .put("reminders", JSONArray(ElderReminders.toJson(data.reminders)))
            .put("avatars", avatarsObj(data.family, data.avatars))
    }

    /** v0.8.0：只写入有头像且 id 属于当前家人的项，并忽略空值 / 超长值，避免坏数据进备份 */
    private fun avatarsObj(family: List<FamilyContact>, avatars: Map<String, String>): JSONObject {
        val ids = ElderFamily.sanitizeContacts(family).map { it.id }.toSet()
        val out = JSONObject()
        for ((id, b64) in avatars) {
            if (id !in ids) continue
            val v = b64.trim()
            if (v.isEmpty() || v.length > MAX_AVATAR_B64_CHARS) continue
            out.put(id, v)
        }
        return out
    }

    /** 解析备份文本；类型不符或 JSON 损坏返回 null（调用方提示"不是有效的备份文件"） */
    fun parse(text: String): BackupData? {
        return try {
            val o = JSONObject(text)
            if (o.optString("type") != BACKUP_TYPE) return null
            val prefsObj = o.optJSONObject("prefs") ?: JSONObject()
            // v0.11.0：优先读三态字段；旧备份只有 darkMode 布尔，true→深色、false→浅色
            val darkModeMode = if (prefsObj.has("darkModeMode")) {
                ElderGuard.normalizeDarkMode(prefsObj.optString("darkModeMode", ""))
            } else if (prefsObj.has("darkMode")) {
                if (prefsObj.optBoolean("darkMode", false)) ElderGuard.DARK_MODE_DARK else ElderGuard.DARK_MODE_LIGHT
            } else ElderGuard.DARK_MODE_SYSTEM
            val prefs = PrefsSnapshot(
                fontTier = prefsObj.optInt("fontTier", 0).coerceIn(0, 2),
                darkModeMode = darkModeMode,
                directDial = prefsObj.optBoolean("directDial", false),
                wxAutoAnswer = prefsObj.optBoolean("wxAutoAnswer", false),
                homeStyle = prefsObj.optInt("homeStyle", ElderGuard.DEFAULT_HOME_STYLE).coerceIn(0, 2),
                sosAutoSms = prefsObj.optBoolean("sosAutoSms", false),
                sosRecipientIds = prefsObj.optString("sosRecipientIds", ""),
                speakReminders = prefsObj.optBoolean("speakReminders", true),
                quietHours = prefsObj.optBoolean("quietHours", true),
                returnHomeAfterCall = prefsObj.optBoolean("returnHomeAfterCall", true),
                lockHomeLayout = prefsObj.optBoolean("lockHomeLayout", false),
                tileSizeMode = ElderStartScreenLogic.normalizeSizeMode(prefsObj.optInt("tileSizeMode", 0)),
                liveTileRotate = prefsObj.optBoolean("liveTileRotate", false),
                tileSpanOverrides = ElderStartScreenLogic.parseSpans(
                    prefsObj.optJSONObject("tileSpanOverrides")?.toString()
                ),
                weatherEnabled = prefsObj.optBoolean("weatherEnabled", false),
                weatherCityCode = prefsObj.optInt("weatherCityCode", 0),
                weatherCityName = prefsObj.optString("weatherCityName", ""),
                weatherCityLat = prefsObj.optDouble("weatherCityLat", 0.0),
                weatherCityLon = prefsObj.optDouble("weatherCityLon", 0.0),
            )
            val tiles = sanitizeTiles(
                (0 until o.optJSONArray("tiles")?.length().let { len -> len ?: 0 })
                    .mapNotNull { i -> o.optJSONArray("tiles")?.optString(i) }
            )
            val labels = mutableMapOf<String, String>()
            o.optJSONObject("tileLabels")?.let { obj ->
                obj.keys().forEach { k ->
                    val v = ElderGuard.sanitizeTileLabel(obj.optString(k, ""))
                    if (k.isNotBlank() && v.isNotEmpty()) labels[k] = v
                }
            }
            val family = ElderFamily.fromJson(o.optJSONArray("family")?.toString().orEmpty())
            val meds = ElderMeds.fromJson(o.optJSONArray("meds")?.toString().orEmpty())
            val reminders = ElderReminders.fromJson(o.optJSONArray("reminders")?.toString().orEmpty())
            val tileColors = mutableMapOf<String, Int>()
            o.optJSONObject("tileColors")?.let { obj ->
                obj.keys().forEach { k ->
                    val v = obj.optInt(k, -1)
                    if (k in tiles && v in 0..7) tileColors[k] = v
                }
            }
            // v0.8.0：只接收属于当前家人的头像；非 base64 形状或过大的一律丢弃（界面层还会再校验图片）
            val ids = family.map { it.id }.toSet()
            val avatars = mutableMapOf<String, String>()
            o.optJSONObject("avatars")?.let { obj ->
                obj.keys().forEach { k ->
                    val v = obj.optString(k, "").trim()
                    if (k in ids && v.isNotEmpty() && v.length <= MAX_AVATAR_B64_CHARS &&
                        v.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' }
                    ) {
                        avatars[k] = v
                    }
                }
            }
            BackupData(
                tiles = tiles,
                labels = labels.filterKeys { it in tiles },
                infoCard = ElderInfoCards.fromJson(o.optJSONObject("infoCard")),
                family = family,
                prefs = prefs,
                meds = meds,
                reminders = reminders,
                tileColors = tileColors,
                avatars = avatars,
            )
        } catch (_: Throwable) { null }
    }

    /** 磁贴 key 清洗：去空白、去重、不设数量上限；空列表回落默认（避免导入坏文件桌面空白） */
    fun sanitizeTiles(tiles: List<String>): List<String> =
        tiles.map { it.trim() }.filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { ElderGuard.DEFAULT_TILES }

    // ===== v0.13.0：备份可选口令加密（PBKDF2-HMAC-SHA256 + AES-256-GCM） =====
    //
    // 备份里有住址、病史、用药、家人头像，明文 JSON 经微信传给子女时等于裸奔。
    // 导出时可选择 4~6 位数字口令加密：文件仍是一个 JSON 信封（type=anxin-elder-backup-encrypted），
    // 导入时自动识别信封并弹出输入口令；不设口令的旧格式完全兼容、不受影响。
    // 口令只用于本次加解密，不保存；忘记口令无法恢复（信封里没有任何可逆提示）。

    const val ENCRYPTED_TYPE = "anxin-elder-backup-encrypted"
    const val ENCRYPTED_VERSION = 1
    const val PASSWORD_MIN_LEN = 4
    const val PASSWORD_MAX_LEN = 6
    const val CRYPTO_ITERATIONS = 100_000
    private const val CRYPTO_KDF = "pbkdf2-sha256"
    private const val CRYPTO_CIPHER = "aes-256-gcm"
    private const val MIN_CRYPTO_ITERATIONS = 10_000
    private const val MAX_CRYPTO_ITERATIONS = 600_000
    private const val MAX_PASSWORD_CHARS = 64

    /** 导出时的口令格式：4~6 位纯数字（与子女 PIN 一致的输入习惯） */
    fun isValidPassword(password: String): Boolean =
        password.length in PASSWORD_MIN_LEN..PASSWORD_MAX_LEN && password.all { it.isDigit() }

    /** 是否为口令加密的备份信封（只看外层 type；损坏的 JSON 视为不是） */
    fun isEncrypted(text: String): Boolean = try {
        JSONObject(text).optString("type") == ENCRYPTED_TYPE
    } catch (_: Throwable) {
        false
    }

    /**
     * 用口令加密明文备份 JSON，返回信封 JSON 字符串；口令不合法或加密失败返回 null。
     * 每次随机生成 16 字节盐与 12 字节 IV，同样的数据加密两次结果也不同。
     */
    fun encrypt(plainJson: String, password: String): String? {
        if (!isValidPassword(password)) return null
        return try {
            val rng = SecureRandom()
            val salt = ByteArray(16).also { rng.nextBytes(it) }
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val key = deriveBackupKey(password, salt, CRYPTO_ITERATIONS)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            val sealed = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
            val b64 = Base64.getEncoder()
            JSONObject()
                .put("type", ENCRYPTED_TYPE)
                .put("version", ENCRYPTED_VERSION)
                .put("kdf", CRYPTO_KDF)
                .put("iterations", CRYPTO_ITERATIONS)
                .put("cipher", CRYPTO_CIPHER)
                .put("salt", b64.encodeToString(salt))
                .put("iv", b64.encodeToString(iv))
                .put("data", b64.encodeToString(sealed))
                .toString()
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 解开口令信封，返回内层明文 JSON；口令错误、信封损坏或被篡改一律返回 null（AES-GCM 自带完整性校验）。
     * 信封里的 KDF / 迭代次数会做白名单与范围校验，避免恶意文件把迭代次数设得极大拖死手机。
     */
    fun decrypt(envelopeText: String, password: String): String? {
        if (password.isEmpty() || password.length > MAX_PASSWORD_CHARS) return null
        return try {
            val o = JSONObject(envelopeText)
            if (o.optString("type") != ENCRYPTED_TYPE) return null
            if (o.optInt("version", -1) != ENCRYPTED_VERSION) return null
            if (o.optString("kdf") != CRYPTO_KDF || o.optString("cipher") != CRYPTO_CIPHER) return null
            val iterations = o.optInt("iterations", -1)
            if (iterations !in MIN_CRYPTO_ITERATIONS..MAX_CRYPTO_ITERATIONS) return null
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(o.optString("salt", ""))
            val iv = decoder.decode(o.optString("iv", ""))
            val sealed = decoder.decode(o.optString("data", ""))
            if (salt.size < 8 || iv.size != 12 || sealed.isEmpty()) return null
            val key = deriveBackupKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            String(cipher.doFinal(sealed), Charsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }

    /** 一步完成「口令解密 + 解析备份」；口令不对或内容不是安心桌面备份返回 null */
    fun parseEncrypted(envelopeText: String, password: String): BackupData? {
        val plain = decrypt(envelopeText, password) ?: return null
        return parse(plain)
    }

    private fun deriveBackupKey(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
