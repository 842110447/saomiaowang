package com.scanmaster.app.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.scanmaster.app.R
import com.scanmaster.app.databinding.DialogNameBinding
import com.scanmaster.app.databinding.FragmentDocumentListBinding
import com.scanmaster.app.document.DocumentRepository
import kotlinx.coroutines.launch

/** 前端代码：文档列表页 */
class DocumentListFragment : Fragment(R.layout.fragment_document_list) {

    private var _binding: FragmentDocumentListBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: DocumentRepository
    private lateinit var adapter: DocumentAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentDocumentListBinding.bind(view)
        repository = DocumentRepository(requireContext())

        adapter = DocumentAdapter { doc ->
            val bundle = Bundle().apply { putLong("documentId", doc.id) }
            findNavController().navigate(R.id.action_doc_list_to_detail, bundle)
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        // Room DAO 返回 Flow，不是 LiveData：用 lifecycleScope 收集
        viewLifecycleOwner.lifecycleScope.launch {
            repository.allDocuments().collect { adapter.submitList(it) }
        }

        binding.fabNew.setOnClickListener { showNewDialog() }
    }

    private fun showNewDialog() {
        val dialogView = DialogNameBinding.inflate(layoutInflater)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.doc_new)
            .setView(dialogView.root)
            .setPositiveButton(R.string.ok) { _, _ ->
                val name = dialogView.editName.text?.toString().orEmpty()
                lifecycleScope.launch {
                    val id = repository.createDocument(name)
                    val bundle = Bundle().apply { putLong("documentId", id) }
                    findNavController().navigate(R.id.action_doc_list_to_detail, bundle)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
