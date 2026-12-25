# 安心桌面（长辈桌面）· 独立源码 0.2.1

从 AppGate / 安心守护主仓库拆出的 **launcher** 分支源码，独立包名 `io.github.appgate.launcher`，可与防护版「安心守护」同时安装、互不依赖。

> **一句话定位**：接管手机桌面，只给长辈看 6~12 个固定位置的大磁贴；无 root、无 Xposed、无网络依赖，纯本地运行。

## 0.2.1 变更

- **时钟避开状态栏与挖孔**：两个 Activity 统一开启 edge-to-edge，并将状态栏 / 导航栏图标固定为深色；长辈桌面、子女设置页与 PIN 门都使用 `safeDrawingPadding` 避开状态栏、挖孔和手势条。桌面时钟区在安全区基础上再下移 4dp（顶部内边距 18dp），底部按钮也不会被导航条挡住。
- **首屏移除「返回原桌面」**：它占了底部近一半宽度、老人容易误触离开，而系统「默认应用 → 桌面」本身就能切换。出口迁到「子女设置 → 桌面 → 返回系统桌面」（受 PIN 保护）；首屏底部右侧改为常驻「家人」入口，和左侧「紧急求助」组成两个大按钮。

## 0.2.0 新增（在 0.1.0 基础上，参考其他开源适老桌面）

| 能力 | 参考对象 | 实现要点 |
|---|---|---|
| **家人页** | 乐龄桌面 / BaldPhone 的亲情联系人 | 桌面内置「家人」磁贴，点开是大头像卡片（照片或姓名首字），点整张卡片直接进拨号盘；最多 6 位。子女在「管理家人」里通过**系统通讯录选择器**逐个挑人（只读选中的那一条，不申请 `READ_CONTACTS`），也可手动输入。头像复制成本地 PNG，不长期依赖通讯录 URI 权限。 |
| **紧急求助** | BaldPhone / Senioren Launcher 的 SOS | 桌面左下角红色「紧急求助」**长按 2 秒**触发（松手取消，有进度填充），进入后是 `120 急救 / 110 报警 / 119 火警` 三个大按钮 + 家人快速拨号 +「我没事，返回桌面」。不会自动拨出，必须再点一次号码。 |
| **三档字号** | 工信部适老化规范 | 子女设置里可选「标准 / 大 / 特大」，只放大长辈桌面（时钟、磁贴、家人页、求助页），不改系统字体，也不影响子女设置页。特大档同步调小磁贴图标、放宽卡片高度，保证两列布局不挤。 |
| **PIN 哈希升级** | 安全加固 | 新 PIN 改为 PBKDF2-HMAC-SHA256（10 万轮）加盐存储；0.1.0 的单次 SHA-256 哈希仍可校验，验证通过时自动静默升级。连续输错 5 次仍锁定 1 分钟、锁定期间不叠加。 |
| **权限收敛** | Android 11+ 包可见性 | 移除 `QUERY_ALL_PACKAGES`，改用清单里的 `<queries>` 只声明需要的应用/动作。磁贴候选改为 `MAIN/LAUNCHER` 查询：只列真正能打开的应用（含系统相机、时钟、设置等），不再出现点了没反应的死磁贴。 |
| **可访问性** | — | 磁贴、SOS、家人按钮都带读屏可读的点击说明；SOS 入口支持读屏双击直接打开求助页（仍不自动拨号）。 |

## 保留的 0.1.0 能力

- **大磁贴桌面**：2 列布局，默认「打电话 / 微信 / 家人 / 发短信 / 支付宝 / 拍照」，位置固定、单击直达；白底黑字高对比、大点击区。
- **内置动作磁贴**：打电话、发短信、拍照、家人（设备不支持的前三项自动过滤；「家人」不依赖通讯录权限）。
- **子女设置页**：管理磁贴（最多 12 个，「上移」调序，不拖拽）、管理家人、字号、设为默认桌面、返回系统桌面、PIN 保护。
- **安全出口、不会锁死**：底部常驻「紧急求助」与「家人」；首屏不放退出按钮。需要切回系统桌面时，在「子女设置 → 桌面 → 返回系统桌面」操作，或从系统「默认应用 → 桌面」切换。PIN 只挡子女设置页，不挡家人页、求助页和拨号。

