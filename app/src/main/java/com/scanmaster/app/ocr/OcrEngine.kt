package com.scanmaster.app.ocr

import android.content.Context
import android.graphics.Bitmap

/** OCR 识别结果（与具体引擎解耦，便于替换 Tesseract / ML Kit） */
data class OcrTextLine(
    val text: String,
    val confidence: Float,
    val direction: String,
    val points: String
)

data class OcrTextResult(
    val fullText: String,
    val lines: List<OcrTextLine>,
    val inferenceInfo: String
)

/**
 * 可插拔 OCR 引擎接口。
 * 本地 AI 推理实现见 [PaddleOcrEngine]；若要换 Tesseract / ML Kit 只需实现本接口。
 */
interface OcrEngine {
    val name: String
    fun isReady(): Boolean
    suspend fun initialize(context: Context): Result<Unit>
    suspend fun recognize(bitmap: Bitmap): Result<OcrTextResult>
    fun release()
}
