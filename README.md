实现相机基础功能，单独提取相机的功能，用来测试和验证相机的部分功能。



基于 CameraX 实现基础功能：拍摄照片，拍摄视频，查看拍摄后的照片和视频。

1. 拍摄照片
   - 使用 androidx.camera.view.PreviewView 进行预览
   - 支持切换前后摄像头
   - 画幅 3:4，不用支持切换画幅
2. 拍摄视频
   - 支持切换前后摄像头
   - 画幅 3:4，不用支持切换画幅
   - 支持录制音频
3. 查看照片
   - 只需简单支持查看图片和视频即可，无需复杂实现
   - 拍摄后的照片和视频，存储在外部存储 sdcard/DCIM/Camera/ 目录下
4. 页面设计
   - 打开应用首页展示两个按钮，拍照和录屏，点击跳转对应功能的 Activity
   - 拍照和录屏，底部是拍照按钮，录屏的区别是，点击开始录制后，按钮变成停止，点击后停止录制。
5. 权限
   - 进入对应页面申请拍照和录屏和录音等权限
   - 进入应用申请外部存储权限



CameraX 的版本是 1.5.1，依赖如下：

```
def camerax_version = "1.5.1"
implementation "androidx.camera:camera-core:${camerax_version}"
implementation "androidx.camera:camera-camera2:${camerax_version}"
implementation "androidx.camera:camera-lifecycle:${camerax_version}"
implementation "androidx.camera:camera-video:${camerax_version}"
implementation "androidx.camera:camera-view:${camerax_version}"
implementation "androidx.camera:camera-extensions:${camerax_version}"
implementation "androidx.camera:camera-effects:${camerax_version}"
```
