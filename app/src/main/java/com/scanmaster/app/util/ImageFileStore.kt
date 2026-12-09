package com.scanmaster.app.util

import android.content.Context
import java.io.File

/**
 * 所有扫描页图片的本地文件存储。
 * 原图不上传网络：全部落在 App 私有目录。
 */
object ImageFileStore {
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** 每页原图：files/images/original/ */
    fun originalDir(): File = File(appContext.filesDir, "images/original").apply { mkdirs() }

    /** 每页增强后图片：files/images/enhanced/ */
    fun enhancedDir(): File = File(appContext.filesDir, "images/enhanced").apply { mkdirs() }

    /** 缩略图：files/images/thumb/ */
    fun thumbDir(): File = File(appContext.filesDir, "images/thumb").apply { mkdirs() }

    /** 导出文件：files/exports/ */
    fun exportDir(): File = File(appContext.filesDir, "exports").apply { mkdirs() }

    /** 分享临时文件：cache/share/ */
    fun shareDir(): File = File(appContext.cacheDir, "share").apply { mkdirs() }

    fun originalFile(pageId: Long): File = File(originalDir(), "orig_$pageId.jpg")
    fun enhancedFile(pageId: Long): File = File(enhancedDir(), "enh_$pageId.jpg")
    fun thumbFile(pageId: Long): File = File(thumbDir(), "thumb_$pageId.jpg")

    fun newPageId(): Long = System.currentTimeMillis() + (Math.random() * 1000).toLong()
}
