package com.example.empty

import com.example.empty.gl.ShaderCode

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
 * 基于 OpenGL ES 实现实时滤镜效果
 */
object FilterManager {

    /**
     * 获取指定滤镜的片段着色器代码
     */
    fun getFragmentShader(filterType: FilterType): String {
        return when (filterType) {
            FilterType.NONE -> ShaderCode.FRAGMENT_SHADER_NONE
            FilterType.GRAYSCALE -> ShaderCode.FRAGMENT_SHADER_GRAYSCALE
            FilterType.SEPIA -> ShaderCode.FRAGMENT_SHADER_SEPIA
            FilterType.COOL -> ShaderCode.FRAGMENT_SHADER_COOL
            FilterType.WARM -> ShaderCode.FRAGMENT_SHADER_WARM
            FilterType.HIGH_CONTRAST -> ShaderCode.FRAGMENT_SHADER_HIGH_CONTRAST
            FilterType.VINTAGE -> ShaderCode.FRAGMENT_SHADER_VINTAGE
            FilterType.INVERT -> ShaderCode.FRAGMENT_SHADER_INVERT
        }
    }

    /**
     * 获取所有滤镜类型
     */
    fun getAllFilters(): List<FilterType> {
        return FilterType.entries
    }
}
