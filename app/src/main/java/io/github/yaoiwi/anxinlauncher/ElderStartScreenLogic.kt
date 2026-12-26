package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject

/**
 * v0.14.1「Windows 开始屏幕 + 动态磁贴」纯逻辑：
 * - 基准网格为 4 列，但混排用 **2D 紧凑装箱（x/y 坐标 + 宽高格数）**，不再用行高统一的 LazyVerticalGrid：
 *   - 小方：1 列宽 × 1 格高（约 1/4 行宽的小正方形）；
 *   - 宽条：2 列宽 × 1 格高（半行宽的横向长条，宽高比约 2:1）；
 *   - 大方块：2 列宽 × 2 格高（半行宽的大正方形）。
 * - 大方块左边、小方/宽条右边可以上下错位紧挨着排（例如 1 块大方块旁正好塞 4 块小方或 2 块宽条），真正像 Windows 开始屏幕；
 * - 统一大磁贴：全部按 2×2 排（每行恰好两块等大正方形）；
 * - 动态磁贴在「上半区」错峰慢速轮播（默认关闭，可在设置开启）；底部名称区不参与轮播，永远固定；全部本地数据，不联网。
 */
object ElderStartScreenLogic {

    /** 磁贴大小模式：0 统一大磁贴（默认） / 1 大小混排 */
    const val SIZE_UNIFORM = 0
    const val SIZE_MIXED = 1

    /** 单卡尺寸覆盖：0 自动（按用途分配）/ 1 小方 / 2 宽条 / 3 大方块 */
    const val SPAN_AUTO = 0
    const val SPAN_SMALL = 1
    const val SPAN_WIDE = 2
    const val SPAN_LARGE = 3

    const val GRID_COLUMNS = 4
    const val GAP_DP = 6f

    /** 桌面未放「家人」卡时，末尾补一张家人宽条用的内部占位 key（不存进用户磁贴列表） */
    const val FALLBACK_FAMILY_KEY = "@start/family_fallback"

    /** v0.15.6：所有主题去掉底部「家人」大按钮后，若磁贴列表不含「家人」则在网格末尾兜底补一张，保证能进家人页（幂等） */
    fun ensureFamilyTile(tiles: List<String>): List<String> =
        if (ElderGuard.ACTION_FAMILY in tiles || FALLBACK_FAMILY_KEY in tiles) tiles
        else tiles + FALLBACK_FAMILY_KEY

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

    fun sizeModeLabel(mode: Int): String =
        if (normalizeSizeMode(mode) == SIZE_MIXED) "大小混排" else "统一大磁贴"

    fun spanLabel(span: Int): String = when (normalizeSpanOverride(span)) {
        SPAN_SMALL -> "小方"
        SPAN_WIDE -> "宽条"
        SPAN_LARGE -> "大方块"
        else -> "自动"
    }

    /** 宽×高（单位：基准格） */
    fun gridSpanOf(resolvedSpan: Int): Pair<Int, Int> = when (resolvedSpan) {
        SPAN_WIDE -> 2 to 1
        SPAN_LARGE -> 2 to 2
        else -> 1 to 1
    }

    /** 大小混排下按用途给的默认尺寸（未做单卡覆盖时）：大块与小块错落搭配，开箱就是拼图 */
    fun defaultSpanFor(key: String): Int = when {
        key == ElderGuard.ACTION_DIAL || key == ElderGuard.ACTION_FAMILY ||
            key == ElderGuard.ACTION_TODAY || key == "com.tencent.mm" -> SPAN_LARGE
        key == FALLBACK_FAMILY_KEY || key == ElderGuard.ACTION_MISSED ||
            key == ElderGuard.ACTION_DIALPAD || key == ElderGuard.ACTION_WX_CALL ||
            key == "com.eg.android.AlipayGphone" ||
            ElderGuard.isLegacyWxTile(key) || ElderGuard.wxPersonTarget(key) != null ||
            ElderGuard.callPersonPhone(key) != null || ElderGuard.isQrAction(key) -> SPAN_WIDE
        else -> SPAN_SMALL
    }

    data class Placement(
        val key: String,
        val resolvedSpan: Int,
        val col: Int,
        val row: Int,
        val spanCols: Int,
        val spanRows: Int,
    ) {
        val spanW: Int get() = spanCols
    }

