package com.example.empty.video

import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.example.empty.FilterType
import java.io.File

/**
 * 视频录制管理器
 * 整合 VideoEncoder 和 OffscreenRenderer
 */
class VideoRecorder(
    private val outputFile: File,
    private val width: Int,
    private val height: Int
) {
    private val TAG = "VideoRecorder"

    private var encoder: VideoEncoder? = null
    private var offscreenRenderer: OffscreenRenderer? = null

    private var encoderThread: HandlerThread? = null
    private var encoderHandler: Handler? = null

    private var surfaceTexture: SurfaceTexture? = null
    private var isRecording = false

    private var startTimeNs = 0L
    private var frameCount = 0

    /**
     * 准备录制
     * @return 用于接收相机数据的 SurfaceTexture
     */
    fun prepare(): SurfaceTexture {
        // 启动编码线程
        encoderThread = HandlerThread("VideoEncoderThread").also { it.start() }
        encoderHandler = Handler(encoderThread!!.looper)

        // 在编码线程中初始化
        encoderHandler!!.post {
            // 创建编码器
            encoder = VideoEncoder(outputFile, width, height).apply {
                val surface = prepare()

                // 创建离屏渲染器
                offscreenRenderer = OffscreenRenderer(width, height).apply {
                    prepare(surface)

                    // 创建 SurfaceTexture
                    surfaceTexture = SurfaceTexture(getCameraTextureId()).apply {
                        setDefaultBufferSize(width, height)
                        setOnFrameAvailableListener(
                            { onFrameAvailable() },
                            encoderHandler
                        )
                    }
                }
            }

            Log.d(TAG, "VideoRecorder prepared")
        }

        // 等待初始化完成
        Thread.sleep(100)

        return surfaceTexture!!
    }

    /**
     * 设置滤镜
     */
    fun setFilter(filterType: FilterType) {
        encoderHandler?.post {
            offscreenRenderer?.setFilter(filterType)
        }
    }

    /**
     * 开始录制
     */
    fun startRecording() {
        isRecording = true
        startTimeNs = System.nanoTime()
        frameCount = 0
        Log.d(TAG, "Recording started")
    }

    /**
     * 停止录制
     */
    fun stopRecording() {
        isRecording = false

        encoderHandler?.post {
            // 停止编码
            encoder?.drainEncoder(true)

            Log.d(TAG, "Recording stopped, frames: $frameCount")
        }
    }

    /**
     * 当有新帧可用时调用
     */
    private fun onFrameAvailable() {
        if (!isRecording || surfaceTexture == null) {
            // 即使不录制也要更新纹理，避免阻塞
            surfaceTexture?.updateTexImage()
            return
        }

        val currentTimeNs = System.nanoTime()
        val presentationTimeNs = currentTimeNs - startTimeNs

        // 渲染到编码器 Surface
        offscreenRenderer?.drawFrame(surfaceTexture!!, presentationTimeNs)

        // 从编码器获取数据
        encoder?.drainEncoder(false)

        frameCount++
    }

    /**
     * 释放资源
     */
    fun release() {
        isRecording = false

        encoderHandler?.post {
            surfaceTexture?.release()
            surfaceTexture = null

            offscreenRenderer?.release()
            offscreenRenderer = null

            encoder?.release()
            encoder = null

            encoderThread?.quitSafely()
            encoderThread = null
            encoderHandler = null

            Log.d(TAG, "VideoRecorder released")
        }
    }
}
