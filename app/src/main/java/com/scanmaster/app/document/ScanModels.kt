package com.scanmaster.app.document

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** 一个文档（文件夹） */
@Entity(tableName = "documents")
data class ScanDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** 文档内的一页 */
@Entity(
    tableName = "pages",
    foreignKeys = [ForeignKey(
        entity = ScanDocument::class,
        parentColumns = ["id"],
        childColumns = ["documentId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ScanPageEntity(
    @PrimaryKey val id: Long,
    val documentId: Long,
    val orderIndex: Int,
    val originalPath: String,
    val enhancedPath: String?,
    val rotateDegrees: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 扫描流程中的临时页（尚未归入文档）。
 * 前端 ViewModel 与数据层共用。
 */
data class PendingPage(
    val id: Long,
    val originalPath: String,
    val enhancedPath: String? = null,
    val quad: com.scanmaster.app.camera.Quadrilateral? = null,
    val analysisWidth: Int = 0,
    val analysisHeight: Int = 0,
    val enhanceMode: com.scanmaster.app.image.EnhanceMode = com.scanmaster.app.image.EnhanceMode.ORIGINAL,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f
)
