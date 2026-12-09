package com.scanmaster.app.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.scanmaster.app.R
import com.scanmaster.app.databinding.DialogExportBinding
import com.scanmaster.app.databinding.DialogNameBinding
import com.scanmaster.app.databinding.FragmentPreviewBinding
import com.scanmaster.app.document.DocumentRepository
import com.scanmaster.app.document.PendingPage
import com.scanmaster.app.export.ImageExporter
import com.scanmaster.app.export.PdfExporter
import com.scanmaster.app.export.ShareHelper
import com.scanmaster.app.image.EnhanceMode
import com.scanmaster.app.image.ImageAdjust
import com.scanmaster.app.image.ImageEnhancer
import com.scanmaster.app.image.PerspectiveCorrector
import com.scanmaster.app.util.BitmapUtils
import com.scanmaster.app.util.ImageFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.core.Mat
import java.io.File

/**
 * 前端代码：增强预览页。
 * 图像增强/透视矫正的实际计算在 [ImageEnhancer] / [PerspectiveCorrector]（本地 AI 推理部分）。
 */
class PreviewFragment : Fragment(R.layout.fragment_preview) {

    private var _binding: FragmentPreviewBinding? = null
    private val binding get() = _binding!!
    private val vm: ScanViewModel by activityViewModels()
    private lateinit var repository: DocumentRepository

