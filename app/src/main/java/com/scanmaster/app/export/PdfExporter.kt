package com.scanmaster.app.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import com.scanmaster.app.util.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * 导出模块：多页图片 -> 单文件 PDF。
 * 使用 Android 系统 PdfDocument，无第三方依赖。
 * 压缩质量通过「先按 quality 重编码 JPEG 再绘制」实现。
 */
object PdfExporter {

    suspend fun export(
        pageFiles: List<File>,
        output: File,
        quality: Int = 85,
        maxSide: Int = 2000
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(pageFiles.isNotEmpty()) { "没有可导出的页面" }
            val pdf = PdfDocument()
            try {
                pageFiles.forEachIndexed { index, file ->
                    val original = BitmapUtils.decodeWithRotation(file.absolutePath, maxSide)
                    val compressed = recompress(original, quality)
                    original.recycle()

                    val pageInfo = PdfDocument.PageInfo.Builder(
                        compressed.width, compressed.height, index + 1
                    ).create()
                    val page = pdf.startPage(pageInfo)
                    page.canvas.drawBitmap(compressed, 0f, 0f, null)
                    pdf.finishPage(page)
                    compressed.recycle()
                }
                FileOutputStream(output).use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
            output
        }
    }

    /** 按质量重编码，控制 PDF 体积 */
    private fun recompress(bitmap: Bitmap, quality: Int): Bitmap {
        val bos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), bos)
        return BitmapFactory.decodeByteArray(bos.toByteArray(), 0, bos.size())
    }
}
