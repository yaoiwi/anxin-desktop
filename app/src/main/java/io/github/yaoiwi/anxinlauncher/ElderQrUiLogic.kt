package io.github.yaoiwi.anxinlauncher

/**
 * 微信 / 支付宝「收款码」与「扫一扫」的纯逻辑（v0.5.0）。
 *
 * 设计原则：
 *  - 优先尝试官方 URI scheme 直接唤起（支付宝扫一扫有公开 scheme；微信没有公开收款码 scheme）；
 *  - 拉起应用后由无障碍服务在 **前台可见界面** 按步骤点按候选文案；
 *  - 只点「我 / 服务 / 收付款 / 二维码收款 / 扫一扫」这类正向入口，绝不碰支付确认、转账、
 *    「付款码」「立即付款」等敏感按钮；
 *  - 一旦到达目标页面或超时/离开应用立即停手，交还老人手动操作。
 *  - 全部文案集中在此，微信/支付宝改版时只改这一处。
 */
object ElderQrUiLogic {
    const val WECHAT_PKG = "com.tencent.mm"
    const val ALIPAY_PKG = "com.eg.android.AlipayGphone"

    /** 尝试直接打开的 URI scheme；null 表示没有可靠 scheme，走无障碍步骤 */
    fun directUri(key: String): String? = when (key) {
        // 支付宝扫一扫：社区长期验证可用的入口（非官方文档）
        ElderGuard.ACTION_ALIPAY_SCAN -> "alipayqr://platformapi/startapp?saId=10000007"
        // v0.11.1 修复：收款码只能用 20000123；20000056 是「付款码（向商家付款）」，绝不能用在收款码磁贴
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> "alipays://platformapi/startapp?saId=20000123"
        // v0.12.2：微信扫一扫不再尝试 weixin://dl/scan（真机 8.0.80 会卡加载页）
        ElderGuard.ACTION_WX_SCAN -> null
        else -> null
    }

    /**
     * v0.15.32：微信扫一扫的「启动参数直达」——参考小米支付小部件/系统快捷方式的做法：
     * 正常启动微信（MAIN/LAUNCHER 的 LauncherUI）并附带 LauncherUI.From.Scaner.Shortcut=true，
     * 微信启动后自己进入扫一扫页，不依赖无障碍点按。
     * 不写进 directUri：它不是 URI scheme，旧测试与语义保持 scheme 专用。
     */
    const val WX_SCAN_SHORTCUT_EXTRA = "LauncherUI.From.Scaner.Shortcut"

    /** 是否有「无需无障碍」的直达方式（Alipay scheme 或 微信扫一扫启动参数） */
    fun hasDirectEntry(key: String): Boolean =
        directUri(key) != null || key == ElderGuard.ACTION_WX_SCAN

    fun packageOf(key: String): String? = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR, ElderGuard.ACTION_WX_SCAN -> WECHAT_PKG
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR, ElderGuard.ACTION_ALIPAY_SCAN -> ALIPAY_PKG
        else -> null
    }

    fun isReceiveQr(key: String): Boolean =
        key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR

    /** 到达目标页的特征文案（出现即停手并提示老人）；收款码故意不含付款码相关文案，避免停在收付款页把付款码当收款码 */
    fun doneMarkers(key: String): List<String> = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR -> listOf("二维码收款")
        // 扫一扫页面独有的「取景框」提示；首页按钮也叫「扫一扫」，不能当到达标志
        ElderGuard.ACTION_WX_SCAN -> listOf("将二维码", "扫一扫二维码", "轻触照亮", "扫描二维码")
        ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> listOf("二维码收款", "收钱码")
        ElderGuard.ACTION_ALIPAY_SCAN -> listOf("将二维码", "扫一扫二维码", "对准二维码")
        else -> emptyList()
    }

    /** 每一步允许点按的候选文案（纯文本，精确匹配；不靠颜色单独传意） */
    fun stepCandidates(key: String, phase: Int): List<String> = when (key) {
        ElderGuard.ACTION_WX_RECEIVE_QR -> when (phase) {
            0 -> listOf("我", "微信")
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

    /** 该动作一共有几步（最后一步完成后弹出提示并停手） */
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
        return phase + 1
    }

    /** 支付宝扫一扫/收款码有可靠的 URL scheme，可在无障碍未开启时直接打开；微信两个入口仍需无障碍点按 */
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
        else -> "扫一扫已打开，对准对方的二维码即可"
    }
}
