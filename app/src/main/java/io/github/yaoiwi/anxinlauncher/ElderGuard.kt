package io.github.yaoiwi.anxinlauncher

import androidx.core.content.edit

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 长辈桌面与子女 PIN 保护的纯逻辑 + 本地偏好存储。
 * 设计约束：
 *  - 零 root / 零 Xposed / 零网络依赖，没 root 的手机上桌面照常完整可用；
 *  - PIN 哈希单独存 SharedPreferences（不进 Config JSON，避免导出配置/发给 hook 进程时泄露）；
 *  - 不锁死用户：只保护「进入安心桌面子女设置」，不拦截家人页、求助页和紧急拨号；退出出口在子女设置与系统默认桌面设置里。
 */
object ElderGuard {
    /** v0.10.0：从长辈桌面「首次提醒」直达子女设置某个面板的 Intent extra 与取值 */
    const val EXTRA_SETTINGS_PANEL = "open_panel"
    const val PANEL_PERMISSIONS = "permissions"
    const val PANEL_KEEPALIVE = "keepalive"

    /** 默认桌面主题：1 = Windows 磁贴（0 简约卡片 / 2 大字单列），全新安装与旧备份缺省均用此值 */
    const val DEFAULT_HOME_STYLE = 1

    // 内置动作磁贴的 key（用 @ 前缀与普通包名区分）
    const val ACTION_DIAL = "@action/dial"
    const val ACTION_SMS = "@action/sms"
    const val ACTION_CAMERA = "@action/camera"
    const val ACTION_FAMILY = "@action/family"
    /** v0.3.0：打开系统通讯录选人后拨号（不读整本通讯录），以及微信语音/视频入口 */
    const val ACTION_CONTACT_PICK = "@action/contact_pick"
    /** v0.7.9：通用「微信通话」入口：点开选人页；v0.10.1 起默认打视频（视频按钮在左），可切打语音 */
    const val ACTION_WX_CALL = "@action/wx_call"
    /** 旧版「微信语音 / 微信视频」通用键：只用于升级迁移，不再出现在可添加列表 */
    const val ACTION_WX_VOICE = "@action/wx_voice"
    const val ACTION_WX_VIDEO = "@action/wx_video"
    /** v0.4.0：紧急信息卡（大字住址/病史 + 一键导航回家）与手电筒 */
    const val ACTION_INFO = "@action/info"
    const val ACTION_TORCH = "@action/torch"
    /** v0.4.1：夜灯——全屏柔光，晚上起夜照明，不刺眼 */
    const val ACTION_NIGHT = "@action/night"
    /** v0.12.0：屏幕亮度快捷调档（25% / 50% / 75% / 100% 循环，需「修改系统设置」权限） */
    const val ACTION_BRIGHTNESS = "@action/brightness"
    /** v0.5.0：未接来电提醒、大字拨号盘（v0.7.0 起移除语音交互） */
    const val ACTION_MISSED = "@action/missed_calls"
    const val ACTION_DIALPAD = "@action/dialpad"
    /** v0.5.0：微信 / 支付宝 收款码与扫一扫（四个独立动作） */
    const val ACTION_WX_RECEIVE_QR = "@action/wx_receive_qr"
    const val ACTION_WX_SCAN = "@action/wx_scan"
    const val ACTION_ALIPAY_RECEIVE_QR = "@action/alipay_receive_qr"
    const val ACTION_ALIPAY_SCAN = "@action/alipay_scan"
    /** v0.15.33：微信 / 支付宝 付款码（向商家出示），用启动参数 / scheme 直达 */
    const val ACTION_WX_PAY = "@action/wx_pay"
    const val ACTION_ALIPAY_PAY = "@action/alipay_pay"
    /** v0.14.0：「今日提醒」动态磁贴——上半区轮播下次吃药/日程，底部名称常驻 */
    const val ACTION_TODAY = "@action/today_remind"

    /** 绑定到具体人的卡片 key 前缀（参数化内置动作，键里只存号码或家人 id，姓名放标签覆盖表） */
    private const val PREFIX_CALL_PERSON = "@action/call_person/"
    private const val PREFIX_WX_VOICE_PERSON = "@action/wx_voice_person/"
    private const val PREFIX_WX_VIDEO_PERSON = "@action/wx_video_person/"

    /**
     * 预置磁贴顺序（位置固定，不随使用情况重排——老人靠肌肉记忆找位置）。
     * v0.15.29 按用户真机确认重设为 6 项：微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫；
     * 其余内置动作与普通应用一律不再默认放首页，仍可在「管理桌面磁贴」里手动添加。
     * 已有配置的磁贴列表不会被改动（不挪老人已记住的位置）。
     */
    val DEFAULT_TILES: List<String> = listOf(
        ACTION_WX_CALL,
        "com.ss.android.ugc.aweme",
        ACTION_FAMILY,
        ACTION_DIAL,
        ACTION_WX_SCAN,
        ACTION_ALIPAY_SCAN,
    )

    fun isActionKey(key: String): Boolean = key.startsWith("@action/")

