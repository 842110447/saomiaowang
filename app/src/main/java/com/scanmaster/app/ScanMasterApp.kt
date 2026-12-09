package com.scanmaster.app

import android.app.Application
import com.scanmaster.app.ocr.OcrEngineManager
import com.scanmaster.app.util.ImageFileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 全局 Application。
 * 负责重量级本地 AI 引擎（OpenCV 原生库、PaddleOCR）的初始化，
 * 放到后台线程，避免阻塞启动。
 */
class ScanMasterApp : Application() {

    /** 应用级协程作用域，AI 资源生命周期跟随 App */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        ImageFileStore.init(this)

        appScope.launch {
            // 本地 AI 推理部分：加载 .so / 模型。失败不崩溃，OCR 时会给出明确错误。
            runCatching { System.loadLibrary("opencv_java4") }
                .onFailure { android.util.Log.w("ScanMaster", "OpenCV 原生库加载失败", it) }
            runCatching { OcrEngineManager.initialize(this@ScanMasterApp) }
                .onFailure { android.util.Log.w("ScanMaster", "OCR 引擎初始化失败", it) }
        }
    }
}
