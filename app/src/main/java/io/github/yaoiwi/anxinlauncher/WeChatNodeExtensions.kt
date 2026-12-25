package io.github.yaoiwi.anxinlauncher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast

/**
 * v0.9.0：从 WeChatCallAccessibilityService 拆出的节点工具（扩展函数）。
 * 只做「找控件 / 读文本 / 点击」的通用操作，与拨号状态机解耦，便于单独阅读与复用。
 */

    internal fun WeChatCallAccessibilityService.findAttachButton(nodes: List<AccessibilityNodeInfo>, screenH: Int): AccessibilityNodeInfo? {
        return nodes.filter { n ->
            val b = boundsOf(n)
            WeChatUiLogic.isAttachButton(n.text?.toString(), n.contentDescription?.toString()) &&
                b.top > screenH * 0.55 && b.width() > 0 && b.height() in 1..400 &&
                hasClickableSelfOrParent(n)
        }.maxByOrNull { boundsOf(it).right }
    }

    /**
     * v0.7.1：「+」认不出来时，取聊天页底部工具栏最右侧可点区域。
     * 仅在已经确认是目标聊天页后调用，减少误点。
     */
    internal fun WeChatCallAccessibilityService.findAttachFallback(nodes: List<AccessibilityNodeInfo>, screenH: Int, screenW: Int): AccessibilityNodeInfo? {
        return nodes.filter { n ->
            !isEditableNode(n) && hasClickableSelfOrParent(n) &&
                boundsOf(n).let { b ->
                    b.top > screenH * 0.72 && b.right > screenW * 0.78 &&
                        b.width() in 1..420 && b.height() in 1..420
                }
        }.maxByOrNull { val b = boundsOf(it); b.right * 10_000 + b.top }
    }

    internal fun WeChatCallAccessibilityService.findSearchEntry(nodes: List<AccessibilityNodeInfo>, screenH: Int): AccessibilityNodeInfo? {
        val exact = nodes.filter { n ->
            val b = boundsOf(n)
            WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.SEARCH_LABELS) &&
                b.top < screenH * 0.38 && b.height() in 1..400 && b.width() > 0 &&
                hasClickableSelfOrParent(n)
        }.minByOrNull { boundsOf(it).top }
        if (exact != null) return exact
        // v0.7.5：个别微信版本首页搜索栏占位文案不是精确「搜索」（如「搜索内容」「搜索聊天记录」），
        // 在页面顶部放宽为包含「搜索」；仍要求可点击，且限定在顶部条内避免误点正文。
        val screenW = resources.displayMetrics.widthPixels
        return nodes.filter { n ->
            val b = boundsOf(n)
            WeChatUiLogic.matchesSearchEntryLoose(n.text?.toString(), n.contentDescription?.toString()) &&
                b.top < screenH * 0.28 && b.height() in 1..400 &&
                b.width() in 1..(screenW * 0.92f).toInt() && hasClickableSelfOrParent(n)
        }.minByOrNull { boundsOf(it).top }
    }

    /**
     * 底部主入口已识别的**不同**标签数。只认底部窄条里的小文本节点，
     * 避免聊天消息里恰好出现「微信」「我」被当成导航栏。
     */
    internal fun WeChatCallAccessibilityService.countMainTabs(nodes: List<AccessibilityNodeInfo>, screenH: Int): Int {
        val maxTabWidth = resources.displayMetrics.widthPixels * 0.5f
        val found = HashSet<String>()
        for (n in nodes) {
            val b = boundsOf(n)
            if (b.top <= screenH * 0.70 || b.height() !in 1..400 || b.width() <= 0 || b.width() > maxTabWidth) continue
            val label = WeChatUiLogic.mainTabLabelOf(n.text?.toString())
                ?: WeChatUiLogic.mainTabLabelOf(n.contentDescription?.toString())
                ?: continue
            found.add(label)
        }
        return found.size
    }

    internal fun WeChatCallAccessibilityService.findContactsTab(nodes: List<AccessibilityNodeInfo>, screenH: Int): AccessibilityNodeInfo? {
        return nodes.filter { n ->
            val b = boundsOf(n)
            b.top > screenH * 0.72 && b.height() in 1..400 &&
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.CONTACTS_TAB_LABELS) &&
                hasClickableSelfOrParent(n)
        }.minByOrNull { boundsOf(it).top }
    }

    /** v0.7.2：页面左上角自带的返回按钮（有它才点它，绝不盲按系统返回键） */
    internal fun WeChatCallAccessibilityService.findBackButton(nodes: List<AccessibilityNodeInfo>, screenH: Int): AccessibilityNodeInfo? {
        val screenW = resources.displayMetrics.widthPixels
        return nodes.filter { n ->
            val b = boundsOf(n)
            WeChatUiLogic.isBackButton(n.text?.toString(), n.contentDescription?.toString()) &&
                b.top < screenH * 0.20 && b.left < screenW * 0.30 &&
                b.width() in 1..400 && b.height() in 1..400 && b.right > 0 && b.bottom > 0 &&
                hasClickableSelfOrParent(n)
        }.minByOrNull { val b = boundsOf(it); b.top * 10_000 + b.left }
    }

    /** 当前无障碍可感知窗口的包名摘要（丢根节点时用来判断是输入法 / 权限弹窗 / 桌面） */
    internal fun WeChatCallAccessibilityService.windowSummary(): String {
        return try {
            windows.joinToString(",") { w ->
                val pkg = try { w.root?.packageName?.toString() } catch (_: Throwable) { null }
                "t${w.type}:${pkg ?: "?"}${if (w.isActive) "*" else ""}"
            }.ifEmpty { "无" }
        } catch (_: Throwable) { "读取失败" }
    }

    internal fun WeChatCallAccessibilityService.regionLabels(
        nodes: List<AccessibilityNodeInfo>,
        screenH: Int,
        fromFrac: Float,
        toFrac: Float,
        limit: Int,
    ): String {
        val out = LinkedHashSet<String>()
        for (n in nodes) {
            val label = n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: continue
            val b = boundsOf(n)
            if (b.top < screenH * fromFrac || b.top > screenH * toFrac) continue
            out.add("${label.replace("\n", " ").take(16)}@${b.left},${b.top},${b.width()}x${b.height()}")
            if (out.size >= limit) break
        }
        return out.joinToString(", ")
    }

    internal fun WeChatCallAccessibilityService.isEditableNode(n: AccessibilityNodeInfo): Boolean =
        n.isEditable || n.className?.toString()?.contains("EditText") == true

    internal data class ContactRowPick(val node: AccessibilityNodeInfo?, val blocked: Boolean)

    /** v0.7.4：在搜索结果页按分区挑选联系人；非搜索页（通讯录/会话列表）保持取最靠上 */
    internal fun WeChatCallAccessibilityService.pickContactRow(
        rows: List<AccessibilityNodeInfo>,
        nodes: List<AccessibilityNodeInfo>,
        screenH: Int,
        useSections: Boolean,
    ): ContactRowPick? {
        if (rows.isEmpty()) return null
        if (!useSections) return ContactRowPick(rows.minByOrNull { boundsOf(it).top }, false)
        val sections = collectSectionMarkers(nodes, screenH)
        val candidates = rows.map { n ->
            val top = boundsOf(n).top
            WeChatUiLogic.ContactCandidate(top, sections.lastOrNull { it.first <= top }?.second) to n
        }
        val idx = WeChatUiLogic.chooseContactCandidateIndex(candidates.map { it.first })
        return if (idx != null) ContactRowPick(candidates[idx].second, false)
        else ContactRowPick(null, true)
    }

    /** v0.7.4：搜索页的分区标题（联系人 / 聊天记录 / 群聊…）及其顶边位置，按从上到下排序 */
    internal fun WeChatCallAccessibilityService.collectSectionMarkers(nodes: List<AccessibilityNodeInfo>, screenH: Int): List<Pair<Int, String>> {
        val markers = ArrayList<Pair<Int, String>>()
        for (n in nodes) {
            if (isEditableNode(n)) continue
            val rawText = n.text?.toString()
            val rawDesc = n.contentDescription?.toString()
            if (rawText.isNullOrBlank() && rawDesc.isNullOrBlank()) continue
            // 分区标题是短文案，先做廉价的长度预筛
            if ((rawText?.length ?: 0) > 12 && (rawDesc?.length ?: 0) > 12) continue
            val b = boundsOf(n)
            if (b.top < 0 || b.top > screenH * 0.95 || b.height() !in 1..260 || b.width() <= 0) continue
            // 标题不是可点条目；同名联系人行是可点的，借此区分
            if (hasClickableSelfOrParent(n)) continue
            val kind = WeChatUiLogic.sectionKindOf(rawText)
                ?: WeChatUiLogic.sectionKindOf(rawDesc)
                ?: continue
            markers.add(b.top to kind)
        }
        return markers.sortedBy { it.first }
    }

    internal fun WeChatCallAccessibilityService.findContactRows(
        nodes: List<AccessibilityNodeInfo>,
        targetName: String,
        screenH: Int,
    ): List<AccessibilityNodeInfo> {
        return nodes.filter { n ->
            !isEditableNode(n) &&
                (WeChatUiLogic.matchesContactName(n.text?.toString(), targetName) ||
                    WeChatUiLogic.matchesContactName(n.contentDescription?.toString(), targetName)) &&
                boundsOf(n).let { b ->
                    b.height() in 1..400 && b.width() > 0 &&
                        b.top > screenH * 0.09 && b.top < screenH * 0.90
                } && hasClickableSelfOrParent(n)
        }.sortedBy { boundsOf(it).top }
    }

    internal fun WeChatCallAccessibilityService.hasClickableSelfOrParent(n: AccessibilityNodeInfo): Boolean =
        clickableAncestor(n) != null

    internal fun WeChatCallAccessibilityService.clickableAncestor(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = n
        var depth = 0
        while (cur != null && depth < 10) {
            if (cur.isClickable) return cur
            val p = try { cur.parent } catch (_: Throwable) { null }
            if (cur !== n) recycleQuietly(cur)
            cur = p
            depth++
        }
        recycleQuietly(cur?.takeIf { it !== n })
        return null
    }

    internal fun WeChatCallAccessibilityService.clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 10) {
            if (cur.isClickable) {
                val ok = try {
                    cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } catch (_: Throwable) { false }
                if (ok) {
                    if (cur !== node) recycleQuietly(cur)
                    return true
                }
            }
            val p = try { cur.parent } catch (_: Throwable) { null }
            if (cur !== node) recycleQuietly(cur)
            cur = p
            depth++
        }
        if (cur !== node) recycleQuietly(cur)
        val fallback = try { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) } catch (_: Throwable) { false }
        if (fallback) return true
        // v0.7.4（参考 MoreTalk）：个别微信控件对 ACTION_CLICK 无响应，改用无障碍手势点击控件中心兜底
        return tapCenter(boundsOf(node))
    }

    /**
     * v0.7.4：手势点击节点中心。只在节点点击明确失败后调用，坐标来自已校验过的控件区域，不使用固定坐标。
     */
    internal fun WeChatCallAccessibilityService.tapCenter(rect: Rect): Boolean {
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val dm = resources.displayMetrics
        val x = rect.centerX().coerceIn(1, maxOf(1, dm.widthPixels - 2)).toFloat()
        val y = rect.centerY().coerceIn(1, maxOf(1, dm.heightPixels - 2)).toFloat()
        return try {
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + 1f, y)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
                .build()
            val ok = dispatchGesture(gesture, null, null)
            ElderLog.log(applicationContext, "WX", "节点 ACTION_CLICK 无响应，改手势点击中心($x,$y) ok=$ok")
            ok
        } catch (_: Throwable) { false }
    }

    internal fun WeChatCallAccessibilityService.boundsOf(n: AccessibilityNodeInfo): Rect {
        val r = Rect()
        return try { n.getBoundsInScreen(r); r } catch (_: Throwable) { r }
    }

    @Suppress("DEPRECATION")
    internal fun WeChatCallAccessibilityService.recycleQuietly(n: AccessibilityNodeInfo?) {
        try { n?.recycle() } catch (_: Throwable) {}
    }

    internal fun WeChatCallAccessibilityService.collectNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 60 || out.size >= 5000) return
        out.add(node)
        val count = try { node.childCount } catch (_: Throwable) { 0 }
        for (i in 0 until count) {
            val child = try { node.getChild(i) } catch (_: Throwable) { null }
            if (child != null) collectNodes(child, out, depth + 1)
        }
    }
