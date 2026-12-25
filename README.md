# 安心桌面（长辈桌面）· 独立源码

从 AppGate / 安心守护主仓库拆出的 **launcher** 分支源码，独立包名 `io.github.appgate.launcher`，可与防护版「安心守护」同时安装、互不依赖。

> **一句话定位**：接管手机桌面，只给长辈看 6~12 个固定位置的大磁贴；无 root、无 Xposed、无网络依赖，纯本地运行。

## 功能

- **大磁贴桌面**：2 列布局，默认「电话 / 微信 / 短信 / 支付宝 / 拍照 / QQ」，位置固定、单击直达；字号大、白底黑字高对比、点击区域大。
- **内置动作磁贴**：打电话、发短信、拍照（不依赖系统 App 是否预装；设备不支持的动作自动过滤）。
- **子女设置页**：管理桌面磁贴（勾选已装应用 + 内置动作，最多 12 个，用「上移」排序）、设为默认桌面、PIN 保护。
- **PIN 保护**：开启后进「子女设置」需输入 4~8 位数字 PIN；SHA-256 加盐哈希单独存 `SharedPreferences`，不进 `config.json`；5 分钟内免重复输入，连错 5 次锁定 1 分钟（锁定期间不叠加顺延）。
- **永不锁死**：长辈桌面底部常驻「返回原桌面」蓝色大按钮，一键切回原桌面；PIN 只挡子女设置页，不挡返回原桌面和拨号。

## 权限与依赖

| 项 | 说明 |
|---|---|
| 权限 | 仅 `QUERY_ALL_PACKAGES`（列已装应用，用于磁贴筛选、图标与名称） |
| 运行依赖 | **无 root、无 LSPosed、无网络、无 Shizuku** |
| 界面 | Jetpack Compose + Miuix 0.9.4 |
| 最低系统 | Android 8.0（minSdk 26） |

防诱导跳转、安装管控、hosts 去广告等能力在配套的「安心守护」（AppGate 防护版）里，本 App 不包含。

## 构建

需要 JDK 17 + Android SDK（compileSdk 36）。在项目根目录创建 `local.properties`：

```properties
sdk.dir=/你的/Android/Sdk
```

```bash
./gradlew test              # 8 项纯逻辑单测（PIN / 锁定 / 磁贴过滤 / 配置迁移）
./gradlew assembleRelease   # 产物：app/build/outputs/apk/release/app-release.apk
```

Release 未配置签名时默认回落 debug 签名（用于功能验证）；正式分发请配置 `keystore.properties`（字段 `storeFile / storePassword / keyAlias / keyPassword`）或同名环境变量。

## 目录结构

```
app/src/main/java/io/github/appgate/appgate/
├── ElderHomeActivity.kt      桌面入口 Activity（HOME + DEFAULT）
├── ElderSettingsActivity.kt  子女设置入口（LAUNCHER 图标）
├── ElderGuard.kt             PIN 哈希、防暴破锁定、磁贴规范化等纯逻辑 + ElderPrefs 本地存储
├── Config.kt                 配置模型（JSON 序列化，含 elderTiles 磁贴顺序）
└── ui/
    ├── ElderHomeScreen.kt        大磁贴桌面界面
    ├── ElderSettingsScreen.kt    独立子女设置页
    ├── ElderDesktopDialogs.kt    PIN 设置、磁贴管理弹窗
    ├── PinGate.kt                PIN 数字键盘门禁
    ├── AppIcon.kt                应用图标加载与缓存
    └── Skin.kt                   界面主题辅助
app/src/test/java/.../ElderDesktopTest.kt   8 项单测
app/src/main/res/                         图标（绿底盾牌）、字符串、主题
LICENSE                                    GPL-3.0 全文
releases/                                  预构建 APK（debug 签名，功能验证用）
```

## 许可证

代码以 **GPL-3.0** 开源，见根目录 `LICENSE`。「安心桌面 / 安心守护 / AppGate」名称与图标不随代码许可免费授权，二次分发请改名。
