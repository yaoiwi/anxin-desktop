package io.github.yaoiwi.anxinlauncher

import androidx.core.net.toUri

import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * 微信 / 支付宝「收款码」「扫一扫」入口（v0.5.0）。
 * 复用已有的可选无障碍服务：仅前台按步骤点按正向入口，不碰支付确认、转账等敏感按钮。
 * 未开启无障碍时返回 false，由界面弹窗引导开启，或降级为「只打开微信/支付宝」。
 *
 * v0.15.32：微信扫一扫新增「启动参数直达」——与小米支付小部件/微信 App Shortcuts 相同的做法：
 * 正常启动微信并附带 LauncherUI.From.Scaner.Shortcut=true，由微信自己进入扫一扫页；
 * 成功时不再需要无障碍点「+ → 扫一扫」。无障碍仍会继续监看（已到目标页直接提示完成，
 * 如果某个微信版本忽略了参数，就照旧自动点按兜底）。
 *
 * v0.15.33：新增「付款码」直达——微信付款码用 App Shortcuts 启动参数
 * （action=com.tencent.mm.action.BIZSHORTCUT + LauncherUI.Shortcut.LaunchType=launch_type_offline_wallet），
 * 支付宝付款码用 saId=20000056。付款码只直达 + 监看，不自动点按支付界面任何按钮。
 *
 * v0.15.34：收款码直达——
 *  - 支付宝收款码继续保持 scheme 直达（saId=20000123），主入口失败再试 alipayqr:// 同参数备用；
 *  - 微信收款码用同一条 launch_type_offline_wallet 启动参数直达「收付款」聚合页，
 *    无障碍只负责点一次「二维码收款」；参数被忽略时自动回退到首页 4 步。
 *    微信没有「直接到二维码收款页」的公开参数，且无障碍未开时不会拉起聚合页（避免误把付款码当收款码）。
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
        val pkg = ElderQrUiLogic.packageOf(key) ?: return false
        val service = WeChatCallAccessibilityService.instance
        // v0.15.34：无无障碍时先判断能否真正到达目标页。微信收款码的启动参数只能到「收付款」聚合页
        //（默认展示付款码），不能算直达；此时直接返回 false 让界面引导开无障碍，绝不先拉起付款码页。
        if (service == null && !ElderQrUiLogic.hasDirectEntry(key)) return false
        // 先尝试不走无障碍的直达方式：支付宝 scheme（主 + 备用），以及微信扫一扫 / 付款码 / 收款码的启动参数
        val direct = openDirect(context, key, pkg) ||
            (key == ElderGuard.ACTION_WX_SCAN && openWxScanByShortcutExtra(context)) ||
            (key == ElderGuard.ACTION_WX_PAY && openWxOfflineWalletByShortcutExtra(context, key)) ||
            (key == ElderGuard.ACTION_WX_RECEIVE_QR && openWxOfflineWalletByShortcutExtra(context, key))
        if (service == null) {
            if (!direct) return false
            Toast.makeText(context, "正在打开${ElderGuard.tileLabel(key) { it }}…", Toast.LENGTH_LONG).show()
            return true
        }
        if (!direct) {
            if (!openApp(context, key)) return false
        }
        // 无论直达是否成功都启动无障碍监看：已到目标页会识别后立刻停手；版本差异忽略参数时照旧点按兜底
        service.startQr(key)
        Toast.makeText(context, "正在打开${ElderGuard.tileLabel(key) { it }}…", Toast.LENGTH_LONG).show()
        return true
    }

    /**
     * 尝试用 URL scheme 直接打开；主入口失败再试备用 scheme（仅支付宝有备用）。
     * 没有 scheme、全部未解析到或启动失败返回 false。
     */
    private fun openDirect(context: Context, key: String, pkg: String): Boolean {
        val main = ElderQrUiLogic.directUri(key) ?: return false
        val candidates = listOf(main) + ElderQrUiLogic.directUriFallbacks(key)
        for (uri in candidates) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri.toUri()).setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    ElderLog.log(context, "QR", "${appName(key)} ${ElderGuard.tileLabel(key) { it }}：scheme 直达 $uri")
                    return true
                }
            } catch (t: Throwable) {
                ElderLog.log(context, "QR", "scheme 打开失败($uri)：${t.javaClass.simpleName} ${t.message}")
            }
        }
        ElderLog.log(context, "QR", "${appName(key)} ${ElderGuard.tileLabel(key) { it }}：没有可用的 scheme，将回退常规入口")
        return false
    }

    /**
     * v0.15.32：微信扫一扫直达。与小米桌面支付小部件/微信 App Shortcuts 同款参数：
     * 正常启动微信，附带 LauncherUI.From.Scaner.Shortcut=true（布尔 extra），微信内部据此打开扫一扫页。
     * 不指定未导出的 Activity 类，也不依赖 weixin:// 自定义 scheme，升级微信后失效概率低。
     * 失败返回 false，由调用方回退到原有「打开微信 + 无障碍点按」流程。
     */
    private fun openWxScanByShortcutExtra(context: Context): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(ElderQrUiLogic.WECHAT_PKG)
                ?: return false
            intent.putExtra(ElderQrUiLogic.WX_SCAN_SHORTCUT_EXTRA, true)
            // 与微信启动入口一致：从桌面点击时 NEW_TASK；已在微信里时清掉上层回到 LauncherUI 并接收新 extra
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            context.startActivity(intent)
            ElderLog.log(context, "QR", "微信扫一扫：已通过 LauncherUI.From.Scaner.Shortcut 启动")
            true
        } catch (t: Throwable) {
            ElderLog.log(context, "QR", "微信扫一扫直达失败：${t.javaClass.simpleName} ${t.message}")
            false
        }
    }

    /**
     * v0.15.33 / v0.15.34：微信付款码 / 收款码直达。使用微信 App Shortcuts 同款参数：
     * action=com.tencent.mm.action.BIZSHORTCUT，
     * extra LauncherUI.Shortcut.LaunchType=launch_type_offline_wallet，
     * 微信启动后自己打开「收付款」聚合页：
     *  - 付款码：聚合页默认就是付款码页，只传参数、不自动点按任何支付按钮；
     *  - 收款码：聚合页里由无障碍只点一次「二维码收款」，到收款码页才提示成功。
     * 个别版本忽略参数时回退为微信首页：付款码只提示手动进入，收款码按原 4 步无障碍流程兜底。
     */
    private fun openWxOfflineWalletByShortcutExtra(context: Context, key: String): Boolean {
        val label = if (key == ElderGuard.ACTION_WX_RECEIVE_QR) "收款码（收付款页）" else "付款码"
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(ElderQrUiLogic.WECHAT_PKG)
                ?: return false
            intent.action = ElderQrUiLogic.WX_PAY_SHORTCUT_ACTION
            intent.putExtra(
                ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_EXTRA,
                ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_VALUE,
            )
            // 已在微信里时清掉上层回到 LauncherUI，并把新 extra 交给它处理
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            context.startActivity(intent)
            ElderLog.log(
                context, "QR",
                "微信${label}：已通过 ${ElderQrUiLogic.WX_PAY_SHORTCUT_ACTION} + " +
                    "${ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_EXTRA}=${ElderQrUiLogic.WX_PAY_LAUNCH_TYPE_VALUE} 启动",
            )
            true
        } catch (t: Throwable) {
            ElderLog.log(context, "QR", "微信${label}直达失败：${t.javaClass.simpleName} ${t.message}")
            false
        }
    }
}