### 升级注意（0.2.0 → 0.2.1）

- 原首屏的「返回原桌面」已从长辈桌面移除，改到「子女设置 → 桌面 → 返回系统桌面」；首屏底部右侧变为「家人」。
- 顶部与底部增加系统安全区避让，在挖孔屏、手势导航机型上时钟与按钮不再被遮挡。

### 升级注意（0.1.0 → 0.2.0）

- **已有磁贴顺序不会被改动**：老配置继续按原顺序显示，不会自动插入「家人」。需要的话进「子女设置 → 管理桌面磁贴」添加「家人」，或点「恢复默认」。
- **老 PIN 无需重设**：首次验证通过时自动从旧 SHA-256 哈希升级为 PBKDF2，用户无感。
- **字号默认「标准」**，可在「子女设置 → 长辈界面」切换。

## 权限与依赖

| 项 | 说明 |
|---|---|
| 权限 | **业务代码不申请任何权限**，源码清单里没有 `uses-permission`；无网络、通讯录、通话、定位、存储权限。合并后的 APK 里只有 AndroidX 自动生成的包内签名级权限 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（供 `registerReceiver` 使用，不涉及用户数据，0.1.0 同样存在）。清单通过 `<queries>` 声明可见范围：有启动入口的应用、HOME 桌面、`DIAL tel:`、`SENDTO smsto:`、`STILL_IMAGE_CAMERA`。 |
| 拨号方式 | 家人页 / 求助页 / 求助号码一律用 `ACTION_DIAL` 打开系统拨号盘并预填号码，由老人按绿色拨号键拨出。**当前版本不做一键直拨**；若后续需要真正的「点一下直接呼出」，要新增 `CALL_PHONE` 运行时权限，建议做成默认关闭的可选开关。 |
| 通讯录 | 通过 `ACTION_PICK` 让用户选一位联系人，App 只读返回的那条数据；不遍历通讯录。 |
| 运行依赖 | **无 root、无 LSPosed、无网络、无 Shizuku** |
| 界面 | Jetpack Compose + Miuix 0.9.4 |
| 最低系统 | Android 8.0（minSdk 26） |

防诱导跳转、安装管控、hosts 去广告等能力在配套的「安心守护」（AppGate 防护版）里，本 App 不包含。

## 构建

需要 JDK 17+ 与 Android SDK（compileSdk 36）。在项目根目录创建 `local.properties`：

```properties
sdk.dir=/你的/Android/Sdk
```

```bash
./gradlew test              # 16 项纯逻辑单测（PIN / PBKDF2 / 锁定 / 磁贴 / 家人 / 配置迁移）
./gradlew assembleRelease   # 产物：app/build/outputs/apk/release/app-release.apk
```

Release 未配置签名时默认回落 debug 签名（用于功能验证）；正式分发请配置 `keystore.properties`（字段 `storeFile / storePassword / keyAlias / keyPassword`）或同名环境变量。

## 目录结构

