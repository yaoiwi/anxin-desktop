package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.9：双开/分身应用「首次点选默认、后续直达」纯逻辑（不依赖 Android 类，可 JVM 单测）。
 * 同一个包名可能存在于主用户和双开用户两个 UserHandle 下，且 Activity 类名相同，
 * 因此必须用 (userSerial, className) 二元组唯一标识一个启动目标。
 */
object ElderDualAppLogic {
    data class SavedChoice(val userSerial: Long, val className: String)

    /** 存进偏好字符串的格式：每行 pkg<TAB>userSerial<TAB>className（包名和类名天然不含 TAB/换行）。
     *  v0.15.17：允许 userSerial = -1（部分 ROM 对双开/分身空间拿不到 serial，如 MIUI 的 XSpace user 999），
     *  只过滤明确非法的 < -1，否则这类设备上每次保存都会被静默丢弃、每次点击都要重新选。 */
    fun encodeMap(map: Map<String, SavedChoice>): String {
        val sb = StringBuilder()
        for ((pkg, c) in map) {
            if (pkg.isBlank() || c.className.isBlank() || c.userSerial < -1L) continue
            if (pkg.contains('\t') || pkg.contains('\n') || c.className.contains('\t') || c.className.contains('\n')) continue
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(pkg).append('\t').append(c.userSerial).append('\t').append(c.className)
        }
        return sb.toString()
    }

    fun decodeMap(raw: String?): Map<String, SavedChoice> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, SavedChoice>()
        for (line in raw.split('\n')) {
            val parts = line.trim('\r').split('\t')
            if (parts.size != 3) continue
            val pkg = parts[0]
            val serial = parts[1].toLongOrNull()
            val cls = parts[2]
            if (pkg.isBlank() || serial == null || serial < -1L || cls.isBlank()) continue
            out[pkg] = SavedChoice(serial, cls)
        }
        return out
    }

    fun choiceValueFor(mapRaw: String?, pkg: String): String? {
        val c = decodeMap(mapRaw)[pkg] ?: return null
        return "${c.userSerial}\t${c.className}"
    }

    fun parseChoiceValue(valueRaw: String?): SavedChoice? {
        if (valueRaw.isNullOrBlank()) return null
        val parts = valueRaw.split('\t')
        if (parts.size != 2) return null
        val serial = parts[0].toLongOrNull() ?: return null
        if (serial < -1L || parts[1].isBlank()) return null
        return SavedChoice(serial, parts[1])
    }

    fun withChoice(mapRaw: String?, pkg: String, choice: SavedChoice): String {
        if (pkg.isBlank()) return mapRaw.orEmpty()
        val next = LinkedHashMap(decodeMap(mapRaw))
        next[pkg] = choice
        return encodeMap(next)
    }

    fun withoutPackage(mapRaw: String?, pkg: String): String {
        val next = LinkedHashMap(decodeMap(mapRaw))
        next.remove(pkg)
        return encodeMap(next)
    }

    /**
     * 已保存的默认目标是否仍然有效（对应分身还在、类名一致）。
     * v0.15.30：优先按稳定 userId 匹配；兼容按旧 userSerial 保存的数据。
     */
    fun matchesChoice(valueRaw: String?, userId: Int, userSerial: Long, className: String): Boolean {
        val c = parseChoiceValue(valueRaw) ?: return false
        if (c.className != className) return false
        return (userId >= 0 && c.userSerial == userId.toLong()) || c.userSerial == userSerial
    }

    /** 旧签名（仅按 serial），供兼容与单测使用 */
    fun matchesChoice(valueRaw: String?, userSerial: Long, className: String): Boolean =
        matchesChoice(valueRaw, -1, userSerial, className)

    /** 是否需要在首次点击时询问：有 ≥2 个不同用户空间的目标，且当前没有命中的有效默认 */
    fun shouldAskFirstTime(targetCount: Int, hasValidSavedDefault: Boolean): Boolean =
        targetCount >= 2 && !hasValidSavedDefault

    /** 选项标题：主空间叫「主应用」，分身空间按顺序叫「双开应用 / 双开应用 2」 */
    fun optionTitle(baseLabel: String, isCurrentUser: Boolean, dualIndex: Int): String = when {
        isCurrentUser -> "$baseLabel（主应用）"
        dualIndex <= 0 -> "$baseLabel（双开应用）"
        else -> "$baseLabel（双开应用 ${dualIndex + 1}）"
    }

    /**
     * v0.15.30：按已保存的选择挑出要打开的目标下标；返回 -1 表示没有可直达的默认（需要重新询问）。
     * 匹配顺序：稳定 userId 精确命中 → 旧 userSerial 精确命中 → 仅当 className 唯一时兜底。
     * 双开主/分身通常类名相同，serial 又可能为 -1/变动；以 userId（0 / 999 / 10）为主键才能
     * 真正记住「选的是哪一个账号」，而旧数据仍靠 serial 兼容。
     */
    fun pickTargetIndex(
        savedVal: String?,
        userIds: List<Int>,
        userSerials: List<Long>,
        classNames: List<String>,
    ): Int {
        if (savedVal.isNullOrBlank()) return -1
        val saved = parseChoiceValue(savedVal) ?: return -1
        val byUserId = userIds.indexOfFirst { it >= 0 && it.toLong() == saved.userSerial }
        if (byUserId >= 0 && classNames.getOrNull(byUserId) == saved.className) return byUserId
        val bySerial = userSerials.indexOfFirst { it == saved.userSerial }
        if (bySerial >= 0 && classNames.getOrNull(bySerial) == saved.className) return bySerial
        val byClass = classNames.withIndex().filter { it.value == saved.className }
        return if (byClass.size == 1) byClass[0].index else -1
    }

    /** 旧签名（仅按 serial），供兼容与单测使用 */
    fun pickTargetIndex(savedVal: String?, userSerials: List<Long>, classNames: List<String>): Int =
        pickTargetIndex(savedVal, List(userSerials.size) { -1 }, userSerials, classNames)
}