    private var enhanceJob: Job? = null
    private val modeButtons by lazy {
        listOf(
            binding.btnModeOriginal to EnhanceMode.ORIGINAL,
            binding.btnModeGray to EnhanceMode.GRAY,
            binding.btnModeBw to EnhanceMode.BLACK_WHITE,
            binding.btnModeShadow to EnhanceMode.REMOVE_SHADOW,
            binding.btnModeBrighten to EnhanceMode.BRIGHTEN,
            binding.btnModeClean to EnhanceMode.CLEAN
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentPreviewBinding.bind(view)
        repository = DocumentRepository(requireContext())

        modeButtons.forEach { (button, mode) ->
            button.setOnClickListener {
                vm.setEnhance(
                    mode,
                    brightness(),
                    contrast(),
                    saturation()
                )
            }
        }
        listOf(binding.seekBrightness, binding.seekContrast, binding.seekSaturation).forEach { seek ->
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    vm.setEnhance(currentMode(), brightness(), contrast(), saturation())
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        binding.btnOcr.setOnClickListener {
            findNavController().navigate(R.id.action_preview_to_ocr)
        }
        binding.btnAddPage.setOnClickListener {
            // 返回相机页继续连拍，已拍页面保存在共享 ViewModel 中
            findNavController().popBackStack()
        }
        binding.btnSaveDoc.setOnClickListener { showSaveDialog() }
        binding.btnExport.setOnClickListener { showExportDialog() }

        vm.pendingPages.observe(viewLifecycleOwner) { renderPage() }
        vm.currentIndex.observe(viewLifecycleOwner) { syncSeekBars(); renderPage() }
    }

    /** 根据当前页参数执行透视矫正 + 增强，结果落盘到 enhanced 目录 */
    private fun renderPage() {
        val pages = vm.pendingPages.value.orEmpty()
        val index = vm.currentIndex.value ?: 0
        val page = pages.getOrNull(index) ?: return
        binding.tvPageIndicator.text = "第 ${index + 1} / ${pages.size} 页"

        modeButtons.forEach { (button, mode) ->
            button.setBackgroundColor(
                resources.getColor(
                    if (mode == page.enhanceMode) R.color.purple_500 else R.color.gray_700,
                    null
                )
            )
        }
        syncSeekBars()

        enhanceJob?.cancel()
        enhanceJob = viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Default) {
            val source = BitmapUtils.decodeWithRotation(page.originalPath, 2200)
            val mat = BitmapUtils.toMat(source)
            var rectified: Mat? = null
            var cropped: Mat? = null
            var enhanced: Mat? = null
            try {
                val input = if (page.quad != null && page.analysisWidth > 0) {
                    rectified = PerspectiveCorrector.rectify(
                        mat, page.quad!!, page.analysisWidth, page.analysisHeight
                    )
                    cropped = PerspectiveCorrector.autoCrop(rectified!!)
                    cropped!!
                } else {
                    mat
                }
                enhanced = ImageEnhancer.enhance(
                    input,
                    page.enhanceMode,
                    ImageAdjust(page.brightness, page.contrast, page.saturation)
                )
                val bitmap = BitmapUtils.toBitmap(enhanced!!)
                BitmapUtils.saveJpeg(bitmap, ImageFileStore.enhancedFile(page.id), 92)
                withContext(Dispatchers.Main) {
                    if (_binding != null) binding.imageView.setImageBitmap(bitmap)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (_binding != null) {
                        Toast.makeText(requireContext(), "增强失败：${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                enhanced?.release()
                cropped?.release()
                rectified?.release()
                mat.release()
            }
        }
    }

    private fun showSaveDialog() {
        val pages = vm.pendingPages.value.orEmpty()
        if (pages.isEmpty()) return
        val dialogView = DialogNameBinding.inflate(layoutInflater)
        AlertDialog.Builder(requireContext())
            .setTitle("保存为文档")
            .setView(dialogView.root)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = dialogView.editName.text?.toString().orEmpty()
                viewLifecycleOwner.lifecycleScope.launch {
                    val existing = vm.consumeTargetDocument()
                    val docId = existing ?: repository.createDocument(name)
                    val toSave = pages.map {
                        it.copy(
                            enhancedPath = ImageFileStore.enhancedFile(it.id)
                                .takeIf { f -> f.exists() }?.absolutePath
                        )
                    }
                    repository.addPages(docId, toSave)
                    vm.markSaved(docId)
                    vm.clearSession()
                    val bundle = Bundle().apply { putLong("documentId", docId) }
                    findNavController().navigate(R.id.action_preview_to_detail, bundle)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showExportDialog() {
        val pages = vm.pendingPages.value.orEmpty()
        if (pages.isEmpty()) return
        val bindingDlg = DialogExportBinding.inflate(layoutInflater)
        var quality = 85
        bindingDlg.seekQuality.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                quality = p
                bindingDlg.tvQuality.text = getString(R.string.export_quality, p)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        val dialog = AlertDialog.Builder(requireContext()).setView(bindingDlg.root).show()

        val files: List<File> = pages.map {
            ImageFileStore.enhancedFile(it.id).takeIf { f -> f.exists() }
                ?: File(it.originalPath)
        }

        bindingDlg.btnPdf.setOnClickListener {
            dialog.dismiss()
            viewLifecycleOwner.lifecycleScope.launch {
                val out = File(ImageFileStore.exportDir(), "scan_${System.currentTimeMillis()}.pdf")
                PdfExporter.export(files, out, quality)
                    .onSuccess { toastSaved(it) }
                    .onFailure { toastError(it) }
            }
        }
        bindingDlg.btnImages.setOnClickListener {
            dialog.dismiss()
            viewLifecycleOwner.lifecycleScope.launch {
                val out = File(ImageFileStore.exportDir(), "scan_${System.currentTimeMillis()}.zip")
                ImageExporter.exportZip(files, out, quality)
                    .onSuccess { toastSaved(it) }
                    .onFailure { toastError(it) }
            }
        }
        bindingDlg.btnShare.setOnClickListener {
            dialog.dismiss()
            viewLifecycleOwner.lifecycleScope.launch {
                val out = File(ImageFileStore.exportDir(), "scan_${System.currentTimeMillis()}.pdf")
                PdfExporter.export(files, out, quality).onSuccess {
                    ShareHelper.sharePdf(requireContext(), it)
                }.onFailure { toastError(it) }
            }
        }
    }

    private fun toastSaved(file: File) {
        Toast.makeText(requireContext(), getString(R.string.export_saved, file.absolutePath), Toast.LENGTH_LONG).show()
    }

    private fun toastError(e: Throwable) {
        Toast.makeText(requireContext(), "导出失败：${e.message}", Toast.LENGTH_LONG).show()
    }

    private fun currentMode(): EnhanceMode =
        vm.pendingPages.value?.getOrNull(vm.currentIndex.value ?: 0)?.enhanceMode
            ?: EnhanceMode.ORIGINAL

    private fun brightness(): Float = binding.seekBrightness.progress - 100f
    private fun contrast(): Float = binding.seekContrast.progress / 100f
    private fun saturation(): Float = binding.seekSaturation.progress / 100f

    private fun syncSeekBars() {
        if (_binding == null) return
        val page = vm.pendingPages.value?.getOrNull(vm.currentIndex.value ?: 0) ?: return
        binding.seekBrightness.progress = (page.brightness + 100).toInt().coerceIn(0, 200)
        binding.seekContrast.progress = (page.contrast * 100).toInt().coerceIn(0, 200)
        binding.seekSaturation.progress = (page.saturation * 100).toInt().coerceIn(0, 200)
    }

    override fun onDestroyView() {
        enhanceJob?.cancel()
        _binding = null
        super.onDestroyView()
    }
}
