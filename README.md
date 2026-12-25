<div align="center">

<img src="docs/logo-256.png" alt="安心桌面 logo" width="128"/>

# 安心桌面 · Anxin Desktop

**给长辈用的大磁贴 Android 桌面** · 无 root · 无网络依赖 · 纯本地运行

[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/tag/yaoiwi/anxin-desktop?sort=semver)](../../releases)

</div>

> **一句话定位**：接管手机桌面，只给长辈看大磁贴；无 root、无 Xposed、无网络依赖，纯本地运行。

## 下载安装

- **Releases 页**：到 [Releases](../../releases) 下载对应版本的 APK（debug 签名，覆盖安装升级请保持同签名）。
- **本地构建**：`gradle assembleRelease`，产物在 `app/build/outputs/apk/release/`；当前源码包内的 `releases/` 目录也带一份与版本对应的 APK。

## 0.4.0 新增：紧急信息卡、手电筒、配置备份导入导出

### 1. 紧急信息卡（参考乐龄桌面「家庭地址卡」）
- **「信息卡」磁贴**（徽标「急」）：点开全屏大字展示姓名、家庭住址、血型、慢性病/病史、过敏、常用药、备注——给路人和急救人员看；只显示填了的字段。
- **一键导航回家**：住址旁大按钮用 `geo:` 调起任意地图 App，**零权限**；没有地图时提示请子女抄写。
- **紧急求助页联动**：求助页里自动出现「查看信息卡（住址 / 病史）」入口（填过内容才显示）。
- 内容在「子女设置 → 紧急信息卡」填写，全部选填，纯本地存储（config.json）。

### 2. 手电筒磁贴（参考乐龄桌面 / BaldPhone）
- **「手电筒」磁贴**（徽标「灯」）：点一下开、再点一下关；用 `CameraManager.setTorchMode`，**免 CAMERA 权限**。
- 状态用系统 TorchCallback 跟踪：从通知栏/其他 App 关灯后，本地状态不会错位；无闪光灯的设备上磁贴自动隐藏。

### 3. 备份与恢复（子女设置 → 备份与恢复）
- **导出备份**：把桌面卡片、信息卡、家人列表和界面偏好（字号/深色/一键直拨）存成一个 JSON 文件，走系统 SAF 选择器，**免存储权限**。
- **导入恢复**：选备份文件 → 确认覆盖 → 应用；导入前统一清洗（非法号码丢弃、同号去重、标签截断、磁贴封顶去重），坏文件直接拒绝。
- **安全边界**：PIN 及其哈希永远不进备份、不被导入覆盖；家人头像图片不在备份内，导入后回落姓名首字，可在「管理家人」重新选。

## 0.3.1 变更：发短信退出默认首页

- **默认磁贴改为 5 个**：打电话、微信、家人、支付宝、拍照。「发短信」不再是默认首页磁贴（老人高频需求是打电话和微信，短信入口易误触）。
- **仍可加回**：「发短信」保留在内置动作列表里，子女设置 →「管理桌面磁贴」→ 添加磁贴里随时可加。
- **老配置不受影响**：已经保存过磁贴配置的设备不会自动移除「发短信」；如需移除，长按首页卡片删除，或在磁贴管理里点「移除」。

## 0.3.0 新增：微信语音/视频、联系人拨打、首页卡片编辑/删除/排序

