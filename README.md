# 热控助手

面向热控现场工作的中文 Android 离线助手。第一版覆盖温度测点排查、工程换算、离线知识与本地记录；无账号、广告、遥测或云端 AI。

## 已实现能力

- 温度排查：热电阻直入、热电偶直入、温度变送器、就地/DCS 不一致；覆盖八类异常和类型化证据。
- 温度换算：Pt100/Pt500/Pt1000、Cu50/Cu100，以及 B/E/J/K/N/R/S/T 热电偶和冷端补偿。
- 通用工具：任意线性信号、2–21 点校验表、温度/压力/流量单位、密度换算、差压流量、静压液位。
- 离线知识：7 张首批知识卡、来源/版本/审核日期、全文检索。
- 本地数据：草稿、排查记录、收藏、最近工具、常用量程和显示设置。
- 资料更新：用户主动触发、SHA-256 与 ECDSA P-256 签名验证、事务切换和上一版本回退；正式服务当前未配置。

## 安装现有测试版

交付 APK：`dist/thermal-assistant-0.1.0-debug.apk`（Android 8.0 / API 26 及以上）。

1. 在手机系统设置中允许当前文件管理器或浏览器“安装未知应用”。
2. 把 APK 复制到手机并点击安装。
3. 可用 `dist/SHA256SUMS.txt` 核对文件完整性。

这是由 Android Debug Key 签名的内部测试版，不应用作应用商店正式发布包。后续正式版必须由所有者保管的发布密钥签名；Debug 版与正式版不能依赖同一升级签名链。

## 离线与安全边界

- 核心计算、排查规则、知识卡、搜索和记录完全离线。
- 唯一网络权限用于用户在设置页主动检查资料更新；应用不后台自动更新。
- 应用不连接、读取或控制 DCS、PLC、校验仪或现场仪表，不执行强制、短接、旁路或在线组态修改。
- 排查结果是可核查的工程辅助，不替代工作票、设备手册、联锁保护要求和现场安全规程。

## 本机构建与验证

需要 JDK 17 和 Android SDK。Windows 项目路径含中文时使用：

```powershell
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug
.\scripts\gradlew-safe.ps1 :app:connectedDebugAndroidTest :data-local:connectedDebugAndroidTest
```

安全构建脚本只在系统临时目录创建指向项目的英文目录联接，不复制或移动源码。

验证记录位于 `docs/verification/`；资料来源位于 `docs/sources/offline-content-sources.md`；实现规格与计划位于 `docs/superpowers/`。

完整开发过程、关键决策、纠偏记录和后续任务见 [`docs/DEVELOPMENT_PROCESS_AND_NEXT_STEPS.md`](docs/DEVELOPMENT_PROCESS_AND_NEXT_STEPS.md)。

## 已知限制

- 正式资料更新 URL 与生产签名私钥尚未部署；界面会明确显示“服务尚未配置”。
- 第一版不做汽包水位密度补偿、完整孔板设计、阀门选型或 PID 整定。
- 当前自动化与黑盒运行证据来自 API 26 和 API 36 模拟器；最终投用前仍应在使用者的真实 Android 手机上完成离线现场验收。
