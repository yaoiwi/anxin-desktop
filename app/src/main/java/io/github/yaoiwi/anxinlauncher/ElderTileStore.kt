package io.github.yaoiwi.anxinlauncher

import android.content.Context
import java.io.File

/**
 * 桌面磁贴顺序 + 自定义名称 + 自定义配色统一读写 filesDir/config.json。
 * 首页长按卡片编辑和子女设置「管理桌面磁贴」共用同一入口，避免两处格式不一致。
 */
class ElderTileStore(context: Context) {
    private val appContext = context.applicationContext

    data class Snapshot(
        val tiles: List<String>,
        val labels: Map<String, String>,
        val colors: Map<String, Int> = emptyMap(),
    )

    fun load(): Snapshot {
        val f = File(appContext.filesDir, "config.json")
        val cfg = try {
            if (f.exists()) Config.fromJson(f.readText()) else Config()
        } catch (_: Exception) { Config() }
        // v0.7.9：旧版微信语音/视频两张通用卡自动合并为一张「微信通话」，标签与配色一并迁移
        val rawTiles = cfg.elderTiles.toList()
        val tiles = ElderGuard.migrateLegacyWxTiles(rawTiles)
        val legacyKeys = rawTiles.filter { ElderGuard.isLegacyWxTile(it) }
        val rawLabels = cfg.elderTileLabels.filterKeys { it in rawTiles }
        val labels = rawLabels.filterKeys { it !in legacyKeys }.toMutableMap().apply {
            if (ElderGuard.ACTION_WX_CALL !in this) {
                legacyKeys.firstNotNullOfOrNull { rawLabels[it] }?.let { put(ElderGuard.ACTION_WX_CALL, it) }
            }
        }
        val rawColors = cfg.elderTileColors.filterKeys { it in rawTiles }
        val colors = rawColors.filterKeys { it !in legacyKeys }.toMutableMap().apply {
            if (ElderGuard.ACTION_WX_CALL !in this) {
                legacyKeys.firstNotNullOfOrNull { rawColors[it] }?.let { put(ElderGuard.ACTION_WX_CALL, it) }
            }
        }
        return Snapshot(tiles, labels, colors)
    }

    /** 保存磁贴顺序与标签覆盖；至少保留 1 张卡片，避免老人首页变空白（保留已有配色） */
    fun save(tiles: List<String>, labels: Map<String, String>): Snapshot =
        save(tiles, labels, load().colors)

    /** 保存顺序、标签与自定义配色 */
    fun save(tiles: List<String>, labels: Map<String, String>, colors: Map<String, Int>): Snapshot {
        val cleanTiles = tiles.map { it.trim() }.filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf(ElderGuard.ACTION_DIAL) }
        val cleanLabels = labels.entries
            .filter { it.key in cleanTiles }
            .associate { it.key to ElderGuard.sanitizeTileLabel(it.value) }
            .filterValues { it.isNotEmpty() }
        val cleanColors = colors.entries
            .filter { it.key in cleanTiles && it.value in 0..7 }
            .associate { it.key to it.value }
        try {
            val f = File(appContext.filesDir, "config.json")
            val cfg = if (f.exists()) Config.fromJson(f.readText()) else Config()
            cfg.elderTiles = cleanTiles.toMutableList()
            cfg.elderTileLabels = cleanLabels.toMutableMap()
            cfg.elderTileColors = cleanColors.toMutableMap()
            writeAtomic(f, cfg)
        } catch (_: Throwable) { /* 写失败不抛给长辈界面 */ }
        return Snapshot(cleanTiles, cleanLabels, cleanColors)
    }

    /** 单独改某张磁贴颜色（null 表示恢复默认配色） */
    fun saveColor(key: String, colorIndex: Int?) {
        try {
            val f = File(appContext.filesDir, "config.json")
            val cfg = if (f.exists()) Config.fromJson(f.readText()) else Config()
            if (colorIndex == null) cfg.elderTileColors.remove(key)
            else if (colorIndex in 0..7) cfg.elderTileColors[key] = colorIndex
            writeAtomic(f, cfg)
        } catch (_: Throwable) {}
    }

    private fun writeAtomic(f: File, cfg: Config) {
        val text = cfg.toJson().toString()
        val tmp = File(appContext.filesDir, "config.json.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) {
            f.writeText(text)
            tmp.delete()
        }
    }
}
