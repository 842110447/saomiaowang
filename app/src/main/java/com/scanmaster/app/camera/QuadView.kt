package com.scanmaster.app.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 前端代码（自定义 View）：在相机预览上绘制文档框线，并支持四角手动拖拽微调。
 *
 * 坐标约定：内部保存的 Quadrilateral 为「分析帧像素坐标」；
 * 显示时按 FIT_CENTER 映射到 View 坐标（与 PreviewView.scaleType=FIT_CENTER 对应）。
 */
class QuadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** 由外部设置：当前检测到的框（分析帧坐标） */
    var quad: Quadrilateral? = null
        set(value) {
            if (isDragging) return
            field = value
            invalidate()
        }

    /** 分析帧尺寸 */
    var imageWidth: Int = 1
    var imageHeight: Int = 1
        set(value) {
            field = value.coerceAtLeast(1)
            invalidate()
        }

    /** 用户是否正在拖动：拖动期间暂停自动检测覆盖 */
    var isDragging: Boolean = false
        private set

    var onQuadChanged: ((Quadrilateral) -> Unit)? = null

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#03DAC5")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#03DAC5")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#99000000")
        style = Paint.Style.FILL
    }

    private var dragIndex = -1

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val q = quad ?: return
        val pts = q.points().map { imageToView(it) }
        if (pts.size != 4) return

        // 框外遮罩
        val frame = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1..3) lineTo(pts[i].x, pts[i].y)
            close()
        }
        val outside = Path().apply {
            addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
            op(frame, Path.Op.DIFFERENCE)
        }
        canvas.drawPath(outside, scrimPaint)

        // 框线
        canvas.drawPath(frame, linePaint)

        // 四角手柄
        pts.forEach {
            canvas.drawCircle(it.x, it.y, HANDLE_RADIUS, handlePaint)
            canvas.drawCircle(it.x, it.y, HANDLE_RADIUS, handleBorderPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val q = quad ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val viewPts = q.points().map { imageToView(it) }
                var best = -1
                var bestDist = Float.MAX_VALUE
                viewPts.forEachIndexed { i, p ->
                    val d = hypot(p.x - event.x, p.y - event.y)
                    if (d < bestDist) { bestDist = d; best = i }
                }
                if (bestDist <= TOUCH_SLOP) {
                    dragIndex = best
                    isDragging = true
                    parent.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragIndex in 0..3) {
                    val imagePt = viewToImage(PointF(event.x, event.y))
                    imagePt.x = imagePt.x.coerceIn(0f, imageWidth.toFloat())
                    imagePt.y = imagePt.y.coerceIn(0f, imageHeight.toFloat())
                    quad = when (dragIndex) {
                        0 -> q.copy(lt = imagePt)
                        1 -> q.copy(rt = imagePt)
                        2 -> q.copy(rb = imagePt)
                        else -> q.copy(lb = imagePt)
                    }
                    onQuadChanged?.invoke(quad!!)
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragIndex >= 0) {
                    dragIndex = -1
                    isDragging = false
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun scaleAndOffset(): FloatArray {
        val s = min(width.toFloat() / imageWidth, height.toFloat() / imageHeight)
        return floatArrayOf(
            s,
            (width - imageWidth * s) / 2f,
            (height - imageHeight * s) / 2f
        )
    }

    private fun imageToView(p: PointF): PointF {
        val (s, ox, oy) = scaleAndOffset()
        return PointF(p.x * s + ox, p.y * s + oy)
    }

    private fun viewToImage(p: PointF): PointF {
        val (s, ox, oy) = scaleAndOffset()
        return PointF((p.x - ox) / max(s, 1e-6f), (p.y - oy) / max(s, 1e-6f))
    }

    companion object {
        private const val HANDLE_RADIUS = 15f
        private const val TOUCH_SLOP = 60f
    }
}
