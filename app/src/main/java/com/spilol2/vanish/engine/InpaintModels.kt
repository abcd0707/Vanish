package com.spilol2.vanish.engine

/**
 * 描述一个可用的修复模型。内置模型是常量；用户导入的模型在运行时创建。
 *
 * [id] 唯一标识：内置用 "migan"/"lama"，自定义用 "custom_<时间戳>"。
 * [format] 决定输入张量的构造方式（LaMa 双输入 / MI-GAN 4通道）。
 * [assetName] 非空表示 APK 内置资产；[fileName] 非空表示 filesDir/models 下的文件。
 */
data class InpaintModelId(
    val id: String,
    val display: String,
    val tagline: String,
    val sizeLabel: String,
    val format: ModelFormat,
    val assetName: String? = null,
    val fileName: String? = null,
    /** 自定义模型可删除 */
    val custom: Boolean = false,
) {
    val bundled: Boolean get() = assetName != null

    companion object {
        val MIGAN = InpaintModelId(
            id = "migan",
            display = "MI-GAN",
            tagline = "Fast, lightweight",
            sizeLabel = "27 MB · bundled",
            format = ModelFormat.MIGAN,
            assetName = "migan_512.onnx",
        )
        val LAMA = InpaintModelId(
            id = "lama",
            display = "LaMa",
            tagline = "Best quality",
            sizeLabel = "208 MB · bundled (xz)",
            format = ModelFormat.LAMA,
            assetName = "lama_fp32.onnx.xz",
        )

        /** 内置模型列表（顺序即显示顺序） */
        val BUILT_IN = listOf(MIGAN, LAMA)
    }
}

/** 模型输入格式 */
enum class ModelFormat {
    /** image [1,3,512,512] 0..1 + mask [1,1,512,512] {0,1}，输出 0..255 */
    LAMA,
    /** 单输入 [1,4,512,512]，输出 [-1,1] 需 ×127.5+127.5 */
    MIGAN,
}
