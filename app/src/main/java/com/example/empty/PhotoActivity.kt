package com.example.empty

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.view.Surface
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.empty.databinding.ActivityPhotoBinding
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 拍照 Activity
 * 使用 OpenGL ES 实现实时滤镜预览和拍照
 */
class PhotoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPhotoBinding
    private lateinit var filterAdapter: FilterAdapter

    private var currentFilter = FilterType.NONE

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var imageReader: ImageReader? = null

    private var cameraId = "0" // 后置摄像头
    private val cameraFacing = CameraCharacteristics.LENS_FACING_BACK

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
        } else {
            Toast.makeText(this, R.string.permission_camera_required, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPhotoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 保持屏幕常亮
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setupFilterRecyclerView()
        setupClickListeners()
    }

    override fun onResume() {
        super.onResume()
        startBackgroundThread()

        if (binding.glSurfaceView.getSurfaceTexture() != null) {
            openCamera()
        } else {
            binding.glSurfaceView.setSurfaceTextureListener { surfaceTexture ->
                openCamera()
            }
        }
    }

    override fun onPause() {
        closeCamera()
        stopBackgroundThread()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.glSurfaceView.release()
        filterAdapter.release()
    }

    private fun setupFilterRecyclerView() {
        filterAdapter = FilterAdapter(
            filters = FilterManager.getAllFilters(),
            onFilterSelected = { filterType ->
                currentFilter = filterType
                binding.glSurfaceView.setFilter(filterType)
            }
        )

        binding.filterRecyclerView.apply {
            layoutManager = LinearLayoutManager(
                this@PhotoActivity,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            adapter = filterAdapter
        }
    }

    private fun setupClickListeners() {
        binding.btnCapture.setOnClickListener {
            takePhoto()
        }

        binding.btnSwitchCamera.setOnClickListener {
            // TODO: 实现前后摄像头切换
            Toast.makeText(this, "切换摄像头功能待实现", Toast.LENGTH_SHORT).show()
        }

        binding.btnFlash.setOnClickListener {
            // TODO: 实现闪光灯功能
            Toast.makeText(this, "闪光灯功能待实现", Toast.LENGTH_SHORT).show()
        }

        binding.cardPreview.setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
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
        if (!hasCameraPermission()) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }

        val manager = getSystemService(CAMERA_SERVICE) as CameraManager
        try {
            cameraId = getCameraId(manager, cameraFacing)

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
                CameraDevice.TEMPLATE_PREVIEW
            ).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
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
                                        // 通知 GLSurfaceView 有新帧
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

        imageReader?.close()
        imageReader = null
    }

    private fun takePhoto() {
        // TODO: 实现拍照功能（从 OpenGL 渲染结果读取像素）
        Toast.makeText(this, "拍照功能待实现", Toast.LENGTH_SHORT).show()
    }

    private fun hasCameraPermission(): Boolean {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val TAG = "PhotoActivity"
        private const val FILENAME_FORMAT = "yyyyMMdd_HHmmss"
    }
}
