# 本地资料更新测试源

此目录只提供固定文件的本地 HTTP 服务，不生成签名、不保存生产私钥。

测试包目录必须包含 `manifest.json` 与 `content.json`。运行：

```powershell
.\tools\test-update-server\serve.ps1 -PackageDirectory C:\tmp\thermal-update-fixture
```

应用正式配置仅接受 APK 内固定的 HTTPS 地址与 P-256 公钥。本地服务用于开发环境故障注入；自动化集成测试使用运行时临时测试密钥，见 `ContentUpdateIntegrationTest`。
