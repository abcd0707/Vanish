package com.spilol2.vanish.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Manages on-device model files and the registry of user-imported models. */
object ModelStore {

    private const val REGISTRY = "custom_models.json"
    private const val SIZE_THRESHOLD = 1_000_000L

    private fun modelsDir(context: Context): File =
        File(context.filesDir, "models").apply { mkdirs() }

    private fun registryFile(context: Context): File = File(context.filesDir, REGISTRY)

    /** 全部模型：内置 + 已导入的自定义 */
    fun allModels(context: Context): List<InpaintModelId> =
        InpaintModelId.BUILT_IN + customModels(context)

    /** 已导入的自定义模型列表 */
    fun customModels(context: Context): List<InpaintModelId> {
        val f = registryFile(context)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                InpaintModelId(
                    id = o.getString("id"),
                    display = o.getString("display"),
                    tagline = o.optString("tagline", "Custom model"),
                    sizeLabel = o.optString("sizeLabel", ""),
                    format = runCatching { ModelFormat.valueOf(o.getString("format")) }
                        .getOrDefault(ModelFormat.LAMA),
                    fileName = o.getString("fileName"),
                    custom = true,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveCustomModels(context: Context, models: List<InpaintModelId>) {
        val arr = JSONArray()
        models.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("display", m.display)
                put("tagline", m.tagline)
                put("sizeLabel", m.sizeLabel)
                put("format", m.format.name)
                put("fileName", m.fileName)
            })
        }
        registryFile(context).writeText(arr.toString())
    }

    /** 导入一个自定义模型：复制文件到私有目录并登记 */
    suspend fun import(
        context: Context,
        uri: Uri,
        displayName: String,
        format: ModelFormat,
        onProgress: (Float) -> Unit,
    ): Result<InpaintModelId> = withContext(Dispatchers.IO) {
        try {
            val id = "custom_${System.currentTimeMillis()}"
            val fileName = "$id.onnx"
            val target = File(modelsDir(context), fileName)
            val tmp = File(target.parentFile, fileName + ".part")
            context.contentResolver.openInputStream(uri).use { input ->
                if (input == null) error("无法读取所选文件")
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    val total = context.contentResolver.openFileDescriptor(uri, "r")?.statSize ?: -1L
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (tmp.length() < SIZE_THRESHOLD) {
                tmp.delete()
                error("模型文件过小（${tmp.length()} 字节），可能不是有效的 ONNX 模型")
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
            onProgress(1f)

            val model = InpaintModelId(
                id = id,
                display = displayName,
                tagline = when (format) {
                    ModelFormat.LAMA -> "Custom · LaMa input"
                    ModelFormat.MIGAN -> "Custom · MI-GAN input"
                },
                sizeLabel = "%d MB".format(target.length() / 1048576L),
                format = format,
                fileName = fileName,
                custom = true,
            )
            val list = customModels(context).toMutableList()
            list.add(model)
            saveCustomModels(context, list)
            Result.success(model)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 删除自定义模型（同时删除文件与登记） */
    fun delete(context: Context, model: InpaintModelId): Boolean {
        if (!model.custom) return false
        val list = customModels(context).toMutableList()
        if (list.removeAll { it.id == model.id }) {
            saveCustomModels(context, list)
            model.fileName?.let { File(modelsDir(context), it).delete() }
            return true
        }
        return false
    }

    /** 模型文件（内置资产返回 null；自定义/下载返回私有文件） */
    fun fileFor(context: Context, model: InpaintModelId): File? =
        model.fileName?.let { File(modelsDir(context), it) }

    /** 模型是否可用 */
    fun isReady(context: Context, model: InpaintModelId): Boolean {
        if (model.bundled) return true
        val f = fileFor(context, model) ?: return false
        return f.exists() && f.length() > SIZE_THRESHOLD
    }
}
