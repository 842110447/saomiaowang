# 已知限制与未实现项

## 功能缺口（对标汉王扫描王）
| 项 | 说明 | 建议实现方向 |
| --- | --- | --- |
| 证件扫描模式 | 未实现身份证/银行卡双页合并模板 | 新增 `IdCardModeFragment`，固定 85.6×53.98mm 比例框 + 正反面合成 |
| 水印添加 | 未实现 | 在 `PdfExporter` 绘制阶段叠加 `Canvas.drawText` 或图片水印，支持透明度 |
| 历史记录独立入口 | 目前文档列表即历史 | 如需按时间轴展示，给 `ScanDocument` 加标签/收藏字段 |
| 自动去除底色 / 手写保留开关 | 仅有 `REMOVE_SHADOW` 近似，无独立开关 | Lab 空间 L 通道背景估计；手写用连通域面积过滤 |

## 技术限制
1. **文档检测为传统 CV 而非深度学习**
   - Canny + 轮廓法依赖文档与背景有足够对比度。
   - 浅色纸张放在浅色桌面、反光、复杂纹理背景时可能检测失败，此时使用默认内缩框并手动拖四角。
   - 生产建议增加基于深度学习的文档检测模型（如 PaddleSeg / YOLO 文档检测）作为兜底。

2. **预览框坐标映射**
   - `QuadView` 采用「Analysis 与 Preview 均 4:3 + PreviewView FIT_CENTER」的简化换算。
   - 若修改 `setTargetAspectRatio` 或设备预览比例不同，框线可能偏移。正确做法是使用 CameraX 的预览坐标转换 API 做精确映射。

3. **OCR 语言与自信度**
   - 字典 `ppocr_keys_v1.txt` 覆盖中文+英文+数字+常见符号；不覆盖日文、韩文等。
   - 小字、艺术字、强反光、手写体识别率有限。
   - OCR 引擎在 Application 中异步初始化；未加载完成时点击识别会提示稍后重试。

4. **ABI 与设备**
   - Paddle-Lite 仅提供 arm64-v8a / armeabi-v7a `.so`，x86 模拟器大概率无法运行 OCR。请用真机测试。
   - OpenCV AAR 需包含对应 ABI 的 `libopencv_java4.so`。

5. **PDF 压缩质量**
   - Android `PdfDocument` 不暴露 JPEG 压缩参数，本项目通过先按 quality 重编码 JPEG 再绘制来近似控制体积，并非标准 PDF 压缩行为。

6. **性能与内存**
   - 每页增强后会保存 JPEG 到 `files/images/enhanced/`，长文档需自行实现清理策略。
   - 连续扫描大量高分辨率页时，建议降低 `maxSide` 或及时 `recycle()` Bitmap。

7. **构建验证**
   - 本次产出环境无 JDK/Gradle/Android SDK，**未做编译验证**。代码为完整工程源码，导入 Android Studio 后若出现编译错误，优先检查：
     - OpenCV AAR 是否已放入 `app/libs/`
     - OCR 模型与字典是否按 `docs/MODELS.md` 放置
     - Gradle/JDK 版本是否满足 README 第 4.1 节
