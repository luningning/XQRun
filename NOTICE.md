# 第三方依赖与来源

本项目使用用户本地 OVICX 2.0.6.7 的未修改 DEX 与两种 ARM ABI 的 libmmkv.so。APK 包含原厂 DEX 全量代码，未完成依赖裁剪；未使用原厂清单、登录页或从其服务器获取配置。代码包不包含原始厂商安装文件。原厂组件及其第三方库各自权利归相关权利人，未核实公开再分发许可。本包仅供设备所有人本机互操作测试。

产品参考 https://github.com/bejaylee/xiaoqiao-treadmill 的离线运动功能，未复制其 Wi-Fi 协议栈或图片。界面以本次会话的乔跑设计图为依据，图标为矢量重绘。

0.9.0 起 App 申请 `INTERNET` 权限，仅用于用户主动配置的 HTTPS WebDAV 连接（我的 → 数据管理 → NAS 同步）。默认不联网；不接入第三方统计、账号或云服务。WebDAV 使用 Android/JDK 自带 HTTPS 实现，未新增第三方网络库。用户主动上传的 NAS 快照包含全部记录、设置、个人资料和蓝牙设备绑定；NAS 密码通过 Android Keystore 本机加密保存，不进入快照或日志。
