package io.github.yaoiwi.anxinlauncher

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * 可选的「微信通话助手」无障碍服务：只在老人/子女点击卡片后被显式启动，用于在 WeChat 前台界面完成：
 *   找到联系人（优先点可见会话，找不到再进「通讯录 / 搜索」输入名字）→ 进入聊天 → 点「+」
 *   → 点「视频通话 / 语音通话」（新版微信语音在「视频通话」弹层里会自动二次点选）。
 *
 * 安全边界：
 *  - 绝不在后台自己拨号：必须由界面层显式调用 [startCall]；
 *  - 绝不点击「挂断 / 取消 / 接听」，检测到通话页特征后立即停止自动化并交还用户；
 *  - 用户按 Home / 返回离开微信超过约 3 秒，或总时长超过 30 秒，立即取消；
 *  - 不读取、不保存、不上传任何聊天内容；节点树只在内存里即时查找按钮。
 */
class WeChatCallAccessibilityService : AccessibilityService() {

    private class Task(
        val name: String,
        val mode: WeChatCallMode,
        val startedAt: Long,
        var phase: Int = 0,               // 0 = 找联系人并进聊天；1 = 在聊天页点 + 与菜单
        var phaseStartedAt: Long = startedAt,
        var clickedContactsTab: Boolean = false,
        var openedVideoEntry: Boolean = false,
        var lastSearchQuery: String = "",
        var lastSearchAt: Long = 0L,
        var lastClickAt: Long = 0L,
        var lastClickRect: String = "",
        var sameClickCount: Int = 0,
        var recoveryCount: Int = 0,
        var leftWeChatSince: Long = 0L,
        var clickedCallEntry: Boolean = false,
    )

    private class QrTask(
        val key: String,
        val pkg: String,
        val startedAt: Long,
        var phase: Int = 0,
        var phaseStartedAt: Long = startedAt,
        var lastClickAt: Long = 0L,
        var lastClickSig: String = "",
        var sameClickCount: Int = 0,
        var leftPkgSince: Long = 0L,
    )

    private val handler = Handler(Looper.getMainLooper())
    private var task: Task? = null
    @Volatile private var qrTask: QrTask? = null

    // —— v0.4.1 来电自动接听（默认关闭；设置里开启后由这里常驻观察微信前台界面） ——
    @Volatile private var autoAnswerEnabled: Boolean = false
    @Volatile private var lastAnswerAt: Long = 0L
    @Volatile private var familyNamesCache: List<String> = emptyList()
    @Volatile private var familyNamesLoadedAt: Long = 0L

    private val watcher = object : Runnable {
        override fun run() {
            if (autoAnswerEnabled) {
                try { tickAutoAnswer() } catch (_: Throwable) { /* 界面切换瞬间节点回收，等下一轮 */ }
                handler.postDelayed(this, WATCHER_TICK_MS)
            }
        }
    }

    /** 设置页开关调这里：运行中的服务实例立即生效，无需重新开关无障碍 */
    fun setAutoAnswer(on: Boolean) {
        autoAnswerEnabled = on
        if (on) {
            handler.removeCallbacks(watcher)
            handler.postDelayed(watcher, WATCHER_TICK_MS)
        } else {
            handler.removeCallbacks(watcher)
        }
    }

