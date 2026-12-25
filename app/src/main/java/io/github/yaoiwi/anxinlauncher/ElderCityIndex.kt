package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import java.util.Locale

/**
 * v0.15.0：内置全国省 / 市 / 区县离线城市索引（纯逻辑，不联网、不读定位，便于 JVM 单测）。
 *
 * 用途：子女在设置里搜一次城市名，本地直接查出经纬度存本机；之后天气只按固定经纬度查询，
 * 不需要 GPS / 定位权限，也不走 IP 粗定位（避免流量卡漂移到外地）。
 *
 * 数据文件：assets/elder_cities.json（全国公开行政区划名称、代码、级别、驻地中心经纬度等客观事实整理）。
 */
class ElderCityIndex private constructor(
    private val entries: List<Entry>,
) {

    data class Entry(
        val adcode: Int,
        val name: String,
        val level: Int, // 1 省 / 2 市 / 3 区县
        val lat: Double,
        val lon: Double,
        val parentCode: Int,
        val parentName: String,
        val provinceName: String,
        val shortName: String,
    ) {
        /** 给子女看的归属说明，例如「浙江 · 杭州」「北京 · 北京」 */
        val subtitle: String
            get() = when {
                level == 1 -> "省级行政区"
                level == 2 -> parentName.ifBlank { provinceName }
                else -> listOf(provinceName, parentName).filter { it.isNotBlank() && it != name }.joinToString(" · ")
            }
    }

    val size: Int get() = entries.size

    fun byAdcode(adcode: Int): Entry? = byCode[adcode]

    private val byCode: Map<Int, Entry> by lazy { entries.associateBy { it.adcode } }

    /**
     * 本地模糊搜索城市，按匹配质量排序：
     * - 支持常用别名（哈市→哈尔滨等）；
     * - 支持「朝阳区 / 朝阳」去行政后缀等价；
     * - 支持空格分词（「浙江 杭州」）与连续上级消歧（「北京朝阳」匹配北京朝阳区，压过长春朝阳区）；
     * - 支持 1 个字的错别字容错（长度 ≥2 时编辑距离 ≤1，如「杭洲」→ 杭州）；
     * - 同名时优先地级市（经纬度取市政府驻地更贴合城区），再按区划代码排序。
     */
    fun search(rawQuery: String, limit: Int = 30): List<Entry> {
        val q0 = rawQuery.trim().lowercase(Locale.ROOT)
        if (q0.isEmpty() || limit <= 0) return emptyList()
        val alias = ALIASES[q0]
        val q = (alias ?: q0).trim()

        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val compact = tokens.joinToString("")
        val scored = ArrayList<Pair<Int, Entry>>(128)

        for (e in entries) {
            val full = e.name.lowercase(Locale.ROOT)
            val short = e.shortName.lowercase(Locale.ROOT)
            val parentShort = e.parentName.let { shortOf(it) }.lowercase(Locale.ROOT)
            val provShort = shortOf(e.provinceName).lowercase(Locale.ROOT)

            var score = scoreSingle(short, full, compact, q, e)
            // 空格分词：每个词都要命中本级或上级（省/市）
            if (tokens.size > 1) {
                val allHit = tokens.all { tk -> matchToken(tk, short, full, parentShort, provShort) }
                if (!allHit) continue
                score = maxOf(score, 92 - (full.length - compact.length).coerceAtLeast(0))
            }
            if (score <= 0) continue
            scored.add(score to e)
        }

        scored.sortWith(
            compareByDescending<Pair<Int, Entry>> { it.first }
                .thenBy { levelRank(it.second.level) }
                .thenBy { it.second.adcode },
        )
        // 按 adcode 去重（理论上唯一）
        val seen = HashSet<Int>()
        val out = ArrayList<Entry>(minOf(limit, scored.size))
        for ((_, e) in scored) {
            if (seen.add(e.adcode)) {
                out.add(e)
                if (out.size >= limit) break
            }
        }
        return out
    }

    private fun levelRank(level: Int): Int = when (level) {
        2 -> 0
        1 -> 1
        else -> 2
    }

    private fun scoreSingle(
        short: String,
        full: String,
        compact: String,
        rawQ: String,
        e: Entry,
    ): Int {
        if (compact == full || compact == short) return 100 - e.level
        // 上级 + 本级连续拼接消歧：例如「北京朝阳」「杭州西湖」「西安雁塔」
        val contextScore = contextMatchScore(compact, short, e)
        if (compact.length >= 2 && short.startsWith(compact)) {
            return maxOf(76 - (short.length - compact.length), contextScore)
        }
        if (compact.length >= 2 && short.contains(compact)) {
            return maxOf(58 - (short.length - compact.length), contextScore)
        }
        if (compact.length >= 2 && full.contains(compact)) {
            return maxOf(45, contextScore)
        }
        // 错别字容错：编辑距离 ≤1（仅限与 shortName 或去掉首字后的 shortName 比较）
        if (compact.length >= 2 && short.isNotEmpty() && withinOneEdit(compact, short)) {
            return 34
        }
        return contextScore
    }

    private fun contextMatchScore(compact: String, short: String, e: Entry): Int {
        if (compact.length < 3) return 0
        val parentShort = shortOf(e.parentName).lowercase(Locale.ROOT)
        val provShort = shortOf(e.provinceName).lowercase(Locale.ROOT)
        for (cut in 1..(compact.length - 2)) {
            val head = compact.substring(0, cut)
            val tail = compact.substring(cut)
            val headHit = (parentShort.isNotEmpty() && (parentShort == head || parentShort.startsWith(head))) ||
                (provShort.isNotEmpty() && (provShort == head || provShort.startsWith(head)))
            if (!headHit) continue
            if (short == tail) return 94 - e.level
            if (tail.length >= 2 && short.startsWith(tail)) return 86 - (short.length - tail.length)
        }
        return 0
    }

    private fun matchToken(tk: String, short: String, full: String, parentShort: String, provShort: String): Boolean {
        if (tk.isEmpty()) return true
        val hitSelf = short.contains(tk) || full.contains(tk) || withinOneEdit(tk, short)
        val hitParent = parentShort.isNotEmpty() && parentShort.contains(tk)
        val hitProv = provShort.isNotEmpty() && provShort.contains(tk)
        return hitSelf || hitParent || hitProv
    }

    /** 编辑距离是否 ≤1（O(min(n,m)) 空间，提前快速排除长度差） */
    internal fun withinOneEdit(a: String, b: String): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        val s = if (a.length <= b.length) a else b
        val l = if (a.length <= b.length) b else a
        var i = 0
        var j = 0
        var edits = 0
        while (i < s.length && j < l.length) {
            if (s[i] == l[j]) {
                i++; j++
            } else {
                edits++
                if (edits > 1) return false
                if (s.length == l.length) { i++; j++ } else { j++ }
            }
        }
        if (i < s.length || j < l.length) edits++
        return edits <= 1
    }

    companion object {
        private val SIMPLE_SUFFIX = Regex(
            "(?:香港特别行政区|澳门特别行政区|特别行政区|维吾尔自治区|壮族自治区|回族自治区|内蒙古自治区|自治区|地区|林区|省|市|区|县|旗|盟)$"
        )
        // 自治州/自治县/自治旗前常连写多个民族名，如「湘西土家族苗族自治州」「延边朝鲜族自治州」
        private val AUTONOMOUS_SUFFIX = Regex("(?:[\\u4e00-\\u9fa5]{1,3}族){1,3}(?:自治州|自治县|自治旗)$")

        internal fun shortOf(name: String): String {
            if (name.isBlank()) return name
            var s = name
            s = AUTONOMOUS_SUFFIX.replace(s, "")
            var guard = 0
            while (guard < 3) {
                val next = SIMPLE_SUFFIX.replace(s, "")
                if (next == s || next.length < 2) break
                s = next
                guard++
            }
            return s
        }

        private val ALIASES = mapOf(
            "哈市" to "哈尔滨", "呼市" to "呼和浩特", "乌市" to "乌鲁木齐",
            "蓉城" to "成都", "羊城" to "广州", "鹏城" to "深圳", "春城" to "昆明",
            "冰城" to "哈尔滨", "泉城" to "济南", "鹭岛" to "厦门", "椰城" to "海口",
            "甬城" to "宁波", "姑苏" to "苏州", "金陵" to "南京", "庐州" to "合肥",
            "内蒙" to "内蒙古", "魔都" to "上海", "帝都" to "北京",
        )

        fun parse(json: String): ElderCityIndex {
            val root = JSONObject(json)
            val arr = root.getJSONArray("rows")
            val list = ArrayList<Entry>(arr.length())
            val rawRows = ArrayList<List<Any>>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONArray(i)
                rawRows.add(listOf(r.getInt(0), r.getInt(1), r.getDouble(2), r.getDouble(3), r.getInt(4), r.getString(5)))
            }
            val byCode = HashMap<Int, List<Any>>(rawRows.size)
            for (r in rawRows) byCode[r[0] as Int] = r
            for (r in rawRows) {
                val code = r[0] as Int
                val level = r[1] as Int
                val lat = r[2] as Double
                val lon = r[3] as Double
                val parentCode = r[4] as Int
                val name = r[5] as String
                val parent = byCode[parentCode]
                val parentName = (parent?.get(5) as? String).orEmpty()
                var provName = if (level == 1) name else parentName
                if (level == 3 && parent != null) {
                    val gp = byCode[parent[4] as Int]
                    if (gp != null) provName = gp[5] as String
                }
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                list.add(
                    Entry(
                        adcode = code,
                        name = name,
                        level = level,
                        lat = lat,
                        lon = lon,
                        parentCode = parentCode,
                        parentName = parentName,
                        provinceName = provName,
                        shortName = shortOf(name).ifEmpty { name },
                    )
                )
            }
            return ElderCityIndex(list)
        }
    }
}
