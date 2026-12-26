package com.aminsambung.afile

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class FileAdapter(
    private val onClick: (FileEntry) -> Unit,
    private val onSelect: (FileEntry) -> Unit
) : RecyclerView.Adapter<FileAdapter.VH>() {

    private var items: List<FileEntry> = emptyList()
    var selectedPath: String? = null

    fun submitList(newItems: List<FileEntry>) {
        items = newItems
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val root: View = v.findViewById(R.id.itemRoot)
        val icon: TextView = v.findViewById(R.id.tvIcon)
        val name: TextView = v.findViewById(R.id.tvName)
        val meta: TextView = v.findViewById(R.id.tvMeta)
        val path: TextView = v.findViewById(R.id.tvPath)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false)
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.name.text = item.name
        holder.path.text = item.path
        holder.icon.text = if (item.isDir) "📁" else "📄"
        holder.meta.text = if (item.isDir) {
            "📂 ${item.childDirs}   📄 ${item.childFiles}"
        } else {
            formatSize(item.size)
        }

        val isSelected = item.path == selectedPath
        val bg = GradientDrawable().apply {
            setColor(if (isSelected) Color.parseColor("#2A2A2A") else Color.TRANSPARENT)
            if (isSelected) {
                setStroke(4, Color.parseColor("#FF8C00"))
            }
        }
        holder.root.background = bg

        holder.root.setOnClickListener {
            selectedPath = item.path
            onSelect(item)
            notifyDataSetChanged()
            if (item.isDir) onClick(item)
        }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }
}