    /** 带屏幕坐标的成品矩形（单位 dp，可直接交给自定义 Layout 摆放） */
    data class PlacedBox(
        val key: String,
        val resolvedSpan: Int,
        val spanCols: Int,
        val spanRows: Int,
        val xDp: Float,
        val yDp: Float,
        val widthDp: Float,
        val heightDp: Float,
    )

    fun resolvedSpanFor(
        key: String,
        sizeMode: Int,
        overrides: Map<String, Int>,
        labelLengths: Map<String, Int>,
        fontTier: Int,
    ): Int {
        if (normalizeSizeMode(sizeMode) == SIZE_UNIFORM) return SPAN_LARGE
        val ov = normalizeSpanOverride(overrides[key] ?: SPAN_AUTO)
        if (ov != SPAN_AUTO) return ov // 用户手动指定的小方/宽条/大方块一律尊重，不偷偷改尺寸
        var s = defaultSpanFor(key)
        val len = labelLengths[key] ?: 4
        // 只把「自动分配的小方」升为半行宽条（2×1），绝不升成占满整行的长条
        if (s == SPAN_SMALL && (len > 4 || fontTier >= 2)) s = SPAN_WIDE
        return s
    }

    /**
     * 2D 紧凑装箱：按卡片原顺序依次找「最靠上、其次最靠左」能放下的空位。
     * 允许后续小方回填前面大方块旁边的空隙，因此会出现真正左右并排、高低错落的 Windows 拼图，
     * 且任意两块矩形绝不重叠、绝不超出 4 列。
     */
    fun placements(
        keys: List<String>,
        sizeMode: Int,
        overrides: Map<String, Int> = emptyMap(),
        labelLengths: Map<String, Int> = emptyMap(),
        fontTier: Int = 0,
    ): List<Placement> {
        if (keys.isEmpty()) return emptyList()
        val uniform = normalizeSizeMode(sizeMode) == SIZE_UNIFORM
        val occupied = ArrayList<BooleanArray>()

        fun ensureRows(count: Int) {
            while (occupied.size < count) occupied.add(BooleanArray(GRID_COLUMNS))
        }

        fun fits(x: Int, y: Int, w: Int, h: Int): Boolean {
            if (x < 0 || y < 0 || w <= 0 || h <= 0 || x + w > GRID_COLUMNS) return false
            ensureRows(y + h)
            for (r in y until y + h) {
                for (c in x until x + w) {
                    if (occupied[r][c]) return false
                }
            }
            return true
        }

        val out = ArrayList<Placement>(keys.size)
        for (key in keys) {
            val span = resolvedSpanFor(key, sizeMode, overrides, labelLengths, fontTier)
            val (w, h) = if (uniform) (2 to 2) else gridSpanOf(span)
            val maxSearchRow = (out.size + 2) * 2
            var px = 0
            var py = -1
            outer@ for (y in 0..maxSearchRow) {
                for (x in 0..(GRID_COLUMNS - w)) {
                    if (fits(x, y, w, h)) {
                        px = x
                        py = y
                        break@outer
                    }
                }
            }
            if (py < 0) py = (out.lastOrNull()?.row ?: 0) + 4
            ensureRows(py + h)
            for (r in py until py + h) for (c in px until px + w) occupied[r][c] = true
            out.add(Placement(key = key, resolvedSpan = span, col = px, row = py, spanCols = w, spanRows = h))
        }
        return out
    }

    /** 基准格宽（dp）：4 列减去 3 条缝隙平分 */
    fun cellWidthDp(containerWidthDp: Float, gapDp: Float = GAP_DP, columns: Int = GRID_COLUMNS): Float {
        val cols = columns.coerceAtLeast(1)
        val raw = (containerWidthDp - (cols - 1) * gapDp) / cols
        return if (raw.isFinite() && raw >= 40f) raw else 60f
    }

    fun spanWidthDp(spanCols: Int, cellWidthDp: Float, gapDp: Float = GAP_DP): Float =
        spanCols * cellWidthDp + (spanCols - 1).coerceAtLeast(0) * gapDp

    fun spanHeightDp(spanRows: Int, cellWidthDp: Float, gapDp: Float = GAP_DP): Float =
        spanRows * cellWidthDp + (spanRows - 1).coerceAtLeast(0) * gapDp

