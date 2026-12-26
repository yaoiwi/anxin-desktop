package io.github.yaoiwi.anxinlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import java.util.Locale

enum class WeChatCallMode(val label: String) {
    VOICE("语音"),
    VIDEO("视频"),
    ;

    val isVoice: Boolean get() = this == VOICE
}

/**
 * 微信界面上匹配用的纯文本逻辑（不依赖 Android 节点，JVM 单测可直接覆盖）。
 * 说明：微信版本升级会调整菜单文案，所以文案集中在这里维护，改一处即可。
 */
object WeChatUiLogic {
    val WECHAT_PKG = "com.tencent.mm"

    /**
     * v0.15.6：从窗口候选包名里挑选真实前台包名——优先 isActive 窗口，避免把后台未销毁的
     * 高 layer 应用窗口误判成前台，导致「用户已挂断但以为切去别的 App」而提前停止回桌面观察。
     */
    fun pickForegroundWindowPkg(
        activeWindowPkgs: List<String?>,
        appWindowPkgs: List<String?>,
        isImePkg: (String) -> Boolean,
    ): String? {
        for (p in activeWindowPkgs) {
            if (!p.isNullOrBlank() && !isImePkg(p)) return p
        }
        for (p in appWindowPkgs) {
            if (!p.isNullOrBlank() && !isImePkg(p)) return p
        }
        return null
    }
    val VOICE_LABELS = listOf("语音通话", "语音聊天")
    val VIDEO_LABELS = listOf("视频通话", "视频聊天")

    /** 附件面板里的其他常见入口，用来判断「+」面板是否已经展开 */
    val ATTACH_PANEL_HINTS = setOf(
        "相册", "拍摄", "位置", "红包", "转账", "收藏", "个人名片",
        // v0.7.6：不同微信版本面板里还常见的入口
        "文件", "音乐", "卡券",
    )

    /** 进入微信 VoIP 通话页后出现的特征词（只用于判断成功并停止自动化，绝不点击挂断/取消） */
    val IN_CALL_MARKERS = listOf(
        "挂断", "正在呼叫", "等待对方接受", "正在接通", "取消呼叫",
        // v0.7.5：不同微信版本的拨出中提示
        "等待对方接听", "正在等待对方", "邀请对方中", "等待对方加入", "对方忙线中", "对方已拒绝",
    )

    val SEARCH_LABELS = listOf("搜索")
    val CONTACTS_TAB_LABELS = listOf("通讯录")
    /** 微信主界面底部四个入口（同时出现才会被判定为「在微信主界面」） */
    val MAIN_TAB_LABELS = setOf("微信", "通讯录", "发现", "我")
    /** v0.7.1：聊天页底部「+」常见描述，不同微信版本/ROM 文案有差异 */
    val ATTACH_BUTTON_DESCS = setOf(
        "更多功能按钮", "附件按钮", "更多功能", "展开附件", "+", "更多", "更多选项", "加号",
    )
    /** v0.7.1：搜索无结果时微信界面常见的提示词 */
    val NO_RESULT_HINTS = listOf("没有找到相关", "未找到相关", "没有找到结果", "无搜索结果", "找不到相关", "搜索不到相关")
    /** v0.7.2：微信二级页左上角自带的返回按钮文案（优先点它，绝不盲按系统返回把微信退出） */
    val BACK_LABELS = setOf("返回", "返回上一级", "转到上一层级", "向上导航", "back", "navigate up")

    /** v0.7.2：节点文案是否像页面左上角的返回按钮 */
    fun isBackButton(text: String?, desc: String?): Boolean {
        val t = normalizeLabel(text).lowercase(Locale.ROOT)
        val d = normalizeLabel(desc).lowercase(Locale.ROOT)
        if (t.isEmpty() && d.isEmpty()) return false
        return BACK_LABELS.any { val k = normalizeLabel(it).lowercase(Locale.ROOT); k == t || k == d }
    }

