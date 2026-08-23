# M1 温度变送器排查纵向闭环验证

- 日期：2026-08-23
- 设备：`ThermalAssistant_API36`，Android SDK 36，x86_64
- 状态：M1 退出条件已满足

## 已贯通路径

1. 首页进入“测点排查”。
2. 输入变送器量程、实测 4–20 mA 电流和 DCS 示值。
3. 共享计算核心将电流换算成工程量。
4. 确定性规则引擎判断一致、DCS 缩放不一致、信号越界或输入无效。
5. 结果页显示计算值、偏差、候选原因和下一步。
6. 用户保存结果到真实 Room 数据库，并在记录页查看。
7. “快速换算”可把结构化量程、电流和结果带入排查表单。
8. 记录详情使用类型化 `Long` ID 导航，显示原始量程、两项实测值、换算值、偏差、候选原因和下一步。

## 自动化证据

完整回归命令：

```powershell
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug connectedDebugAndroidTest --no-configuration-cache
```

结果：`BUILD SUCCESSFUL`，162 个任务；计算核心 5 个测试、温度变送器规则 4 个测试、API 36 纵向闭环仪器测试 1 个，Lint 与 APK 构建均通过。

`VerticalSliceTest` 操作真实 Compose 页面，生成“不一致”结论，等待 Room 事务成功后进入记录页，重建 Activity 后确认记录仍可见并打开详情。

## 真实进程重启证据

另以 Debug APK 独立执行以下黑盒路径：安装 → 冷启动 → 系统无障碍树点击“测点排查” → “开始一致性检查” → “保存记录” → `am force-stop` → 冷启动 → “排查记录”。最终系统树中找到持久化文案：

```text
processRestartPersistence=PASS
record=实测电流与 DCS 示值在允许偏差内一致
historyDetail=PASS
```

- APK：`app/build/outputs/apk/debug/app-debug.apk`
- 大小：12,303,969 字节
- SHA-256：`C59DD8BBB8339D1D7DC4385433E513D2F4926BFB0B3562E11187EE1AD31B44E0`

进程重启后的记录页截图：

![API 36 排查记录](artifacts/m1/thermal-assistant-m1-history.png)

记录详情页：

![API 36 记录详情](artifacts/m1/thermal-assistant-m1-detail.png)
