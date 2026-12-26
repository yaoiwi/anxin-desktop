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
 * 可选的「微信通话助手」无障碍服务：只在老人/子女点击卡片后被显式启动，用于在 WeChat 前台界面完成：
 *   找到联系人（优先点可见会话，找不到再进「通讯录 / 搜索」输入名字）→ 进入聊天 → 点「+」
 *   → 点「视频通话 / 语音通话」（新版微信语音在「视频通话」弹层里会自动二次点选）。
 *
 * 安全边界：
 *  - 绝不在后台自己拨号：必须由界面层显式调用 [startCall]；
 *  - 绝不点击「挂断 / 取消 / 接听」，检测到通话页特征后立即停止自动化并交还用户；
 *  - 用户按 Home / 返回离开微信超过约 4 秒，或总时长超过 45 秒，立即取消；
 *  - 不读取、不保存、不上传任何聊天内容；节点树只在内存里即时查找按钮。
 * 由 [com.google.android.accessibility.selecttospeak.SelectToSpeakService] 继承并注册到系统：
 * 微信 8.0.52+ 只向系统白名单同名类（SelectToSpeakService 等）开放真实界面节点，普通第三方服务
 * 读到的是被混淆/清空的节点树，所以清单里声明的子类必须保留这个类名（详见子类注释）。
 */
open class WeChatCallAccessibilityService : AccessibilityService() {

