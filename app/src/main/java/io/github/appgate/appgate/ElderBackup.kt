package io.github.appgate.appgate

import org.json.JSONArray
import org.json.JSONObject

/**
 * 长辈桌面配置备份（v0.4.0）：把磁贴顺序/名称、紧急信息卡、家人列表和界面偏好
 * 打包成一个 JSON 文件，走系统 SAF 选择器导出/导入（免存储权限）。
 *
 * 安全边界：
 *  - PIN 及其哈希【不进备份】——防止备份文件泄露 PIN，也避免误导入把新手机锁死；
 *    导入只恢复桌面/界面/家人，本机 PIN 保持不变。
 *  - 家人头像图片不进备份（只有文件名）——导入到新手机后头像回落姓名首字，
 *    可在「管理家人」里重新选头像。
 * 全部纯函数，便于 JVM 单测。
 */
object ElderBackup {
    const val BACKUP_TYPE = "anxin-elder-backup"
    /** v3（0.5.0）起包含通用提醒与 SOS 自动短信开关；旧备份仍可导入，缺字段回落默认 */
    const val BACKUP_VERSION = 3

    /** 随备份一起恢复的界面偏好（不含 PIN） */
    data class PrefsSnapshot(
        val fontTier: Int = 0,
        val darkMode: Boolean = false,
        val directDial: Boolean = false,
        val wxAutoAnswer: Boolean = false,
        /** v0.4.3：磁贴主题 0 简约卡片 / 1 Windows 磁贴 / 2 大字单列；旧备份缺字段回落 1 */
        val homeStyle: Int = 1,
        /** v0.5.0：SOS 自动短信开关（权限需在新设备上重新授予） */
        val sosAutoSms: Boolean = false,
    )

    data class BackupData(
        val tiles: List<String>,
        val labels: Map<String, String>,
        val infoCard: ElderInfoCard,
        val family: List<FamilyContact>,
        val prefs: PrefsSnapshot,
        val meds: List<ElderMed> = emptyList(),
        /** v0.5.0：通用提醒（复诊/缴费/生日） */
        val reminders: List<ElderReminder> = emptyList(),
        /** v0.5.0：磁贴自定义配色（key -> 0..7） */
        val tileColors: Map<String, Int> = emptyMap(),
    )

    /** 构建备份 JSON（exportedAt 传"yyyy-MM-dd HH:mm"即可，仅用于人看） */
    fun build(data: BackupData, exportedAt: String): JSONObject {
        val labelsObj = JSONObject()
        data.labels.forEach { (k, v) -> labelsObj.put(k, v) }
        val colorsObj = JSONObject()
        data.tileColors.forEach { (k, v) -> colorsObj.put(k, v) }
        return JSONObject()
            .put("type", BACKUP_TYPE)
            .put("version", BACKUP_VERSION)
            .put("exportedAt", exportedAt)
            .put(
                "prefs",
                JSONObject()
                    .put("fontTier", data.prefs.fontTier)
                    .put("darkMode", data.prefs.darkMode)
                    .put("directDial", data.prefs.directDial)
                    .put("wxAutoAnswer", data.prefs.wxAutoAnswer)
                    .put("homeStyle", data.prefs.homeStyle)
                    .put("sosAutoSms", data.prefs.sosAutoSms),
            )
            .put("tiles", JSONArray(sanitizeTiles(data.tiles)))
            .put("tileLabels", labelsObj)
            .put("tileColors", colorsObj)
            .put("infoCard", ElderInfoCards.toJson(data.infoCard))
            .put("family", JSONArray(ElderFamily.toJson(data.family)))
            .put("meds", JSONArray(ElderMeds.toJson(data.meds)))
            .put("reminders", JSONArray(ElderReminders.toJson(data.reminders)))
    }

    /** 解析备份文本；类型不符或 JSON 损坏返回 null（调用方提示"不是有效的备份文件"） */
    fun parse(text: String): BackupData? {
        return try {
            val o = JSONObject(text)
            if (o.optString("type") != BACKUP_TYPE) return null
            val prefsObj = o.optJSONObject("prefs") ?: JSONObject()
            val prefs = PrefsSnapshot(
                fontTier = prefsObj.optInt("fontTier", 0).coerceIn(0, 2),
                darkMode = prefsObj.optBoolean("darkMode", false),
                directDial = prefsObj.optBoolean("directDial", false),
                wxAutoAnswer = prefsObj.optBoolean("wxAutoAnswer", false),
                homeStyle = prefsObj.optInt("homeStyle", 1).coerceIn(0, 2),
                sosAutoSms = prefsObj.optBoolean("sosAutoSms", false),
            )
            val tiles = sanitizeTiles(
                (0 until o.optJSONArray("tiles")?.length().let { len -> len ?: 0 })
                    .mapNotNull { i -> o.optJSONArray("tiles")?.optString(i) }
            )
            val labels = mutableMapOf<String, String>()
            o.optJSONObject("tileLabels")?.let { obj ->
                obj.keys().forEach { k ->
                    val v = ElderGuard.sanitizeTileLabel(obj.optString(k, ""))
                    if (k.isNotBlank() && v.isNotEmpty()) labels[k] = v
                }
            }
            val family = ElderFamily.fromJson(o.optJSONArray("family")?.toString().orEmpty())
            val meds = ElderMeds.fromJson(o.optJSONArray("meds")?.toString().orEmpty())
            val reminders = ElderReminders.fromJson(o.optJSONArray("reminders")?.toString().orEmpty())
            val tileColors = mutableMapOf<String, Int>()
            o.optJSONObject("tileColors")?.let { obj ->
                obj.keys().forEach { k ->
                    val v = obj.optInt(k, -1)
                    if (k in tiles && v in 0..7) tileColors[k] = v
                }
            }
            BackupData(
                tiles = tiles,
                labels = labels.filterKeys { it in tiles },
                infoCard = ElderInfoCards.fromJson(o.optJSONObject("infoCard")),
                family = family,
                prefs = prefs,
                meds = meds,
                reminders = reminders,
                tileColors = tileColors,
            )
        } catch (_: Throwable) { null }
    }

    /** 磁贴 key 清洗：去空白、去重、封顶；空列表回落默认（避免导入坏文件桌面空白） */
    fun sanitizeTiles(tiles: List<String>): List<String> =
        tiles.map { it.trim() }.filter { it.isNotEmpty() }
            .distinct().take(ElderGuard.MAX_TILES)
            .ifEmpty { ElderGuard.DEFAULT_TILES }
}