### 1. 微信联系人语音与视频
- **内置磁贴**：「微信语音」「微信视频」（徽标「语 / 视」）。点一下进入 2 列大头像选人页，点家人头像即开始呼叫；不让老人打字。
- **一键直达某位家人**：长按首页的微信语音/视频卡片（或磁贴管理里点「编辑」），在「微信通话对象」里绑定某位家人，磁贴名称自动变成「妈妈视频」这类；选「每次点开后选人」则恢复先选人。
- **微信备注名**：子女在「子女设置 → 管理家人」里给每位家人填「微信名」（对方在微信里显示给你的备注名/昵称），打微信电话时优先按它找人，不填则用姓名。填写提示可在管理家人弹窗里点每位家人右侧「微信名」随时修改。
- **实现方式与边界（重要）**：
  - 微信没有对外开放「给指定联系人发起语音/视频通话」的公开 Intent API。本功能通过**可选的无障碍服务** `WeChatCallAccessibilityService`（在系统里显示为「安心桌面 · 微信通话助手」）在点击卡片后自动完成：拉起微信 → 优先点可见会话（或进「通讯录 → 搜索」输入名字）→ 进聊天点「+」→ 点「视频通话 / 语音通话」（新版微信语音在「视频通话」二级弹层时会自动继续点选）。
  - **默认关闭**：无障碍服务必须用户去系统设置里手动打开。未开启时点微信卡片会弹出引导框，可「去开启」或「先只打开微信（手动找人）」降级使用。
  - **安全边界**：绝不在后台自己拨号；绝不点击「挂断 / 取消 / 接听」；一旦检测到通话页特征立即停止自动化；离开微信超过约 3 秒或超过 30 秒自动取消；不读取、不保存、不上传聊天内容。
  - **Android 13+ 侧载注意**：通过 APK 直接安装（非应用商店渠道）时，系统可能把无障碍开关标为「受限制的设置」。需要在系统「设置 → 应用 → 安心桌面」右上角菜单里先点「允许受限的设置」，再回无障碍设置开启。
  - **兼容性**：依赖微信界面文案（「通讯录」「搜索」「更多功能按钮」「视频通话 / 视频聊天 / 语音通话 / 语音聊天」等，集中在 `WeChatUiLogic` 维护）。微信大版本改版或定制 ROM 界面差异可能导致找不到按钮；此时服务会在超时后停手并提示手动点「+」，不会乱点其他按钮。
  - **自动接听不做**：任何版本都不做自动接听或绕过系统确认的操作。

### 2. 拨打联系人
- **「找联系人」磁贴**：调起系统通讯录选择器挑一位号码，选中后直接拨号（默认打开拨号盘并填好号码）。不申请 `READ_CONTACTS`，不遍历通讯录。
- **指定联系人拨号卡**：在「子女设置 → 管理桌面磁贴 → 从通讯录挑一位生成卡片」挑一位联系人，首页就会多出一张写着 TA 名字的专属卡片（如「闺女」），徽标「拨」，老人点一下直接拨给 TA。
- **一键直拨开关（默认关闭）**：「子女设置 → 通话与微信 → 一键直拨电话」。默认关闭时所有电话（家人页、联系人卡、找联系人）都走 `ACTION_DIAL` 预填号码，老人再按绿色拨号键；开启时才会请求运行时权限 `CALL_PHONE` 并用 `ACTION_CALL` 直接呼出，权限被拒或直拨失败自动回落拨号盘。
  - **紧急求助页例外**：SOS 页的 120 / 110 / 119 和家人快速拨号**始终**打开拨号盘确认，不受一键直拨开关影响，防止误触直接呼出紧急号码。
- **长按改号码**：专属联系人拨号卡在首页长按 →「改名称 / 号码」可直接改名字和电话。

### 3. 首页卡片编辑、删除与排序
- **首页长按任意卡片**：弹出编辑面板（显示「第几张 / 共几张」，从左到右、从上到下对应 2 列网格顺序）：
  - **修改名称**（最多 12 字，留空恢复默认名称）；专属联系人卡还能改电话号码。
  - **更换应用/功能**：搜索并换成已安装应用或其他内置动作，**原位替换不挪动位置**。
  - **前移一位 / 后移一位**：立即保存并生效，可连续点按调整。
  - **从首页删除**：二次确认后移除，可之后再加回来（至少保留 1 张卡，避免首页空白）。
  - **微信卡片**还可直接切换「每次点开选人」或绑定某位家人。
- **子女设置同步升级**：「管理桌面磁贴」也支持编辑（改名/换目标/绑定）、上移、下移、删除、添加微信语音/视频和找联系人、从通讯录生成指定联系人卡。所有标签覆盖存在 `config.json` 的 `elderTileLabels` 字段，老配置没有该字段时自动为空、行为不变。

## 0.2.2 深色模式

- **入口**：子女设置 → 长辈界面 → 界面颜色，选择「浅色 / 深色」，默认浅色；桌面、家人页、求助页、子女设置、PIN 页统一换肤。新加的微信选人页、微信引导弹窗、卡片编辑弹窗同样跟随 `ElderTheme`。

## 0.2.1 与 0.2.0 能力概览

