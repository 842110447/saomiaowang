# ScanMaster 扫描大师（Android 原生）

对标「汉王扫描王」核心流程的 Android 原生扫描 App 参考实现：
**拍照 → 自动检测文档边框 → 透视矫正 → 去阴影/黑白/增强/去污渍 → OCR 文字识别 → 保存 / PDF / 图片导出 / 分享**。

> 技术栈：Kotlin + Android 原生（CameraX + OpenCV + PaddleOCR Lite + Room）。
> **全部 scan/OCR 推理在设备本地完成，Manifest 未申请 INTERNET 权限，原图不上传云端。**

---

## 1. 功能对照表

| 需求 | 实现位置 | 状态 |
| --- | --- | --- |
| 实时相机预览 + 自动检测矩形边框 | `camera/CameraScanFragment.kt`、`camera/DocumentDetector.kt` | ✅ |
| 画框线 + 四角拖拽微调 | `camera/QuadView.kt` | ✅ |
| 单张拍照 / 连续多页 | `CameraScanFragment`（连拍开关） | ✅ |
| 相册导入并执行纠偏 | `CameraScanFragment` + `PerspectiveCorrector` | ✅ |
| 原图/灰度/黑白/去阴影/增亮/去污渍 | `image/ImageEnhancer.kt` | ✅ |
| 自动裁边 + 透视矫正 | `image/PerspectiveCorrector.kt` | ✅ |
| 亮度/对比度/饱和度手动调节 | `ui/PreviewFragment.kt` + `ImageEnhancer` | ✅ |
| 中英文 OCR、复制/编辑/搜索/保存 TXT | `ocr/` + `ui/OcrResultFragment.kt` | ✅ |
| 新建文档、命名、多页增删改排序旋转 | `document/` + `ui/DocumentDetailFragment.kt` | ✅ |
| 文档缩略图列表 | `ui/DocumentAdapter.kt`、`PageAdapter.kt` | ✅ |
| PDF 导出（可选压缩质量） | `export/PdfExporter.kt` | ✅ |
| 图片导出 / 系统分享 / 本地保存 | `export/ImageExporter.kt`、`ShareHelper.kt` | ✅ |
| 证件扫描模式（双页合并） | — | ❌ 可选功能，见 LIMITATIONS |
| 水印添加 | — | ❌ 可选功能 |
| 历史记录 | 文档列表承担 | ⚠️ 以文档形式体现 |

---

## 2. 代码结构：前端 vs 本地 AI 推理

```
ScanMaster/
├── app/src/main/java/com/scanmaster/app/
│   ├── MainActivity.kt                 【前端】宿主 Activity + Navigation
│   ├── ScanMasterApp.kt                【前端】全局初始化（触发本地 AI 引擎加载）
│   │
│   ├── camera/                         【前端 + 本地视觉检测】
│   │   ├── CameraScanFragment.kt       【前端】CameraX 生命周期、拍照、相册、连拍
│   │   ├── QuadView.kt                 【前端】自定义 View：框线绘制与四角拖拽
│   │   ├── Quadrilateral.kt            【前端】纯数据模型，不依赖 OpenCV
│   │   └── DocumentDetector.kt         ★【本地 AI/视觉推理】OpenCV 文档边框检测
│   │
│   ├── image/                          ★【本地 AI 推理 / 图像处理】
│   │   ├── PerspectiveCorrector.kt     ★ 透视变换 + 自动裁边
│   │   ├── ImageEnhancer.kt            ★ 黑白/去阴影/去污渍/亮度对比度饱和度
│   │   └── EnhanceMode.kt              【前端】模式与参数定义
│   │
│   ├── ocr/                            ★【本地 AI 推理】
│   │   ├── OcrEngine.kt                【接口】可插拔 OCR 引擎
│   │   ├── PaddleOcrEngine.kt          ★ PaddleOCR Lite 本地推理实现
│   │   └── OcrEngineManager.kt         【前端】单例入口
│   │
│   ├── document/                       【前端 + 本地数据】
│   │   ├── ScanModels.kt               Room 实体 + 临时页模型
│   │   ├── ScanDatabase.kt             Room 数据库 / DAO
│   │   └── DocumentRepository.kt       文档/页面管理逻辑
│   │
│   ├── export/                         【前端 + 本地文件处理】
│   │   ├── PdfExporter.kt              PDF 生成（Android PdfDocument）
│   │   ├── ImageExporter.kt            图片 ZIP / MediaStore 保存相册
│   │   └── ShareHelper.kt              FileProvider 系统分享
│   │
│   ├── ui/                             【前端】所有 Fragment / Adapter / ViewModel
│   └── util/                           【前端】Bitmap↔Mat 转换、文件路径管理
│
├── app/src/main/res/                   【前端】布局 / 字符串 / 主题 / navigation
├── docs/                               依赖、模型、限制说明
└── *.gradle.kts                        构建配置
```

★ 标记的文件即「本地 AI 推理 / 图像处理部分」；其余为「前端代码」。
**没有后端服务**：所有识别与处理均在设备端，无网络请求。

---

## 3. 依赖库