    /** 磁贴显示名：内置动作给生活化中文名，普通应用交给 labelResolver 查系统名 */
    fun tileLabel(key: String, labelResolver: (String) -> String): String = when (key) {
        ACTION_DIAL -> "打电话"
        ACTION_SMS -> "发短信"
        ACTION_CAMERA -> "拍照"
        ACTION_FAMILY -> "家人"
        ACTION_CONTACT_PICK -> "找联系人"
        ACTION_WX_CALL, ACTION_WX_VOICE, ACTION_WX_VIDEO -> "微信通话"
        ACTION_INFO -> "信息卡"
        ACTION_TORCH -> "手电筒"
        ACTION_NIGHT -> "夜灯"
        ACTION_BRIGHTNESS -> "屏幕亮度"
        ACTION_MISSED -> "未接来电"
        ACTION_DIALPAD -> "大字拨号"
        ACTION_WX_RECEIVE_QR -> "微信收款码"
        ACTION_WX_SCAN -> "微信扫一扫"
        ACTION_ALIPAY_RECEIVE_QR -> "支付宝收款码"
        ACTION_ALIPAY_SCAN -> "支付宝扫一扫"
        ACTION_WX_PAY -> "微信付款码"
        ACTION_ALIPAY_PAY -> "支付宝付款码"
        ACTION_TODAY -> "今日提醒"
        else -> callPersonPhone(key)
            ?: wxPersonTarget(key)?.let { if (it.first) "微信语音" else "微信视频" }
            ?: labelResolver(key).ifBlank { key }
    }

    /** 内置动作圆角徽标里的单字（与文字标签同时出现，不靠颜色单独传意） */
    fun tileBadge(key: String): String = when (key) {
        ACTION_DIAL -> "话"
        ACTION_SMS -> "信"
        ACTION_CAMERA -> "拍"
        ACTION_FAMILY -> "家"
        ACTION_CONTACT_PICK -> "联"
        ACTION_WX_CALL, ACTION_WX_VOICE, ACTION_WX_VIDEO -> "通"
        ACTION_INFO -> "急"
        ACTION_TORCH -> "灯"
        ACTION_NIGHT -> "夜"
        ACTION_BRIGHTNESS -> "亮"
        ACTION_MISSED -> "未"
        ACTION_DIALPAD -> "号"
        ACTION_WX_RECEIVE_QR -> "收"
        ACTION_WX_SCAN -> "扫"
        ACTION_ALIPAY_RECEIVE_QR -> "收"
        ACTION_ALIPAY_SCAN -> "扫"
        ACTION_WX_PAY -> "付"
        ACTION_ALIPAY_PAY -> "付"
        ACTION_TODAY -> "醒"
        else -> when {
            callPersonPhone(key) != null -> "拨"
            wxPersonTarget(key) != null -> if (wxPersonTarget(key)?.first == true) "语" else "视"
            else -> "·"
        }
    }

    /** 可在「添加磁贴」里直接挑选的内置动作（参数化的指定人卡片通过选择联系人/家人单独生成） */
    val ACTION_KEYS: List<String> = listOf(
        ACTION_DIAL,
        ACTION_CONTACT_PICK,
        ACTION_WX_CALL,
        ACTION_INFO,
        ACTION_TORCH,
        ACTION_NIGHT,
        ACTION_BRIGHTNESS,
        ACTION_SMS,
        ACTION_CAMERA,
        ACTION_FAMILY,
        ACTION_MISSED,
        ACTION_DIALPAD,
        ACTION_WX_RECEIVE_QR,
        ACTION_WX_SCAN,
        ACTION_ALIPAY_RECEIVE_QR,
        ACTION_ALIPAY_SCAN,
        ACTION_WX_PAY,
        ACTION_ALIPAY_PAY,
        ACTION_TODAY,
    )

    /** v0.5.0：哪些动作属于微信/支付宝收款码、付款码与扫一扫 */
    fun isQrAction(key: String): Boolean = key in setOf(
        ACTION_WX_RECEIVE_QR, ACTION_WX_SCAN, ACTION_ALIPAY_RECEIVE_QR, ACTION_ALIPAY_SCAN,
        ACTION_WX_PAY, ACTION_ALIPAY_PAY,
    )

    // —— v0.3.0 参数化卡片与排序/改名纯函数 ——

    /** 指定电话号码的快捷拨号卡 key；号码非法时返回 null */
    fun callPersonKey(phone: String): String? {
        val p = ElderFamily.normalizePhone(phone)
        return if (ElderFamily.isValidPhone(p)) PREFIX_CALL_PERSON + p else null
    }

    fun callPersonPhone(key: String): String? {
        if (!key.startsWith(PREFIX_CALL_PERSON)) return null
        val p = key.removePrefix(PREFIX_CALL_PERSON)
        return if (ElderFamily.isValidPhone(p)) p else null
    }

    /** 绑定某位家人的微信语音（voice=true）或视频（voice=false）卡片 key */
    fun wxPersonKey(voice: Boolean, contactId: String): String? {
        val id = contactId.trim()
        if (id.isEmpty()) return null
        return (if (voice) PREFIX_WX_VOICE_PERSON else PREFIX_WX_VIDEO_PERSON) + id
    }

    /** 解析个人微信卡：返回 (是否语音, 家人 contactId)；非个人微信卡返回 null */
    fun wxPersonTarget(key: String): Pair<Boolean, String>? = when {
        key.startsWith(PREFIX_WX_VOICE_PERSON) ->
            key.removePrefix(PREFIX_WX_VOICE_PERSON).trim().takeIf { it.isNotEmpty() }?.let { true to it }
        key.startsWith(PREFIX_WX_VIDEO_PERSON) ->
            key.removePrefix(PREFIX_WX_VIDEO_PERSON).trim().takeIf { it.isNotEmpty() }?.let { false to it }
        else -> null
    }

