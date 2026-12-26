package io.github.yaoiwi.anxinlauncher

/**
 * 微信 / 支付宝「收款码」「付款码」「扫一扫」的纯逻辑（v0.5.0）。
 *
 * 设计原则：
 *  - 优先尝试官方 URI scheme 或启动参数直接唤起：
 *    支付宝扫一扫 / 收款码 / 付款码走 scheme（并带第二种 scheme 兜底），
 *    微信扫一扫 / 付款码 / 收款码走微信快捷方式启动参数：
 *    扫一扫直接进取景页，付款码直接进付款码页，收款码先直达「收付款」聚合页再自动点一次「二维码收款」；
 *  - 收款码 / 扫一扫拉不起时由无障碍服务在 **前台可见界面** 按步骤点按候选文案；
 *  - 付款码（v0.15.33）只做「启动参数 / scheme 直达 + 到达监看」，**绝不自动点按**任何
 *    支付界面的按钮，参数失效时只提示老人手动进入；
 *  - 只点「我 / 服务 / 收付款 / 二维码收款 / 扫一扫」这类正向入口，绝不碰支付确认、转账、
 *    「立即付款」等敏感按钮；
 *  - 一旦到达目标页面或超时/离开应用立即停手，交还老人手动操作。
 *  - 全部文案集中在此，微信/支付宝改版时只改这一处。
 */
object ElderQrUiLogic {
    const val WECHAT_PKG = "com.tencent.mm"
    const val ALIPAY_PKG = "com.eg.android.AlipayGphone"

    /** 尝试直接打开的 URI scheme；null 表示没有可靠 scheme，走启动参数或无障碍步骤 */
    fun directUri(key: String): String? = when (key) {
        // 支付宝扫一扫：社区长期验证可用的入口（非官方文档）
        ElderGuard.ACTION_ALIPAY_SCAN -> "alipayqr://platformapi/startapp?saId=10000007"
        // v0.11.1 修复：收款码只能用 20000123；20000056 是「付款码（向商家付款）」，绝不能用在收款码磁贴
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> "alipays://platformapi/startapp?saId=20000123"
        // v0.15.33：付款码磁贴专用入口（与收款码 20000123 严格区分）
        ElderGuard.ACTION_ALIPAY_PAY -> "alipays://platformapi/startapp?saId=20000056"
        // v0.12.2：微信扫一扫不再尝试 weixin://dl/scan（真机 8.0.80 会卡加载页）
        // 微信付款码、收款码同理不走 scheme，改用微信快捷方式启动参数（见下）
        ElderGuard.ACTION_WX_SCAN, ElderGuard.ACTION_WX_PAY, ElderGuard.ACTION_WX_RECEIVE_QR -> null
        else -> null
    }

    /**
     * v0.15.34：支付宝 scheme 的第二种写法兜底（与主入口参数完全一致，只是 scheme 前缀不同）。
     * 个别版本/机型只认其中一种，主入口解析失败时按顺序再试一次；微信没有 scheme 兜底。
     */
    fun directUriFallbacks(key: String): List<String> = when (key) {
        ElderGuard.ACTION_ALIPAY_SCAN -> listOf("alipays://platformapi/startapp?saId=10000007")
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> listOf("alipayqr://platformapi/startapp?saId=20000123")
        ElderGuard.ACTION_ALIPAY_PAY -> listOf("alipayqr://platformapi/startapp?saId=20000056")
        else -> emptyList()
    }

    /**
     * v0.15.32：微信扫一扫的「启动参数直达」——参考小米支付小部件/系统快捷方式的做法：
     * 正常启动微信（MAIN/LAUNCHER 的 LauncherUI）并附带 LauncherUI.From.Scaner.Shortcut=true，
     * 微信启动后自己进入扫一扫页，不依赖无障碍点按。
     * 不写进 directUri：它不是 URI scheme，旧测试与语义保持 scheme 专用。
     */
    const val WX_SCAN_SHORTCUT_EXTRA = "LauncherUI.From.Scaner.Shortcut"