    /**
     * v0.7.2：当前前台包名是否像「系统权限 / 隐私弹窗」（首次微信语音/视频会弹麦克风/相机权限）。
     * 作用：root 取不到微信时给出「请在弹窗点允许」的提示，而不是误判离开微信把任务取消。
     */
    fun isPermissionDialogPackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val p = pkg.lowercase(Locale.ROOT)
        if (p == "com.miui.securitycenter" || p == "com.iqoo.secure") return true
        val keys = listOf(
            "permission", "packageinstaller", "securitypermission", "securitypermissionmanager",
            "lbe.security", "systemmanager", "privacy", "safecenter", "permissionmanager",
        )
        return keys.any { it in p }
    }

    /**
     * v0.7.1：聊天页顶部标题是否就是目标联系人。
     * 兼容标题带人数后缀（如「妈妈(2)」「妈妈（2）」）的写法；只做整词匹配，避免把「妈妈群」当成「妈妈」。
     */
    fun matchesChatTitle(raw: String?, target: String): Boolean {
        val t = normalizeLabel(raw)
        val n = normalizeLabel(target)
        if (n.isEmpty() || t.isEmpty()) return false
        if (t == n) return true
        val noSuffix = raw.orEmpty().trim().replace(Regex("""\s*[（(]\s*\d+\s*[)）]\s*$"""), "")
        return normalizeLabel(noSuffix) == n
    }

    /** v0.7.1：搜索结果 / 会话列表里联系人名字是否匹配目标（允许尾部人数后缀） */
    fun matchesContactName(raw: String?, target: String): Boolean = matchesChatTitle(raw, target)

    /** v0.7.1：是否聊天页右下角的「+」按钮（文本“+”或无障碍描述命中常见写法） */
    fun isAttachButton(text: String?, desc: String?): Boolean {
        val t = normalizeLabel(text)
        val d = normalizeLabel(desc)
        val plus = normalizeLabel("+")
        if (t == plus || d == plus) return true
        return ATTACH_BUTTON_DESCS.any { n -> val k = normalizeLabel(n); k == t || k == d }
    }

    /** v0.7.1：底部导航栏 tab 文本（归一化后比较，兼容角标或多余空格） */
    fun mainTabLabelOf(raw: String?): String? = normalizeLabel(raw).takeIf { it in MAIN_TAB_LABELS }
    fun isMainTabLabel(raw: String?): Boolean = mainTabLabelOf(raw) != null

    /** v0.7.1：界面是否出现「搜索无结果」提示 */
    fun hasNoResultHint(texts: Collection<String>): Boolean =
        texts.any { t -> NO_RESULT_HINTS.any { t.contains(it) } }

    /**
     * 在菜单可见文案集合里决定下一步要点哪个菜单项（纯函数）：
     * - 语音：优先「语音通话 / 语音聊天」；若当前只有「视频通话」入口且尚未点过它（新版微信把语音收进
     *   「视频通话」二级菜单），则先点「视频通话」展开弹层；
     * - 视频：点「视频通话 / 视频聊天」。
     */
    fun chooseCallMenuLabel(
        visibleLabels: Set<String>,
        voice: Boolean,
        openedVideoEntry: Boolean,
    ): String? {
        fun firstOf(options: List<String>): String? = options.firstOrNull { it in visibleLabels }
        return if (voice) {
            firstOf(VOICE_LABELS) ?: if (!openedVideoEntry) firstOf(listOf("视频通话")) else null
        } else {
            firstOf(VIDEO_LABELS)
        }
    }

    /**
     * v0.7.6：界面文案里是否已有「+」附件面板展开的证据：
     * 出现「语音通话 / 视频通话」入口，或同时出现至少 2 个面板常见入口（相册、拍摄、红包…）。
     * 只出现 1 个通用词（如聊天记录里恰好有「文件」）不算，避免误判成面板已开而不再点「+」。
     */
    fun isAttachPanelOpen(labels: Collection<String>): Boolean {
        if (labels.isEmpty()) return false
        if (VIDEO_LABELS.any { it in labels } || VOICE_LABELS.any { it in labels }) return true
        return ATTACH_PANEL_HINTS.count { it in labels } >= 2
    }

    /**
     * v0.4.1 来电自动接听（参考银杏 OldLauncher 的视频来电自动接听）：
     * 来电页特征是「接听」按钮出现（语音/视频来电的按钮文案一致，均含「接听」两个字）。
     * 注意：来电页同时有「挂断 / 提醒我」按钮，不能因出现「挂断」就判为拨出页；
     * 拨出页的独有特征是「正在呼叫 / 等待对方接受」等文案。
     * 只识别、只代点「接听」；「挂断 / 提醒我」等按钮一律不碰。
     */
    val ANSWER_LABELS = listOf(
        "接听", "视频接听", "语音接听", "接听电话", "接听视频", "接听语音",
        "接听视频通话", "接听语音通话", "Answer", "answer",
    )
    val DECLINE_LABELS = listOf("挂断", "拒绝", "提醒我", "稍后提醒", "挂断电话", "Decline")
    /** 拨出中（非来电）页的独有特征词：出现即说明不是「正在来电」 */
    val OUTGOING_CALL_MARKERS = listOf("正在呼叫", "等待对方接受", "正在接通", "取消呼叫")
    /** 同一次来电只代接一次的冷却时间（毫秒） */
    const val AUTO_ANSWER_COOLDOWN_MS = 20_000L

    /** 当前屏幕是否是「正在来电」页（出现接听按钮且没有拨出中特征词） */
    fun isIncomingCall(texts: Collection<String>): Boolean {
        var answerSeen = false
        for (t in texts) {
            if (OUTGOING_CALL_MARKERS.any { marker -> t.contains(marker) }) return false
            if (ANSWER_LABELS.any { normalizeLabel(it) == normalizeLabel(t) }) answerSeen = true
        }
        return answerSeen
    }

    /**
     * 是否满足自动接听条件（纯函数）：来电页 + 屏幕上出现「管理家人」里配置的
     * 微信备注名/姓名（精确匹配，避免替陌生号码代接）。
     */
    fun shouldAutoAnswer(texts: Collection<String>, familyNames: Collection<String>): Boolean {
        if (familyNames.isEmpty()) return false
        if (!isIncomingCall(texts)) return false
        return texts.any { t -> familyNames.any { it.isNotBlank() && it == t.trim() } }
    }

    fun isInCall(texts: Collection<String>): Boolean {
        for (t in texts) {
            if (IN_CALL_MARKERS.any { marker -> t.contains(marker) }) return true
        }
        return false
    }

    /** v0.15.4：挂断观察器专用的呼叫状态短文案——排除「对方已拒绝」等挂断后仍留在聊天里的历史气泡 */
    private val TRACKER_ACTIVE_STATUS_MARKERS = listOf(
        "正在呼叫", "等待对方接受", "正在接通", "等待对方接听",
        "正在等待对方", "邀请对方中", "等待对方加入", "对方忙线中",
    )

    /**
     * 判断挂断观察器看到的界面是否仍处于呼叫/通话中（比 [isInCall] 更抗聊天历史干扰）：
     *  - 有可点击的精确「挂断 / 结束通话 / 挂断电话」按钮 → 在通话中；
     *  - 或有不超过 16 字的呼叫状态短标签（如「正在呼叫…」「等待对方接听」）→ 在呼叫中；
     *  - 聊天页里的「对方已拒绝」「怎么挂断了」等长句/历史提示不再被误判为仍在通话。
     */
    fun isInCallForReturnTracker(texts: Collection<String>, hasHangupButton: Boolean): Boolean {
        if (hasHangupButton) return true
        for (raw in texts) {
            val t = raw.trim()
            if (t.isNotEmpty() && t.length <= 16 && TRACKER_ACTIVE_STATUS_MARKERS.any { t.contains(it) }) {
                return true
            }
        }
        return false
    }

    /** v0.15.1：通话挂断键精确标签（只认可点击控件的精确文案，避免聊天记录里提到「挂断」被误判） */
    val HANGUP_BUTTON_LABELS = listOf("挂断", "结束通话", "挂断电话")

    private val CALL_DURATION_REGEX = Regex("""^\d{1,3}:\d{2}$""")

    /**
     * v0.15.1：被动识别「微信正在通话中」（用于子女来电/老人直接在微信里接的通话挂断回桌面）。
     * 必须同时有「可点击的挂断控件」和（计时文本 mm:ss 或呼叫/通话特征词），
     * 防止普通聊天页消息里带「挂断」二字触发追踪；来电响铃页（接听/拒绝，无挂断键）不会进入。
     */
    fun looksLikeActiveWeChatCall(texts: Collection<String>, hasHangupButton: Boolean): Boolean {
        if (!hasHangupButton) return false
        val hasTimer = texts.any { CALL_DURATION_REGEX.matches(it.trim()) }
        return hasTimer || isInCall(texts)
    }

    // ===== v0.7.4：参考开源项目（奶奶的家 / MoreTalk）补充的安全匹配 =====

    /** 微信搜索结果页「联系人」分区标题（优先可点） */
    val CONTACT_SECTION_TITLES = setOf("联系人", "微信联系人", "contacts")

    /**
     * 搜索结果页其他分区标题（明确属于这些分区的同名项不自动点，避免把聊天记录里的同名条目当联系人）。
     * 只纳入微信搜索页常见的分组名，宁缺毋滥：识别不到分组时仍按原有「取最靠上」逻辑。
     * v0.7.5：去掉「最常使用」「搜索指定内容」——它们可能出现在联系人上方或搜索空态里，
     * 误当成非联系人分区会把真正的联系人条目也拦掉。
     */
    val OTHER_SECTION_TITLES = setOf(
        "聊天记录", "群聊", "公众号", "服务号", "小程序", "视频号", "功能",
        "朋友圈", "文章", "表情", "收藏", "文件", "音乐", "转账", "位置", "游戏",
    )
    const val SECTION_CONTACTS = "contacts"
    const val SECTION_OTHER = "other"

    /** v0.7.5：首页搜索入口的宽松匹配（占位文案不是精确「搜索」时兜底） */
    fun matchesSearchEntryLoose(text: String?, desc: String?): Boolean {
        val t = normalizeLabel(text)
        val d = normalizeLabel(desc)
        return t.contains("搜索") || d.contains("搜索")
    }

    /**
     * v0.7.5：搜索页顶部提交项（如「搜索「妈妈」」「搜索 妈妈」）——点它可进入完整结果列表。
     * 限制长度，避免把含「搜索」的整段文案误判成提交项。
     */
    fun isSearchSubmitLabel(raw: String?, name: String): Boolean {
        val r = normalizeLabel(raw)
        val n = normalizeLabel(name)
        if (r.isEmpty() || n.isEmpty()) return false
        if (!r.contains("搜索") || !r.contains(n)) return false
        return r.length <= n.length + 8
    }

    /** 搜索结果候选（top 为控件顶边像素；section 为所在分区，未知为 null） */
    data class ContactCandidate(val top: Int, val section: String?)

    /** 去掉分区标题末尾的计数（如「联系人(3)」「聊天记录 12」）后识别分区类型 */
    fun sectionKindOf(raw: String?): String? {
        val base = normalizeLabel(raw).replace(Regex("""\d+$"""), "")
        if (base.isEmpty()) return null
        val lower = base.lowercase(Locale.ROOT)
        if (base in CONTACT_SECTION_TITLES || lower in CONTACT_SECTION_TITLES) return SECTION_CONTACTS
        if (base in OTHER_SECTION_TITLES || lower in OTHER_SECTION_TITLES) return SECTION_OTHER
        return null
    }

    /**
     * 在搜索结果候选中选一个要点的联系人（纯函数）：
     * 1. 有「联系人」分区的匹配 → 取最靠上的那个（微信搜索结果里联系人区排在聊天记录之上）；
     * 2. 没有分区信息（老版本/改版识别不到分组）→ 保持原行为，取最靠上的；
     * 3. 匹配项全部明确落在聊天记录/群聊等非联系人分区 → 返回 null 不点，严格避免拨错人。
     */
    fun chooseContactCandidateIndex(candidates: List<ContactCandidate>): Int? {
        if (candidates.isEmpty()) return null
        candidates.indices
            .filter { candidates[it].section == SECTION_CONTACTS }
            .minByOrNull { candidates[it].top }
            ?.let { return it }
        return candidates.indices
            .filter { candidates[it].section == null }
            .minByOrNull { candidates[it].top }
    }

    /** 菜单候选项（label 为菜单文案，rectKey 为屏幕区域字符串） */
    data class MenuTarget(val label: String, val rectKey: String)

    /**
     * 排除与上次点击完全相同（同文案且同位置）的菜单项。
     * 背景（来自奶奶的家状态机）：点开「视频通话」弹出二级选择框后，旧面板里的「视频通话」
     * 还在原位置，如果按「取最靠上」再点它，会把二级弹层点没；应当只点新出现的那一项。
     */
    fun filterFreshMenuTargets(
        targets: List<MenuTarget>,
        lastLabel: String?,
        lastRectKey: String?,
    ): List<MenuTarget> {
        if (lastLabel == null || lastRectKey == null) return targets
        return targets.filterNot { it.label == lastLabel && it.rectKey == lastRectKey }
    }

    /** 文案归一化：忽略空白、圆括号、中点等装饰字符，提升微信/支付宝改版后的文案容错 */
    fun normalizeLabel(raw: String?): String =
        raw?.trim().orEmpty().replace(Regex("""[\s\u3000·•()（）【】\[\]]"""), "")

    /** 节点文本是否匹配某个目标文案（text 或 contentDescription 任一归一化后相等） */
    fun matchesExact(text: String?, desc: String?, targets: Collection<String>): Boolean {
        val t = normalizeLabel(text)
        val d = normalizeLabel(desc)
        return targets.any { val n = normalizeLabel(it); n == t || n == d }
    }
}

