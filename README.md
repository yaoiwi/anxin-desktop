<h1 align="center"><img src="docs/logo-256.png" alt="安心桌面" width="96" /><br/>安心桌面 Anxin Desktop</h1>

<p align="center">大磁贴长辈桌面：看得清、点得准、打得通</p>
<p align="center">无 root、无 Xposed、无网络依赖，纯本地运行的开源 Android 桌面</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Compose-1.12-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose" />
  <img src="https://img.shields.io/badge/Miuix-0.9.4-FF6B00?style=flat-square" alt="Miuix" />
  <img src="https://img.shields.io/badge/Release-0.4.3-brightgreen?style=flat-square" alt="Release" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="License" />
</p>

---

## ✨ 功能简介

| **🎨 磁贴主题可切换** | **📞 电话找得到人** |
| --- | --- |
| **Windows 磁贴**：纯平色块、直角、大小混排、动态信息（家人数 / 姓名 / 头像 / 下次吃药）<br>**简约卡片**：白底圆角、一行一张，v0.4.1 经典样式<br>子女设置随时切换，主题随备份带走（v0.4.3） | 打电话、找联系人（免通讯录权限）<br>把常用联系人做成快捷卡一键拨<br>可选「一键直拨」，紧急求助页始终二次确认 |
| **💬 微信一键通话** | **📲 微信来电自动接听** |
| 「微信语音 / 微信视频」磁贴点开选家人<br>可绑定固定家人变成一键直达<br>由可选的无障碍服务代点按钮，不碰接听挂断 | 子女打微信语音/视频过来自动接听（v0.4.1）<br>**只认「管理家人」里的备注名/姓名**，陌生人绝不代接<br>默认关闭，绝不点挂断或拒绝 |
| **💊 吃药提醒** | **👨‍👩‍👧 家人与紧急求助** |
| 每天定时锁屏全屏大字提醒（v0.4.1）<br>点「已服用」留下确认记录，10 分钟可再提醒<br>可给每种药拍药盒照片：「照着这盒吃」 | 大头像家人页点一下就拨号<br>长按 2 秒进紧急求助页，防误触<br>零通讯录权限，家人由子女预置 |
| **🪪 紧急信息卡** | **🔦 手电筒与夜灯** |
| 大字住址、血型、病史、过敏、常用药<br>一键「导航回家」（geo: 免权限）<br>紧急求助页自动出现入口 | 手电筒免 CAMERA 权限，系统回调防状态错位<br>夜灯全屏暖光，晚上起夜不刺眼（v0.4.1） |
| **🕐 时钟与农历** | **🌓 深色模式与字号** |
| 点一下时钟语音报时（本地 TTS 不联网，v0.4.1）<br>农历 1900–2100 离线推算，含闰月与生肖 | 浅色 / 深色一键切换，弹窗联动<br>字号标准 / 大 / 特大三档 |
| **🪶 轻量 · 离线** | **💾 备份导入导出** |
| 约 7 MB、不联网、不上传<br>配置只保存在本机，导出为 JSON 随身带走 | 磁贴、信息卡、家人、药单、界面偏好一键备份<br>导入前统一清洗，**PIN 永不进备份、不被覆盖** |

---

## 📖 使用文档

