package com.example.empty.gl

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import com.example.empty.FilterType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES 滤镜渲染器
 */
class FilterRenderer : GLSurfaceView.Renderer {

    private val TAG = "FilterRenderer"

    // 顶点坐标
    private val vertexCoords = floatArrayOf(
        -1.0f, -1.0f,  // 左下
        1.0f, -1.0f,   // 右下
        -1.0f, 1.0f,   // 左上
        1.0f, 1.0f     // 右上
    )

    // 纹理坐标（旋转90度以适配竖屏相机）
    private val textureCoords = floatArrayOf(
        1.0f, 0.0f,  // 右下 -> 左下
        1.0f, 1.0f,  // 右上 -> 右下
        0.0f, 0.0f,  // 左下 -> 左上
        0.0f, 1.0f   // 左上 -> 右上
    )

    private var vertexBuffer: FloatBuffer
    private var textureBuffer: FloatBuffer

    private var cameraTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var surfaceTextureListener: ((SurfaceTexture) -> Unit)? = null

    private var currentProgram = 0
    private val programs = mutableMapOf<FilterType, Int>()

    private var currentFilter = FilterType.NONE

    // 转换矩阵（用于相机预览方向调整）
    private val transformMatrix = FloatArray(16)

    // 视口尺寸
    private var viewWidth = 0
    private var viewHeight = 0

    // 拍照相关
    private var captureNextFrame = false
    private var captureCallback: ((Bitmap) -> Unit)? = null

    init {
        // 初始化顶点缓冲
        vertexBuffer = ByteBuffer.allocateDirect(vertexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertexCoords)
        vertexBuffer.position(0)

        // 初始化纹理缓冲
        textureBuffer = ByteBuffer.allocateDirect(textureCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(textureCoords)
        textureBuffer.position(0)
    }

    fun setFilter(filterType: FilterType) {
        currentFilter = filterType
    }

    fun setSurfaceTextureListener(listener: (SurfaceTexture) -> Unit) {
        surfaceTextureListener = listener
    }

    fun getSurfaceTexture(): SurfaceTexture? = surfaceTexture

    /**
     * 请求捕获下一帧
     */
    fun captureFrame(callback: (Bitmap) -> Unit) {
        captureCallback = callback
        captureNextFrame = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)

        // 创建相机纹理
        cameraTextureId = createCameraTexture()

        // 创建 SurfaceTexture
        surfaceTexture = SurfaceTexture(cameraTextureId).apply {
            setOnFrameAvailableListener {
                // 通知有新帧可用，触发重绘
            }
        }

        // 初始化所有滤镜程序
        initFilterPrograms()

        // 通知 SurfaceTexture 已准备好
        surfaceTextureListener?.invoke(surfaceTexture!!)

        GLUtil.checkGLError("onSurfaceCreated")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewWidth = width
        viewHeight = height
        GLUtil.checkGLError("onSurfaceChanged")
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        // 更新纹理图像
        surfaceTexture?.updateTexImage()
        surfaceTexture?.getTransformMatrix(transformMatrix)

        // 选择当前滤镜程序
        currentProgram = programs[currentFilter] ?: programs[FilterType.NONE]!!

        GLES20.glUseProgram(currentProgram)

        // 获取属性位置
        val aPositionLocation = GLES20.glGetAttribLocation(currentProgram, "aPosition")
        val aTextureCoordLocation = GLES20.glGetAttribLocation(currentProgram, "aTextureCoord")
        val sTextureLocation = GLES20.glGetUniformLocation(currentProgram, "sTexture")

        // 启用顶点属性
        GLES20.glEnableVertexAttribArray(aPositionLocation)
        GLES20.glEnableVertexAttribArray(aTextureCoordLocation)

        // 绑定顶点数据
        GLES20.glVertexAttribPointer(
            aPositionLocation,
            2,
            GLES20.GL_FLOAT,
            false,
            0,
            vertexBuffer
        )

        GLES20.glVertexAttribPointer(
            aTextureCoordLocation,
            2,
            GLES20.GL_FLOAT,
            false,
            0,
            textureBuffer
        )

        // 绑定纹理
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId)
        GLES20.glUniform1i(sTextureLocation, 0)

        // 绘制
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        // 禁用顶点属性
        GLES20.glDisableVertexAttribArray(aPositionLocation)
        GLES20.glDisableVertexAttribArray(aTextureCoordLocation)

        // 如果需要捕获帧
        if (captureNextFrame && captureCallback != null) {
            val bitmap = captureFrameBuffer()
            captureCallback?.invoke(bitmap)
            captureCallback = null
            captureNextFrame = false
        }

        GLUtil.checkGLError("onDrawFrame")
    }

    /**
     * 从帧缓冲读取像素并转换为 Bitmap
     */
    private fun captureFrameBuffer(): Bitmap {
        val pixelBuffer = ByteBuffer.allocateDirect(viewWidth * viewHeight * 4)
        pixelBuffer.order(ByteOrder.nativeOrder())

        GLES20.glReadPixels(
            0, 0, viewWidth, viewHeight,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            pixelBuffer
        )

        // 创建 Bitmap
        val bitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888)
        pixelBuffer.rewind()
        bitmap.copyPixelsFromBuffer(pixelBuffer)

        // OpenGL 的坐标系是倒置的，需要翻转
        return flipBitmap(bitmap)
    }

    /**
     * 垂直翻转 Bitmap
     */
    private fun flipBitmap(source: Bitmap): Bitmap {
        val matrix = android.graphics.Matrix()
        matrix.postScale(1f, -1f, source.width / 2f, source.height / 2f)
        val flipped = Bitmap.createBitmap(
            source, 0, 0, source.width, source.height, matrix, true
        )
        source.recycle()
        return flipped
    }

    private fun createCameraTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)

        val textureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

        // 设置纹理参数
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
        // 为每种滤镜创建着色器程序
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

        // 检查所有程序是否创建成功
        programs.forEach { (type, program) ->
            if (program == 0) {
                Log.e(TAG, "Failed to create program for filter: $type")
            }
        }

        currentProgram = programs[FilterType.NONE]!!
    }

    fun release() {
        surfaceTexture?.release()
        surfaceTexture = null

        // 删除所有着色器程序
        programs.values.forEach { program ->
            GLUtil.deleteProgram(program)
        }
        programs.clear()

        // 删除相机纹理
        if (cameraTextureId != 0) {
            val textures = intArrayOf(cameraTextureId)
            GLES20.glDeleteTextures(1, textures, 0)
            cameraTextureId = 0
        }
    }
}
