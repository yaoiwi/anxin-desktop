package io.github.yaoiwi.anxinlauncher

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.7.2：本地运行日志（只写到应用私有目录 `files/logs/anxin-log.txt`，不联网、不上传）。
 *
 * 记录内容：
 *  - 日志开头：手机厂商 / 机型 / 品牌 / Android 版本 / ROM 标识 / 屏幕 / 本应用版本 / **微信版本** / 电话卡与默认卡；
 *  - 无障碍「微信通话助手」在点微信语音 / 视频磁贴后的每一步：根节点、窗口包名、节点数量、
 *    识别到的底部入口与按钮、搜索输入、点击结果、返回、失败原因与异常。
 *
 * 文件超过约 320 KB 时自动只保留末尾约 160 KB，避免长期运行占空间。
 */
object ElderLog {
    private const val DIR_NAME = "logs"
    private const val FILE_NAME = "anxin-log.txt"
    private const val MAX_BYTES = 320 * 1024L
    private const val KEEP_BYTES = 160 * 1024L
    private val lock = Any()

    @Volatile private var appContext: Context? = null
    @Volatile private var headerLogged = false

    /** 应用 / 服务 / Activity 启动时调用：写入一次设备与微信版本抬头 */
    fun init(context: Context) {
        val app = context.applicationContext ?: return
        appContext = app
        synchronized(lock) {
            if (headerLogged) return
            headerLogged = true
            try {
                val f = logFile(app)
                rotateIfNeeded(f)
                appendLocked(f, "===== 安心桌面日志 ${stamp()} =====")
                appendLocked(f, deviceSnapshot(app))
            } catch (_: Throwable) { /* 日志失败不影响主流程 */ }
        }
    }

    fun log(context: Context?, tag: String, message: String) {
        val app = context?.applicationContext ?: appContext ?: return
        if (!headerLogged) init(app)
        synchronized(lock) {
            try {
                val f = logFile(app)
                rotateIfNeeded(f)
                appendLocked(f, "${stamp()} [$tag] $message")
            } catch (_: Throwable) { /* 忽略写日志失败 */ }
        }
    }

    /** 手机型号、系统、ROM、屏幕、应用版本与微信版本一行摘要 */
    fun deviceSnapshot(context: Context?): String {
        val sb = StringBuilder(256)
        sb.append("手机=")
            .append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append("(brand=").append(Build.BRAND)
            .append(",device=").append(Build.DEVICE)
            .append(",hardware=").append(Build.HARDWARE).append(')')
        sb.append(" | Android=").append(Build.VERSION.RELEASE).append("(SDK ").append(Build.VERSION.SDK_INT).append(')')
        val rom = romTag()
        if (rom.isNotEmpty()) sb.append(" | ROM=").append(rom)
        sb.append(" | 构建=").append(Build.DISPLAY).append('/').append(Build.VERSION.INCREMENTAL)
        val app = context?.applicationContext
        if (app != null) {
            try {
                val dm = app.resources.displayMetrics
                sb.append(" | 屏幕=").append(dm.widthPixels).append('x').append(dm.heightPixels)
                    .append('@').append(String.format(Locale.US, "%.2f", dm.density))
            } catch (_: Throwable) {}
        }
        sb.append(" | 安心桌面=").append(BuildConfig.VERSION_NAME).append('(').append(BuildConfig.VERSION_CODE).append(')')
        sb.append(" | 微信=").append(weChatVersion(app))
        if (app != null) sb.append(" | 电话卡=").append(ElderCallSim.describeForLog(app))
        return sb.toString()
    }

    /** 已安装微信的版本名 + 版本号（longVersionCode）；未安装或读取失败时返回可读说明 */
    fun weChatVersion(context: Context?): String {
        val app = context?.applicationContext ?: return "未知"
        return try {
            val pi = app.packageManager.getPackageInfo(WeChatCallLauncher.PKG, 0)
            val name = pi.versionName ?: "?"
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            "$name($code)"
        } catch (_: PackageManager.NameNotFoundException) {
            "未安装"
        } catch (_: Throwable) {
            "读取失败"
        }
    }

