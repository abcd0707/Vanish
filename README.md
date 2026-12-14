# Vanish（中文增强版）

基于 [SpyrosTheBoss/Vanish](https://github.com/SpyrosTheBoss/Vanish)（GPL-3.0）的安卓本地 AI 消除应用。本分支在保留上游全部能力的基础上，增加了**简体中文界面、内置的 LaMa 大模型、更小的安装包，以及自定义模型导入**。

原版 Vanish 能把照片里点选的物体或水印交给 AI 重建背景，全程在手机本地运行，不上传图片。

## 功能

- **点选消除**：点一下物体，MobileSAM 自动圈出轮廓；也支持套索和画笔手动涂抹。
- **本地推理**：ONNX Runtime Mobile，MI-GAN 秒级出结果；内置 LaMa 提供更高画质。
- **前后对比**：拖拽分割线对比原图与结果，保存或分享到相册。
- **中英双语**：设置中可切换「跟随系统 / English / 简体中文」，切换即时生效。
- **自定义模型**：导入自己的 `.onnx` 修复模型，在设置中选用或删除。

## 与上游的差异

| 项目 | 上游 | 本分支 |
|---|---|---|
| 界面语言 | 英文 | 中英双语，自动检测系统语言 |
| LaMa 模型 | 按需下载 208 MB | 内置（xz 压缩，首次使用时解压） |
| 自定义模型 | 不支持 | 支持导入 / 选用 / 删除 |
| 设置页 | 固定高度 | 可滚动 |
| ABI | 4 种 | 仅 arm64-v8a |
| 代码压缩 | 关闭 | R8 + 资源缩减 |
| 安装包 | 约 189 MB（release） | 约 259 MB（含全部模型；不含模型约几 MB） |

## 构建

需要 JDK 17+、Android SDK（compileSdk 36）。

```bash
git clone -b feature/zh-localization-and-custom-models https://github.com/abcd0707/Vanish.git
cd Vanish
# 在 local.properties 中写入 sdk.dir=<你的 Android SDK 路径>
./gradlew assembleRelease --no-daemon
```

产物：`app/build/outputs/apk/release/app-release.apk`。

本分支已验证的配置：AGP 9.5.3、Kotlin 2.4.21、Compose BOM 2026.02.01、ONNX Runtime 1.20.0。`gradle.properties` 将 Gradle 堆设为 3g，以便 R8/D8 处理较大的依赖。

> 模型文件不在此 Git 仓库中（体积过大）。构建前请自行把下列模型放入 `app/src/main/assets/`：
> `migan_512.onnx`、`sam_encoder.onnx`、`sam_decoder.onnx`（来自上游项目 / IOPaint），以及 `lama_fp32.onnx.xz`（来自 [Carve/LaMa-ONNX](https://huggingface.co/Carve/LaMa-ONNX) 的 fp32 模型经 `xz -9` 压缩）。

## 模型说明

应用内置三种模型：MI-GAN（默认，快）、LaMa（高质量）、MobileSAM（点选分割，含编码器与解码器）。LaMa 以压缩包形式打进 APK，首次使用时解压到应用私有目录，之后从文件加载。

自定义模型导入时请选择输入格式：

- **LaMa**：双输入 `image [1,3,512,512]`（0..1）与 `mask [1,1,512,512]`（0/1），输出 0..255。大多数同类模型采用这种格式。
- **MI-GAN**：单输入 `[1,4,512,512]`，输出 [-1,1]（×127.5+127.5）。

若导入后消除结果异常（全黑、错位等），通常是格式选错，删除后换另一种格式重新导入。

## 体积优化说明

- LaMa 使用 xz -9 压缩；浮点模型熵较高，压缩收益有限（199 MB → 181 MB）。
- MI-GAN / SAM 模型由代码读入内存而非 mmap，因此允许 APK deflate 压缩，安装包约减少 9 MB。
- 只保留 arm64-v8a 原生库；R8 把 dex 从约 63 MB 缩到约 2 MB。
- 进一步压缩 `libonnxruntime.so` 虽可缩小安装包，但会在安装后额外占用手机存储，未启用。

## 注意事项

- 本分支的 release 构建使用 debug 签名，便于直接安装验证；正式发布请换成自己的 keystore。
- 首次切换到 LaMa 需要解压模型，耗时数秒到数十秒，界面会有提示。

## 许可

沿用上游 [GPL-3.0](LICENSE)。模型版权归各自作者所有：MI-GAN / LaMa 来自 [IOPaint](https://github.com/Sanster/IOPaint)，MobileSAM 来自 [MobileSAM](https://github.com/ChaoningZhang/MobileSAM)，LaMa ONNX 来自 [Carve/LaMa-ONNX](https://huggingface.co/Carve/LaMa-ONNX)。
