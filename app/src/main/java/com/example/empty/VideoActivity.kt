package com.example.empty

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.empty.databinding.ActivityVideoBinding
import com.example.empty.video.VideoRecorder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 录视频 Activity
 * 使用 OpenGL ES 实现实时滤镜预览和录制
 */
class VideoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoBinding

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    private var cameraId = "0"
    private var cameraFacing = CameraCharacteristics.LENS_FACING_BACK

    private var currentFilter = FilterType.NONE

    private var videoRecorder: VideoRecorder? = null
    private var isRecording = false
    private var recordingStartTime = 0L

    private val updateTimeHandler = Handler(android.os.Looper.getMainLooper())
    private val updateTimeRunnable = object : Runnable {
        override fun run() {
            if (isRecording) {
                val elapsedTime = System.currentTimeMillis() - recordingStartTime
                val seconds = (elapsedTime / 1000).toInt()
                val minutes = seconds / 60
                val remainingSeconds = seconds % 60
                binding.tvRecordingTime.text = String.format("%02d:%02d", minutes, remainingSeconds)
                updateTimeHandler.postDelayed(this, 500)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            openCamera()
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

        setupClickListeners()
        setupFilterRecyclerView()
    }

    override fun onResume() {
        super.onResume()
        startBackgroundThread()

        if (binding.glSurfaceView.getSurfaceTexture() != null) {
            requestPermissionsAndStart()
        } else {
            binding.glSurfaceView.setSurfaceTextureListener {
                requestPermissionsAndStart()
            }
        }
    }

    override fun onPause() {
        if (isRecording) {
            stopRecording()
        }
        closeCamera()
        stopBackgroundThread()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.glSurfaceView.release()
        updateTimeHandler.removeCallbacks(updateTimeRunnable)
    }

    private fun setupFilterRecyclerView() {
        val filterAdapter = FilterAdapter(
            filters = FilterManager.getAllFilters(),
            onFilterSelected = { filterType ->
                currentFilter = filterType
                binding.glSurfaceView.setFilter(filterType)
                videoRecorder?.setFilter(filterType)
            }
        )

        binding.filterRecyclerView.apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(
                this@VideoActivity,
                androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL,
                false
            )
            adapter = filterAdapter
            visibility = View.VISIBLE
        }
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

    private fun requestPermissionsAndStart() {
        if (!hasRequiredPermissions()) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.RECORD_AUDIO
                )
            )
        } else {
            openCamera()
        }
    }

    private fun hasRequiredPermissions(): Boolean {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("CameraBackground").also { it.start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
    }

    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
            backgroundThread = null
            backgroundHandler = null
        } catch (e: InterruptedException) {
            Log.e(TAG, "Error stopping background thread", e)
        }
    }

    private fun openCamera() {
        val manager = getSystemService(CAMERA_SERVICE) as CameraManager
        try {
            cameraId = getCameraId(manager, cameraFacing)

            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                return
            }

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    createCameraPreviewSession()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    Log.e(TAG, "Camera error: $error")
                }
            }, backgroundHandler)

        } catch (e: CameraAccessException) {
            Log.e(TAG, "Cannot access camera", e)
        }
    }

    private fun getCameraId(manager: CameraManager, facing: Int): String {
        for (cameraId in manager.cameraIdList) {
            val characteristics = manager.getCameraCharacteristics(cameraId)
            val cameraFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
            if (cameraFacing == facing) {
                return cameraId
            }
        }
        return manager.cameraIdList[0]
    }

    private fun createCameraPreviewSession() {
        try {
            val surfaceTexture = binding.glSurfaceView.getSurfaceTexture() ?: return
            surfaceTexture.setDefaultBufferSize(720, 960)

            val surface = Surface(surfaceTexture)

            val captureRequestBuilder = cameraDevice!!.createCaptureRequest(
                CameraDevice.TEMPLATE_RECORD
            ).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
            }

            cameraDevice!!.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return

                        captureSession = session
                        try {
                            session.setRepeatingRequest(
                                captureRequestBuilder.build(),
                                object : CameraCaptureSession.CaptureCallback() {
                                    override fun onCaptureCompleted(
                                        session: CameraCaptureSession,
                                        request: CaptureRequest,
                                        result: TotalCaptureResult
                                    ) {
                                        binding.glSurfaceView.notifyFrameAvailable()
                                    }
                                },
                                backgroundHandler
                            )
                        } catch (e: CameraAccessException) {
                            Log.e(TAG, "Failed to start preview", e)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Failed to configure camera")
                    }
                },
                backgroundHandler
            )

        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to create camera preview session", e)
        }
    }

    private fun closeCamera() {
        captureSession?.close()
        captureSession = null

        cameraDevice?.close()
        cameraDevice = null
    }

    private fun switchCamera() {
        cameraFacing = if (cameraFacing == CameraCharacteristics.LENS_FACING_BACK) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        closeCamera()
        openCamera()
    }

    private fun startRecording() {
        try {
            // 创建输出文件
            val outputFile = createVideoFile()

            // 创建视频录制器
            val recorderSurfaceTexture = VideoRecorder(outputFile, 720, 960).apply {
                setFilter(currentFilter)
                videoRecorder = this
            }.prepare()

            // 重新创建 CameraSession,添加录制器的 Surface
            recorderSurfaceTexture.setDefaultBufferSize(720, 960)
            val recorderSurface = Surface(recorderSurfaceTexture)

            val previewSurfaceTexture = binding.glSurfaceView.getSurfaceTexture() ?: return
            previewSurfaceTexture.setDefaultBufferSize(720, 960)
            val previewSurface = Surface(previewSurfaceTexture)

            val captureRequestBuilder = cameraDevice!!.createCaptureRequest(
                CameraDevice.TEMPLATE_RECORD
            ).apply {
                addTarget(previewSurface)
                addTarget(recorderSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
            }

            cameraDevice!!.createCaptureSession(
                listOf(previewSurface, recorderSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return

                        captureSession = session
                        try {
                            session.setRepeatingRequest(
                                captureRequestBuilder.build(),
                                object : CameraCaptureSession.CaptureCallback() {
                                    override fun onCaptureCompleted(
                                        session: CameraCaptureSession,
                                        request: CaptureRequest,
                                        result: TotalCaptureResult
                                    ) {
                                        binding.glSurfaceView.notifyFrameAvailable()
                                    }
                                },
                                backgroundHandler
                            )

                            // 启动录制
                            videoRecorder?.startRecording()

                            isRecording = true
                            recordingStartTime = System.currentTimeMillis()

                            // 更新 UI
                            runOnUiThread {
                                binding.tvRecordingTime.visibility = View.VISIBLE
                                binding.tvRecordingTime.text = "00:00"
                                binding.btnRecord.setImageResource(android.R.drawable.ic_media_pause)
                                binding.btnSwitchCamera.isEnabled = false
                            }

                            updateTimeHandler.post(updateTimeRunnable)

                            Log.d(TAG, "Recording started")
                        } catch (e: CameraAccessException) {
                            Log.e(TAG, "Failed to start recording session", e)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Failed to configure recording session")
                    }
                },
                backgroundHandler
            )

        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            Toast.makeText(this, "录制失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopRecording() {
        isRecording = false

        videoRecorder?.stopRecording()

        backgroundHandler?.post {
            // 等待录制完成
            Thread.sleep(200)

            videoRecorder?.release()
            videoRecorder = null

            // 重新创建预览 session (只有预览,没有录制)
            createCameraPreviewSession()

            // 更新 UI
            runOnUiThread {
                binding.tvRecordingTime.visibility = View.GONE
                binding.btnRecord.setImageResource(android.R.drawable.ic_menu_camera)
                binding.btnSwitchCamera.isEnabled = true

                updateTimeHandler.removeCallbacks(updateTimeRunnable)

                Toast.makeText(this, R.string.video_saved, Toast.LENGTH_SHORT).show()
            }

            Log.d(TAG, "Recording stopped")
        }
    }

    private fun createVideoFile(): File {
        val fileName = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
            .format(System.currentTimeMillis()) + ".mp4"

        return File(cacheDir, fileName)
    }

    companion object {
        private const val TAG = "VideoActivity"
        private const val FILENAME_FORMAT = "yyyyMMdd_HHmmss"
    }
}
