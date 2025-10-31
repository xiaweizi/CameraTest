# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概述

这是一个基于 CameraX 1.5.1 的相机测试应用，实现了拍照、录视频、查看相册三大核心功能。

### 技术栈
- **语言**: Kotlin
- **最低 SDK**: 26 (Android 8.0)
- **目标 SDK**: 35
- **相机框架**: CameraX 1.5.1
- **图片加载**: Glide 4.16.0
- **UI**: ViewBinding, Material Design Components

### 核心模块

#### 1. MainActivity (主页导航)
- 路径: `app/src/main/java/com/example/empty/MainActivity.kt`
- 功能: 三个入口按钮（拍照、录视频、查看相册）
- 权限: 自动请求存储权限，兼容 Android 10+ MediaStore API

#### 2. PhotoActivity (拍照)
- 路径: `app/src/main/java/com/example/empty/PhotoActivity.kt`
- 布局: `app/src/main/res/layout/activity_photo.xml`
- 核心功能:
  - CameraX Preview + ImageCapture
  - 3:4 画幅 (2160x2880)
  - 前后摄像头切换
  - MediaStore API 保存到 DCIM/Camera
- 权限: CAMERA

#### 3. VideoActivity (录视频)
- 路径: `app/src/main/java/com/example/empty/VideoActivity.kt`
- 布局: `app/src/main/res/layout/activity_video.xml`
- 核心功能:
  - CameraX Preview + VideoCapture
  - 3:4 画幅, FHD 质量
  - 前后摄像头切换（录制时禁用）
  - 音频录制
  - 实时显示录制时长
  - MediaStore API 保存到 DCIM/Camera
- 权限: CAMERA, RECORD_AUDIO
- 注意: `startRecording()` 使用 `@SuppressLint("MissingPermission")` 因为已在 Activity 启动时检查权限

#### 4. GalleryActivity (相册)
- 路径: `app/src/main/java/com/example/empty/GalleryActivity.kt`
- 布局: `app/src/main/res/layout/activity_gallery.xml`
- 核心功能:
  - MediaStore API 查询 DCIM/Camera 目录
  - RecyclerView + GridLayoutManager (3列)
  - MediaAdapter + ListAdapter + DiffUtil
  - Glide 加载缩略图
  - 全屏预览对话框（图片 ImageView，视频 VideoView 循环播放）
- 权限: READ_MEDIA_IMAGES, READ_MEDIA_VIDEO (Android 13+)

### 数据类和适配器
- `MediaItem.kt` - 媒体文件数据类
- `MediaAdapter.kt` - 相册列表适配器

### 权限策略
兼容不同 Android 版本的存储权限:
- **Android 13+ (API 33+)**: `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`
- **Android 10-12 (API 29-32)**: `READ_EXTERNAL_STORAGE`
- **Android 9- (API 28-)**: `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`

使用 `ActivityResultContracts` API 进行运行时权限请求。

### 文件存储
- 使用 MediaStore API 保存媒体文件
- 存储位置: `DCIM/Camera/`
- 文件命名格式: `yyyyMMdd_HHmmss.jpg` / `yyyyMMdd_HHmmss.mp4`
- Android 10+ 使用 `RELATIVE_PATH` 无需写入权限

## 架构模式

### 生命周期管理
- 所有 Activity 使用 ViewBinding
- 相机操作使用 `ExecutorService`
- `onDestroy()` 中清理资源（shutdown executor, stop video playback）

### 相机配置
- Preview 分辨率: 720x960 (3:4)
- 图片捕获分辨率: 2160x2880 (3:4)
- 视频质量: FHD
- 使用 `ProcessCameraProvider` 管理相机生命周期
- 绑定到 LifecycleOwner 自动处理暂停/恢复

### UI 特性
- 主题: `Theme.AppCompat.Light.NoActionBar`
- 相机页面: 全屏 + 保持屏幕常亮 (`FLAG_KEEP_SCREEN_ON`)
- 强制竖屏: `android:screenOrientation="portrait"`
- Material Design FloatingActionButton

## 构建和运行

```bash
# 同步依赖并构建
./gradlew build

# 安装到设备（需要连接 Android 设备或启动模拟器）
./gradlew installDebug

# 生成 Debug APK
./gradlew assembleDebug
# 输出: app/build/outputs/apk/debug/app-debug.apk

# 清理构建
./gradlew clean
```

## 代码规范

