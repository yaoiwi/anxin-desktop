package io.github.yaoiwi.anxinlauncher

/**
 * v0.11.1：一键体检的纯逻辑。
 *
 * 把权限、保活、微信通话助手（无障碍）、微信安装、备份、PIN、首次向导合成一张清单，
 * 子女打开设置页点一下，就能看到哪项没配好、该去哪里处理。
 * 只根据传入快照计算，不访问 Android API，便于 JVM 单测。
 */
object ElderHealthCheck {
    enum class State { OK, WARN }

    data class Input(
        val permissionGranted: Int,
        val permissionTotal: Int,
        val keepAlive: ElderKeepAlive.Status,
        val accessibilityOn: Boolean,
        val wechatInstalled: Boolean,
        val wechatVersion: String,
        val lastBackupAtMs: Long,
        val hasBackupData: Boolean,
        val pinEnabled: Boolean,
        val wizardDone: Boolean,
        val nowMs: Long,
        /** v0.15.1：系统无障碍开关开着、但服务正在重连（与「开关未开启」分开，后者才算缺项） */
        val accessibilityConnecting: Boolean = false,
        /** v0.15.3：紧急求助自动短信开关与「发送短信」权限是否仍有效（未开启 SOS 时权限项不列入缺项） */
        val sosSmsOn: Boolean = false,
        val sosSmsPermissionGranted: Boolean = true,
    )

    data class Item(
        val key: String,
        val title: String,
        val detail: String,
        val state: State,
    ) {
        val ok: Boolean get() = state == State.OK

        /** 未就绪时按钮上的文字；已就绪返回空串（不显示按钮） */
        val actionLabel: String
            get() = if (ok) "" else when (key) {
                "permissions" -> "去允许"
                "keepalive" -> "去检查"
                "accessibility" -> "去开启"
                "wechat" -> "知道了"
                "backup" -> "去导出"
                "pin" -> "去设置"
                "wizard" -> "去向导"
                else -> ""
            }
    }

    data class Report(
        val items: List<Item>,
        val done: Int,
        val total: Int,
    ) {
        val allOk: Boolean get() = total > 0 && done >= total
        val pending: List<Item> get() = items.filter { !it.ok }

        val headline: String
            get() = if (allOk) "体检通过，${total} 项都已就绪"
            else "还有 ${total - done} 项建议处理：" + pending.joinToString("、") { it.title }
    }

    fun build(input: Input): Report {
        val items = mutableListOf<Item>()

        // 1. 权限
        val permTotal = input.permissionTotal.coerceAtLeast(0)
        val permGranted = input.permissionGranted.coerceIn(0, permTotal.coerceAtLeast(0))
        val permOk = permTotal == 0 || permGranted >= permTotal
        items += Item(
            key = "permissions",
            title = "权限",
            detail = when {
                permTotal == 0 -> "无需申请权限"
                permOk -> "已允许 $permGranted/$permTotal 项"
                else -> "已允许 $permGranted/$permTotal 项；未允许也能用基础功能，可按需到「权限管理」补开"
            },
            state = if (permOk) State.OK else State.WARN,
        )

        // 2. 保活
        val keepOk = ElderKeepAlive.allReady(input.keepAlive)
        items += Item(
            key = "keepalive",
            title = "保活",
            detail = ElderKeepAlive.summary(input.keepAlive),
            state = if (keepOk) State.OK else State.WARN,
        )

        // 3. 微信通话助手（无障碍）：开关是否开启看系统设置；已开启但暂未连上不算缺项
        items += Item(
            key = "accessibility",
            title = "微信通话助手",
            detail = when {
                !input.accessibilityOn -> "未开启：微信语音/视频、收款码、扫一扫需要它；不常用微信可忽略"
                input.accessibilityConnecting -> "系统开关已开启，服务正在连接/重连（刚开机或更新后稍等片刻会自动恢复）"
                else -> "已开启：微信语音/视频、收款码、扫一扫可用"
            },
            state = if (input.accessibilityOn) State.OK else State.WARN,
        )

        // 4. 微信
        val version = input.wechatVersion.trim()
        items += Item(
            key = "wechat",
            title = "微信",
            detail = if (input.wechatInstalled) {
                if (version.isEmpty()) "已安装" else "已安装（版本 $version）"
            } else {
                "未安装：微信通话、微信收款码/扫一扫磁贴不可用"
            },
            state = if (input.wechatInstalled) State.OK else State.WARN,
        )

        // 5. 备份
        val days = ElderBackupHint.daysSince(input.lastBackupAtMs, input.nowMs)
        val backupOk = !input.hasBackupData || (days in 0 until ElderBackupHint.OVERDUE_DAYS)
        items += Item(
            key = "backup",
            title = "备份",
            detail = when {
                !input.hasBackupData -> "暂无需备份的数据（添加家人/提醒后可导出一份）"
                days < 0 -> "还没有导出过备份，换手机或误删会丢配置"
                days >= ElderBackupHint.OVERDUE_DAYS -> "已经 $days 天没备份了（建议 ${ElderBackupHint.OVERDUE_DAYS} 天内导出一次）"
                days == 0 -> "上次备份：今天"
                else -> "上次备份：$days 天前"
            },
            state = if (backupOk) State.OK else State.WARN,
        )

        // 6. 子女设置 PIN
        items += Item(
            key = "pin",
            title = "PIN 保护",
            detail = if (input.pinEnabled) "已开启：进入设置页需输入子女密码"
            else "未开启：建议设置，防止老人误改设置",
            state = if (input.pinEnabled) State.OK else State.WARN,
        )

        // 7. 首次配置向导
        items += Item(
            key = "wizard",
            title = "首次向导",
            detail = if (input.wizardDone) "已完成"
            else "未完成：建议按向导检查权限、保活和默认桌面",
            state = if (input.wizardDone) State.OK else State.WARN,
        )

        return Report(
            items = items,
            done = items.count { it.ok },
            total = items.size,
        )
    }
}