    private class Task(
        val primaryName: String,
        /** 家人姓名（备注名与姓名不同时的备用搜索词） */
        val altName: String?,
        val mode: WeChatCallMode,
        val startedAt: Long,
        /** v0.15.3：失败兜底时给老人「一键改打普通电话」的号码（未提供则空） */
        val fallbackPhone: String = "",
    ) {
        /** v0.7.1：备注名搜不到时自动改用家人姓名重搜 */
        var usingAlt: Boolean = false
        val name: String get() = if (usingAlt && altName != null) altName else primaryName

        var phase: Int = 0               // 0 = 找联系人并进聊天；1 = 在聊天页点 + 与菜单
        var phaseStartedAt: Long = startedAt
        var clickedContactsTab: Boolean = false
        var openedVideoEntry: Boolean = false
        var lastSearchQuery: String = ""
        var lastSearchAt: Long = 0L
        var lastClickAt: Long = 0L
        var lastClickRect: String = ""
        var sameClickCount: Int = 0
        var recoveryCount: Int = 0
        var leftWeChatSince: Long = 0L
        var enteredWeChat: Boolean = false
        var clickedCallEntry: Boolean = false
        /** v0.7.1：搜索框写入尝试次数与进入搜索流程的时间，用于避免死循环等待 */
        var inputAttempts: Int = 0
        var searchEntryClicks: Int = 0
        var lastSearchEntryClickAt: Long = 0L
        var lastBackAt: Long = 0L
        var backCount: Int = 0
        /** tickMenu 里已点「+」的次数，避免面板动画慢时反复开关 */
        var menuOpenAttempts: Int = 0
        /** v0.7.4：上次点过的菜单项（文案 + 屏幕区域），用于排除二级弹层出现后旧面板里的同一项 */
        var lastMenuLabel: String? = null
        var lastMenuRectKey: String? = null
        /** v0.7.6：菜单项点了但界面没变化时，是否已经改用手势补点过一次 */
        var lastMenuClickByGesture: Boolean = false
        /** v0.7.6：菜单阶段诊断日志节流（可点标签没变且 2 秒内不重复写） */
        var lastMenuDiagSig: String = ""
        var lastMenuDiagAt: Long = 0L
        /** v0.7.1：刚点开联系人行的时间；聊天页标题识别不利时靠它确认已进入聊天 */
        var clickedContactAt: Long = 0L
        /** v0.7.2：首次拿到微信根节点的时间（冷启动保护，避免把启动页/加载页当成二级页） */
        var enteredAt: Long = 0L
        /** v0.7.2：连续多久没认出主界面/聊天页（只有页面稳定且见到页面自带「返回」才尝试返回） */
        var noMainSince: Long = 0L
        /** v0.7.2：诊断日志计数与节流 */
        var tickCount: Int = 0
        var lastDiagSig: String = ""
        var lastDiagLogAt: Long = 0L
        var lastPermHintAt: Long = 0L
        /** v0.7.5：连续多久微信界面一个文字节点都读不到（微信节点树被限制时的特征） */
        var emptyTreeSince: Long = 0L
        /** v0.7.5：搜索框点过几次以申请焦点（个别微信版本不回报 isFocused） */
        var focusClickCount: Int = 0
        /** v0.7.5：是否点过搜索页的「搜索「名字」」提交项，以及点击时间 */
        var searchSubmitClickCount: Int = 0
        var lastSearchSubmitAt: Long = 0L
    }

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
        var enteredPkg: Boolean = false,
        var lastPermHintAt: Long = 0L,
        var lastWaitHintAt: Long = 0L,
        var lastNoStepLogAt: Long = 0L,
        // v0.15.11：微信扫一扫退回主界面与点击后确认阶段的计数
        var noMainSince: Long = 0L,
        var backCount: Int = 0,
        var lastBackAt: Long = 0L,
        var plusClickCount: Int = 0,
        var confirmClicks: Int = 0,
        var restartCount: Int = 0,
        var relaunchCount: Int = 0,
        var lastRelaunchAt: Long = 0L,
    )

    private val handler = Handler(Looper.getMainLooper())
    private var task: Task? = null
    @Volatile private var qrTask: QrTask? = null

    // —— v0.15.32：MIUI/HyperOS 双开系统选择框自动点选（仅用户点双开卡片后的短时间窗内生效） ——
    private class DualPick(val wantDual: Boolean, val expiresAt: Long)
    @Volatile private var dualPick: DualPick? = null
    @Volatile private var dualPickLastWindowLogAt: Long = 0L

    // —— v0.7.1：微信/支付宝界面上的步骤状态条（无障碍悬浮窗，不拦截触摸，不依赖后台 Toast） ——
    private var hintView: TextView? = null
    private var hintWm: WindowManager? = null
    private val hideHintRunnable = Runnable {
        try { hintView?.visibility = View.GONE } catch (_: Throwable) {}
    }

    // —— v0.15.0/v0.15.1：微信通话挂断后回桌面（防误拉回：看不清/小窗/遮挡不累计；来电也支持） ——
    private val wxReturnTracker = ElderCallReturn.WxCallReturnTracker()
    @Volatile private var lastNonImeForegroundPkg: String? = null
    @Volatile private var lastFgSampleWallMs: Long = 0L
    @Volatile private var lastFgPkgSampleAt: Long = 0L
    @Volatile private var lastIncomingCheckAtMs: Long = 0L

    /**
     * 给系统电话挂断回桌面做防拽回判断：优先实时读当前前台窗口（不受 packageNames=微信 事件过滤影响），
     * 实时读不到才回退到 3 秒内的缓存值，避免用几分钟前的旧微信包名误判「用户还在微信里」。
     */
    fun recentForegroundPackage(): String? {
        val nowWall = System.currentTimeMillis()
        val live = try { liveForegroundPackage() } catch (_: Throwable) { null }
        if (!live.isNullOrBlank()) {
            lastNonImeForegroundPkg = live
            lastFgSampleWallMs = nowWall
            return live
        }
        val age = nowWall - lastFgSampleWallMs
        return ElderCallReturn.resolveCallEndForeground(null, lastNonImeForegroundPkg, age)
    }

    /** 实时读取当前非输入法前台包名：先看活动窗口，再按窗口层级从高到低找可见应用窗口 */
    @Suppress("DEPRECATION")
    private fun liveForegroundPackage(): String? {
        val activePkg = try { rootInActiveWindow?.packageName?.toString() } catch (_: Throwable) { null }
        if (!activePkg.isNullOrBlank() && !isImePackage(activePkg)) return activePkg
        val ws = try { windows } catch (_: Throwable) { null } ?: return null
        // v0.15.6：先收集 isActive 窗口与普通应用窗口包名，优先选真正处于活动状态的窗口，
        // 避免后台高 layer 应用窗口排在前面被误当成前台而中断挂断回桌面观察。
        val activeSorted = ws.filter { w -> try { w.isActive } catch (_: Throwable) { false } }
            .sortedByDescending { w -> try { w.layer } catch (_: Throwable) { 0 } }
        val appSorted = ws.filter { w ->
            try { !w.isActive && w.type == AccessibilityWindowInfo.TYPE_APPLICATION } catch (_: Throwable) { false }
        }.sortedByDescending { w -> try { w.layer } catch (_: Throwable) { 0 } }

        fun pkgOf(w: AccessibilityWindowInfo): String? {
            val root = try { w.root } catch (_: Throwable) { null } ?: return null
            return try { root.packageName?.toString() } finally {
                try { root.recycle() } catch (_: Throwable) {}
            }
        }
        return WeChatUiLogic.pickForegroundWindowPkg(
            activeWindowPkgs = activeSorted.map { pkgOf(it) },
            appWindowPkgs = appSorted.map { pkgOf(it) },
            isImePkg = { isImePackage(it) },
        )
    }

    private val wxReturnWatcher = object : Runnable {
        override fun run() {
            if (!wxReturnTracker.active) return
            try {
                val fg = try { liveForegroundPackage() } catch (_: Throwable) { null }
                val neutral = fg != null && (isImePackage(fg) || ElderCallReturn.isNeutralSystemOrPhonePkg(fg))
                var inCall = false
                // v0.15.2 修复：默认 false。只有前台确为微信、成功读到微信窗口根节点且有非空文字时才算「界面可读」；
                // 之前默认 true 导致找不到根节点的过渡帧被当成「已挂断的非通话页」累计。
                // 同时不再把 fg=null 强行改写成微信包名（避免在锁屏/未知前台下拿后台微信窗口冒充前台）。
                var uiReadable = false
                var isFloating = false
                if (fg == WeChatCallLauncher.PKG) {
                    val roots = try { findWeChatRoots() } catch (_: Throwable) { null }
                    if (!roots.isNullOrEmpty()) {
                        // v0.15.4：逐窗口判断，避免把主聊天窗历史文案（如「对方已拒绝」）与通话小窗混在一起误判；
                        // 只要存在悬浮小窗宽度窗口就保守视为仍在小窗通话/浮窗中，不用主窗宽度盖掉小窗。
                        val screenW = resources.displayMetrics.widthPixels
                        var anyReadable = false
                        var anyInCall = false
                        var anyFloating = false
                        for (r in roots) {
                            val nodes = ArrayList<AccessibilityNodeInfo>(128)
                            try {
                                val rc = android.graphics.Rect()
                                r.getBoundsInScreen(rc)
                                if (ElderCallReturn.isFloatingWindowWidth(rc.width(), screenW)) anyFloating = true
                                collectNodes(r, nodes, 0)
                                val rootTexts = ArrayList<String>(nodes.size)
                                var hasHangup = false
                                for (n in nodes) {
                                    n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { rootTexts.add(it) }
                                    n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { rootTexts.add(it) }
                                    if (!hasHangup && hasClickableSelfOrParent(n) &&
                                        WeChatUiLogic.matchesExact(
                                            n.text?.toString(),
                                            n.contentDescription?.toString(),
                                            WeChatUiLogic.HANGUP_BUTTON_LABELS,
                                        )
                                    ) {
                                        hasHangup = true
                                    }
                                }
                                if (rootTexts.isNotEmpty()) anyReadable = true
                                if (WeChatUiLogic.isInCallForReturnTracker(rootTexts, hasHangup)) anyInCall = true
                            } catch (_: Throwable) {
                            } finally {
                                @Suppress("DEPRECATION")
                                nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
                            }
                        }
                        inCall = anyInCall
                        // 读不到任何文字说明节点树被临时遮挡/混淆，绝不能据此判定挂断
                        uiReadable = anyReadable
                        isFloating = anyFloating
                    }
                }
                val enabled = try { ElderPrefs(applicationContext).returnHomeAfterCall } catch (_: Throwable) { true }
                when (
                    wxReturnTracker.step(
                        nowMs = System.currentTimeMillis(),
                        foregroundPkg = fg,
                        ownPkg = packageName,
                        wechatPkg = WeChatCallLauncher.PKG,
                        inCall = inCall,
                        isNeutralWindow = neutral,
                        enabled = enabled,
                        uiReadable = uiReadable,
                        isFloatingWindow = isFloating,
                    )
                ) {
                    ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING -> {
                        handler.postDelayed(this, WX_RETURN_TICK_MS)
                    }
                    ElderCallReturn.WxCallReturnTracker.Action.RETURN_HOME -> {
                        val ok = ElderCallReturn.returnHome(applicationContext)
                        ElderLog.log(applicationContext, "WX", if (ok) "微信通话结束，已自动回到安心桌面" else "微信通话结束，自动回桌面被系统拦截")
                    }
                    ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING -> {
                        ElderLog.log(applicationContext, "WX", "微信通话观察结束（未触发自动回桌面：用户主动切走/回到桌面/开关关闭）")
                    }
                }
            } catch (_: Throwable) {
                if (wxReturnTracker.active) handler.postDelayed(this, WX_RETURN_TICK_MS)
            }
        }
    }

    private fun startWxReturnWatch(incoming: Boolean = false) {
        wxReturnTracker.markEnteredCall()
        handler.removeCallbacks(wxReturnWatcher)
        handler.postDelayed(wxReturnWatcher, WX_RETURN_TICK_MS)
        ElderLog.log(
            applicationContext, "WX",
            if (incoming) "检测到微信通话进行中（来电/微信内发起），开始观察挂断回桌面"
            else "已进入本桌面发起的微信呼叫页，开始观察挂断回桌面",
        )
    }

    /**
     * v0.15.1：被动发现微信已进入通话状态（子女来电手动接听、自动接听、或老人直接在微信里接听/拨打）。
     * 仅在未跟踪、未执行主动拨号/扫码任务且开启「挂断回桌面」时检查；1.5 秒节流。
     */
    private fun maybeStartIncomingCallWatch(force: Boolean = false) {
        if (wxReturnTracker.active || task != null || qrTask != null || probeActive) return
        val enabled = try { ElderPrefs(applicationContext).returnHomeAfterCall } catch (_: Throwable) { false }
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastIncomingCheckAtMs < 1_500L) return
        lastIncomingCheckAtMs = now

        val roots = try { findWeChatRoots() } catch (_: Throwable) { null } ?: return
        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            for (r in roots) {
                if (nodes.size >= 400) break
                collectNodes(r, nodes, 0)
            }
            val texts = ArrayList<String>(nodes.size * 2)
            var hasHangup = false
            for (n in nodes) {
                n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
                n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
                if (!hasHangup && hasClickableSelfOrParent(n) &&
                    WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WeChatUiLogic.HANGUP_BUTTON_LABELS)
                ) {
                    hasHangup = true
                }
            }
            if (WeChatUiLogic.looksLikeActiveWeChatCall(texts, hasHangup)) {
                startWxReturnWatch(incoming = true)
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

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
                // v0.15.1：自动接听后 3 秒补查一次进入通话状态（窗口切换事件万一被节流错过时兜底）
                handler.postDelayed({
                    try { maybeStartIncomingCallWatch(force = true) } catch (_: Throwable) {}
                }, 3_000L)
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
            } catch (e: Throwable) {
                // 节点在界面切换中被回收等情况：记下异常，继续下一轮（不再静默吞掉）
                ElderLog.log(applicationContext, "WX", "tick异常: ${e.javaClass.name}: ${e.message}")
            }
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

    // v0.15.32：轮询 MIUI 双开系统的「原始应用 / 双开应用」选择框，出现即按记忆自动点选一次
    private val dualPickTicker = object : Runnable {
        override fun run() {
            val p = dualPick ?: return
            if (SystemClock.uptimeMillis() > p.expiresAt) {
                dualPick = null
                ElderLog.log(applicationContext, "AnxDualApp", "等待 MIUI 双开选择框超时（未出现，或已被系统/用户处理）")
                return
            }
            val ok = try { tryPickMiuiDualResolver(p) } catch (_: Throwable) { false }
            if (ok) {
                dualPick = null
                return
            }
            handler.postDelayed(this, ElderDualResolverLogic.PICK_TICK_MS)
        }
    }

    /**
     * 由 [launchPackageTarget] 在点击双开/分身目标前调用：登记本次希望点选的空间，
     * 接下来 10 秒内若 MIUI 弹出系统级双开选择框，就自动点「双开应用」（wantDual=true）
     * 或「原始应用」（wantDual=false）。
     */
    fun expectDualChoice(wantDual: Boolean) {
        dualPick = DualPick(wantDual, SystemClock.uptimeMillis() + ElderDualResolverLogic.PICK_WINDOW_MS)
        dualPickLastWindowLogAt = 0L
        handler.removeCallbacks(dualPickTicker)
        handler.postDelayed(dualPickTicker, ElderDualResolverLogic.PICK_TICK_MS)
        ElderLog.log(
            applicationContext, "AnxDualApp",
            "双开系统选择框自动点选已待命：期望=${if (wantDual) "双开应用" else "原始应用"}",
        )
    }

    /** 扫描所有可见应用窗口，只处理 com.miui.securitycore（XSpaceResolveActivity），按精确文案点一次 */
    private fun tryPickMiuiDualResolver(p: DualPick): Boolean {
        val ws = try { windows } catch (_: Throwable) { null } ?: return false
        for (w in ws) {
            val root = try { w.root } catch (_: Throwable) { null } ?: continue
            try {
                val pkg = root.packageName?.toString()
                if (!ElderDualResolverLogic.isMiuiResolverWindow(pkg)) continue
                val nodes = ArrayList<AccessibilityNodeInfo>(64)
                collectNodes(root, nodes, 0)
                val visible = ArrayList<String>(nodes.size)
                for (n in nodes) {
                    n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { visible.add(it) }
                    n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { visible.add(it) }
                }
                val label = ElderDualResolverLogic.pickLabel(visible, p.wantDual)
                if (label == null) {
                    // 窗口已出现但选项还没渲染完 / 是其他安全弹窗：留个节流日志便于真机排查，不点任何东西
                    val now = SystemClock.uptimeMillis()
                    if (now - dualPickLastWindowLogAt >= 1_000L) {
                        dualPickLastWindowLogAt = now
                        ElderLog.log(
                            applicationContext, "AnxDualApp",
                            "检测到 $pkg 窗口但未见双开选项，可见文案=${visible.take(12)}",
                        )
                    }
                    continue
                }
                val target = nodes.firstOrNull { n ->
                    WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf(label)) &&
                        boundsOf(n).let { it.width() > 0 && it.height() > 0 }
                }
                if (target == null) continue
                val ok = clickNodeOrParent(target)
                ElderLog.log(
                    applicationContext, "AnxDualApp",
                    "检测到 MIUI 双开系统选择框($pkg)，自动点「$label」${if (ok) "成功" else "失败"} " +
                        "rect=${boundsOf(target).toShortString()}",
                )
                if (ok) return true
            } catch (_: Throwable) {
                // 选择框关闭瞬间节点可能失效，下一轮再试
            } finally {
                recycleQuietly(root)
            }
        }
        return false
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ElderLog.init(applicationContext)
        val info = try { serviceInfo?.let { "eventTypes=${it.eventTypes} flags=${it.flags}" }.orEmpty() } catch (_: Throwable) { "" }
        ElderLog.log(
            applicationContext, "WX",
            "无障碍服务已连接 class=${javaClass.name} $info | ${ElderLog.deviceSnapshot(applicationContext)}",
        )
        setAutoAnswer(try { ElderPrefs(applicationContext).wxAutoAnswer } catch (_: Throwable) { false })
    }

    override fun onDestroy() {
        ElderLog.log(applicationContext, "WX", "无障碍服务已断开（onDestroy）")
        if (instance === this) instance = null
        stopInternal()
        // 服务被系统回收时同步停掉来电观察；下次连接 onServiceConnected 会按设置重开
        autoAnswerEnabled = false
        handler.removeCallbacks(watcher)
        handler.removeCallbacks(wxReturnWatcher)
        wxReturnTracker.reset()
        dualPick = null
        handler.removeCallbacks(dualPickTicker)
        handler.removeCallbacks(hideHintRunnable)
        try {
            hintView?.let { v -> hintWm?.removeView(v) }
        } catch (_: Throwable) {}
        hintView = null
        hintWm = null
        super.onDestroy()
    }

    /**
     * v0.15.2：系统解绑无障碍服务时可能先走 onUnbind 而暂不销毁实例，
     * 必须在这里同步清掉 instance，否则「服务已解绑」会被误判成仍连接。
     */
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        ElderLog.log(applicationContext, "WX", "无障碍服务已解绑（onUnbind）")
        if (instance === this) instance = null
        handler.removeCallbacks(wxReturnWatcher)
        wxReturnTracker.reset()
        dualPick = null
        handler.removeCallbacks(dualPickTicker)
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        // v0.7.1：不因系统打断而静默取消用户刚点的拨号任务（以前会停在这里，界面没有任何后续提示）
        ElderLog.log(applicationContext, "WX", "无障碍服务 onInterrupt（任务继续）")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 步骤推进由 Handler 定时器驱动，避免窗口动画期间的事件风暴触发连点；
        // 仅节流记录非输入法前台包名（v0.15.11 起不再限定 packageNames，由代码按目标包名过滤窗口，兼容 ROM 窗口读取限制）。
        val now = SystemClock.uptimeMillis()
        if (now - lastFgPkgSampleAt >= 400L) {
            lastFgPkgSampleAt = now
            try {
                val pkg = rootInActiveWindow?.packageName?.toString()
                if (!pkg.isNullOrBlank() && !isImePackage(pkg)) {
                    lastNonImeForegroundPkg = pkg
                    lastFgSampleWallMs = System.currentTimeMillis()
                }
            } catch (_: Throwable) {}
        }
        // v0.15.1：微信窗口切换时顺带被动发现「已进入通话」（来电接听/微信内直拨），发现后才启动 1s 观察器
        try { maybeStartIncomingCallWatch() } catch (_: Throwable) {}
    }

    fun startCall(name: String, mode: WeChatCallMode, fallbackName: String? = null, fallbackPhone: String? = null) {
        stopInternal()
        val now = SystemClock.uptimeMillis()
        val primary = name.trim()
        val alt = fallbackName?.trim()?.takeIf { it.isNotEmpty() && it != primary }
        task = Task(primaryName = primary, altName = alt, mode = mode, startedAt = now, fallbackPhone = fallbackPhone?.trim().orEmpty())
        hint("正在打开微信找「$primary」…", 4_000L)
        val opened = WeChatCallLauncher.openWeChatHome(applicationContext)
        ElderLog.init(applicationContext)
        ElderLog.log(
            applicationContext, "WX",
            "开始任务 mode=${mode.label} 首选=「$primary」 备用=「${alt ?: "无"}」 openWeChat=$opened | " +
                ElderLog.deviceSnapshot(applicationContext),
        )
        handler.postDelayed(ticker, FIRST_DELAY_MS)
    }

    /** v0.5.0：启动微信/支付宝收款码或扫一扫的自动点按（由 ElderQrLauncher 先拉起应用或 URI） */
    fun startQr(key: String) {
        stopInternal()
        val pkg = ElderQrUiLogic.packageOf(key) ?: return
        val now = SystemClock.uptimeMillis()
        qrTask = QrTask(key = key, pkg = pkg, startedAt = now)
        ElderLog.log(applicationContext, "QR", "开始扫码/付款码任务 key=$key 包名=$pkg")
        handler.postDelayed(qrTicker, FIRST_DELAY_MS)
    }

    // —— v0.8.0：微信通话助手自检（只读不点：读微信界面文字，判断微信是否开放真实节点） ——
    @Volatile private var probeActive: Boolean = false
    private var probeStartedAt: Long = 0L
    private var probeBestTexts: Int = 0

    private val probeTicker = object : Runnable {
        override fun run() {
            if (!probeActive) return
            try { tickProbe() } catch (_: Throwable) { /* 页面切换瞬间节点可能回收 */ }
            if (probeActive) handler.postDelayed(this, PROBE_TICK_MS)
        }
    }

    /** 由子女设置页发起：只读检测微信界面，不点击、不输入、不拨出；结束后自动回桌面并回到设置页 */
    fun startProbe(): Boolean {
        if (instance !== this) return false
        stopInternal()
        probeActive = true
        probeStartedAt = SystemClock.uptimeMillis()
        probeBestTexts = 0
        ElderLog.log(applicationContext, "WX", "自检开始：只读微信界面，不点击任何按钮")
        handler.postDelayed(probeTicker, PROBE_FIRST_DELAY_MS)
        return true
    }

    private fun tickProbe() {
        val now = SystemClock.uptimeMillis()
        val roots = findWeChatRoots()
        val texts = ArrayList<String>(64)
        var textCount = 0
        if (roots != null) {
            val nodes = ArrayList<AccessibilityNodeInfo>(256)
            try {
                for (r in roots) collectNodes(r, nodes, 0)
                for (n in nodes) {
                    val t = n.text?.toString()?.trim()
                    val d = n.contentDescription?.toString()?.trim()
                    if (!t.isNullOrEmpty()) texts.add(t)
                    if (!d.isNullOrEmpty()) texts.add(d)
                }
                textCount = texts.size
            } finally {
                @Suppress("DEPRECATION")
                nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
            }
        }
        if (textCount > probeBestTexts) probeBestTexts = textCount
        val timedOut = now - probeStartedAt >= PROBE_TIMEOUT_MS
        if (textCount > 0) {
            val outcome = WxProbeOutcome.fromTexts(texts, timedOut = false)
            if (outcome.ok || timedOut) {
                completeProbe(if (outcome.ok) outcome else outcome.copy(textCount = probeBestTexts, timedOut = true))
            }
        } else if (timedOut) {
            completeProbe(WxProbeOutcome.fromTexts(emptyList(), timedOut = true).copy(textCount = probeBestTexts))
        }
    }

    private fun completeProbe(outcome: WxProbeOutcome) {
        probeActive = false
        handler.removeCallbacks(probeTicker)
        val app = applicationContext
        try {
            val prefs = ElderPrefs(app)
            prefs.wxProbeResult = outcome.toJson()
            prefs.wxProbeResultAtMs = System.currentTimeMillis()
        } catch (_: Throwable) {}
        ElderLog.log(app, "WX", "自检完成：${outcome.toJson()}")
        try { performGlobalAction(GLOBAL_ACTION_HOME) } catch (_: Throwable) {}
        handler.postDelayed({
            if (instance === this && task == null && !probeActive) {
                WeChatCallLauncher.openSettingsBack(applicationContext)
            }
        }, 900L)
    }

    private fun stopInternal() {
        task = null
        qrTask = null
        probeActive = false
        handler.removeCallbacks(probeTicker)
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(qrTicker)
    }

    /**
     * 结束当前任务并把原因显示在屏幕顶部的状态条上。
     * v0.7.1 起不再依赖后台 Toast（国产 ROM 常把后台通知拦掉，用户只看到开始那一条，以为没反应）。
     */
    private fun finish(message: String, longToast: Boolean = true, isCallFailure: Boolean = false) {
        val t = task
        val elapsed = t?.let { SystemClock.uptimeMillis() - it.startedAt }
        ElderLog.log(applicationContext, "WX", "任务结束(用时 ${elapsed ?: -1}ms): $message" + if (isCallFailure) " [自动拨号失败]" else "")
        stopInternal()
        hint(message, if (longToast) 6_000L else 3_000L)
        // v0.15.3：自动拨号最终失败（非老人主动切走）时兜底拉回桌面，并在桌面弹常驻大字说明与一键改打普通电话
        if (isCallFailure && t != null) scheduleCallFailureFallback(t, message)
    }

    private fun scheduleCallFailureFallback(t: Task, message: String) {
        val app = applicationContext
        val failAt = System.currentTimeMillis()
        try {
            val prefs = ElderPrefs(app)
            prefs.saveWxDialFailure(message = message, phone = t.fallbackPhone, contact = t.primaryName, atMs = failAt)
        } catch (_: Throwable) {}
        handler.postDelayed({
            try {
                if (instance !== this) return@postDelayed
                val prefs = ElderPrefs(app)
                // 期间若已有更新的一次失败，或老人已经手动点掉了这条提示，就不再重复拉回
                if (prefs.wxDialFailureAtMs != failAt || prefs.wxDialFailureDismissedAtMs >= failAt) return@postDelayed
                val fg = try { liveForegroundPackage() } catch (_: Throwable) { null }
                if (WxDialFailureLogic.shouldPullHomeAfterFailure(fg, packageName, WeChatCallLauncher.PKG)) {
                    val ok = ElderCallReturn.returnHome(app)
                    if (!ok) try { performGlobalAction(GLOBAL_ACTION_HOME) } catch (_: Throwable) {}
                    ElderLog.log(app, "WX", "自动拨号失败兜底回桌面结果=$ok（前台=$fg）")
                } else {
                    ElderLog.log(app, "WX", "自动拨号失败，但老人已切到 $fg，不强行拉回（下次回桌面显示原因）")
                }
            } catch (_: Throwable) {}
        }, WX_FAIL_RETURN_DELAY_MS)
    }

    /** 在微信/支付宝界面上方显示一条不拦触摸的状态提示；失败时回退到 Toast */
    private fun hint(text: String, durationMs: Long = 3_200L) {
        handler.removeCallbacks(hideHintRunnable)
        val tv = try {
            hintView ?: createHintView()?.also { hintView = it }
        } catch (_: Throwable) { null }
        if (tv == null) {
            try { Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show() } catch (_: Throwable) {}
            return
        }
        try {
            tv.text = text
            tv.visibility = View.VISIBLE
            handler.postDelayed(hideHintRunnable, durationMs)
        } catch (_: Throwable) {}
    }

    private fun createHintView(): TextView? {
        val wm = (getSystemService(WINDOW_SERVICE) as? WindowManager) ?: return null
        val density = resources.displayMetrics.density
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            maxLines = 3
            setPadding((18 * density).toInt(), (10 * density).toInt(), (18 * density).toInt(), (10 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 22 * density
                setColor(0xE62B333A.toInt())
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (52 * density).toInt()
        }
        return try {
            wm.addView(tv, params)
            hintWm = wm
            tv
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 取微信窗口的根节点（全部微信应用窗口）：优先当前活动窗口；搜索键盘弹起导致活动窗口变成输入法时，
     * 从全部窗口里挑微信应用窗口，避免把「输入法在前台」误判成离开微信。
     * v0.7.6：新版微信的「+」附件面板 / 二级弹层 / 弹窗常是独立于聊天主页的另一个窗口，
     * 只读 rootInActiveWindow 会看不到面板里的「语音通话 / 视频通话」等文字（表现为反复提示
     * 「正在打开聊天菜单…」却永远点不到菜单）。这里把所有微信应用窗口的根都返回，由 tick 合并遍历。
     * 返回 null 表示当前不在微信（其他应用 / 系统权限弹窗 / 桌面），由调用方按离开微信处理。
     */
    private fun findWeChatRoots(): List<AccessibilityNodeInfo>? = findAppRoots(WeChatCallLauncher.PKG)

    /** v0.12.1：按包名找应用全部窗口（扫码入口也复用，微信「+」菜单是独立窗口，只看活动窗口会找不到「扫一扫」） */
    private fun findAppRoots(targetPkg: String): List<AccessibilityNodeInfo>? {
        val active = rootInActiveWindow
        val activePkg = try { active?.packageName?.toString() } catch (_: Throwable) { null }
        // 只有当前窗口是输入法（搜索键盘弹起）、本应用的提示浮层或拿不到包名时才回退找目标应用窗口；
        // 若当前是系统权限弹窗 / 其他 App，则如实按「离开应用」处理，不在弹窗背后盲点。
        if (activePkg != null && activePkg != targetPkg &&
            activePkg != packageName && !isImePackage(activePkg)
        ) return null
        val roots = ArrayList<AccessibilityNodeInfo>(4)
        val seenWindowIds = HashSet<Int>()
        fun addRoot(root: AccessibilityNodeInfo?) {
            if (root == null) return
            val pkg = try { root.packageName?.toString() } catch (_: Throwable) { null }
            if (pkg != targetPkg) return
            val windowId = try { root.windowId } catch (_: Throwable) { -1 }
            if (windowId != -1 && !seenWindowIds.add(windowId)) return
            if (windowId == -1 && roots.any { it === root }) return
            roots.add(root)
        }
        addRoot(active)
        try {
            for (w in windows) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                addRoot(w.root)
            }
        } catch (_: Throwable) {}
        return roots.ifEmpty { null }
    }

    private fun isImePackage(pkg: String?): Boolean {
        if (pkg.isNullOrEmpty()) return false
        return try {
            val defaultId = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
            val defaultPkg = ComponentName.unflattenFromString(defaultId)?.packageName
            if (pkg == defaultPkg) return true
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            val enabled = imm?.enabledInputMethodList?.map { it.packageName }.orEmpty()
            pkg in enabled || pkg.contains("inputmethod", ignoreCase = true) || pkg.contains("keyboard", ignoreCase = true)
        } catch (_: Throwable) { false }
    }

    private val WX_HOME_PLUS_LABELS = listOf("更多功能按钮", "+", "更多功能", "更多选项", "More")

    /** 扫码候选节点通用过滤：必须在屏幕内可见、尺寸正常（排除 0×0 / 全屏容器 / 不可见占位节点）且自身或父级可点 */
    private fun isQrNodeUsable(n: AccessibilityNodeInfo, w: Int, h: Int): Boolean {
        val visible = try { n.isVisibleToUser } catch (_: Throwable) { true }
        if (!visible) return false
        if (!hasClickableSelfOrParent(n)) return false
        val b = boundsOf(n)
        return ElderQrUiLogic.isValidTargetBounds(b.left, b.top, b.right, b.bottom, w, h)
    }

    /**
     * 扫码入口点击：优先在可点祖先控件中心做一次真实手势点按。
     * 微信 8.x 弹出菜单与部分顶栏图标对 performAction(ACTION_CLICK) 常「返回 true 但没反应」，
     * 手势坐标点击更贴近老人手指点按；手势派发失败再退回 clickNodeOrParent。
     */
    private fun qrTapClick(n: AccessibilityNodeInfo): Boolean {
        val anc = try { clickableAncestor(n) } catch (_: Throwable) { null }
        val rect = boundsOf(anc ?: n)
        recycleQuietly(anc)
        if (rect.width() > 0 && rect.height() > 0) {
            if (tapCenter(rect)) return true
        }
        return clickNodeOrParent(n)
    }

    /** v0.5.0：收款码/扫一扫步骤推进——只点正向入口，不碰支付确认/转账等按钮 */
    private fun tickQr(t: QrTask) {
        val now = SystemClock.uptimeMillis()
        val appLabel = if (t.pkg == ElderQrUiLogic.WECHAT_PKG) "微信" else "支付宝"
        if (now - t.startedAt > QR_TIMEOUT_MS) {
            finish(ElderQrUiLogic.timeoutMessage(t.key))
            return
        }
        val roots = findAppRoots(t.pkg)
        if (roots == null) {
            val activePkg = try { rootInActiveWindow?.packageName?.toString() } catch (_: Throwable) { null }
            // 首次开扫一扫会弹系统相机权限：提示点「允许」并继续等，不误判成离开应用
            if (WeChatUiLogic.isPermissionDialogPackage(activePkg)) {
                t.leftPkgSince = 0L
                if (now - t.lastPermHintAt >= 4_000L) {
                    t.lastPermHintAt = now
                    hint("${appLabel}需要相机权限，请在弹窗里点「允许」", 4_000L)
                    ElderLog.log(applicationContext, "QR", "等待系统权限弹窗 active=$activePkg key=${t.key}")
                }
                return
            }
            if (!t.enteredPkg) {
                // 冷启动微信/支付宝可能要好几秒，给足 18 秒，避免还没进应用就取消
                if (now - t.startedAt > QR_ENTER_TIMEOUT_MS) {
                    finish("没能打开${appLabel}，请点磁贴重试")
                    return
                }
                if (now - t.startedAt > 2_500L && now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("正在启动${appLabel}，请稍候…", 3_500L)
                }
                return
            }
            // v0.15.11：安全返回过程中若系统返回把微信退到了桌面，自动把微信重新拉回一次（最多 2 次，防循环）
            if (t.key == ElderGuard.ACTION_WX_SCAN && t.backCount > 0 &&
                t.relaunchCount < 2 && now - t.lastBackAt < 8_000L && now - t.lastRelaunchAt >= 2_500L
            ) {
                t.relaunchCount++
                t.lastRelaunchAt = now
                t.leftPkgSince = 0L
                t.noMainSince = 0L
                WeChatCallLauncher.openWeChatHome(applicationContext)
                ElderLog.log(applicationContext, "QR", "返回过程中微信退到后台，重新拉回第${t.relaunchCount}次")
                hint("正在回到微信…", 2_500L)
                return
            }
            if (t.leftPkgSince == 0L) t.leftPkgSince = now
            else if (now - t.leftPkgSince > LEAVE_CANCEL_MS) finish("已离开${appLabel}，自动操作已取消")
            return
        }
        if (!t.enteredPkg) {
            t.enteredPkg = true
            ElderLog.log(applicationContext, "QR", "进入${appLabel} +${now - t.startedAt}ms key=${t.key} 窗口=${roots.size}")
        }
        t.leftPkgSince = 0L

        val nodes = ArrayList<AccessibilityNodeInfo>(256)
        try {
            // v0.12.1：合并应用全部窗口；微信「+」弹出菜单是独立窗口，只看活动窗口读不到里面的「扫一扫」
            for (r in roots) collectNodes(r, nodes, 0)
            val dm = resources.displayMetrics
            val w = dm.widthPixels
            val h = dm.heightPixels
            val labels = HashSet<String>()
            val texts = ArrayList<String>(nodes.size * 2)
            val clickableLabels = HashSet<String>()
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) { labels.add(text); texts.add(text) }
                if (!desc.isNullOrEmpty()) { labels.add(desc); texts.add(desc) }
                if (!text.isNullOrEmpty() || !desc.isNullOrEmpty()) {
                    if (isQrNodeUsable(n, w, h)) {
                        if (!text.isNullOrEmpty()) clickableLabels.add(text)
                        if (!desc.isNullOrEmpty()) clickableLabels.add(desc)
                    }
                }
            }
            val atTarget = if (t.key == ElderGuard.ACTION_WX_SCAN) {
                ElderQrUiLogic.isWeChatScanPage(texts, clickableLabels)
            } else {
                ElderQrUiLogic.isAtTarget(t.key, texts)
            }
            if (atTarget) {
                finish(ElderQrUiLogic.successMessage(t.key))
                return
            }
            if (ElderQrUiLogic.isPayCode(t.key)) {
                // v0.15.33：付款码已通过启动参数 / scheme 直达，无障碍只负责监看与提示：
                // 不自动点按收付款页、支付确认等任何按钮；参数在个别版本失效时提示老人手动进入。
                if (now - t.lastNoStepLogAt >= 4_000L) {
                    t.lastNoStepLogAt = now
                    val sample = texts.asSequence().map { it.replace("\n", " ").take(18) }.distinct().take(24).joinToString("|")
                    ElderLog.log(
                        applicationContext, "QR",
                        "等待付款码页 窗口=${roots.size} 文案=[$sample] key=${t.key}",
                    )
                }
                if (now - t.startedAt > 8_000L && now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("付款码还没自动打开，请手动点${appLabel}的「收付款」", 3_500L)
                }
                return
            }
            if (t.key == ElderGuard.ACTION_WX_SCAN) {
                tickWxScan(t, nodes, texts, clickableLabels, now, w, h)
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
                        isQrNodeUsable(n, w, h)
                }.minByOrNull { boundsOf(it).top }
                if (target != null && now - t.lastClickAt >= 1_000L) {
                    val sig = "qr:$step:${boundsOf(target).toShortString()}"
                    t.sameClickCount = if (sig == t.lastClickSig) t.sameClickCount + 1 else 1
                    t.lastClickSig = sig
                    if (t.sameClickCount >= 3) {
                        finish("没能自动打开「${step}」，请在${appLabel}里手动点一下")
                        return
                    }
                    val ok = clickNodeOrParent(target)
                    t.lastClickAt = now
                    if (ok) {
                        t.phase = ElderQrUiLogic.phaseAfterClick(t.key, t.phase, step)
                        t.phaseStartedAt = now
                        ElderLog.log(
                            applicationContext, "QR",
                            "点「${step}」成功 → 阶段${t.phase}/${ElderQrUiLogic.stepCount(t.key)} key=${t.key}",
                        )
                        if (t.phase >= ElderQrUiLogic.stepCount(t.key)) {
                            handler.postDelayed({
                                if (qrTask === t) finish(ElderQrUiLogic.successMessage(t.key))
                            }, 900L)
                        }
                    }
                }
                return
            }
            // 找不到当前步骤：每 4 秒记一次诊断，方便从运行日志看当时界面有哪些文案（含加载页到首页的变化）
            if (now - t.lastNoStepLogAt >= 4_000L) {
                t.lastNoStepLogAt = now
                val sample = texts.asSequence().map { it.replace("\n", " ").take(18) }.distinct().take(24).joinToString("|")
                ElderLog.log(
                    applicationContext, "QR",
                    "未找到阶段${t.phase}候选(${ElderQrUiLogic.stepCandidates(t.key, t.phase).joinToString("/")}) " +
                        "窗口=${roots.size} 文案=[$sample] key=${t.key}",
                )
            }
            // 微信冷启动时可能先停在启动/加载页（只有 progressBar、更多信息 等极少文字），继续等并给老人明确反馈
            val loadingLike = texts.size <= 4 || texts.any { it.equals("progressBar", ignoreCase = true) }
            if (loadingLike && now - t.phaseStartedAt > 2_200L && now - t.lastWaitHintAt >= 3_500L) {
                t.lastWaitHintAt = now
                hint("${appLabel}正在加载，请稍等…", 3_500L)
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

    /**
     * v0.15.11：微信扫一扫专用状态机（修复「点了只进微信不扫 / 停在原聊天页不动 / 假成功提前收手」）：
     *  - 不在微信主界面（聊天页/文章/小程序等）：先稳定页面，再点页面自带「返回」按钮逐层退回主界面，绝不乱点正文；
     *  - 在主界面：按「右上角区域约束」找「+」并手势点按（无 contentDescription 的图标按钮也能按位置兜底）；
     *  - 菜单弹出后：只点弹出菜单区域内的「扫一扫」，手势点其行中心；
     *  - 点完「扫一扫」后进入确认阶段：只有真的识别到取景页才提示成功停手；没打开会重试，不再 900ms 盲报成功。
     */
    private fun tickWxScan(
        t: QrTask,
        nodes: List<AccessibilityNodeInfo>,
        texts: List<String>,
        clickableLabels: Set<String>,
        now: Long,
        w: Int,
        h: Int,
    ) {
        val rawScanCandidates = nodes.filter { n ->
            WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf("扫一扫")) &&
                isQrNodeUsable(n, w, h) && boundsOf(n).let { b ->
                    ElderQrUiLogic.isPlusMenuItemBounds(b.left, b.top, b.right, b.bottom, w, h)
                }
        }
        // 「+」弹窗菜单里文字排在图标右侧（通常 left > 0.4w）；底层「发现」列表的文字靠左（left ≈ 0.14w），据此优先选弹窗项
        val scanMenuCandidates = rawScanCandidates.filter { boundsOf(it).left >= w * 0.40f }
            .sortedBy { boundsOf(it).top } + rawScanCandidates.filter { boundsOf(it).left < w * 0.40f }
            .sortedBy { boundsOf(it).top }

        val menuOpen = ElderQrUiLogic.isWxPlusMenuOpen(clickableLabels) ||
            (ElderQrUiLogic.isWxPlusMenuOpen(nodes.mapNotNull { it.text?.toString() }) && scanMenuCandidates.isNotEmpty())

        // 1) 「+」菜单已展开（或正处于点完「扫一扫」但菜单又弹出的状态）：只点菜单区域内的「扫一扫」
        if (menuOpen) {
            if (now - t.lastClickAt < 1_500L) return
            if (t.confirmClicks >= 4) {
                if (now - t.lastWaitHintAt >= 4_000L) {
                    t.lastWaitHintAt = now
                    hint("菜单已打开，请手动点一下「扫一扫」", 3_500L)
                }
                return
            }
            val target = scanMenuCandidates.firstOrNull() ?: nodes.filter { n ->
                // 个别大屏/平板菜单略靠下时的兜底：菜单已确认展开，放宽到上半屏 0.68 以内
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf("扫一扫")) &&
                    isQrNodeUsable(n, w, h) && boundsOf(n).top < h * 0.68
            }.minByOrNull { boundsOf(it).top }
            if (target != null) {
                val rect = boundsOf(target)
                val ok = qrTapClick(target)
                t.lastClickAt = now
                t.phase = 2
                t.phaseStartedAt = now
                t.confirmClicks++
                ElderLog.log(applicationContext, "QR", "菜单内手势点「扫一扫」ok=$ok 第${t.confirmClicks}次 rect=$rect")
                hint("正在打开扫一扫…", 2_500L)
            } else {
                ElderLog.log(applicationContext, "QR", "已识别「+」菜单但未找到「扫一扫」节点")
                hint("请在弹出的菜单里手动点「扫一扫」", 3_000L)
            }
            return
        }

        // 2) 已点过「扫一扫」，菜单关闭但取景页特征尚未出现：给页面加载留 5 秒，再有限重试
        if (t.phase == 2) {
            if (now - t.phaseStartedAt < 5_000L) return
            if (t.restartCount < 2) {
                t.restartCount++
                t.phase = 0
                t.phaseStartedAt = now
                ElderLog.log(applicationContext, "QR", "点「扫一扫」后 5 秒仍未进取景页，重新开始第${t.restartCount}次")
                hint("扫一扫还没打开，再试一次…", 2_500L)
            } else {
                finish("还没打开微信扫一扫，请在微信里手动点右上角「+ → 扫一扫」（详情见运行日志 QR）")
            }
            return
        }

        val mainTabs = countMainTabs(nodes, h)
        val onMainTabs = mainTabs >= 2
        if (onMainTabs) {
            t.noMainSince = 0L
            t.backCount = 0
            if (now - t.lastClickAt < 1_200L) return

            val plusNamed = nodes.filter { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), WX_HOME_PLUS_LABELS) &&
                    isQrNodeUsable(n, w, h) && !isEditableNode(n) && boundsOf(n).let { b ->
                        ElderQrUiLogic.isTopRightPlusBounds(b.left, b.top, b.right, b.bottom, w, h)
                    }
            }
            // 图标字体无 contentDescription 的「+」兜底：同右上角区域里最靠右的可点按钮
            val plusFallback = nodes.filter { n ->
                !isEditableNode(n) && isQrNodeUsable(n, w, h) && boundsOf(n).let { b ->
                    ElderQrUiLogic.isTopRightPlusBounds(b.left, b.top, b.right, b.bottom, w, h)
                }
            }
            val plus = (plusNamed.ifEmpty { plusFallback }).maxByOrNull { boundsOf(it).right }
            if (plus != null && t.plusClickCount < 5) {
                val rect = boundsOf(plus)
                val ok = qrTapClick(plus)
                t.lastClickAt = now
                t.plusClickCount++
                ElderLog.log(
                    applicationContext, "QR",
                    "主界面点右上角「+」 ok=$ok 第${t.plusClickCount}次 named=${plusNamed.isNotEmpty()} rect=$rect",
                )
                hint("正在点微信右上角「+」…", 2_000L)
                return
            }

            // 兜底：发现页正文里的「扫一扫」入口（要求不在底部 tab 栏）
            val discoverScan = nodes.filter { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf("扫一扫")) &&
                    isQrNodeUsable(n, w, h) && boundsOf(n).top in ((h * 0.15f).toInt()..(h * 0.75f).toInt())
            }.minByOrNull { boundsOf(it).top }
            if (discoverScan != null && now - t.phaseStartedAt > 3_000L) {
                val ok = qrTapClick(discoverScan)
                t.lastClickAt = now
                t.phase = 2
                t.phaseStartedAt = now
                t.confirmClicks++
                ElderLog.log(applicationContext, "QR", "兜底点页面「扫一扫」入口 ok=$ok rect=${boundsOf(discoverScan)}")
                hint("正在打开扫一扫…", 2_500L)
                return
            }

            if (now - t.phaseStartedAt > 12_000L || t.plusClickCount >= 5) {
                finish("没找到微信右上角「+」，请手动点微信右上角「+」再点「扫一扫」")
            } else if (now - t.lastNoStepLogAt >= 4_000L) {
                t.lastNoStepLogAt = now
                val sample = texts.asSequence().map { it.replace("\n", " ").take(18) }.distinct().take(24).joinToString("|")
                ElderLog.log(applicationContext, "QR", "主界面未找到可点的右上角「+」(plusClicks=${t.plusClickCount}) 文案=[$sample]")
            }
            return
        }

        // 3) 不在微信主界面（聊天会话、公众号文章、小程序、搜索页等）：安全退回主界面，绝不乱点页面里的同名文字
        val loadingLike = texts.size <= 4 || texts.any { it.equals("progressBar", ignoreCase = true) }
        if (loadingLike && now - t.phaseStartedAt < 12_000L) {
            if (now - t.phaseStartedAt > 2_200L && now - t.lastWaitHintAt >= 3_500L) {
                t.lastWaitHintAt = now
                hint("微信正在加载，请稍等…", 3_500L)
            }
            return
        }
        if (now - t.lastClickAt < 1_500L) return
        if (t.noMainSince == 0L) {
            t.noMainSince = now
            ElderLog.log(applicationContext, "QR", "不在微信主界面（tabs=$mainTabs，可能在聊天/文章/小程序），准备安全退回首页")
            hint("正在退回微信首页…", 2_500L)
            return
        }
        if (now - t.noMainSince < 1_500L) return

        if (t.backCount >= 5) {
            if (now - t.noMainSince > 8_000L) {
                finish("微信当前页面打不开扫一扫，请先手动退回微信首页后再点磁贴")
            }
            return
        }

        val backBtn = findBackButton(nodes, h)
        if (backBtn != null) {
            val ok = clickNodeOrParent(backBtn)
            t.lastClickAt = now
            t.lastBackAt = now
            t.backCount++
            t.noMainSince = now
            ElderLog.log(applicationContext, "QR", "点微信页面左上角「返回」ok=$ok 第${t.backCount}次")
            hint("正在返回微信首页…", 2_000L)
        } else if (now - t.lastBackAt >= 2_500L) {
            // 页面自带返回按钮没被无障碍暴露时才按系统返回；仅未退出微信二级页前使用，上限 5 次
            val ok = try { performGlobalAction(GLOBAL_ACTION_BACK); true } catch (_: Throwable) { false }
            t.lastBackAt = now
            t.lastClickAt = now
            t.backCount++
            t.noMainSince = now
            ElderLog.log(applicationContext, "QR", "页面无返回按钮，执行一次系统返回 ok=$ok 第${t.backCount}次")
        }
    }

    private fun tick(t: Task) {
        val now = SystemClock.uptimeMillis()
        t.tickCount++
        if (now - t.startedAt > TIMEOUT_MS) {
            finish("微信自动操作已超时，已停在当前页面，可手动点微信「+」继续", isCallFailure = true)
            return
        }

        val roots = findWeChatRoots()
        if (roots == null) {
            val activePkg = try { rootInActiveWindow?.packageName?.toString() } catch (_: Throwable) { null }
            val winSum = windowSummary()
            val sig = "null|$activePkg|$winSum"
            if (sig != t.lastDiagSig || now - t.lastDiagLogAt >= 2_000L) {
                t.lastDiagSig = sig
                t.lastDiagLogAt = now
                ElderLog.log(
                    applicationContext, "WX",
                    "tick#${t.tickCount} +${now - t.startedAt}ms 根节点为空 active=${activePkg ?: "null"} " +
                        "windows=[$winSum] entered=${t.enteredWeChat}",
                )
            }
            if (!t.enteredWeChat) {
                if (now - t.startedAt > 12_000L) finish("没能打开微信，请点卡片重试", isCallFailure = true)
                return
            }
            // 首次开微信语音/视频会弹系统麦克风/相机权限：提示点「允许」并继续等待，不再误判成离开微信
            if (WeChatUiLogic.isPermissionDialogPackage(activePkg)) {
                t.leftWeChatSince = 0L
                if (now - t.lastPermHintAt >= 4_000L) {
                    t.lastPermHintAt = now
                    hint("微信需要系统权限，请在弹窗里点「允许」", 4_000L)
                    ElderLog.log(applicationContext, "WX", "等待系统权限弹窗 active=$activePkg")
                }
                return
            }
            val waiting = activePkg == null || activePkg == "android" || isImePackage(activePkg) ||
                activePkg.contains("systemui", ignoreCase = true) ||
                // 刚切到微信的瞬间可能短暂回到本桌面，给 6 秒宽限，不急着当成「离开微信」
                (activePkg == packageName && t.enteredAt > 0L && now - t.enteredAt < 6_000L)
            if (waiting) {
                t.leftWeChatSince = 0L
                return
            }
            if (t.leftWeChatSince == 0L) {
                t.leftWeChatSince = now
                ElderLog.log(
                    applicationContext, "WX",
                    "未取到微信窗口，active=$activePkg，等待 ${LEAVE_CANCEL_MS}ms 后再判断是否离开",
                )
                return
            }
            if (now - t.leftWeChatSince > LEAVE_CANCEL_MS) {
                finish("已离开微信，自动拨打已取消（当前前台：$activePkg）")
            }
            return
        }
        if (!t.enteredWeChat) {
            t.enteredWeChat = true
            t.enteredAt = now
            ElderLog.log(applicationContext, "WX", "首次取到微信界面 +${now - t.startedAt}ms")
        }
        t.leftWeChatSince = 0L

        val nodes = ArrayList<AccessibilityNodeInfo>(512)
        try {
            for (r in roots) collectNodes(r, nodes, 0)
            val texts = ArrayList<String>(nodes.size * 2)
            for (n in nodes) {
                val text = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!text.isNullOrEmpty()) texts.add(text)
                if (!desc.isNullOrEmpty()) texts.add(desc)
            }
            val h = resources.displayMetrics.heightPixels
            logSnapshot(t, nodes, h, now, roots.size)

            // v0.7.5：微信 8.0.52+ 会对普通无障碍服务隐藏/混淆节点。若进微信后一直读不到任何文字，
            // 说明兼容组件名没生效或服务没重新开启，直接给出可操作的提示，不再空等 45 秒。
            if (t.phase == PHASE_FIND_CONTACT) {
                val sinceEnter = if (t.enteredAt > 0L) now - t.enteredAt else 0L
                if (texts.isEmpty() && sinceEnter > 3_500L) {
                    if (t.emptyTreeSince == 0L) t.emptyTreeSince = now
                    if (now - t.emptyTreeSince > 3_500L) {
                        ElderLog.log(
                            applicationContext, "WX",
                            "微信界面读不到任何文字（nodes=${nodes.size}，可能是节点树被微信限制）",
                        )
                        finish("微信没有向无障碍服务开放界面：请到系统设置 → 无障碍，把「安心桌面 · 微信通话助手」关闭后重新打开一次", isCallFailure = true)
                        return
                    }
                } else {
                    t.emptyTreeSince = 0L
                }
            }

            if (t.phase == PHASE_FIND_CONTACT) {
                tickFindContact(t, nodes, texts, now)
            } else {
                tickMenu(t, nodes, texts, now, roots.size)
            }
        } finally {
            @Suppress("DEPRECATION")
            nodes.forEach { n -> try { n.recycle() } catch (_: Throwable) {} }
        }
    }

    private fun tickFindContact(
        t: Task,
        nodes: List<AccessibilityNodeInfo>,
        texts: List<String>,
        now: Long,
    ) {
        val dm = resources.displayMetrics
        val h = dm.heightPixels
        val w = dm.widthPixels
        val name = t.name

        val attachBtn = findAttachButton(nodes, h)
        val searchEntry = findSearchEntry(nodes, h)
        val titleMatch = nodes.any { n ->
            !isEditableNode(n) && WeChatUiLogic.matchesChatTitle(n.text?.toString(), name) &&
                boundsOf(n).let { it.top < h * 0.22 && it.height() in 1..360 && it.width() > 0 }
        }
        val bottomEditable = nodes.any { n ->
            isEditableNode(n) && boundsOf(n).let { it.top > h * 0.5 && it.height() > 0 }
        }
        val chatTools = bottomEditable || attachBtn != null || texts.any { s ->
            s == "发送" || s.contains("按住")
        }
        val mainTabCount = countMainTabs(nodes, h)
        val onMainTabs = mainTabCount >= 2 ||
            (mainTabCount >= 1 && searchEntry != null) ||
            (mainTabCount == 0 && searchEntry != null && !titleMatch && !bottomEditable)
        val justOpenedChat = t.clickedContactAt > 0L && now - t.clickedContactAt < 5_000L

        // 1) 已在目标聊天页：点右下角「+」打开通话菜单。
        //    刚点过联系人且页面出现底部输入框时也视为已进入聊天，避免个别版本取不到标题节点时直接放弃。
        if ((titleMatch && chatTools) || (justOpenedChat && bottomEditable && !onMainTabs)) {
            t.noMainSince = 0L
            t.backCount = 0
            if (now - t.lastClickAt < 800L) return
            val plus = attachBtn ?: findAttachFallback(nodes, h, w)
            val ok = plus != null && clickNodeOrParent(plus)
            ElderLog.log(
                applicationContext, "WX",
                "确认聊天页(title=$titleMatch justOpened=$justOpenedChat) 点「+」${if (ok) "成功" else "失败"} " +
                    "rect=${plus?.let { boundsOf(it).toShortString() } ?: "未找到"}",
            )
            if (ok) {
                t.lastClickAt = now
                t.phase = PHASE_MENU
                t.phaseStartedAt = now
                t.lastClickRect = ""
                t.sameClickCount = 0
                t.clickedCallEntry = false
                t.openedVideoEntry = false
                t.lastSearchQuery = ""
                t.inputAttempts = 0
                t.menuOpenAttempts = 1
                t.lastMenuLabel = null
                t.lastMenuRectKey = null
                t.lastMenuClickByGesture = false
                t.lastMenuDiagSig = ""
                t.clickedContactAt = 0L
                t.searchSubmitClickCount = 0
                t.lastSearchSubmitAt = 0L
                t.focusClickCount = 0
                hint("已进入「$name」的聊天，正在打开通话菜单", 2_200L)
            }
            return
        }

        // 1.5) v0.7.5：有些微信版本点搜索结果会先打开「联系人资料页」（有「发消息」「音视频通话」）。
        //      确认页顶标题就是目标后，直接点「音视频通话 / 语音通话 / 视频通话」，同样进入菜单阶段。
        if (!onMainTabs && !bottomEditable && texts.any { WeChatUiLogic.normalizeLabel(it) == "发消息" }) {
            val profileTitle = nodes.any { n ->
                !isEditableNode(n) && WeChatUiLogic.matchesChatTitle(n.text?.toString(), name) &&
                    boundsOf(n).let { it.top < h * 0.25 && it.height() in 1..360 && it.width() > 0 }
            }
            if (profileTitle) {
                val directLabels = if (t.mode.isVoice) listOf("语音通话") else listOf("视频通话")
                val direct = nodes.filter { n ->
                    WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), directLabels) &&
                        boundsOf(n).let { it.top > h * 0.25 && it.height() in 1..400 && it.width() > 0 } &&
                        hasClickableSelfOrParent(n)
                }.minByOrNull { boundsOf(it).top }
                val anyCall = nodes.filter { n ->
                    WeChatUiLogic.matchesExact(
                        n.text?.toString(), n.contentDescription?.toString(),
                        listOf("音视频通话"),
                    ) && boundsOf(n).let { it.top > h * 0.25 && it.height() in 1..400 && it.width() > 0 } &&
                        hasClickableSelfOrParent(n)
                }.minByOrNull { boundsOf(it).top }
                val target = direct ?: anyCall
                if (target != null && now - t.lastClickAt >= 900L) {
                    val ok = clickNodeOrParent(target)
                    val label = if (target === direct) directLabels.first() else "音视频通话"
                    ElderLog.log(
                        applicationContext, "WX",
                        "联系人资料页点「$label」${if (ok) "成功" else "失败"} rect=${boundsOf(target).toShortString()}",
                    )
                    if (ok) {
                        t.lastClickAt = now
                        t.noMainSince = 0L
                        t.phase = PHASE_MENU
                        t.phaseStartedAt = now
                        t.sameClickCount = 0
                        t.lastClickRect = ""
                        t.lastMenuLabel = null
                        t.lastMenuRectKey = null
                        t.lastMenuClickByGesture = false
                        t.lastMenuDiagSig = ""
                        t.menuOpenAttempts = 1
                        t.openedVideoEntry = false
                        t.clickedCallEntry = direct != null
                        hint("正在点「$label」…", 2_200L)
                    }
                    return
                }
            }
        }

        // 2) 顶部搜索框：写入目标名字（底部聊天输入框不算搜索框，避免把名字打进聊天）
        val searchEditable = nodes.filter { n ->
            isEditableNode(n) && boundsOf(n).let { it.top < h * 0.35 && it.height() > 0 && it.width() > 0 }
        }.minByOrNull { boundsOf(it).top }
        if (searchEditable != null) {
            t.noMainSince = 0L
            t.backCount = 0
            val current = searchEditable.text?.toString()?.trim().orEmpty()
            if (current != name) {
                if (t.lastSearchQuery == name && now - t.lastSearchAt < 1_600L) return
                if (t.inputAttempts >= 12) {
                    finish("没能在微信搜索框输入「$name」，请手动在微信里搜索并拨号", isCallFailure = true)
                    return
                }
                // 先让搜索框拿到焦点：单独一次点击后等下一轮再写，避免刚点开就写入失败；
                // 个别微信版本不回报 isFocused，所以最多补点 2 次后照样尝试写入。
                val focused = searchEditable.isFocused ||
                    runCatching { searchEditable.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }.getOrDefault(false)
                if (!focused && t.focusClickCount < 2 && now - t.lastClickAt >= 900L) {
                    t.focusClickCount++
                    t.lastClickAt = now
                    val clickOk = clickNodeOrParent(searchEditable)
                    ElderLog.log(
                        applicationContext, "WX",
                        "搜索框未聚焦，先点击聚焦第${t.focusClickCount}次 ${if (clickOk) "成功" else "失败"} " +
                            "rect=${boundsOf(searchEditable).toShortString()}",
                    )
                    return
                }
                if (now - t.lastClickAt >= 400L) {
                    val ok = setNodeText(searchEditable, name)
                    t.lastClickAt = now
                    t.inputAttempts++
                    ElderLog.log(
                        applicationContext, "WX",
                        "搜索框写入第${t.inputAttempts}次: 当前='$current' 目标='$name' focused=$focused 结果=$ok " +
                            "rect=${boundsOf(searchEditable).toShortString()}",
                    )
                    if (ok) {
                        t.lastSearchQuery = name
                        t.lastSearchAt = now
                        t.searchEntryClicks = 0
                        t.backCount = 0
                        t.searchSubmitClickCount = 0
                        t.lastSearchSubmitAt = 0L
                        hint("正在微信里搜索「$name」", 2_200L)
                        return
                    }
                    // ACTION_SET_TEXT 明确失败时，退一步用剪贴板粘贴到已聚焦的搜索框
                    val pasted = pasteText(searchEditable, name)
                    ElderLog.log(applicationContext, "WX", "搜索框 ACTION_SET_TEXT 失败，尝试粘贴结果=$pasted")
                    if (pasted) {
                        t.lastSearchQuery = name
                        t.lastSearchAt = now
                        hint("正在微信里搜索「$name」", 2_200L)
                    }
                }
                return
            }
            t.focusClickCount = 0
            if (t.lastSearchQuery != name) {
                t.lastSearchQuery = name
                t.lastSearchAt = now
                t.inputAttempts = 0
                t.searchSubmitClickCount = 0
                t.lastSearchSubmitAt = 0L
                ElderLog.log(applicationContext, "WX", "搜索框已有目标名字「$name」，开始等待搜索结果")
                hint("正在微信里搜索「$name」", 2_200L)
            }
            if (now - t.lastSearchAt < 800L) return
        }

        // 3) 搜索不到：界面出现无结果提示，或搜索 13 秒仍没有可点联系人
        //    （先给结果页留足渲染时间；点过「搜索「名字」」提交项后从点击时刻重新计时）
        val rows = findContactRows(nodes, name, h)
        val rowPick = pickContactRow(rows, nodes, h, useSections = searchEditable != null)
        val waitedSinceSearch = now - maxOf(t.lastSearchAt, t.lastSearchSubmitAt)
        val noResultHint = WeChatUiLogic.hasNoResultHint(texts)
        if (searchEditable != null && t.lastSearchQuery == name && waitedSinceSearch > 1_500L) {
            if (noResultHint || waitedSinceSearch > 13_000L) {
                if (switchToAlternateName(t, now)) return
                finish("微信里没找到「$name」，请子女在「管理家人」里填对微信备注名", isCallFailure = true)
                return
            }
        }

        // 3.5) v0.7.5：部分微信版本输入名字后只显示「搜索「名字」」入口，需点一下才出完整结果列表。
        //      还没找到可点的联系人（含「只在聊天记录分区里」的情况）时补点，最多 2 次；无结果提示时不点。
        if (searchEditable != null && t.lastSearchQuery == name && rowPick?.node == null && !noResultHint &&
            waitedSinceSearch in 1_800L..8_000L && t.searchSubmitClickCount < 2 &&
            now - t.lastSearchSubmitAt >= 2_200L
        ) {
            val submit = nodes.filter { n ->
                !isEditableNode(n) &&
                    (WeChatUiLogic.isSearchSubmitLabel(n.text?.toString(), name) ||
                        WeChatUiLogic.isSearchSubmitLabel(n.contentDescription?.toString(), name)) &&
                    boundsOf(n).let { it.top < h * 0.55 && it.height() in 1..400 && it.width() > 0 } &&
                    hasClickableSelfOrParent(n)
            }.minByOrNull { boundsOf(it).top }
            if (submit != null) {
                val ok = clickNodeOrParent(submit)
                t.searchSubmitClickCount++
                t.lastSearchSubmitAt = now
                t.lastClickAt = now
                ElderLog.log(
                    applicationContext, "WX",
                    "点搜索页提交项「${(submit.text ?: submit.contentDescription)?.toString()?.take(24)}」" +
                        "${if (ok) "成功" else "失败"} rect=${boundsOf(submit).toShortString()}",
                )
                if (ok) {
                    hint("正在打开微信搜索结果…", 2_000L)
                    return
                }
            }
        }

        // 4) 会话列表 / 搜索结果 / 通讯录里点目标联系人（同名时取最靠上的那行）
        //    v0.7.4：在搜索结果页按分区挑——优先「联系人」分区；同名项只在「聊天记录/群聊」等
        //    分区里时（联系人里根本没这个人）不点，避免拨错人。
        if (rowPick?.blocked == true) {
            // 刚搜出来（或刚点过搜索提交项）可能还在陆续渲染，等稳定后再判定「只有非联系人分区」
            val settle = if (t.searchSubmitClickCount > 0) 3_000L else 1_500L
            if (waitedSinceSearch < settle) return
            if (switchToAlternateName(t, now)) return
            finish("微信联系人里没找到「$name」（同名只在聊天记录里），请子女核对「管理家人」里的微信备注名", isCallFailure = true)
            return
        }
        val candidate = rowPick?.node
        if (candidate != null) {
            if (now - t.lastClickAt < 1_000L) return
            val rect = boundsOf(candidate)
            val sig = rect.toShortString()
            t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
            t.lastClickRect = sig
            if (t.sameClickCount >= 4) {
                finish("点不开「$name」的聊天，请手动进入微信点 TA 后拨号", isCallFailure = true)
                return
            }
            val ok = clickNodeOrParent(candidate)
            ElderLog.log(
                applicationContext, "WX",
                "命中联系人「$name」第${t.sameClickCount}次 点击${if (ok) "成功" else "失败"} rect=$sig " +
                    "文本='${(candidate.text ?: candidate.contentDescription)}'",
            )
            if (ok) {
                t.lastClickAt = now
                t.clickedContactAt = now
                t.noMainSince = 0L
                hint("正在打开「$name」的聊天…", 2_000L)
            }
            return
        }

        // 5) 微信主界面：点顶部「搜索」；找不到入口再点底部「通讯录」
        if (onMainTabs) {
            t.backCount = 0
            t.noMainSince = 0L
            if (now - t.lastClickAt >= 900L) {
                if (searchEntry != null) {
                    if (t.searchEntryClicks >= 4) {
                        finish("微信搜索入口打不开，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
                        return
                    }
                    val ok = clickNodeOrParent(searchEntry)
                    ElderLog.log(
                        applicationContext, "WX",
                        "主界面识别(tabs=$mainTabCount) 点「搜索」入口${if (ok) "成功" else "失败"} " +
                            "rect=${boundsOf(searchEntry).toShortString()} 第${t.searchEntryClicks + 1}次",
                    )
                    if (ok) {
                        t.lastClickAt = now
                        t.lastSearchEntryClickAt = now
                        t.searchEntryClicks++
                        t.lastSearchQuery = ""
                        hint("正在打开微信搜索…", 2_000L)
                    }
                    return
                }
                if (!t.clickedContactsTab) {
                    val tab = findContactsTab(nodes, h)
                    t.clickedContactsTab = true
                    val ok = tab != null && clickNodeOrParent(tab)
                    ElderLog.log(
                        applicationContext, "WX",
                        "主界面识别(tabs=$mainTabCount) 未见搜索入口，点「通讯录」tab=${if (ok) "成功" else "失败"} " +
                            "found=${tab != null} rect=${tab?.let { boundsOf(it).toShortString() } ?: "-"}",
                    )
                    if (ok) {
                        t.lastClickAt = now
                        t.lastSearchEntryClickAt = now
                        hint("正在打开微信通讯录…", 2_000L)
                        return
                    }
                }
                if (now - t.lastSearchEntryClickAt > 2_500L) {
                    finish("没找到微信的搜索入口，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
                }
            }
            return
        }

        // 6) 不在主界面（微信停在别的聊天 / 二级页 / 搜索页加载中 / 冷启动页）：
        //    先等页面稳定；随后只点页面左上角自带的「返回」按钮，
        //    v0.7.2 起绝不盲按系统返回键，避免把微信整个退出到桌面。
        if (t.lastSearchEntryClickAt > 0L && now - t.lastSearchEntryClickAt < 3_500L) return
        if (t.lastClickAt > 0L && now - t.lastClickAt < 1_200L) return
        if (t.enteredAt > 0L && now - t.enteredAt < 4_000L) return
        if (t.noMainSince == 0L) {
            t.noMainSince = now
            ElderLog.log(
                applicationContext, "WX",
                "未识别为聊天页或主界面(tabs=$mainTabCount 标题=$titleMatch 输入框=$bottomEditable 搜索入口=${searchEntry != null})，" +
                    "先等待页面稳定，不按返回",
            )
            return
        }
        if (now - t.noMainSince < 2_000L) return

        val backBtn = findBackButton(nodes, h)
        if (backBtn != null) {
            if (t.backCount >= 3) {
                finish("没能回到微信首页，请手动在微信里点「搜索」找「$name」", isCallFailure = true)
                return
            }
            if (now - t.lastClickAt >= 1_200L) {
                val ok = clickNodeOrParent(backBtn)
                ElderLog.log(
                    applicationContext, "WX",
                    "点微信页面自带「返回」按钮${if (ok) "成功" else "失败"} 第${t.backCount + 1}次 " +
                        "rect=${boundsOf(backBtn).toShortString()}",
                )
                if (ok) {
                    t.lastClickAt = now
                    t.backCount++
                    t.noMainSince = 0L
                    hint("正在返回微信上一页…", 2_000L)
                }
            }
            return
        }
        if (now - t.noMainSince > 10_000L) {
            finish("没认出微信当前页面，已停在微信里；请手动在微信里点「搜索」找「$name」", isCallFailure = true)
        }
    }

    /** 第一个名字搜不到时自动改用家人姓名再搜一次（仅当两者不同） */
    private fun switchToAlternateName(t: Task, now: Long): Boolean {
        val alt = t.altName
        if (t.usingAlt || alt.isNullOrBlank() || alt == t.primaryName) return false
        t.usingAlt = true
        t.lastSearchQuery = ""
        t.lastSearchAt = 0L
        t.lastClickAt = 0L
        t.inputAttempts = 0
        t.sameClickCount = 0
        t.lastClickRect = ""
        t.lastBackAt = 0L
        t.backCount = 0
        t.clickedContactAt = 0L
        t.phaseStartedAt = now
        t.searchSubmitClickCount = 0
        t.lastSearchSubmitAt = 0L
        t.focusClickCount = 0
        t.emptyTreeSince = 0L
        t.lastMenuClickByGesture = false
        t.lastMenuDiagSig = ""
        ElderLog.log(applicationContext, "WX", "首名「${t.primaryName}」未搜到，改用备用名「$alt」重搜")
        hint("没搜到「${t.primaryName}」，改搜「$alt」", 3_000L)
        return true
    }

    private fun setNodeText(node: AccessibilityNodeInfo, text: String): Boolean {
        return try {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (_: Throwable) { false }
    }

    /** v0.7.5：个别微信版本拒绝 ACTION_SET_TEXT 时，临时用剪贴板粘贴一次，1.5 秒后清掉 */
    private fun pasteText(node: AccessibilityNodeInfo, text: String): Boolean {
        return try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("anxin_search", text))
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            if (ok) {
                handler.postDelayed({
                    try {
                        val cur = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cur?.primaryClip
                        if (clip != null && clip.itemCount > 0 && clip.getItemAt(0).text?.toString() == text) {
                            cur.setPrimaryClip(ClipData.newPlainText("", ""))
                        }
                    } catch (_: Throwable) {}
                }, 1_500L)
            }
            ok
        } catch (_: Throwable) { false }
    }

    private fun tickMenu(
        t: Task,
        nodes: List<AccessibilityNodeInfo>,
        texts: List<String>,
        now: Long,
        weChatWindows: Int,
    ) {
        val h = resources.displayMetrics.heightPixels
        // 通话已建立/呼叫中：立即停手，把挂断/接听完全留给老人
        if (t.clickedCallEntry && WeChatUiLogic.isInCall(texts)) {
            try { startWxReturnWatch() } catch (_: Throwable) {}
            // v0.8.0：记录最近一次成功进入拨出页的时间（设置页状态与自检展示用）
            try { ElderPrefs(applicationContext).wxLastSuccessAtMs = System.currentTimeMillis() } catch (_: Throwable) {}
            finish(
                if (t.mode.isVoice) "正在呼叫「${t.name}」（微信语音），请留意接听提醒"
                else "正在呼叫「${t.name}」（微信视频），请留意接听提醒",
                longToast = false,
            )
            return
        }

        // 只把「可点击控件」上的文案当作菜单候选项，避免聊天记录里恰好有「语音通话」四个字被误判成菜单
        val menuLabels = HashSet<String>()
        for (n in nodes) {
            val text = n.text?.toString()?.trim()
            val desc = n.contentDescription?.toString()?.trim()
            if (text.isNullOrEmpty() && desc.isNullOrEmpty()) continue
            if (!hasClickableSelfOrParent(n)) continue
            if (!text.isNullOrEmpty()) menuLabels.add(text)
            if (!desc.isNullOrEmpty()) menuLabels.add(desc)
        }
        val menuLabel = WeChatUiLogic.chooseCallMenuLabel(menuLabels, t.mode.isVoice, t.openedVideoEntry)
        // v0.7.6：标签集合没变时最多每 2 秒写一行，避免 500ms 一条把运行日志刷满
        val menuSig = "${menuLabels.sorted().take(20)}|${t.openedVideoEntry}|${t.clickedCallEntry}"
        if (menuSig != t.lastMenuDiagSig || now - t.lastMenuDiagAt >= 2_000L) {
            t.lastMenuDiagSig = menuSig
            t.lastMenuDiagAt = now
            ElderLog.log(
                applicationContext, "WX",
                "菜单页(窗口=$weChatWindows): 可点标签=${menuLabels.take(20)} 已展开视频=${t.openedVideoEntry} " +
                    "已点通话=${t.clickedCallEntry} 选择=$menuLabel",
            )
        }
        if (menuLabel != null) {
            if (now - t.lastClickAt < 1_100L) return
            // v0.7.4：候选 = 满足条件的全部同名项，先排除「上一次点过的同一位置」再取最靠上的。
            // 二级弹层出现后旧面板里的同名项还在原位置，资格被排除；新弹层里的项才会被选中。
            val all = nodes.filter { n ->
                WeChatUiLogic.matchesExact(n.text?.toString(), n.contentDescription?.toString(), listOf(menuLabel)) &&
                    boundsOf(n).let { it.top > h * 0.12 && it.height() in 1..700 && it.width() > 0 } &&
                    hasClickableSelfOrParent(n)
            }
            val freshKeys = WeChatUiLogic.filterFreshMenuTargets(
                all.map { WeChatUiLogic.MenuTarget(menuLabel, boundsOf(it).toShortString()) },
                t.lastMenuLabel, t.lastMenuRectKey,
            ).map { it.label to it.rectKey }.toSet()
            val target = all.filter { (menuLabel to boundsOf(it).toShortString()) in freshKeys }
                .minByOrNull { boundsOf(it).top }
            // 有同名项但全部是上次点过的旧位置：等二级弹层/页面变化，超时则走恢复流程
            val staleOnly = target == null && all.isNotEmpty()

            if (target != null) {
                val rect = boundsOf(target)
                val sig = "menu:$menuLabel:${rect.toShortString()}"
                t.sameClickCount = if (sig == t.lastClickRect) t.sameClickCount + 1 else 1
                t.lastClickRect = sig
                if (t.sameClickCount >= 4) {
                    recoverFromStuck(t, nodes)
                    return
                }
                val clicked = clickNodeOrParent(target)
                ElderLog.log(
                    applicationContext, "WX",
                    "点菜单「$menuLabel」${if (clicked) "成功" else "失败"} 第${t.sameClickCount}次 " +
                        "rect=${rect.toShortString()} 旧位置已排除=${t.lastMenuRectKey ?: "-"}",
                )
                if (clicked) {
                    t.lastClickAt = now
                    t.lastMenuLabel = menuLabel
                    t.lastMenuRectKey = rect.toShortString()
                    if (menuLabel == "视频通话" && t.mode.isVoice) {
                        // 语音模式下先点「视频通话」只是展开二级弹层，还没真正拨出；此时不启用呼叫页判定
                        t.openedVideoEntry = true
                        hint("正在选择「语音通话」…", 2_200L)
                    } else {
                        t.clickedCallEntry = true
                        hint("正在点「$menuLabel」…", 2_200L)
                    }
                    return
                }
            } else if (staleOnly) {
                // v0.7.6：上次 ACTION_CLICK 返回成功，但界面完全没变化（没有二级弹层 / 没进呼叫页）。
                // 个别微信控件会「假成功」，这里改成手势在旧位置补点一次再等 2.6 秒。
                if (!t.lastMenuClickByGesture && now - t.lastClickAt >= 1_200L) {
                    val retry = all.minByOrNull { boundsOf(it).top }
                    if (retry != null) {
                        val rect = boundsOf(retry)
                        val ok = tapCenter(rect)
                        t.lastMenuClickByGesture = true
                        t.lastClickAt = now
                        ElderLog.log(
                            applicationContext, "WX",
                            "菜单「$menuLabel」点了界面无变化，改手势补点一次 ${if (ok) "已派发" else "失败"} " +
                                "rect=${rect.toShortString()}",
                        )
                        hint("正在再点一次「$menuLabel」…", 2_000L)
                        return
                    }
                }
                if (now - t.lastClickAt > 2_600L) {
                    ElderLog.log(applicationContext, "WX", "菜单只有已点过的旧项(label=$menuLabel)，没有新弹层，进入恢复")
                    recoverFromStuck(t, nodes)
                    return
                }
            }
        }

        // 附件面板是否已展开：只统计屏幕中下部的提示词，避免聊天记录里出现「相册」「转账」误判
        val lowerLabels = HashSet<String>()
        for (n in nodes) {
            if (boundsOf(n).top < h * 0.35) continue
            n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { lowerLabels.add(it) }
            n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { lowerLabels.add(it) }
        }
        val panelOpen = WeChatUiLogic.isAttachPanelOpen(lowerLabels)

        // 面板没打开：再试一次聊天页右下角「+」（等过面板动画）。
        // v0.7.6：进入菜单阶段前已点过一次「+」，这里最多再试 2 次；首次用无障碍点击，第 2 次改用手势点
        // （个别微信版本 ACTION_CLICK 返回成功但界面无反应），仍打不开就明确结束，不再「恢复→回聊天页→再点」
        // 地循环，避免一直重复「正在打开聊天菜单…」。
        if (!panelOpen && now - t.phaseStartedAt > 1_800L && now - t.lastClickAt >= 1_800L) {
            if (t.menuOpenAttempts >= 3) {
                finish(
                    "微信聊天菜单没能打开，请手动点聊天页右下角的「+」，再选「" +
                        (if (t.mode.isVoice) "语音通话" else "视频通话") + "」",
                    isCallFailure = true,
                )
                return
            }
            val dm = resources.displayMetrics
            val attachBtn = findAttachButton(nodes, h) ?: findAttachFallback(nodes, h, dm.widthPixels)
            val byGesture = t.menuOpenAttempts >= 2 && attachBtn != null
            val plusClicked = when {
                attachBtn == null -> false
                byGesture -> tapCenter(boundsOf(attachBtn))
                else -> clickNodeOrParent(attachBtn)
            }
            ElderLog.log(
                applicationContext, "WX",
                "附件面板未展开，${if (byGesture) "手势" else "按钮"}重点「+」${if (plusClicked) "成功" else "失败"} " +
                    "第${t.menuOpenAttempts + 1}次 窗口=$weChatWindows rect=${attachBtn?.let { boundsOf(it).toShortString() } ?: "未找到"}",
            )
            t.menuOpenAttempts++
            t.lastClickAt = now
            t.phaseStartedAt = now
            if (plusClicked) {
                // 面板重新打开：新面板的菜单位置可以与之前相同，清掉「已点旧位置」标记
                t.lastMenuLabel = null
                t.lastMenuRectKey = null
                t.lastMenuClickByGesture = false
                hint("正在打开聊天菜单…", 2_000L)
            }
            return
        }

        // 新版菜单里先点了「视频通话」但二级弹层迟迟没出现「语音通话」
        if (t.openedVideoEntry && now - t.lastClickAt > 2_800L) {
            recoverFromStuck(t, nodes)
        }
    }

    /** 菜单连点无反应时收起面板回到聊天页重试（最多两次）；仍失败则停手并说明原因 */
    private fun recoverFromStuck(t: Task, nodes: List<AccessibilityNodeInfo>) {
        if (t.recoveryCount >= 2) {
            finish("没找到「${t.name}」的${t.mode.label}按钮，请手动点微信「+」选择", isCallFailure = true)
            return
        }
        t.recoveryCount++
        val h = resources.displayMetrics.heightPixels
        val atHome = countMainTabs(nodes, h) >= 2
        val inChat = nodes.any { n -> isEditableNode(n) && boundsOf(n).top > h * 0.5 } ||
            findAttachButton(nodes, h) != null ||
            nodes.any { n ->
                WeChatUiLogic.isAttachButton(n.text?.toString(), n.contentDescription?.toString()) ||
                    WeChatUiLogic.matchesExact(
                        n.text?.toString(), n.contentDescription?.toString(),
                        listOf("视频通话", "语音通话", "语音聊天", "视频聊天"),
                    )
            }
        if (!atHome && inChat) {
            ElderLog.log(applicationContext, "WX", "菜单操作无反应，按一次系统返回收起面板/回聊天页（第${t.recoveryCount}次）")
            performGlobalAction(GLOBAL_ACTION_BACK)
        } else {
            // 无法确认仍在聊天页：绝不按系统返回，避免把微信整个退出
            ElderLog.log(applicationContext, "WX", "菜单操作无反应，但无法确认仍在聊天页(atHome=$atHome inChat=$inChat)，不按返回")
        }
        t.openedVideoEntry = false
        t.phase = PHASE_FIND_CONTACT
        t.clickedContactsTab = true
        t.lastClickRect = ""
        t.sameClickCount = 0
        t.lastSearchQuery = ""
        t.clickedCallEntry = false
        t.inputAttempts = 0
        t.menuOpenAttempts = 0
        t.lastMenuLabel = null
        t.lastMenuRectKey = null
        t.lastMenuClickByGesture = false
        t.lastMenuDiagSig = ""
        t.clickedContactAt = 0L
        t.searchSubmitClickCount = 0
        t.lastSearchSubmitAt = 0L
        t.focusClickCount = 0
        t.phaseStartedAt = SystemClock.uptimeMillis()
        t.lastClickAt = t.phaseStartedAt
    }

    /** 每轮定时器写一行诊断：节点数量、识别到的入口、搜索框/输入框，以及顶部与底部区域文案 */
    private fun logSnapshot(t: Task, nodes: List<AccessibilityNodeInfo>, h: Int, now: Long, weChatWindows: Int) {
        try {
            val tabs = countMainTabs(nodes, h)
            val search = findSearchEntry(nodes, h) != null
            val attach = findAttachButton(nodes, h) != null
            val edits = ArrayList<String>(3)
            for (n in nodes) {
                if (!isEditableNode(n)) continue
                val b = boundsOf(n)
                edits.add("('${n.text?.toString()?.replace("\n", " ")?.take(20).orEmpty()}' top=${b.top} focus=${n.isFocused})")
                if (edits.size >= 3) break
            }
            val top = regionLabels(nodes, h, 0f, 0.32f, 10)
            val bottom = regionLabels(nodes, h, 0.70f, 1.01f, 12)
            ElderLog.log(
                applicationContext, "WX",
                "tick#${t.tickCount} +${now - t.startedAt}ms phase=${if (t.phase == PHASE_FIND_CONTACT) "找人" else "菜单"} " +
                    "name=「${t.name}」 nodes=${nodes.size} 微信窗口=$weChatWindows tabs=$tabs search=$search attach=$attach " +
                    "edit=[${edits.joinToString(",")}] 顶=[$top] 底=[$bottom]",
            )
        } catch (_: Throwable) {}
    }


    companion object {
        @SuppressLint("StaticFieldLeak")
        @Volatile var instance: WeChatCallAccessibilityService? = null
            private set

        private const val FIRST_DELAY_MS = 1_000L
        /** v0.7.4：参考奶奶的家 500ms 看门狗节奏，缩短微信界面变化后的等待 */
        private const val TICK_MS = 500L
        private const val TIMEOUT_MS = 45_000L
        private const val QR_TIMEOUT_MS = 40_000L
        /** v0.12.2：冷启动微信/支付宝的等待时间（真机冷启动可到 6~12 秒）；期间没进入应用不判成「已离开」 */
        private const val QR_ENTER_TIMEOUT_MS = 18_000L
        private const val LEAVE_CANCEL_MS = 4_000L
        private const val PHASE_FIND_CONTACT = 0
        private const val PHASE_MENU = 1
        /** 来电观察节奏：800ms 一次足够跟上微信来电弹窗 */
        private const val WATCHER_TICK_MS = 800L
        private const val WX_RETURN_TICK_MS = 1_000L
        private const val WX_FAIL_RETURN_DELAY_MS = 2_500L
        /** v0.8.0：自检只读检测的轮询间隔与总超时（等微信冷启动完成） */
        private const val PROBE_FIRST_DELAY_MS = 1_200L
        private const val PROBE_TICK_MS = 500L
        private const val PROBE_TIMEOUT_MS = 8_000L
    }
}
