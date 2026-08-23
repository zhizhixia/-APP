# NIST SRD 60 黄金数据

来源：NIST ITS-90 Thermocouple Database，DOI `10.18434/T4S888`。

下载地址模式：`https://its90.nist.gov/downloadFiles/type_<分度号>.tab.txt`。

八份原始表于 2026-08-23 下载，未改写；实现系数由仓库根目录的 `tools/generate-nist-thermocouple-coefficients.ps1` 机械生成。每份文件的 SHA-256 同时写入生成的 Kotlin 文件注释，测试逐个表点验证参考函数，允许误差为原表 0.001 mV 修约量的一半加浮点余量。
