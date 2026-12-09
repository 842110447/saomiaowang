package com.scanmaster.app.ui

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scanmaster.app.databinding.ItemPageBinding
import com.scanmaster.app.document.ScanPageEntity
import java.io.File

class PageAdapter(
    private val callbacks: Callbacks
) : ListAdapter<ScanPageEntity, PageAdapter.VH>(Diff) {

    interface Callbacks {
        fun onClick(page: ScanPageEntity)
        fun onMove(page: ScanPageEntity, delta: Int)
        fun onRotate(page: ScanPageEntity)
        fun onDelete(page: ScanPageEntity)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemPageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position), position)

    inner class VH(private val binding: ItemPageBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(page: ScanPageEntity, position: Int) {
            binding.tvPageNo.text = "${position + 1}"
            val path = page.enhancedPath ?: page.originalPath
            val bitmap = BitmapFactory.decodeFile(path)
            binding.imageThumb.setImageBitmap(bitmap)
            binding.root.setOnClickListener { callbacks.onClick(page) }
            binding.btnUp.setOnClickListener { callbacks.onMove(page, -1) }
            binding.btnDown.setOnClickListener { callbacks.onMove(page, 1) }
            binding.btnRotate.setOnClickListener { callbacks.onRotate(page) }
            binding.btnDelete.setOnClickListener { callbacks.onDelete(page) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ScanPageEntity>() {
        override fun areItemsTheSame(a: ScanPageEntity, b: ScanPageEntity) = a.id == b.id
        override fun areContentsTheSame(a: ScanPageEntity, b: ScanPageEntity) = a == b
    }
}
