package com.scanmaster.app.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/** Bitmap / Mat / 文件 之间的转换工具（本地执行，无网络） */
object BitmapUtils {

    /** 按 EXIF 方向旋转到位，避免相册导入/拍照后方向错乱 */
    fun decodeWithRotation(path: String, maxSide: Int = 2048): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = max(1, max(bounds.outWidth, bounds.outHeight) / maxSide)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = BitmapFactory.decodeFile(path, opts) ?: error("无法解码图片: $path")

        val orientation = try {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees != 0f) {
            val matrix = Matrix().apply { postRotate(degrees) }
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
        return bitmap
    }

    fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 92) {
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100), out)
        }
    }

    fun toMat(bitmap: Bitmap, rgb: Boolean = true): Mat {
        val mat = Mat(bitmap.height, bitmap.width, CvType.CV_8UC4)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        mat.put(0, 0, pixels)
        return if (rgb) {
            val out = Mat()
            Imgproc.cvtColor(mat, out, Imgproc.COLOR_RGBA2RGB)
            mat.release()
            out
        } else mat
    }

    fun toGrayMat(bitmap: Bitmap): Mat {
        val rgba = Mat(bitmap.height, bitmap.width, CvType.CV_8UC4)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        rgba.put(0, 0, pixels)
        val gray = Mat()
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        return gray
    }

    fun toBitmap(mat: Mat): Bitmap {
        val rgb = Mat()
        if (mat.channels() == 4) {
            mat.copyTo(rgb)
        } else if (mat.channels() == 3) {
            Imgproc.cvtColor(mat, rgb, Imgproc.COLOR_RGB2RGBA)
        } else {
            Imgproc.cvtColor(mat, rgb, Imgproc.COLOR_GRAY2RGBA)
        }
        val w = rgb.width()
        val h = rgb.height()
        val pixels = IntArray(w * h)
        rgb.get(0, 0, pixels)
        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        rgb.release()
        return bitmap
    }

    /** 给缩略图使用 */
    fun makeThumbnail(bitmap: Bitmap, maxSide: Int = 320): Bitmap {
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
        return Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).toInt()),
            max(1, (bitmap.height * scale).toInt()),
            true
        )
    }

    /** OpenCV 落盘（用于增强结果） */
    fun writeMat(mat: Mat, file: File, quality: Int = 92) {
        val params = MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, quality)
        try {
            Imgcodecs.imwrite(file.absolutePath, mat, params)
        } finally {
            params.release()
        }
    }
}
