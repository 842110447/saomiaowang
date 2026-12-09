package com.scanmaster.app.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.scanmaster.app.R
import com.scanmaster.app.databinding.FragmentDocumentDetailBinding
import com.scanmaster.app.document.DocumentRepository
import com.scanmaster.app.document.ScanPageEntity
import com.scanmaster.app.export.PdfExporter
import com.scanmaster.app.export.ShareHelper
import com.scanmaster.app.ocr.OcrEngineManager
import com.scanmaster.app.util.BitmapUtils
import com.scanmaster.app.util.ImageFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 前端代码：文档详情页（多页管理 + OCR + 导出） */
class DocumentDetailFragment : Fragment(R.layout.fragment_document_detail) {

    private var _binding: FragmentDocumentDetailBinding? = null
    private val binding get() = _binding!!
    private val vm: ScanViewModel by activityViewModels()
    private lateinit var repository: DocumentRepository
    private lateinit var adapter: PageAdapter
    private var docId: Long = 0L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentDocumentDetailBinding.bind(view)
        docId = arguments?.getLong("documentId", 0L) ?: 0L
        repository = DocumentRepository(requireContext())

        adapter = PageAdapter(object : PageAdapter.Callbacks {
            override fun onClick(page: ScanPageEntity) = runOcrOnPage(page)
            override fun onMove(page: ScanPageEntity, delta: Int) {
                lifecycleScope.launch { repository.movePage(docId, page.id, delta) }
            }
            override fun onRotate(page: ScanPageEntity) {
                lifecycleScope.launch { repository.rotatePage(page) }
            }
            override fun onDelete(page: ScanPageEntity) {
                lifecycleScope.launch { repository.deletePage(page) }
            }
        })
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
        // Room DAO 返回 Flow，不是 LiveData：用 lifecycleScope 收集
        viewLifecycleOwner.lifecycleScope.launch {
            repository.pagesOf(docId).collect { adapter.submitList(it) }
        }

        binding.btnAddPage.setOnClickListener {
            vm.clearSession()
            vm.setTargetDocument(docId)
            findNavController().navigate(R.id.cameraScanFragment)
        }
        binding.btnExportPdf.setOnClickListener {
            lifecycleScope.launch {
                val files = repository.getPagesOnce(docId).map {
                    File(it.enhancedPath ?: it.originalPath)
                }
                val out = File(ImageFileStore.exportDir(), "doc_${docId}_${System.currentTimeMillis()}.pdf")
                PdfExporter.export(files, out, 85)
                    .onSuccess { toast("已保存：${it.absolutePath}") }
                    .onFailure { toast("导出失败：${it.message}") }
            }
        }
        binding.btnShare.setOnClickListener {
            lifecycleScope.launch {
                val files = repository.getPagesOnce(docId).map {
                    File(it.enhancedPath ?: it.originalPath)
                }
                val out = File(ImageFileStore.exportDir(), "doc_${docId}_${System.currentTimeMillis()}.pdf")
                PdfExporter.export(files, out, 85).onSuccess { ShareHelper.sharePdf(requireContext(), it) }
                    .onFailure { toast("导出失败：${it.message}") }
            }
        }
    }

    /** 点击页面：本地 OCR 后跳转结果页 */
    private fun runOcrOnPage(page: ScanPageEntity) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val path = page.enhancedPath ?: page.originalPath
                val bitmap = BitmapUtils.decodeWithRotation(path, 2000)
                OcrEngineManager.recognize(bitmap).getOrNull()
            }
            if (result != null) {
                vm.setOcrResult(result)
                findNavController().navigate(R.id.action_detail_to_ocr)
            } else {
                toast("OCR 识别失败，请确认模型已加载")
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
