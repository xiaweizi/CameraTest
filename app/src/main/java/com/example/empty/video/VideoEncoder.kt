package com.example.empty.video

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer

/**
 * 视频编码器
 * 使用 MediaCodec 编码视频流
 */
class VideoEncoder(
    private val outputFile: File,
    private val width: Int,
    private val height: Int,
    private val bitRate: Int = 6000000, // 6 Mbps
    private val frameRate: Int = 30
) {
    private val TAG = "VideoEncoder"

    private var mediaCodec: MediaCodec? = null
    private var mediaMuxer: MediaMuxer? = null
    private var videoTrackIndex = -1
    private var muxerStarted = false

    private var inputSurface: Surface? = null

    /**
     * 准备编码器
     * @return 用于渲染的 Surface
     */
    fun prepare(): Surface {
        // 创建视频格式
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1) // I 帧间隔 1 秒
        }

        // 创建编码器
        mediaCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = createInputSurface()
            start()
        }

        // 创建 Muxer
        mediaMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        Log.d(TAG, "VideoEncoder prepared: ${width}x${height} @ ${frameRate}fps, ${bitRate}bps")

        return inputSurface!!
    }

    /**
     * 从编码器获取数据并写入文件
     */
    fun drainEncoder(endOfStream: Boolean) {
        val codec = mediaCodec ?: return

        if (endOfStream) {
            codec.signalEndOfInputStream()
        }

        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            val encoderStatus = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC)

            when {
                encoderStatus == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) {
                        break
                    }
                }
                encoderStatus == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (muxerStarted) {
                        throw RuntimeException("format changed twice")
                    }
                    val newFormat = codec.outputFormat
                    videoTrackIndex = mediaMuxer!!.addTrack(newFormat)
                    mediaMuxer!!.start()
                    muxerStarted = true
                    Log.d(TAG, "Muxer started")
                }
                encoderStatus < 0 -> {
                    // ignore
                }
                else -> {
                    val encodedData = codec.getOutputBuffer(encoderStatus)
                        ?: throw RuntimeException("encoderOutputBuffer $encoderStatus was null")

                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                        bufferInfo.size = 0
                    }

                    if (bufferInfo.size != 0) {
                        if (!muxerStarted) {
                            throw RuntimeException("muxer hasn't started")
                        }

                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)

                        mediaMuxer!!.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                    }

                    codec.releaseOutputBuffer(encoderStatus, false)

                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        break
                    }
                }
            }
        }
    }

    /**
     * 释放资源
     */
    fun release() {
        try {
            mediaCodec?.stop()
            mediaCodec?.release()
            mediaCodec = null

            if (muxerStarted) {
                mediaMuxer?.stop()
            }
            mediaMuxer?.release()
            mediaMuxer = null

            inputSurface?.release()
            inputSurface = null

            Log.d(TAG, "VideoEncoder released")
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing VideoEncoder", e)
        }
    }

    companion object {
        private const val TIMEOUT_USEC = 10000L
    }
}