```
app/src/main/java/io/github/appgate/appgate/
├── ElderHomeActivity.kt      桌面入口 Activity（HOME + DEFAULT），读取磁贴与字号
├── ElderSettingsActivity.kt  子女设置入口（LAUNCHER 图标）
├── ElderGuard.kt             PIN 哈希（PBKDF2 / 旧 SHA-256 兼容）、防暴破锁定、磁贴规范化 + ElderPrefs
├── ElderFamily.kt            家人联系人模型、电话规范化、去重清洗、本地存储、头像复制
├── ElderApps.kt              可启动应用查询（MAIN/LAUNCHER，替代全量包查询）
├── Config.kt                 配置模型（JSON 序列化，含 elderTiles 磁贴顺序）
└── ui/
    ├── ElderHomeScreen.kt        大磁贴桌面（时钟、磁贴、SOS 长按入口、浮层切换）
    ├── ElderFamilyScreens.kt     家人页、紧急求助页、头像组件、拨号
    ├── ElderFamilyDialog.kt      子女设置 → 管理家人（通讯录选择器 + 手动输入）
    ├── ElderSettingsScreen.kt    子女设置页（磁贴 / 家人 / 字号 / PIN）
    ├── ElderDesktopDialogs.kt    PIN 设置、磁贴管理弹窗
    ├── ElderStyle.kt             长辈界面配色、字号档位、尺寸换算
    ├── ElderWindow.kt            edge-to-edge 与系统栏图标样式
    ├── PinGate.kt                PIN 数字键盘门禁
    ├── AppIcon.kt                应用图标加载与缓存
    └── Skin.kt                   界面主题辅助
app/src/test/java/.../
├── ElderDesktopTest.kt       8 项：PIN / 锁定 / 磁贴 / 配置迁移
└── ElderFamilyTest.kt        8 项：电话规范化 / 清洗去重 / 序列化 / PBKDF2 向量 / 家人磁贴
app/src/main/res/                         图标（绿底盾牌）、字符串、主题
LICENSE                                    GPL-3.0 全文
releases/anxin-desktop-0.2.1-debug-signed.apk   预构建 APK（debug 签名，功能验证用）
```

> 版本管理：仓库以 0.1.0 原始源码为基线提交（`v0.1.0`），之后每次版本独立提交并打标签（`v0.2.0`、`v0.2.1`）。`local.properties`、构建缓存和 `*.apk` 按 `.gitignore` 不入库；`releases/` 下的 APK 可用 `./gradlew assembleRelease` 重新生成。

## 已知边界与下一步

- 当前版本只做「本地、离线、无危险权限」能覆盖的部分；微信一键视频、自动接听等**不做**（依赖无障碍，微信改版即失效）。
- 用药提醒、远程查看 / 远程配置尚未做：需要通知/闹钟/账号与联网，适合作为 0.3 的独立可选模块。
- 一键直拨（`CALL_PHONE`）未做：当前统一走系统拨号盘，少一次权限，多一次确认。
- 真机兼容性重点：不同厂商通讯录选择器返回的列可能不同，代码已做无头像 URI 的回落；若某机型选人失败，可用手动输入兜底。
- 小屏（约 360×640dp 的老机型）配「特大」字号时，6 个磁贴可能需要在磁贴区上下滑动；底部「紧急求助 / 家人」始终固定可见。
- 挖孔屏建议在真机上同时检查竖屏与横屏：竖屏的时钟位于状态栏下方，横屏时屏幕左右切口也会通过 `safeDrawingPadding` 避让。

## 参考的开源项目

- [乐龄桌面](https://github.com/Safphere/leling-launcher)（Apache-2.0）：亲情联系人、大卡片首页
- [BaldPhone](https://github.com/UriahShaulMandel/BaldPhone)（Apache-2.0）：SOS、大按钮、紧急联系人
- [Senioren Launcher](https://github.com/cma58/senioren-launcher)（GPL-3.0 声明）：极简入口、紧急呼叫
- [银杏老人桌面](https://github.com/bjfwan/yinxing)（GPL-3.0）：仅借鉴其「微信自动化必须做成可选插件」的教训，本版未引入无障碍
- 更完整的横向调研见同目录交付的《老人桌面_开源调研与产品方案.html》

## 许可证

代码以 **GPL-3.0** 开源，见根目录 `LICENSE`。「安心桌面 / 安心守护 / AppGate」名称与图标不随代码许可免费授权，二次分发请改名。
