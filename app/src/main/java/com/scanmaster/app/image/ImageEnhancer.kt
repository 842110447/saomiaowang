package com.scanmaster.app.image

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * 本地 AI / 图像处理部分：文档专用图像增强。
 *
 * 全部基于 OpenCV 成熟算法，在设备端完成，不上传原图：
 * - 黑白增强：自适应阈值（保留阴影细节的手写笔迹）
 * - 去阴影：照度除法（大尺度高斯模糊估计背景光照）
 * - 增亮：gamma / 线性提亮
 * - 去褶皱污渍：双边滤波 + CLAHE + 轻锐化（保边、保留手写）
 */
object ImageEnhancer {

    /**
     * @param src 矫正后的 RGB 图（3 通道）
     */
    fun enhance(src: Mat, mode: EnhanceMode, adjust: ImageAdjust = ImageAdjust()): Mat {
        val base = when (mode) {
            EnhanceMode.ORIGINAL -> src.clone()
            EnhanceMode.GRAY -> toGrayRgb(src)
            EnhanceMode.BLACK_WHITE -> blackWhite(src)
            EnhanceMode.REMOVE_SHADOW -> removeShadow(src)
            EnhanceMode.BRIGHTEN -> brighten(src)
            EnhanceMode.CLEAN -> clean(src)
        }
        return applyAdjustments(base, adjust)
    }

    /** 灰度（转回三通道便于统一显示/导出） */
    private fun toGrayRgb(src: Mat): Mat {
        val gray = Mat()
        val out = Mat()
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            Imgproc.cvtColor(gray, out, Imgproc.COLOR_GRAY2RGB)
        } finally {
            gray.release()
        }
        return out
    }

    /** 黑白增强：自适应阈值，对光照不均的文档优于全局 Otsu */
    private fun blackWhite(src: Mat): Mat {
        val gray = Mat()
        val bw = Mat()
        val out = Mat()
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            Imgproc.adaptiveThreshold(
                gray, bw, 255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY, 31, 15.0
            )
            Imgproc.cvtColor(bw, out, Imgproc.COLOR_GRAY2RGB)
        } finally {
            gray.release()
            bw.release()
        }
        return out
    }

    /** 去阴影 / 去底色：用大尺度模糊估计光照，再做照度除法 */
    private fun removeShadow(src: Mat): Mat {
        val blur = Mat()
        val out = Mat()
        try {
            val k = 51
            Imgproc.GaussianBlur(src, blur, Size(k.toDouble(), k.toDouble()), 0.0)
            // out = src / blur * 255，抑制大面积明暗不均
            Core.divide(src, blur, out, 255.0, CvType.CV_8UC3)
        } finally {
            blur.release()
        }
        return out
    }

    /** 增亮：线性提亮 + 轻微 gamma 校正 */
    private fun brighten(src: Mat): Mat {
        val out = Mat()
        Core.convertScaleAbs(src, out, 1.12, 28.0)
        return out
    }

    /** 去褶皱污渍：双边滤波保边去噪 + CLAHE 局部对比度 + 轻锐化 */
    private fun clean(src: Mat): Mat {
        val bilateral = Mat()
        val lab = Mat()
        val channels = mutableListOf<Mat>()
        val claheOut = Mat()
        val sharpened = Mat()
        val blur = Mat()
        val out = Mat()
        try {
            Imgproc.bilateralFilter(src, bilateral, 9, 60.0, 60.0)
            Imgproc.cvtColor(bilateral, lab, Imgproc.COLOR_RGB2Lab)
            Core.split(lab, channels)
            val clahe = Imgproc.createCLAHE(2.0, Size(8.0, 8.0))
            clahe.apply(channels[0], claheOut)
            channels[0].release()
            channels[0] = claheOut
            Core.merge(channels, lab)
            Imgproc.cvtColor(lab, out, Imgproc.COLOR_Lab2RGB)

            Imgproc.GaussianBlur(out, blur, Size(0.0, 0.0), 1.2)
            Core.addWeighted(out, 1.35, blur, -0.35, 0.0, sharpened)
        } finally {
            bilateral.release()
            lab.release()
            channels.forEach { it.release() }
            blur.release()
            out.release()
        }
        return sharpened
    }

    /** 手动亮度 / 对比度 / 饱和度调节 */
    private fun applyAdjustments(src: Mat, adjust: ImageAdjust): Mat {
        var current = src
        var ownedByUs = false

        if (adjust.contrast != 1f || adjust.brightness != 0f) {
            val tmp = Mat()
            Core.convertScaleAbs(
                current, tmp,
                adjust.contrast.toDouble(), adjust.brightness.toDouble()
            )
            if (ownedByUs) current.release()
            current = tmp
            ownedByUs = true
        }

        if (adjust.saturation != 1f && current.channels() >= 3) {
            val hsv = Mat()
            val channels = mutableListOf<Mat>()
            val merged = Mat()
            val out = Mat()
            try {
                Imgproc.cvtColor(current, hsv, Imgproc.COLOR_RGB2HSV)
                Core.split(hsv, channels)
                Core.multiply(channels[1], Scalar(adjust.saturation.toDouble()), channels[1])
                Core.merge(channels, merged)
                Imgproc.cvtColor(merged, out, Imgproc.COLOR_HSV2RGB)
            } finally {
                hsv.release()
                channels.forEach { it.release() }
                merged.release()
            }
            if (ownedByUs) current.release()
            current = out
            ownedByUs = true
        }
        return current
    }
}
