package io.github.yaoiwi.anxinlauncher

/** 关于页「开源致谢」的一条：项目名、许可证、仓库地址与用途 / 借鉴内容 */
data class ElderCredit(
    val name: String,
    val license: String,
    val url: String,
    val note: String,
)

/**
 * 开源致谢清单（纯数据，设置页「开源致谢」弹窗直接渲染）。
 * 分两组：
 * 1. libraries：本项目直接引入、随 APK 或构建/测试实际使用的开源库与工具；
 * 2. references：设计、思路或社区方案上参考过的开源项目。
 * 每条的 url 都是可以点开查看的项目主页 / 源码仓库，点一下用系统浏览器打开。
 */
object ElderCredits {
    /** v0.7.8：直接使用的开源库与构建 / 测试工具 */
    val libraries: List<ElderCredit> = listOf(
        ElderCredit(
            name = "Open-Meteo（天气数据）",
            license = "CC BY 4.0（非商业免费）",
            url = "https://open-meteo.com/",
            note = "桌面天气数据接口：按子女选定的城市中心经纬度查询实况与高低温，免 Key，不上传个人信息",
        ),
        ElderCredit(
            name = "Miuix",
            license = "Apache-2.0",
            url = "https://github.com/compose-miuix-ui/miuix",
            note = "界面组件库：卡片、弹窗、按钮与主题样式（top.yukonga.miuix.kmp，0.9.4）",
        ),
        ElderCredit(
            name = "Jetpack Compose / Compose Multiplatform",
            license = "Apache-2.0",
            url = "https://github.com/JetBrains/compose-multiplatform",
            note = "声明式界面运行时：runtime / foundation / ui / animation（1.12.0），桌面与设置页都基于它",
        ),
        ElderCredit(
            name = "AndroidX Activity Compose",
            license = "Apache-2.0",
            url = "https://github.com/androidx/androidx",
            note = "Activity 与 Compose 集成、系统相册 / 文件选择器结果回调；连同 Core、Lifecycle 等 AndroidX 基础库",
        ),
        ElderCredit(
            name = "Kotlin",
            license = "Apache-2.0",
            url = "https://github.com/JetBrains/kotlin",
            note = "开发语言、标准库与 Compose 编译器插件（2.4.20）",
        ),
        ElderCredit(
            name = "JSON-java（org.json）",
            license = "JSON License",
            url = "https://github.com/stleary/JSON-java",
            note = "配置、备份文件、家人 / 吃药 / 提醒数据的 JSON 读写（20240303）",
        ),
        ElderCredit(
            name = "JUnit 4",
            license = "EPL-1.0",
            url = "https://github.com/junit-team/junit4",
            note = "单元测试框架（仅测试使用，不打包进 APK）",
        ),
        ElderCredit(
            name = "Gradle",
            license = "Apache-2.0",
            url = "https://github.com/gradle/gradle",
            note = "构建工具（仅构建使用）",
        ),
        ElderCredit(
            name = "Android Gradle Plugin",
            license = "Apache-2.0",
            url = "https://android.googlesource.com/platform/tools/base/",
            note = "Android 构建与打包插件（仅构建使用）",
        ),
    )

    /** 设计、思路与社区方案上参考过的开源项目 */
    val references: List<ElderCredit> = listOf(
        ElderCredit(
            name = "奶奶的家 Grandma Home",
            license = "MIT",
            url = "https://github.com/Yangxbao/grandma-home",
            note = "微信自动拨号：搜索结果按分区选联系人、二级弹层排除旧菜单项、轮询看门狗与防拨错人思路",
        ),
        ElderCredit(
            name = "MoreTalk",
            license = "MIT",
            url = "https://github.com/su-Insight/moretalk",
            note = "微信自动拨号：步骤化驱动、无障碍点击无响应时改手势点击兜底、短间隔轮询",
        ),
        ElderCredit(
            name = "Assists",
            license = "GPL-3.0",
            url = "https://github.com/pppscn/Assists",
            note = "无障碍节点兼容方案：用系统随选朗读同名类注册服务，兼容微信 8.0.52+ 对第三方无障碍节点树的混淆",
        ),
        ElderCredit(
            name = "QuickWeChatCall",
            license = "MIT",
            url = "https://github.com/ydfq25/QuickWeChatCall2",
            note = "微信拨号参考：通讯录/标签的免搜索路线与「音视频通话」入口",
        ),
        ElderCredit(
            name = "ElderPhone 家人电话",
            license = "未声明许可证",
            url = "https://github.com/sheep0516/ElderPhone",
            note = "思路参考：借系统手机助手代发微信通话指令的备选路线",
        ),
        ElderCredit(
            name = "wechat_video_call",
            license = "MIT",
            url = "https://github.com/davidche1116/wechat_video_call",
            note = "参考：新版微信对无障碍节点的限制说明与校准思路",
        ),
        ElderCredit(
            name = "乐龄桌面 LeLing Launcher",
            license = "Apache-2.0",
            url = "https://github.com/Safphere/leling-launcher",
            note = "适老化设计：联系人大卡片、点时钟报时、夜灯、农历/生活页、家庭地址卡",
        ),
        ElderCredit(
            name = "银杏 OldLauncher（yinxing）",
            license = "GPL-3.0",
            url = "https://github.com/bjfwan/yinxing",
            note = "微信来电自动接听（只认家人名单）、老人桌面交互参考",
        ),
        ElderCredit(
            name = "BaldPhone",
            license = "Apache-2.0",
            url = "https://github.com/UriahShaulMandel/BaldPhone",
            note = "老人桌面：极简大图标、手电筒、吃药提醒、亲情联系人",
        ),
        ElderCredit(
            name = "Senioren Launcher",
            license = "GPL-3.0",
            url = "https://github.com/cma58/senioren-launcher",
            note = "参考：带照片的吃药提醒与适老化桌面设计",
        ),
    )

    /** 全部致谢项目（先列实际使用的库，再列参考项目） */
    val projects: List<ElderCredit> = libraries + references
}
