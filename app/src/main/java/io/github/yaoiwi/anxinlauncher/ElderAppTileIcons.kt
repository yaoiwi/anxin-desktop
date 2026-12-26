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

    /**
     * v0.15.13：网易云音乐官方经典标志内部轮廓（不含外圆徽章边界），24×24 画布坐标。
     * 来源：Simple Icons 收录的 NetEase Cloud Music 官方矢量路径；绘制时填白色实心（NonZero 自动镂空圆孔）。
     */
    const val NCM_LOGO_PATH: String = "M13.046 9.388a3.919 3.919 0 0 0-.66.19c-.809.312-1.447.991-1.666 1.775a2.269 2.269 0 0 0-.074.81c.048.546.333 1.05.764 1.35a1.483 1.483 0 0 0 2.01-.286c.406-.531.355-1.183.24-1.636-.098-.387-.22-.816-.345-1.249a64.76 64.76 0 0 1-.269-.954zm-.82 10.07c-3.984 0-7.224-3.24-7.224-7.223 0-.98.226-3.02 1.884-4.822A7.188 7.188 0 0 1 9.502 5.6a.792.792 0 1 1 .587 1.472 5.619 5.619 0 0 0-2.795 2.462 5.538 5.538 0 0 0-.707 2.7 5.645 5.645 0 0 0 5.638 5.638c1.844 0 3.627-.953 4.542-2.428 1.042-1.68.772-3.931-.627-5.238a3.299 3.299 0 0 0-1.437-.777c.172.589.334 1.18.494 1.772.284 1.12.1 2.181-.519 2.989-.39.51-.956.888-1.592 1.064a3.038 3.038 0 0 1-2.58-.44 3.45 3.45 0 0 1-1.44-2.514c-.04-.467.002-.93.128-1.376.35-1.256 1.356-2.339 2.622-2.826a5.5 5.5 0 0 1 .823-.246l-.134-.505c-.37-1.371.25-2.579 1.547-3.007.329-.109.68-.145 1.025-.105.792.09 1.476.592 1.709 1.023.258.507-.096 1.153-.706 1.153a.788.788 0 0 1-.54-.213c-.088-.08-.163-.174-.259-.247a.825.825 0 0 0-.632-.166.807.807 0 0 0-.634.551c-.056.191-.031.406.02.595.07.256.159.597.217.82 1.11.098 2.162.54 2.97 1.296 1.974 1.844 2.35 4.886.892 7.233-1.197 1.93-3.509 3.177-5.889 3.177z"

    /**
     * v0.15.21：快手官方标志完整矢量（上半两个卷盘圆 + 下半机身与播放三角），24×24 画布坐标。
     * 来源：Simple Icons 收录的 Kuaishou 官方矢量路径；绘制时白色实心填充，磁贴底色用官方橙 #FF5000。
     */
    const val KS_LOGO_PATH: String = "M18.315 12.264c2.33 0 4.218 1.88 4.218 4.2V19.8c0 2.32-1.888 4.2-4.218 4.2h-6.202a4.218 4.218 0 0 1-4.023-2.938l-3.676 1.833a2.04 2.04 0 0 1-2.731-.903 2.015 2.015 0 0 1-.216-.907v-5.94a2.03 2.03 0 0 1 2.035-2.024 2.044 2.044 0 0 1 .919.218l3.673 1.85a4.218 4.218 0 0 1 4.02-2.925zm-.062 2.162h-6.078c-1.153 0-2.09.921-2.108 2.065v3.247c0 1.148.925 2.081 2.073 2.1h6.113c1.153 0 2.09-.922 2.109-2.065v-3.247a2.104 2.104 0 0 0-2.074-2.1zM4.18 15.72a.554.554 0 0 0-.555.542v3.734a.556.556 0 0 0 .798.496l.01-.004 3.463-1.756V17.51l-3.467-1.73a.557.557 0 0 0-.249-.06zM9.28 0a5.667 5.667 0 0 1 4.98 2.965 4.921 4.921 0 0 1 3.36-1.317c2.714 0 4.913 2.177 4.913 4.863 0 2.686-2.2 4.863-4.912 4.863a4.921 4.921 0 0 1-3.996-2.034 5.651 5.651 0 0 1-4.345 2.034c-3.131 0-5.67-2.546-5.67-5.687C3.61 2.546 6.149 0 9.28 0Zm8.34 3.926c-1.441 0-2.61 1.157-2.61 2.585s1.169 2.585 2.61 2.585c1.443 0 2.612-1.157 2.612-2.585s-1.169-2.585-2.611-2.585zM9.28 2.287a3.395 3.395 0 0 0-3.39 3.4c0 1.877 1.518 3.4 3.39 3.4a3.395 3.395 0 0 0 3.39-3.4c0-1.878-1.518-3.4-3.39-3.4z"

    private val GROUPS: List<Pair<List<String>, Spec>> = listOf(
        listOf("com.tencent.mm") to Spec(
            "com.tencent.mm", Kind.GLYPH, "@mark/wx", 0xFF107C10L, WHITE,
        ),
        listOf("com.eg.android.AlipayGphone") to Spec(
            "com.eg.android.AlipayGphone", Kind.CHAR, "支", 0xFF0074D2L, WHITE,
        ),
        listOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite") to Spec(
            "com.ss.android.ugc.aweme", Kind.GLYPH, "@mark/note", 0xFF242428L, WHITE,
        ),
        listOf("com.taobao.taobao") to Spec(
            "com.taobao.taobao", Kind.CHAR, "淘", 0xFFD83B01L, WHITE,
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
        // v0.15.13：网易云音乐最经典的官方标志（白色实心官方图形 + 最经典正红 #C20C0C）
        listOf("com.netease.cloudmusic") to Spec(
            "com.netease.cloudmusic", Kind.GLYPH, "@mark/ncm", 0xFFC20C0CL, WHITE,
        ),
        // v0.15.14：更多老人常用应用（社交 / 购物 / 地图出行 / 视频 / 音乐 / 新闻 / 银行金融 / 浏览器）
        listOf("com.tencent.mobileqq") to Spec(
            "com.tencent.mobileqq", Kind.CHAR, "Q", 0xFF12B7F5L, WHITE,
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
        // v0.15.21：快手换官方标志（白色实心官方图形 + 官方橙 #FF5000）；快手极速版共用
        listOf("com.smile.gifmaker", "com.kuaishou.nebula") to Spec(
            "com.smile.gifmaker", Kind.GLYPH, "@mark/ks", 0xFFFF5000L, WHITE,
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
            "com.xingin.xhs", Kind.CHAR, "红", 0xFFFF2442L, WHITE,
        ),
        listOf("tv.danmaku.bili") to Spec(
            "tv.danmaku.bili", Kind.CHAR, "B", 0xFF00A1D6L, WHITE,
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
            "com.zhihu.android", Kind.CHAR, "知", 0xFF0084FFL, WHITE,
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
