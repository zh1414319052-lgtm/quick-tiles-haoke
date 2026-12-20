# 快捷设置磁贴（QuickTiles）浩科优化版

> **非官方修改优化版说明**：本项目基于开源 Android 应用 **[QuickTiles](https://gitlab.com/flxholle/quick-tiles)**（原作者：Felix Hollederer / `@flxholle`，上游基线 `v1.8` / 提交 `c2c75bd`，许可证 **GPL-3.0-or-later**）修改优化，由浩科工具站社区维护，**并非原作者官方版本**。  
> **Unofficial Modified Build Notice**: This repository contains the corresponding GPL-3.0-or-later source code for the Haoke-optimized edition of **[QuickTiles](https://gitlab.com/flxholle/quick-tiles)** by Felix Hollederer (`@flxholle`), based on upstream `v1.8` (`c2c75bd`). It is **not** the official upstream release.

---

## 下载与源码 / Download & Source

- **安装包下载页面 / Installer Download Page**：[https://www.haoke.org/software/eb39dc102faaad1c](https://www.haoke.org/software/eb39dc102faaad1c)（本 GitHub 仓库仅提供对应开源源码，不附带 APK 安装包）
- **对应源码仓库 / Corresponding Source**：[https://github.com/zh1414319052-lgtm/quick-tiles-haoke](https://github.com/zh1414319052-lgtm/quick-tiles-haoke)（分支 `haoke-opt`，标签 `1.8-haoke.4`）
- **当前版本 / Current Version**：`1.8-haoke.4`（`versionCode = 22`，`applicationId = com.asdoi.quicktiles.haoke`，`minSdk 24` / `targetSdk 35`）
- **正式安装包校验 / Release APK Integrity**：
  - 文件名：`快捷设置磁贴_1.8-haoke.4_Android_正式版.apk`
  - 文件大小：`6,494,379` 字节（约 `6.19 MB`）
  - SHA-256：`401ecb7d3e1bb26ece41f0905ab05877519531695ea426f9c31c98e7facff05c`
  - 签名证书 SHA-256：`3781fdc52abda7399ca43f30c8a110d6b14c61f0a3b65aab123c4e1dfa586fc3`（RSA-4096，APK Signature Scheme v1/v2/v3）

---

## 核心优化与新增功能 / Key Enhancements

### 1. 风格 A（2.5D）全新界面与自适应图标
- 重新设计并还原 **2.5D 柔光微立体瓷片/键帽视觉体系**（浅色/深色双主题适配、两列磁贴键帽网格、固定顶栏与搜索槽、筛选胶囊、Shizuku 状态铭牌、工具中心弹窗、计数器弹窗及轻量按压反馈/横幅动画，遵循系统“减少动态效果”偏好）。
- 全新同风格 **2.5D 自适应应用图标**（`mdpi`–`xxxhdpi` + Android 13 单色图标层 `<monochrome>`）。
- 完整简体中文 / 英文双语（263 项可翻译字符串在 `values/`、`values-en/` 及全部 8 个 `values-zh*` 目录保持一致，严格按系统首选语言列表第一项切换）。
- `1.8-haoke.4` 真机细节打磨：微调两列 2.5D 磁贴内边距与 `13.5sp` 标题字号，消除 `392.7dp` 宽度下 `充电时保持亮屏` 省略号；未配置的自定义应用槽位 1–10 显示明确编号（`自定义应用 1` ~ `10` / `Custom App 1` ~ `10`）。

### 2. 68 个快捷设置磁贴与 10 项实用增强
- **长按磁贴直达设置 + “仅看已启用”筛选**：`SettingsActivity` 响应 `QS_TILE_PREFERENCES`，顶栏支持一键筛选已启用磁贴。
- **息屏/亮度自定义档位与独立声音模式磁贴**：多选预设档位；新增 `RingVibrateTileService`（响铃↔振动，免勿扰权限）与 `RingerModeCycleTileService`（三态循环）。
- **截屏自动收起控制中心与延时设置**：API 31+ 原生收起通知栏，API 28–30 经非导出瞬时透明页收起，支持 `0 / 250 / 400 / 700 / 1000 ms` 延时。
- **10 个自定义应用槽位与 12 款图标定制**：扩展至 `OpenAppOne~TenTileService`，支持应用搜索与 3×4 图标网格。
- **输入法切换磁贴**：`InputMethodPickerTileService` + 非导出透明页唤起系统输入法选择器。
- **权限状态汇总与 Shizuku 一键免 Root 授权**：集成 `dev.rikka.shizuku:api/provider:13.1.5`，保留 ADB 与异步超时保护的 Root 授权方式，授权后自动启用开关。
- **AMOLED 纯黑伪息屏遮罩**：`BlackScreenTileService`（可选 `SYSTEM_ALERT_WINDOW` 权限），支持双击或上滑退出。
- **3 组独立计数器**：支持自定义名称、步长与弹窗实时增减/归零。
- **颜色反转与息屏显示（AOD）磁贴**：`ColorInversionTileService` 与 `AlwaysOnDisplayTileService`（实际效果视厂商 ROM 支持而定）。
- **本地 JSON 配置备份与恢复（SAF）**：无需存储权限，类型化 schema v1、`1 MB` 上限、严格白名单与两阶段提交，恢复时不拉起 `su`。

> 保留边界：按安全与兼容性原则，**未纳入**静默切换 Wi-Fi/5G/NFC 等系统受限开关及自定义 Root Shell 脚本执行器。

### 3. 签名校验更新检查说明（隐私与网络披露）
- 本正式版接入 **Android v2 Ed25519 签名更新检查客户端**（`com.flxholle.quicktiles.updates`，为此新增 `android.permission.INTERNET` 权限）。
- 仅在用户主动点击“检查更新”或应用前台满足冷却周期时，向 `https://haoke.org/api/client-updates/v2/Android/...` 发起 HTTPS 只读检查，使用内置 Ed25519 公钥离线验签响应并校验证书指纹；仅打开经校验的 `https://haoke.org/software/...` 官方详情页，**不自动下载或静默安装 APK，不含任何广告、遥测或设备信息上报**。
- 在浩科工具站对应平台版本完成阶段 B 绑定前，更新接口将按预期返回 `CHANNEL_NOT_READY`（不会误报“已是最新”）。

---

## 构建说明 / Build Instructions

- 环境要求：JDK 21（Temurin 21）、Android SDK 35（`compileSdk 35`、`targetSdk 35`、`minSdk 24`）
- Debug / QA 构建：`./gradlew --no-daemon assembleDebug`
- 单元测试：`./gradlew --no-daemon testDebugUnitTest testReleaseUnitTest`
- Lint 检查：`./gradlew --no-daemon lintRelease`
- 未签名 Release 构建：`./gradlew --no-daemon assembleRelease`（随后使用自有 keystore 执行 `zipalign` 与 `apksigner sign`）

## 当前核验状态 / Verification Status

- `testDebugUnitTest`：**11/11 通过**
- `testReleaseUnitTest`：**11/11 通过**
- `lintRelease`：**0 错误**（104 项非阻塞警告）
- 正式签名与包体审计：v1/v2/v3 签名验证通过；APK 1,075 条目扫描 0 敏感文件/私钥/本地路径泄漏
- 视觉与真机核验：Xiaomi Redmi K30 Pro（Android 12 / API 31，`1080×2400`，`440 dpi`）已实测安装与 `21 → 22` 覆盖升级、浅深色界面、`充电时保持亮屏` 无省略号、`自定义应用 1–10` 编号、长标题、2.5D 桌面图标与实时 Ed25519 `CHANNEL_NOT_READY` 检查（0 崩溃、0 ANR）；Workbench v2 概念图审计 `combinedScore = 83.22`、`colorSimilarity = 88.69`。Shizuku 实际授权、悬浮窗遮罩、截屏自动收起、SAF 动态读写及 Android 13+ 系统添加弹窗仍待对应条件补测。

---

## 致谢与许可证 / Credits & License

- **上游项目**：[QuickTiles](https://gitlab.com/flxholle/quick-tiles) by Felix Hollederer (`@flxholle`) — [GNU GPL-3.0-or-later](./LICENSE)
- **主要第三方开源依赖**：
  - AndroidX / Material Components / Kotlin（Apache-2.0）
  - [Shizuku API & Provider](https://github.com/RikkaApps/Shizuku-API) `13.1.5`（Apache-2.0）
  - [AboutLibraries](https://github.com/mikepenz/AboutLibraries) `12.2.4`（Apache-2.0）
  - [SearchPreference](https://github.com/ByteHamster/SearchPreference) `2.7.3`（MIT）
- 上游源码中复用的社区开源实现：[Dev-Tiles](https://github.com/mustafa01ali/Dev-Tiles)（Apache-2.0）、[Dev-QuickSettings](https://github.com/adriangl/Dev-QuickSettings)（Apache-2.0）、[Adaptive Brightness Tile](https://github.com/rascarlo/AdaptiveBrightnessTile)（GPLv3）、[PowerButtonTile](https://github.com/rascarlo/PowerButtonTile)（GPLv3）、[Greyscale](https://github.com/fei-ke/Greyscale)（Apache-2.0）
- **免责声明 / No Warranty**：本软件按“现状（AS-IS）”提供，不附带任何明示或默示担保，详见根目录 `LICENSE` 文件。
