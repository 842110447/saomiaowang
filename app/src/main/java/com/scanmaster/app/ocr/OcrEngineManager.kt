package com.scanmaster.app.ocr

import android.content.Context
import android.graphics.Bitmap

/** OCR 引擎单例入口：UI 层只依赖这里，不关心底层引擎实现 */
object OcrEngineManager {
    private val engine: OcrEngine = PaddleOcrEngine()

    suspend fun initialize(context: Context): Result<Unit> = engine.initialize(context)

    suspend fun recognize(bitmap: Bitmap): Result<OcrTextResult> = engine.recognize(bitmap)

    fun isReady(): Boolean = engine.isReady()

    fun engineName(): String = engine.name
}
