package io.github.appgate.appgate

import android.content.Context
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 语音报时（v0.4.1）：本地 TTS（系统自带语音引擎，不联网、不上传）。
 * 老人点一下桌面的时钟区域就报时，参考乐龄桌面 / BaldPhone 的语音辅助。
 *
 * 注意：TTS 引擎首次初始化是异步的，第一次点按可能要等约 1 秒后才会出声；
 * 引擎就绪后即可随点随报。整点自动报时受 Android 后台限制，暂以点按报时实现。
 */
object ElderSpeech {
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    /** 首次初始化尚未完成时暂存待播报内容，就绪后立刻补播，避免第一次点按没声音 */
    @Volatile private var pendingText: String? = null

    private fun ensure(context: Context): TextToSpeech? {
        tts?.let { return it }
        synchronized(this) {
            tts?.let { return it }
            val app = context.applicationContext
            return try {
                TextToSpeech(app) { status ->
                    ready = status == TextToSpeech.SUCCESS
                    if (ready) {
                        try { tts?.language = Locale.CHINA } catch (_: Throwable) {}
                        pendingText?.let { text ->
                            pendingText = null
                            try { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "anxin_tts") } catch (_: Throwable) {}
                        }
                    }
                }.also { tts = it }
            } catch (_: Throwable) { null }
        }
    }

    /** 朗读一段文字；TTS 首次初始化未就绪时先暂存，就绪后补播，不阻塞界面 */
    fun speak(context: Context, text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val engine = ensure(context)
        if (engine != null && ready) {
            try {
                engine.speak(t, TextToSpeech.QUEUE_FLUSH, null, "anxin_tts")
            } catch (_: Throwable) {}
        } else if (engine != null) {
            pendingText = t
        }
    }

    /** 释放引擎（桌面 Activity 销毁时调用，避免引擎常驻） */
    fun shutdown() {
        synchronized(this) {
            try { tts?.stop(); tts?.shutdown() } catch (_: Throwable) {}
            tts = null
            ready = false
            pendingText = null
        }
    }

    /** 报时文案：时间 + 日期 + 农历，例如「现在时间，上午 8 点 30 分。12 月 25 日，农历冬月初七。」 */
    fun timeAnnouncement(nowMillis: Long): String {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = nowMillis
        val hour24 = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = cal.get(java.util.Calendar.MINUTE)
        val period = if (hour24 in 5..11) "上午"
        else if (hour24 in 12..17) "下午"
        else if (hour24 in 18..22) "晚上"
        else if (hour24 == 23 || hour24 in 0..4) "凌晨"
        else "中午"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val dateFmt = SimpleDateFormat("M月d日", Locale.CHINESE)
        val lunar = ElderLunar.desktopText(toLocalDate(nowMillis))
        val lunarPart = lunar.takeIf { it.isNotEmpty() }
            ?.substringBefore(" · ")?.removePrefix("农历")
            ?.takeIf { it.isNotEmpty() }?.let { "，$it。" } ?: "。"
        return "现在时间，$period $hour12 点${if (minute == 0) "" else " $minute 分"}。${dateFmt.format(Date(nowMillis))}$lunarPart"
    }

    private fun toLocalDate(millis: Long): java.time.LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
}
