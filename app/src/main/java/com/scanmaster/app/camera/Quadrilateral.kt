package com.scanmaster.app.camera

import android.graphics.PointF
import kotlin.math.abs

/**
 * 文档四边形（左上角顺时针：lt -> rt -> rb -> lb）。
 * 使用纯 Android PointF，不依赖 OpenCV，便于 UI 层与图像层解耦。
 */
data class Quadrilateral(
    val lt: PointF,
    val rt: PointF,
    val rb: PointF,
    val lb: PointF
) {
    fun points(): Array<PointF> = arrayOf(lt, rt, rb, lb)

    fun scale(sx: Float, sy: Float): Quadrilateral = Quadrilateral(
        PointF(lt.x * sx, lt.y * sy),
        PointF(rt.x * sx, rt.y * sy),
        PointF(rb.x * sx, rb.y * sy),
        PointF(lb.x * sx, lb.y * sy)
    )

    fun translate(dx: Float, dy: Float): Quadrilateral = Quadrilateral(
        PointF(lt.x + dx, lt.y + dy),
        PointF(rt.x + dx, rt.y + dy),
        PointF(rb.x + dx, rb.y + dy),
        PointF(lb.x + dx, lb.y + dy)
    )

    fun area(): Float = abs(cross(lt, rt, rb)) + abs(cross(lt, rb, lb))

    private fun cross(a: PointF, b: PointF, c: PointF): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    companion object {
        /** 以图片宽高生成一个内缩 8% 的默认框（检测失败时的兜底） */
        fun inset(width: Int, height: Int, insetRatio: Float = 0.08f): Quadrilateral {
            val ix = width * insetRatio
            val iy = height * insetRatio
            return Quadrilateral(
                PointF(ix, iy),
                PointF(width - ix, iy),
                PointF(width - ix, height - iy),
                PointF(ix, height - iy)
            )
        }
    }
}

/** 一帧检测结果，附带该帧尺寸，供照片坐标系换算使用 */
data class DetectedQuad(
    val quad: Quadrilateral,
    val imageWidth: Int,
    val imageHeight: Int
)
