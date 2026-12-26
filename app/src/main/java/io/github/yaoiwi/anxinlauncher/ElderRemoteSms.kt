package io.github.yaoiwi.anxinlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.provider.Settings

/**
 * v0.12.0：短信「报平安 / 找手机」（参考乐龄桌面 LLZT 报平安与 Senioren 的短信指令）。
 *
 * 做法与限制（如实说明）：
 *  - Android 4.4 起，第三方应用收不到普通短信的 SMS_RECEIVED 广播（只有系统默认短信应用能收），
 *    所以这里通过「通知使用权」读取系统默认短信应用的短信通知；
 *  - 只识别「管理家人」里的号码 / 姓名发来的短信，其他短信一律忽略；
 *  - 指令必须很短：报平安 / 查状态 / 状态 → 回复电量、充电状态、今天吃药确认情况、家庭住址；
 *    找手机 / 响铃 → 全屏响铃并亮屏，老人点一下停止；
 *  - 不联网、不上传，只在本机读通知并调用系统短信发送回复。
 */
object ElderRemoteSms {
    enum class Command { STATUS, FIND }

    /** 单个指令的最大长度（含少量语气词，如「报平安」「找手机」）；过长的聊天短信一律不触发 */
    const val MAX_COMMAND_LEN = 14

    /** 通知标题 + 正文 → (发送人, 指令正文)。兼容「标题=号码/姓名、正文=指令」与「正文=姓名：指令」两种样式 */
    data class ParsedMessage(val sender: String, val body: String)

    private val STATUS_COMMANDS = setOf("报平安", "报个平安", "查状态", "查一下状态", "状态")
    private val FIND_COMMANDS = setOf("找手机", "找一下手机", "帮我找手机", "响铃", "让手机响铃")

