package io.github.yaoiwi.anxinlauncher

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri

/**
 * v0.10.0 保活（保持桌面常驻、提醒不被系统清理）。
 *
 * 做法都走系统公开能力，不 root、不联网、不常驻前台服务：
 * 1. 设为系统默认桌面（HOME）——系统对默认桌面有天然保护，按 Home 键即回到本应用；
 * 2. 忽略电池优化——把本应用加入省电白名单，锁屏 / Doze 下闹钟与广播不被限制；
 * 3. 允许自启动 / 后台启动——国产 ROM（小米 / 华为 / OPPO / vivo 等）需要单独放行，
 *    只能引导到厂商的设置页（不同版本页面名不一样，逐个尝试并回落应用信息页）；
 * 4. 关闭后台限制（应用信息里选「不限制」）；
 * 5. 最近任务加锁——系统没有公开接口，只能在界面里说明让子女手动操作；
 * 6. 通知权限——吃药 / 日程提醒与运行状态提示需要。
 *
 * 说明：桌面本身是系统 HOME 角色，常驻优先级已经高于普通 App；不额外做前台服务，
 * 避免多一条常驻通知和额外耗电。纯逻辑（品牌识别、候选页面、清单与摘要）可 JVM 单测。
 */
object ElderKeepAlive {
    enum class Vendor { XIAOMI, HUAWEI, OPPO, VIVO, MEIZU, SAMSUNG, OTHER }

    /** 按厂商名归类：只用于找到各自「自启动 / 后台管理」的入口，不影响功能 */
    fun vendorOf(manufacturer: String?): Vendor {
        val m = manufacturer?.lowercase().orEmpty()
        return when {
            listOf("xiaomi", "redmi", "poco").any { m.contains(it) } -> Vendor.XIAOMI
            listOf("huawei", "honor").any { m.contains(it) } -> Vendor.HUAWEI
            listOf("oppo", "realme", "oneplus").any { m.contains(it) } -> Vendor.OPPO
            listOf("vivo", "iqoo").any { m.contains(it) } -> Vendor.VIVO
            m.contains("meizu") -> Vendor.MEIZU
            m.contains("samsung") -> Vendor.SAMSUNG
            else -> Vendor.OTHER
        }
    }

    fun vendorName(vendor: Vendor): String = when (vendor) {
        Vendor.XIAOMI -> "小米 / 红米"
        Vendor.HUAWEI -> "华为 / 荣耀"
        Vendor.OPPO -> "OPPO / 一加 / realme"
        Vendor.VIVO -> "vivo / iQOO"
        Vendor.MEIZU -> "魅族"
        Vendor.SAMSUNG -> "三星"
        Vendor.OTHER -> "当前手机"
    }

    /** 给界面看的自启动快捷路径提示（不同 ROM 版本可能略有差异） */
    fun autoStartHint(vendor: Vendor): String = when (vendor) {
        Vendor.XIAOMI -> "小米/红米：安全中心 → 应用管理 → 自启动，允许「安心桌面」"
        Vendor.HUAWEI -> "华为/荣耀：手机管家 → 应用启动管理，找到「安心桌面」改为手动管理并全开"
        Vendor.OPPO -> "OPPO/一加/realme：设置 → 电池 → 应用耗电管理，允许「安心桌面」自启动与后台运行"
        Vendor.VIVO -> "vivo/iQOO：设置 → 电池 → 后台耗电管理，允许「安心桌面」后台高耗电"
        Vendor.MEIZU -> "魅族：手机管家 → 权限管理 → 后台管理，允许「安心桌面」"
        Vendor.SAMSUNG -> "三星：设置 → 电池 → 后台使用限制，把「安心桌面」加入从不休眠的应用"
        Vendor.OTHER -> "在系统设置或手机管家里找「自启动 / 后台管理」，允许「安心桌面」"
    }