1. 打开 [Release](https://github.com/yaoiwi/anxin-desktop/releases/latest)，下载 `anxin-desktop-0.4.3-debug-signed.apk` 安装（覆盖安装均可，配置保留）。
2. 打开「安心桌面」App（即子女设置），先做三件事：
   - 「桌面 → 设为默认桌面」，按 Home 键即进入长辈桌面；
   - 「管理家人」添加 2~6 位家人（走系统通讯录选择器挑选，**免通讯录权限**），给常微信联系的家人填好微信备注名；
   - 「管理桌面磁贴」按老人习惯挑卡片：打电话、微信、家人、支付宝、拍照是默认五张，手电筒 / 夜灯 / 信息卡 / 微信语音 / 微信视频等在顶部搜索框输入应用名直接挑（v0.4.3 搜索框已提到最上面）。
3. （可选）「吃药提醒 → 设置吃药提醒」录入药名与每天服药时间，可选药盒照片。到点会锁屏全屏弹出，老人点「已服用」即可。
4. （可选）「通话与微信 → 微信通话助手」跳系统无障碍设置开启（Android 13+ 侧载包需先在应用详情里「允许受限设置」），开启后点微信卡片即可自动找人拨出；再打开「微信来电自动接听」，子女来电老人不用摸手机。
5. （可选）「紧急信息卡」填好住址与病史；桌面加「信息卡」磁贴，紧急求助页也会出现入口。
6. 验证：回桌面点一下时钟会语音报时；长按任意卡片可编辑、删除、调顺序。

### 进阶用法

- **微信语音 / 视频**：磁贴是「选人再打」，把磁贴编辑成绑定某位家人后就是一键直达；微信没有公开直拨接口，自动化靠前台无障碍代点（打开微信 → 找备注名 → 点「+」→ 点通话），不后台自拨、不碰接听挂断、离开微信 3 秒或超时 30 秒自动取消。
- **微信来电自动接听**：仅当屏幕上同时出现「接听」按钮和「管理家人」里的微信备注名/姓名（精确匹配）才会代点一次「接听」；语音/视频来电均可接，非家人来电、呼叫中页面一律不动，也绝不点「挂断 / 拒绝 / 提醒我」。每次接听有 20 秒冷却。
- **一键直拨**：默认关闭（先填号到拨号盘、老人按绿色键确认）；开启后申请 `CALL_PHONE` 直接呼出。**紧急求助页不受此开关影响**，永远走拨号盘二次确认。
- **吃药提醒**：用系统级 `setAlarmClock` 精确触发（免特殊权限），重启后自动重排；错过的时间点不补报，只报下一个。当天已服用的药在提醒页显示「已服用 ✓」。
- **备份与恢复**：「备份与恢复」走系统文件选择器导出 / 导入单个 JSON（免存储权限）。v2 备份包含桌面卡片、信息卡、家人、**药单**、界面偏好与微信自动接听开关；PIN 与家人头像图片不在备份内。

> 手电筒状态由系统回调跟踪，从通知栏关灯也不会错位；无闪光灯设备上磁贴自动隐藏。
> 微信改版可能调整菜单文案，届时更新本项目即可；遇到问题请提交 [Issue](https://github.com/yaoiwi/anxin-desktop/issues)。

---

## 🔨 构建

需要 JDK 17+ 与 Android SDK 36：

```bash
./gradlew :app:test          # 46 项纯逻辑 JVM 单测（Debug / Release 各跑一遍）
./gradlew :app:assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`

Release 未配置 `keystore.properties` 或同名环境变量时回落 debug 签名用于功能验证，覆盖安装升级请保持同签名。在项目根目录创建 `local.properties` 填入 `sdk.dir`。

---

## ⚠️ 注意事项

| 限制 | 说明 |
| --- | --- |
| 微信界面可能改版 | 自动点击依赖微信界面文字与按钮描述，不同微信版本 / 定制 ROM 可能需要适配；装好后建议先拿一位家人试拨一次 |
| Android 13+ 无障碍受限设置 | 从 zip / 浏览器侧载的包开启「微信通话助手」前，需在系统「应用详情」右上角菜单里先点「允许受限设置」 |
| 自动接听默认关闭 | 需同时满足：微信通话助手已开启 + 设置里手动打开 + 来电人精确匹配家人备注名；任一不满足都不会代接 |
| 吃药提醒需要通知权限 | 添加第一种药时会运行时申请通知权限（API 33+）；拒绝后到点提醒可能不弹，可在系统设置里再开 |
| 语音报时是点按触发 | 整点自动报时受 Android 后台限制，当前版本为「点一下时钟报时」；农历推算覆盖 1900–2100 年 |
| 家人头像不随备份迁移 | 备份只含文件名，导入到新手机后头像回落姓名首字，可在「管理家人」里重选 |
| 名称授权 | 「安心桌面 / 安心守护 / AppGate」名称与图标不随代码许可免费授权，二次分发请改名 |

---

## ⭐ Star History

[![Star History Chart](https://api.star-history.com/svg?repos=yaoiwi/anxin-desktop&type=Date)](https://star-history.com/#yaoiwi/anxin-desktop&Date)

---

## 📄 许可证

本项目基于 [GPL-3.0](LICENSE) 开源，欢迎提交 Issue 与 Pull Request。

<p align="center">Made with ❤️ for the elders</p>

<p align="center">
  <a href="https://github.com/yaoiwi/anxin-desktop/stargazers">
    <img src="https://img.shields.io/github/stars/yaoiwi/anxin-desktop?style=social" alt="Stars" />
  </a>
</p>