    /**
     * 解析指令（纯函数）：只认明确的短指令白名单，普通聊天内容不会误触发。
     * v0.15.7：去掉 startsWith 宽泛匹配——原先把「找手机的时候别挂电话」误判为找手机、
     * 把「报平安短信怎么收费」误判为查状态并自动回短信，惊扰家人与扣话费。
     */
    fun parseCommand(text: String?): Command? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val normalized = raw.trimStart('#', '＃', ' ', '　')
            .replace(" ", "")
            .replace("　", "")
            .trimEnd('!', '！', '。', '.', '~', '～')
        if (normalized.isEmpty() || normalized.length > MAX_COMMAND_LEN) return null
        return when (normalized) {
            in STATUS_COMMANDS -> Command.STATUS
            in FIND_COMMANDS -> Command.FIND
            else -> null
        }
    }

    /** 报平安回复号码（纯函数）：优先回复实际发来短信的手机号，标题只有姓名时回落通讯录档案号码 */
    fun resolveReplyPhone(sender: String?, fallbackPhone: String): String {
        val raw = sender.orEmpty()
        val p = ElderFamily.normalizePhone(raw)
        // 防止把「号码+其他数字文本」拼错：sender 本身需以数字/+ 开头且整体像号码
        val looksLikeNumber = raw.trim().let { it.isNotEmpty() && (it.first() == '+' || it.first().isDigit()) }
        return if (looksLikeNumber && ElderFamily.isValidPhone(p)) p else ElderFamily.normalizePhone(fallbackPhone)
    }

    /** 从通知标题 / 正文里拆出发送人和指令正文（纯函数） */
    fun splitSenderAndBody(title: String?, text: String?): ParsedMessage? {
        val body = text?.trim().orEmpty()
        if (body.isEmpty()) return null
        val titleClean = title?.trim().orEmpty()
        // 取第一行判断「发送人：指令」，避免多行短信里的冒号干扰
        val firstLine = body.lineSequence().firstOrNull()?.trim().orEmpty()
        val idx = firstLine.indexOfFirst { it == ':' || it == '：' }
        if (idx in 1..20) {
            val head = firstLine.substring(0, idx).trim()
            val tail = firstLine.substring(idx + 1).trim()
            if (tail.isNotEmpty() && tail.length <= MAX_COMMAND_LEN && parseCommand(tail) != null) {
                return ParsedMessage(head, tail)
            }
        }
        return ParsedMessage(titleClean, body)
    }

    /** 发送人是否匹配家人：号码按尾号规则匹配，或姓名完全一致（纯函数） */
    fun matchSender(sender: String?, contacts: List<FamilyContact>): FamilyContact? {
        val s = sender?.trim().orEmpty()
        if (s.isEmpty()) return null
        val digits = s.filter { it.isDigit() }
        if (digits.length >= 4) {
            contacts.firstOrNull { it.phone.isNotBlank() && ElderCallerAnnouncer.matches(it.phone, digits) }
                ?.let { return it }
        }
        val clean = s.replace(Regex("[\\s　]"), "")
        if (clean.isEmpty()) return null
        return contacts.firstOrNull { c ->
            val n = c.name.trim().replace(Regex("[\\s　]"), "")
            n.isNotEmpty() && clean == n
        }
    }

    /** 组「报平安」回复短信（纯函数，便于单测） */
    fun composeStatus(
        nowMs: Long,
        batteryPercent: Int,
        charging: Boolean,
        meds: List<ElderMed>,
        takenIds: Set<String>,
        address: String,
        locationText: String? = null,
    ): String {
        val sb = StringBuilder("【安心桌面】报平安\n")
        sb.append("电量：")
        if (batteryPercent in 0..100) sb.append("$batteryPercent%") else sb.append("未知")
        if (charging) sb.append("（正在充电）")
        sb.append('\n')
        val taken = meds.filter { it.id in takenIds }
        val pending = meds.filter { it.id !in takenIds }
        when {
            meds.isEmpty() -> sb.append("今天没有吃药安排\n")
            pending.isEmpty() -> sb.append("今天吃药：已全部服用 ✓\n")
            taken.isEmpty() -> sb.append("今天吃药：还没确认（${pending.joinToString("、") { "${it.name} ${it.time}" }}）\n")
            else -> sb.append(
                "今天吃药：已服 ${taken.size} 种；还没确认：${pending.joinToString("、") { "${it.name} ${it.time}" }}\n"
            )
        }
        locationText?.trim()?.takeIf { it.isNotEmpty() }?.let { sb.append("位置：").append(it).append('\n') }
        address.trim().takeIf { it.isNotEmpty() }?.let { sb.append("家庭住址：").append(it).append('\n') }
        sb.append("时间：")
            .append(java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(nowMs)))
        return sb.toString()
    }

    // —— Android 侧小工具 ——

    fun hasNotificationAccess(context: Context): Boolean {
        return try {
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            val component = ComponentName(context, ElderRemoteSmsService::class.java)
            val full = component.flattenToString()
            val short = component.flattenToShortString()
            enabled.split(':').any { it == full || it == short }
        } catch (_: Throwable) { false }
    }

    fun openNotificationAccessSettings(context: Context): Boolean {
        return try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Throwable) { false }
        }
    }

    fun batteryStatus(context: Context): Pair<Int, Boolean> {
        return try {
            val bm = context.getSystemService(android.os.BatteryManager::class.java) ?: return -1 to false
            val pct = try { bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) } catch (_: Throwable) { -1 }
            val charging = try { bm.isCharging } catch (_: Throwable) { false }
            (if (pct in 0..100) pct else -1) to charging
        } catch (_: Throwable) { -1 to false }
    }

    fun sendSms(context: Context, rawPhone: String, body: String): Boolean {
        val phone = ElderFamily.normalizePhone(rawPhone)
        if (!ElderFamily.isValidPhone(phone)) return false
        if (context.checkSelfPermission(android.Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        return try {
            val sms = context.getSystemService(SmsManager::class.java)
                ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            val parts = sms.divideMessage(body)
            if (parts.size == 1) sms.sendTextMessage(phone, null, parts[0], null, null)
            else sms.sendMultipartTextMessage(phone, null, parts, null, null)
            true
        } catch (_: Throwable) { false }
    }
}
