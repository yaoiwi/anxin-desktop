package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo

/** 桌面上可选择的应用（只列有启动入口的应用，系统应用与用户应用一视同仁） */
data class LaunchableApp(val packageName: String, val label: String)

/**
 * 通过 MAIN / LAUNCHER 查询可启动应用，而不是 getInstalledApplications(0)。
 * 好处：
 *  - 不需要 QUERY_ALL_PACKAGES：清单里用 <queries> 声明 MAIN/LAUNCHER 即可看到这些应用；
 *  - 只列真正能打开的应用（没有启动入口的系统组件、被停用的应用不出现，避免磁贴点了没反应）；
 *  - 同一包名有多个启动入口时只保留一个磁贴，按名称排序。
 */
fun queryLaunchableApps(context: Context): List<LaunchableApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved: List<ResolveInfo> = try {
        pm.queryIntentActivities(intent, 0)
    } catch (_: Exception) { emptyList() }
    val byPkg = LinkedHashMap<String, String>()
    for (ri in resolved) {
        val info = ri.activityInfo ?: continue
        val pkg = info.packageName ?: continue
        if (pkg == context.packageName || byPkg.containsKey(pkg)) continue
        val label = try { ri.loadLabel(pm).toString() } catch (_: Exception) { "" }
        byPkg[pkg] = label.ifBlank { pkg }
    }
    return byPkg.map { LaunchableApp(it.key, it.value) }
        .sortedWith(compareBy({ it.label.lowercase() }, { it.packageName }))
}

/**
 * 一个具体用户空间里的应用启动目标（双开/分身应用同包名但 userHandle 不同）。
 * v0.15.30：新增稳定的 [userId]（UserHandle.hashCode() 即 userId，0 / 10 / 999 等）。
 * 部分 ROM（MIUI/HyperOS 双开等）对分身空间 getSerialNumberForUser 返回 -1 或不稳定，
 * 因此持久化默认选择以 userId 为主键，userSerial 仅作旧数据兼容。
 */
data class PackageLaunchTarget(
    val packageName: String,
    val className: String,
    val userHandle: android.os.UserHandle,
    val userId: Int,
    val userSerial: Long,
    val appLabel: String,
    val isCurrentUser: Boolean,
)

/**
 * 查询某包名在主空间和各分身/工作资料空间中的启动目标；每个用户空间最多取一个启动入口，避免同一空间多入口被误判成双开。
 * 按 userId 去重（而不是按 userSerial）：多个空间同时拿不到 serial(-1) 时不再互相覆盖。
 */
fun queryPackageLaunchTargets(context: Context, pkg: String): List<PackageLaunchTarget> {
    if (pkg.isBlank() || pkg.startsWith("@")) return emptyList()
    val app = context.applicationContext
    val um = app.getSystemService(android.os.UserManager::class.java)
    val la = app.getSystemService(android.content.pm.LauncherApps::class.java)
    val myUser = android.os.Process.myUserHandle()
    val users = LinkedHashSet<android.os.UserHandle>()
    users.add(myUser)
    if (um != null) {
        try { users.addAll(um.userProfiles) } catch (t: Throwable) {
            ElderLog.log(app, "AnxDualApp", "userProfiles failed: ${t.javaClass.simpleName} ${t.message}")
        }
    }
    if (la != null) {
        try { users.addAll(la.profiles) } catch (t: Throwable) {
            ElderLog.log(app, "AnxDualApp", "launcherApps.profiles failed: ${t.javaClass.simpleName} ${t.message}")
        }
    }
    val byUser = LinkedHashMap<Int, PackageLaunchTarget>()
    for (u in users) {
        val userId = u.hashCode()
        if (userId < 0 || byUser.containsKey(userId)) continue
        val serial = try {
            um?.getSerialNumberForUser(u) ?: -1L
        } catch (t: Throwable) {
            ElderLog.log(app, "AnxDualApp", "getSerialNumberForUser failed userId=$userId: ${t.javaClass.simpleName} ${t.message}")
            -1L
        }
        val isCurrent = u == myUser
        var found: PackageLaunchTarget? = null
        if (la != null) {
            val list = try { la.getActivityList(pkg, u) } catch (t: Throwable) {
                ElderLog.log(app, "AnxDualApp", "getActivityList failed pkg=$pkg userId=$userId: ${t.javaClass.simpleName} ${t.message}")
                null
            }
            if (!list.isNullOrEmpty()) {
                val info = list.firstOrNull { it.componentName?.packageName == pkg } ?: list.first()
                val comp = info.componentName
                if (comp != null) {
                    val label = try { info.label?.toString().orEmpty() } catch (_: Throwable) { "" }
                    found = PackageLaunchTarget(
                        pkg, comp.className, u, userId, serial,
                        label.ifBlank { pkg }, isCurrent,
                    )
                }
            }
        }
        if (found == null && isCurrent) {
            // 兜底：部分 ROM 上 LauncherApps 查不到时退回 PackageManager 主空间启动入口
            val pmIntent = try { app.packageManager.getLaunchIntentForPackage(pkg) } catch (_: Throwable) { null }
            val cls = pmIntent?.component?.className
            if (cls != null) {
                val label = try {
                    app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
                } catch (_: Throwable) { pkg }
                found = PackageLaunchTarget(pkg, cls, u, userId, serial, label, isCurrent)
            }
        }
        if (found != null) {
            ElderLog.log(app, "AnxDualApp", "target pkg=$pkg userId=$userId serial=$serial cls=${found.className} current=$isCurrent")
            byUser[userId] = found
        }
    }
    val out = byUser.values.sortedWith(compareByDescending<PackageLaunchTarget> { it.isCurrentUser }.thenBy { it.userId })
    ElderLog.log(app, "AnxDualApp", "query pkg=$pkg users=${users.size} targets=${out.size}")
    return out
}

