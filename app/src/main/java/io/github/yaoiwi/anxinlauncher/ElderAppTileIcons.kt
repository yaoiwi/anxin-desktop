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
            "com.tencent.mm", Kind.GLYPH, "@mark/wx", 0xFF107C10L, WHITE,
        ),
        listOf("com.eg.android.AlipayGphone") to Spec(
            "com.eg.android.AlipayGphone", Kind.CHAR, "支", 0xFF0074D2L, WHITE,
        ),
        listOf("com.ss.android.ugc.aweme") to Spec(
            "com.ss.android.ugc.aweme", Kind.GLYPH, "@mark/note", 0xFF242428L, WHITE,
        ),
        listOf("com.taobao.taobao") to Spec(
            "com.taobao.taobao", Kind.CHAR, "淘", 0xFFD83B01L, WHITE,
        ),
        listOf("com.autonavi.minimap") to Spec(
            "com.autonavi.minimap", Kind.GLYPH, "@mark/nav", 0xFF007E73L, WHITE,
        ),
        listOf("com.ss.android.article.news") to Spec(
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
        // v0.15.12：网易云音乐（品牌红 #C20C0C + 黑胶唱片唱针线条图标）
        listOf("com.netease.cloudmusic") to Spec(
            "com.netease.cloudmusic", Kind.GLYPH, "@mark/ncm", 0xFFC20C0CL, WHITE,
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