    /**
     * 各厂商常见的自启动页面组件（纯数据，便于单测）。
     * 逐个尝试 startActivity，全部打不开时回落到应用信息页，交给用户手动找。
     */
    fun autoStartCandidates(vendor: Vendor): List<String> = when (vendor) {
        Vendor.XIAOMI -> listOf(
            "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartDetailManagementActivity",
        )
        Vendor.HUAWEI -> listOf(
            "com.huawei.systemmanager/com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager/com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
            "com.huawei.systemmanager/com.huawei.systemmanager.optimize.process.ProtectActivity",
        )
        Vendor.OPPO -> listOf(
            "com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter/com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oplus.battery/com.oplus.battery.startupapp.StartupAppListActivity",
            "com.oppo.safe/com.oppo.safe.permission.startup.StartupAppListActivity",
        )
        Vendor.VIVO -> listOf(
            "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
            "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        )
        Vendor.MEIZU -> listOf(
            "com.meizu.safe/com.meizu.safe.permission.SmartBGActivity",
            "com.meizu.safe/com.meizu.safe.security.SHOW_APPSEC",
        )
        Vendor.SAMSUNG -> listOf(
            "com.samsung.android.lool/com.samsung.android.lool.activity.BatteryActivity",
            "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity",
        )
        Vendor.OTHER -> emptyList()
    }

    /** 当前保活状态快照（每次回到设置页 / 桌面时重新读取） */
    data class Status(
        val isDefaultHome: Boolean,
        val batteryIgnored: Boolean,
        val backgroundRestricted: Boolean,
        val notificationsOn: Boolean,
        /** v0.15.31：Android 14+ 全屏提醒（USE_FULL_SCREEN_INTENT）是否可用；低版本恒为 true */
        val fullScreenIntentOn: Boolean = true,
        /** v0.15.31：当前系统是否存在独立的「全屏提醒」授权页（Android 14+ 为 true） */
        val fullScreenSettingAvailable: Boolean = false,
    )

    /** Android 14+ 且未允许全屏提醒时，需要引导子女去特殊应用权限里开启 */
    fun needsFullScreenPrompt(sdkInt: Int, fullScreenAllowed: Boolean): Boolean =
        sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !fullScreenAllowed

    /** Android 14+ 检查本应用能否发全屏通知（class 为 Alarm，设备侧载默认开启，用户/OEM 可撤销） */
    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return try {
            context.getSystemService(android.app.NotificationManager::class.java)
                ?.canUseFullScreenIntent() ?: true
        } catch (_: Throwable) {
            true
        }
    }

    /** 保活清单的一项；optional 表示系统无法检测、只能提示用户手动确认 */
    data class Item(
        val key: String,
        val title: String,
        val reason: String,
        val done: Boolean,
        val optional: Boolean = false,
    )

    /** 纯函数：是否还需要在长辈桌面弹「首次权限与保活提醒」 */
    fun shouldPromptFirstRun(wizardDone: Boolean, promptShown: Boolean): Boolean =
        !wizardDone && !promptShown