    /**
     * v0.15.33：微信付款码「启动参数直达」——与微信 App Shortcuts / 小米支付小部件同款：
     * Intent action=com.tencent.mm.action.BIZSHORTCUT，
     * extra LauncherUI.Shortcut.LaunchType=launch_type_offline_wallet，
     * 微信启动后直接进入「向商家付款」付款码页。
     */
    const val WX_PAY_SHORTCUT_ACTION = "com.tencent.mm.action.BIZSHORTCUT"
    const val WX_PAY_LAUNCH_TYPE_EXTRA = "LauncherUI.Shortcut.LaunchType"
    const val WX_PAY_LAUNCH_TYPE_VALUE = "launch_type_offline_wallet"

    /**
     * v0.15.34：微信收款码没有单独的「直达收款码页」启动参数，微信自己的长按快捷方式「收付款」
     * 也是先用 launch_type_offline_wallet 打开「收付款」聚合页，再点「二维码收款」。
     * 所以收款码复用同一条启动参数先直达聚合页，再由无障碍只点一次「二维码收款」；
     * 参数被个别版本忽略时自动退回原来的首页 4 步流程。
     */
    fun usesWxOfflineWalletShortcut(key: String): Boolean =
        key == ElderGuard.ACTION_WX_PAY || key == ElderGuard.ACTION_WX_RECEIVE_QR

    /**
     * 是否有「无需无障碍即可到达目标页」的直达方式：支付宝三个入口（scheme）、微信扫一扫/付款码（启动参数）。
     * 微信收款码的启动参数只到「收付款」聚合页（默认是付款码），还要无障碍点一次「二维码收款」，
     * 因此这里仍为 false；无障碍未开时不会用参数拉起，避免把付款码页误当收款码展示。
     */
    fun hasDirectEntry(key: String): Boolean =
        directUri(key) != null ||
            key == ElderGuard.ACTION_WX_SCAN ||
            key == ElderGuard.ACTION_WX_PAY

