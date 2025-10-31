package com.example.empty.video

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.util.Log
import android.view.Surface
import com.example.empty.FilterType
import com.example.empty.gl.GLUtil
import com.example.empty.gl.ShaderCode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * 离屏渲染器
 * 用于将相机纹理 + 滤镜渲染到编码器的 Surface
 */
class OffscreenRenderer(
    private val width: Int,
    private val height: Int,
    private val sharedContext: EGLContext? = null
) {
    private val TAG = "OffscreenRenderer"

    // EGL 相关
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    // OpenGL 相关
    private var cameraTextureId = 0
    private val programs = mutableMapOf<FilterType, Int>()
    private var currentFilter = FilterType.NONE

    // 顶点数据
    private val vertexCoords = floatArrayOf(
        -1.0f, -1.0f,
        1.0f, -1.0f,
        -1.0f, 1.0f,
        1.0f, 1.0f
    )

    private val textureCoords = floatArrayOf(
        1.0f, 0.0f,  // 旋转90度
        1.0f, 1.0f,
        0.0f, 0.0f,
        0.0f, 1.0f
    )

    private var vertexBuffer: FloatBuffer
    private var textureBuffer: FloatBuffer

    private val transformMatrix = FloatArray(16)

    init {
        vertexBuffer = ByteBuffer.allocateDirect(vertexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertexCoords)
        vertexBuffer.position(0)

        textureBuffer = ByteBuffer.allocateDirect(textureCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(textureCoords)
        textureBuffer.position(0)
    }

    /**
     * 准备离屏渲染环境
     */
    fun prepare(surface: Surface) {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            throw RuntimeException("unable to get EGL14 display")
        }

        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            throw RuntimeException("unable to initialize EGL14")
        }

        // 配置 EGL
        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )

        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(
                eglDisplay, attribList, 0, configs, 0, configs.size,
                numConfigs, 0
            )
        ) {
            throw RuntimeException("unable to find RGB888+recordable ES2 EGL config")
        }

        // 创建 EGL Context
        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )

        eglContext = EGL14.eglCreateContext(
            eglDisplay, configs[0],
            sharedContext ?: EGL14.EGL_NO_CONTEXT,
            contextAttribs, 0
        )

        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            throw RuntimeException("Failed to create EGL context")
        }

        // 创建 Window Surface
        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(
            eglDisplay, configs[0], surface,
            surfaceAttribs, 0
        )

        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            throw RuntimeException("Failed to create EGL surface")
        }

        // 设置当前上下文
        makeCurrent()

        // 初始化 OpenGL 资源
        GLES20.glViewport(0, 0, width, height)
        cameraTextureId = createCameraTexture()
        initFilterPrograms()

        Log.d(TAG, "OffscreenRenderer prepared")
    }

    private fun makeCurrent() {
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw RuntimeException("eglMakeCurrent failed")
        }
    }

    /**
     * 设置滤镜
     */
    fun setFilter(filterType: FilterType) {
        currentFilter = filterType
    }

    /**
     * 渲染一帧
     */
    fun drawFrame(surfaceTexture: SurfaceTexture, presentationTimeNs: Long) {
        makeCurrent()

        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(transformMatrix)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val program = programs[currentFilter] ?: programs[FilterType.NONE]!!
        GLES20.glUseProgram(program)

        val aPositionLocation = GLES20.glGetAttribLocation(program, "aPosition")
        val aTextureCoordLocation = GLES20.glGetAttribLocation(program, "aTextureCoord")
        val sTextureLocation = GLES20.glGetUniformLocation(program, "sTexture")

        GLES20.glEnableVertexAttribArray(aPositionLocation)
        GLES20.glEnableVertexAttribArray(aTextureCoordLocation)

        GLES20.glVertexAttribPointer(aPositionLocation, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
        GLES20.glVertexAttribPointer(aTextureCoordLocation, 2, GLES20.GL_FLOAT, false, 0, textureBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId)
        GLES20.glUniform1i(sTextureLocation, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPositionLocation)
        GLES20.glDisableVertexAttribArray(aTextureCoordLocation)

        // 设置时间戳并交换缓冲区
        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeNs)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    /**
     * 获取相机纹理 ID
     */
    fun getCameraTextureId(): Int = cameraTextureId

    private fun createCameraTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)

        val textureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        return textureId
    }

    private fun initFilterPrograms() {
        programs[FilterType.NONE] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_NONE
        )

        programs[FilterType.GRAYSCALE] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_GRAYSCALE
        )

        programs[FilterType.SEPIA] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_SEPIA
        )

        programs[FilterType.COOL] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_COOL
        )

        programs[FilterType.WARM] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_WARM
        )

        programs[FilterType.HIGH_CONTRAST] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_HIGH_CONTRAST
        )

        programs[FilterType.VINTAGE] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_VINTAGE
        )

        programs[FilterType.INVERT] = GLUtil.createProgram(
            ShaderCode.VERTEX_SHADER,
            ShaderCode.FRAGMENT_SHADER_INVERT
        )
    }

    /**
     * 释放资源
     */
    fun release() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(
                eglDisplay,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT
            )

            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
                eglSurface = EGL14.EGL_NO_SURFACE
            }

            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }

            EGL14.eglTerminate(eglDisplay)
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }

        programs.values.forEach { GLUtil.deleteProgram(it) }
        programs.clear()

        if (cameraTextureId != 0) {
            val textures = intArrayOf(cameraTextureId)
            GLES20.glDeleteTextures(1, textures, 0)
            cameraTextureId = 0
        }

        Log.d(TAG, "OffscreenRenderer released")
    }
}
