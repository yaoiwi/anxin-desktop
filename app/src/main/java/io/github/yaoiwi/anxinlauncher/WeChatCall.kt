package io.github.yaoiwi.anxinlauncher

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast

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
    val VOICE_LABELS = listOf("语音通话", "语音聊天")
    val VIDEO_LABELS = listOf("视频通话", "视频聊天")

    /** 附件面板里的其他常见入口，用来判断「+」面板是否已经展开 */
    val ATTACH_PANEL_HINTS = setOf("相册", "拍摄", "位置", "红包", "转账", "收藏", "个人名片")

    /** 进入微信 VoIP 通话页后出现的特征词（只用于判断成功并停止自动化，绝不点击挂断/取消） */
    val IN_CALL_MARKERS = listOf("挂断", "正在呼叫", "等待对方接受", "正在接通", "取消呼叫")

    val SEARCH_LABELS = listOf("搜索")
    val CONTACTS_TAB_LABELS = listOf("通讯录")
    val ATTACH_BUTTON_DESCS = setOf("更多功能按钮", "附件按钮", "更多功能", "展开附件", "+")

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

    fun isWeChatInstalled(context: Context): Boolean = try {
        context.packageManager.getLaunchIntentForPackage(PKG) != null
    } catch (_: Throwable) { false }

    /** 系统「已开启的无障碍服务」列表里是否包含本服务的组件名（纯系统设置判断） */
    fun isAccessibilityEnabledInSettings(context: Context): Boolean {
        return try {
            val expected = ComponentName(context, WeChatCallAccessibilityService::class.java)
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

    fun isAccessibilityConnected(context: Context): Boolean {
        if (WeChatCallAccessibilityService.instance != null) return true
        if (!isAccessibilityEnabledInSettings(context)) return false
        return try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
                it.resolveInfo?.serviceInfo?.let { si ->
                    si.packageName == context.packageName &&
                        (si.name == WeChatCallAccessibilityService::class.java.name ||
                            si.name == ".WeChatCallAccessibilityService")
                } == true
            }
        } catch (_: Throwable) { false }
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
     * 未开启无障碍时返回 false，由界面弹窗引导开启或退回「只打开微信」。
     */
    fun startCall(context: Context, contactName: String, mode: WeChatCallMode): Boolean {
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
            service.startCall(target, mode)
            Toast.makeText(context, "正在打开与「$target」的微信${mode.label}…", Toast.LENGTH_LONG).show()
            return true
        }
        return false
    }
}