/**
 * v0.15.0：家属配置清单（参考银杏「家属配置清单」收敛版）。
 * - 必要 2 项：常用联系人、可打电话——凑齐这两项老人就具备最核心的桌面用途，可以先进入首页使用；
 * - 建议项：默认桌面、权限、保活、微信通话助手（仅在装了微信时列出）、备份、PIN、首次向导；
 * - UI 默认【只列缺项】，已完成项折叠在「查看已完成」里，避免一长串绿勾干扰家属找缺项。
 */
data class ChecklistItem(
    val key: String,
    val title: String,
    val detail: String,
    val ok: Boolean,
    val actionLabel: String,
)

data class FamilyChecklist(
    val essential: List<ChecklistItem>,
    val recommended: List<ChecklistItem>,
) {
    val essentialDone: Int get() = essential.count { it.ok }
    val essentialTotal: Int get() = essential.size
    val recDone: Int get() = recommended.count { it.ok }
    val recTotal: Int get() = recommended.size
    val doneItems: List<ChecklistItem> get() = (essential + recommended).filter { it.ok }
    val recPendingCount: Int get() = recommended.count { !it.ok }
    val pendingCount: Int get() = essential.count { !it.ok } + recPendingCount
    val essentialReady: Boolean get() = essentialDone >= essentialTotal

    val summaryText: String
        get() = buildString {
            append("必要 $essentialDone/$essentialTotal")
            if (pendingCount == 0) append(" · 全部就绪 ✓")
            else if (essentialDone < essentialTotal) append(" · 建议还差 ${recommended.count { !it.ok }} 项")
            else append(" · 建议还差 $pendingCount 项")
        }

    val summaryLine: String
        get() = when {
            pendingCount == 0 -> "必要设置与建议项全部完成 ✓"
            essentialReady -> "必要设置已齐（$essentialDone/$essentialTotal），建议项还差 $pendingCount 项，点这里处理 ›"
            else -> "必要设置还差 ${essentialTotal - essentialDone} 项、建议项还差 ${recommended.count { !it.ok }} 项，点这里补齐 ›"
        }

    val headline: String
        get() = if (pendingCount == 0) "全部配置已完成，老人可以直接使用"
        else "必要设置 $essentialDone/$essentialTotal 已完成 · 建议项还差 $recPendingCount 项"
}

fun buildFamilyChecklist(input: ElderHealthCheck.Input, contactCount: Int, canOpenDialer: Boolean): FamilyChecklist {
    val base = ElderHealthCheck.build(input)
    val baseMap = base.items.associateBy { it.key }

    val essential = listOf(
        ChecklistItem(
            key = "contacts",
            title = "常用联系人",
            detail = if (contactCount > 0) "已添加 $contactCount 位联系人，老人可点头像拨号"
            else "还没添加联系人：先加 1 位家人，就能在首页一键拨号",
            ok = contactCount > 0,
            actionLabel = if (contactCount > 0) "" else "去添加",
        ),
        ChecklistItem(
            key = "dial",
            title = "打电话功能",
            detail = if (canOpenDialer) "系统拨号可用，点联系人即可发起呼叫"
            else "未检测到可用的系统拨号应用，请检查系统电话功能",
            ok = canOpenDialer,
            actionLabel = if (canOpenDialer) "" else "去检查",
        ),
    )

    val recommended = ArrayList<ChecklistItem>()
    val defaultHomeOk = input.keepAlive.isDefaultHome
    recommended += ChecklistItem(
        key = "defaultHome",
        title = "默认桌面",
        detail = if (defaultHomeOk) "安心桌面已是默认桌面，按 Home 键直接回来"
        else "设为默认桌面后，老人按 Home 键不会再迷路",
        ok = defaultHomeOk,
        actionLabel = if (defaultHomeOk) "" else "去设为默认桌面",
    )
    for (key in listOf("permissions", "keepalive", "accessibility", "backup", "pin", "wizard")) {
        // 未安装微信时不向家属强推「微信通话助手」无障碍
        if (key == "accessibility" && !input.wechatInstalled) continue
        val b = baseMap[key] ?: continue
        recommended += ChecklistItem(
            key = b.key,
            title = b.title,
            detail = b.detail,
            ok = b.ok,
            actionLabel = b.actionLabel,
        )
    }
    if (input.sosSmsOn) {
        val sosOk = input.sosSmsPermissionGranted
        recommended += ChecklistItem(
            key = "sosSms",
            title = "求助短信权限",
            detail = if (sosOk) "紧急求助自动短信已开启，「发送短信」权限已允许"
            else "紧急求助自动短信已开启，但「发送短信」权限未允许或被系统收回，真求助时短信会发不出",
            ok = sosOk,
            actionLabel = if (sosOk) "" else "去允许",
        )
    }
    return FamilyChecklist(essential = essential, recommended = recommended)
}
