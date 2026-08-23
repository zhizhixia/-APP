# 热控助手

面向热控现场工作的 Android 离线助手。当前项目正在按已批准规格分里程碑实现。

## 本机构建

本项目需要 JDK 17 和 Android SDK。Windows 下，如果项目路径包含中文，请使用安全构建入口，避免 Gradle 测试进程的路径编码问题：

```powershell
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug
```

脚本只会在系统临时目录创建一个指向当前项目的英文目录联接，不会复制或移动源码。
