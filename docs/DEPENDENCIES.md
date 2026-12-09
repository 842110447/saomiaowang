# 依赖库说明

## 构建期
| 插件 | 版本 | 说明 |
| --- | --- | --- |
| com.android.application | 8.5.2 | Android Gradle Plugin |
| org.jetbrains.kotlin.android | 2.0.20 | Kotlin Android |
| com.google.devtools.ksp | 2.0.20-1.0.24 | Room 注解处理 |

## 运行期（Maven / JitPack 自动拉取）
- `androidx.core:core-ktx:1.13.1`
- `androidx.appcompat:appcompat:1.7.0`
- `com.google.android.material:material:1.12.0`
- `androidx.constraintlayout:constraintlayout:2.2.1`
- `androidx.fragment:fragment-ktx:1.8.5`
- `androidx.recyclerview:recyclerview:1.3.2`
- `androidx.lifecycle:*:2.8.6`（viewmodel / runtime / livedata）
- `androidx.navigation:navigation-fragment-ktx:2.8.3`、`navigation-ui-ktx:2.8.3`
- `androidx.activity:activity-ktx:1.9.3`
- `androidx.exifinterface:exifinterface:1.3.7`（相册导入 EXIF 方向）
- `androidx.camera:camera-core/camera2/lifecycle/view:1.3.4`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0`
- `androidx.room:room-runtime/room-ktx:2.6.1` + `ksp(room-compiler:2.6.1)`
- `com.github.equationl:paddleocr4android:v1.1.1`（JitPack）

## 运行期（手动 AAR）
- **OpenCV Android SDK 4.x**：放 `app/libs/*.aar`
  - 官方下载：<https://opencv.org/releases/>
  - GitHub：<https://github.com/opencv/opencv/releases>
  - 用途：文档检测、透视矫正、图像增强（全部 JNI 本地执行）
  - 加载：`System.loadLibrary("opencv_java4")` 在 `ScanMasterApp`

## 为什么选这两个 AI 依赖
1. **文档检测用 OpenCV 而非深度学习模型**：Canny + 轮廓逼近对打印文档足够稳定，速度快、包体小、无模型文件依赖，完全离线。
2. **OCR 用 PaddleOCR Lite**：PaddlePaddle 官方超轻量模型（中英文），v1.1.1 封装基于 Paddle-Lite v2.10，提供简洁 Kotlin API 与同步/异步调用，且本地推理不联网。
   - 上游：<https://github.com/PaddlePaddle/PaddleOCR>
   - 封装：<https://github.com/equationl/paddleocr4android>

## 潜在冲突
若 Sync 时报 `Duplicate class org.opencv...`，说明 paddleocr4android 内置了 OpenCV Java 类，
此时二选一：
- 保留本工程的 OpenCV AAR，在依赖声明中排除封装库里的 OpenCV 传递依赖；或
- 移除 `app/libs/*.aar` 与 fileTree 依赖，改用封装库自带的 OpenCV（需确认其暴露 `org.opencv` Java API）。

## 如要替换 OCR 引擎
实现 `ocr/OcrEngine.kt` 接口并在 `OcrEngineManager` 中换掉实例即可，例如：
- Tesseract OCR（`com.rmtheis:tess-two`）+ `chi_sim.traineddata`
- ML Kit Text Recognition v2（注意：非全开源，且部分能力依赖 Google Play 服务）
