<h1 align="center"><img src="docs/logo-256.png" alt="安心桌面" width="96" /><br/>安心桌面 AnxinLauncher</h1>

<p align="center">大磁贴长辈桌面：看得清、点得准、打得通</p>
<p align="center">无 root、无 Xposed、默认不联网的纯本地开源 Android 桌面</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Compose-1.12-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose" />
  <img src="https://img.shields.io/badge/Miuix-0.9.4-FF6B00?style=flat-square" alt="Miuix" />
  <img src="https://img.shields.io/github/v/release/yaoiwi/anxin-launcher?style=flat-square&label=Release" alt="Release" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="License" />
</p>

---

## ✨ 功能与特色

**功能**

- **磁贴桌面**：Windows 开始屏幕 / 简约卡片 / 大字单列三套主题；顶部固定大时钟，点一下语音报时；磁贴大小可调，动态轮播未接来电、家人姓名、下次吃药，底部名称常驻
- **打电话**：内置通讯录、大按键拨号盘（按键语音报号）、一键直拨家人、双卡可选、挂断自动回桌面
- **微信**：「微信通话」磁贴一键直拨家人语音/视频（可选无障碍服务代点，兼容微信 8.0.52+）；微信扫一扫、收付款码磁贴（扫一扫、付款码用微信快捷方式启动参数直达；微信收款码用同一启动参数直达「收付款」页后自动点一次「二维码收款」；支付宝收款码/付款码走 scheme 参数直达；无障碍仅作监看与兜底）；微信来电只认家人名单自动接听
- **家人与求助**：家人来电语音播报姓名、陌生来电提醒「请小心」；紧急求助长按进入，可自动给家人发位置短信
- **提醒**：吃药/日程锁屏全屏大字提醒，没确认每 10 分钟再响；到点语音播报、夜间勿扰（22:00–07:00）
- **实用磁贴**：天气、手电筒、夜灯、微信/支付宝收款码、付款码、扫一扫、亮度、未接来电、紧急信息卡（住址/血型/病史）、报时与农历
- **子女设置**：首次 7 步向导、一键体检、设置搜索、PIN 防误改、配置一键备份/恢复（可选口令加密）

**特色**

- 纯本地运行：默认不联网、不上传，数据留在手机里；只有子女手动开启天气并选城市后才请求 Open-Meteo 公共天气接口
- 权限按需申请：用到哪项才问哪项；通知、通讯录、定位均可拒绝，不影响打电话、微信、家人等基础功能
- 会说话：语音播报贯穿通话、提醒、报时，长辈看不清也能用
- 防误触：关键操作二次确认，双开应用选一次记住，以后直达（MIUI / HyperOS 弹出的系统双开选择框，开启无障碍后会按记忆自动点选）；付款码磁贴只通过启动参数 / scheme 直达并提示确认金额，不自动点按支付界面；微信收款码必须看到收款码页专属文案才报成功，不会停在付款码页误报
- 轻量干净：APK 约 8 MiB，GPL-3.0 开源，无广告无推荐

---

## 📖 快速上手

