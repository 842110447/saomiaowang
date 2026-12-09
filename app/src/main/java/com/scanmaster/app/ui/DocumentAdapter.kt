package com.scanmaster.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scanmaster.app.databinding.ItemDocumentBinding
import com.scanmaster.app.document.ScanDocument
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DocumentAdapter(
    private val onClick: (ScanDocument) -> Unit
) : ListAdapter<ScanDocument, DocumentAdapter.VH>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemDocumentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val binding: ItemDocumentBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(doc: ScanDocument) {
            binding.tvName.text = doc.name
            binding.tvMeta.text = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(doc.updatedAt))
            binding.root.setOnClickListener { onClick(doc) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ScanDocument>() {
        override fun areItemsTheSame(a: ScanDocument, b: ScanDocument) = a.id == b.id
        override fun areContentsTheSame(a: ScanDocument, b: ScanDocument) = a == b
    }
}
