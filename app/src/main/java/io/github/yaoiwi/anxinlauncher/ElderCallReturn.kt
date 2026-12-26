package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.Intent

/**
 * 通话结束自动回桌面（v0.12.0 系统电话起，v0.15.0 扩展微信主动通话与防拽回）：
 * - 系统电话：只处理从安心桌面拨出且接通（OFFHOOK）的电话，挂断（IDLE）后自动回桌面；
 * - 微信语音/视频：只处理从安心桌面发起并已进入呼叫页的通话，挂断后回到聊天页持续数秒才拉回；
 * - 防拽回：如果老人/子女在挂断前主动切去了别的第三方 App，绝不强行拉回；
 * - 可在「通话与微信 → 挂断电话自动回桌面」统一开关。
 */
object ElderCallReturn {
    /** 从桌面发起拨号到电话接通（OFFHOOK）之间允许的最大间隔 */
    const val DIAL_LINK_MS = 10 * 60_000L

    /** 连续自动回桌面最小间隔，防止连拉 */
    const val AUTO_RETURN_COOLDOWN_MS = 15_000L

    /**
     * v0.15.0：挂断电话准备拉回桌面前，根据当前前台包名判断是否应拉回。
     * - 前台未知 / 仍在本桌面 / 在电话、拨号盘或系统界面 → 拉回；
     * - 前台是其他第三方 App（用户挂断前主动切走了）→ 不拉回（防拽回）。
     */
    fun shouldPullHomeForCallEnd(foregroundPkg: String?, ownPkg: String): Boolean {
        if (foregroundPkg.isNullOrBlank()) return true
        if (foregroundPkg == ownPkg) return true
        if (isNeutralSystemOrPhonePkg(foregroundPkg)) return true
        return false
    }

    /** v0.15.1：挂断瞬间缓存前台包名的最长可接受年龄（超过即视为旧值，不用来防拽回） */
    const val FG_CACHE_MAX_AGE_MS = 3_000L

    /**
     * v0.15.1：系统电话挂断决定前台包名。
     * 服务 xml 限定 packageNames=微信，事件回调收不到电话/其他 App 切换，
     * 旧缓存可能停留在几分钟前，因此优先用挂断时实时读到的 livePkg；
     * 实时读取失败（如界面切换过渡帧）才回退到 3 秒内的新鲜缓存，再拿不到按未知处理。
     */
    fun resolveCallEndForeground(
        livePkg: String?,
        cachedPkg: String?,
        cachedAgeMs: Long,
        maxCacheAgeMs: Long = FG_CACHE_MAX_AGE_MS,
    ): String? {
        if (!livePkg.isNullOrBlank()) return livePkg
        if (!cachedPkg.isNullOrBlank() && cachedAgeMs in 0..maxCacheAgeMs) return cachedPkg
        return null
    }

    /** v0.15.1：微信通话小窗/悬浮窗宽度判定（窗口宽度不足屏幕宽 60% 视为悬浮小窗，不算挂断） */
    fun isFloatingWindowWidth(maxWindowWidthPx: Int, screenWidthPx: Int): Boolean =
        screenWidthPx > 0 && maxWindowWidthPx in 1 until (screenWidthPx * 0.60f).toInt()

    internal fun isNeutralSystemOrPhonePkg(pkg: String): Boolean {
        val p = pkg.lowercase()
        if (p == "android" || p == "com.android.systemui" || p.endsWith(".systemui")) return true
        if ("incallui" in p || "dialer" in p || "permissioncontroller" in p || "packageinstaller" in p) return true
        return WeChatUiLogic.isPermissionDialogPackage(p)
    }

    /**
     * 纯函数：这次 OFFHOOK 是否算「从安心桌面拨出的电话」。
     * 只有拨号后 [DIAL_LINK_MS] 内接通才算，避免标记过期误判后来的来电 / 其他电话。
     */
    fun isLauncherCall(launcherDialAtMs: Long, offhookAtMs: Long, enabled: Boolean): Boolean =
        enabled && launcherDialAtMs > 0L && offhookAtMs >= launcherDialAtMs &&
            offhookAtMs - launcherDialAtMs <= DIAL_LINK_MS

    fun markLaunchedFromHome(context: Context) {
        try { ElderPrefs(context).callFromHomeAtMs = System.currentTimeMillis() } catch (_: Throwable) {}
    }

    fun clear(context: Context) {
        try { ElderPrefs(context).callFromHomeAtMs = 0L } catch (_: Throwable) {}
    }

    /** 持久化接通记录的最长合理通话时长（防异常时间戳导致隔天误触发） */
    const val PERSISTED_CALL_MAX_MS = 12 * 60 * 60_000L

    /**
     * v0.15.2：进程在通话中途被杀、挂断广播拉起新进程时，用持久化的 OFFHOOK 时间判断这是否是一次
     * 「从桌面拨出且已接通」的电话挂断。纯函数便于单测。
     */
    fun shouldReturnForPersistedCall(offhookAtMs: Long, idleAtMs: Long, enabled: Boolean): Boolean =
        enabled && offhookAtMs > 0L && idleAtMs >= offhookAtMs && idleAtMs - offhookAtMs <= PERSISTED_CALL_MAX_MS

