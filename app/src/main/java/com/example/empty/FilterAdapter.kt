package com.example.empty

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.empty.databinding.ItemFilterBinding

/**
 * 滤镜选择器适配器
 */
class FilterAdapter(
    private val filters: List<FilterType>,
    private val sampleBitmap: Bitmap?,
    private val onFilterSelected: (FilterType) -> Unit
) : RecyclerView.Adapter<FilterAdapter.FilterViewHolder>() {

    private var selectedPosition = 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FilterViewHolder {
        val binding = ItemFilterBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FilterViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FilterViewHolder, position: Int) {
        holder.bind(filters[position], position == selectedPosition)
    }

    override fun getItemCount() = filters.size

    fun setSelectedFilter(filterType: FilterType) {
        val newPosition = filters.indexOf(filterType)
        if (newPosition != -1 && newPosition != selectedPosition) {
            val oldPosition = selectedPosition
            selectedPosition = newPosition
            notifyItemChanged(oldPosition)
            notifyItemChanged(selectedPosition)
        }
    }

    inner class FilterViewHolder(
        private val binding: ItemFilterBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(filterType: FilterType, isSelected: Boolean) {
            // 设置滤镜名称
            binding.tvFilterName.text = filterType.displayName

            // 应用滤镜到示例图片
            if (sampleBitmap != null) {
                val filteredBitmap = FilterManager.applyFilter(sampleBitmap, filterType)
                Glide.with(binding.ivFilterPreview.context)
                    .load(filteredBitmap)
                    .into(binding.ivFilterPreview)
            }

            // 选中状态
            binding.cardFilter.apply {
                if (isSelected) {
                    setCardBackgroundColor(context.getColor(android.R.color.holo_blue_light))
                } else {
                    setCardBackgroundColor(context.getColor(android.R.color.transparent))
                }
            }

            // 点击事件
            binding.root.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION && position != selectedPosition) {
                    val oldPosition = selectedPosition
                    selectedPosition = position
                    notifyItemChanged(oldPosition)
                    notifyItemChanged(selectedPosition)
                    onFilterSelected(filterType)
                }
            }
        }
    }
}
