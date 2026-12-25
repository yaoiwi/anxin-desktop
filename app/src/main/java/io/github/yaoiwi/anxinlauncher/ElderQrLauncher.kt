package io.github.yaoiwi.anxinlauncher

import androidx.core.net.toUri

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * 微信 / 支付宝「收款码」「扫一扫」入口（v0.5.0）。
 * 复用已有的可选无障碍服务：仅前台按步骤点按正向入口，不碰支付确认、转账等敏感按钮。
 * 未开启无障碍时返回 false，由界面弹窗引导开启，或降级为「只打开微信/支付宝」。
 */
object ElderQrLauncher {
    fun appName(key: String): String =
        if (ElderQrUiLogic.packageOf(key) == ElderQrUiLogic.WECHAT_PKG) "微信" else "支付宝"

    fun isInstalled(context: Context, key: String): Boolean {
        val pkg = ElderQrUiLogic.packageOf(key) ?: return false
        return try { context.packageManager.getLaunchIntentForPackage(pkg) != null } catch (_: Throwable) { false }
    }

    fun openApp(context: Context, key: String): Boolean {
        val pkg = ElderQrUiLogic.packageOf(key) ?: return false
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            Toast.makeText(context, "${appName(key)}打不开，请联系子女检查", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun start(context: Context, key: String): Boolean {
        if (!isInstalled(context, key)) {
            Toast.makeText(context, "还没有安装${appName(key)}，请子女先安装", Toast.LENGTH_LONG).show()
            return false
        }
        val service = WeChatCallAccessibilityService.instance
            ?: return false
        val pkg = ElderQrUiLogic.packageOf(key) ?: return false
        val uri = ElderQrUiLogic.directUri(key)
        var opened = false
        if (uri != null) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri.toUri()).setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    opened = true
                }
            } catch (_: Throwable) { /* 回落打开应用首页 */ }
        }
        if (!opened) {
            if (!openApp(context, key)) return false
        }
        service.startQr(key)
        Toast.makeText(context, "正在打开${ElderGuard.tileLabel(key) { it }}…", Toast.LENGTH_LONG).show()
        return true
    }
}