    fun isDefaultHome(context: Context): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(RoleManager.ROLE_HOME)
                }
            }
        } catch (_: Throwable) { /* 回落到 resolveActivity */ }
        return try {
            val res = context.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY,
            )
            res?.activityInfo?.packageName == context.packageName
        } catch (_: Throwable) { false }
    }

    fun status(context: Context): Status {
        val batteryIgnored = try {
            context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        } catch (_: Throwable) { false }
        val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true
            } catch (_: Throwable) { false }
        } else false
        val notificationsOn = try {
            context.getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled() ?: true
        } catch (_: Throwable) { true }
        return Status(
            isDefaultHome = isDefaultHome(context),
            batteryIgnored = batteryIgnored,
            backgroundRestricted = restricted,
            notificationsOn = notificationsOn,
            fullScreenIntentOn = canUseFullScreenIntent(context),
            fullScreenSettingAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        )
    }

    fun checklist(s: Status): List<Item> = buildList {
        add(Item(
            key = "home",
            title = "设为默认桌面",
            reason = "按 Home 键直接进入；系统对默认桌面保护最好，最不容易被清理",
            done = s.isDefaultHome,
        ))
        add(Item(
            key = "battery",
            title = "忽略电池优化",
            reason = "加入省电白名单，锁屏、夜里省电模式下提醒与闹钟不被限制",
            done = s.batteryIgnored,
        ))
        add(Item(
            key = "background",
            title = "允许后台运行",
            reason = "若系统限制了后台活动，请到应用信息里选「不限制」或「允许后台活动」",
            done = !s.backgroundRestricted,
        ))
        add(Item(
            key = "autostart",
            title = "允许自启动 / 后台启动",
            reason = "国产手机需单独放行；重启手机后才会自动恢复提醒和微信助手",
            done = false,
            optional = true,
        ))
        add(Item(
            key = "notifications",
            title = "允许通知",
            reason = "吃药提醒、日程提醒需要通知权限才能弹出全屏大字",
            done = s.notificationsOn,
        ))
        if (s.fullScreenSettingAvailable) {
            add(Item(
                key = "fullscreen",
                title = "全屏提醒权限",
                reason = "安卓 14 及以上：允许后吃药 / 日程提醒到点才会锁屏直接弹出全屏大字；关闭时只在通知栏横幅显示",
                done = s.fullScreenIntentOn,
            ))
        }
        add(Item(
            key = "recent",
            title = "最近任务加锁",
            reason = "打开最近任务（多任务键），把安心桌面卡片下拉或长按点「锁定」；一键清理时会保留",
            done = false,
            optional = true,
        ))
    }

    /** 所有可检测的保活项是否都已完成（自启动、最近任务锁无法检测，不计入） */
    fun allReady(s: Status): Boolean =
        s.isDefaultHome && s.batteryIgnored && !s.backgroundRestricted && s.notificationsOn &&
            (!s.fullScreenSettingAvailable || s.fullScreenIntentOn)

    fun summary(s: Status): String {
        val missing = buildList {
            if (!s.isDefaultHome) add("未设默认桌面")
            if (!s.batteryIgnored) add("未忽略电池优化")
            if (s.backgroundRestricted) add("被系统限制后台")
            if (!s.notificationsOn) add("未开通知")
            if (s.fullScreenSettingAvailable && !s.fullScreenIntentOn) add("未开全屏提醒")
        }
        return if (missing.isEmpty()) {
            "基础保活已就绪；仍建议到自启动里确认，并在最近任务里加锁"
        } else {
            "待完成：${missing.joinToString("、")}"
        }
    }

    /**
     * 弹出系统「忽略电池优化」确认框。需要 REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 权限；
     * 部分系统拦截时回落到电池优化列表页（由用户手动选「不限制」）。
     */
    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimization(context: Context): Boolean {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData("package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return true
        } catch (_: Throwable) {
            return openBatteryOptimizationSettings(context)
        }
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean = try {
        context.startActivity(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Throwable) { false }

    /** 尝试打开厂商自启动页；返回 false 表示没找到厂商页，已回落到应用信息页 */
    fun openAutoStartSettings(context: Context): Boolean {
        val vendor = vendorOf(Build.MANUFACTURER)
        for (comp in autoStartCandidates(vendor)) {
            val cn = ComponentName.unflattenFromString(comp) ?: continue
            try {
                context.startActivity(Intent().setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Throwable) { /* 尝试下一个候选页面 */ }
        }
        openAppDetails(context)
        return false
    }

    /** v0.15.31：Android 14+ 打不开独立页时回落到应用信息页；低版本返回 false */
    fun openFullScreenIntentSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData("package:${context.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Throwable) {
            openAppDetails(context)
        }
    }

    /** 应用信息页：通知、电池、后台限制、自启动入口都在这里汇总 */
    fun openAppDetails(context: Context): Boolean = try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Throwable) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Throwable) { false }
    }
}
