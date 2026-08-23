# M0 工具链与项目骨架验证

- 日期：2026-08-23
- JDK：17
- Gradle Wrapper：9.4.1
- Android Gradle Plugin：9.2.0
- Android SDK：compileSdk 37、targetSdk 36、minSdk 26、Build Tools 36.0.0
- 测试设备：`ThermalAssistant_API36`，Android SDK 36，x86_64
- 兼容设备：已创建 `ThermalAssistant_API26`，留待纵向闭环阶段执行兼容验证

## 自动化证据

在仓库根目录运行：

```powershell
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug --no-configuration-cache
```

结果：`BUILD SUCCESSFUL`，101 个任务完成；纯 JVM 冒烟测试通过，Android Lint 通过，Debug APK 生成。

Windows 下 Gradle 测试进程不能可靠处理当前中文工作区路径。`scripts/gradlew-safe.ps1` 会在系统临时目录创建指向同一仓库的稳定英文目录联接，再调用仓库内的 Gradle Wrapper；源码仍保留在原位置。

## Android 启动证据

- APK：`app/build/outputs/apk/debug/app-debug.apk`
- 大小：11,910,806 字节
- SHA-256：`610BEDDDC222E4B4C3ADA9CAC8D734DF79C7179A53937535A90ADB750A3073EA`
- `adb install -r`：`Success`
- 冷启动：`Status: ok`，`LaunchState: COLD`
- 前台 Activity：`cn.xzh.thermalassistant/.MainActivity`

首页实机渲染截图：

![API 36 首页](artifacts/m0/thermal-assistant-m0.png)
