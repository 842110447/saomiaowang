package com.scanmaster.app.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.scanmaster.app.document.PendingPage
import com.scanmaster.app.image.EnhanceMode
import com.scanmaster.app.ocr.OcrTextResult

/** 跨 Fragment 共享的扫描会话状态（前端代码） */
class ScanViewModel : ViewModel() {

    private val _pages = MutableLiveData<List<PendingPage>>(emptyList())
    val pendingPages: LiveData<List<PendingPage>> = _pages

    private val _currentIndex = MutableLiveData(0)
    val currentIndex: LiveData<Int> = _currentIndex

    /** 当前页 OCR 结果 */
    private val _ocrResult = MutableLiveData<OcrTextResult?>(null)
    val ocrResult: LiveData<OcrTextResult?> = _ocrResult

    /** 文档保存完成后新建的文档 id */
    private val _savedDocumentId = MutableLiveData<Long?>(null)
    val savedDocumentId: LiveData<Long?> = _savedDocumentId

    /** 从已有文档「新增页」进入扫描时，记录目标文档 id */
    private var targetDocumentId: Long? = null
    fun setTargetDocument(id: Long?) { targetDocumentId = id }
    fun consumeTargetDocument(): Long? = targetDocumentId.also { targetDocumentId = null }

    fun addPage(page: PendingPage) {
        _pages.value = _pages.value.orEmpty() + page
        _currentIndex.value = _pages.value!!.lastIndex
    }

    fun setCurrentIndex(index: Int) {
        _pages.value?.let { if (index in it.indices) _currentIndex.value = index }
    }

    fun updatePage(pageId: Long, transform: (PendingPage) -> PendingPage) {
        _pages.value = _pages.value?.map { if (it.id == pageId) transform(it) else it }
    }

    fun removeCurrentPage() {
        val list = _pages.value.orEmpty().toMutableList()
        val idx = _currentIndex.value ?: 0
        if (idx in list.indices) {
            list.removeAt(idx)
            _pages.value = list
            _currentIndex.value = (idx.coerceAtMost(list.lastIndex)).coerceAtLeast(0)
        }
    }

    fun setEnhance(mode: EnhanceMode, brightness: Float, contrast: Float, saturation: Float) {
        currentPageId()?.let { id ->
            updatePage(id) {
                it.copy(
                    enhanceMode = mode,
                    brightness = brightness,
                    contrast = contrast,
                    saturation = saturation
                )
            }
        }
    }

    fun setOcrResult(result: OcrTextResult?) {
        _ocrResult.value = result
    }

    fun markSaved(docId: Long) {
        _savedDocumentId.value = docId
    }

    fun clearSession() {
        _pages.value = emptyList()
        _currentIndex.value = 0
        _ocrResult.value = null
        _savedDocumentId.value = null
    }

    private fun currentPageId(): Long? {
        val idx = _currentIndex.value ?: return null
        return _pages.value?.getOrNull(idx)?.id
    }
}
