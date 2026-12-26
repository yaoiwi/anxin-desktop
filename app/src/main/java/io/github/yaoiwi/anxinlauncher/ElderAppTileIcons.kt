package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.8：常见老人应用在 **Windows 磁贴主题** 下的统一「线条 / 单字徽标」磁贴映射。
 * 默认直接替换原应用图标与默认底色（用户手动长按改色仍优先）；其余两套主题不使用本表。
 * 纯 Kotlin 数据表，不依赖 Android 类，方便 JVM 单测。
 */
object ElderAppTileIcons {
    enum class Kind { GLYPH, CHAR }

    data class Spec(
        /** 该图标组代表的主包名 */
        val packageName: String,
        val kind: Kind,
        /** GLYPH：传给 StartTileGlyph 的图形标识（@mark/...）；CHAR：直接显示的单个大字 */
        val mark: String,
        val bgHex: Long,
        val contentHex: Long,
    )

    private const val WHITE = 0xFFFFFFFFL

    private val GROUPS: List<Pair<List<String>, Spec>> = listOf(
        listOf("com.tencent.mm") to Spec(
            "com.tencent.mm", Kind.GLYPH, "@logo/wechat", 0xFF07C160L, WHITE,
        ),
        listOf("com.eg.android.AlipayGphone") to Spec(
            "com.eg.android.AlipayGphone", Kind.GLYPH, "@logo/alipay", 0xFF1677FFL, WHITE,
        ),
        listOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite") to Spec(
            "com.ss.android.ugc.aweme", Kind.GLYPH, "@logo/douyin", 0xFF000000L, WHITE,
        ),
        listOf("com.taobao.taobao") to Spec(
            "com.taobao.taobao", Kind.GLYPH, "@logo/taobao", 0xFFE94F20L, WHITE,
        ),
        listOf("com.autonavi.minimap") to Spec(
            "com.autonavi.minimap", Kind.GLYPH, "@mark/nav", 0xFF007E73L, WHITE,
        ),
        listOf("com.ss.android.article.news", "com.ss.android.article.lite") to Spec(
            "com.ss.android.article.news", Kind.CHAR, "头", 0xFFC62828L, WHITE,
        ),
        listOf("com.sankuai.meituan") to Spec(
            "com.sankuai.meituan", Kind.CHAR, "团", 0xFFFFB900L, 0xFF3E2C00L,
        ),
        listOf("com.xunmeng.pinduoduo") to Spec(
            "com.xunmeng.pinduoduo", Kind.CHAR, "拼", 0xFFB4009EL, WHITE,
        ),
        listOf("com.ximalaya.ting.android") to Spec(
            "com.ximalaya.ting.android", Kind.GLYPH, "@mark/wave", 0xFF5C2D91L, WHITE,
        ),
        // v0.15.22：统一回「白色线条图形 + 品牌色底」风格（用户真机确认该样式最好）
        listOf("com.netease.cloudmusic") to Spec(
            "com.netease.cloudmusic", Kind.GLYPH, "@logo/ncm", 0xFFC20C0CL, WHITE,
        ),
        // v0.15.14：更多老人常用应用（社交 / 购物 / 地图出行 / 视频 / 音乐 / 新闻 / 银行金融 / 浏览器）
        listOf("com.tencent.mobileqq") to Spec(
            "com.tencent.mobileqq", Kind.GLYPH, "@logo/qq", 0xFF12B7F5L, WHITE,
        ),
        listOf("com.jingdong.app.mall") to Spec(
            "com.jingdong.app.mall", Kind.CHAR, "京", 0xFFE1251BL, WHITE,
        ),
        listOf("com.baidu.searchbox") to Spec(
            "com.baidu.searchbox", Kind.CHAR, "百", 0xFF2932E1L, WHITE,
        ),
        listOf("com.baidu.BaiduMap") to Spec(
            "com.baidu.BaiduMap", Kind.GLYPH, "@mark/pin", 0xFFEA382FL, WHITE,
        ),
        listOf("com.tencent.map") to Spec(
            "com.tencent.map", Kind.GLYPH, "@mark/pin", 0xFF3080F8L, WHITE,
        ),
        listOf("com.sdu.didi.psng") to Spec(
            "com.sdu.didi.psng", Kind.CHAR, "滴", 0xFFFC9153L, WHITE,
        ),
        // v0.15.22：快手回到通用播放键线条图形，底色保留官方橙 #FF5000；快手极速版共用
        listOf("com.smile.gifmaker", "com.kuaishou.nebula") to Spec(
            "com.smile.gifmaker", Kind.GLYPH, "@logo/kuaishou", 0xFFFF5000L, WHITE,
        ),
        listOf("com.qiyi.video") to Spec(
            "com.qiyi.video", Kind.GLYPH, "@mark/play", 0xFF00BE06L, WHITE,
        ),
        listOf("com.tencent.qqlive") to Spec(
            "com.tencent.qqlive", Kind.GLYPH, "@mark/play", 0xFFFF7A21L, WHITE,
        ),
        listOf("com.youku.phone") to Spec(
            "com.youku.phone", Kind.GLYPH, "@mark/play", 0xFF00B7EFL, WHITE,
        ),
        listOf("com.tencent.qqmusic") to Spec(
            "com.tencent.qqmusic", Kind.GLYPH, "@mark/note", 0xFF31C27CL, WHITE,
        ),
        listOf("com.kugou.android") to Spec(
            "com.kugou.android", Kind.CHAR, "酷", 0xFF2FA7DCL, WHITE,
        ),
        listOf("com.tencent.karaoke") to Spec(
            "com.tencent.karaoke", Kind.GLYPH, "@mark/mic", 0xFFFCC725L, 0xFF4A3200L,
        ),
        listOf("cn.xuexi.frontend.android") to Spec(
            "cn.xuexi.frontend.android", Kind.CHAR, "学", 0xFFE60012L, WHITE,
        ),
        listOf("com.cctv.news") to Spec(
            "com.cctv.news", Kind.CHAR, "视", 0xFFC40000L, WHITE,
        ),
        listOf("com.tencent.news") to Spec(
            "com.tencent.news", Kind.CHAR, "讯", 0xFF1B6EF3L, WHITE,
        ),
        listOf("com.icbc") to Spec(
            "com.icbc", Kind.CHAR, "工", 0xFFC7000BL, WHITE,
        ),
        listOf("com.chinamworld.main") to Spec(
            "com.chinamworld.main", Kind.CHAR, "建", 0xFF0066B3L, WHITE,
        ),
        listOf("com.android.bankabc") to Spec(
            "com.android.bankabc", Kind.CHAR, "农", 0xFF00925BL, WHITE,
        ),
        listOf("com.chinamworld.bocmbci") to Spec(
            "com.chinamworld.bocmbci", Kind.CHAR, "中", 0xFFA6001AL, WHITE,
        ),
        listOf("cmb.pb") to Spec(
            "cmb.pb", Kind.CHAR, "招", 0xFFCB0017L, WHITE,
        ),
        listOf("com.psbc") to Spec(
            "com.psbc", Kind.CHAR, "邮", 0xFF007A33L, WHITE,
        ),
        listOf("com.unionpay") to Spec(
            "com.unionpay", Kind.CHAR, "云", 0xFFE4002BL, WHITE,
        ),
        listOf("com.MobileTicket") to Spec(
            "com.MobileTicket", Kind.CHAR, "票", 0xFF3A66F0L, WHITE,
        ),
        listOf("ctrip.android.view") to Spec(
            "ctrip.android.view", Kind.GLYPH, "@mark/plane", 0xFF2577E3L, WHITE,
        ),
        listOf("me.ele") to Spec(
            "me.ele", Kind.CHAR, "e", 0xFF0085FFL, WHITE,
        ),
        listOf("com.jingyao.easybike") to Spec(
            "com.jingyao.easybike", Kind.CHAR, "哈", 0xFF00B5D9L, WHITE,
        ),
        listOf("com.huawei.health") to Spec(
            "com.huawei.health", Kind.GLYPH, "@mark/heart", 0xFF00BFA5L, WHITE,
        ),
        listOf("com.UCMobile") to Spec(
            "com.UCMobile", Kind.GLYPH, "@mark/globe", 0xFFFF6E00L, WHITE,
        ),
        listOf("com.tencent.mtt") to Spec(
            "com.tencent.mtt", Kind.GLYPH, "@mark/globe", 0xFF12B7F5L, WHITE,
        ),
        listOf(
            "com.moji.mjweather",
            "com.miui.weather2",
            "com.huawei.android.totemweather",
            "com.coloros.weather2",
            "com.coloros.weather",
            "com.vivo.weather",
        ) to Spec(
            "com.moji.mjweather", Kind.GLYPH, "@mark/weather", 0xFF0277BDL, WHITE,
        ),
        listOf(
            "com.android.gallery3d",
            "com.miui.gallery",
            "com.coloros.gallery3d",
            "com.vivo.gallery",
            "com.huawei.photos",
        ) to Spec(
            "com.android.gallery3d", Kind.GLYPH, "@mark/photo", 0xFF596870L, WHITE,
        ),
        // v0.15.17：更多常见应用（社交内容 / 办公购物 / 运营商 / 系统工具）
        listOf("com.sina.weibo") to Spec(
            "com.sina.weibo", Kind.CHAR, "微", 0xFFE6162DL, WHITE,
        ),
        listOf("com.xingin.xhs") to Spec(
            "com.xingin.xhs", Kind.GLYPH, "@logo/xhs", 0xFFFF2442L, WHITE,
        ),
        listOf("tv.danmaku.bili") to Spec(
            "tv.danmaku.bili", Kind.GLYPH, "@logo/bili", 0xFF00A1D6L, WHITE,
        ),
        listOf("com.alibaba.android.rimet") to Spec(
            "com.alibaba.android.rimet", Kind.CHAR, "钉", 0xFF1677FFL, WHITE,
        ),
        listOf("com.tencent.wework") to Spec(
            "com.tencent.wework", Kind.CHAR, "企", 0xFF1F7DEBL, WHITE,
        ),
        listOf("cn.wps.moffice_eng", "cn.wps.moffice", "com.kingsoft.moffice") to Spec(
            "cn.wps.moffice_eng", Kind.CHAR, "W", 0xFFC8102EL, WHITE,
        ),
        listOf("com.tmall.wireless") to Spec(
            "com.tmall.wireless", Kind.CHAR, "猫", 0xFFFF0036L, WHITE,
        ),
        listOf("com.taobao.idlefish") to Spec(
            "com.taobao.idlefish", Kind.CHAR, "闲", 0xFFFFE60FL, 0xFF5A4A00L,
        ),
        listOf("com.sankuai.meituan.takeoutnew") to Spec(
            "com.sankuai.meituan.takeoutnew", Kind.CHAR, "卖", 0xFFFFC300L, 0xFF6A4A00L,
        ),
        listOf("com.zhihu.android") to Spec(
            "com.zhihu.android", Kind.GLYPH, "@logo/zhihu", 0xFF0084FFL, WHITE,
        ),
        listOf("com.netease.newsreader.activity") to Spec(
            "com.netease.newsreader.activity", Kind.CHAR, "易", 0xFFC20C0CL, WHITE,
        ),
        listOf("com.hunantv.imgo.activity") to Spec(
            "com.hunantv.imgo.activity", Kind.CHAR, "芒", 0xFFEF7D00L, WHITE,
        ),
        listOf("com.greenpoint.android.mc10086.shell") to Spec(
            "com.greenpoint.android.mc10086.shell", Kind.CHAR, "移", 0xFF0085D0L, WHITE,
        ),
        listOf("com.sinovatech.unicom.ui") to Spec(
            "com.sinovatech.unicom.ui", Kind.CHAR, "联", 0xFFE60027L, WHITE,
        ),
        listOf("com.ct.client") to Spec(
            "com.ct.client", Kind.CHAR, "电", 0xFF0079C1L, WHITE,
        ),
        listOf(
            "com.huawei.appmarket",
            "com.xiaomi.market",
            "com.heytap.market",
            "com.bbk.appstore",
            "com.vivo.appstore",
            "com.tencent.android.qqdownloader",
            "com.baidu.appsearch",
        ) to Spec(
            "com.huawei.appmarket", Kind.GLYPH, "@mark/globe", 0xFF00A862L, WHITE,
        ),
        listOf(
            "com.android.calculator2",
            "com.miui.calculator",
            "com.huawei.calculator",
            "com.coloros.calculator",
            "com.vivo.calculator",
            "com.sec.android.app.popupcalculator",
        ) to Spec(
            "com.android.calculator2", Kind.CHAR, "算", 0xFF455A64L, WHITE,
        ),
        listOf(
            "com.android.deskclock",
            "com.huawei.deskclock",
            "com.coloros.alarm",
            "com.vivo.alarm",
            "com.sec.android.app.clockpackage",
        ) to Spec(
            "com.android.deskclock", Kind.GLYPH, "@mark/clock", 0xFF3949ABL, WHITE,
        ),
        listOf("com.android.settings") to Spec(
            "com.android.settings", Kind.CHAR, "设", 0xFF5E6D77L, WHITE,
        ),
    )

    private val BY_PACKAGE: Map<String, Spec> = buildMap {
        for ((pkgs, spec) in GROUPS) {
            for (p in pkgs) put(p, spec)
        }
    }

    val mappedPackageCount: Int get() = BY_PACKAGE.size

    /** 仅匹配普通应用包名；内置动作（@action/）、内部标记（@mark/）、个人专属键一律返回 null */
    fun specFor(key: String): Spec? {
        if (key.isBlank() || key.startsWith("@")) return null
        return BY_PACKAGE[key]
    }
}
