package com.example.empty

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.empty.databinding.ActivityPhotoBinding
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 拍照 Activity
 * 支持前后摄像头切换,3:4 画幅
 */
class PhotoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPhotoBinding
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private lateinit var cameraExecutor: ExecutorService

    // 闪光灯模式: 0-关闭, 1-开启, 2-自动
    private var flashMode = ImageCapture.FLASH_MODE_OFF

    // 缩放相关
    private lateinit var scaleGestureDetector: ScaleGestureDetector
    private var currentZoom = 1f

    // 滤镜相关
    private var currentFilter = FilterType.NONE
    private lateinit var filterAdapter: FilterAdapter
    private var sampleBitmap: Bitmap? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startCamera()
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

        cameraExecutor = Executors.newSingleThreadExecutor()

        // 初始化缩放手势检测器
        scaleGestureDetector = ScaleGestureDetector(this, ScaleListener())

        if (hasCameraPermission()) {
            startCamera()
        } else {
            requestCameraPermission()
        }

        setupClickListeners()
        setupTouchListener()
        setupFilterRecyclerView()
    }

    private fun setupClickListeners() {
        binding.btnCapture.setOnClickListener {
            takePhoto()
        }

        binding.btnSwitchCamera.setOnClickListener {
            switchCamera()
        }

        // 闪光灯按钮
        binding.btnFlash.setOnClickListener {
            toggleFlashMode()
        }

        // 预览卡片点击跳转到相册
        binding.cardPreview.setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
    }

    private fun setupTouchListener() {
        // 缩放手势
        binding.previewView.setOnTouchListener { _, event ->
            scaleGestureDetector.onTouchEvent(event)
            true
        }
    }

    private fun setupFilterRecyclerView() {
        // 创建示例图片用于滤镜预览（渐变色彩图片）
        sampleBitmap = createSampleBitmap()

        // 初始化滤镜适配器
        filterAdapter = FilterAdapter(
            filters = FilterType.entries,
            sampleBitmap = sampleBitmap,
            onFilterSelected = { filterType ->
                currentFilter = filterType
                applyFilterToPreview()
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

    private fun createSampleBitmap(): Bitmap {
        // 创建一个包含多种颜色的示例图片
        val size = 200
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()

        // 绘制彩色渐变
        val colors = intArrayOf(
            android.graphics.Color.RED,
            android.graphics.Color.YELLOW,
            android.graphics.Color.GREEN,
            android.graphics.Color.CYAN,
            android.graphics.Color.BLUE,
            android.graphics.Color.MAGENTA
        )

        val sectionHeight = size / colors.size
        for (i in colors.indices) {
            paint.color = colors[i]
            canvas.drawRect(
                0f,
                (i * sectionHeight).toFloat(),
                size.toFloat(),
                ((i + 1) * sectionHeight).toFloat(),
                paint
            )
        }

        return bitmap
    }

    private fun applyFilterToPreview() {
        // 注意: CameraX Preview 不支持直接应用 ColorFilter
        // 这里只是记录当前选择的滤镜，在拍照时应用
        // 如果需要实时预览滤镜效果，需要使用 GLSurfaceView 或其他方案
        Log.d(TAG, "当前滤镜: ${currentFilter.displayName}")
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCameraPermission() {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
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

            // 图片捕获
            imageCapture = ImageCapture.Builder()
                .setTargetResolution(android.util.Size(2160, 2880)) // 3:4 画幅,更高分辨率
                .setFlashMode(flashMode)
                .build()

            try {
                // 解绑之前的用例
                cameraProvider.unbindAll()

                // 绑定用例到相机
                camera = cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageCapture
                )

                // 更新UI状态
                updateFlashButton()

            } catch (e: Exception) {
                Log.e(TAG, "相机绑定失败", e)
                Toast.makeText(this, R.string.error_camera_init, Toast.LENGTH_SHORT).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun toggleFlashMode() {
        flashMode = when (flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        imageCapture?.flashMode = flashMode
        updateFlashButton()
    }

    private fun updateFlashButton() {
        val iconRes = when (flashMode) {
            ImageCapture.FLASH_MODE_ON -> android.R.drawable.ic_menu_day
            ImageCapture.FLASH_MODE_AUTO -> android.R.drawable.ic_menu_info_details
            else -> android.R.drawable.ic_menu_close_clear_cancel
        }
        binding.btnFlash.setImageResource(iconRes)
    }

    private fun takePhoto() {
        val imageCapture = imageCapture ?: return

        // 如果有滤镜，使用内存方式拍照
        if (currentFilter != FilterType.NONE) {
            imageCapture.takePicture(
                ContextCompat.getMainExecutor(this),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        // 将 ImageProxy 转换为 Bitmap
                        val bitmap = imageProxyToBitmap(image)
                        image.close()

                        // 应用滤镜
                        val filteredBitmap = FilterManager.applyFilter(bitmap, currentFilter)

                        // 保存到 MediaStore
                        saveFilteredPhoto(filteredBitmap)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(TAG, "拍照失败", exception)
                        Toast.makeText(
                            this@PhotoActivity,
                            R.string.error_save_media,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        } else {
            // 无滤镜，直接保存文件
            takePhotoWithoutFilter()
        }
    }

    private fun takePhotoWithoutFilter() {
        val imageCapture = imageCapture ?: return

        // 创建文件名
        val fileName = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
            .format(System.currentTimeMillis()) + ".jpg"

        // 创建 MediaStore 内容值
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera")
            }
        }

        // 创建输出选项
        val outputOptions = ImageCapture.OutputFileOptions
            .Builder(
                contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            .build()

        // 拍照
        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    Toast.makeText(
                        this@PhotoActivity,
                        R.string.photo_saved,
                        Toast.LENGTH_SHORT
                    ).show()
                    Log.d(TAG, "照片保存成功: ${output.savedUri}")

                    // 显示预览
                    output.savedUri?.let { uri ->
                        showPhotoPreview(uri)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "拍照失败", exception)
                    Toast.makeText(
                        this@PhotoActivity,
                        R.string.error_save_media,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun saveFilteredPhoto(bitmap: Bitmap) {
        cameraExecutor.execute {
            try {
                // 创建文件名
                val fileName = SimpleDateFormat(FILENAME_FORMAT, Locale.US)
                    .format(System.currentTimeMillis()) + ".jpg"

                // 创建 MediaStore 内容值
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera")
                    }
                }

                // 插入到 MediaStore
                val uri = contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                )

                uri?.let {
                    contentResolver.openOutputStream(it)?.use { outputStream ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
                    }

                    runOnUiThread {
                        Toast.makeText(
                            this@PhotoActivity,
                            R.string.photo_saved,
                            Toast.LENGTH_SHORT
                        ).show()
                        showPhotoPreview(it)
                    }

                    Log.d(TAG, "滤镜照片保存成功: $it")
                }
            } catch (e: Exception) {
                Log.e(TAG, "保存滤镜照片失败", e)
                runOnUiThread {
                    Toast.makeText(
                        this@PhotoActivity,
                        R.string.error_save_media,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun showPhotoPreview(uri: android.net.Uri) {
        // 使用 Glide 加载照片到预览区
        Glide.with(this)
            .load(uri)
            .into(binding.ivPreview)

        // 显示预览卡片
        binding.cardPreview.visibility = View.VISIBLE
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
        cameraExecutor.shutdown()
        sampleBitmap?.recycle()
        sampleBitmap = null
    }

    // 缩放手势监听器
    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            camera?.let {
                val newZoom = currentZoom * detector.scaleFactor
                currentZoom = newZoom.coerceIn(0.5f, 10f)
                it.cameraControl.setLinearZoom(
                    (currentZoom - 0.5f) / 9.5f // 将0.5-10转换为0-1
                )
            }
            return true
        }
    }

    companion object {
        private const val TAG = "PhotoActivity"
        private const val FILENAME_FORMAT = "yyyyMMdd_HHmmss"
    }
}