    private fun tickAutoAnswer() {
        // 正在执行「主动拨打」任务时让路，不观察来电
        if (task != null) return
        val now = SystemClock.uptimeMillis()
        if (now - lastAnswerAt < WeChatUiLogic.AUTO_ANSWER_COOLDOWN_MS) return

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != WeChatCallLauncher.PKG) return
        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            collectNodes(root, nodes, 0)
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
                n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
            }
            val names = loadFamilyNames(now)
            if (!WeChatUiLogic.shouldAutoAnswer(texts, names)) return

            // 找到可点击的「接听」节点（text 或 contentDescription 精确匹配）
            val answer = nodes.firstOrNull { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.ANSWER_LABELS) &&
                    hasClickableSelfOrParent(n)
            } ?: return
            val matchedName = texts.firstOrNull { t -> names.any { it == t.trim() } } ?: "家人"
            if (clickNodeOrParent(answer)) {
                lastAnswerAt = SystemClock.uptimeMillis()
                Toast.makeText(
                    applicationContext,
                    "已自动接听「$matchedName」的微信来电（仅限家人列表）",
                    Toast.LENGTH_LONG,
                ).show()
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

    /** 家人微信备注名/姓名缓存：10 秒刷新一次，避免每 800ms 读一次存储 */
    private fun loadFamilyNames(now: Long): List<String> {
        if (familyNamesLoadedAt > 0L && now - familyNamesLoadedAt < 10_000L) return familyNamesCache
        familyNamesCache = try {
            ElderFamilyStore(applicationContext).load().map { ElderFamily.wechatSearchName(it) }
        } catch (_: Throwable) { emptyList() }
        familyNamesLoadedAt = now
        return familyNamesCache
    }

    private val ticker = object : Runnable {
        override fun run() {
            val t = task ?: return
            try {
                tick(t)
            } catch (_: Throwable) { /* 节点在界面切换中被回收等情况忽略，等下一轮 */ }
            if (task != null) handler.postDelayed(this, TICK_MS)
        }
    }

    private val qrTicker = object : Runnable {
        override fun run() {
            val t = qrTask ?: return
            try {
                tickQr(t)
            } catch (_: Throwable) { /* 页面切换瞬间节点回收 */ }
            if (qrTask != null) handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        setAutoAnswer(try { ElderPrefs(applicationContext).wxAutoAnswer } catch (_: Throwable) { false })
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        stopInternal()
        // 服务被系统回收时同步停掉来电观察；下次连接 onServiceConnected 会按设置重开
        autoAnswerEnabled = false
        handler.removeCallbacks(watcher)
        super.onDestroy()
    }

    override fun onInterrupt() {
        stopInternal()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 步骤推进由 Handler 定时器驱动，避免窗口动画期间的事件风暴触发连点
    }

    fun startCall(name: String, mode: WeChatCallMode) {
        stopInternal()
        val now = SystemClock.uptimeMillis()
        task = Task(name = name.trim(), mode = mode, startedAt = now)
        WeChatCallLauncher.openWeChatHome(applicationContext)
        handler.postDelayed(ticker, FIRST_DELAY_MS)
    }

    /** v0.5.0：启动微信/支付宝收款码或扫一扫的自动点按（由 ElderQrLauncher 先拉起应用或 URI） */
    fun startQr(key: String) {
        stopInternal()
        val pkg = ElderQrUiLogic.packageOf(key) ?: return
        val now = SystemClock.uptimeMillis()
        qrTask = QrTask(key = key, pkg = pkg, startedAt = now)
        handler.postDelayed(qrTicker, FIRST_DELAY_MS)
    }

    private fun stopInternal() {
        task = null
        qrTask = null
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(qrTicker)
    }

    private fun finish(message: String, longToast: Boolean = true) {
        stopInternal()
        Toast.makeText(
            applicationContext,
            message,
            if (longToast) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
        ).show()
    }

    /** v0.5.0：收款码/扫一扫步骤推进——只点正向入口，不碰支付确认/转账等按钮 */
    private fun tickQr(t: QrTask) {
        val now = SystemClock.uptimeMillis()
        if (now - t.startedAt > QR_TIMEOUT_MS) {
            finish("自动打开超时，已停在当前页面，请按屏幕提示手动操作")
            return
        }
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != t.pkg) {
            if (t.leftPkgSince == 0L) t.leftPkgSince = now
            else if (now - t.leftPkgSince > LEAVE_CANCEL_MS) finish("已离开应用，自动操作已取消")
            return
        }
        t.leftPkgSince = 0L

        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            collectNodes(root, nodes, 0)
            val labels = HashSet<String>()
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) { labels.add(text); texts.add(text) }
                if (!desc.isNullOrEmpty()) { labels.add(desc); texts.add(desc) }
            }
            if (ElderQrUiLogic.isAtTarget(t.key, texts)) {
                finish(ElderQrUiLogic.successMessage(t.key))
                return
            }
            if (t.phase >= ElderQrUiLogic.stepCount(t.key)) {
                if (now - t.phaseStartedAt > 3_000L) finish(ElderQrUiLogic.successMessage(t.key))
                return
            }
            val step = ElderQrUiLogic.chooseStep(t.key, t.phase, labels)
            if (step != null) {
                val target = nodes.filter { n ->
                    WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf(step)) &&
                        hasClickableSelfOrParent(n)
                }.minByOrNull { boundsOf(it).top }
                if (target != null && now - t.lastClickAt >= 1_000L) {
                    val sig = "qr:$step:${boundsOf(target).toShortString()}"
                    t.sameClickCount = if (sig == t.lastClickSig) t.sameClickCount + 1 else 1
                    t.lastClickSig = sig
                    if (t.sameClickCount >= 3) {
                        finish("没能自动打开「${step}」，请在${if (t.pkg == ElderQrUiLogic.WECHAT_PKG) "微信" else "支付宝"}里手动点一下")
                        return
                    }
                    if (clickNodeOrParent(target)) {
                        t.lastClickAt = now
                        t.phase++
                        t.phaseStartedAt = now
                        if (t.phase >= ElderQrUiLogic.stepCount(t.key)) {
                            handler.postDelayed({
                                if (qrTask === t) finish(ElderQrUiLogic.successMessage(t.key))
                            }, 900L)
                        }
                        return
                    }
                }
                return
            }
            // 微信首页若没有「扫一扫」入口，稍等后尝试点「+」展开附件面板
            if (t.key == ElderGuard.ACTION_WX_SCAN && t.phase == 0 && now - t.phaseStartedAt > 2_000L) {
                t.phase = 1
                t.phaseStartedAt = now
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

    private fun tick(t: Task) {
        val now = SystemClock.uptimeMillis()
        if (now - t.startedAt > TIMEOUT_MS) {
            finish("自动操作超时，已停在当前页面，可手动点微信「+」继续")
            return
        }

        val root = rootInActiveWindow ?: return
        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            if (root.packageName?.toString() != WeChatCallLauncher.PKG) {
                if (t.leftWeChatSince == 0L) t.leftWeChatSince = now
                else if (now - t.leftWeChatSince > LEAVE_CANCEL_MS) finish("已离开微信，自动拨打已取消")
                return
            }
            t.leftWeChatSince = 0L
            collectNodes(root, nodes, 0)

            val labels = HashSet<String>()
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) {
                    labels.add(text)
                    texts.add(text)
                }
                if (!desc.isNullOrEmpty()) {
                    labels.add(desc)
                    texts.add(desc)
                }
            }

            if (t.phase == PHASE_FIND_CONTACT) {
                tickFindContact(t, nodes, labels, now)
            } else {
                tickMenu(t, nodes, labels, texts, now)
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

    private fun tickFindContact(
        t: Task,
        nodes: List<AccessibilityNodeInfo>,
        labels: Set<String>,
        now: Long,
    ) {
        val h = resources.displayMetrics.heightPixels
        val attachBtn = findAttachButton(nodes)
        val titleMatch = nodes.firstOrNull { n ->
            n.text?.toString()?.trim() == t.name && boundsOf(n).let { it.top < h * 0.2 && it.height() < 260 }
        }
        val editable = nodes.firstOrNull { isEditableNode(it) }

        // 已进入目标聊天页：点「+」打开附件面板
        if (attachBtn != null && titleMatch != null) {
            if (now - t.lastClickAt >= 1_000L && clickNodeOrParent(attachBtn)) {
                t.lastClickAt = now
                t.phase = PHASE_MENU
                t.phaseStartedAt = now
                t.lastClickRect = ""
                t.sameClickCount = 0
            }
            return
        }

        // 搜索框已出现：输入目标微信名（只输一次，等结果稳定后由下面的精确匹配点选）
        if (editable != null) {
            if (t.lastSearchQuery != t.name) {
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t.name)
                }
                if (editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                    t.lastSearchQuery = t.name
                    t.lastSearchAt = now
                    t.lastClickAt = now
                    return
                }
            } else if (now - t.lastSearchAt < 1_300L) {
                return
            }
        }

        // 优先点当前屏幕可见的「联系人姓名」行（会话列表 / 通讯录 / 搜索结果通用）
        val candidate = findContactRow(nodes, t.name, h, t.lastSearchQuery == t.name)
        if (candidate != null && now - t.lastClickAt >= 1_000L) {
            val rect = boundsOf(candidate)
            val sig = rect.toShortString()
            t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
            t.lastClickRect = sig
            if (t.sameClickCount >= 4) {
                finish("点不开「${t.name}」的聊天，请手动进入微信聊天后点「+」拨号")
                return
            }
            if (clickNodeOrParent(candidate)) {
                t.lastClickAt = now
                return
            }
        }

        // 还没进入搜索页且当前也没点到目标：先切到「通讯录」，再点顶部「搜索」
        if (editable == null && now - t.lastClickAt >= 1_200L) {
            if (!t.clickedContactsTab) {
                val tab = nodes.firstOrNull { n ->
                    WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.CONTACTS_TAB_LABELS) &&
                        boundsOf(n).let { it.top > h * 0.35 && it.height() < 300 } && hasClickableSelfOrParent(n)
                }
                if (tab != null && clickNodeOrParent(tab)) {
                    t.clickedContactsTab = true
                    t.lastClickAt = now
                    return
                }
                t.clickedContactsTab = true
            }
            val searchBtn = nodes.firstOrNull { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.SEARCH_LABELS) &&
                    boundsOf(n).let { it.top < h * 0.3 } && hasClickableSelfOrParent(n)
            }
            if (searchBtn != null && clickNodeOrParent(searchBtn)) {
                t.lastClickAt = now
                return
            }
        }

        // 已经搜过名字但 12 秒仍没有匹配联系人：明确告知名字可能不一致
        if (t.lastSearchQuery == t.name && now - t.lastSearchAt > 12_000L) {
            finish("微信里没找到「${t.name}」，请子女在「管理家人」里核对微信备注名")
        }
    }

    private fun tickMenu(
        t: Task,
        nodes: List<AccessibilityNodeInfo>,
        labels: Set<String>,
        texts: List<String>,
        now: Long,
    ) {
        // 通话已建立/呼叫中：立即停手，把挂断/接听完全留给老人
        if (t.clickedCallEntry && WeChatUiLogic.isInCall(texts)) {
            finish("正在呼叫「${t.name}」，请留意接听提醒", longToast = false)
            return
        }

        val menuLabel = WeChatUiLogic.chooseCallMenuLabel(labels, t.mode.isVoice, t.openedVideoEntry)
        if (menuLabel != null) {
            if (now - t.lastClickAt < 1_100L) return
            val h = resources.displayMetrics.heightPixels
            // 同名项同时存在时（面板项与弹出菜单项），弹出的二级菜单更靠上，优先取靠上的那个
            val target = nodes.filter { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf(menuLabel)) &&
                    boundsOf(n).let { it.top > h * 0.3 && it.height() in 1..700 } && hasClickableSelfOrParent(n)
            }.minByOrNull { boundsOf(it).top }

            if (target != null) {
                val rect = boundsOf(target)
                val sig = "menu:$menuLabel:${rect.toShortString()}"
                t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
                t.lastClickRect = sig
                if (t.sameClickCount >= 4) {
                    if (!recoverFromStuck(t)) return
                    return
                }
                if (clickNodeOrParent(target)) {
                    t.lastClickAt = now
                    t.clickedCallEntry = true
                    if (menuLabel == "视频通话" && t.mode.isVoice) t.openedVideoEntry = true
                    return
                }
            }
            return
        }

        val panelOpen = WeChatUiLogic.ATTACH_PANEL_HINTS.any { it in labels } ||
            WeChatUiLogic.VIDEO_LABELS.any { it in labels } ||
            WeChatUiLogic.VOICE_LABELS.any { it in labels }

        // 面板没打开：再点一次聊天页右下角「+」
        if (!panelOpen && now - t.phaseStartedAt > 1_000L && now - t.lastClickAt >= 1_200L) {
            val attachBtn = findAttachButton(nodes)
            if (attachBtn != null && clickNodeOrParent(attachBtn)) {
                t.lastClickAt = now
                t.phaseStartedAt = now
                return
            }
        }

        // 新版菜单里先点了「视频通话」但二级弹层迟迟没出现「语音通话」
        if (t.openedVideoEntry && now - t.lastClickAt > 2_800L) {
            recoverFromStuck(t)
        }
    }

    /** 菜单连点无反应时最多恢复一次（按一次返回收起面板，回到聊天页重试）；仍失败则停手提示 */
    private fun recoverFromStuck(t: Task): Boolean {
        if (t.recoveryCount >= 1) {
            finish("没找到「${t.name}」的${t.mode.label}按钮，请手动点微信右上角/右下角「+」选择")
            return false
        }
        t.recoveryCount++
        performGlobalAction(GLOBAL_ACTION_BACK)
        t.openedVideoEntry = false
        t.phase = PHASE_FIND_CONTACT
        t.clickedContactsTab = true
        t.lastClickQueryReset()
        t.phaseStartedAt = SystemClock.uptimeMillis()
        t.lastClickAt = SystemClock.uptimeMillis()
        return true
    }

    private fun Task.lastClickQueryReset() {
        lastClickRect = ""
        sameClickCount = 0
        lastSearchQuery = ""
        // 已找到过一次聊天页，重试时不再去点通讯录页签，直接在会话页找联系人
        phase = PHASE_FIND_CONTACT
    }

    private fun findAttachButton(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? {
        val h = resources.displayMetrics.heightPixels
        val byDesc = nodes.filter { n ->
            val d = n.contentDescription?.toString()?.trim()
            d != null && d in WeChatUiLogic.ATTACH_BUTTON_DESCS &&
                boundsOf(n).let { it.top > h * 0.5 } && hasClickableSelfOrParent(n)
        }.maxByOrNull { boundsOf(it).right }
        return byDesc
    }

    private fun isEditableNode(n: AccessibilityNodeInfo): Boolean =
        n.isEditable || n.className?.toString()?.contains("EditText") == true

    private fun findContactRow(
        nodes: List<AccessibilityNodeInfo>,
        targetName: String,
        screenH: Int,
        searchSettled: Boolean,
    ): AccessibilityNodeInfo? {
        return nodes.filter { n ->
            n.text?.toString()?.trim() == targetName && !isEditableNode(n) &&
                boundsOf(n).let { b ->
                    b.height() in 1..360 && b.top > hTopFloor(screenH) &&
                        (!searchSettled || b.top > screenH * 0.08) && b.top < screenH * 0.88
                } && hasClickableSelfOrParent(n)
        }.minByOrNull { boundsOf(it).top }
    }

    private fun hTopFloor(screenH: Int): Int = (screenH * 0.06).toInt()

    private fun hasClickableSelfOrParent(n: AccessibilityNodeInfo): Boolean =
        clickableAncestor(n) != null

    private fun clickableAncestor(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = n
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable) return cur
            val p = try { cur.parent } catch (_: Throwable) { null }
            if (cur !== n) recycleQuietly(cur)
            cur = p
            depth++
        }
        recycleQuietly(cur?.takeIf { it !== n })
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable) {
                val ok = try {
                    cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } catch (_: Throwable) { false }
                if (cur !== node) recycleQuietly(cur)
                return ok
            }
            val p = try { cur.parent } catch (_: Throwable) { null }
            if (cur !== node) recycleQuietly(cur)
            cur = p
            depth++
        }
        if (cur !== node) recycleQuietly(cur)
        return try { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) } catch (_: Throwable) { false }
    }

    private fun boundsOf(n: AccessibilityNodeInfo): Rect {
        val r = Rect()
        return try { n.getBoundsInScreen(r); r } catch (_: Throwable) { r }
    }

    @Suppress("DEPRECATION")
    private fun recycleQuietly(n: AccessibilityNodeInfo?) {
        try { n?.recycle() } catch (_: Throwable) {}
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (node == null || depth > 35 || out.size >= 1200) return
        out.add(node)
        val count = try { node.childCount } catch (_: Throwable) { 0 }
        for (i in 0 until count) {
            val child = try { node.getChild(i) } catch (_: Throwable) { null }
            if (child != null) collectNodes(child, out, depth + 1)
        }
    }

    companion object {
        @Volatile var instance: WeChatCallAccessibilityService? = null
            private set

        private const val FIRST_DELAY_MS = 1_300L
        private const val TICK_MS = 650L
        private const val TIMEOUT_MS = 30_000L
        private const val QR_TIMEOUT_MS = 25_000L
        private const val LEAVE_CANCEL_MS = 3_000L
        private const val PHASE_FIND_CONTACT = 0
        private const val PHASE_MENU = 1
        /** 来电观察节奏：800ms 一次足够跟上微信来电弹窗 */
        private const val WATCHER_TICK_MS = 800L
    }
}
