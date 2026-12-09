package com.scanmaster.app.document

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * 文档管理层：负责文档/页面的增删改排序，以及把扫描临时页落库。
 */
class DocumentRepository(context: Context) {
    private val dao = ScanDatabase.get(context).dao()

    fun allDocuments(): Flow<List<ScanDocument>> = dao.allDocuments()

    fun pagesOf(docId: Long): Flow<List<ScanPageEntity>> = dao.pagesOf(docId)

    suspend fun createDocument(name: String): Long = withContext(Dispatchers.IO) {
        dao.insertDocument(ScanDocument(name = name.ifBlank { "未命名文档" }))
    }

    suspend fun renameDocument(doc: ScanDocument, name: String) = withContext(Dispatchers.IO) {
        dao.updateDocument(doc.copy(name = name, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteDocument(doc: ScanDocument) = withContext(Dispatchers.IO) {
        dao.deleteDocument(doc)
    }

    /** 把扫描页写入指定文档 */
    suspend fun addPages(docId: Long, pages: List<PendingPage>) = withContext(Dispatchers.IO) {
        val start = dao.pagesOfOnce(docId).maxOfOrNull { it.orderIndex }?.plus(1) ?: 0
        pages.forEachIndexed { index, page ->
            dao.insertPage(
                ScanPageEntity(
                    id = page.id,
                    documentId = docId,
                    orderIndex = start + index,
                    originalPath = page.originalPath,
                    enhancedPath = page.enhancedPath
                )
            )
        }
        dao.documentById(docId)?.let {
            dao.updateDocument(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun updatePage(page: ScanPageEntity) = withContext(Dispatchers.IO) { dao.updatePage(page) }

    suspend fun deletePage(page: ScanPageEntity) = withContext(Dispatchers.IO) { dao.deletePage(page.id) }

    /** 旋转 90 度 */
    suspend fun rotatePage(page: ScanPageEntity) = withContext(Dispatchers.IO) {
        dao.updatePage(page.copy(rotateDegrees = (page.rotateDegrees + 90) % 360))
    }

    /** 页面排序：交换相邻页 orderIndex */
    suspend fun movePage(docId: Long, pageId: Long, delta: Int) = withContext(Dispatchers.IO) {
        val pages = dao.pagesOfOnce(docId).toMutableList()
        val from = pages.indexOfFirst { it.id == pageId }
        val to = from + delta
        if (from < 0 || to < 0 || to >= pages.size) return@withContext
        val a = pages[from]
        val b = pages[to]
        pages[from] = a.copy(orderIndex = b.orderIndex)
        pages[to] = b.copy(orderIndex = a.orderIndex)
        pages[from].let { dao.updatePage(it) }
        pages[to].let { dao.updatePage(it) }
    }

    suspend fun getPagesOnce(docId: Long): List<ScanPageEntity> = withContext(Dispatchers.IO) {
        dao.pagesOfOnce(docId)
    }
}
