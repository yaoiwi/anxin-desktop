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

        // 3. 微信通话助手（无障碍）
        items += Item(
            key = "accessibility",
            title = "微信通话助手",
            detail = if (input.accessibilityOn) {
                "已开启：微信语音/视频、收款码、扫一扫可用"
            } else {
                "未开启：微信语音/视频、收款码、扫一扫需要它；不常用微信可忽略"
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
