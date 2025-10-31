package com.example.empty

import android.app.Dialog
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.bumptech.glide.Glide
import com.example.empty.databinding.ActivityGalleryBinding
import com.example.empty.databinding.DialogMediaPreviewBinding

/**
 * 相册 Activity
 * 展示 DCIM/Camera 目录下的照片和视频
 */
class GalleryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGalleryBinding
    private lateinit var adapter: MediaAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        title = getString(R.string.gallery_title)

        setupRecyclerView()
        loadMedia()
    }

    private fun setupRecyclerView() {
        adapter = MediaAdapter(
            onItemClick = { mediaItem ->
                showMediaPreview(mediaItem)
            },
            onItemLongClick = { mediaItem ->
                showDeleteDialog(mediaItem)
            }
        )

        binding.recyclerView.apply {
            layoutManager = GridLayoutManager(this@GalleryActivity, 3)
            adapter = this@GalleryActivity.adapter
        }
    }

    private fun loadMedia() {
        val mediaItems = mutableListOf<MediaItem>()

        // 查询图片
        mediaItems.addAll(queryMediaStore(isVideo = false))

        // 查询视频
        mediaItems.addAll(queryMediaStore(isVideo = true))

        // 按日期倒序排序
        mediaItems.sortByDescending { it.dateAdded }

        if (mediaItems.isEmpty()) {
            binding.tvEmpty.visibility = View.VISIBLE
            binding.recyclerView.visibility = View.GONE
        } else {
            binding.tvEmpty.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
            adapter.submitList(mediaItems)
        }
    }

    private fun queryMediaStore(isVideo: Boolean): List<MediaItem> {
        val mediaItems = mutableListOf<MediaItem>()

        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.RELATIVE_PATH
        )

        // 过滤 DCIM/Camera 目录
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%DCIM/Camera%")

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        val cursor: Cursor? = contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )

        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeTypeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val dateColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)

            while (it.moveToNext()) {
                val id = it.getLong(idColumn)
                val name = it.getString(nameColumn)
                val mimeType = it.getString(mimeTypeColumn)
                val dateAdded = it.getLong(dateColumn)

                val uri = android.net.Uri.withAppendedPath(collection, id.toString())

                mediaItems.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = name,
                        mimeType = mimeType,
                        dateAdded = dateAdded,
                        isVideo = isVideo
                    )
                )
            }
        }

        Log.d(TAG, "查询到 ${mediaItems.size} 个${if (isVideo) "视频" else "图片"}")
        return mediaItems
    }

    private fun showMediaPreview(mediaItem: MediaItem) {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val dialogBinding = DialogMediaPreviewBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        // 设置窗口全屏
        dialog.window?.apply {
            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
        }

        if (mediaItem.isVideo) {
            // 显示视频
            dialogBinding.ivPreview.visibility = View.GONE
            dialogBinding.videoView.visibility = View.VISIBLE

            dialogBinding.videoView.setVideoURI(mediaItem.uri)
            dialogBinding.videoView.setOnPreparedListener { mp ->
                mp.isLooping = true
                dialogBinding.videoView.start()
            }
        } else {
            // 显示图片
            dialogBinding.ivPreview.visibility = View.VISIBLE
            dialogBinding.videoView.visibility = View.GONE

            Glide.with(this)
                .load(mediaItem.uri)
                .into(dialogBinding.ivPreview)
        }

        dialogBinding.btnClose.setOnClickListener {
            if (mediaItem.isVideo) {
                dialogBinding.videoView.stopPlayback()
            }
            dialog.dismiss()
        }

        dialog.setOnDismissListener {
            if (mediaItem.isVideo) {
                dialogBinding.videoView.stopPlayback()
            }
        }

        dialog.show()
    }

    private fun showDeleteDialog(mediaItem: MediaItem) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_media)
            .setMessage(R.string.delete_confirm)
            .setPositiveButton(R.string.delete_media) { _, _ ->
                deleteMedia(mediaItem)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteMedia(mediaItem: MediaItem) {
        try {
            val deletedRows = contentResolver.delete(mediaItem.uri, null, null)
            if (deletedRows > 0) {
                android.widget.Toast.makeText(this, R.string.delete_success, android.widget.Toast.LENGTH_SHORT).show()
                // 重新加载媒体列表
                loadMedia()
                Log.d(TAG, "删除成功: ${mediaItem.uri}")
            } else {
                android.widget.Toast.makeText(this, R.string.delete_failed, android.widget.Toast.LENGTH_SHORT).show()
                Log.e(TAG, "删除失败: 没有删除任何行")
            }
        } catch (e: SecurityException) {
            // Android 11+ 需要用户授权删除
            Log.e(TAG, "删除失败: 需要用户授权", e)
            android.widget.Toast.makeText(this, R.string.delete_failed, android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "删除失败", e)
            android.widget.Toast.makeText(this, R.string.delete_failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val TAG = "GalleryActivity"
    }
}
