# 声光定（VoiceTorch）— 红米 K70 语音定时手电筒

专为 **Redmi K70（Xiaomi HyperOS / Android 14+）** 设计的语音定时手电筒 Android 完整工程（Kotlin + Jetpack Compose）。

## 已实现功能
- **中文语音控制**：支持“打开手电筒五分钟”“开灯半小时”“10分钟后关灯”“延长五分钟”“调亮/调暗”“SOS”“关灯”等口语指令。
- **精准息屏定时**：采用 Android 14+ `Foreground Service (specialUse)` + `AlarmManager.setExactAndAllowWhileIdle` 双重保障，息屏休眠也能准时关灯。
- **多档亮度调节**：自动检测 Android 13+ Camera2 闪光灯亮度分级能力，支持滑块与语音调光。
- **通知栏快捷控制**：锁屏/状态栏实时显示倒计时，支持一键「+5分钟」和「立即关闭」。
- **纯黑 OLED 界面**：适配 K70 2K OLED 屏，内置一键跳转 HyperOS 省电设置按钮。

## 打包安装到红米 K70（两种方式）

### 方式一：Android Studio 本地编译安装（推荐）
1. 解压本压缩包，使用 **Android Studio (Jellyfish / Ladybug 或更高版本)** 打开 `VoiceTorch` 目录。
2. 等待 Gradle 自动同步完成。
3. 在红米 K70 上打开 **设置 → 我的设备 → 全部参数与信息 → 连续点击 OS 版本号** 开启开发者模式，然后在 **更多设置 → 开发者选项** 中开启 **USB 调试** 与 **USB 安装**。
4. 用数据线连接电脑，点击 Android Studio 顶部 **Run ▶** 即可直接安装到手机。

### 方式二：GitHub Actions 免装环境云端编译 APK
1. 在 GitHub 新建一个仓库，将本目录全部文件上传（保留 `.github/workflows/build-apk.yml`）。
2. 打开仓库的 **Actions** 页面，等待自动构建完成（约 2–3 分钟）。
3. 在构建详情页的 **Artifacts** 中下载 `VoiceTorch-RedmiK70-debug`，解压得到 `app-debug.apk` 发到手机安装即可。

## 红米 K70（HyperOS）推荐设置
安装后点击 App 右上角电池图标进入应用信息页：
1. **省电策略** → 选择 **无限制**（防止长时间定时被系统杀后台）。
2. **通知管理** → 允许 **锁屏通知**（方便息屏/锁屏直接查看倒计时或关灯）。
