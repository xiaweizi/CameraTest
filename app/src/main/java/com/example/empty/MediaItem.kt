package com.example.empty

import android.net.Uri

/**
 * 媒体文件数据类
 */
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val dateAdded: Long,
    val isVideo: Boolean
)
