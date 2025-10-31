package com.example.empty

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.empty.databinding.ItemMediaBinding

/**
 * 媒体列表适配器
 */
class MediaAdapter(
    private val onItemClick: (MediaItem) -> Unit,
    private val onItemLongClick: (MediaItem) -> Unit
) : ListAdapter<MediaItem, MediaAdapter.MediaViewHolder>(MediaDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val binding = ItemMediaBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MediaViewHolder(binding, onItemClick, onItemLongClick)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class MediaViewHolder(
        private val binding: ItemMediaBinding,
        private val onItemClick: (MediaItem) -> Unit,
        private val onItemLongClick: (MediaItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: MediaItem) {
            // 加载缩略图
            Glide.with(binding.ivThumbnail.context)
                .load(item.uri)
                .centerCrop()
                .into(binding.ivThumbnail)

            // 显示视频播放图标
            binding.ivPlayIcon.visibility = if (item.isVideo) View.VISIBLE else View.GONE

            // 设置点击事件
            binding.root.setOnClickListener {
                onItemClick(item)
            }

            // 设置长按事件
            binding.root.setOnLongClickListener {
                onItemLongClick(item)
                true
            }
        }
    }

    class MediaDiffCallback : DiffUtil.ItemCallback<MediaItem>() {
        override fun areItemsTheSame(oldItem: MediaItem, newItem: MediaItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: MediaItem, newItem: MediaItem): Boolean {
            return oldItem == newItem
        }
    }
}