    /** 把排布结果换算成每块磁贴在屏幕上的精确矩形（dp）与整块内容总高 */
    fun layoutBoxes(
        keys: List<String>,
        sizeMode: Int,
        overrides: Map<String, Int> = emptyMap(),
        labelLengths: Map<String, Int> = emptyMap(),
        fontTier: Int = 0,
        containerWidthDp: Float,
        gapDp: Float = GAP_DP,
    ): Pair<List<PlacedBox>, Float> {
        val cell = cellWidthDp(containerWidthDp, gapDp)
        val p = placements(keys, sizeMode, overrides, labelLengths, fontTier)
        val boxes = p.map { item ->
            PlacedBox(
                key = item.key,
                resolvedSpan = item.resolvedSpan,
                spanCols = item.spanCols,
                spanRows = item.spanRows,
                xDp = item.col * (cell + gapDp),
                yDp = item.row * (cell + gapDp),
                widthDp = spanWidthDp(item.spanCols, cell, gapDp),
                heightDp = spanHeightDp(item.spanRows, cell, gapDp),
            )
        }
        val totalH = boxes.maxOfOrNull { it.yDp + it.heightDp } ?: 0f
        return boxes to totalH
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

    /** v0.15.6：整体替换覆盖表前的清洗（trim key、规范化尺寸、剔除自动/0 覆盖与空白 key） */
    fun sanitizeSpans(map: Map<String, Int>): Map<String, Int> {
        val clean = LinkedHashMap<String, Int>()
        for ((k, v) in map) {
            val key = k.trim()
            val sv = normalizeSpanOverride(v)
            if (key.isNotEmpty() && key.length <= 120 && sv != SPAN_AUTO) clean[key] = sv
        }
        return clean
    }

    /** 更新单卡尺寸覆盖（传 SPAN_AUTO 清除覆盖） */
    fun withSpanOverride(map: Map<String, Int>, key: String, span: Int): Map<String, Int> {
        val sv = normalizeSpanOverride(span)
        val next = map.toMutableMap()
        if (sv == SPAN_AUTO || key.isBlank()) next.remove(key) else next[key] = sv
        return next
    }

    // —— v0.15.1：开始屏幕顶部「大时间 + 天气 + 设置」自适应宽度规格（纯逻辑） ——

    data class StartHeaderSpec(
        val timeSp: Float,
        val weatherPrimarySp: Float,
        val weatherRangeSp: Float,
        /** true = 天气主行去空格（如「2°晴」） */
        val compactWeatherText: Boolean,
        /** true = 只显示一行温度天气（隐藏最低~最高行），给极窄屏/特大字体让位 */
        val hideWeatherRange: Boolean,
        /** 天气块最大宽度（dp），超过也不挤占右侧「设置」按钮 */
        val weatherMaxWidthDp: Int,
    )

    /**
     * 按可用宽度（扣掉左右内边距后）与系统字体缩放系数计算时间/天气字号与宽度上限。
     * 三档：宽松（44sp + 双行天气）→ 偏紧（40sp + 较小双行天气）→ 极窄/特大字体（36sp + 紧凑单行天气）。
     */
    fun startHeaderSpec(availableWidthDp: Int, fontScale: Float, hasWeather: Boolean): StartHeaderSpec {
        val scale = fontScale.coerceIn(0.8f, 2.0f)
        if (!hasWeather) {
            return StartHeaderSpec(
                timeSp = if (availableWidthDp < 280 || scale >= 1.4f) 42f else 50f,
                weatherPrimarySp = 20f,
                weatherRangeSp = 13f,
                compactWeatherText = false,
                hideWeatherRange = true,
                weatherMaxWidthDp = 0,
            )
        }
        return when {
            availableWidthDp >= 350 && scale < 1.2f -> StartHeaderSpec(
                timeSp = 44f, weatherPrimarySp = 23f, weatherRangeSp = 14f,
                compactWeatherText = false, hideWeatherRange = false, weatherMaxWidthDp = 132,
            )
            availableWidthDp >= 315 && scale < 1.4f -> StartHeaderSpec(
                timeSp = 40f, weatherPrimarySp = 20f, weatherRangeSp = 13f,
                compactWeatherText = false, hideWeatherRange = false, weatherMaxWidthDp = 112,
            )
            else -> {
                // 特大字体下连续微调时间字号，确保 时间 + 天气上限(80dp) + 设置按钮(46dp) 不超过可用宽
                val rawTimeSp = (availableWidthDp - 80f - 46f) / (2.7f * scale)
                val fittedTimeSp = (kotlin.math.floor(rawTimeSp * 2f) / 2f).coerceIn(28f, 36f)
                StartHeaderSpec(
                    timeSp = fittedTimeSp, weatherPrimarySp = 17f, weatherRangeSp = 12f,
                    compactWeatherText = true, hideWeatherRange = true, weatherMaxWidthDp = 80,
                )
            }
        }
    }


    /**
     * v0.15.3：首屏底部「露出下一行半截」视口高度微调（纯函数，单位均为 dp）。
     * [rowBounds] 为内容坐标系里每一行的 (top, bottom) 列表（升序）。仅在确有超出屏幕的内容时微调；
     * 若当前视口底边本就已自然露出 22%~86% 的下一行则保持原高度（不产生多余空隙）。
     */
    fun peekViewportHeightDp(viewportDp: Float, rowBounds: List<Pair<Float, Float>>): Float {
        if (viewportDp <= 0f || rowBounds.isEmpty()) return viewportDp
        val sorted = rowBounds.sortedBy { it.first }
        if (sorted.last().second <= viewportDp + 1f) return viewportDp
        val cut = sorted.firstOrNull { it.second > viewportDp } ?: return viewportDp
        val rowH = (cut.second - cut.first).coerceAtLeast(1f)
        val rem = viewportDp - cut.first
        return when {
            rem in (0.22f * rowH)..(0.86f * rowH) -> viewportDp
            rem < 0.22f * rowH -> {
                val prevBottom = sorted.filter { it.second <= cut.first + 0.5f }.maxOfOrNull { it.second }
                if (prevBottom != null && prevBottom > viewportDp * 0.4f) prevBottom else viewportDp
            }
            else -> (cut.first + 0.55f * rowH).coerceIn(viewportDp * 0.45f, viewportDp)
        }
    }

    /**
     * v0.15.4：把二维混排磁贴的纵向跨度合并成互不重叠的水平带 (top, bottom)。
     * 2D 拼图同一 y 坐标可能同时有 2×1 宽条和 2×2 大方块，且小方会回填在大方块下方右侧；
     * 若简单按 yDp 分组会得到互相嵌套的 (top, bottom)，导致 peek 高度把大片已可见区域误判为被截断行。
     */
    fun overlapBands(bounds: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val clean = bounds.filter { (s, e) ->
            s.isFinite() && e.isFinite() && e > s
        }.sortedBy { it.first }
        if (clean.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Float, Float>>(clean.size)
        var curStart = clean.first().first
        var curEnd = clean.first().second
        for (i in 1 until clean.size) {
            val (s, e) = clean[i]
            if (s < curEnd - 0.5f) {
                if (e > curEnd) curEnd = e
            } else {
                out.add(curStart to curEnd)
                curStart = s
                curEnd = e
            }
        }
        out.add(curStart to curEnd)
        return out
    }

    /** 直接由拼图 PlacedBox 列表生成互不重叠的行带（按 top 升序） */
    fun verticalBands(boxes: List<PlacedBox>): List<Pair<Float, Float>> =
        overlapBands(boxes.map { it.yDp to (it.yDp + it.heightDp) })

    /**
     * v0.15.4：非 Windows 主题头部时钟字号（不与右侧天气块重叠）。
     * 宽屏保持基础字号（特大档 58sp），窄屏或系统特大字体时按可用宽度收敛，最低 28sp。
     */
    fun nonWindowsClockSp(
        clockBaseSp: Int,
        availableWidthDp: Int,
        fontScale: Float,
        hasWeather: Boolean,
    ): Float {
        val scale = fontScale.coerceIn(0.8f, 2.0f)
        val weatherReserve = if (hasWeather) 108f else 0f
        val clockBudget = availableWidthDp.toFloat() - weatherReserve - 4f
        if (clockBudget <= 80f) return 28f
        // "00:00" 粗体字符宽约 2.75em
        val fitSp = clockBudget / (2.75f * scale)
        return minOf(clockBaseSp.toFloat(), fitSp).coerceIn(28f, clockBaseSp.toFloat())
    }

}
