package io.github.yaoiwi.anxinlauncher

import java.text.Collator
import java.util.Locale

/** 「打电话」内置页的两个大标签：联系人 / 拨号键盘 */
enum class ElderCallTab { CONTACTS, DIALPAD }

/** 通讯录里读出的一个可拨号码（只在内存展示；按规范化号码去重） */
data class ElderCallPerson(
    val id: String,
    val name: String,
    val phone: String,
    val photoUri: String = "",
)

/**
 * v0.15.10：「打电话」磁贴不再直接跳系统空拨号盘，改为应用内「联系人 + 拨号键盘」两页。
 * 这里放纯逻辑，方便 JVM 单测；通讯录内容不写库、不进配置备份。
 */
object ElderCallContactsLogic {
    const val MAX_PINNED = 20
    const val MAX_QUERY_LEN = 40

    fun initialTabForTile(key: String): ElderCallTab =
        if (key == ElderGuard.ACTION_DIALPAD) ElderCallTab.DIALPAD else ElderCallTab.CONTACTS

    /** 规范化号码、过滤非法号码、同号去重（先出现保留），姓名去空白并截断防爆版 */
    fun cleanPeople(raw: List<ElderCallPerson>): List<ElderCallPerson> {
        val out = LinkedHashMap<String, ElderCallPerson>()
        for (p in raw) {
            val phone = ElderFamily.normalizePhone(p.phone)
            if (!ElderFamily.isValidPhone(phone) || out.containsKey(phone)) continue
            val name = p.name.trim().ifEmpty { ElderFamily.DEFAULT_NAME }.take(30)
            out[phone] = p.copy(name = name, phone = phone, photoUri = p.photoUri.trim())
        }
        return out.values.toList()
    }

    /** 查询匹配姓名（不区分大小写）或号码数字（忽略空格、横线、括号） */
    fun matchesQuery(person: ElderCallPerson, rawQuery: String): Boolean {
        val q = rawQuery.trim().take(MAX_QUERY_LEN)
        if (q.isEmpty()) return true
        if (person.name.contains(q, ignoreCase = true)) return true
        val digits = q.filter { it.isDigit() }
        return digits.isNotEmpty() && person.phone.filter { it.isDigit() }.contains(digits)
    }

    /**
     * 过滤并排序：置顶常用排在最前（按置顶先后，最近置顶更靠前），其余按中文姓名拼音/本地化规则排。
     * Collator 非线程安全，因此每次在排序方法内部新建实例，仅当前线程使用。
     */
    fun filterAndSort(
        raw: List<ElderCallPerson>,
        rawQuery: String,
        pinned: List<String>,
    ): List<ElderCallPerson> {
        val cleanPins = sanitizePins(pinned)
        val pinOrder = HashMap<String, Int>()
        cleanPins.forEachIndexed { index, phone -> pinOrder[phone] = index }
        val collator = Collator.getInstance(Locale.CHINA)
        return cleanPeople(raw)
            .filter { matchesQuery(it, rawQuery) }
            .sortedWith(
                compareBy<ElderCallPerson> { if (pinOrder.containsKey(it.phone)) 0 else 1 }
                    .thenBy { pinOrder[it.phone] ?: Int.MAX_VALUE }
                    .thenComparator { a, b -> collator.compare(a.name, b.name) }
                    .thenBy { it.name }
                    .thenBy { it.phone },
            )
    }

    fun sanitizePins(raw: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (p in raw) {
            val phone = ElderFamily.normalizePhone(p)
            if (ElderFamily.isValidPhone(phone)) out.add(phone)
            if (out.size >= MAX_PINNED) break
        }
        return out.toList()
    }

    fun encodePins(pins: List<String>): String = sanitizePins(pins).joinToString("\n")

    fun decodePins(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return sanitizePins(raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() })
    }

    /** 置顶到第一位（已置顶则保持不动，不重复添加） */
    fun withPinned(pins: List<String>, phone: String): List<String> {
        val clean = sanitizePins(pins)
        val norm = ElderFamily.normalizePhone(phone)
        if (!ElderFamily.isValidPhone(norm)) return clean
        return (listOf(norm) + clean.filterNot { it == norm }).take(MAX_PINNED)
    }

    fun togglePin(pins: List<String>, phone: String): List<String> {
        val clean = sanitizePins(pins)
        val norm = ElderFamily.normalizePhone(phone)
        if (!ElderFamily.isValidPhone(norm)) return clean
        return if (clean.contains(norm)) clean.filterNot { it == norm } else withPinned(clean, norm)
    }

    enum class FamilyAddState { READY, ALREADY_ADDED, FULL, INVALID_PHONE }

    fun familyAddState(
        current: List<FamilyContact>,
        phone: String,
        max: Int = ElderFamily.MAX_CONTACTS,
    ): FamilyAddState {
        val norm = ElderFamily.normalizePhone(phone)
        if (!ElderFamily.isValidPhone(norm)) return FamilyAddState.INVALID_PHONE
        if (current.any { ElderFamily.normalizePhone(it.phone) == norm }) return FamilyAddState.ALREADY_ADDED
        if (current.size >= max) return FamilyAddState.FULL
        return FamilyAddState.READY
    }

    fun familyAddButtonText(state: FamilyAddState): String = when (state) {
        FamilyAddState.READY -> "设为桌面家人"
        FamilyAddState.ALREADY_ADDED -> "已在桌面「家人」名单里"
        FamilyAddState.FULL -> "桌面家人已满 ${ElderFamily.MAX_CONTACTS} 位"
        FamilyAddState.INVALID_PHONE -> "号码无效，不能设为家人"
    }
}
