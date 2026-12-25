package io.github.appgate.appgate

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
    // 内置动作磁贴的 key（用 @ 前缀与普通包名区分）
    const val ACTION_DIAL = "@action/dial"
    const val ACTION_SMS = "@action/sms"
    const val ACTION_CAMERA = "@action/camera"
    const val ACTION_FAMILY = "@action/family"

    /** 桌面磁贴数量上限：6~12 个，保证 2 列大磁贴布局不挤成多屏 */
    const val MAX_TILES = 12

    /**
     * 预置磁贴顺序（位置固定，不随使用情况重排——老人靠肌肉记忆找位置）。
     * 默认 6 个：电话、微信、家人、短信、支付宝、相机；装机后按实际可用性过滤。
     * v0.2.0 起「家人」进入默认位：参考乐龄桌面 / BaldPhone，把最常打的家人放在第一屏。
     * 已有配置的磁贴列表不会被改动（不挪老人已记住的位置），可在磁贴管理里手动添加「家人」。
     */
    val DEFAULT_TILES: List<String> = listOf(
        ACTION_DIAL,
        "com.tencent.mm",
        ACTION_FAMILY,
        ACTION_SMS,
        "com.eg.android.AlipayGphone",
        ACTION_CAMERA,
    )

    fun isActionKey(key: String): Boolean = key.startsWith("@action/")

    /** 磁贴显示名：内置动作给生活化中文名，普通应用交给 labelResolver 查系统名 */
    fun tileLabel(key: String, labelResolver: (String) -> String): String = when (key) {
        ACTION_DIAL -> "打电话"
        ACTION_SMS -> "发短信"
        ACTION_CAMERA -> "拍照"
        ACTION_FAMILY -> "家人"
        else -> labelResolver(key).ifBlank { key }
    }

    /** 内置动作圆角徽标里的单字（与文字标签同时出现，不靠颜色单独传意） */
    fun tileBadge(key: String): String = when (key) {
        ACTION_DIAL -> "话"
        ACTION_SMS -> "信"
        ACTION_CAMERA -> "拍"
        ACTION_FAMILY -> "家"
        else -> "·"
    }

    /** 可加入磁贴的内置动作（顺序即磁贴管理里的展示顺序；家人页始终可用） */
    val ACTION_KEYS: List<String> = listOf(ACTION_DIAL, ACTION_SMS, ACTION_CAMERA, ACTION_FAMILY)

    /**
     * 过滤并规范化磁贴列表（纯函数便于单测）：
     *  - 去空白、去重、保持首次出现的顺序（位置固定）；
     *  - 内置动作仅保留系统里确实能打开的（availableActions）；
     *  - 普通包名仅保留已安装（installedPkgs）且非内置动作标识；
     *  - 截取前 [max] 个，超出的忽略。
     */
    fun normalizeTiles(
        raw: List<String>,
        installedPkgs: Set<String>,
        availableActions: Set<String>,
        max: Int = MAX_TILES,
    ): List<String> {
        val out = LinkedHashSet<String>()
        for (item in raw) {
            val k = item.trim()
            if (k.isEmpty() || out.contains(k)) continue
            val ok = if (isActionKey(k)) k in availableActions else k in installedPkgs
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
}

/** PIN 本地存储（SharedPreferences），与 ElderGuard 的纯函数配合 */
class ElderPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_prefs", Context.MODE_PRIVATE)

    var pinEnabled: Boolean
        get() = sp.getBoolean("pinEnabled", false)
        set(v) { sp.edit().putBoolean("pinEnabled", v).apply() }

    /** 长辈桌面字号档位：0 标准 / 1 大 / 2 特大（ElderFontTier 负责解释） */
    var fontTier: Int
        get() = sp.getInt("elderFontTier", 0).coerceIn(0, 2)
        set(v) { sp.edit().putInt("elderFontTier", v.coerceIn(0, 2)).apply() }

    /** 深色模式：true 时桌面、家人页、求助页、子女设置与 PIN 页一并切换；默认关闭，避免老人一装上就是暗底 */
    var darkMode: Boolean
        get() = sp.getBoolean("elderDarkMode", false)
        set(v) { sp.edit().putBoolean("elderDarkMode", v).apply() }

    val hasPin: Boolean get() = sp.getString("pinHash", "").orEmpty().isNotEmpty()

    fun savePin(pin: String) {
        val salt = ElderGuard.randomSaltHex()
        sp.edit()
            .putString("pinSalt", salt)
            .putString("pinHash", ElderGuard.hashPinPbkdf2(pin, salt))
            .putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2)
            .putInt("failCount", 0)
            .putLong("lockUntilMs", 0L)
            .apply()
    }

    fun clearPin() {
        sp.edit()
            .remove("pinSalt").remove("pinHash").remove("pinAlgo")
            .putInt("failCount", 0).putLong("lockUntilMs", 0L)
            .apply()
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
            val ed = sp.edit().putInt("failCount", 0).putLong("lockUntilMs", 0L)
            // 老版本的单次 SHA-256 哈希在验证通过时静默升级为 PBKDF2，用户无感
            if (algo != ElderGuard.PIN_ALGO_PBKDF2) {
                val newSalt = ElderGuard.randomSaltHex()
                ed.putString("pinSalt", newSalt)
                    .putString("pinHash", ElderGuard.hashPinPbkdf2(pin, newSalt))
                    .putString("pinAlgo", ElderGuard.PIN_ALGO_PBKDF2)
            }
            ed.apply()
            sessionUnlockedUntilMs = nowMs + ElderGuard.SESSION_UNLOCK_MS
            return VerifyResult.Unlocked
        }
        val next = ElderGuard.nextFailState(prev, nowMs)
        sp.edit().putInt("failCount", next.failCount).putLong("lockUntilMs", next.lockUntilMs).apply()
        val remainLock = ElderGuard.lockoutRemainingMs(next, nowMs)
        return if (remainLock > 0L) VerifyResult.LockedOut(remainLock)
        else VerifyResult.Wrong(ElderGuard.PIN_MAX_FAILURES - next.failCount)
    }

    fun sessionValid(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < sessionUnlockedUntilMs

    fun needsGate(nowMs: Long = System.currentTimeMillis()): Boolean =
        ElderGuard.needsPinGate(pinEnabled, hasPin, sessionUnlockedUntilMs, nowMs)

    companion object {
        @Volatile private var sessionUnlockedUntilMs: Long = 0L
    }
}
