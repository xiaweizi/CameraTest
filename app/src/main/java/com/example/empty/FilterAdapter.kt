package com.example.empty

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
    private val onFilterSelected: (FilterType) -> Unit
) : RecyclerView.Adapter<FilterAdapter.FilterViewHolder>() {

    private var selectedPosition = 0
    private var sampleBitmap: Bitmap? = null

    init {
        // 创建示例图片用于滤镜预览
        sampleBitmap = createSampleBitmap()
    }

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

    private fun createSampleBitmap(): Bitmap {
        // 创建一个包含多种颜色的示例图片
        val size = 200
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()

        // 绘制彩色渐变
        val colors = intArrayOf(
            android.graphics.Color.RED,
            android.graphics.Color.YELLOW,
            android.graphics.Color.GREEN,
            android.graphics.Color.CYAN,
            android.graphics.Color.BLUE,
            android.graphics.Color.MAGENTA
        )

        val sectionHeight = size / colors.size
        for (i in colors.indices) {
            paint.color = colors[i]
            canvas.drawRect(
                0f,
                (i * sectionHeight).toFloat(),
                size.toFloat(),
                ((i + 1) * sectionHeight).toFloat(),
                paint
            )
        }

        return bitmap
    }

    fun release() {
        sampleBitmap?.recycle()
        sampleBitmap = null
    }

    inner class FilterViewHolder(
        private val binding: ItemFilterBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(filterType: FilterType, isSelected: Boolean) {
            // 设置滤镜名称
            binding.tvFilterName.text = filterType.displayName

            // 显示示例图片（暂时不应用滤镜效果，因为需要 OpenGL 离屏渲染）
            // TODO: 如果需要预览图也有滤镜效果，需要实现离屏 OpenGL 渲染
            sampleBitmap?.let { bitmap ->
                Glide.with(binding.ivFilterPreview.context)
                    .load(bitmap)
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