    fun logFile(context: Context): File = File(File(context.applicationContext.filesDir, DIR_NAME), FILE_NAME)

    /** 读取最近日志（默认最多 24000 字，够看完整一次拨号过程与版本抬头） */
    fun readAll(context: Context, maxChars: Int = 24_000): String {
        return try {
            val f = logFile(context)
            if (!f.exists()) {
                "暂无日志。\n请先点一次家人的「微信语音 / 微信视频」磁贴，再回来查看；会自动记录手机型号、微信版本和每一步。"
            } else {
                val s = f.readText(Charsets.UTF_8)
                if (s.isBlank()) {
                    "暂无日志。\n请先点一次家人的「微信语音 / 微信视频」磁贴，再回来查看。"
                } else if (s.length > maxChars) {
                    "…（仅显示最近 $maxChars 字）\n" + s.takeLast(maxChars)
                } else {
                    s
                }
            }
        } catch (e: Throwable) {
            "读取日志失败：${e.javaClass.simpleName}"
        }
    }

    /**
     * v0.9.0：把当前日志写成文本文件，放在应用缓存目录 `cache/exports/`，供「导出/分享日志」发给家属或开发者。
     * 只写本机临时目录，不联网；失败返回 null。
     */
    fun writeExport(context: Context, nowMs: Long = System.currentTimeMillis()): File? {
        return try {
            val app = context.applicationContext
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            val name = "anxin-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(nowMs))}.txt"
            val f = File(dir, name)
            f.writeText(readAll(app, 400_000), Charsets.UTF_8)
            f
        } catch (_: Throwable) { null }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            try {
                val f = logFile(context)
                f.parentFile?.mkdirs()
                f.writeText("", Charsets.UTF_8)
            } catch (_: Throwable) {}
            headerLogged = false
        }
    }

    private fun stamp(): String =
        SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.CHINA).format(Date())

    private fun appendLocked(f: File, line: String) {
        try {
            f.parentFile?.mkdirs()
            FileOutputStream(f, true).use { out ->
                out.write((line + "\n").toByteArray(Charsets.UTF_8))
            }
        } catch (_: Throwable) {}
    }

    private fun rotateIfNeeded(f: File) {
        try {
            if (!f.exists() || f.length() <= MAX_BYTES) return
            val bytes = f.readBytes()
            val start = (bytes.size - KEEP_BYTES.toInt()).coerceAtLeast(0)
            var tail = bytes.copyOfRange(start, bytes.size)
            val nl = tail.indexOf('\n'.code.toByte())
            if (nl >= 0 && nl < tail.size - 1) tail = tail.copyOfRange(nl + 1, tail.size)
            f.writeBytes(tail)
        } catch (_: Throwable) {}
    }

    /** 通过系统属性补充 MIUI / HyperOS / 鸿蒙 / ColorOS 等 ROM 标识，读不到就跳过 */
    @SuppressLint("PrivateApi")
    private fun romTag(): String {
        val keys = listOf(
            "ro.mi.os.version.name", "ro.mi.os.version.incremental", "ro.miui.ui.version.name",
            "ro.build.version.emui", "ro.build.version.magic",
            "ro.build.version.oplusrom", "ro.build.version.realmeui",
            "ro.vivo.os.version", "ro.oxygen.version", "ro.build.version.originos",
            "ro.build.version.oneui", "ro.build.version.harmony",
        )
        val found = ArrayList<String>(2)
        try {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java, String::class.java)
            for (k in keys) {
                val v = (get.invoke(null, k, "") as? String).orEmpty().trim()
                if (v.isNotEmpty()) found.add("$k=$v")
            }
        } catch (_: Throwable) {}
        return found.joinToString(",")
    }
}
