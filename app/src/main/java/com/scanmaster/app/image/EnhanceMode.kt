package com.scanmaster.app.image

/** 文档增强模式（对应 UI 里的模式切换） */
enum class EnhanceMode(val labelResName: String) {
    ORIGINAL("mode_original"),
    GRAY("mode_gray"),
    BLACK_WHITE("mode_bw"),
    REMOVE_SHADOW("mode_remove_shadow"),
    BRIGHTEN("mode_brighten"),
    CLEAN("mode_clean")
}

/** 手动调节参数：亮度(-100..100)、对比度(0.5..2.0)、饱和度(0..2.0) */
data class ImageAdjust(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f
)
