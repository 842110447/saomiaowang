# 模型下载与放置

## 一、OCR 模型（必须）

本项目使用 `paddleocr4android v1.1.1` 封装的 **Paddle-Lite v2.10** 模型，配置见 `ocr/PaddleOcrEngine.kt`：

```kotlin
modelPath         = "models/ch_PP-OCRv2"
labelPath         = "labels/ppocr_keys_v1.txt"
detModelFilename  = "det_db.nb"
recModelFilename  = "rec_crnn.nb"
clsModelFilename  = "cls.nb"
```

### 获取方式 A（推荐，最省事）
```bash
git clone https://github.com/equationl/paddleocr4android.git
# 复制模型目录
cp -r paddleocr4android/app/src/main/assets/models/ch_PP-OCRv2 \
      ScanMaster/app/src/main/assets/models/
```
该目录包含：
- `det_db.nb`（文本检测）
- `rec_crnn.nb`（文本识别）
- `cls.nb`（方向分类）

### 获取方式 B（PaddleOCR 官方直链）
PaddleOCR 官方 `.nb` 模型（Paddle-Lite 版本）：

| 模型 | 直链 |
| --- | --- |
| 检测 v1.1 | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_det_opt.nb> |
| 方向分类 v1.1 | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_cls_opt.nb> |
| 识别 v1.1 | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_rec_opt.nb> |
| 检测 slim v1.1（3.5M 全套） | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_det_prune_opt.nb> |
| 识别 slim v1.1 | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_rec_quant_opt.nb> |
| 方向分类 slim v1.1 | <https://paddleocr.bj.bcebos.com/20-09-22/mobile/lite/ch_ppocr_mobile_v1.1_cls_quant_opt.nb> |

> 注意：v1.1.1 封装要求 **Paddle-Lite v2.10 模型**。若加载时报错
> `kernel for 'io_copy' is not supported`，请换用 `...-OpenCL` 版本依赖，或使用仓库自带的 ch_PP-OCRv2 模型。

### 字典
中文+英文：`ppocr_keys_v1.txt`
- 直链：<https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/release/2.5/ppocr/utils/ppocr_keys_v1.txt>
- 放到 `app/src/main/assets/labels/ppocr_keys_v1.txt`
- 英文专用字典：`ic15_dict.txt`（同目录 `ppocr/utils/dict/` 下）

### 最终目录
```
app/src/main/assets/
├── models/
│   └── ch_PP-OCRv2/
│       ├── det_db.nb
│       ├── rec_crnn.nb
│       └── cls.nb
└── labels/
    └── ppocr_keys_v1.txt
```

> 这些是训练好的开源模型，本项目**没有训练任何模型**，只做集成与调用。
> 生产环境建议改为首次启动时下载模型到 `filesDir`，避免 APK 体积过大（模型约 8~20MB）。

## 二、文档检测模型
**不需要模型文件**。使用 OpenCV 的 Canny + 轮廓分析，见 `camera/DocumentDetector.kt`。
OpenCV 原生库 `.so` 来自手动放入的 AAR。
