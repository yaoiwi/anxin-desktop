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
        // v0.15.13：网易云音乐最经典的官方标志（白色实心官方图形 + 最经典正红 #C20C0C）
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