object WeChatCallLauncher {
    const val PKG = "com.tencent.mm"

    /**
     * v0.7.5：无障碍服务在清单里注册的组件类名（不是本 App 自己的类名）。
     * 微信 8.0.52+ 只向系统同名无障碍服务（如 SelectToSpeakService）开放真实界面节点，
     * 普通第三方包名的服务只能读到被混淆/清空的节点树。社区公开方案（Assists 等）验证：
     * 微信只校验组件类名的后半段，因此本 App 在自己的包下定义同名类即可正常读取。
     * 修改这个字符串或清单声明会导致微信里重新「找不到家人」。
     */
    const val ACCESSIBILITY_SERVICE_CLASS =
        "com.google.android.accessibility.selecttospeak.SelectToSpeakService"

    fun isWeChatInstalled(context: Context): Boolean = try {
        context.packageManager.getLaunchIntentForPackage(PKG) != null
    } catch (_: Throwable) { false }

    /** 系统「已开启的无障碍服务」列表里是否包含本服务的组件名（纯系统设置判断） */
    fun isAccessibilityEnabledInSettings(context: Context): Boolean {
        return try {
            val expected = ComponentName(context, ACCESSIBILITY_SERVICE_CLASS)
            val raw = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            raw.split(':').any { entry ->
                ComponentName.unflattenFromString(entry)?.let {
                    it.packageName == expected.packageName && it.className == expected.className
                } == true
            }
        } catch (_: Throwable) { false }
    }