/**
 * 按选定用户空间直接拉起指定组件，不再走系统选择器；失败返回 false，不擅自改开主空间账号。
 * v0.15.30：分身空间启动失败时绝不回退到不带 UserHandle 的 startActivity
 * （那会触发 MIUI 的「原始应用/双开应用」系统选择器或打开错误账号）。
 * userHandle 直接取自系统 API 本次查询返回的对象，不依赖隐藏 API 构造。
 *
 * v0.15.32：`expectSystemDualPick = true` 表示这是同包名多空间（双开/分身）场景。
 * 在 MIUI / HyperOS 上系统服务会拦截第三方桌面调用并弹出 XSpaceResolveActivity 选择框；
 * 这里提前通知无障碍服务在接下来 10 秒内按本次目标（主空间 / 双开空间）自动点选，
 * 让用户点卡片后不必再选一次。没有开启无障碍或不是 MIUI 时此参数无副作用。
 */
fun launchPackageTarget(
    context: Context,
    target: PackageLaunchTarget,
    expectSystemDualPick: Boolean = false,
): Boolean {
    val app = context.applicationContext
    if (expectSystemDualPick) {
        val service = WeChatCallAccessibilityService.instance
        if (service != null) {
            service.expectDualChoice(wantDual = !target.isCurrentUser)
        } else {
            ElderLog.log(
                app, "AnxDualApp",
                "无障碍服务未连接，MIUI 系统双开选择框无法自动点选（请到设置开启「微信通话助手」无障碍）",
            )
        }
    }
    val component = android.content.ComponentName(target.packageName, target.className)
    val la = app.getSystemService(android.content.pm.LauncherApps::class.java)
    if (la != null) {
        try {
            la.startMainActivity(component, target.userHandle, null, null)
            ElderLog.log(app, "AnxDualApp", "launch ok via LauncherApps pkg=${target.packageName} userId=${target.userId} cls=${target.className}")
            return true
        } catch (t: Throwable) {
            ElderLog.log(app, "AnxDualApp", "startMainActivity failed pkg=${target.packageName} userId=${target.userId} cls=${target.className}: ${t.javaClass.simpleName} ${t.message}")
        }
    } else {
        ElderLog.log(app, "AnxDualApp", "LauncherApps unavailable, userId=${target.userId}")
    }
    // 只有当前用户才允许走普通 startActivity 兜底
    if (!target.isCurrentUser) {
        ElderLog.log(app, "AnxDualApp", "skip fallback startActivity for non-current user ${target.userId}")
        return false
    }
    try {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
        ElderLog.log(app, "AnxDualApp", "launch ok via startActivity pkg=${target.packageName}")
        return true
    } catch (t: Throwable) {
        val fallback = try { app.packageManager.getLaunchIntentForPackage(target.packageName) } catch (_: Throwable) { null }
        if (fallback != null) {
            try {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(fallback)
                ElderLog.log(app, "AnxDualApp", "launch ok via pm fallback pkg=${target.packageName}")
                return true
            } catch (e: Throwable) {
                ElderLog.log(app, "AnxDualApp", "pm fallback failed: ${e.javaClass.simpleName} ${e.message}")
            }
        } else {
            ElderLog.log(app, "AnxDualApp", "startActivity failed: ${t.javaClass.simpleName} ${t.message}; no pm fallback")
        }
        return false
    }
}
