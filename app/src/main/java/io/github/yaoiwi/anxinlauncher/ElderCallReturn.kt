package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.Intent

/**
 * v0.12.0：通话结束自动回桌面（参考银杏 OldLauncher「通话结束返回首页」）。
 *
 * 只处理从安心桌面拨出的系统电话：点家人头像 / 拨号盘 / 家人页拨号时记录时间，
 * 挂断（OFFHOOK → IDLE）后 15 分钟内自动把安心桌面拉到前台；用户自己离开的不抢回，
 * 可在「通话与微信 → 挂断电话自动回桌面」关闭。微信通话不在此范围（不监听微信界面）。
 */
object ElderCallReturn {
    /** 从桌面发起拨号到电话接通（OFFHOOK）之间允许的最大间隔 */
    const val DIAL_LINK_MS = 10 * 60_000L

    /**
     * 纯函数：这次 OFFHOOK 是否算「从安心桌面拨出的电话」。
     * 只有拨号后 [DIAL_LINK_MS] 内接通才算，避免标记过期误判后来的来电 / 其他电话。
     */
    fun isLauncherCall(launcherDialAtMs: Long, offhookAtMs: Long, enabled: Boolean): Boolean =
        enabled && launcherDialAtMs > 0L && offhookAtMs >= launcherDialAtMs &&
            offhookAtMs - launcherDialAtMs <= DIAL_LINK_MS

    fun markLaunchedFromHome(context: Context) {
        try { ElderPrefs(context).callFromHomeAtMs = System.currentTimeMillis() } catch (_: Throwable) {}
    }

    fun clear(context: Context) {
        try { ElderPrefs(context).callFromHomeAtMs = 0L } catch (_: Throwable) {}
    }

    fun enabled(context: Context): Boolean =
        try { ElderPrefs(context).returnHomeAfterCall } catch (_: Throwable) { false }

    fun dialAtMs(context: Context): Long =
        try { ElderPrefs(context).callFromHomeAtMs } catch (_: Throwable) { 0L }

    /** 把安心桌面拉回前台；后台启动被 ROM 拦截时静默失败，不影响正常使用 */
    fun returnHome(context: Context): Boolean {
        return try {
            context.startActivity(
                Intent(context, ElderHomeActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
            )
            true
        } catch (_: Throwable) { false }
    }
}
