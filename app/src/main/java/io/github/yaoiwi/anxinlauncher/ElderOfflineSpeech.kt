package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.res.AssetManager
import android.os.Handler
import android.os.Looper
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream

/**
 * v0.6.0 内置离线中文语音识别（Vosk 小模型随 APK 提供）。
 *
 * 背景：国产 ROM 多数没有可用的系统语音识别引擎 / 中文语音包，SpeechRecognizer 与
 * 「系统语音输入」会静默失败。改为随 APK 携带约 43MB 中文小模型：
 *  - 不联网、不上传，不依赖系统语音服务，也不需要安装谷歌/第三方语音 App；
 *  - 首次使用把 assets 里的模型释放到 filesDir（约 66MB，一次即可），之后直接加载；
 *  - 只识别一次语音指令（约 12 秒超时，检测到停顿自动出结果），用完释放模型内存。
 */
object ElderOfflineSpeech {
    private const val ASSET_MODEL_DIR = "vosk-model-cn"
    private const val TARGET_MODEL_DIR = "vosk-model-cn"
    private const val READY_MARKER = ".ready"
    const val SAMPLE_RATE = 16000f

    /** 把内置模型释放到应用私有目录（只做一次），返回模型目录绝对路径 */
    @Synchronized
    fun ensureModel(context: Context): String {
        val app = context.applicationContext
        val target = File(app.filesDir, TARGET_MODEL_DIR)
        val marker = File(target, READY_MARKER)
        if (marker.exists() && File(target, "am/final.mdl").exists()) {
            return target.absolutePath
        }
        if (target.exists()) target.deleteRecursively()
        target.mkdirs()
        copyAssetDir(app.assets, ASSET_MODEL_DIR, target)
        marker.writeText("ok")
        return target.absolutePath
    }

    private fun copyAssetDir(assets: AssetManager, assetPath: String, dest: File) {
        val children = assets.list(assetPath)
        if (children != null && children.isNotEmpty()) {
            dest.mkdirs()
            for (child in children) {
                copyAssetDir(assets, "$assetPath/$child", File(dest, child))
            }
        } else {
            dest.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
        }
    }

    /**
     * 一次「语音找人」会话：后台加载模型并录音识别；结果回调统一切回主线程。
     * 用完必须调用 [close] 释放模型与录音器。
     */
    class Session(context: Context) {
        private val app = context.applicationContext
        private val main = Handler(Looper.getMainLooper())
        private var model: Model? = null
        private var recognizer: Recognizer? = null
        private var service: SpeechService? = null
        @Volatile private var closed = false
        @Volatile private var lastPartial = ""

        fun start(
            onReady: () -> Unit,
            onPartial: (String) -> Unit,
            onFinal: (String) -> Unit,
            onError: (String) -> Unit,
        ) {
            Thread({
                try {
                    val path = ensureModel(app)
                    if (closed) return@Thread
                    val m = Model(path)
                    val r = Recognizer(m, SAMPLE_RATE)
                    val s = SpeechService(r, SAMPLE_RATE)
                    synchronized(this) {
                        if (closed) {
                            runCatching { s.shutdown() }
                            runCatching { r.close() }
                            runCatching { m.close() }
                            return@Thread
                        }
                        model = m
                        recognizer = r
                        service = s
                    }
                    val listener = object : RecognitionListener {
                        override fun onPartialResult(hypothesis: String?) {
                            val text = ElderVoskParse.text(hypothesis, "partial")
                            if (text.isNotEmpty()) {
                                lastPartial = text
                                main.post { if (!closed) onPartial(text) }
                            }
                        }

                        override fun onResult(hypothesis: String?) {
                            val text = ElderVoskParse.text(hypothesis, "text")
                            main.post { if (!closed) onFinal(text) }
                        }

                        override fun onFinalResult(hypothesis: String?) {
                            val text = ElderVoskParse.text(hypothesis, "text")
                            main.post { if (!closed) onFinal(text) }
                        }

                        override fun onError(e: Exception?) {
                            main.post { if (!closed) onError(e?.message ?: "麦克风录音失败") }
                        }

                        override fun onTimeout() {
                            val text = lastPartial
                            main.post { if (!closed) onFinal(text) }
                        }
                    }
                    // 该重载的 timeout 单位是毫秒：12_000 = 12 秒无结果自动收尾
                    if (!s.startListening(listener, 12_000)) {
                        main.post { if (!closed) onError("录音被占用，请关掉其他正在用麦克风的应用") }
                    } else {
                        main.post { if (!closed) onReady() }
                    }
                } catch (t: Throwable) {
                    main.post {
                        if (!closed) onError(t.message?.takeIf { it.isNotBlank() } ?: "离线语音模型加载失败")
                    }
                }
            }, "elder-offline-voice").start()
        }

        /** 识别到一句话后主动收尾（会触发 final result，由调用方去重） */
        fun stop() {
            synchronized(this) { runCatching { service?.stop() } }
        }

        fun close() {
            closed = true
            val s: SpeechService?
            val r: Recognizer?
            val m: Model?
            synchronized(this) {
                s = service
                r = recognizer
                m = model
                service = null
                recognizer = null
                model = null
            }
            runCatching { s?.shutdown() }
            runCatching { r?.close() }
            runCatching { m?.close() }
        }
    }
}