    fun isParameterizedAction(key: String): Boolean =
        callPersonPhone(key) != null || wxPersonTarget(key) != null

    fun isWeChatKey(key: String): Boolean =
        key == ACTION_WX_CALL || key == ACTION_WX_VOICE || key == ACTION_WX_VIDEO || wxPersonTarget(key) != null

    /** 旧版通用微信磁贴键（升级时自动并入 ACTION_WX_CALL） */
    fun isLegacyWxTile(key: String): Boolean = key == ACTION_WX_VOICE || key == ACTION_WX_VIDEO

    /**
     * v0.7.9 升级迁移：把旧版「微信语音」「微信视频」两个通用磁贴合并成一张「微信通话」。
     * 纯函数：保持首次出现的位置，合并后去重，其他卡片原样保留。
     */
    fun migrateLegacyWxTiles(tiles: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in tiles) {
            val k = raw.trim()
            if (k.isEmpty()) continue
            out.add(if (isLegacyWxTile(k)) ACTION_WX_CALL else k)
        }
        return out.toList()
    }

    /** 卡片标签最多 12 个字，避免在 2 列大磁贴里挤爆 */
    fun sanitizeTileLabel(raw: String): String = raw.trim().take(12)

    /** 自定义名称优先，空则回落默认名 */
    fun effectiveTileLabel(key: String, customLabels: Map<String, String>, defaultLabel: (String) -> String): String =
        customLabels[key]?.trim()?.takeIf { it.isNotEmpty() } ?: defaultLabel(key)

    /** 保存/清除某个 key 的自定义名称（纯函数）；传空字符串表示恢复默认名称 */
    fun updateTileLabel(labels: Map<String, String>, key: String, rawLabel: String): Map<String, String> {
        val clean = sanitizeTileLabel(rawLabel)
        val next = labels.toMutableMap()
        if (clean.isEmpty()) next.remove(key) else next[key] = clean
        return next
    }

    /** 前移（delta=-1）或后移（delta=+1），越界钳制；找不到 key 原样返回（纯函数） */
    fun moveTile(tiles: List<String>, key: String, delta: Int): List<String> {
        val idx = tiles.indexOf(key)
        if (idx < 0) return tiles
        val target = (idx + delta).coerceIn(0, tiles.size - 1)
        if (target == idx) return tiles
        val m = tiles.toMutableList()
        val item = m.removeAt(idx)
        m.add(target, item)
        return m
    }

    fun removeTile(tiles: List<String>, key: String): List<String> = tiles.filterNot { it == key }

    /**
     * 原位替换某张卡片指向的 key（改名/换应用/绑定家人时用，位置不动）：
     * 若新 key 已存在于其他卡片，为避免重复 key 冲突，只移除被替换的旧卡片。
     */
    fun replaceTile(tiles: List<String>, oldKey: String, newKey: String): List<String> {
        val k = newKey.trim()
        val idx = tiles.indexOf(oldKey)
        if (k.isEmpty() || idx < 0) return tiles
        if (tiles.filterNot { it == oldKey }.contains(k)) return tiles.filterNot { it == oldKey }
        return tiles.map { if (it == oldKey) k else it }
    }

    /**
     * 过滤并规范化磁贴列表（纯函数便于单测）：
     *  - 去空白、去重、保持首次出现的顺序（位置固定）；
     *  - 内置动作仅保留系统里确实能打开的（availableActions）；
     *  - 普通包名仅保留已安装（installedPkgs）且非内置动作标识；
     *  - v0.5.2 起默认不设数量上限，桌面网格可上下滚动；[max] 仅用于显式截断的场景。
     */
    fun normalizeTiles(
        raw: List<String>,
        installedPkgs: Set<String>,
        availableActions: Set<String>,
        max: Int = Int.MAX_VALUE,
    ): List<String> {
        val out = LinkedHashSet<String>()
        for (item in raw) {
            val trimmed = item.trim()
            if (trimmed.isEmpty()) continue
            val k = if (isLegacyWxTile(trimmed)) ACTION_WX_CALL else trimmed
            if (out.contains(k)) continue
            val ok = if (isActionKey(k)) (k in availableActions || isParameterizedAction(k)) else k in installedPkgs
            if (ok) {
                out.add(k)
                if (out.size >= max) break
            }
        }
        return out.toList()
    }

    // —— PIN 纯函数（JVM 单测可直接跑）——

    const val PIN_MIN_LEN = 4
    const val PIN_MAX_LEN = 8
    const val PIN_HINT_MAX = 20
    const val PIN_MAX_FAILURES = 5
    const val PIN_LOCKOUT_MS = 60_000L
    /** 验证通过后 5 分钟内重进子女设置免重复输 PIN（子女连续调几项设置不用反复输） */
    const val SESSION_UNLOCK_MS = 5 * 60_000L

    /** v0.2.0 起新 PIN 用 PBKDF2-HMAC-SHA256 存；老哈希（单次加盐 SHA-256）仍可校验，验证通过后自动升级 */
    const val PIN_ALGO_PBKDF2 = "pbkdf2-sha256"
    const val PIN_ALGO_LEGACY = "sha256"
    const val PIN_PBKDF2_ITERATIONS = 100_000

    fun isValidPin(pin: String): Boolean =
        pin.length in PIN_MIN_LEN..PIN_MAX_LEN && pin.all { it in '0'..'9' }

    fun hashPin(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest((saltHex + ":" + pin).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean =
        expectedHash.isNotEmpty() && hashPin(pin, saltHex) == expectedHash

    /**
     * PBKDF2-HMAC-SHA256（纯 JVM 可测，Android API 26+ 自带）。
     * 4~8 位纯数字 PIN 熵很低，单次 SHA-256 在本地被拖库后几乎瞬间可爆破；
     * 加盐慢哈希把每次尝试成本抬高约 5 个数量级（100,000 轮）。
     */
    fun hashPinPbkdf2(pin: String, saltHex: String, iterations: Int = PIN_PBKDF2_ITERATIONS): String {
        val spec = PBEKeySpec(pin.toCharArray(), saltHex.toByteArray(Charsets.UTF_8), iterations, 256)
        return try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            key.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPinPbkdf2(
        pin: String,
        saltHex: String,
        expectedHash: String,
        iterations: Int = PIN_PBKDF2_ITERATIONS,
    ): Boolean {
        if (expectedHash.isEmpty()) return false
        val actual = hashPinPbkdf2(pin, saltHex, iterations)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }

    fun randomSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    data class PinFailState(val failCount: Int, val lockUntilMs: Long)

    /** 登记一次 PIN 输错（纯函数）：累计到上限触发锁定期，返回新状态 */
    fun nextFailState(prev: PinFailState, nowMs: Long, maxFailures: Int = PIN_MAX_FAILURES): PinFailState {
        // 已处于锁定中：不叠加顺延，避免越错锁越久把子女也锁住
        if (lockoutRemainingMs(prev, nowMs) > 0L) return prev
        val nextCount = prev.failCount + 1
        return if (nextCount >= maxFailures) PinFailState(0, nowMs + PIN_LOCKOUT_MS)
        else PinFailState(nextCount, 0L)
    }

    fun lockoutRemainingMs(state: PinFailState, nowMs: Long): Long =
        (state.lockUntilMs - nowMs).coerceAtLeast(0L)

    /**
     * 进入 MainActivity（子女设置）是否需要先过 PIN（纯函数）：
     * 必须同时满足「开关开启 + 已设 PIN + 当前不在免密会话内」。
     */
    fun needsPinGate(pinEnabled: Boolean, hasPin: Boolean, sessionUnlockedUntilMs: Long, nowMs: Long): Boolean =
        pinEnabled && hasPin && nowMs >= sessionUnlockedUntilMs

    /**
     * 从系统 HOME Activity 候选里挑一个「原桌面」（纯函数便于单测）：
     * [candidates] 为 (包名, Activity 类名) 列表；排除自己，保持系统返回顺序取第一个。
     */
    fun pickFallbackLauncher(
        candidates: List<Pair<String, String>>, selfPkg: String
    ): Pair<String, String>? =
        candidates.firstOrNull { it.first.isNotBlank() && it.first != selfPkg && it.second.isNotBlank() }

    // —— v0.11.0：深色模式三态（跟随系统 / 浅色 / 深色）——

    const val DARK_MODE_SYSTEM = "system"
    const val DARK_MODE_LIGHT = "light"
    const val DARK_MODE_DARK = "dark"

    /** 规范化深色模式值：空值或未知值一律回落「跟随系统」（纯函数） */
    fun normalizeDarkMode(raw: String?): String = when (raw?.trim()?.lowercase()) {
        DARK_MODE_LIGHT -> DARK_MODE_LIGHT
        DARK_MODE_DARK -> DARK_MODE_DARK
        else -> DARK_MODE_SYSTEM
    }

    /** 按设置与系统当前深浅色解析最终是否使用深色主题（纯函数） */
    fun isDarkTheme(mode: String?, systemDark: Boolean): Boolean = when (normalizeDarkMode(mode)) {
        DARK_MODE_DARK -> true
        DARK_MODE_LIGHT -> false
        else -> systemDark
    }

    /** 深色模式选项名：跟随系统 / 浅色 / 深色 */
    fun darkModeLabel(mode: String?): String = when (normalizeDarkMode(mode)) {
        DARK_MODE_LIGHT -> "浅色"
        DARK_MODE_DARK -> "深色"
        else -> "跟随系统"
    }

    /** 设置页显示用：跟随系统时带上当前实际生效的深浅色，如「跟随系统（当前深色）」 */
    fun darkModeSummary(mode: String?, systemDark: Boolean): String {
        val m = normalizeDarkMode(mode)
        return if (m == DARK_MODE_SYSTEM) {
            "跟随系统（当前${if (systemDark) "深色" else "浅色"}）"
        } else darkModeLabel(m)
    }

    /** 旧版只有布尔深色开关（elderDarkMode）：迁移时明确开/关过的沿用，没设过默认跟随系统 */
    fun migrateLegacyDarkMode(hasLegacy: Boolean, legacyValue: Boolean): String = when {
        !hasLegacy -> DARK_MODE_SYSTEM
        legacyValue -> DARK_MODE_DARK
        else -> DARK_MODE_LIGHT
    }

    /**
     * v0.13.0：手机（最小宽度 < 600dp）锁定竖屏，避免横屏时大磁贴被拉宽、顶部提示条挤占可视高度；
     * 平板 / 折叠屏展开（sw600dp 及以上）保留横屏能力，两列磁贴仍可读。
     */
    fun shouldLockPortrait(smallestWidthDp: Int): Boolean = smallestWidthDp < 600
}

/** PIN 本地存储（SharedPreferences），与 ElderGuard 的纯函数配合 */
class ElderPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_prefs", Context.MODE_PRIVATE)

    /** v0.15.31：同进程监听偏好变化（首页用事件替代每秒轮询） */
    fun registerPrefsListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterPrefsListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var pinEnabled: Boolean
        get() = sp.getBoolean("pinEnabled", false)
        set(v) { sp.edit { putBoolean("pinEnabled", v) } }

    /** 长辈桌面字号档位：0 标准 / 1 大 / 2 特大（ElderFontTier 负责解释） */
    var fontTier: Int
        get() = sp.getInt("elderFontTier", 0).coerceIn(0, 2)
        set(v) { sp.edit { putInt("elderFontTier", v.coerceIn(0, 2)) } }

    /**
     * v0.11.0：深色模式三态：system 跟随系统 / light 浅色 / dark 深色。默认跟随系统。
     * 旧版布尔键 elderDarkMode 读取时自动迁移：明确开/关过的沿用，没设过默认跟随系统。
     */
    var darkThemeMode: String
        get() {
            val saved = sp.getString("elderDarkModeMode", null)
            if (saved != null) return ElderGuard.normalizeDarkMode(saved)
            return ElderGuard.migrateLegacyDarkMode(
                hasLegacy = sp.contains("elderDarkMode"),
                legacyValue = sp.getBoolean("elderDarkMode", false),
            )
        }
        set(v) {
            sp.edit {
                putString("elderDarkModeMode", ElderGuard.normalizeDarkMode(v))
                remove("elderDarkMode")
            }
        }

    /** 一键直拨：默认 false（打开系统拨号盘并预填号码，老人再按绿色拨号键）；true 时请求 CALL_PHONE 后直接呼出 */
    var directDial: Boolean
        get() = sp.getBoolean("directDial", false)
        set(v) { sp.edit { putBoolean("directDial", v) } }

    /** v0.7.3：首次拨号时是否已自动问过「读取电话状态」（用于沿用系统默认电话卡） */
    var simPermissionPrompted: Boolean
        get() = sp.getBoolean("simPermissionPrompted", false)
        set(v) { sp.edit { putBoolean("simPermissionPrompted", v) } }

    /**
     * v0.8.1：默认电话卡卡槽。-1 = 跟随系统默认卡（默认），0 = 卡1，1 = 卡2。
     * 指定后拨号优先使用该卡槽；该卡槽没插卡时自动回落到系统默认卡。
     */
    var preferredSimSlot: Int
        get() = sp.getInt("preferredSimSlot", -1).coerceIn(-1, 1)
        set(v) { sp.edit { putInt("preferredSimSlot", v.coerceIn(-1, 1)) } }

    /**
     * v0.4.1：微信来电自动接听（默认关闭，参考银杏 OldLauncher，只认「管理家人」里的
     * 微信备注名/姓名）。开启且微信通话助手（无障碍服务）已连接后，子女打微信语音/视频
     * 过来会自动点「接听」；非家人来电一律不代接，也绝不点「挂断」。
     */
    var wxAutoAnswer: Boolean
        get() = sp.getBoolean("wxAutoAnswer", false)
        set(v) { sp.edit { putBoolean("wxAutoAnswer", v) } }

    /**
     * v0.4.3：首页磁贴主题。0 = 简约卡片（白底圆角、一行一张，v0.4.1 及之前的样子）；
     * 1 = Windows 磁贴（纯平色块、直角、大小混排、动态信息，v0.4.2 引入）；
     * 2 = 大字单列（v0.5.0：整行一块大磁贴，字最大、最好点）。默认 1。
     */
    var homeStyle: Int
        get() = sp.getInt("homeStyle", ElderGuard.DEFAULT_HOME_STYLE).coerceIn(0, 2)
        set(v) { sp.edit { putInt("homeStyle", v.coerceIn(0, 2)) } }

    /** v0.5.0：紧急求助时自动给家人发含位置的求助短信（默认关，需显式授权） */
    var sosAutoSms: Boolean
        get() = sp.getBoolean("sosAutoSms", false)
        set(v) { sp.edit { putBoolean("sosAutoSms", v) } }

    /** v0.15.3：紧急短信指定接收人 id（逗号分隔，最多 3 位；空串 = 默认按排序前 3 位） */
    var sosRecipientIds: String
        get() = sp.getString("sosRecipientIds", "") ?: ""
        set(v) { sp.edit { putString("sosRecipientIds", v) } }

    /** v0.15.9：双开应用按包名记住的默认启动目标（编码串由 ElderDualAppLogic 解析，不存备份） */
    var dualAppChoicesRaw: String
        get() = sp.getString("dualAppChoicesV1", "") ?: ""
        set(v) { sp.edit { putString("dualAppChoicesV1", v) } }

    fun getDualChoiceValue(pkg: String): String? = ElderDualAppLogic.choiceValueFor(dualAppChoicesRaw, pkg)

    fun setDualChoice(pkg: String, choice: ElderDualAppLogic.SavedChoice?) {
        dualAppChoicesRaw = if (choice == null) {
            ElderDualAppLogic.withoutPackage(dualAppChoicesRaw, pkg)
        } else {
            ElderDualAppLogic.withChoice(dualAppChoicesRaw, pkg, choice)
        }
    }

    /** 上一次实际提交求助短信的时间戳：防误触连续重发给家人造成骚扰（不存备份） */
    var lastSosSmsSentAtMs: Long
        get() = sp.getLong("lastSosSmsSentAtMs", 0L)
        set(v) { sp.edit { putLong("lastSosSmsSentAtMs", v) } }

    // —— v0.15.3：微信自动拨号失败兜底提示（跨进程持久化，服务记录后回桌面由首页弹大字框展示） ——
    var wxDialFailureAtMs: Long
        get() = sp.getLong(KEY_WX_DIAL_FAILURE_AT, 0L)
        set(v) { sp.edit { putLong(KEY_WX_DIAL_FAILURE_AT, v) } }

    var wxDialFailureMsg: String
        get() = sp.getString("wxDialFailureMsg", "") ?: ""
        set(v) { sp.edit { putString("wxDialFailureMsg", v) } }

    var wxDialFailurePhone: String
        get() = sp.getString("wxDialFailurePhone", "") ?: ""
        set(v) { sp.edit { putString("wxDialFailurePhone", v) } }

    var wxDialFailureContact: String
        get() = sp.getString("wxDialFailureContact", "") ?: ""
        set(v) { sp.edit { putString("wxDialFailureContact", v) } }

    var wxDialFailureDismissedAtMs: Long
        get() = sp.getLong(KEY_WX_DIAL_FAILURE_DISMISSED, 0L)
        set(v) { sp.edit { putLong(KEY_WX_DIAL_FAILURE_DISMISSED, v) } }

    fun saveWxDialFailure(message: String, phone: String, contact: String, atMs: Long) {
        sp.edit {
            putLong(KEY_WX_DIAL_FAILURE_AT, atMs)
            putString("wxDialFailureMsg", message.take(120))
            putString("wxDialFailurePhone", phone)
            putString("wxDialFailureContact", contact.take(20))
        }
    }

    fun dismissWxDialFailure() {
        sp.edit { putLong(KEY_WX_DIAL_FAILURE_DISMISSED, wxDialFailureAtMs) }
    }

    /** v0.5.0：首次子女设置向导是否已完成（或已跳过） */
    var setupWizardDone: Boolean
        get() = sp.getBoolean("setupWizardDone", false)
        set(v) { sp.edit { putBoolean("setupWizardDone", v) } }

    /** v0.10.0：首次进入长辈桌面时的「权限与保活」提醒是否已弹出过（避免每次按 Home 都弹） */
    var firstRunPromptShown: Boolean
        get() = sp.getBoolean("firstRunPromptShown", false)
        set(v) { sp.edit { putBoolean("firstRunPromptShown", v) } }

    /** v0.5.0：未接来电已读时间戳（打开未接来电浮层时更新） */
    var missedSeenAtMs: Long
        get() = sp.getLong("missedSeenAtMs", 0L)
        set(v) { sp.edit { putLong("missedSeenAtMs", v) } }

    /** v0.9.0：PIN 提示语（可选，最多 20 字），验证页可点「查看提示」，帮助子女回忆但不直接写密码 */
    var pinHint: String
        get() = sp.getString("pinHint", "").orEmpty()
        set(v) { sp.edit { putString("pinHint", v.trim().take(ElderGuard.PIN_HINT_MAX)) } }

    /** v0.9.0：最近一次导出备份的时间（0 表示从未导出过），用于备份超期提醒 */
    var lastBackupAtMs: Long
        get() = sp.getLong("lastBackupAtMs", 0L)
        set(v) { sp.edit { putLong("lastBackupAtMs", v) } }

    /** v0.9.0：家人来电语音播报（默认开启；只播报家人名单里的号码，非家人不播） */
    var announceCaller: Boolean
        get() = sp.getBoolean("announceCaller", true)
        set(v) { sp.edit { putBoolean("announceCaller", v) } }

    /** v0.11.1：陌生来电语音提醒（默认开启）：不在家人名单的号码也播报“陌生号码来电话了，请小心” */
    var warnStranger: Boolean
        get() = sp.getBoolean("warnStranger", true)
        set(v) { sp.edit { putBoolean("warnStranger", v) } }

    /** v0.9.0：提醒未确认重复响铃（默认开启）：首次响后仍未确认，每 10 分钟再响，最多 3 次 */
    var repeatUnconfirmed: Boolean
        get() = sp.getBoolean("repeatUnconfirmed", true)
        set(v) { sp.edit { putBoolean("repeatUnconfirmed", v) } }

    /** v0.12.0：提醒全屏页弹出时语音播报药名 / 日程（默认开启） */
    var speakReminders: Boolean
        get() = sp.getBoolean("speakReminders", true)
        set(v) { sp.edit { putBoolean("speakReminders", v) } }

    /** v0.12.0：夜间勿扰——22:00–07:00 的吃药 / 日程提醒推迟到早上 7:00（默认开启；紧急求助不受影响） */
    var quietHours: Boolean
        get() = sp.getBoolean("quietHours", true)
        set(v) { sp.edit { putBoolean("quietHours", v) } }

    /** v0.15.0：挂断电话 / 微信通话自动回到桌面（默认开启；用户主动切去别的 App 不拽回） */
    var returnHomeAfterCall: Boolean
        get() = sp.getBoolean("returnHomeAfterCall", true)
        set(v) { sp.edit { putBoolean("returnHomeAfterCall", v) } }

    // —— v0.15.0：免 Key 天气（Open-Meteo）——只存子女选定的城市与天气缓存，不存定位信息 ——
    var weatherEnabled: Boolean
        get() = sp.getBoolean("weatherEnabled", false)
        set(v) { sp.edit { putBoolean("weatherEnabled", v) } }

    var weatherCityCode: Int
        get() = sp.getInt("weatherCityCode", 0)
        set(v) { sp.edit { putInt("weatherCityCode", v) } }

    var weatherCityName: String
        get() = sp.getString("weatherCityName", "") ?: ""
        set(v) { sp.edit { putString("weatherCityName", v) } }

    var weatherCityLat: Double
        get() = sp.getString("weatherCityLat", "0")?.toDoubleOrNull() ?: 0.0
        set(v) { sp.edit { putString("weatherCityLat", v.toString()) } }

    var weatherCityLon: Double
        get() = sp.getString("weatherCityLon", "0")?.toDoubleOrNull() ?: 0.0
        set(v) { sp.edit { putString("weatherCityLon", v.toString()) } }

    var weatherCacheJson: String
        get() = sp.getString("weatherCacheJson", "") ?: ""
        set(v) { sp.edit { putString("weatherCacheJson", v) } }

    var weatherLastStatus: String
        get() = sp.getString("weatherLastStatus", "") ?: ""
        set(v) { sp.edit { putString("weatherLastStatus", v) } }

    /** v0.12.0：最近一次从安心桌面发起拨号的时间（接通校验窗口见 ElderCallReturn.DIAL_LINK_MS） */
    var callFromHomeAtMs: Long
        get() = sp.getLong("callFromHomeAtMs", 0L)
        set(v) { sp.edit { putLong("callFromHomeAtMs", v) } }

    /** v0.15.2：从桌面拨出的电话已接通（OFFHOOK）时间；持久化保存，防通话中进程被系统杀掉后挂断丢状态 */
    var callFromHomeOffhookAtMs: Long
        get() = sp.getLong("callFromHomeOffhookAtMs", 0L)
        set(v) { sp.edit { putLong("callFromHomeOffhookAtMs", v) } }

    /** v0.12.0：短信报平安 / 找手机（默认关闭，需先授予通知使用权与短信权限） */
    var remoteSms: Boolean
        get() = sp.getBoolean("remoteSms", false)
        set(v) { sp.edit { putBoolean("remoteSms", v) } }

    /**
     * v0.13.0：锁定桌面布局（默认关闭，防老人长按误改卡片）。
     * 开启后首页长按卡片只提示「桌面已锁定」，要改卡片须让子女到「子女设置 → 桌面 → 锁定桌面布局」关闭。
     */
    var lockHomeLayout: Boolean
        get() = sp.getBoolean("lockHomeLayout", false)
        set(v) { sp.edit { putBoolean("lockHomeLayout", v) } }

    /** v0.14.4：Windows 开始屏幕磁贴大小模式：0 统一大磁贴（默认） / 1 大小混排 */
    var tileSizeMode: Int
        get() = ElderStartScreenLogic.normalizeSizeMode(sp.getInt("tileSizeMode", ElderStartScreenLogic.SIZE_UNIFORM))
        set(v) { sp.edit { putInt("tileSizeMode", ElderStartScreenLogic.normalizeSizeMode(v)) } }

    /** v0.14.4：动态磁贴上半区慢速轮播（默认关；开启后在图标与信息间轮播，底部名称不变） */
    var liveTileRotate: Boolean
        get() = sp.getBoolean("liveTileRotate", false)
        set(v) { sp.edit { putBoolean("liveTileRotate", v) } }

    /** 单卡尺寸覆盖表（key → SPAN_SMALL/WIDE/LARGE），只保存显式设置的项 */
    fun tileSpanOverrides(): Map<String, Int> =
        ElderStartScreenLogic.parseSpans(sp.getString("tileSpanOverrides", null))

    fun tileSpanOverride(key: String): Int =
        ElderStartScreenLogic.normalizeSpanOverride(tileSpanOverrides()[key] ?: 0)

    fun setTileSpanOverride(key: String, span: Int) {
        val next = ElderStartScreenLogic.withSpanOverride(tileSpanOverrides(), key, span)
        sp.edit { putString("tileSpanOverrides", ElderStartScreenLogic.formatSpans(next)) }
    }

    /** v0.15.6：恢复备份时整体替换尺寸覆盖表，清掉备份之后新增的残留覆盖 */
    fun replaceTileSpanOverrides(map: Map<String, Int>) {
        val clean = ElderStartScreenLogic.sanitizeSpans(map)
        sp.edit { putString("tileSpanOverrides", ElderStartScreenLogic.formatSpans(clean)) }
    }

    val hasPin: Boolean get() = sp.getString("pinHash", "").orEmpty().isNotEmpty()

    fun savePin(pin: String) {
        val salt = ElderGuard.randomSaltHex()
        sp.edit { putString("pinSalt", salt) ; putString("pinHash", ElderGuard.hashPinPbkdf2(pin, salt)) ; putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2) ; putInt("failCount", 0) ; putLong("lockUntilMs", 0L) }
    }

    fun clearPin() {
        sp.edit { remove("pinSalt") ; remove("pinHash") ; remove("pinAlgo") ; putInt("failCount", 0) ; putLong("lockUntilMs", 0L) }
    }

    private fun failState() = ElderGuard.PinFailState(sp.getInt("failCount", 0), sp.getLong("lockUntilMs", 0L))

    fun lockoutRemainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        ElderGuard.lockoutRemainingMs(failState(), nowMs)

    /** 校验结果：unlocked / lockedOutMs / 剩余尝试次数 */
    sealed class VerifyResult {
        object Unlocked : VerifyResult()
        data class LockedOut(val remainingMs: Long) : VerifyResult()
        data class Wrong(val attemptsLeft: Int) : VerifyResult()
    }

    fun verify(pin: String, nowMs: Long = System.currentTimeMillis()): VerifyResult {
        val prev = failState()
        val locked = ElderGuard.lockoutRemainingMs(prev, nowMs)
        if (locked > 0L) return VerifyResult.LockedOut(locked)
        val salt = sp.getString("pinSalt", "").orEmpty()
        val hash = sp.getString("pinHash", "").orEmpty()
        val algo = sp.getString("pinAlgo", ElderGuard.PIN_ALGO_LEGACY).orEmpty()
        val ok = if (algo == ElderGuard.PIN_ALGO_PBKDF2) {
            ElderGuard.verifyPinPbkdf2(pin, salt, hash)
        } else {
            ElderGuard.verifyPin(pin, salt, hash)
        }
        if (ok) {
            sp.edit {
                putInt("failCount", 0)
                putLong("lockUntilMs", 0L)
                // 老版本的单次 SHA-256 哈希在验证通过时静默升级为 PBKDF2，用户无感
                if (algo != ElderGuard.PIN_ALGO_PBKDF2) {
                    val newSalt = ElderGuard.randomSaltHex()
                    putString("pinSalt", newSalt)
                    putString("pinHash", ElderGuard.hashPinPbkdf2(pin, newSalt))
                    putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2)
                }
            }
            sessionUnlockedUntilMs = nowMs + ElderGuard.SESSION_UNLOCK_MS
            return VerifyResult.Unlocked
        }
        val next = ElderGuard.nextFailState(prev, nowMs)
        sp.edit { putInt("failCount", next.failCount) ; putLong("lockUntilMs", next.lockUntilMs) }
        val remainLock = ElderGuard.lockoutRemainingMs(next, nowMs)
        return if (remainLock > 0L) VerifyResult.LockedOut(remainLock)
        else VerifyResult.Wrong(ElderGuard.PIN_MAX_FAILURES - next.failCount)
    }

    fun sessionValid(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < sessionUnlockedUntilMs

    fun needsGate(nowMs: Long = System.currentTimeMillis()): Boolean =
        ElderGuard.needsPinGate(pinEnabled, hasPin, sessionUnlockedUntilMs, nowMs)

    // ===== v0.8.0 新增本地状态（全部只存本机） =====

    /** 最近一次微信通话成功进入拨出页的时间（0 表示还没有成功记录），用于设置页状态与自检 */
    var wxLastSuccessAtMs: Long
        get() = sp.getLong("wxLastSuccessAtMs", 0L)
        set(v) { sp.edit { putLong("wxLastSuccessAtMs", v) } }

    /** 整点自动报时（7:00–21:00），默认关闭 */
    var hourlyChime: Boolean
        get() = sp.getBoolean("hourlyChime", false)
        set(v) { sp.edit { putBoolean("hourlyChime", v) } }

    /** 微信通话助手自检：请求时间 / 结果时间 / 结果 JSON / 已展示时间 */
    var wxProbeRequestedAtMs: Long
        get() = sp.getLong("wxProbeRequestedAtMs", 0L)
        set(v) { sp.edit { putLong("wxProbeRequestedAtMs", v) } }

    var wxProbeResultAtMs: Long
        get() = sp.getLong("wxProbeResultAtMs", 0L)
        set(v) { sp.edit { putLong("wxProbeResultAtMs", v) } }

    var wxProbeResult: String
        get() = sp.getString("wxProbeResult", "").orEmpty()
        set(v) { sp.edit { putString("wxProbeResult", v) } }

    var wxProbeShownAtMs: Long
        get() = sp.getLong("wxProbeShownAtMs", 0L)
        set(v) { sp.edit { putLong("wxProbeShownAtMs", v) } }

    /** 错过提醒横幅当天「稍后再说」的日期（yyyy-MM-dd）；等于今天则当天不再显示 */
    var missedBannerDismissedDay: String
        get() = sp.getString("missedBannerDismissedDay", "").orEmpty()
        set(v) { sp.edit { putString("missedBannerDismissedDay", v) } }

    /** 通用提醒的「知道了」记录（键 "yyyy-MM-dd|提醒id"），只留最近 60 天 */
    fun isReminderAcked(key: String): Boolean =
        sp.getStringSet("reminderAcks", emptySet())?.contains(key) == true

    /** 当前全部通用提醒确认记录（用于首页「错过提醒」统计） */
    fun reminderAckKeys(): Set<String> = sp.getStringSet("reminderAcks", emptySet())?.toSet() ?: emptySet()

    fun ackReminder(key: String, todayKey: String) {
        val old = sp.getStringSet("reminderAcks", emptySet())?.toSet() ?: emptySet()
        val cutoff = try {
            java.time.LocalDate.parse(todayKey).minusDays(60).toString()
        } catch (_: Throwable) { todayKey }
        val kept = old.filter { it.length > 10 && it.substring(0, 10) >= cutoff }
        sp.edit { putStringSet("reminderAcks", (kept + key).toSet()) }
    }

    companion object {
        const val KEY_WX_DIAL_FAILURE_AT = "wxDialFailureAtMs"
        const val KEY_WX_DIAL_FAILURE_DISMISSED = "wxDialFailureDismissedAtMs"

        @Volatile private var sessionUnlockedUntilMs: Long = 0L
    }
}
