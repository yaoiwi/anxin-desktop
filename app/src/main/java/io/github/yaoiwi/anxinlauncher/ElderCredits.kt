package io.github.yaoiwi.anxinlauncher

/** 关于页「开源致谢」的一条：项目名、许可证、仓库地址与借鉴内容 */
data class ElderCredit(
    val name: String,
    val license: String,
    val url: String,
    val note: String,
)

/**
 * 开源致谢清单（纯数据，设置页「关于与开源致谢」直接渲染）。
 * 原则：只列本项目实际参考过设计、思路或社区方案的开源项目，并写明借鉴点与许可证；
 * 微信自动拨号部分的参考项目集中在前面，之前做桌面/提醒/来电接听时参考的项目列在后面。
 */
object ElderCredits {
    val projects: List<ElderCredit> = listOf(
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
        ElderCredit(
            name = "Miuix",
            license = "Apache-2.0",
            url = "https://github.com/compose-miuix-ui/miuix",
            note = "界面组件库：部分弹窗与控件样式基于 Miuix Compose 组件",
        ),
    )
}
