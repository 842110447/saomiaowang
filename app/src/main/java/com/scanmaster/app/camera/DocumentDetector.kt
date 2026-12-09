package com.scanmaster.app.camera

import android.graphics.PointF
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

/**
 * 本地 AI / 传统视觉部分：文档矩形边框检测。
 *
 * 算法：灰度 -> 高斯模糊 -> Canny -> 形态学闭运算 -> 轮廓查找
 *       -> 多边形逼近取四边形 -> 面积/凸性过滤 -> 取最大候选。
 *
 * 注意：不是深度学习模型，而是 OpenCV 成熟算法；优点是完全离线、
 * 速度快（480px 工作分辨率），对高对比度纸质文档效果稳定。
 */
object DocumentDetector {

    private const val WORK_WIDTH = 480

    /**
     * @param gray 单通道灰度图（相机 Y 平面或图片转灰度）
     * @return 检测到的四边形（原图坐标），失败返回 null
     */
    fun detect(gray: Mat): Quadrilateral? {
        if (gray.empty() || gray.width() < 32 || gray.height() < 32) return null

        val scale = WORK_WIDTH.toDouble() / gray.width()
        val small = Mat()
        val blurred = Mat()
        val edges = Mat()
        val kernel = Imgproc.getStructuringElement(
            Imgproc.MORPH_RECT, Size(5.0, 5.0)
        )
        try {
            Imgproc.resize(gray, small, Size(WORK_WIDTH.toDouble(), gray.height() * scale))
            Imgproc.GaussianBlur(small, blurred, Size(3.0, 3.0), 0.0)
            Imgproc.Canny(blurred, edges, 40.0, 120.0)
            Imgproc.morphologyEx(edges, edges, Imgproc.MORPH_CLOSE, kernel)

            val contours = mutableListOf<MatOfPoint>()
            val hierarchy = Mat()
            try {
                Imgproc.findContours(
                    edges, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE
                )
            } finally {
                hierarchy.release()
            }

            val minArea = small.width() * small.height() * 0.12
            var best: Array<Point>? = null
            var bestArea = 0.0

            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area < minArea || area <= bestArea) continue

                val points2f = MatOfPoint2f()
                val approx = MatOfPoint2f()
                try {
                    contour.convertTo(points2f, CvType.CV_32F)
                    val perimeter = Imgproc.arcLength(points2f, true)
                    Imgproc.approxPolyDP(points2f, approx, 0.02 * perimeter, true)
                    if (approx.toArray().size != 4) continue

                    val quad = approx.toArray()
                    if (!isConvex(quad)) continue

                    best = orderPoints(quad)
                    bestArea = area
                } finally {
                    points2f.release()
                    approx.release()
                    contour.release()
                }
            }

            return best?.let { pts ->
                val inv = (1.0 / scale).toFloat()
                Quadrilateral(
                    PointF(pts[0].x.toFloat() * inv, pts[0].y.toFloat() * inv),
                    PointF(pts[1].x.toFloat() * inv, pts[1].y.toFloat() * inv),
                    PointF(pts[2].x.toFloat() * inv, pts[2].y.toFloat() * inv),
                    PointF(pts[3].x.toFloat() * inv, pts[3].y.toFloat() * inv)
                )
            }
        } finally {
            small.release()
            blurred.release()
            edges.release()
            kernel.release()
        }
    }

    /** 凸四边形判断：所有叉积同号 */
    private fun isConvex(p: Array<Point>): Boolean {
        var positive = 0
        var negative = 0
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % 4]
            val c = p[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-6) continue
            if (cross > 0) positive++ else negative++
        }
        return positive <= 1 || negative <= 1
    }

    /** 排序为 lt, rt, rb, lb */
    private fun orderPoints(pts: Array<Point>): Array<Point> {
        val out = Array(4) { Point() }
        val sum = pts.map { it.x + it.y }
        val diff = pts.map { it.x - it.y }
        out[0] = pts[sum.indexOf(sum.minOrNull()!!)]       // 左上：x+y 最小
        out[2] = pts[sum.indexOf(sum.maxOrNull()!!)]       // 右下：x+y 最大
        out[1] = pts[diff.indexOf(diff.maxOrNull()!!)]     // 右上：x-y 最大
        out[3] = pts[diff.indexOf(diff.minOrNull()!!)]     // 左下：x-y 最小
        return out
    }
}