    /**
     * 服务当前是否真正处于系统绑定连接中。
     * v0.15.2 修复：原来在 instance 为空时回退查 getEnabledAccessibilityServiceList()，
     * 但系统该接口返回的是「开关已启用」的服务（未绑定/掉线时也在里面），导致开关开着就永远返回 true，
     * 「连接中」状态、首页掉线提示与自检拦截全部被架空。现在只认 onServiceConnected 建立、
     * onUnbind / onDestroy 清除的活实例。
     */
    fun isAccessibilityConnected(context: Context): Boolean {
        return try { WeChatCallAccessibilityService.instance != null } catch (_: Throwable) { false }
    }

    fun openAccessibilitySettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** v0.8.0：读取微信版本名（设置页状态与自检展示用）；没装微信返回「未安装」 */
    fun weChatVersion(context: Context): String = try {
        val pi = context.packageManager.getPackageInfo(PKG, 0)
        pi.versionName?.takeIf { it.isNotBlank() } ?: "版本未知"
    } catch (_: Throwable) { "未安装" }

    /** v0.8.0：自检结束后回到子女设置页查看结果 */
    fun openSettingsBack(context: Context) {
        try {
            context.startActivity(
                Intent(context, ElderSettingsActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            )
        } catch (_: Throwable) {}
    }

    fun openWeChatHome(context: Context): Boolean {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(PKG)
        if (intent == null) {
            Toast.makeText(context, "还没有安装微信，请子女先安装", Toast.LENGTH_LONG).show()
            return false
        }
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            Toast.makeText(context, "微信打不开，请联系子女检查", Toast.LENGTH_LONG).show()
            false
        }
    }

