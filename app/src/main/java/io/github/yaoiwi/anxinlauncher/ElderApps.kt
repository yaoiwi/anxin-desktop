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

/** 一个具体用户空间里的应用启动目标（双开/分身应用同包名但 userHandle 不同） */
data class PackageLaunchTarget(
    val packageName: String,
    val className: String,
    val userHandle: android.os.UserHandle,
    val userSerial: Long,
    val appLabel: String,
    val isCurrentUser: Boolean,
)

/**
 * 查询某包名在主空间和各分身/工作资料空间中的启动目标；每个用户空间最多取一个启动入口，避免同一空间多入口被误判成双开。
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
        try { users.addAll(um.userProfiles) } catch (_: Throwable) {}
    }
    if (la != null) {
        try { users.addAll(la.profiles) } catch (_: Throwable) {}
    }

    val bySerial = LinkedHashMap<Long, PackageLaunchTarget>()
    // v0.15.17：诊断日志（tag AnxDualApp）。个别 ROM（如 MIUI 双开 user 999）对分身空间拿不到
    // serialNumber，userSerial 会是 -1；这里把每个空间的结果打出来，用户回传日志即可定位弹窗循环问题。
    for (u in users) {
        val serial = try {
            um?.getSerialNumberForUser(u) ?: -1L
        } catch (t: Throwable) {
            android.util.Log.w("AnxDualApp", "getSerialNumberForUser failed for $u", t)
            -1L
        }
        if (serial < -1L || bySerial.containsKey(serial)) continue
        val isCurrent = u == myUser
        var found: PackageLaunchTarget? = null
        if (la != null) {
            val list = try { la.getActivityList(pkg, u) } catch (t: Throwable) {
                android.util.Log.w("AnxDualApp", "getActivityList failed pkg=$pkg user=$u", t)
                null
            }
            if (!list.isNullOrEmpty()) {
                val info = list.firstOrNull { it.componentName?.packageName == pkg } ?: list.first()
                val comp = info.componentName
                if (comp != null) {
                    val label = try { info.label?.toString().orEmpty() } catch (_: Throwable) { "" }
                    found = PackageLaunchTarget(
                        pkg, comp.className, u, serial,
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
                found = PackageLaunchTarget(pkg, cls, u, serial, label, isCurrent)
            }
        }
        if (found != null) {
            android.util.Log.d("AnxDualApp", "target pkg=$pkg serial=$serial cls=${found.className} current=$isCurrent")
            bySerial[serial] = found
        }
    }
    val out = bySerial.values.sortedWith(compareByDescending<PackageLaunchTarget> { it.isCurrentUser }.thenBy { it.userSerial })
    android.util.Log.d("AnxDualApp", "query pkg=$pkg users=${users.size} targets=${out.size}")
    return out
}

/** 按选定用户空间直接拉起指定组件，不再走系统选择器；失败返回 false，不擅自改开主空间账号 */
fun launchPackageTarget(context: Context, target: PackageLaunchTarget): Boolean {
    val app = context.applicationContext
    val component = android.content.ComponentName(target.packageName, target.className)
    val la = app.getSystemService(android.content.pm.LauncherApps::class.java)
    if (la != null) {
        try {
            la.startMainActivity(component, target.userHandle, null, null)
            return true
        } catch (_: Throwable) {}
    }
    try {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
        return true
    } catch (_: Throwable) {
        if (target.isCurrentUser) {
            val fallback = try { app.packageManager.getLaunchIntentForPackage(target.packageName) } catch (_: Throwable) { null }
            if (fallback != null) {
                try {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    app.startActivity(fallback)
                    return true
                } catch (_: Throwable) {}
            }
        }
        return false
    }
}
