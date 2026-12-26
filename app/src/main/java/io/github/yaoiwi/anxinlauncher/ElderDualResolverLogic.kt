package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.32：MIUI / HyperOS「系统级双开选择框」的识别与自动点选纯逻辑（不依赖 Android，可 JVM 单测）。
 *
 * 背景：在 MIUI / HyperOS 上，第三方桌面调用 LauncherApps.startMainActivity 启动双开空间
 * （XSpace，userId 999）时，系统服务 XSpaceManagerServiceImpl.checkXSpaceControl 会拦截调用，
 * 并弹出 com.miui.securitycore/.xspace.ui.activity.XSpaceResolveActivity，让用户在
 * 「原始应用 / 双开应用」之间再选一次——这是系统行为，和本应用自己的默认记忆无关。
 * 无 root 的可行绕过是：无障碍服务在这段很短的时间窗内识别该窗口并按已记住的目标自动点选。
 *
 * 只做两件事：判断窗口是否属于 MIUI 选择框、按精确文案挑要点的选项；绝不点其他按钮。
 */
object ElderDualResolverLogic {
    const val MIUI_RESOLVER_PKG = "com.miui.securitycore"

    /** 主空间选项文案（覆盖不同 MIUI / HyperOS 版本；归一化后精确匹配） */
    val MAIN_LABELS: List<String> = listOf("原始应用", "主应用", "原应用", "本应用")

    /** 双开空间选项文案 */
    val DUAL_LABELS: List<String> = listOf("双开应用", "应用双开", "分身应用", "克隆应用", "分身")

    fun isMiuiResolverWindow(packageName: String?, classNameHint: String? = null): Boolean {
        if (packageName == MIUI_RESOLVER_PKG) return true
        return !classNameHint.isNullOrBlank() &&
            classNameHint.contains("XSpaceResolve", ignoreCase = true)
    }

    /**
     * 在当前窗口可见文案里挑出要点击的选项：
     * - wantDual = true 选双开空间（「双开应用」等），false 选主空间（「原始应用」等）；
     * - 只认精确文案，找不到返回 null（界面还没加载完，继续等下一轮，绝不乱点）。
     */
    fun pickLabel(visible: Collection<String>, wantDual: Boolean): String? {
        val wanted = if (wantDual) DUAL_LABELS else MAIN_LABELS
        val normalized = visible.map { WeChatUiLogic.normalizeLabel(it) }.toSet()
        return wanted.firstOrNull { WeChatUiLogic.normalizeLabel(it) in normalized }
    }

    /** 自动点选时间窗：点双开卡片后 10 秒内等 MIUI 选择框出现（足够冷启动，结束后不再干预界面） */
    const val PICK_WINDOW_MS: Long = 10_000L

    /** 轮询间隔：选择框出现后最多约 0.3 秒内自动点掉 */
    const val PICK_TICK_MS: Long = 300L
}
