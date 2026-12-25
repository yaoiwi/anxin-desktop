package io.github.yaoiwi.anxinlauncher

/**
 * v0.12.0：首页低电量提醒（参考乐龄桌面「异常时才出现」与老人桌面的低电量弹窗）。
 * 只在桌面显示，不联网、不弹窗打扰：
 *  - ≤20% 且未在充电：顶部红色提醒条「电量不足，请充电」+ 语音播报一次；
 *  - ≤10% 且未在充电：升级为「电量很低，请马上充电」再播报一次；
 *  - 插上充电或电量回升后自动消失，下次再低会重新提醒。
 */
object ElderBattery {
    const val LOW_PERCENT = 20
    const val CRITICAL_PERCENT = 10

    /** 0 = 正常 / 充电中，1 = 电量偏低（≤20%），2 = 电量很低（≤10%） */
    fun tier(percent: Int, charging: Boolean): Int = when {
        charging || percent < 0 -> 0
        percent <= CRITICAL_PERCENT -> 2
        percent <= LOW_PERCENT -> 1
        else -> 0
    }

    /** 返回 (新档位, 是否需要播报)：只在档位升级时播报，避免每次电量变化都吵 */
    fun update(lastTier: Int, percent: Int, charging: Boolean): Pair<Int, Boolean> {
        val t = tier(percent, charging)
        if (t == 0) return 0 to false
        return t to (t > lastTier)
    }

    fun bannerText(percent: Int, charging: Boolean): String = when (tier(percent, charging)) {
        2 -> "电量很低，只剩 $percent%，请马上充电"
        1 -> "电量不足，剩 $percent%，请充电"
        else -> ""
    }

    fun speechText(percent: Int, tier: Int): String = when {
        tier >= 2 -> "电量很低，只剩 $percent%，请马上充电"
        tier == 1 -> "电量不足，剩 $percent%，请充电"
        else -> ""
    }
}

/** 进程内记住上次播报到哪一档，避免每次回到桌面都重复播报；插电或电量回升后重置 */
object ElderBatteryWatch {
    @Volatile private var lastTier: Int = 0

    /** 返回本次需要播报的档位（0 表示不用播） */
    fun onReading(percent: Int, charging: Boolean): Int {
        val (tier, announce) = ElderBattery.update(lastTier, percent, charging)
        lastTier = tier
        return if (announce) tier else 0
    }

    fun reset() {
        lastTier = 0
    }
}
