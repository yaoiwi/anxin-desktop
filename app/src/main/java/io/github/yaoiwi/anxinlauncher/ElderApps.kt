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
