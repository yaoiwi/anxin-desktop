package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject

/** 解析 Vosk 返回的 JSON（{"text":"..."} / {"partial":"..."}）；纯逻辑便于单测 */
object ElderVoskParse {
    fun text(json: String?, key: String): String {
        if (json.isNullOrBlank()) return ""
        return try {
            JSONObject(json).optString(key, "").trim()
        } catch (_: Throwable) {
            ""
        }
    }
}
