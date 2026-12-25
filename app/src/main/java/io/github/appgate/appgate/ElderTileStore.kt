package io.github.appgate.appgate

import android.content.Context
import java.io.File

/**
 * 桌面磁贴顺序 + 自定义名称统一读写 filesDir/config.json。
 * 首页长按卡片编辑和子女设置「管理桌面磁贴」共用同一入口，避免两处格式不一致。
 */
class ElderTileStore(context: Context) {
    private val appContext = context.applicationContext

    data class Snapshot(
        val tiles: List<String>,
        val labels: Map<String, String>,
    )

    fun load(): Snapshot {
        val f = File(appContext.filesDir, "config.json")
        val cfg = try {
            if (f.exists()) Config.fromJson(f.readText()) else Config()
        } catch (_: Exception) { Config() }
        val labels = cfg.elderTileLabels.filterKeys { it in cfg.elderTiles }
        return Snapshot(cfg.elderTiles.toList(), labels)
    }

    /** 保存磁贴顺序与标签覆盖；至少保留 1 张卡片，避免老人首页变空白 */
    fun save(tiles: List<String>, labels: Map<String, String>): Snapshot {
        val cleanTiles = tiles.map { it.trim() }.filter { it.isNotEmpty() }
            .distinct().take(ElderGuard.MAX_TILES)
            .ifEmpty { listOf(ElderGuard.ACTION_DIAL) }
        val cleanLabels = labels.entries
            .filter { it.key in cleanTiles }
            .associate { it.key to ElderGuard.sanitizeTileLabel(it.value) }
            .filterValues { it.isNotEmpty() }
        try {
            val f = File(appContext.filesDir, "config.json")
            val cfg = if (f.exists()) Config.fromJson(f.readText()) else Config()
            cfg.elderTiles = cleanTiles.toMutableList()
            cfg.elderTileLabels = cleanLabels.toMutableMap()
            val tmp = File(appContext.filesDir, "config.json.tmp")
            tmp.writeText(cfg.toJson().toString())
            if (!tmp.renameTo(f)) {
                f.writeText(cfg.toJson().toString())
                tmp.delete()
            }
        } catch (_: Throwable) { /* 写失败不抛给长辈界面 */ }
        return Snapshot(cleanTiles, cleanLabels)
    }
}
