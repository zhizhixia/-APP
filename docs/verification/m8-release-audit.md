# M8 发布审计与交付证据

- 日期：2026-08-24
- 构建环境：Windows，JDK 17，Gradle 9.4.1，Android SDK Build Tools 36.0.0
- 交付版本：0.1.0（versionCode 1），最低 Android 8.0 / API 26
- 结论：批准的软件范围已完成并形成真机验收候选包；第一版正式验收仍等待当前 Android 真机离线走查

## 自动化与构建

```text
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug :app:assembleRelease
BUILD SUCCESSFUL
JVM: calculation-core 29，diagnostic-engine 15，content-model 6；共 50，失败 0
Lint: 0 errors，4 warnings

.\scripts\gradlew-safe.ps1 :app:connectedDebugAndroidTest :data-local:connectedDebugAndroidTest
API 26: app 11，data-local 5，失败 0
API 36: app 11，data-local 5，失败 0

git diff --check
通过（仅提示工作区 LF/CRLF 转换，不存在空白错误）
```

Lint 的 4 项警告均为已批准工具链/目标版本提示，无错误。Release 变体可构建出 `app-release-unsigned.apk`，但因为仓库和本机未配置所有者发布密钥，它不是可交付正式包。

## APK 身份与完整性

- 文件：`dist/thermal-assistant-0.1.0-debug.apk`
- 大小：14,140,252 字节
- SHA-256：`9C820E687FD42E70060DE4AB437EC02DCE5E23E6C0218EA5F4B92709C4DB0C0F`
- 签名验证：APK Signature Scheme v2 通过，1 个签名者
- 证书：`C=US, O=Android, CN=Android Debug`
- 用途：内部测试与真机试用，不作为应用商店正式发布包

## 权限、隐私与敏感信息

`aapt2 dump permissions` 显示：

- `android.permission.INTERNET`：仅用于用户主动检查未来的资料更新。
- `cn.xzh.thermalassistant.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`：AndroidX 生成的应用内非导出接收器保护权限。
- 未申请存储、位置、相机、麦克风、蓝牙或通讯录权限。

仓库凭据模式扫描未发现私钥、API Key 或访问令牌；应用源码扫描未发现 `Log.*`、`println` 或 `printStackTrace` 调用。生产更新私钥不在仓库中。

## 离线运行

- API 26：关闭 Wi-Fi/移动数据后冷启动，`cn.xzh.thermalassistant/.MainActivity` 恢复，首页与内置资料版本可见。
- API 36：关闭 Wi-Fi/移动数据后安装最终 APK 并冷启动，Activity 返回 `Status: ok`、`LaunchState: COLD`，首页包与“热控助手”文本可见。
- Android 测试覆盖全部换算页面、结构化换算带入、完整排查表单与测量、离线知识/来源搜索、详细草稿恢复、记录保存/重建/删除、数据库 2→4 迁移和未配置更新服务的可理解失败。

## 尚需完成

1. 在真实 Android 手机上完成 `acceptance-ledger.md` 所列离线最小走查。
2. 正式发布前生成并安全保管发布密钥，以该密钥签名 Release APK。
