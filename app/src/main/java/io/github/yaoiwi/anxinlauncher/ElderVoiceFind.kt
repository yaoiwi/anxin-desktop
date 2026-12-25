package io.github.yaoiwi.anxinlauncher

/**
 * 语音找人 / 找功能（v0.5.0）的语义匹配纯逻辑（不依赖 Android 语音引擎，JVM 单测可直接覆盖）。
 *
 * 典型说法：
 *  - 「给大女儿打电话」→ 拨号给她
 *  - 「给大女儿打微信视频」→ 微信视频呼叫她
 *  - 「打开手电筒」「夜灯」「信息卡」「大字拨号」「收款码」「扫一扫」
 *  - 「报时」「未接来电」「紧急求助」
 *  - 直接说号码「13800138000」→ 拨号
 *
 * 优先匹配长家人名，避免「大女儿」和「女儿」重名时误判；未命中返回 null，由界面提示重说。
 */
enum class VoiceOutcomeKind {
    CALL_PERSON,
    WX_CALL,
    TILE_ACTION,
    SPEAK_TIME,
    OPEN_SOS,
}

data class VoiceMatch(
    val kind: VoiceOutcomeKind,
    /** CALL_PERSON 时为电话号；WX_CALL 时为 @action/wx_*_person/... key；TILE_ACTION 时为 @action/... key */
    val key: String,
    val display: String,
)

object ElderVoiceFind {
    fun normalize(raw: String): String = raw.trim()
        .replace(Regex("""[\s\u3000，。！？、,.!?:：;；"'“”‘’()（）【】\[\]-]"""), "")

    fun match(raw: String, family: List<FamilyContact>): VoiceMatch? {
        val q = normalize(raw)
        if (q.isEmpty()) return null

        when {
            "紧急求助" in q || "救命" in q -> return VoiceMatch(VoiceOutcomeKind.OPEN_SOS, "", "紧急求助")
            "报时" in q || "几点了" in q -> return VoiceMatch(VoiceOutcomeKind.SPEAK_TIME, "", "语音报时")
            "未接来电" in q || "漏接电话" in q ->
                return VoiceMatch(VoiceOutcomeKind.TILE_ACTION, ElderGuard.ACTION_MISSED, "未接来电")
            "收款码" in q ->
                return VoiceMatch(
                    VoiceOutcomeKind.TILE_ACTION,
                    if ("支付宝" in q) ElderGuard.ACTION_ALIPAY_RECEIVE_QR else ElderGuard.ACTION_WX_RECEIVE_QR,
                    if ("支付宝" in q) "支付宝收款码" else "微信收款码",
                )
            "扫一扫" in q || "扫码" in q ->
                return VoiceMatch(
                    VoiceOutcomeKind.TILE_ACTION,
                    if ("支付宝" in q) ElderGuard.ACTION_ALIPAY_SCAN else ElderGuard.ACTION_WX_SCAN,
                    if ("支付宝" in q) "支付宝扫一扫" else "微信扫一扫",
                )
        }

        // 家人名字优先（按长度降序，长名优先），避免「女儿」抢先命中「大女儿」
        val candidates = family.flatMap { c ->
            listOf(c.name.trim(), c.wechatName.trim())
                .filter { it.length >= 2 }
                .map { name -> name to c }
        }.sortedByDescending { it.first.length }

        for ((name, contact) in candidates) {
            if (normalize(name) !in q) continue
            val isWeChat = "微信" in q
            val isVideo = "视频" in q
            val wxKey = ElderGuard.wxPersonKey(!isVideo, contact.id) ?: contact.id
            if (isWeChat) {
                return VoiceMatch(VoiceOutcomeKind.WX_CALL, wxKey, contact.name)
            }
            return VoiceMatch(VoiceOutcomeKind.CALL_PERSON, ElderFamily.normalizePhone(contact.phone), contact.name)
                .takeIf { ElderFamily.isValidPhone(it.key) }
                ?: VoiceMatch(VoiceOutcomeKind.WX_CALL, wxKey, contact.name)
        }

        // 直接说出电话号码（3~20 位数字）
        val digits = Regex("""\d{3,20}""").find(q)?.value
        if (digits != null && ElderFamily.isValidPhone(digits)) {
            return VoiceMatch(VoiceOutcomeKind.CALL_PERSON, digits, digits)
        }

        val action = when {
            "手电筒" in q || "手电" in q -> ElderGuard.ACTION_TORCH
            "夜灯" in q -> ElderGuard.ACTION_NIGHT
            "拍照" in q || "相机" in q -> ElderGuard.ACTION_CAMERA
            "信息卡" in q -> ElderGuard.ACTION_INFO
            "大字拨号" in q || "拨号盘" in q -> ElderGuard.ACTION_DIALPAD
            "找联系人" in q || "通讯录" in q -> ElderGuard.ACTION_CONTACT_PICK
            "家人" in q -> ElderGuard.ACTION_FAMILY
            "打电话" in q || "拨号" in q -> ElderGuard.ACTION_DIAL
            else -> null
        }
        return action?.let { VoiceMatch(VoiceOutcomeKind.TILE_ACTION, it, ElderGuard.tileLabel(it) { s -> s }) }
    }
}
