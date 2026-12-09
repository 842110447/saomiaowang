package com.scanmaster.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.scanmaster.app.R
import com.scanmaster.app.databinding.FragmentOcrResultBinding
import com.scanmaster.app.ocr.OcrEngineManager
import com.scanmaster.app.util.BitmapUtils
import com.scanmaster.app.util.ImageFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 前端代码：OCR 结果页（复制 / 编辑 / 搜索 / 保存 TXT） */
class OcrResultFragment : Fragment(R.layout.fragment_ocr_result) {

    private var _binding: FragmentOcrResultBinding? = null
    private val binding get() = _binding!!
    private val vm: ScanViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentOcrResultBinding.bind(view)
        binding.tvInfo.text = "引擎：${OcrEngineManager.engineName()}｜识别中…"

        lifecycleScope.launch {
            val result = vm.ocrResult.value ?: runOcr()
            withContext(Dispatchers.Main) {
                if (_binding == null) return@withContext
                if (result == null) {
                    binding.editText.setText("")
                    binding.tvInfo.text = getString(R.string.ocr_empty)
                    return@withContext
                }
                binding.editText.setText(result.fullText.ifEmpty { result.lines.joinToString("\n") { it.text } })
                binding.tvInfo.text = "引擎：${OcrEngineManager.engineName()}｜" +
                    "文本块 ${result.lines.size}｜耗时 ${result.inferenceInfo} ms"
                vm.setOcrResult(result)
            }
        }

        binding.btnCopy.setOnClickListener {
            val text = binding.editText.text.toString()
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("OCR", text))
            Toast.makeText(requireContext(), R.string.ocr_copied, Toast.LENGTH_SHORT).show()
        }

        binding.btnSearch.setOnClickListener {
            val keyword = binding.editSearch.text?.toString().orEmpty()
            val content = binding.editText.text.toString()
            if (keyword.isBlank()) return@setOnClickListener
            val index = content.indexOf(keyword, ignoreCase = true)
            if (index >= 0) {
                binding.editText.setSelection(index, index + keyword.length)
                binding.editText.requestFocus()
                Toast.makeText(requireContext(), "找到：第 ${index + 1} 个字符", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "未找到", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnSaveTxt.setOnClickListener {
            val text = binding.editText.text.toString()
            lifecycleScope.launch(Dispatchers.IO) {
                val file = File(ImageFileStore.exportDir(), "ocr_${System.currentTimeMillis()}.txt")
                file.writeText(text)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.export_saved, file.absolutePath),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /** 本地 OCR 推理 */
    private suspend fun runOcr() = withContext(Dispatchers.IO) {
        val page = vm.pendingPages.value?.getOrNull(vm.currentIndex.value ?: 0)
        if (page == null) {
            null
        } else {
            val path = ImageFileStore.enhancedFile(page.id).takeIf { it.exists() }?.absolutePath
                ?: page.originalPath
            val bitmap = BitmapUtils.decodeWithRotation(path, 2000)
            OcrEngineManager.recognize(bitmap).getOrNull()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