| 类别 | 库 | 版本 | 用途 |
| --- | --- | --- | --- |
| 语言/构建 | Kotlin / AGP / KSP | 2.0.20 / 8.5.2 / 2.0.20-1.0.24 | 构建 |
| 相机 | CameraX (core/camera2/lifecycle/view) | 1.3.4 | 预览、拍照、帧分析 |
| 文档检测与图像增强 | OpenCV Android SDK | 4.x（需手动放 AAR） | Canny 检测、透视变换、增强算法 |
| OCR | `com.github.equationl:paddleocr4android:v1.1.1` | v1.1.1（Paddle-Lite v2.10） | 本地离线中文/英文 OCR |
| 数据库 | Room | 2.6.1 | 文档与页面元数据 |
| 异步 | Kotlin Coroutines | 1.9.0 | 后台推理 |
| UI | AndroidX / Material / Navigation | 见 `app/build.gradle.kts` | 界面 |

各依赖详细作用与许可见 [`docs/DEPENDENCIES.md`](docs/DEPENDENCIES.md)。

---

## 4. 部署与编译步骤

### 4.1 环境
- Android Studio Ladybug 或更新版本
- JDK 17
- Android SDK 35，Kotlin 2.0.20
- 真机或模拟器（**OCR 需要 arm64-v8a 真机**；x86 模拟器可能无法加载 Paddle-Lite JNI）

### 4.2 获取 OpenCV AAR
OpenCV Android SDK 不在 Maven Central，需手动放一份：

1. 下载 <https://github.com/opencv/opencv/releases>（选择 4.x，如 4.10.0 的 `opencv-4.10.0-android-sdk.zip`）
2. 解压后取 `OpenCV-android-sdk/sdk/` 目录
3. 在 OpenCV SDK 根目录执行 Gradle 构建产出 AAR，或直接使用社区已打包的 AAR：
   - 将 `opencv-android-sdk.aar` 复制到 `ScanMaster/app/libs/`
   - 若 AAR 内含 `opencv_java4.so`，Application 中 `System.loadLibrary("opencv_java4")` 即可工作
4. Gradle 已配置 `implementation(fileTree("libs", include = ["*.aar","*.jar"]))`

> 另一种做法：把 OpenCV SDK 作为 module 导入（`File > New > New Module > Import .JAR/.AAR`），此时将 `implementation(project(":opencv"))` 替换掉 fileTree 依赖。

### 4.3 放置 OCR 模型（必须）
1. 克隆封装库仓库取得官方示例模型与字典：
   ```bash
   git clone https://github.com/equationl/paddleocr4android.git
   ```
2. 复制下面两类文件到本工程：
   ```
   paddleocr4android/app/src/main/assets/models/ch_PP-OCRv2/   -> ScanMaster/app/src/main/assets/models/ch_PP-OCRv2/
       ├── det_db.nb      检测模型
       ├── rec_crnn.nb    识别模型
       └── cls.nb         方向分类模型

   PaddleOCR 字典                                              -> ScanMaster/app/src/main/assets/labels/ppocr_keys_v1.txt
   ```
   字典直链：<https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/release/2.5/ppocr/utils/ppocr_keys_v1.txt>
3. 目录结构最终应为：
   ```
   app/src/main/assets/
   ├── models/ch_PP-OCRv2/{det_db.nb, rec_crnn.nb, cls.nb}
   └── labels/ppocr_keys_v1.txt
   ```
   完整下载地址与备选模型见 [`docs/MODELS.md`](docs/MODELS.md)。

### 4.4 编译运行
```bash
# 命令行（需本机配置 Android SDK）
./gradlew :app:assembleDebug

# 或 Android Studio：Open 项目根目录 -> Sync -> Run 'app'
```
首次启动会在后台加载 OCR 模型（约 2~5 秒）；OCR 页会提示"识别中"。

### 4.5 权限
- `CAMERA`：扫描必需
- `READ_MEDIA_IMAGES`（API 33+）/ `READ_EXTERNAL_STORAGE`（≤32）：相册导入
- 运行时动态申请，见 `CameraScanFragment`

---

## 5. 云端构建 APK（无需本机环境）
本机无 JDK/Android SDK 时，可用 GitHub Actions 自动产出 APK：
见 [`docs/BUILD_APK_ON_GITHUB.md`](docs/BUILD_APK_ON_GITHUB.md)，
workflow 位于 `.github/workflows/build-apk.yml`，会自动下载 JDK、SDK、OpenCV AAR 与 OCR 模型并编译。

## 6. 已知限制

详见 [`docs/LIMITATIONS.md`](docs/LIMITATIONS.md)。要点：

1. 文档边框检测为 OpenCV 传统算法（非深度学习），对低对比度、复杂背景、无纸背景场景鲁棒性有限。
2. 实时框线与相机预览的坐标换算建立在 Preview/Analysis **同为 4:3 且 FIT_CENTER** 的前提上；换成其他比例需同步修改 `QuadView` 映射。
3. PaddleOCR Lite 只识别中文/英文（字典为 `ppocr_keys_v1.txt`）；其他语言需替换字典与模型。
4. 证件扫描、水印、去底色/手写保留的独立开关尚未实现（已有去底色近似能力：`REMOVE_SHADOW` 模式）。
5. PDF 使用 Android `PdfDocument`，压缩质量通过预压缩 JPEG 近似控制，不等于标准 PDF 图像压缩参数。
6. 本环境（无 JDK/Gradle/SDK）**无法执行编译验证**，代码为可直接导入 Android Studio 的完整工程源码；如编译报错，多为依赖版本/AAR 放置问题，按第 4 节检查。

---

## 6. 许可与致谢
- PaddleOCR / Paddle-Lite：Apache-2.0
- OpenCV：Apache-2.0
- paddleocr4android：见其仓库 LICENSE
- CameraX / AndroidX：Apache-2.0
