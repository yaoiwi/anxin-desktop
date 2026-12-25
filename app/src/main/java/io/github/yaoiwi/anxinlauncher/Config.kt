package io.github.yaoiwi.anxinlauncher

import org.json.JSONArray
import org.json.JSONObject

/**
 * 配置模型。全部以 JSON 存本地文件，便于导出/导入与跨进程（hook 进程）读取。
 * 版本号 + 迁移：老配置缺字段时用默认值补齐，不丢用户已有选择。
 */
data class Config(
    // —— 安装管控（硬边界，全部走 root shell）——
    var installBlock: Boolean = true,       // 批量关闭未知来源安装权限
    var autoRestore: Boolean = true,        // 开机/系统更新后自动恢复策略
    var cleanDownload: Boolean = true,      // 定时清理下载目录里的 APK

    // —— 体验优化（LSP hook，只 hook 普通 App 进程）——
    var shakeBlock: Boolean = true,         // 摇一摇抑制
    var jumpBlock: Boolean = true,          // 跳商店拦截
    var jumpAppBlock: Boolean = true,       // 禁止跳转 App：受控 App 跨应用跳转时，目标不在白名单则拦下（v0.1.55 起默认开，白名单做厚降低误伤）
    var chainBlock: Boolean = true,         // 后台关联启动拦截：无用户交互时自动跨应用拉起，即使目标在白名单也拦（v0.1.61 起默认开，防诱导招牌功能）
    var jumpAllowPackages: MutableSet<String> = DEFAULT_JUMP_ALLOW.toMutableSet(), // 跳转白名单：微信/QQ/支付宝/浏览器/地图等刚需默认放行
    var notifyOnBlock: Boolean = true,      // 拦截时弹通知告知（AppGate 自己发，不依赖目标 App 权限）
    // 注：原 noiseInject 开关已并入摇一摇抑制——抑制时固定注入低幅噪声，不再单独暴露。
    // —— 域名过滤（hosts，需 Magisk）——
    var hostsEnabled: Boolean = false,
    var hostsRules: String = DEFAULT_HOSTS_RULES,  // 自定义 hosts 规则（域名黑名单）
    var hostsSubscribeUrl: String = DEFAULT_HOSTS_URL, // hosts 订阅源（标准 hosts 格式）
    var hostsSubscriptionRules: String = "",  // 最近一次从订阅拉取并清洗后的规则缓存

    // —— 界面 / 动画（沿用参考项目风格）——
    var themeStyle: String = THEME_HYPER,   // hyper / md3
    var darkMode: String = "system",        // system / light / dark
    var pageAnimation: Boolean = true,      // 页面切换动画
    var swipePaging: Boolean = true,        // 左右滑动切页
    var floatingBottomBar: Boolean = true,  // 悬浮毛玻璃底栏（hyper/md3 两主题共用同一开关）
    var md3Wallpaper: Boolean = true,       // MD3 跟随壁纸取色
    var hapticFeedback: Boolean = true,

    // —— 白名单 ——
    var whiteListPackages: MutableSet<String> = mutableSetOf(),
    // 快捷磁贴的冻结名单：磁贴点击时一键冻结/解冻这些应用（用户自行添加）
    var tileFreezePackages: MutableSet<String> = mutableSetOf(),
    // —— 被管控应用 ——
    // 双语义由 manageAllApps 决定（无论哪种模式都只覆盖用户应用，系统应用一律不碰）：
    //  - manageAllApps=true（默认）：默认管控所有已装「用户应用」，managedApps 退化为「排除名单」——
    //    只有显式 false 的不管，未列出 / true 都算受管。省去逐个勾选。
    //  - manageAllApps=false：回到名单模式，只有显式 true 的才管（v0.1.61 及以前的行为）。
    var manageAllApps: Boolean = true,
    var managedApps: MutableMap<String, Boolean> = mutableMapOf(),
    // 包名 -> 显示名称（自定义添加的应用也存这里，便于展示）
    var managedAppLabels: MutableMap<String, String> = mutableMapOf(),

    // —— 长辈桌面（Launcher 入口层，无 root 也可用）——
    // 存的是磁贴 key：普通应用为包名，内置动作为 ElderGuard 的 @action/* 标识。
    // 位置顺序即桌面展示顺序（固定不变，避免老人找不到入口）。
    var elderTiles: MutableList<String> = ElderGuard.DEFAULT_TILES.toMutableList(),
    /** v0.3.0：磁贴 key -> 自定义显示名（首页长按卡片或磁贴管理里改名写入） */
    var elderTileLabels: MutableMap<String, String> = mutableMapOf(),
    /** v0.5.0：磁贴 key -> 自定义色板序号（0..7，用于 Windows 磁贴/大字单列主题） */
    var elderTileColors: MutableMap<String, Int> = mutableMapOf(),
    /** v0.4.0：紧急信息卡（大字住址/病史/过敏 + 一键导航回家），纯本地 */
    var elderInfoCard: ElderInfoCard = ElderInfoCard(),

    // —— 统计 ——
    var blockCount: Int = 0,
    var blockCountDate: String = "", // blockCount 归属日期（yyyy-MM-dd），跨天自动归零
    var heartbeatAt: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("v", CONFIG_VERSION)
        put("installBlock", installBlock)
        put("autoRestore", autoRestore)
        put("cleanDownload", cleanDownload)
        put("shakeBlock", shakeBlock)
        put("jumpBlock", jumpBlock)
        put("jumpAppBlock", jumpAppBlock)
        put("chainBlock", chainBlock)
        put("notifyOnBlock", notifyOnBlock)
        put("jumpAllow", JSONArray(jumpAllowPackages))
        put("hostsEnabled", hostsEnabled)
        put("hostsRules", hostsRules)
        put("hostsSubscribeUrl", hostsSubscribeUrl)
        put("hostsSubscriptionRules", hostsSubscriptionRules)
        put("themeStyle", themeStyle)
        put("darkMode", darkMode)
        put("pageAnimation", pageAnimation)
        put("swipePaging", swipePaging)
        put("floatingBottomBar", floatingBottomBar)
        put("md3Wallpaper", md3Wallpaper)
        put("hapticFeedback", hapticFeedback)
        put("whiteList", JSONArray(whiteListPackages))
        put("tileFreeze", JSONArray(tileFreezePackages))
        put("manageAllApps", manageAllApps)
        put("managedApps", JSONObject().apply { managedApps.forEach { (k, v) -> put(k, v) } })
        put("managedAppLabels", JSONObject().apply { managedAppLabels.forEach { (k, v) -> put(k, v) } })
        put("elderTiles", JSONArray(elderTiles))
        put("elderTileLabels", JSONObject().apply { elderTileLabels.forEach { (k, v) -> put(k, v) } })
        put("elderTileColors", JSONObject().apply { elderTileColors.forEach { (k, v) -> put(k, v) } })
        put("elderInfoCard", ElderInfoCards.toJson(elderInfoCard))
        put("blockCount", blockCount)
        put("blockCountDate", blockCountDate)
        put("heartbeatAt", heartbeatAt)
    }

    companion object {
        const val CONFIG_VERSION = 12
        const val THEME_HYPER = "hyper"
        const val THEME_MD3 = "md3"

        /**
         * 禁止跳转 App 的默认白名单：登录/支付/通讯/网页/导航等刚需，跨应用跳转时优先放行。
         * v0.1.55 起「禁止跳转 App」默认开启，白名单同步做厚——普通 App 里的网页链接会经
         * resolveActivity 落到浏览器，不放行就会「点了没反应」，所以主流浏览器必须默认在列。
         * 电商/购物类（淘宝/京东等）刻意不放行，它们才是诱导跳转的主要目标；用户可自行增删。
         */
        val DEFAULT_JUMP_ALLOW: Set<String> = setOf(
            // —— 登录 / 支付 / 分享 ——
            "com.tencent.mm",              // 微信
            "com.tencent.mobileqq",        // QQ
            "com.eg.android.AlipayGphone", // 支付宝
            // —— 系统刚需（tel: / sms: / 设置）——
            "com.google.android.dialer",   // 拨号
            "com.android.dialer",
            "com.google.android.mms",      // 短信
            "com.android.mms",
            "com.android.settings",        // 系统设置
            // —— 浏览器：普通网页链接 resolveActivity 的落点，误拦影响面最大 ——
            "com.android.chrome",          // Chrome
            "com.android.browser",         // AOSP / 厂商通用浏览器
            "com.tencent.mtt",             // QQ 浏览器
            "com.UCMobile",                // UC 浏览器
            "com.quark.browser",           // 夸克浏览器
            "com.baidu.browser.apps",      // 百度浏览器
            "com.miui.browser",            // 小米浏览器
            "org.mozilla.firefox",         // Firefox
            // —— 地图：geo: / 导航链接 ——
            "com.autonavi.minimap",        // 高德地图
            "com.baidu.BaiduMap",          // 百度地图
            "com.tencent.map",             // 腾讯地图
            // —— 邮件：mailto: ——
            "com.android.email",
            "com.google.android.gm",       // Gmail
        )

        /** 常见 scheme 跳转 -> 目标包名，供 hook 侧快速判定，resolveActivity 作兜底 */
        val JUMP_SCHEME_PKGS: Map<String, String> = mapOf(
            "weixin" to "com.tencent.mm",
            "wechat" to "com.tencent.mm",
            "mqq" to "com.tencent.mobileqq",
            "tencent" to "com.tencent.mobileqq",
            "alipay" to "com.eg.android.AlipayGphone",
            "alipays" to "com.eg.android.AlipayGphone",
        )

        /** scheme（小写）命中已知刚需 App 时返回其包名，否则 null */
        fun targetPkgFromScheme(scheme: String?): String? =
            scheme?.lowercase()?.let { JUMP_SCHEME_PKGS[it] }

        /**
         * 判断一次跨 App 跳转是否应拦截（纯函数，供 JVM 单测）。
         * - 解析不到目标包名：保守放行（宁可漏拦，不可误伤导致白屏/功能失效）
         * - App 内部跳转（目标==发起方）：放行
         * - 目标在白名单（微信/QQ/支付宝等刚需）：放行
         * - 其余跨应用跳转：拦截
         */
        fun shouldBlockJump(targetPkg: String?, selfPkg: String, allowSet: Set<String>): Boolean {
            if (targetPkg.isNullOrBlank()) return false
            if (targetPkg == selfPkg) return false
            if (targetPkg in allowSet) return false
            return true
        }
        /**
         * 后台关联启动（链式启动）判定窗口：距最近一次用户交互超过这个时间，
         * 就认为这次跨应用启动是 App 自己发起的、而非用户点击触发。
         * 5 秒足够覆盖"点一下→跳转"的正常链路，又能抓住后台自动拉起。
         */
        const val CHAIN_IDLE_WINDOW_MS = 5_000L

        /**
         * 链式启动永不拦截的系统刚需：即使后台自动拉起也要放行。
         * 拨号/短信/设置关系到打电话、验证码、系统配置，误伤代价远高于漏拦。
         */
        val CHAIN_EXEMPT: Set<String> = setOf(
            "com.google.android.dialer", "com.android.dialer",
            "com.google.android.mms", "com.android.mms",
            "com.android.settings",
        )

        /**
         * 是否处于"后台自动启动"状态（纯函数，供 JVM 单测）。
         * lastInteraction<=0 表示从没观测到用户交互，按后台处理（保守）。
         */
        fun isBackgroundLaunch(
            now: Long, lastInteraction: Long, windowMs: Long = CHAIN_IDLE_WINDOW_MS
        ): Boolean = lastInteraction <= 0L || now - lastInteraction >= windowMs

        /**
         * 链式启动是否拦截（纯函数）：仅后台 + 跨应用 + 非豁免目标才拦。
         * 注意这里"不查白名单"——链式拦截的意义正是补上白名单放行的缺口：
         * 白名单里的微信/支付宝/浏览器被 App 在后台当跳板拉起，同样要拦。
         */
        fun shouldBlockChain(targetPkg: String?, selfPkg: String, background: Boolean): Boolean {
            if (!background) return false
            if (targetPkg.isNullOrBlank() || targetPkg == selfPkg) return false
            if (targetPkg in CHAIN_EXEMPT) return false
            return true
        }

        /** 跳商店的 market scheme 列表（合并后由统一跳转 hook 使用） */
        val MARKET_SCHEMES: List<String> = listOf(
            "market", "appmarket", "mimarket", "oaps", "vivomarket", "tmast", "taptap", "coolmarket"
        )

        /**
         * 跳商店判定：scheme 命中 market 家族即为商店跳转（纯函数，供 hook 与单测共用）。
         * 合并后的统一 hook 先用它分流商店跳转，再走跨应用白名单判定。
         */
        fun isMarketScheme(scheme: String?): Boolean {
            if (scheme.isNullOrBlank()) return false
            val lower = scheme.lowercase()
            return MARKET_SCHEMES.any { it == lower }
        }

        /**
         * hosts 订阅默认源：留空，让用户自行填写（如 AdAway 镜像 cdn.jsdelivr.net/gh/AdAway/adaway.github.io@master/hosts.txt）。
         * 不预设地址，避免误以为开箱即用——hosts 还需 root 实现支持（Magisk / KernelSU 均可，KSU 走 bind mount 免元模块）。
         */
        const val DEFAULT_HOSTS_URL = ""

        /**
         * 从 AdGuard/ABP 域名规则提取被拦域名（`||domain^`、`||domain^$options`、
         * `||domain` 三种写法）。非域名规则（@@ 白名单例外、通配符、正则、带端口/路径）
         * 返回 null——hosts 无法表达这些语义，宁可漏拦也不误伤。纯函数便于单测。
         */
        fun abpDomainOf(line: String): String? {
            val t = line.trim()
            if (t.startsWith("@@")) return null          // 白名单例外：放行，绝不能当拦截
            if (!t.startsWith("||")) return null
            val rest = t.substring(2)
            // 取 ^ 之前、再去掉 $ 之后的规则选项（如 $third-party）
            val host = rest.substringBefore('^').substringBefore('$').trim()
            if (host.isEmpty()) return null
            // 通配符/正则/端口/路径均无法用 hosts 表达，跳过
            if (host.any { it == '*' || it == '/' || it == ':' || it == '?' || it == '[' || it == ']' }) return null
            return host.lowercase()
        }

        /**
         * 清洗 hosts 订阅原文：支持两种格式——
         *  1. 标准 hosts（`0.0.0.0 域名` / `127.0.0.1 域名`，一行可多个域名）；
         *  2. AdGuard/ABP 域名规则（`||domain^`，anti-AD / oisd 等主流规则源格式）。
         * 去掉注释/空行/本机映射（localhost）/非法行，统一映射为 0.0.0.0 并去重。
         * [maxLines] 限制条数，避免超大订阅把 hosts 文件撑爆。
         */
        fun sanitizeHosts(raw: String, maxLines: Int = 60000): String {
            val seen = LinkedHashSet<String>()
            val out = StringBuilder("# 来自 hosts 订阅，已清洗去重\n")
            // 合法域名：按点分段，每段以字母数字开头结尾，中间可含字母数字和连字符
            fun validDomain(d: String): Boolean {
                if (d.isEmpty() || d.length > 253 || d.contains("..")) return false
                return d.split('.').all { part ->
                    part.isNotEmpty() && part.length <= 63 &&
                        part.first().isLetterOrDigit() && part.last().isLetterOrDigit() &&
                        part.all { it.isLetterOrDigit() || it == '-' }
                }
            }
            fun addDomain(d: String): Boolean {
                if (d == "localhost" || d == "localhost.localdomain" || d == "ip6-localhost") return false
                if (!validDomain(d)) return false
                return if (seen.add(d)) { out.append("0.0.0.0 ").append(d).append('\n'); true } else false
            }
            for (line in raw.lineSequence()) {
                if (seen.size >= maxLines) break
                val t = line.trim()
                // # 是 hosts 注释，! 是 AdGuard/ABP 注释
                if (t.isEmpty() || t.startsWith("#") || t.startsWith("!")) continue
                // 标准 hosts：以空白分隔，第一段 IP（0.0.0.0 / 127.0.0.1），后跟域名
                val parts = t.split(Regex("\\s+"))
                if (parts.size >= 2) {
                    val ip = parts[0]
                    if (ip == "0.0.0.0" || ip == "127.0.0.1" || ip == "::1") {
                        for (domain in parts.drop(1)) {
                            addDomain(domain.lowercase())
                            if (seen.size >= maxLines) break
                        }
                        continue
                    }
                }
                // AdGuard/ABP 域名规则：||domain^
                val d = abpDomainOf(t) ?: continue
                addDomain(d)
            }
            return out.toString().trimEnd()
        }

        /**
         * 手动 hosts 规则归一化：每行一个域名时自动补 `0.0.0.0` 前缀（与编辑弹窗文案一致）；
         * 已有 IP 前缀的行、注释、空行原样保留。用于 applyHosts 写入前，避免裸域名成为无效 hosts 行。
         */
        fun normalizeHostRules(raw: String): String = buildString {
            for (line in raw.lineSequence()) {
                val t = line.trim()
                when {
                    t.isEmpty() -> append('\n')
                    t.startsWith("#") -> append(t).append('\n')
                    // 已是标准 hosts 行（首段是 IP）或含空白的其它写法：原样保留
                    Regex("\\s").containsMatchIn(t) -> append(t).append('\n')
                    // 裸域名（无空白）：补 0.0.0.0
                    else -> append("0.0.0.0 ").append(t).append('\n')
                }
            }
        }

        /**
         * 当前版本会产生拦截日志的类型（与前端 Tab 一一对应）。
         * netad 已移除、hosts/install 由 App 侧写入，这里列的是拦截记录「按类型筛选」
         * 需要覆盖的 hook 类型。UI Tab 由此驱动，避免新增拦截类型后漏掉筛选入口。
         */
        val LOG_TYPES: List<Pair<String, String>> = listOf(
            "jump" to "跳商店", "install" to "安装",
            "shake" to "摇一摇", "jumpapp" to "禁止跳转",
            "chain" to "链式启动",
        )

        /**
         * hook 日志去重键：date + time + app + type + rule。
         * 必须带日期，否则昨天 12:00:00 与今天 12:00:00 的同规则事件会被误判为重复而漏记。
         */
        fun logDedupKey(date: String, time: String, app: String, type: String, rule: String): String =
            "$date|$time|$app|$type|$rule"

        /**
         * 把拦截记录格式化为可分享的纯文本（导出/远程排查用）。
         * 语言无关：纯函数，不依赖 Android Context；[logs] 为新→旧顺序。
         */
        fun formatLogsForShare(logs: List<BlockLog>): String = buildString {
            appendLine("AppGate 拦截记录导出")
            appendLine("导出时间：${todayKey()}")
            appendLine("共 ${logs.size} 条")
            appendLine()
            if (logs.isEmpty()) appendLine("（暂无拦截记录）")
            for (log in logs) {
                val typeName = LOG_TYPES.firstOrNull { it.first == log.type }?.second
                    ?: when (log.type) { "hosts" -> "hosts"; "status" -> "自检"; else -> log.type }
                val when_ = if (log.date.isNotBlank()) "${log.date} ${log.time}" else log.time
                appendLine("[$when_] [$typeName] ${log.app} — ${log.rule}")
            }
        }.trimEnd()

        /** 今天的日期键（本地时区 yyyy-MM-dd），用于「今日拦截」跨天归零 */
        fun todayKey(): String =
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())

        /**
         * 返回今天应显示的拦截数：若计数日期不是今天，视为 0（跨天归零）。
         * 纯函数便于单测；写回配置在 AppState 里做。
         */
        fun normalizedBlockCount(count: Int, date: String, today: String = todayKey()): Int =
            if (date == today) count.coerceAtLeast(0) else 0

        /**
         * 判断一份 JSON 是否像 AppGate 配置：至少命中 3 个特征字段。
         * 配置导入防误选——普通 JSON 不该被当成配置静默清空用户已有设置。
         * 纯函数便于单测。
         */
        fun isAppGateConfig(o: JSONObject): Boolean {
            val markers = arrayOf(
                "installBlock", "shakeBlock", "managedApps",
                "hostsEnabled", "whiteList", "blockCount",
            )
            return markers.count { o.has(it) } >= 3
        }

        /**
         * 动作心跳是否到期：首次（lastAt<=0）或距上次超过窗口才写，
         * 避免高频 hook 动作每次都跨进程写心跳文件。纯函数便于单测。
         */
        fun heartbeatDue(now: Long, lastAt: Long, windowMs: Long = 60_000L): Boolean =
            lastAt <= 0L || now - lastAt >= windowMs

        /**
         * 是否是需要抑制摇一摇的传感器类型：加速度 / 线性加速度 / 重力。
         * 只接管这三类，避免误伤陀螺仪、光线、距离等正常传感器功能。
         * 纯函数便于单测（Sensor 类型常量编译期内联，运行时无需 Sensor 实例）。
         */
        fun isShakeSensor(type: Int): Boolean =
            type == android.hardware.Sensor.TYPE_ACCELEROMETER ||
                type == android.hardware.Sensor.TYPE_LINEAR_ACCELERATION ||
                type == android.hardware.Sensor.TYPE_GRAVITY

        /**
         * 页面静止时的扫描退避间隔：连续 [idleRounds] 轮无变化无动作才拉长间隔，
         * 上限 2000ms（与配置钳制上限一致），一旦有变化立即恢复基础间隔。
         * 纯函数便于单测。
         */
        fun scanBackoffInterval(baseMs: Long, idleRounds: Int): Long =
            if (idleRounds >= 4) minOf(baseMs.coerceAtLeast(200L) * 4, 2_000L) else baseMs

        /** hook 日志是否需要裁剪：按字节粗估（每行约 512B），避免每条都 readLines。 */
        fun hookLogNeedsTrim(sizeBytes: Long, maxLines: Int): Boolean =
            sizeBytes > maxLines * 512L

        /** 默认 hosts 规则：常见广告/统计域名，# 开头为注释 */
        const val DEFAULT_HOSTS_RULES = """# 每行一个域名，映射到 0.0.0.0；# 开头为注释
0.0.0.0 ad.doubleclick.net
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 pagead2.googlesyndication.com
0.0.0.0 union.baidu.com
0.0.0.0 pos.baidu.com
0.0.0.0 ad.qq.com"""

        /**
         * 默认管控应用（包名 -> 名称）。首次安装（无配置）时预置，供用户直接开关。
         * 这些只是"推荐"，不是硬编码生效名单——真正的生效名单是 managedApps。
         */
        val DEFAULT_MANAGED_APPS: LinkedHashMap<String, String> = linkedMapOf(
            // —— 原有 8 个 ——
            "com.tencent.mm" to "微信",
            "com.ss.android.ugc.aweme" to "抖音",
            "com.quark.browser" to "夸克浏览器",
            "com.taobao.taobao" to "淘宝",
            "com.xunmeng.pinduoduo" to "拼多多",
            "com.smile.gifmaker" to "快手",
            "com.xingin.xhs" to "小红书",
            "com.eg.android.AlipayGphone" to "支付宝",
            // —— 极速版 / 轻量版（广告密集，重点管控）——
            "com.ss.android.ugc.aweme.lite" to "抖音极速版",
            "com.kuaishou.nebula" to "快手极速版",
            "com.ss.android.article.lite" to "今日头条极速版",
            "com.baidu.searchbox.lite" to "百度极速版",
            "com.ss.android.ugc.live" to "抖音火山版",
            "com.kwai.thanos" to "快手概念版",
            "com.qiyi.video.lite" to "爱奇艺极速版",
            // —— 常见高广告应用 ——
            "com.ss.android.article.news" to "今日头条",
            "com.ss.android.article.video" to "西瓜视频",
            "com.baidu.searchbox" to "百度",
            "com.dragon.read" to "番茄小说",
            "com.tencent.mobileqq" to "QQ",
            "com.sina.weibo" to "微博",
            "tv.danmaku.bili" to "哔哩哔哩",
            "com.zhihu.android" to "知乎",
            "com.jingdong.app.mall" to "京东",
        )

        /**
         * 判断某包是否应被"摇一摇/跳商店"管控，供 hook 进程调用。
         * 只有显式列入且开关为 true 的包才管控；空名单 = 不管控任何 App。
         * （老用户升级时的空名单会在 fromJson 里被预置推荐补齐，不会走到这里。）
         */
        fun isManaged(managedApps: Map<String, Boolean>, pkg: String): Boolean =
            managedApps[pkg] == true

        /**
         * 管控判定的唯一入口（hook 侧与 UI 侧共用，纯函数便于单测）。
         * - 系统应用（system / updated-system）一律不管，见 [isSystemAppFlags]；
         * - 默认全管模式：未列出 / 显式 true 都受管，只有显式 false（排除名单）才放过；
         * - 名单模式（老行为）：只有显式 true 才管。
         * 这样「默认全部用户应用受控」与「只管白名单」两种诉求用一个开关即可切换。
         */
        fun isManagedEffective(
            managedApps: Map<String, Boolean>, pkg: String, manageAllApps: Boolean,
            appFlags: Int = 0
        ): Boolean {
            if (isSystemAppFlags(appFlags)) return false
            return if (manageAllApps) managedApps[pkg] != false else managedApps[pkg] == true
        }

        /** ApplicationInfo.FLAG_SYSTEM 的位值（纯整数，避免单测依赖 Android SDK） */
        private const val FLAG_SYSTEM = 0x00000001
        /** ApplicationInfo.FLAG_UPDATED_SYSTEM_APP：系统应用被用户更新后仍属系统应用 */
        private const val FLAG_UPDATED_SYSTEM_APP = 0x00000080

        /**
         * 是否系统应用（纯函数，hook 侧与 UI 侧共用）。
         * 置位 FLAG_SYSTEM（预装/系统组件）或 FLAG_UPDATED_SYSTEM_APP（系统应用被更新）都算系统应用。
         * 默认全管只覆盖用户应用——hook 系统组件风险高、无收益，长辈机尤其要避开。
         */
        fun isSystemAppFlags(flags: Int): Boolean =
            (flags and (FLAG_SYSTEM or FLAG_UPDATED_SYSTEM_APP)) != 0

        /** 管控项展示名：优先用户存的名称，其次预置推荐名，最后包名兜底 */
        fun managedLabel(labels: Map<String, String>, pkg: String): String =
            labels[pkg]?.takeIf { it.isNotBlank() }
                ?: DEFAULT_MANAGED_APPS[pkg]
                ?: pkg

        fun fromJson(s: String): Config = fromJson(JSONObject(s))

        fun fromJson(o: JSONObject): Config {
            val c = Config()
            c.installBlock = o.optBoolean("installBlock", c.installBlock)
            c.autoRestore = o.optBoolean("autoRestore", c.autoRestore)
            c.cleanDownload = o.optBoolean("cleanDownload", c.cleanDownload)
            c.shakeBlock = o.optBoolean("shakeBlock", c.shakeBlock)
            c.jumpBlock = o.optBoolean("jumpBlock", c.jumpBlock)
            // 禁止跳转 App：v0.1.55 起默认开 + 白名单做厚。
            // v<9 的老配置此前一直持久化 false（含"从没碰过开关"的用户），若照读会永远停在关，
            // 达不到"默认开"预期——做一次性迁移把老配置也打开；v>=9 完全尊重用户选择。
            // 老用户如不需要，可在策略页关掉，关掉后写回 v=9 不再被迁移。
            c.jumpAppBlock = if (o.optInt("v", 1) < 9) true else o.optBoolean("jumpAppBlock", c.jumpAppBlock)
            // 后台关联启动拦截 / 拦截通知：v0.1.61 新增，缺字段时按默认开补齐；老配置照读用户已有选择不受影响
            c.chainBlock = o.optBoolean("chainBlock", c.chainBlock)
            c.notifyOnBlock = o.optBoolean("notifyOnBlock", c.notifyOnBlock)
            // 白名单：老配置缺字段时用默认刚需集合；显式空数组表示用户主动清空（尊重）
            if (o.has("jumpAllow")) {
                val arr = o.optJSONArray("jumpAllow")
                val set = mutableSetOf<String>()
                if (arr != null) for (i in 0 until arr.length()) {
                    val p = arr.optString(i)
                    if (p.isNotBlank()) set.add(p)
                }
                c.jumpAllowPackages = set
            }
            c.hostsEnabled = o.optBoolean("hostsEnabled", c.hostsEnabled)
            c.hostsRules = o.optString("hostsRules", c.hostsRules)
            c.hostsSubscribeUrl = o.optString("hostsSubscribeUrl", DEFAULT_HOSTS_URL).ifBlank { DEFAULT_HOSTS_URL }
            c.hostsSubscriptionRules = o.optString("hostsSubscriptionRules", "")
            c.themeStyle = o.optString("themeStyle", c.themeStyle)
            c.darkMode = o.optString("darkMode", c.darkMode)
            c.pageAnimation = o.optBoolean("pageAnimation", c.pageAnimation)
            c.swipePaging = o.optBoolean("swipePaging", c.swipePaging)
            c.floatingBottomBar = o.optBoolean("floatingBottomBar", c.floatingBottomBar)
            c.md3Wallpaper = o.optBoolean("md3Wallpaper", c.md3Wallpaper)
            c.hapticFeedback = o.optBoolean("hapticFeedback", c.hapticFeedback)
            o.optJSONArray("whiteList")?.let { arr ->
                c.whiteListPackages = (0 until arr.length()).map { arr.getString(it) }.toMutableSet()
            }
            o.optJSONArray("tileFreeze")?.let { arr ->
                c.tileFreezePackages = (0 until arr.length()).map { arr.getString(it) }.toMutableSet()
            }
            // 默认全管：v0.1.62 起新增。老配置(v<11)默认是名单模式(false)，但用户明确要"默认全管"，
            // 故做过桥迁移把老配置也切到全管；v>=11 完全尊重用户选择（可随时关回名单模式）。
            c.manageAllApps = if (o.optInt("v", 1) < 11) true else o.optBoolean("manageAllApps", c.manageAllApps)
            // 管控列表迁移：
            //  - 无该字段 / 老配置(v<2)且名单为空 -> 视为首次，预置推荐（全开），避免老用户升级后失效；
            //  - v<4 的老升级：把新增的推荐项以「关闭」补进名单，既不擅自替用户打开管控，
            //    又能让新推荐应用出现在列表里供选择；用户原有选择（含主动关闭的项）完全保留；
            //  - v>=4 的新配置 -> 完全尊重用户选择（含用户主动清空名单）。
            val cfgVersion = o.optInt("v", 1)
            if (o.has("managedApps")) {
                c.managedApps = mutableMapOf()
                val obj = o.optJSONObject("managedApps")
                obj?.keys()?.forEach { k -> c.managedApps[k] = obj.optBoolean(k) }
                if (cfgVersion < 2 && c.managedApps.isEmpty()) {
                    // 很老(v<2)的空配置 -> 视为首次，预置推荐全开
                    c.managedApps = DEFAULT_MANAGED_APPS.keys.map { it to true }.toMap().toMutableMap()
                } else if (cfgVersion in 2..3 && c.managedApps.isNotEmpty()) {
                    // v2/v3 且名单非空的老用户升级：新增推荐项以关闭补齐，
                    // 不覆盖已有任何选择；名单为空视为用户主动清空，予以尊重
                    DEFAULT_MANAGED_APPS.keys.forEach { pkg ->
                        if (!c.managedApps.containsKey(pkg)) c.managedApps[pkg] = false
                    }
                }
            } else {
                c.managedApps = DEFAULT_MANAGED_APPS.keys.map { it to true }.toMap().toMutableMap()
            }
            // 名称映射：读用户存储；预置项的名称始终补齐，老配置无名称也不显示成包名
            c.managedAppLabels = mutableMapOf()
            o.optJSONObject("managedAppLabels")?.let { obj ->
                obj.keys().forEach { k -> c.managedAppLabels[k] = obj.optString(k) }
            }
            DEFAULT_MANAGED_APPS.forEach { (pkg, name) ->
                if (!c.managedAppLabels.containsKey(pkg)) c.managedAppLabels[pkg] = name
            }
            // 长辈桌面磁贴：v0.2.0 新增（v12）。缺字段时按默认常用项补齐；
            // 显式存过的数组原样读取（去空白、去重），空列表视为未设置回落默认，避免桌面变空白。
            if (o.has("elderTiles")) {
                val arr = o.optJSONArray("elderTiles")
                val list = mutableListOf<String>()
                if (arr != null) for (i in 0 until arr.length()) {
                    val k = arr.optString(i).trim()
                    if (k.isNotEmpty() && k !in list) list.add(k)
                }
                c.elderTiles = if (list.isEmpty()) ElderGuard.DEFAULT_TILES.toMutableList() else list
            }
            o.optJSONObject("elderTileLabels")?.let { obj ->
                val map = mutableMapOf<String, String>()
                obj.keys().forEach { key ->
                    if (key.isNotBlank()) {
                        val label = ElderGuard.sanitizeTileLabel(obj.optString(key, ""))
                        if (label.isNotEmpty()) map[key] = label
                    }
                }
                c.elderTileLabels = map
            }
            o.optJSONObject("elderTileColors")?.let { obj ->
                val map = mutableMapOf<String, Int>()
                obj.keys().forEach { key ->
                    if (key.isNotBlank()) {
                        val idx = obj.optInt(key, -1)
                        if (idx in 0..7) map[key] = idx
                    }
                }
                c.elderTileColors = map
            }
            // 紧急信息卡：v0.4.0 新增。缺字段/损坏时回落全空卡，不影响其余字段
            c.elderInfoCard = ElderInfoCards.fromJson(o.optJSONObject("elderInfoCard"))
            // 老配置里的 activeScene 已废弃：忽略即可，不影响其余字段读取
            // 今日拦截：读计数及其归属日期，跨天归零（日期不匹配也顺手写回今天）
            val storedCount = o.optInt("blockCount", c.blockCount)
            val storedDate = o.optString("blockCountDate", "")
            val today = todayKey()
            c.blockCountDate = storedDate
            c.blockCount = normalizedBlockCount(storedCount, storedDate, today)
            if (c.blockCountDate != today) c.blockCountDate = today
            c.heartbeatAt = o.optLong("heartbeatAt", c.heartbeatAt)
            return c
        }
    }
}

/** 本机已安装应用（白名单选择用） */
data class InstalledApp(val packageName: String, val label: String)

/** 拦截日志条目 */
data class BlockLog(
    val time: String,   // HH:mm:ss，仅用于展示
    val app: String,
    val source: String,
    val type: String,   // install / shake / jump / jumpapp / chain / hosts / status
    val rule: String,
    val date: String = "", // yyyy-MM-dd，仅用于去重键（避免跨天同刻事件被误判重复）
)
