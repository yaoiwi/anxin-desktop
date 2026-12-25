package io.github.yaoiwi.anxinlauncher

import android.app.Application

/**
 * v0.13.0：全局 Application 入口。
 * - 尽早初始化本地运行日志抬头；
 * - 安装崩溃兜底（闪退后记录日志并自动重新拉起长辈桌面）。
 */
class ElderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ElderLog.init(this)
        ElderCrashGuard.install(this)
    }
}