    fun markCallConnectedFromHome(context: Context) {
        try { ElderPrefs(context).callFromHomeOffhookAtMs = System.currentTimeMillis() } catch (_: Throwable) {}
    }

    fun clearCallConnected(context: Context) {
        try { ElderPrefs(context).callFromHomeOffhookAtMs = 0L } catch (_: Throwable) {}
    }

    /**
     * v0.15.4：通话中又有新来电响铃（呼叫等待）时，不应把当前已接通通话的回桌面追踪标记清掉。
     * 只有非通话状态下的全新来电响铃才清理上一次残留拨号/接通标记。
     */
    fun shouldClearTrackingOnRinging(previousState: String?, persistedOffhookAtMs: Long): Boolean =
        previousState != "OFFHOOK" && persistedOffhookAtMs <= 0L

    /**
     * v0.15.6：挂断后 1 秒延迟执行回桌面前的二次复查——这 1 秒内若来了新电话（响铃/接通）、
     * 或老人又主动拨出了新号码，放弃拉回桌面，避免把刚弹出的来电/拨号界面拽走。
     */
    fun shouldRunDelayedCallReturn(
        callStateNow: String?,
        newDialAtMs: Long,
        idleAtMs: Long,
        offhookAtMs: Long,
    ): Boolean {
        if (callStateNow == "RINGING" || callStateNow == "OFFHOOK") return false
        if (newDialAtMs > idleAtMs) return false
        if (offhookAtMs > 0L) return false
        return true
    }

    fun enabled(context: Context): Boolean =
        try { ElderPrefs(context).returnHomeAfterCall } catch (_: Throwable) { false }

    fun dialAtMs(context: Context): Long =
        try { ElderPrefs(context).callFromHomeAtMs } catch (_: Throwable) { 0L }

    /** 把安心桌面拉回前台；后台启动被 ROM 拦截时静默失败，不影响正常使用 */
    fun returnHome(context: Context): Boolean {
        return try {
            context.startActivity(
                Intent(context, ElderHomeActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
            )
            true
        } catch (_: Throwable) { false }
    }

    /**
     * v0.15.0/v0.15.1：微信通话「挂断自动回桌面」状态机（纯逻辑，JVM 单测覆盖）。
     * v0.15.1：
     * - 追踪范围扩展到进入过呼叫页/通话中的来电（统一受挂断回桌面开关控制）；
     * - 默认需连续 7 次（约 7 秒）在可读、非悬浮窗的微信非通话页面上才确认挂断，防节点偶发丢字误拉回；
     * - 读不到文字（uiReadable=false）、权限/系统遮挡（isNeutralWindow）、通话悬浮小窗（isFloatingWindow）一律不计数并清零计数。
     */
    class WxCallReturnTracker(
        val confirmMissingTicks: Int = 7,
    ) {
        @Volatile var active: Boolean = false
            private set
        private var missingTicks: Int = 0
        private var lastReturnAtMs: Long = -AUTO_RETURN_COOLDOWN_MS

        enum class Action { KEEP_WATCHING, RETURN_HOME, STOP_TRACKING }

        fun reset() {
            active = false
            missingTicks = 0
        }

        /** 无障碍在自动化中确认进入微信呼叫页时调用（只此时打标，确保是本桌面发起的呼叫） */
        fun markEnteredCall() {
            active = true
            missingTicks = 0
        }

        fun step(
            nowMs: Long,
            foregroundPkg: String?,
            ownPkg: String,
            wechatPkg: String = "com.tencent.mm",
            inCall: Boolean,
            isNeutralWindow: Boolean,
            enabled: Boolean,
            uiReadable: Boolean = true,
            isFloatingWindow: Boolean = false,
        ): Action {
            if (!enabled || !active) {
                active = false
                return Action.STOP_TRACKING
            }
            // 看不清界面 / 系统遮挡 / 通话悬浮小窗：不能当作挂断证据，清零累计并继续观察
            if (isFloatingWindow || isNeutralWindow || foregroundPkg.isNullOrBlank() || !uiReadable) {
                missingTicks = 0
                return Action.KEEP_WATCHING
            }

            if (foregroundPkg == wechatPkg) {
                if (inCall) {
                    missingTicks = 0
                    return Action.KEEP_WATCHING
                }
                missingTicks += 1
                if (missingTicks >= confirmMissingTicks) {
                    active = false
                    if (nowMs - lastReturnAtMs >= AUTO_RETURN_COOLDOWN_MS) {
                        lastReturnAtMs = nowMs
                        return Action.RETURN_HOME
                    }
                    return Action.STOP_TRACKING
                }
                return Action.KEEP_WATCHING
            }

            if (foregroundPkg == ownPkg) {
                active = false
                return Action.STOP_TRACKING
            }

            // 其余情况：用户主动切去了其他第三方 App —— 不强行拽回，直接结束追踪
            active = false
            return Action.STOP_TRACKING
        }
    }
}
