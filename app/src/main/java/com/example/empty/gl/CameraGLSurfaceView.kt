package com.example.empty.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import com.example.empty.FilterType

/**
 * 相机滤镜预览视图
 */
class CameraGLSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private val renderer: FilterRenderer

    private var surfaceTextureListener: ((SurfaceTexture) -> Unit)? = null

    init {
        // 设置 OpenGL ES 2.0
        setEGLContextClientVersion(2)

        // 创建渲染器
        renderer = FilterRenderer()

        // 设置渲染器
        setRenderer(renderer)

        // 设置渲染模式为按需渲染
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    /**
     * 设置 SurfaceTexture 准备好的监听器
     */
    fun setSurfaceTextureListener(listener: (SurfaceTexture) -> Unit) {
        surfaceTextureListener = listener
        renderer.setSurfaceTextureListener { surfaceTexture ->
            surfaceTextureListener?.invoke(surfaceTexture)
        }
    }

    /**
     * 获取 SurfaceTexture
     */
    fun getSurfaceTexture(): SurfaceTexture? {
        return renderer.getSurfaceTexture()
    }

    /**
     * 设置滤镜
     */
    fun setFilter(filterType: FilterType) {
        queueEvent {
            renderer.setFilter(filterType)
        }
        requestRender()
    }

    /**
     * 请求渲染
     */
    fun notifyFrameAvailable() {
        requestRender()
    }

    /**
     * 拍照 - 捕获当前帧
     */
    fun capturePhoto(callback: (Bitmap) -> Unit) {
        queueEvent {
            renderer.captureFrame(callback)
        }
        requestRender()
    }

    /**
     * 释放资源
     */
    fun release() {
        queueEvent {
            renderer.release()
        }
    }
}