- **挖孔避让与去退出键（0.2.1）**：edge-to-edge + `safeDrawingPadding` 避开状态栏/挖孔/手势条；首屏不放「返回原桌面」，出口在「子女设置 → 桌面 → 返回系统桌面」，底部常驻「紧急求助（长按 2 秒）」与「家人」。
- **家人页 / SOS / 三档字号 / PIN 加固（0.2.0）**：最多 6 位家人（头像本地 PNG）、长按 2 秒 SOS、标准/大/特大三档字号、PIN 使用 PBKDF2-HMAC-SHA256（10 万轮，旧 SHA-256 自动升级），连错 5 次锁 1 分钟。
- **包可见性（0.2.0）**：不使用 `QUERY_ALL_PACKAGES`，改用 `<queries>` 精确声明。

## 权限与依赖

| 项 | 说明 |
|---|---|
| 权限 | 源码清单包含 **`android.permission.CALL_PHONE`**（仅用于默认关闭的「一键直拨」开关，开启开关时才动态申请，普通用户不会被弹窗打扰）。**不申请** `READ_CONTACTS`、`INTERNET`、定位、录音、存储或 `SYSTEM_ALERT_WINDOW`。合并后的 APK 里另有 AndroidX 自动生成的包内签名级权限 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（0.1.0 起就存在）。声明了 `<uses-feature android:name="android.hardware.telephony" android:required="false" />`（非强制电话硬件，平板也能安装）。 |
| 无障碍服务 | `WeChatCallAccessibilityService` 声明 `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"`，配置在 `res/xml/elder_wechat_accessibility.xml`（仅监听 `com.tencent.mm` 窗口事件）。无障碍是用户在系统设置里授予的特殊访问权限，不是 `uses-permission`。 |
| 通讯录 | 统一通过 `ACTION_PICK`（`Phone.CONTENT_URI`）让系统弹出选人界面，App 只读返回 URI 的单行（`readPickedPhoneNumber` / `readPickedContact`），游标在 `finally` 中关闭。 |
| 包可见性 `<queries>` | MAIN/LAUNCHER、HOME、`DIAL tel:`、`CALL tel:`、`SENDTO smsto:`、`PICK` 电话数据、相机、包 `com.tencent.mm`。 |
| 运行依赖 | **无 root、无 LSPosed、无网络、无 Shizuku**；微信通话功能本身要求手机装有微信，并手动开启无障碍服务 |
| 界面 | Jetpack Compose + Miuix 0.9.4 |
| 最低系统 | Android 8.0（minSdk 26），targetSdk 36 |

## 构建与测试

需要 JDK 17+ 与 Android SDK（compileSdk 36）。在项目根目录创建 `local.properties`：

```properties
sdk.dir=/你的/Android/Sdk
```

```bash
./gradlew test              # 30 项纯逻辑单测（Debug / Release 两套变体各跑一遍）
./gradlew lintRelease       # 0 error
./gradlew assembleRelease   # 产物：app/build/outputs/apk/release/app-release.apk
```

Release 未配置 `keystore.properties`（字段 `storeFile / storePassword / keyAlias / keyPassword`）或同名环境变量时，回落 debug 签名用于功能验证（与 0.2.x 为同一 debug 证书，可直接覆盖安装升级）。

## 目录结构

