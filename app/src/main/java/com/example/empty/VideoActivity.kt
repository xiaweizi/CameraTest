package com.example.empty

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import com.example.empty.databinding.ActivityVideoBinding
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 录视频 Activity
 * 支持前后摄像头切换,3:4 画幅,录制音频
 *
 * 注意：视频滤镜功能需要使用 OpenGL ES 或 MediaCodec 进行实时处理，
 * CameraX 的 VideoCapture 不支持直接应用 ColorFilter。
 * 如果需要视频滤镜，推荐方案:
 * 1. 使用 OpenGL ES + CameraX Preview.Builder().setSurfaceProvider()
 * 2. 使用 MediaCodec 对视频流进行编码前处理
 * 3. 使用第三方库如 GPUImage
 */
class VideoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoBinding
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private lateinit var cameraExecutor: ExecutorService

    private var isRecording = false
    private var recordingStartTime = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val updateTimeRunnable = object : Runnable {
        override fun run() {
            if (isRecording) {
                val elapsedTime = System.currentTimeMillis() - recordingStartTime
                val seconds = (elapsedTime / 1000).toInt()
                val minutes = seconds / 60
                val remainingSeconds = seconds % 60
                binding.tvRecordingTime.text = String.format("%02d:%02d", minutes, remainingSeconds)
                handler.postDelayed(this, 500)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            startCamera()
        } else {
            Toast.makeText(this, R.string.permission_camera_required, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 保持屏幕常亮
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        cameraExecutor = Executors.newSingleThreadExecutor()

        if (hasRequiredPermissions()) {
            startCamera()
        } else {
            requestPermissions()
        }

        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.btnRecord.setOnClickListener {
            if (isRecording) {
                stopRecording()
            } else {
                startRecording()
            }
        }

        binding.btnSwitchCamera.setOnClickListener {
            if (!isRecording) {
                switchCamera()
            } else {
                Toast.makeText(this, "录制中无法切换摄像头", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun hasRequiredPermissions(): Boolean {
        val permissions = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        return permissions.all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
        )
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            // 预览
            val preview = Preview.Builder()
                .setTargetResolution(android.util.Size(720, 960)) // 3:4 画幅
                .build()
                .also {
                    it.surfaceProvider = binding.previewView.surfaceProvider
                }

            // 视频捕获
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.FHD))
                .build()

            videoCapture = VideoCapture.withOutput(recorder)

            try {
                // 解绑之前的用例
                cameraProvider.unbindAll()

                // 绑定用例到相机
                camera = cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    videoCapture
                )

            } catch (e: Exception) {
                Log.e(TAG, "相机绑定失败", e)
                Toast.makeText(this, R.string.error_camera_init, Toast.LENGTH_SHORT).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun startRecording() {
        val videoCapture = videoCapture ?: return

        // 创建文件名
        val fileName = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
            .format(System.currentTimeMillis()) + ".mp4"

        // 创建 MediaStore 内容值
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/Camera")
            }
        }

        // 创建输出选项
        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(contentValues)
            .build()

        // 开始录制
        recording = videoCapture.output
            .prepareRecording(this, mediaStoreOutput)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(this)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        recordingStartTime = System.currentTimeMillis()
                        binding.tvRecordingTime.visibility = View.VISIBLE
                        binding.tvRecordingTime.text = "00:00"
                        binding.btnRecord.setImageResource(android.R.drawable.ic_media_pause)
                        binding.btnRecord.contentDescription = getString(R.string.stop_recording)
                        binding.btnSwitchCamera.isEnabled = false
                        handler.post(updateTimeRunnable)
                        Log.d(TAG, "录制开始")
                    }

                    is VideoRecordEvent.Finalize -> {
                        if (!event.hasError()) {
                            Toast.makeText(
                                this@VideoActivity,
                                R.string.video_saved,
                                Toast.LENGTH_SHORT
                            ).show()
                            Log.d(TAG, "视频保存成功: ${event.outputResults.outputUri}")
                        } else {
                            recording?.close()
                            recording = null
                            Log.e(TAG, "录制失败: ${event.cause}")
                            Toast.makeText(
                                this@VideoActivity,
                                R.string.error_save_media,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        isRecording = false
                        handler.removeCallbacks(updateTimeRunnable)
                        binding.tvRecordingTime.visibility = View.GONE
                        binding.btnRecord.setImageResource(android.R.drawable.ic_menu_camera)
                        binding.btnRecord.contentDescription = getString(R.string.start_recording)
                        binding.btnSwitchCamera.isEnabled = true
                    }
                }
            }
    }

    private fun stopRecording() {
        recording?.stop()
        recording = null
    }

    private fun switchCamera() {
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        startCamera()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateTimeRunnable)
        cameraExecutor.shutdown()
    }

    companion object {
        private const val TAG = "VideoActivity"
        private const val FILENAME_FORMAT = "yyyyMMdd_HHmmss"
    }
}
