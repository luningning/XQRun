# 测试记录 · 0.9.1

本文件只记录当前验证范围和未验证项。旧版逐修订测试日志已合并移除，不能把旧结论当作本版真机结果。

## 自动测试（python test.py）

全部通过：

- `WorkoutTest`：159 帧离线回放（累计约 8.208 m）、状态机、故障/陈旧、超时、暂停、停止优先、连续目标合并；状态 2「停止中」不积分、只允许 STOP、STOP 待 IDLE 零速确认；心率专用 `hrTarget`（含 0.3/0.8 步长）及普通调速五档步长。
- `CourseTest` / `PanelTest`：12 门课程、24 轮离线模拟、12 组合成速度；阶段、循环、暂停、自动调速、横屏方向与锁定；`HeartAuto.rearm` 保留启用并重置等待/冷却。
- `HistoryTest` / `GoalRunTest` / `SettingsTest`：暂停、功率、分段、目标阈值与一次停止、每日距离目标与心率设置范围。
- `DailyTotalsTest` / `DurationTextTest` / `TrainingSnapshotTest`：本日累计口径、中文时长、训练快照往返与损坏/越界拒绝、暂停恢复、自动意图。
- `HeartAutoTest`：标准 BLE 心率 8/16 位、接触位、短包/超范围；5 秒新鲜、10 秒平均、10 秒起始等待、20 秒冷却、最大/最低限幅、陈旧不动作、取消后不动作。
- `SyncManifestTest`：NAS manifest 往返、路径穿越、数量/哈希/边界、SHA-256 测试向量。
- `tests/storage.py`：SQLite 基线、检查点、恢复、排除测试、合并不重复、回滚；偏好/权限/备份/主界面刷新/扫描连接等源码断言；完整回滚 replace 分支、NAS 绑定/权限断言。

另在开发机执行了临时 HTTPS WebDAV 集成测试（JDK `HttpsServer` + 自签 PKCS12）：系统信任拒绝自签、获取并固定 SHA-256 指纹、错误指纹拒绝、MKCOL、PUT 临时文件、MOVE、manifest 上传/读取、快照按大小/哈希下载、DELETE 均通过。该测试不等同于真实 Android + 飞牛 NAS 验收。

## 构建与打包（python build.py）

- 通过。包名 `local.xq.run`，版本 `0.9.1`，版本码 `901`，minSdk 26，targetSdk 35，ABI `arm64-v8a` / `armeabi-v7a`。
- 签名 v2/v3 通过，证书与旧版一致；权限为蓝牙/旧版定位及 `INTERNET`（仅 NAS 同步），无其他权限。
- APK 大小 17,065,240 字节；SHA-256 `5f9a5da7dbd8410067f91dce3bcdf6212882f9bde799d3cd8b1c55c4411e90f0`。
- 仓库不包含 `dist` APK、`build` 签名密钥、原厂 APK、设备绑定地址或 NAS 凭据。

## 真机记录

- 已在 Android 手机上覆盖安装 `0.9.1 / 901` 并冷启动；原有数据与设置保留，进程正常。
- 0.8.3 起完成过设备扫描、心率/跑步机绑定的页面改造与多次真机安装启动；本版对旧功能执行了上述 JVM 回归。
- 隐私清理：当前文档和源码中不写入手机构建序列号、蓝牙设备地址、NAS 地址或密码；普通安装命令示例已改为占位符。

## 未验证 / 需真机确认

- **真实 NAS**：没有在此环境配置用户的飞牛 WebDAV 地址和账号，未做真实上传、真实下载和完整回滚验收；`NasStore` 的 Android Keystore 密码加解密、自签证书确认弹窗、真实飞牛 WebDAV 方法兼容性和恢复后页面刷新需解锁手机配置后确认。
- **完整回滚**：Android SQLite 上清除 runs/points/plans/stars/偏好、替换 baseline 与蓝牙绑定及失败回退只有源码/编译与既有 SQLite 合并测试，应在已有本机 V2 JSON 备份的前提下先用测试数据验收。
- **心率/跑步机真实链路**：乐心手环5s 标准 BLE 实际通知、跑步机扫描/绑定/断开 UI、状态 2 实际回传、心率自动调速与手动新基准、目标跑心率卡布局都需空载并确认实体停止键可用后验收。自动化只使用离线数据，不驱动真实设备，不替代真机。
