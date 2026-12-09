package com.scanmaster.app.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import com.scanmaster.app.util.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 图片导出：单页保存到相册 / 多页打包 ZIP */
object ImageExporter {

    /** 多页导出为一个 ZIP，便于分享 */
    suspend fun exportZip(pageFiles: List<File>, output: File, quality: Int = 92): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(pageFiles.isNotEmpty()) { "没有可导出的页面" }
                ZipOutputStream(FileOutputStream(output)).use { zip ->
                    pageFiles.forEachIndexed { index, file ->
                        val bitmap = BitmapUtils.decodeWithRotation(file.absolutePath)
                        val bos = java.io.ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), bos)
                        bitmap.recycle()
                        zip.putNextEntry(ZipEntry("page_${index + 1}.jpg"))
                        zip.write(bos.toByteArray())
                        zip.closeEntry()
                    }
                }
                output
            }
        }

    /** 保存单张到系统相册（MediaStore，无需WRITE权限，Android 10+） */
    suspend fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        quality: Int = 92
    ): Result<android.net.Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ScanMaster")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("创建相册条目失败")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            } ?: error("打开输出流失败")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }
}
