# CameraTest - CameraX 相机应用

基于 CameraX 实现的相机基础功能测试应用，支持拍照、录视频、查看相册。

## 项目概述

这是一个用于测试和验证 CameraX 功能的独立应用，实现了完整的相机基础功能。

### 核心功能

#### 1. 拍照功能 (PhotoActivity)
- 使用 `androidx.camera.view.PreviewView` 进行实时预览
- 支持前后摄像头切换
- 固定 3:4 画幅
- 拍照分辨率: 2160x2880
- 相机权限动态请求
- 照片保存到 `DCIM/Camera/` 目录

#### 2. 录视频功能 (VideoActivity)
- 实时预览视频画面
- 支持前后摄像头切换（录制时禁用）
- 固定 3:4 画幅，FHD 质量
- 支持音频录制（需麦克风权限）
- 实时显示录制时长（分:秒格式）
- 录制/停止按钮状态切换
- 视频保存到 `DCIM/Camera/` 目录

#### 3. 相册功能 (GalleryActivity)
- 展示 `DCIM/Camera/` 目录的所有图片和视频
- 3 列网格布局
- 使用 Glide 加载缩略图
- 视频项显示播放图标
- 点击全屏预览（视频自动循环播放）
- 按日期倒序排序

#### 4. 主页导航 (MainActivity)
- 三个功能入口按钮：拍照、录视频、查看相册
- 自动请求存储权限
- 权限策略兼容 Android 10+

## 技术栈

### 核心库
- **语言**: Kotlin
- **UI 绑定**: ViewBinding
- **相机**: CameraX 1.5.1
  - `camera-core` - 核心 API
  - `camera-camera2` - Camera2 实现
  - `camera-lifecycle` - 生命周期集成
  - `camera-video` - 视频录制
  - `camera-view` - PreviewView
- **图片加载**: Glide 4.16.0
- **协程**: Kotlin Coroutines 1.7.3
- **UI 组件**:
  - RecyclerView + ListAdapter + DiffUtil
  - Material Design Components

### 构建配置
- **Android Gradle Plugin**: 8.7.3
- **Gradle**: 8.10
- **Compile SDK**: 35
- **Target SDK**: 35
- **Min SDK**: 26 (Android 8.0+)

## 权限说明

### 运行时权限
- `CAMERA` - 相机访问
- `RECORD_AUDIO` - 录制视频音频
- `READ_MEDIA_IMAGES` - Android 13+ 读取图片
- `READ_MEDIA_VIDEO` - Android 13+ 读取视频
- `READ_EXTERNAL_STORAGE` - Android 10-12 读取外部存储
- `WRITE_EXTERNAL_STORAGE` - Android 9 及以下写入外部存储

### 权限策略
使用 MediaStore API，兼容不同 Android 版本：
- **Android 13+ (API 33+)**: 使用 `READ_MEDIA_IMAGES` 和 `READ_MEDIA_VIDEO`
- **Android 10-12 (API 29-32)**: 使用 `READ_EXTERNAL_STORAGE`
- **Android 9- (API 28-)**: 使用 `READ_EXTERNAL_STORAGE` + `WRITE_EXTERNAL_STORAGE`

## 项目结构

```
app/src/main/
├── AndroidManifest.xml           # 应用清单
├── java/com/example/empty/
│   ├── MainActivity.kt           # 主页（功能导航）
│   ├── PhotoActivity.kt          # 拍照页面
│   ├── VideoActivity.kt          # 录视频页面
│   ├── GalleryActivity.kt        # 相册页面
│   ├── MediaItem.kt              # 媒体文件数据类
│   └── MediaAdapter.kt           # 相册列表适配器
└── res/
    ├── layout/
    │   ├── activity_main.xml          # 主页布局
    │   ├── activity_photo.xml         # 拍照布局
    │   ├── activity_video.xml         # 录视频布局
    │   ├── activity_gallery.xml       # 相册布局
    │   ├── item_media.xml             # 媒体列表项
    │   └── dialog_media_preview.xml   # 全屏预览对话框
    └── values/
        └── strings.xml                # 字符串资源
```

## 构建和运行

### 同步依赖
```bash
./gradlew build
```

### 安装到设备
```bash
# 需要连接 Android 设备或启动模拟器
./gradlew installDebug
```

### 清理构建
```bash
./gradlew clean
```

### 生成 APK
```bash
./gradlew assembleDebug
# APK 位置: app/build/outputs/apk/debug/app-debug.apk
```

## 功能特性

### UI/UX
- 无 ActionBar 主题，界面简洁
- 相机页面全屏显示 + 保持屏幕常亮
- 拍照和录视频强制竖屏
- 录制时实时显示时长
- Material Design 风格按钮和图标

### 性能优化
- 使用 ExecutorService 处理相机操作
- Glide 高效加载和缓存缩略图
- ListAdapter + DiffUtil 优化列表更新
- 生命周期管理，及时释放资源

### 文件存储
- 使用 MediaStore API 规范存储媒体文件
- 文件命名: `yyyyMMdd_HHmmss.jpg/mp4`
- 存储位置: `外部存储/DCIM/Camera/`
- 自动添加到系统媒体库

## 开发历史

项目按功能模块分阶段开发，每个阶段都有对应的 Git 提交：

```
7bd8106 优化和测试
7f56f34 实现相册浏览功能
ed3f7f1 实现录视频功能
cf416a8 实现拍照功能
eade4a8 实现主页导航
699d338 配置项目依赖和权限
331385d 初始化项目
```

## 已知问题

### 弃用警告
- `setTargetResolution()` API 已弃用，但仍可正常使用
- CameraX 1.5.1 推荐使用更灵活的分辨率配置方案

### 兼容性
- 最低支持 Android 8.0 (API 26)
- 需要设备支持 Camera2 API
- 部分低端设备可能不支持 FHD 录制

## 常见问题

### Q: 为什么照片/视频没有保存？
A: 检查存储权限是否授予。Android 10+ 使用 MediaStore API，无需传统存储权限，但需要授予媒体权限。

### Q: 为什么录视频没有声音？
A: 检查麦克风权限是否授予。录视频需要同时授予相机和麦克风权限。

### Q: 为什么相册是空的？
A: 相册只显示 `DCIM/Camera/` 目录的文件。确保已拍摄照片或视频，并且授予了存储权限。

### Q: 如何切换画幅？
A: 当前版本固定 3:4 画幅，不支持切换。可通过修改 `setTargetResolution()` 参数自定义分辨率。

## Git Commit Guidelines

遵循项目 Commit 规范：

```
简短描述

详细说明：
- 变更点1
- 变更点2

Co-Authored-By: weizi <1012126908@qq.com>
```

## 许可证

本项目仅用于学习和测试目的。

## 联系方式

如有问题，请联系: weizi <1012126908@qq.com>

