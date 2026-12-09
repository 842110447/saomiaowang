package com.scanmaster.app.image

import android.graphics.PointF
import com.scanmaster.app.camera.Quadrilateral
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 本地 AI / 图像处理部分：透视畸变矫正 + 自动裁边。
 * 把斜着拍的文档四点拉正为矩形。
 */
object PerspectiveCorrector {

    /**
     * @param src          原始 RGB 图
     * @param quad         文档四角，坐标基于 [quadWidth] x [quadHeight]
     * @param quadWidth    检测帧宽度
     * @param quadHeight   检测帧高度
     */
    fun rectify(
        src: Mat,
        quad: Quadrilateral,
        quadWidth: Int,
        quadHeight: Int,
        maxOutputSide: Int = 2200
    ): Mat {
        val sx = src.width().toFloat() / max(quadWidth, 1)
        val sy = src.height().toFloat() / max(quadHeight, 1)
        val q = quad.scale(sx, sy)
        val pts = q.points()

        val widthTop = hypot((pts[1].x - pts[0].x).toDouble(), (pts[1].y - pts[0].y).toDouble())
        val widthBottom = hypot((pts[2].x - pts[3].x).toDouble(), (pts[2].y - pts[3].y).toDouble())
        val heightLeft = hypot((pts[3].x - pts[0].x).toDouble(), (pts[3].y - pts[0].y).toDouble())
        val heightRight = hypot((pts[2].x - pts[1].x).toDouble(), (pts[2].y - pts[1].y).toDouble())

        var outW = ((widthTop + widthBottom) / 2).roundToInt().coerceAtLeast(1)
        var outH = ((heightLeft + heightRight) / 2).roundToInt().coerceAtLeast(1)
        val scale = minOf(1.0, maxOutputSide.toDouble() / maxOf(outW, outH))
        outW = (outW * scale).roundToInt().coerceAtLeast(1)
        outH = (outH * scale).roundToInt().coerceAtLeast(1)

        val srcPts = MatOfPoint2f(*pts.map { Point(it.x.toDouble(), it.y.toDouble()) }.toTypedArray())
        val dstPts = MatOfPoint2f(
            Point(0.0, 0.0),
            Point((outW - 1).toDouble(), 0.0),
            Point((outW - 1).toDouble(), (outH - 1).toDouble()),
            Point(0.0, (outH - 1).toDouble())
        )
        val transform = Imgproc.getPerspectiveTransform(srcPts, dstPts)
        val out = Mat()
        try {
            Imgproc.warpPerspective(src, out, transform, Size(outW.toDouble(), outH.toDouble()))
        } finally {
            srcPts.release()
            dstPts.release()
            transform.release()
        }
        return out
    }

    /**
     * 自动裁边：去掉矫正后四周多余的白边/黑边。
     * 思路：阈值化取非背景区域 -> 最大轮廓 -> boundingRect -> 留 1% 余量裁剪。
     */
    fun autoCrop(src: Mat, marginRatio: Float = 0.01f): Mat {
        val gray = Mat()
        val binary = Mat()
        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGB2GRAY)
            Imgproc.threshold(gray, binary, 0.0, 255.0, Imgproc.THRESH_BINARY_INV + Imgproc.THRESH_OTSU)
            val kernel = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT, org.opencv.core.Size(9.0, 9.0)
            )
            try {
                Imgproc.morphologyEx(binary, binary, Imgproc.MORPH_CLOSE, kernel)
            } finally {
                kernel.release()
            }

            val contours = mutableListOf<org.opencv.core.MatOfPoint>()
            Imgproc.findContours(
                binary, contours, Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE
            )
            if (contours.isEmpty()) return src.clone()

            val largest = contours.maxByOrNull { Imgproc.contourArea(it) } ?: return src.clone()
            val rect = Imgproc.boundingRect(largest)
            contours.forEach { it.release() }

            val mx = (src.width() * marginRatio).toInt().coerceAtLeast(2)
            val my = (src.height() * marginRatio).toInt().coerceAtLeast(2)
            val x = (rect.x - mx).coerceIn(0, src.width() - 1)
            val y = (rect.y - my).coerceIn(0, src.height() - 1)
            val w = (rect.width + 2 * mx).coerceIn(1, src.width() - x)
            val h = (rect.height + 2 * my).coerceIn(1, src.height() - y)

            // 面积不足原图 30% 时视为检测异常，不裁剪
            if (w.toLong() * h < src.width().toLong() * src.height() * 0.3) return src.clone()

            return Mat(src, org.opencv.core.Rect(x, y, w, h)).clone()
        } catch (e: Exception) {
            return src.clone()
        } finally {
            gray.release()
            binary.release()
        }
    }
}
