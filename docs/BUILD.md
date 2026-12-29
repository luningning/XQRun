# 构建与版本发布

## 环境

Windows PowerShell、Python 3.8+、JDK 17、Android SDK platform 35、build-tools 35.0.0、platform-tools。使用 build.py，无需 Gradle 或在线下载。可覆盖环境变量如下。

| 变量 | 默认 |
|---|---|
| XQ_JDK | D:/Android/jdk/jdk-17.0.21.1+2 |
| XQ_SDK | D:/Android/SDK |
| XQ_VENDOR | 用户 Downloads 下的 com.xqiao.reborn.mobile_2.0.6.7.apk |

在根目录运行以下命令。

~~~powershell
python test.py
python build.py
powershell -NoProfile -ExecutionPolicy Bypass -File .\install.ps1
~~~

构建检查原始 APK SHA-256，运行 JVM 测试，编译资源和 Java，D8 打包，合并原厂 DEX 及 MMKV，zipalign、签名、检查权限。构建产物位于 dist。生成的 build/local-debug.p12 为本机调试签名，只在原工作区保留。解压源码后重新生成的密钥无法覆盖旧签名安装。不要删除原密钥或把它提交给代码仓库。

## 发版

1. 按语义版本更新 VERSION。版本码为主版本 × 10000 + 次版本 × 100 + 修订号，后两项均小于 100。同步更新 CHANGELOG 和对应 RELEASE 文档。
2. 构建并检查 dist 的版本、包名、ABI、签名和权限：0.9.0 起为 NAS WebDAV 同步保留 `INTERNET`，仍不应出现其他未声明网络权限；检查升级后隐私说明涵盖运动大屏和自动备份。按 TESTING 完成回归并记录真机、固件、日期与结果。
3. 运行 python package.py 生成源码和安装包合集。源码合集仅用于本地归档。公开发布前核对依赖授权，单独上传已签名的 APK 至 GitHub Releases。保留历史版本及密钥。
4. 回退时优先使用共存的旧诊断应用，先断开新版。Android 默认禁止降级安装；请勿在无备份时卸载。
