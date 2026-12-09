package com.scanmaster.app.ocr

import android.content.Context
import android.graphics.Bitmap
import com.equationl.paddleocr4android.CpuPowerMode
import com.equationl.paddleocr4android.OCR
import com.equationl.paddleocr4android.OcrConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 本地 AI 推理部分：PaddleOCR Lite（PaddlePaddle 官方超轻量中文/英文模型）。
 *
 * 依赖：com.github.equationl:paddleocr4android:v1.1.1（Paddle-Lite v2.10）
 * 模型：assets/models/ch_PP-OCRv2/{det_db.nb, rec_crnn.nb, cls.nb}
 *       assets/labels/ppocr_keys_v1.txt（中英文字典）
 * 全程设备端推理，不联网、不上传原图。
 */
class PaddleOcrEngine : OcrEngine {

    override val name: String = "PaddleOCR Lite (本地离线)"

    private var engine: OCR? = null

    override fun isReady(): Boolean = engine != null

    override suspend fun initialize(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ocr = OCR(context.applicationContext)
            val config = OcrConfig().apply {
                modelPath = "models/ch_PP-OCRv2"
                labelPath = "labels/ppocr_keys_v1.txt"
                detModelFilename = "det_db.nb"
                recModelFilename = "rec_crnn.nb"
                clsModelFilename = "cls.nb"
                cpuThreadNum = 4
                cpuPowerMode = CpuPowerMode.LITE_POWER_FULL
                isRunDet = true
                isRunCls = true
                isRunRec = true
                isDrwwTextPositionBox = false
            }
            val success = ocr.initModelSync(config).getOrThrow()
            if (!success) error("PaddleOCR 模型加载失败，请检查 assets/models 与 assets/labels")
            engine = ocr
        }
    }

    override suspend fun recognize(bitmap: Bitmap): Result<OcrTextResult> = withContext(Dispatchers.IO) {
        runCatching {
            val ocr = engine ?: error("OCR 引擎尚未初始化完成，请稍后重试")
            val raw = ocr.runSync(bitmap).getOrThrow()
            val labels = ocr.getWordLabels()

            val lines = raw.outputRawResult.map { item ->
                val text = item.wordIndex.mapNotNull { labels.getOrNull(it) }.joinToString("")
                OcrTextLine(
                    text = text,
                    confidence = item.confidence.toFloat(),
                    direction = item.clsLabel ?: "0",
                    points = item.points.toString()
                )
            }
            OcrTextResult(
                fullText = raw.simpleText,
                lines = lines,
                inferenceInfo = raw.inferenceTime.toString()
            )
        }
    }

    override fun release() {
        engine?.releaseModel()
        engine = null
    }
}
