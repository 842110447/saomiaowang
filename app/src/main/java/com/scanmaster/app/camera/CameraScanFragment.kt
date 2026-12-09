package com.scanmaster.app.camera

import android.Manifest
import android.content.Context
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.scanmaster.app.R
import com.scanmaster.app.databinding.FragmentCameraScanBinding
import com.scanmaster.app.document.PendingPage
import com.scanmaster.app.ui.ScanViewModel
import com.scanmaster.app.util.BitmapUtils
import com.scanmaster.app.util.ImageFileStore
import org.opencv.core.CvType
import org.opencv.core.Mat
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 前端代码：相机扫描页。
 *
 * 本地 AI 推理部分在 [DocumentDetector]（OpenCV 文档检测），
 * 本类只负责 CameraX 生命周期、UI 交互与结果分发。
 */
class CameraScanFragment : Fragment(R.layout.fragment_camera_scan) {

    private var _binding: FragmentCameraScanBinding? = null
    private val binding get() = _binding!!

    private val vm: ScanViewModel by activityViewModels()

    private lateinit var cameraProvider: ProcessCameraProvider
    private lateinit var imageCapture: ImageCapture
    private var analysisExecutor: ExecutorService? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var batchMode = false

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else Toast.makeText(requireContext(), R.string.camera_permission_denied, Toast.LENGTH_LONG).show()
    }

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val bytes = try {
            requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            Log.w(TAG, "读取相册图片失败", e)
            null
        } ?: return@registerForActivityResult

        val pageId = ImageFileStore.newPageId()
        val file = ImageFileStore.originalFile(pageId)
        try {
            file.writeBytes(bytes)
            val bitmap = BitmapUtils.decodeWithRotation(file.absolutePath, 1600)
            val gray = BitmapUtils.toGrayMat(bitmap)
            val quad = DocumentDetector.detect(gray)
            gray.release()
            vm.addPage(
                PendingPage(
                    id = pageId,
                    originalPath = file.absolutePath,
                    quad = quad,
                    analysisWidth = bitmap.width,
                    analysisHeight = bitmap.height
                )
            )
            findNavController().navigate(R.id.action_scan_to_preview)
        } catch (e: Exception) {
            Log.w(TAG, "相册导入处理失败", e)
            Toast.makeText(requireContext(), "相册导入失败，请重试", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: android.os.Bundle?) {
        _binding = FragmentCameraScanBinding.bind(view)
        binding.previewView.scaleType = PreviewView.ScaleType.FIT_CENTER

        binding.btnShutter.setOnClickListener { capture() }
        binding.btnGallery.setOnClickListener { pickImage.launch("image/*") }
        binding.btnBatchMode.setOnClickListener {
            batchMode = !batchMode
            binding.btnBatchMode.text = getString(
                if (batchMode) R.string.btn_batch_mode_on else R.string.btn_batch_mode
            )
        }
        binding.btnNext.setOnClickListener {
            if (vm.pendingPages.value.isNullOrEmpty()) {
                Toast.makeText(requireContext(), "请先拍照", Toast.LENGTH_SHORT).show()
            } else {
                findNavController().navigate(R.id.action_scan_to_preview)
            }
        }
        binding.btnDocuments.setOnClickListener {
            vm.clearSession()
            findNavController().navigate(R.id.action_scan_to_doc_list)
        }

        if (ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.CAMERA
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val executor = Executors.newSingleThreadExecutor().also { analysisExecutor = it }
        val providerFuture = ProcessCameraProvider.getInstance(requireContext())
        providerFuture.addListener({
            try {
                cameraProvider = providerFuture.get()
                val rotation = binding.previewView.display?.rotation ?: 0

                val preview = Preview.Builder()
                    .setTargetRotation(rotation)
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .build()
                    .also { it.setSurfaceProvider(binding.previewView.surfaceProvider) }

                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setTargetRotation(rotation)
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setTargetRotation(rotation)
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor) { proxy -> analyzeFrame(proxy) } }

                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                    preview, imageCapture, analysis
                )
            } catch (e: Exception) {
                Log.w(TAG, "相机启动失败", e)
                Toast.makeText(requireContext(), "相机启动失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    /** 在后台线程分析每一帧：本地 OpenCV 文档检测 */
    private fun analyzeFrame(proxy: ImageProxy) {
        val w = proxy.width
        val h = proxy.height
        try {
            if (binding.quadView.isDragging) return
            val gray = proxy.toGrayMat()
            val detected = DocumentDetector.detect(gray)
            gray.release()

            mainHandler.post {
                if (_binding == null) return@post
                binding.quadView.imageWidth = w
                binding.quadView.imageHeight = h
                val current = binding.quadView.quad
                when {
                    detected != null && current == null -> binding.quadView.quad = detected
                    detected != null -> smoothUpdate(current!!, detected)
                    current == null -> binding.quadView.quad = Quadrilateral.inset(w, h)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "帧检测失败", e)
        } finally {
            proxy.close()
        }
    }

    /** 检测结果做插值平滑，避免框线抖动 */
    private fun smoothUpdate(old: Quadrilateral, new: Quadrilateral) {
        val alpha = 0.35f
        fun lerp(a: PointF, b: PointF) = PointF(
            a.x + (b.x - a.x) * alpha,
            a.y + (b.y - a.y) * alpha
        )
        binding.quadView.quad = Quadrilateral(
            lerp(old.lt, new.lt), lerp(old.rt, new.rt),
            lerp(old.rb, new.rb), lerp(old.lb, new.lb)
        )
    }

    private fun capture() {
        if (!::imageCapture.isInitialized) {
            Toast.makeText(requireContext(), "相机尚未就绪", Toast.LENGTH_SHORT).show()
            return
        }
        val pageId = ImageFileStore.newPageId()
        val file = ImageFileStore.originalFile(pageId)
        val quad = binding.quadView.quad
        val analysisW = binding.quadView.imageWidth
        val analysisH = binding.quadView.imageHeight

        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        imageCapture.takePicture(
            options,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    vm.addPage(
                        PendingPage(
                            id = pageId,
                            originalPath = file.absolutePath,
                            quad = quad,
                            analysisWidth = analysisW,
                            analysisHeight = analysisH
                        )
                    )
                    if (batchMode) {
                        Toast.makeText(requireContext(), "已添加第 ${vm.pendingPages.value?.size} 页", Toast.LENGTH_SHORT).show()
                        binding.quadView.quad = null
                    } else {
                        findNavController().navigate(R.id.action_scan_to_preview)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.w(TAG, "拍照失败", exception)
                    Toast.makeText(requireContext(), "拍照失败：${exception.message}", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    /** 取相机 Y 平面构造灰度 Mat（避免 YUV->RGB 转换开销） */
    private fun ImageProxy.toGrayMat(): Mat {
        val plane = planes[0]
        val buffer = plane.buffer
        buffer.rewind()
        // PlaneProxy 没有 width/height，取 ImageProxy 整体尺寸
        val w = width
        val h = height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val bytes = ByteArray(w * h)
        if (pixelStride == 1 && rowStride == w) {
            buffer.get(bytes)
        } else {
            val row = ByteArray(rowStride)
            for (y in 0 until h) {
                buffer.get(row)
                for (x in 0 until w) bytes[y * w + x] = row[x * pixelStride]
            }
        }
        return Mat(h, w, CvType.CV_8UC1).apply { put(0, 0, bytes) }
    }

    override fun onDestroyView() {
        if (::cameraProvider.isInitialized) cameraProvider.unbindAll()
        analysisExecutor?.shutdown()
        analysisExecutor = null
        mainHandler.removeCallbacksAndMessages(null)
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "CameraScan"
    }
}
