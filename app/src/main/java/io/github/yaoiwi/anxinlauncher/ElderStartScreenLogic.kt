package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject

/**
 * v0.14.0「Windows 开始屏幕 + 动态磁贴」纯逻辑：
 * - 磁贴大小两种模式可切换：统一大磁贴（等大正方形）/ 大小混排（小方、宽条、大方块）；
 * - 网格固定 2 列，落单的小方遇到满行块时自动拉宽成宽条：不改卡片顺序，也绝不留下半行空白洞；
 * - 动态磁贴在「上半区」错峰慢速轮播（柔和切换，避免整屏同时闪）；底部名称区不参与轮播，永远固定；
 * - 全部使用本地数据，不联网。
 */
object ElderStartScreenLogic {

    /** 磁贴大小模式：0 统一大磁贴（默认）/ 1 大小混排 */
    const val SIZE_UNIFORM = 0
    const val SIZE_MIXED = 1

    /** 单卡尺寸覆盖：0 自动（按用途分配）/ 1 小方 / 2 宽条 / 3 大方块 */
    const val SPAN_AUTO = 0
    const val SPAN_SMALL = 1
    const val SPAN_WIDE = 2
    const val SPAN_LARGE = 3

    const val GRID_COLUMNS = 2
    const val GAP_DP = 8f

    /** 动态轮播：12 秒一轮，前 7 秒看图标正面、后 5 秒看动态信息；各卡按 key 哈希错峰 */
    const val ROTATE_PERIOD_MS = 12_000L
    const val FRONT_DURATION_MS = 7_000L

    /** 角标数字上限文本（>99 显示 99+） */
    const val BADGE_MAX = 99

    fun normalizeSizeMode(v: Int): Int = if (v == SIZE_MIXED) SIZE_MIXED else SIZE_UNIFORM

    fun normalizeSpanOverride(v: Int): Int = when (v) {
        SPAN_SMALL, SPAN_WIDE, SPAN_LARGE -> v
        else -> SPAN_AUTO
    }

    /** 大小模式中文名 */
    fun sizeModeLabel(mode: Int): String =
        if (normalizeSizeMode(mode) == SIZE_MIXED) "大小混排" else "统一大磁贴"

    /** 单卡尺寸选项中文名 */
    fun spanLabel(span: Int): String = when (normalizeSpanOverride(span)) {
        SPAN_SMALL -> "小方"
        SPAN_WIDE -> "宽条"
        SPAN_LARGE -> "大方块"
        else -> "自动"
    }

    /** 大小混排下按用途给的默认尺寸（未做单卡覆盖时） */
    fun defaultSpanFor(key: String): Int = when {
        key == ElderGuard.ACTION_DIAL || key == ElderGuard.ACTION_FAMILY -> SPAN_LARGE
        key == ElderGuard.ACTION_TODAY || key == ElderGuard.ACTION_MISSED ||
            key == ElderGuard.ACTION_DIALPAD || key == ElderGuard.ACTION_WX_CALL ||
            ElderGuard.isLegacyWxTile(key) || ElderGuard.wxPersonTarget(key) != null ||
            ElderGuard.isQrAction(key) -> SPAN_WIDE
        else -> SPAN_SMALL
    }

    data class Placement(val key: String, val spanW: Int, val heightRatio: Float)

    /** 高度比例（相对格宽 cellWidthDp）：小方与统一大磁贴是 1:1 正方形 */
    fun ratioForSpan(resolvedSpan: Int): Float = when (resolvedSpan) {
        SPAN_WIDE -> 0.62f
        SPAN_LARGE -> 1.45f
        else -> 1f
    }

    /**
     * 计算每张卡的宽度格数（1 或 2）与高度比例。
     * - 统一大磁贴：全部 spanW=1、ratio=1（每行两块等大正方形，尺寸随屏宽算）。
     * - 大小混排：先按覆盖/默认取尺寸；名称超 4 字或特大字号档时小方自动升为宽条（保证大字不挤）；
     *   再扫描一遍，把会落单的 1 格小方拉宽成 2 格宽条，确保任意时刻每行都恰好排满 2 格。
     */
    fun placements(
        keys: List<String>,
        sizeMode: Int,
        overrides: Map<String, Int> = emptyMap(),
        labelLengths: Map<String, Int> = emptyMap(),
        fontTier: Int = 0,
    ): List<Placement> {
        if (keys.isEmpty()) return emptyList()
        if (normalizeSizeMode(sizeMode) == SIZE_UNIFORM) {
            return keys.map { Placement(it, 1, 1f) }
        }
        val spans = keys.map { key ->
            val ov = normalizeSpanOverride(overrides[key] ?: SPAN_AUTO)
            var s = if (ov != SPAN_AUTO) ov else defaultSpanFor(key)
            val len = labelLengths[key] ?: 4
            if (s == SPAN_SMALL && (len > 4 || fontTier >= 2)) s = SPAN_WIDE
            s
        }.toMutableList()

        var col = 0
        var pendingSingle = -1
        for (i in spans.indices) {
            if (spans[i] == SPAN_SMALL) {
                if (col == 0) {
                    pendingSingle = i
                    col = 1
                } else {
                    col = 0
                    pendingSingle = -1
                }
            } else {
                if (col == 1 && pendingSingle >= 0) {
                    spans[pendingSingle] = SPAN_WIDE
                }
                col = 0
                pendingSingle = -1
            }
        }
        return keys.mapIndexed { i, key ->
            Placement(key = key, spanW = if (spans[i] == SPAN_SMALL) 1 else 2, heightRatio = ratioForSpan(spans[i]))
        }
    }

