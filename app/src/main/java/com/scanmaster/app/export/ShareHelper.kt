package com.scanmaster.app.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** 分享模块：通过 FileProvider 把本地文件分享给其他 App */
object ShareHelper {

    fun shareFiles(context: Context, files: List<File>, mimeType: String) {
        if (files.isEmpty()) return
        val uris: List<Uri> = files.map {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                it
            )
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                putExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }.apply {
            type = mimeType
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "分享到").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun sharePdf(context: Context, file: File) =
        shareFiles(context, listOf(file), "application/pdf")

    fun shareImages(context: Context, files: List<File>) =
        shareFiles(context, files, "image/*")
}
