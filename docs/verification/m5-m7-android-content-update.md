# M5–M7 Android 交互、离线资料与更新验证

- 日期：2026-08-24
- 环境：Windows，JDK 17，Gradle 9.4.1，Android API 26 / API 36 模拟器
- 结论：M5、M6、M7 退出条件已由自动化测试与模拟器证据覆盖

## M5：Android 交互与本地数据

- 页面：首页、换算分类、九类换算详情、完整温度排查、分层结果、知识、记录、详情、设置。
- 计算：界面直接调用 `calculation-core`，没有复制公式到 UI。
- 排查：四类回路与八类异常均可选择；证据状态使用类型化枚举；结果展示事实/规则结论、矛盾点、候选原因和下一步安全检查。
- 状态：DataStore 保存排查草稿、主题、大字号、高对比度和显示精度；Activity 重建后草稿恢复。
- Room：保存完整排查记录、证据、矛盾、用户结论；删除前显示确认对话框；收藏与最近工具持久化。
- 迁移：2→3 迁移测试从真实旧表结构创建数据库，运行正式迁移并由 Room 校验最终 Schema，同时验证旧记录保留。
- 无障碍：主要控件使用 Material 默认触控尺寸；状态不只依赖颜色；关键控件具有测试标签；现场模式支持 1.25 倍字体和高对比配色。

## M6：离线知识

- 内置 7 张知识卡：热电阻、热电偶、温度变送器、压力开关、压力变送器、差压流量、静压液位。
- 每张卡均显示来源标题、版本/版次、发布方和审核日期。
- `ContentValidator` 拒绝不兼容 Schema、重复/非法 ID、孤立引用、缺失来源、非法日期、行列不一致和禁止现场动作。
- 首次启动先校验内置 JSON，再在 Room 事务中导入并激活；当前内容不可用时重新导入只读内置版本。
- FTS4 全文检索离线运行；导入、检索、切换与回退在 API 26/36 通过。
- JSON Schema：`content-bundle.schema.json`、`update-manifest.schema.json`。

## M7：更新与回退

- 清单签名输入采用固定 UTF-8 `key=value\n` 顺序，不包含签名字段；SHA-256 使用小写十六进制。
- 验证顺序：5 MiB 上限、声明大小、SHA-256、Schema、最低应用版本、ECDSA P-256/SHA-256、严格 JSON、内容引用。
- APK 内保存固定验证公钥；正式更新地址尚未配置且只能随 APK 变更。用户主动点击检查时会得到明确错误，核心离线功能不受影响。
- HTTP 下载先写应用缓存临时文件，设置连接/读取超时，校验完成后删除；仅验证和事务导入成功才切换当前版本。
- 保留内置版本与上一成功版本，支持手动回退。
- `ContentUpdateIntegrationTest` 使用运行时临时测试密钥和内存测试源验证成功切换；坏哈希测试验证旧内容及用户排查记录不变；随后验证手动回退。
- 仓库不含生产私钥；`tools/test-update-server` 只服务现成固定测试文件。

## 自动化证据

```text
.\scripts\gradlew-safe.ps1 test lintDebug assembleDebug :app:connectedDebugAndroidTest :data-local:connectedDebugAndroidTest
API 36: BUILD SUCCESSFUL；app 6 tests；data-local 4 tests

.\scripts\gradlew-safe.ps1 :app:connectedDebugAndroidTest :data-local:connectedDebugAndroidTest
API 26: BUILD SUCCESSFUL；app 6 tests；data-local 4 tests
```

其中纯 JVM 证据还包括：12,026 个 NIST 表点、计算核心 25 项测试、诊断引擎 9 项测试与 16,384 条证据组合路径（见 M2–M4 验证文档）。

## 人工黑盒证据

- API 26 冷启动：`mResumedActivity = cn.xzh.thermalassistant/.MainActivity`。
- UIAutomator 树确认首页中文内容、两大入口、内置资料版本与四项底部导航可访问。
- 截图：
  - `artifacts/m5-m7/api26-home.png`
  - `artifacts/m5-m7/api26-conversions.png`
  - `artifacts/m5-m7/api26-knowledge.png`

## 保留的非阻断警告

- lint：0 errors；旧 target API、锁定工具链版本属于批准实施计划的版本锁定提示。
- 正式资料更新服务尚未部署，因此生产环境只验证了“未配置服务”错误；合法/非法包切换由本地签名集成测试证明。