    /**
     * 发起微信语音/视频自动点击任务。
     * [contactName] 优先用微信备注名；[fallbackName] 为没填备注名时的家人姓名（搜不到第一个名字时自动改搜它）。
     * 未开启无障碍时返回 false，由界面弹窗引导开启或退回「只打开微信」。
     */
    fun startCall(
        context: Context,
        contactName: String,
        mode: WeChatCallMode,
        fallbackName: String? = null,
        fallbackPhone: String? = null,
    ): Boolean {
        val target = contactName.trim()
        if (target.isEmpty()) {
            Toast.makeText(context, "没有找到要拨打的微信名字", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!isWeChatInstalled(context)) {
            Toast.makeText(context, "还没有安装微信，请子女先安装", Toast.LENGTH_LONG).show()
            return false
        }
        val service = WeChatCallAccessibilityService.instance
        if (service != null) {
            service.startCall(target, mode, fallbackName, fallbackPhone)
            Toast.makeText(context, "正在打开与「$target」的微信${mode.label}…", Toast.LENGTH_SHORT).show()
            return true
        }
        return false
    }
}


/**
 * v0.8.0：微信通话助手自检的纯逻辑（结果编码 / 解码 / 给子女看的说明）。
 * 自检只读不点：打开微信后只收集界面节点文字，判断能否读到「微信主界面」与「搜索入口」，
 * 不输入文字、不点任何按钮、不搜人、不拨出，结束后自动回桌面并回到设置页展示结果。
 */
data class WxProbeOutcome(
    val ok: Boolean,
    val textCount: Int,
    val hasSearch: Boolean,
    val hasMainTabs: Boolean,
    val timedOut: Boolean,
) {
    fun toJson(): String = org.json.JSONObject()
        .put("ok", ok).put("texts", textCount).put("search", hasSearch)
        .put("tabs", hasMainTabs).put("timeout", timedOut).toString()

    /** 给设置页自检结果弹窗的多行说明（子女阅读） */
    fun describe(weChatVersion: String): String {
        val head = "微信版本：$weChatVersion\n无障碍服务：已连接"
        return if (ok) {
            "$head\n微信界面：能读到 $textCount 条文字\n" +
                "搜索入口：${if (hasSearch) "能找到" else "未识别到（可能被弹窗或更新页遮挡）"}\n" +
                "主界面标签：${if (hasMainTabs) "能识别" else "未完全识别"}\n\n" +
                "结论：微信正向本机无障碍开放真实界面，点微信通话磁贴应该能自动找家人。\n" +
                "自检不会拨出电话；想验证某位家人，请回桌面点一次微信通话磁贴试拨。"
        } else if (textCount > 0) {
            "$head\n微信界面：读到了 $textCount 条文字，但没认出微信主界面或搜索入口。\n\n" +
                "可能是微信停在加载页、更新说明或系统权限弹窗。请打开微信看有没有弹窗要点「允许」，关掉后再自检一次。"
        } else {
            "$head\n微信界面：没有读到任何文字${if (timedOut) "（等待超时）" else ""}。\n\n" +
                "请到系统设置 → 无障碍，把「安心桌面 · 微信通话助手」关闭后重新打开一次；" +
                "若仍失败，请到「运行日志」复制最近内容发给子女。"
        }
    }

    companion object {
        fun parse(raw: String): WxProbeOutcome? = try {
            if (raw.isBlank()) null else {
                val o = org.json.JSONObject(raw)
                WxProbeOutcome(
                    ok = o.optBoolean("ok", false),
                    textCount = o.optInt("texts", 0).coerceAtLeast(0),
                    hasSearch = o.optBoolean("search", false),
                    hasMainTabs = o.optBoolean("tabs", false),
                    timedOut = o.optBoolean("timeout", false),
                )
            }
        } catch (_: Throwable) { null }

        /** 根据读到的文字判断是否可算「自检通过」：有文字，且认出主界面标签或搜索入口 */
        fun fromTexts(texts: Collection<String>, timedOut: Boolean): WxProbeOutcome {
            val cleaned = texts.map { WeChatUiLogic.normalizeLabel(it) }.filter { it.isNotEmpty() }
            val hasSearch = cleaned.any { it.contains("搜索") }
            val tabCount = cleaned.count { it in WeChatUiLogic.MAIN_TAB_LABELS }
            val hasTabs = tabCount >= 2
            val ok = cleaned.isNotEmpty() && (hasSearch || hasTabs) && !timedOut
            return WxProbeOutcome(
                ok = ok,
                textCount = cleaned.size,
                hasSearch = hasSearch,
                hasMainTabs = hasTabs,
                timedOut = timedOut,
            )
        }
    }
}
/**
 * v0.15.3：微信自动拨号失败兜底回桌面与常驻提示的纯逻辑判断（JVM 单测可覆盖）。
 */
object WxDialFailureLogic {
    /** 失败提示在首页弹窗展示的最长有效期（防止几小时前的旧失败打扰老人） */
    const val NOTICE_MAX_AGE_MS = 3 * 60_000L

    fun shouldShowNotice(atMs: Long, dismissedAtMs: Long, nowMs: Long): Boolean =
        atMs > 0L && atMs > dismissedAtMs &&
            nowMs >= atMs - 5_000L && nowMs - atMs <= NOTICE_MAX_AGE_MS

    /**
     * 延迟几秒准备拉回桌面时再次检查：只有前台仍是微信、本应用或未知时才拉回；
     * 若老人在这几秒内主动切到了抖音/电话等别的 App，绝不拽回。
     */
    fun shouldPullHomeAfterFailure(foregroundPkg: String?, ownPkg: String, wechatPkg: String): Boolean =
        foregroundPkg.isNullOrBlank() || foregroundPkg == ownPkg || foregroundPkg == wechatPkg
}
