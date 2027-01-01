# Disguiser

在 Android 设备上**现场生成、签名并安装**伪装应用的工具。

---

<div align="center"><a href="README_EN.md">English</a></div>

---

---

## AI 参与声明

本项目在开发过程中使用了大型语言模型辅助生成部分内容。

**核心声明**：约 99% 的代码/文档由 AI 直接输出或起草；人类开发者负责需求定义、架构决策、审阅、测试、验收与发布。

### 人类负责的工作
- 产品定义与架构决策
- 对 AI 生成内容的逐行审阅与修正
- 编译、测试与真机验证
- 最终验收与发布

### 已知局限
- 由 AI 生成的内容可能不具人类可读性，或不符合人类的项目编写、构建习惯（如没有解决方案等）
- AI 生成内容可能存在未覆盖的边界情况，使用前请以实际测试为准。
- 本项目不保证 AI 输出代码在安全性或合规性上天然达标，关键逻辑已由人工复核。

---

## 功能

- **首页**：显示当前伪装应用数量、签名状态、内置小游戏与工作流程。
- **管理**：列表卡片右侧为「安装」与更多菜单（启动、卸载应用、分享 APK、导出模板、删除记录）。卸载/安装优先走特权通道，顺序 Shizuku → Dhizuku → Root → 系统安装器。
- **添加/编辑**：
  - 应用名称、包名、版本名、版本号
  - 「从已安装应用获取」：选一个已安装应用，自动填入名称、包名、版本与图标（之后仍可逐项修改）
  - 顶部「导入模板」（仅添加模式）：读入导出的 `.disguiser.json`，一次填好名称、包名、版本、图标与启动行为，之后仍可修改
  - 图标：默认图标 / 自选图片；可关闭「在桌面显示图标」，此时安装后桌面无入口，只能通过 Activity 入口启动
  - 启动行为：
    - 无操作（空白界面保持前台）
    - 打开另一个 Activity（目标包名、Activity 类名、Intent Action、Data URI）
    - 启动小游戏（默认）：俄罗斯方块 / 2048 / 贪吃蛇 / 扫雷
  - 点击「生成并安装」后现场改写清单（含移除 launcher intent-filter）、替换图标、写入配置、zip 重建、APK v2 签名，再调起系统安装器。
  - 安装前检测同包名应用：仅当已安装应用的签名与当前签名密钥不一致时才要求卸载（特权通道静默卸载，否则系统卸载器），卸载完成后自动继续安装；签名一致则直接覆盖升级。
- **设置**：
  - 语言：跟随系统 / 简体中文 / English（即时切换）
  - 签名：在设备上随机生成 RSA 2048 自签名证书，或导入 PKCS#12 / JKS / BKS 密钥库；支持导出为 .p12、移除密钥。
  - 安装与卸载方式：Shizuku / Dhizuku / Root 三个开关（默认全开），显示各自状态并可直接授权；均不可用时回退系统安装器。
    - Shizuku：以 shell 身份运行 `pm install/uninstall`（APK 从 stdin 交给 `pm -S`）。
    - Dhizuku：通过 UserService 在设备所有者进程内用 `PackageInstaller` 会话安装/卸载（手写 Binder 接口 `IPrivService`，无 AIDL 代码生成），参考 OwnDroid 的 AppInstaller。
    - Root：`su -c pm ...`。

## 伪装应用运行时行为

- 启动器入口 `MainActivity` 读取内置 `assets/disguise_config.json`：
  - `game`：立即进入 `GameActivity`，全屏沉浸、常亮屏幕、连按两次返回才退出（避免误触离开）。
  - `activity`：把 Intent 转发到目标组件后结束；失败则退化为空白页。
  - `none`：纯黑空白页并保持屏幕常亮。
- 游戏全部画在单个 Canvas 上（含屏幕内按钮/滑动手势），不需要额外依赖，整个模板 APK 约 33 KB。

## 工程结构

```
app/        Disguiser 本身（framework UI；仅依赖 Shizuku API 与 Dhizuku API 用于特权安装/卸载）
  engine/   Axml（二进制清单编辑）、Arsc（资源表包名）、ZipBuilder、ApkSigner（v2）、CertFactory（X.509 自签名）、ApkAssembler
  store/    伪装应用列表、签名密钥库、中英文案表
  ui/       首页 / 管理 / 设置 / 编辑器 / 应用选择器 / 安装器 ContentProvider
  util/     图标渲染、打包流程、安装器调起
template/   被嵌入为 assets/disguise_template.apk 的模板应用（入口转发 + 4 款小游戏）
tools/      桌面端验证工具（用 apksigner / aapt2 / zipalign 验证手机端引擎产物）
```

## 构建

```
./gradlew :app:assembleRelease
```

依赖：JDK 21+（Dhizuku-API 2.9.0 以 Java 21 编译）、Android SDK（platform android-36、build-tools 36.0.0）、Gradle 8.10.2（wrapper 已附）、AGP 8.7.3。

## 许可

[MIT LISENSE](LICENSE)