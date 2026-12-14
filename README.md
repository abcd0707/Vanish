# Vanish — 开源 AI 消除 App（本地构建版）

不再手搓，改用 GitHub 现成开源项目 **[SpyrosTheBoss/Vanish](https://github.com/SpyrosTheBoss/Vanish)**（GPL-3.0），本机源码构建。

## 交付物

- APK：[Vanish-消除.apk](/sdcard/Download/DSH-Go/Vanish-消除.apk)（198 MB，debug 签名，minSdk 29 / Android 10+，arm64）
- 源码：`<repo-root>/`
- 上游项目：https://github.com/SpyrosTheBoss/Vanish

## 为什么用它

相比手搓版：
- **点一下自动圈出物体**（MobileSAM 分割），另有套索/画笔手动选
- **MI-GAN 内置，约 2 秒出结果**；可切 LaMa（更高质量）
- 推理策略更优：只裁剪 mask 周围方形区域跑 512×512，再把 mask 内像素贴回原图，其余像素保持原样 —— 比整图分块更快、更省内存、边缘更干净
- 全本地运行，图片不上传

## 内置模型（已打进 APK）

| 模型 | 大小 | 用途 |
|---|---|---|
| migan_512.onnx | 26 MB | 默认消除，快 |
| sam_encoder.onnx | 28 MB | 点选分割（编码器） |
| sam_decoder.onnx | 16 MB | 点选分割（解码器） |

LaMa（Carve/LaMa-ONNX，199 MB）是按需下载选项，无需打进包。

## 安装与使用

文件管理器打开 APK 安装。选图 → 点要消除的物体（或套索/画笔）→ 自动修复 → 前后对比 → 保存到相册。

## 构建说明

本机工具链与上游配置有差异，已改造：
- AGP 9.2.1 → 9.5.3，Kotlin 2.2.10 → 2.4.21（本机已验证版本）
- 去掉 foojay-resolver 插件、简化 compileSdk 写法
- 加 local.properties 指向本机 SDK
- 提高 Gradle 堆到 3g、单 worker（D8 需要）
- 模型用已下载的三个 ONNX（sam_encoder 曾下载不完整，已补齐校验大小）

构建命令（已成功）：
```bash
cd <repo-root> && gradle9 assembleDebug --no-daemon
```

## 汉化（本机新增）

- 全量 UI 文案已汉化，新增 `ui/L10n.kt`（以英文原文为 key 的轻量翻译表）。
- 设置页新增「语言」单选：**跟随系统 / English / 简体中文**。
- 自动检测系统语言：首次安装按系统首选语言，中文环境默认中文，其他默认英文；手动选择后写入 SharedPreferences，之后以用户选择为准。
- 切换语言即时生效（Compose 状态订阅自动重组）。
- 汉化版 APK：[Vanish-消除-汉化.apk](/sdcard/Download/DSH-Go/Vanish-消除-汉化.apk)。

## 修复（第二轮）

- **设置页可滑动**：Column 加 `verticalScroll(rememberScrollState())`，下面的选项不再被挤掉。
- **LaMa 模型内置**：把 199MB 的 `lama_fp32.onnx` 打进 assets；`InpaintModels.kt` 中 LAMA 改为 bundled（`bundledAsset` 指向该文件，`downloadUrl = null`），`isReady` 直接返回 true、session 从 assets 读取，不再下载。
- Manifest 加 `android:largeHeap="true"`，为大模型的字节加载留足内存。
- 最终 APK 397MB，含 4 个模型（migan 26M + sam_encoder 28M + sam_decoder 16M + lama 199M）。

## 体积优化（第三轮）

- **LaMa 改 xz 压缩内置**：199MB fp32 模型压成 181MB 的 `lama_fp32.onnx.xz`（xz -9 压缩率最高；模型是浮点权重、熵高，zip/gzip/xz 都只能压到 181~182MB）。
- **首次使用解压**：`OnnxInpainter.session()` 检测到 `.xz` 资产时，用 `org.tukaani:xz:1.9`（纯 Java，116KB）解压到 `filesDir/models/`，之后从文件加载（mmap），反而比原来读 199MB 进内存更省内存。解压只做一次，有缓存。
- **ABI 过滤**：`abiFilters = arm64-v8a`，删掉 x86/x86_64/armeabi-v7a 的 ONNX Runtime so（省约 55MB）。
- 结果：**397MB → 326MB**（省 71MB）。剩余主要是模型本身（181+26+16+27=250MB）和 dex。
- 注意：首次切换到 LaMa 需解压 199MB，界面会提示"正在消除…（首次用大模型需解压，请稍候）"。

## R8 代码压缩（第四轮）

- release 构建开启 `optimization.enable = true` + `isMinifyEnabled = true` + `isShrinkResources = true`；release 用 debug 签名便于安装。
- `keepRules/rules.keep` 保留 `com.spilol2.vanish.**`、`ai.onnxruntime.**`、`org.tukaani.xz.**`、native 方法与注解属性。
- dex：63MB（多个 dex）→ **2MB（单个 dex）**，确认 mapping 中 132 个自有类与 MainActivity 均保留。
- 结果：**326MB → 268MB**（再省 58MB）。
- 构建命令改为 `gradle9 assembleRelease --no-daemon`，产物在 `app/build/outputs/apk/release/`。
- 风险提示：R8 对 Compose/反射裁剪较激进，虽已加 keep 规则并核对 mapping，仍建议真机完整走一遍（选图→点选→消除→保存→设置切语言/模型）。若闪退，先放宽 keep 规则再构建。

## 打包压缩优化（第五轮）

- 移除 `noCompress += "onnx"`：MI-GAN / SAM 模型在代码里是 `assets.open().readBytes()` 读进内存（非 mmap），允许 APK deflate 压缩；LaMa 的 `.xz` 已压到极限、deflate 无收益。
- 实测压缩：sam_encoder 26.7→20.5MB、migan 25.4→23.4MB、sam_decoder 15.7→14.5MB，合计省约 9MB。
- 结果：**268MB → 259MB**。
- so（libonnxruntime.so 16.8MB）仍 Stored：若压缩（extractNativeLibs）虽能再省 10.8MB，但安装后会在手机额外占 17MB 磁盘，属"APK 小/占用大"权衡，未启用。
- 提示：本次改动影响 MI-GAN/SAM 加载路径，真机需确认快速消除与点选分割正常。

## 自定义模型导入（第六轮）

- 模型从 enum 重构为 `ModelInfo`（data class，`InpaintModelId` 保留此名），内置模型为常量，自定义模型运行时创建。
- 设置页「修复模型」分组下新增 **导入模型** 按钮：选 `.onnx` 文件 → 弹窗选输入格式（LaMa 双输入 / MI-GAN 4通道）→ 复制到 `filesDir/models/` 并登记到 `custom_models.json`。
- 导入后的模型出现在列表里，可选中/使用；可**删除**（带确认弹窗），删除时同步释放推理会话、删文件与登记。
- `ModelFormat` 决定输入张量构造：LaMa 用 image+mask 双输入、输出 0..255；MI-GAN 用 4 通道、输出 ×127.5+127.5。
- 导入的模型可用 SharedPreferences 记忆选中状态（按 id 存取），重启后仍选中。
- 新增翻译：导入/删除/格式选择等文案（中英双语）。
- 提示：不确定自定义模型格式时选 LaMa（最常见）；若消除结果异常（全黑/错位），换另一种格式重新导入。

## 已知事项

- debug 签名，正式发布需换自己的 keystore
- 上游 release 有签名 APK，但本机镜像下载大文件不稳，故自行构建
- llvm-strip 报错是本机 ARM 无法跑 x86 strip 工具，so 原样打包，不影响运行
- 首次只装了 hdpi/mdpi 图标，其他密度用系统回退，不影响功能
