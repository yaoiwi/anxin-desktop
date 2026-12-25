package io.github.yaoiwi.anxinlauncher

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * 紧急信息卡（v0.4.0）：走失求助与突发状况时给路人/急救人员看的大字信息。
 * 参考乐龄桌面的「家庭地址卡」：大字住址 + 一键导航回家；再补上血型、病史、
 * 过敏、常用药等急救关键信息。全部纯本地存储（config.json），零权限、不联网。
 */
data class ElderInfoCard(
    val name: String = "",        // 长辈姓名
    val address: String = "",     // 家庭住址（一键导航回家）
    val bloodType: String = "",   // 血型
    val diseases: String = "",    // 慢性病 / 病史
    val allergies: String = "",   // 药物 / 食物过敏
    val medications: String = "", // 常用药
    val note: String = "",        // 其他备注
)

object ElderInfoCards {
    /** 单字段上限：信息卡是大字展示，字段过长会挤爆一屏 */
    private const val MAX_SHORT = 12
    private const val MAX_LONG = 120
    private const val MAX_ADDRESS = 80

    /** 清洗（纯函数）：去空白 + 截断到字段上限 */
    fun sanitize(card: ElderInfoCard): ElderInfoCard = card.copy(
        name = card.name.trim().take(MAX_SHORT),
        address = card.address.trim().take(MAX_ADDRESS),
        bloodType = card.bloodType.trim().take(MAX_SHORT),
        diseases = card.diseases.trim().take(MAX_LONG),
        allergies = card.allergies.trim().take(MAX_LONG),
        medications = card.medications.trim().take(MAX_LONG),
        note = card.note.trim().take(MAX_LONG),
    )

    /** 是否完全没填：桌面和求助页据此决定是否显示入口 */
    fun isEmpty(card: ElderInfoCard): Boolean =
        card.name.isBlank() && card.address.isBlank() && card.bloodType.isBlank() &&
            card.diseases.isBlank() && card.allergies.isBlank() && card.medications.isBlank() &&
            card.note.isBlank()

    fun toJson(card: ElderInfoCard): JSONObject {
        val c = sanitize(card)
        return JSONObject()
            .put("name", c.name)
            .put("address", c.address)
            .put("bloodType", c.bloodType)
            .put("diseases", c.diseases)
            .put("allergies", c.allergies)
            .put("medications", c.medications)
            .put("note", c.note)
    }

    fun fromJson(o: JSONObject?): ElderInfoCard {
        if (o == null) return ElderInfoCard()
        return sanitize(
            ElderInfoCard(
                name = o.optString("name", ""),
                address = o.optString("address", ""),
                bloodType = o.optString("bloodType", ""),
                diseases = o.optString("diseases", ""),
                allergies = o.optString("allergies", ""),
                medications = o.optString("medications", ""),
                note = o.optString("note", ""),
            )
        )
    }
}

/**
 * 信息卡本地存储：写入 filesDir/config.json 的 elderInfoCard 字段，
 * 与磁贴共用同一份配置文件（一次备份即可带走），读写模式与 ElderTileStore 一致。
 */
class ElderInfoCardStore(context: Context) {
    private val appContext = context.applicationContext

    fun load(): ElderInfoCard {
        val f = File(appContext.filesDir, "config.json")
        return try {
            val cfg = if (f.exists()) Config.fromJson(f.readText()) else Config()
            cfg.elderInfoCard
        } catch (_: Throwable) { ElderInfoCard() }
    }

    fun save(card: ElderInfoCard): ElderInfoCard {
        val clean = ElderInfoCards.sanitize(card)
        try {
            val f = File(appContext.filesDir, "config.json")
            val cfg = if (f.exists()) Config.fromJson(f.readText()) else Config()
            cfg.elderInfoCard = clean
            val tmp = File(appContext.filesDir, "config.json.tmp")
            tmp.writeText(cfg.toJson().toString())
            if (!tmp.renameTo(f)) {
                f.writeText(cfg.toJson().toString())
                tmp.delete()
            }
        } catch (_: Throwable) { /* 写失败不抛给长辈界面 */ }
        return clean
    }
}