```
app/src/main/java/io/github/appgate/appgate/
├── ElderHomeActivity.kt      桌面入口 Activity（HOME + DEFAULT），读取磁贴顺序、标签、字号、深浅色
├── ElderSettingsActivity.kt  子女设置入口（LAUNCHER 图标，PIN 门）
├── ElderGuard.kt             PIN / 防暴破、磁贴规范化、参数化 key、改名/前移后移/替换/删除纯函数 + ElderPrefs
├── ElderTileStore.kt         config.json 磁贴与自定义标签统一读写（临时文件原子替换）
├── ElderFamily.kt            家人模型（含 wechatName）、电话规范化、系统选择器单行读取、头像复制
├── ElderApps.kt              MAIN/LAUNCHER 应用查询
├── WeChatCall.kt             微信菜单文本选择纯逻辑 WeChatUiLogic + 安装/无障碍开启状态检查与拉起
├── WeChatCallAccessibilityService.kt  可选微信语音/视频自动点击服务（30s 超时、离 App 取消、不碰挂断）
├── Config.kt                 配置 JSON（含 elderTiles、elderTileLabels）
└── ui/
    ├── ElderHomeScreen.kt        大磁贴桌面（combinedClickable 长按编辑、微信选人页、无障碍引导弹窗）
    ├── ElderCardEditDialog.kt    单卡片编辑弹窗（首页长按与磁贴管理共用）+ 可用内置动作判定
    ├── ElderFamilyScreens.kt     家人页、紧急求助页、dialPhone（支持可选直拨与回落）
    ├── ElderFamilyDialog.kt      管理家人（含微信备注名设置）
    ├── ElderSettingsScreen.kt    子女设置（磁贴 / 家人 / 一键直拨 / 微信通话助手 / 字号 / 深色 / PIN）
    ├── ElderDesktopDialogs.kt    PIN 设置、磁贴管理弹窗（上移/下移/编辑/删除/生成联系人卡）
    ├── ElderStyle.kt             浅色 / 深色语义色板与字号档位
    ├── ElderWindow.kt            ElderTheme、edge-to-edge 与系统栏图标样式
    ├── PinGate.kt / AppIcon.kt / Skin.kt
app/src/main/res/xml/elder_wechat_accessibility.xml  无障碍服务声明配置
app/src/test/java/.../
├── ElderDesktopTest.kt              8 项：PIN / 锁定 / 磁贴 / 配置迁移
├── ElderFamilyTest.kt               9 项：电话规范化 / 清洗 / 序列化 / PBKDF2 / 家人磁贴 / 短信默认位
├── ElderThemeTest.kt                2 项：浅色 / 深色对比度
├── ElderContactAndCardsTest.kt      6 项：参数化卡片 key / 排序替换删除 / 改名 JSON / 微信备注名 / 微信菜单选择
└── ElderBackupTest.kt               5 项：信息卡清洗序列化 / 备份构建解析 / 坏文件拒绝 / 导入清洗 / 配置字段往返
releases/anxin-desktop-0.4.0-debug-signed.apk   预构建 APK（debug 签名，可直接覆盖 0.2.x）
```

> 版本管理：仓库基线为 `v0.1.0`，之后独立提交并打标签（`v0.2.0`、`v0.2.1`、`v0.2.2`、`v0.3.0`、`v0.3.1`、`v0.4.0`）。`local.properties`、构建缓存与 `*.apk` 按 `.gitignore` 不入库。

## 已知边界与真机验证重点

- **沙箱未做真机界面走查**：构建环境无 KVM，已通过 30 项 JVM 单测、Lint（0 error）与 APK 清单/签名校验，但未在真机微信界面上跑通端到端自动点击。首次真机请重点验证：
  1. 你当前安装的微信版本里，聊天页「+」按钮的 `contentDescription` 是否为「更多功能按钮」，菜单文案是否为「视频通话 / 语音通话」（不同版本可在 `WeChatUiLogic` 与 `findAttachButton` 补充文案）；
  2. 在通讯录列表里按微信备注名搜索能否一次命中（微信搜索结果的节点文本有时拆成多个高亮片段，若拆分导致精确匹配不到，可在 `findContactRow` 放宽为包含匹配）；
  3. 开启「一键直拨」后权限授予与回落，以及家庭页头像显示。
- 首页长按卡片编辑未额外加 PIN（方便子女调试；若担心老人乱按长按，可在子女设置开启 PIN 防止进设置页，并可在后续版本把首页编辑也纳入 PIN 门）。
- 其他历史边界：深色模式为手动两档（不跟随系统）；微信联系人上限依赖家人列表最多 6 位（「找联系人」磁贴不受此限）。

## 参考的开源项目

- [乐龄桌面](https://github.com/Safphere/leling-launcher)（Apache-2.0）：亲情联系人、大卡片首页
- [BaldPhone](https://github.com/UriahShaulMandel/BaldPhone)（Apache-2.0）：SOS、大按钮、紧急联系人
- [Senioren Launcher](https://github.com/cma58/senioren-launcher)（GPL-3.0 声明）：极简入口、紧急呼叫
- [银杏老人桌面](https://github.com/bjfwan/yinxing)（GPL-3.0）：微信无障碍拨打的思路参考；本版坚持「可选模块、默认关闭、不后台自拨、不碰接听挂断」，未照搬其自动化策略

## 许可证

代码以 **GPL-3.0** 开源，见根目录 `LICENSE`。「安心桌面 / 安心守护 / AppGate」名称与图标不随代码许可免费授权，二次分发请改名。
