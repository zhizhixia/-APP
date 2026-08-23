# 第三方组件与数据说明

本项目源码未复制参考 GitHub 项目的实现文件。算法根据公开标准关系独立实现；标准正文未打包进应用。

## 运行与构建依赖

- AndroidX（Activity、Compose、Lifecycle、Navigation、Room、DataStore、Test）：Apache License 2.0，版权归 Android Open Source Project 贡献者所有。许可证：https://www.apache.org/licenses/LICENSE-2.0
- Kotlin、Kotlin Coroutines、kotlinx.serialization：Apache License 2.0，版权归 JetBrains 与贡献者所有。许可证：https://www.apache.org/licenses/LICENSE-2.0
- Gradle Wrapper：Apache License 2.0，版权归 Gradle, Inc. 与贡献者所有。许可证：https://www.apache.org/licenses/LICENSE-2.0
- JUnit 4 / JUnit 5：Eclipse Public License 1.0 / 2.0；仅用于测试，不作为应用功能代码。

## 参考数据

- NIST Standard Reference Database 60（ITS-90 热电偶 B/E/J/K/N/R/S/T 表）：测试资源保留原始下载字节与 SHA-256，用于验证独立实现的多项式。NIST 数据与使用说明：https://srdata.nist.gov/its90/main/
- IEC、ISO、NAMUR 和制造商资料：应用只保存标题、版次、链接、审核日期和项目编写的简要工程说明，不分发受版权保护的标准正文。逐项来源见 `docs/sources/offline-content-sources.md`。

若未来复制或修改第三方源码、图像或数据文件，必须在合入时补充相应版权声明、许可证文本和文件级来源。