1. 到 [Release](https://github.com/yaoiwi/anxin-launcher/releases/latest) 下载最新版 `anxin-launcher-x.y.z-debug-signed.apk` 安装（**覆盖安装即可，设置会保留**）。
2. 打开「安心桌面」（子女设置），按 7 步向导配齐：**权限 → 保活 → 默认桌面 → 家人 → 磁贴 → PIN**，可随时跳过。
3. 「桌面 → 设为默认桌面」；「管理家人」添加 2~6 位家人（走系统通讯录选择器，**免通讯录权限**）；「管理桌面磁贴」按习惯挑卡片（默认六项：**微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫**）。
4. 可选：设置吃药提醒、开启「微信通话助手」（无障碍服务，Android 13+ 侧载需先在应用详情里「允许受限设置」）、填写紧急信息卡；安卓 14+ 建议到系统「特殊应用权限 → 全屏通知」允许安心桌面（设置页「权限管理 / 保持运行」都有一键直达），否则提醒只显示通知栏横幅。

**主要权限**

| 权限 | 用途 |
| --- | --- |
| 拨打电话 / 电话状态 / 通话记录 | 直拨家人、双卡选卡、未接提醒与来电播报 |
| 通知（Android 13+）/ 全屏通知（Android 14+） | 吃药、日程锁屏全屏大字提醒；全屏通知被关闭时降级为通知栏横幅 |
| 通讯录（可选） | 仅「打电话」内置通讯录页按需申请；不授权也能用系统选人 |
| 短信 / 粗略位置 | 紧急求助自动发位置短信（可选） |
| 忽略电池优化 / 修改系统设置 / 通知使用权 | 保活、亮度磁贴、短信报平安找手机（均可选） |

不申请存储权限；通讯录权限只在「打电话」内置通讯录页按需申请，可拒绝；除手动开启可选天气外不联网。

> ⚠️ **微信自动拨号依赖无障碍代点微信界面**，微信没有公开接口，社区项目实测曾有账号收到风控警示。只在本机前台代点可见按钮、不修改微信、不联网，但请先少量试用；担心的话用普通「微信」磁贴由老人自己点。
>
> 手电筒、提醒、报时等不依赖无障碍。遇到问题可到「长辈辅助 → 运行日志」导出日志，或提交 [Issue](https://github.com/yaoiwi/anxin-launcher/issues)。

---

## 🔨 构建

需要 JDK 17+ 与 Android SDK 36：

```bash
./gradlew :app:test            # 331 项纯逻辑 JVM 单测（Debug / Release 各跑一遍）
./gradlew :app:lintDebug       # Lint：0 error / 0 warning
./gradlew :app:assembleRelease # 产物：app/build/outputs/apk/release/app-release.apk
```

仓库根目录提供 `ci.yml.example`（GitHub Actions 配置）。Release 未配置 `keystore.properties` 时回落 debug 签名，覆盖安装升级请保持同签名。

---

## 🙏 开源致谢

设置页「关于 → 开源致谢」可逐项查看全部项目。

**直接使用**：[Miuix](https://github.com/compose-miuix-ui/miuix)、[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)、[AndroidX](https://github.com/androidx/androidx)、[Kotlin](https://github.com/JetBrains/kotlin)、[JSON-java](https://github.com/stleary/JSON-java)、[JUnit 4](https://github.com/junit-team/junit4)、[Gradle](https://github.com/gradle/gradle)

**参考与借鉴**：[奶奶的家](https://github.com/Yangxbao/grandma-home)、[MoreTalk](https://github.com/su-Insight/moretalk)、[Assists](https://github.com/pppscn/Assists)、[QuickWeChatCall](https://github.com/ydfq25/QuickWeChatCall2)、[ElderPhone](https://github.com/sheep0516/ElderPhone)、[wechat_video_call](https://github.com/davidche1116/wechat_video_call)、[乐龄桌面](https://github.com/Safphere/leling-launcher)、[银杏 OldLauncher](https://github.com/bjfwan/yinxing)、[BaldPhone](https://github.com/UriahShaulMandel/BaldPhone)、[Senioren Launcher](https://github.com/cma58/senioren-launcher)

感谢以上项目作者与社区的无私分享。

---

## ⚠️ 名称授权

「安心桌面」名称与图标不随代码许可免费授权，二次分发请改名。

---

## 📄 许可证

本项目基于 [GPL-3.0](LICENSE) 开源，欢迎提交 Issue 与 Pull Request。

<p align="center">Made with ❤️ for the elders</p>

<p align="center">
  <a href="https://github.com/yaoiwi/anxin-launcher/stargazers">
    <img src="https://img.shields.io/github/stars/yaoiwi/anxin-launcher?style=social" alt="Stars" />
  </a>
</p>
