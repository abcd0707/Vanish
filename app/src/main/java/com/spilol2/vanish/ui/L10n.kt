package com.spilol2.vanish.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.LocaleList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** 语言选择：跟随系统 / 英文 / 中文 */
enum class AppLanguage(val prefValue: String) {
    SYSTEM("system"), ENGLISH("en"), CHINESE("zh");

    companion object {
        fun fromPref(v: String?): AppLanguage =
            entries.find { it.prefValue == v } ?: SYSTEM
    }
}

/**
 * 轻量本地化：以英文原文作为 key，按当前语言查中文表。
 * 当前语言存于 Compose 可变状态，切换后所有读过 t() 的 Composable 自动重组。
 */
object L10n {
    private const val PREFS = "vanish_l10n"
    private const val KEY_LANG = "language"

    private var prefs: SharedPreferences? = null
    private var _language by mutableStateOf(AppLanguage.SYSTEM)
    val language: AppLanguage get() = _language

    /** 实际生效语言：SYSTEM 时按系统首语言，中文环境返回中文 */
    val effective: AppLanguage
        get() = if (_language != AppLanguage.SYSTEM) _language
                else if (systemIsChinese) AppLanguage.CHINESE
                else AppLanguage.ENGLISH

    private var systemIsChinese: Boolean = false

    /** App 启动时调用一次 */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val locales: LocaleList = context.resources.configuration.locales
        val lang = if (locales.isEmpty) Locale.getDefault().language else locales[0].language
        systemIsChinese = lang.lowercase(Locale.ROOT).startsWith("zh")
        _language = AppLanguage.fromPref(p.getString(KEY_LANG, null))
    }

    /** 设置页切换语言 */
    fun setLanguage(lang: AppLanguage) {
        _language = lang
        prefs?.edit()?.putString(KEY_LANG, lang.prefValue)?.apply()
    }

    /** 取翻译文本；中文表未收录时原样返回英文 */
    fun t(text: String): String =
        if (effective == AppLanguage.CHINESE) zh[text] ?: text else text

    private val zh = mapOf(
        // Home
        "Settings" to "设置",
        "Clean up any photo." to "轻松清理任何照片。",
        "Circle an object or watermark to erase it. Everything runs on your phone." to "圈出物体或水印即可消除，全部在手机本地完成。",
        "Choose photo" to "选择照片",
        "Camera" to "相机",
        "Processed on device" to "本地设备处理",
        "Recent" to "最近编辑",
        "Your edits will show up here" to "你的编辑会显示在这里",
        // Editor controls
        "Back" to "返回",
        "Edit" to "编辑",
        "Undo" to "撤销",
        "Redo" to "重做",
        "Auto-detect watermark" to "自动检测水印",
        "Tap" to "点选",
        "Lasso" to "套索",
        "Brush" to "画笔",
        "Remove" to "消除",
        // Editor screen
        "Circle something to remove first" to "请先圈出要消除的内容",
        "Preparing tap-to-select…" to "正在准备点选…",
        "Tap-to-select unavailable — use lasso or brush" to "点选暂不可用，请用套索或画笔",
        "Removing…" to "正在消除…（首次用大模型需解压，请稍候）",
        // Result
        "Result" to "结果",
        "Share" to "分享",
        "Couldn't prepare image" to "无法准备图片",
        "After" to "处理后",
        "Before" to "处理前",
        "BEFORE" to "处理前",
        "AFTER" to "处理后",
        "Processed on device" to "本地设备处理",
        "Saved to gallery" to "已保存到相册",
        "Save failed" to "保存失败",
        "Save to gallery" to "保存到相册",
        "Continue editing" to "继续编辑",
        "Done" to "完成",
        // Settings
        "Inpainting model" to "修复模型",
        "Fast, lightweight" to "快速、轻量",
        "27 MB · bundled" to "27 MB · 内置",
        "Best quality" to "最佳质量",
        "208 MB · download" to "208 MB · 需下载",
        "208 MB · bundled" to "208 MB · 内置",
        "208 MB · bundled (xz)" to "208 MB · 内置（压缩）",
        "Preparing LaMa model…" to "正在准备 LaMa 模型（首次解压）…",
        "Download" to "下载",
        "Appearance" to "外观",
        "Dynamic color" to "动态颜色",
        "Match your wallpaper" to "跟随壁纸配色",
        "Behavior" to "行为",
        "Haptics on remove" to "消除时震动反馈",
        "Feel every tap, snap, and vanish" to "每次点选、吸附和消除都有触感",
        "Keep original photo" to "保留原图",
        "Edits are always saved as a copy" to "编辑结果始终另存为副本",
        "About" to "关于",
        "Built on WatermarkRemover-AI-Revamped" to "基于 WatermarkRemover-AI-Revamped 构建",
        // Settings - language
        "Language" to "语言",
        "Follow system" to "跟随系统",
        "English" to "English（英文）",
        "Chinese" to "简体中文",
        "downloaded" to "已下载",
        // 自定义模型导入
        "Import model" to "导入模型",
        "Import" to "导入",
        "Import hint" to "导入 .onnx 模型文件；内置模型无需导入。",
        "Model format hint" to "选择模型输入格式（不确定请选 LaMa）：",
        "Format LaMa" to "LaMa（image + mask 双输入）",
        "Format MI-GAN" to "MI-GAN（4 通道单输入）",
        "Import success" to "模型已导入",
        "Import failed" to "导入失败",
        "Delete model" to "删除模型",
        "Delete confirm" to "确定删除",
        "Delete" to "删除",
        "Cancel" to "取消",
        "Model file missing" to "模型文件缺失",
        "deleted" to "已删除",
        "Custom · LaMa input" to "自定义 · LaMa 输入",
        "Custom · MI-GAN input" to "自定义 · MI-GAN 输入",
    )

    /** 模型的 tagline / sizeLabel 翻译（key 为英文原文） */
    fun translateModel(text: String): String = t(text)
}
