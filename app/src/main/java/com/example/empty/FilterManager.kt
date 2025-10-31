package com.example.empty

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/**
 * 滤镜类型枚举
 */
enum class FilterType(val displayName: String) {
    NONE("原图"),
    GRAYSCALE("黑白"),
    SEPIA("怀旧"),
    COOL("冷色"),
    WARM("暖色"),
    HIGH_CONTRAST("高对比"),
    VINTAGE("复古"),
    INVERT("反色")
}

/**
 * 滤镜管理器
 * 提供各种滤镜效果的 ColorMatrix 和 Bitmap 处理
 */
object FilterManager {

    /**
     * 获取指定滤镜的 ColorMatrixColorFilter
     */
    fun getColorFilter(filterType: FilterType): ColorMatrixColorFilter? {
        val colorMatrix = getColorMatrix(filterType) ?: return null
        return ColorMatrixColorFilter(colorMatrix)
    }

    /**
     * 获取指定滤镜的 ColorMatrix
     */
    fun getColorMatrix(filterType: FilterType): ColorMatrix? {
        return when (filterType) {
            FilterType.NONE -> null
            FilterType.GRAYSCALE -> createGrayscaleMatrix()
            FilterType.SEPIA -> createSepiaMatrix()
            FilterType.COOL -> createCoolMatrix()
            FilterType.WARM -> createWarmMatrix()
            FilterType.HIGH_CONTRAST -> createHighContrastMatrix()
            FilterType.VINTAGE -> createVintageMatrix()
            FilterType.INVERT -> createInvertMatrix()
        }
    }

    /**
     * 应用滤镜到 Bitmap
     */
    fun applyFilter(source: Bitmap, filterType: FilterType): Bitmap {
        if (filterType == FilterType.NONE) {
            return source
        }

        val config = source.config ?: Bitmap.Config.ARGB_8888
        val result = Bitmap.createBitmap(source.width, source.height, config)
        val canvas = Canvas(result)
        val paint = Paint()

        getColorFilter(filterType)?.let {
            paint.colorFilter = it
        }

        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    // ==================== 滤镜实现 ====================

    /**
     * 黑白滤镜
     */
    private fun createGrayscaleMatrix(): ColorMatrix {
        return ColorMatrix().apply {
            setSaturation(0f) // 饱和度为0即黑白
        }
    }

    /**
     * 怀旧滤镜 (棕褐色调)
     */
    private fun createSepiaMatrix(): ColorMatrix {
        return ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * 冷色调滤镜 (增强蓝色)
     */
    private fun createCoolMatrix(): ColorMatrix {
        return ColorMatrix(
            floatArrayOf(
                0.9f, 0f, 0f, 0f, 0f,
                0f, 0.9f, 0f, 0f, 0f,
                0f, 0f, 1.2f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * 暖色调滤镜 (增强红橙色)
     */
    private fun createWarmMatrix(): ColorMatrix {
        return ColorMatrix(
            floatArrayOf(
                1.2f, 0f, 0f, 0f, 10f,
                0f, 1.1f, 0f, 0f, 10f,
                0f, 0f, 0.9f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * 高对比度滤镜
     */
    private fun createHighContrastMatrix(): ColorMatrix {
        val contrast = 1.5f
        val translate = (-.5f * contrast + .5f) * 255f
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * 复古滤镜 (降低饱和度 + 棕色调)
     */
    private fun createVintageMatrix(): ColorMatrix {
        val saturation = ColorMatrix().apply { setSaturation(0.7f) }
        val sepia = ColorMatrix(
            floatArrayOf(
                0.9f, 0.5f, 0.1f, 0f, 0f,
                0.3f, 0.8f, 0.1f, 0f, 0f,
                0.2f, 0.3f, 0.5f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        saturation.postConcat(sepia)
        return saturation
    }

    /**
     * 反色滤镜
     */
    private fun createInvertMatrix(): ColorMatrix {
        return ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}