    /** 网格容器可用宽度（dp）→ 单格宽度（dp）；高度 = 单格宽度 × heightRatio */
    fun cellWidthDp(containerWidthDp: Float, gapDp: Float = GAP_DP, columns: Int = GRID_COLUMNS): Float {
        val cols = columns.coerceAtLeast(1)
        val raw = (containerWidthDp - (cols - 1) * gapDp) / cols
        return if (raw.isFinite() && raw >= 60f) raw else 60f
    }

    fun heightDpFor(ratio: Float, cellWidthDp: Float): Float {
        val h = cellWidthDp * ratio
        return if (h.isFinite() && h >= 76f) h else 76f
    }

    /** 右上角数字角标：电话类看未接来电数；「今日提醒」看今日待确认/待处理数；其余不显示 */
    fun badgeCount(key: String, missedCallCount: Int, todayPendingCount: Int): Int = when (key) {
        ElderGuard.ACTION_MISSED, ElderGuard.ACTION_DIAL, ElderGuard.ACTION_DIALPAD ->
            missedCallCount.coerceAtLeast(0)
        ElderGuard.ACTION_TODAY -> todayPendingCount.coerceAtLeast(0)
        else -> 0
    }

    fun badgeText(count: Int): String = if (count > BADGE_MAX) "${BADGE_MAX}+" else count.coerceAtLeast(0).toString()

    /**
     * 这张卡有没有可轮播的动态内容。
     * 注意：普通第三方 App（微信/支付宝等）不翻面，保持图标稳定好认。
     */
    fun hasLiveContent(
        key: String,
        missedCallCount: Int,
        familyNames: List<String>,
        hasMedOrReminderInfo: Boolean,
    ): Boolean = when (key) {
        ElderGuard.ACTION_TODAY -> hasMedOrReminderInfo
        ElderGuard.ACTION_MISSED, ElderGuard.ACTION_DIAL -> missedCallCount > 0
        ElderGuard.ACTION_FAMILY -> familyNames.isNotEmpty()
        else -> false
    }

    /** 当前是否显示上半区的动态信息面（false = 正面图标；底部名称不受此函数影响） */
    fun isLiveFaceVisible(key: String, nowMillis: Long, rotateEnabled: Boolean, hasLive: Boolean): Boolean {
        if (!rotateEnabled || !hasLive) return false
        val period = ROTATE_PERIOD_MS
        val rawHash = key.hashCode().toLong()
        val offset = ((rawHash % period) + period) % period
        val pos = (((nowMillis + offset) % period) + period) % period
        return pos >= FRONT_DURATION_MS
    }

    data class LiveText(val headline: String, val body: String)

    /** 上半区动态面的文案（headline 大字 + body 小字），全部本地数据 */
    fun liveText(
        key: String,
        missedCallCount: Int,
        familyNames: List<String>,
        nextMedTime: String?,
        nextMedName: String?,
        nextReminderTime: String?,
        nextReminderTitle: String?,
        medsAllDone: Boolean,
    ): LiveText? = when (key) {
        ElderGuard.ACTION_MISSED, ElderGuard.ACTION_DIAL ->
            if (missedCallCount > 0) LiveText(missedCallCount.toString(), "个未接来电，点我看") else null
        ElderGuard.ACTION_FAMILY -> {
            val names = familyNames.map { it.trim() }.filter { it.isNotEmpty() }
            when {
                names.isEmpty() -> null
                names.size == 1 -> LiveText(names.first().take(6), "点我联系家人")
                else -> LiveText(names.first().take(5) + " 等", "共 ${names.size} 位家人，点我联系")
            }
        }
        ElderGuard.ACTION_TODAY -> when {
            nextMedTime != null && nextMedName != null -> LiveText("$nextMedTime 吃药", nextMedName.take(8))
            !nextReminderTime.isNullOrBlank() && !nextReminderTitle.isNullOrBlank() ->
                LiveText("$nextReminderTime", nextReminderTitle.take(8))
            medsAllDone -> LiveText("药已服完", "今天没有漏服")
            else -> null
        }
        else -> null
    }

    /** 解析单卡尺寸覆盖 JSON（坏数据/非法值安全丢弃） */
    fun parseSpans(json: String?): Map<String, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val out = LinkedHashMap<String, Int>()
            obj.keys().forEach { k ->
                val key = k.trim()
                val v = normalizeSpanOverride(obj.optInt(k, SPAN_AUTO))
                if (key.isNotEmpty() && key.length <= 120 && v != SPAN_AUTO && out.size < 200) {
                    out[key] = v
                }
            }
            out
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun formatSpans(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.entries.take(200).forEach { (k, v) ->
            val key = k.trim()
            val sv = normalizeSpanOverride(v)
            if (key.isNotEmpty() && key.length <= 120 && sv != SPAN_AUTO) obj.put(key, sv)
        }
        return obj.toString()
    }

    /** 更新单卡尺寸覆盖（传 SPAN_AUTO 清除覆盖） */
    fun withSpanOverride(map: Map<String, Int>, key: String, span: Int): Map<String, Int> {
        val sv = normalizeSpanOverride(span)
        val next = map.toMutableMap()
        if (sv == SPAN_AUTO || key.isBlank()) next.remove(key) else next[key] = sv
        return next
    }
}