    fun packageOf(key: String): String? = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR, ElderGuard.ACTION_WX_SCAN, ElderGuard.ACTION_WX_PAY -> WECHAT_PKG
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR, ElderGuard.ACTION_ALIPAY_SCAN, ElderGuard.ACTION_ALIPAY_PAY -> ALIPAY_PKG
        else -> null
    }

    fun isReceiveQr(key: String): Boolean =
        key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR

    /** v0.15.33：付款码——只做启动参数/scheme 直达 + 到达监看，不自动点按任何支付界面按钮 */
    fun isPayCode(key: String): Boolean =
        key == ElderGuard.ACTION_WX_PAY || key == ElderGuard.ACTION_ALIPAY_PAY

    /** 到达目标页的特征文案（出现即停手并提示老人）；收款码故意不含付款码相关文案，避免停在收付款页把付款码当收款码 */
    fun doneMarkers(key: String): List<String> = when (key) {
        // v0.15.34：「二维码收款」在收付款聚合页里只是入口文案，不能当到达标志；
        // 改用只在收款码页出现的操作文案，避免停在聚合页（付款码页）时误报收款码已打开
        ElderGuard.ACTION_WX_RECEIVE_QR -> listOf("保存收款码", "保存图片", "设置金额", "收款小账本")
        // 扫一扫页面独有的「取景框」提示；首页按钮也叫「扫一扫」，不能当到达标志
        ElderGuard.ACTION_WX_SCAN -> listOf("将二维码", "扫一扫二维码", "轻触照亮", "扫描二维码")
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> listOf("二维码收款", "收钱码")
        ElderGuard.ACTION_ALIPAY_SCAN -> listOf("将二维码", "扫一扫二维码", "对准二维码")
        // 微信「收付款」页顶部即「向商家付款」付款码；支付宝付款码页含「付款码 / 向商家付款」
        ElderGuard.ACTION_WX_PAY -> listOf("向商家付款", "付款码")
        ElderGuard.ACTION_ALIPAY_PAY -> listOf("付款码", "向商家付款")
        else -> emptyList()
    }

    /** 每一步允许点按的候选文案（纯文本，精确匹配；不靠颜色单独传意） */
    fun stepCandidates(key: String, phase: Int): List<String> = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR -> when (phase) {
            // v0.15.34：启动参数直达「收付款」聚合页后，第一眼就能看到「二维码收款」，直接点它；
            // 参数被忽略回到微信首页时，再按原路点「我 → 服务 → 收付款 → 二维码收款」
            0 -> listOf("二维码收款", "我", "微信")
            1 -> listOf("服务", "支付")
            2 -> listOf("收付款", "收钱")
            3 -> listOf("二维码收款", "收款码")
            else -> emptyList()
        }
        ElderGuard.ACTION_WX_SCAN -> when (phase) {
            // v0.12.1：先找微信首页可能露出的「扫一扫」；没有就点右上角「+」，弹出菜单后再点「扫一扫」
            // v0.15.11：追加「更多选项 / More」兼容不同版本与英文描述；tickQr 实际选点还带位置约束
            0 -> listOf("扫一扫", "+", "更多功能按钮", "更多功能", "更多", "更多选项", "More")
            1 -> listOf("扫一扫")
            else -> emptyList()
        }
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> when (phase) {
            0 -> listOf("收付款", "收款")
            1 -> listOf("二维码收款", "收款码")
            else -> emptyList()
        }
        ElderGuard.ACTION_ALIPAY_SCAN -> when (phase) {
            0 -> listOf("扫一扫")
            else -> emptyList()
        }
        else -> emptyList()
    }

    /** 该动作一共有几步（最后一步完成后弹出提示并停手）；付款码为 0：只监看不自动点 */
    fun stepCount(key: String): Int = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR -> 4
        ElderGuard.ACTION_WX_SCAN -> 2
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> 2
        ElderGuard.ACTION_ALIPAY_SCAN -> 1
        else -> 0
    }

    /** 在可见文案集合中挑出当前步骤的首个候选文案（归一化后精确匹配，兼容装饰性符号） */
    fun chooseStep(key: String, phase: Int, visibleLabels: Set<String>): String? {
        val candidates = stepCandidates(key, phase).map { WeChatUiLogic.normalizeLabel(it) }
        val visible = visibleLabels.map { WeChatUiLogic.normalizeLabel(it) }.toSet()
        return candidates.firstOrNull { it in visible }
    }

    /**
     * 点完这一步后下一阶段编号：微信扫一扫点到「扫一扫」（无论首页还是「+」菜单里）即已到目标，
     * 直接置为完成，避免再去找「+」；
     */
    fun phaseAfterClick(key: String, phase: Int, clickedLabel: String): Int {
        val label = WeChatUiLogic.normalizeLabel(clickedLabel)
        if (key == ElderGuard.ACTION_WX_SCAN && label == "扫一扫") return stepCount(key)
        // v0.15.34：微信收款码点到「二维码收款」后不直接报成功，停在原阶段等下一 tick 校验
        // 收款码页专属文案（保存收款码/设置金额…）；仍在聚合页则重试入口，避免把付款码页当收款码页
        if (key == ElderGuard.ACTION_WX_RECEIVE_QR && label == "二维码收款") return phase
        return phase + 1
    }

    /**
     * v0.12.1 起的旧判定（仅保留给历史测试，生产逻辑已统一用 hasDirectEntry + ElderQrLauncher）：
     * 当时只有支付宝扫一扫/收款码有可靠 scheme，微信两个入口仍需无障碍点按。
     */
    fun canOpenWithoutAccessibility(key: String): Boolean =
        key == ElderGuard.ACTION_ALIPAY_SCAN || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR

    /** 是否已经停在目标页（用于 scheme 直接打开成功时及时收手） */
    fun isAtTarget(key: String, texts: Collection<String>): Boolean {
        val markers = doneMarkers(key)
        return markers.any { marker -> texts.any { it.contains(marker) } }
    }

    /** 微信首页右上角「+」弹出的菜单是否已展开（发起群聊 + 添加朋友/收付款 同时出现才算，避免单看「收付款」误判） */
    fun isWxPlusMenuOpen(labels: Collection<String>): Boolean {
        val norm = labels.map { WeChatUiLogic.normalizeLabel(it) }.toSet()
        return "发起群聊" in norm && ("添加朋友" in norm || "收付款" in norm)
    }

    /**
     * v0.15.11：微信扫一扫取景页判定。
     * 除了经典取景提示文案，兼容新版微信取景页只露出「扫一扫 / 识物 / 翻译」底部模式标签的情况；
     * 同时要求「扫一扫」本身是可点标签，避免聊天正文里出现「将二维码」等字样误判。
     */
    fun isWeChatScanPage(labels: Collection<String>, clickableLabels: Collection<String>): Boolean {
        if (isAtTarget(ElderGuard.ACTION_WX_SCAN, labels)) return true
        val clickNorm = clickableLabels.map { WeChatUiLogic.normalizeLabel(it) }.toSet()
        return "扫一扫" in clickNorm && ("识物" in clickNorm || "翻译" in clickNorm)
    }

    /** 节点区域是否是一个真实可见、非全屏容器的控件/行（过滤 top=0、0×0、整页列表等假目标） */
    fun isValidTargetBounds(left: Int, top: Int, right: Int, bottom: Int, screenW: Int, screenH: Int): Boolean {
        if (screenW <= 0 || screenH <= 0) return false
        val w = right - left
        val h = bottom - top
        if (w <= 0 || h <= 0) return false
        if (right <= 0 || bottom <= 0 || left >= screenW || top >= screenH) return false
        if (w > (screenW * 0.98f).toInt() || h > (screenH * 0.25f).toInt()) return false
        return true
    }

    /** 右上角「+」按钮位置约束：排除左侧搜索图标（约 0.72~0.79w）、横跨顶栏的容器和聊天正文里的「+」 */
    fun isTopRightPlusBounds(left: Int, top: Int, right: Int, bottom: Int, screenW: Int, screenH: Int): Boolean {
        if (!isValidTargetBounds(left, top, right, bottom, screenW, screenH)) return false
        val w = right - left
        val h = bottom - top
        return left >= (screenW * 0.80f).toInt() &&
            top < (screenH * 0.13f).toInt() &&
            bottom > (screenH * 0.025f).toInt() &&
            bottom <= (screenH * 0.22f).toInt() &&
            w <= (screenW * 0.18f).toInt() &&
            h <= (screenH * 0.10f).toInt()
    }

    /** 「+」弹出菜单里的菜单项区域：位于屏幕上半部偏右，排除底层「发现」页的「扫一扫」等远处同名项 */
    fun isPlusMenuItemBounds(left: Int, top: Int, right: Int, bottom: Int, screenW: Int, screenH: Int): Boolean {
        if (!isValidTargetBounds(left, top, right, bottom, screenW, screenH)) return false
        return top in ((screenH * 0.03f).toInt()..(screenH * 0.55f).toInt()) &&
            right >= (screenW * 0.55f).toInt()
    }

    fun successMessage(key: String): String = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR, ElderGuard.ACTION_ALIPAY_RECEIVE_QR ->
            "收款码已打开，请把手机屏幕给对方扫"
        ElderGuard.ACTION_WX_PAY, ElderGuard.ACTION_ALIPAY_PAY ->
            "付款码已打开，请向商家出示（请先确认金额）"
        else -> "扫一扫已打开，对准对方的二维码即可"
    }

    /** v0.15.33：超时后按动作给出针对性的手动指引（付款码不自动点按，需要说清点哪里） */
    fun timeoutMessage(key: String): String = when (key) {
        ElderGuard.ACTION_WX_SCAN -> "自动打开超时，已停在当前页面，请手动点微信「+ → 扫一扫」"
        ElderGuard.ACTION_WX_RECEIVE_QR -> "收款码没能自动打开，请点页面上的「二维码收款」（别把付款码给对方扫）"
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> "自动打开超时，已停在当前页面，请在支付宝点「收付款 → 收款」"
        ElderGuard.ACTION_ALIPAY_SCAN -> "自动打开超时，已停在当前页面，请手动点支付宝「扫一扫」"
        ElderGuard.ACTION_WX_PAY -> "付款码没能自动打开，请手动点微信右上角「+ → 收付款」"
        ElderGuard.ACTION_ALIPAY_PAY -> "付款码没能自动打开，请手动点支付宝首页「收付款」"
        else -> "自动打开超时，已停在当前页面，请手动操作"
    }
}