### Kotlin 风格
- 使用 `lateinit var` 延迟初始化 ViewBinding
- 可空类型使用 `?:` 操作符进行空检查
- Lambda 表达式用于回调
- 使用 `when` 表达式处理分支逻辑

### 命名约定
- Activity: `XxxActivity.kt`
- 布局文件: `activity_xxx.xml`, `item_xxx.xml`, `dialog_xxx.xml`
- 资源 ID: 小驼峰命名 (btnCapture, tvRecordingTime)
- 常量: 大写下划线分隔 (TAG, FILENAME_FORMAT)

### 错误处理
- 使用 `try-catch` 捕获相机操作异常
- Toast 提示用户操作结果
- Log.e() / Log.d() 记录错误和调试信息

## Git Commit Guidelines

- Commit message 使用中文
- 完成阶段性工作后及时创建 commit
- 格式：
  ```
  简短描述

  详细说明：
  - 变更点1
  - 变更点2

  🤖 Generated with [Claude Code](https://claude.com/claude-code)

  Co-Authored-By: weizi <1012126908@qq.com>
  ```

## 开发历史

项目按功能模块分 6 个阶段开发:

1. **699d338** - 配置项目依赖和权限
   - 升级 Gradle 和 AGP
   - 添加 CameraX 和 Glide 依赖
   - 配置权限

2. **eade4a8** - 实现主页导航
   - MainActivity 布局和导航逻辑
   - 存储权限请求
   - 创建 Activity 骨架

3. **cf416a8** - 实现拍照功能
   - PhotoActivity 完整实现
   - CameraX Preview + ImageCapture
   - MediaStore 保存照片

4. **ed3f7f1** - 实现录视频功能
   - VideoActivity 完整实现
   - CameraX VideoCapture + 音频
   - 录制时长显示

5. **7f56f34** - 实现相册浏览功能
   - GalleryActivity 网格布局
   - MediaStore 查询媒体
   - 全屏预览对话框

6. **7bd8106** - 优化和测试
   - UI 主题优化
   - 屏幕常亮
   - 修复 Lint 警告

## 常见任务

### 添加新功能
1. 创建新的 Activity 和布局文件
2. 在 AndroidManifest.xml 注册 Activity
3. 在 MainActivity 添加入口按钮
4. 遵循现有架构模式（ViewBinding, 权限请求, 生命周期管理）

### 修改画幅
修改 `PhotoActivity.kt` 和 `VideoActivity.kt` 中的 `setTargetResolution()` 参数:
```kotlin
// 例如改为 16:9
.setTargetResolution(android.util.Size(1080, 1920))
```

### 修改视频质量
修改 `VideoActivity.kt` 中的 `QualitySelector`:
```kotlin
QualitySelector.from(Quality.HD)  // 或 Quality.SD, Quality.UHD
```

### 调试相机问题
- 检查 Logcat 中的 TAG: `PhotoActivity`, `VideoActivity`, `GalleryActivity`
- 确认权限已授予: 设置 -> 应用 -> 权限
- 测试不同相机方向: 前置/后置切换
- 检查设备是否支持 Camera2: `adb shell dumpsys camera`

## 已知限制

### CameraX API 弃用
- `setTargetResolution()` 已弃用，但仍可用
- `setTargetAspectRatio()` 已弃用
- 未来版本建议使用 ResolutionSelector API

### 设备兼容性
- 最低支持 Android 8.0 (API 26)
- 需要 Camera2 API 支持
- 部分低端设备可能不支持高分辨率/FHD 录制
- Android 9 及以下需要传统存储权限

### 功能限制
- 固定 3:4 画幅，不支持切换
- 不支持缩放、闪光灯、曝光等高级功能
- 相册只显示 DCIM/Camera 目录
- 视频预览无控制条（自动循环播放）

## 依赖版本

```groovy
// CameraX
def camerax_version = "1.5.1"
implementation "androidx.camera:camera-core:${camerax_version}"
implementation "androidx.camera:camera-camera2:${camerax_version}"
implementation "androidx.camera:camera-lifecycle:${camerax_version}"
implementation "androidx.camera:camera-video:${camerax_version}"
implementation "androidx.camera:camera-view:${camerax_version}"

// Glide
implementation 'com.github.bumptech.glide:glide:4.16.0'

// Coroutines
implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3'
```

## 参考资料

- [CameraX 官方文档](https://developer.android.com/training/camerax)
- [MediaStore API 指南](https://developer.android.com/training/data-storage/shared/media)
- [Glide 文档](https://bumptech.github.io/glide/)
- [Material Design Components](https://material.io/develop/android)
