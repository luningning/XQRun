# 架构和数据字典

## 决策 001 · 保留已验证的离线链路

0.3.0 采用 Java 8 源码、Android Views、JDK 17 和原生构建工具。因本机缺少 Compose 离线缓存，本版未接入 Kotlin、Compose、Room。将来可在保留适配器协议和纯 JVM 回归测试的前提下替换 UI。只借鉴 Wi-Fi 项目的产品布局思路，未移植 TCP、UDP 或配网协议。

## 模块

- Treadmill 独占扫描、设备筛选、原厂 SDK 初始化、回调和控制。每次连接分配代号，丢弃旧连接回调。复制原始属性表后再切换主线程。
- Main 管理生命周期、权限、调速合并、导航和 SharedPreferences。仅用户点击触发命令。前台刷新周期 400 ms，设备回调也触发刷新。
- Workout 不依赖 Android。保存当前状态、时间积分和命令确认条件。控制值以 0.1 km/h 为单位，只有适配层发送前转为浮点 km/h。
- Home、Dial、Ui、NavIcon 负责运动界面，Previews 提供另外三个静态页面。图标为本项目矢量重绘。
- 数据流为 SDK → 属性快照 → Workout → Home。控制流为用户 → Main 复核 → Workout.request → Treadmill.send → 回报确认。

## 蓝牙属性

| ID | 内容 | 处理 |
|---|---|---|
| 0,1,2 | 距离、热量、步数 | 旧日志持续为零，不作为正式统计来源 |
| 5 | 工作状态 | 1 变速、3 运行、4 暂停、5 待机、6 启动。4 需真机回归，未知码直接显示 |
| 6 | 秒 | 运行时设备计时，未提供则用本机有效时长 |
| 7,8 | 实速、目标 | 原值除 10 |
| 12,13,15 | 人体标志、故障码、功率 | 原厂映射；功率按 W 展示，未独立标定 |

## 统计和控制

连续运行帧时间间隔不超过 1500 ms 时，用两帧速度均值乘以时间积分。米数增量 = (前速度原值 + 后速度原值) × 毫秒 / 72000。均速由有效米数和有效时间计算。设备计时可能包含手机未连接的时段，估算距离不会追补。配速 = 3600 / km/h，单位秒每公里。热量用 kg × km 粗估，不区分坡度和走跑，空载不代表人体消耗。每约 2 秒累计以及进入后台、结束时落盘。

首次调速立即写入，连续点击从本地目标累加。150 ms 写入间隔内仅保留最新值。停止、暂停、切后台及断开取消待发写入。设备反馈连续两帧一致完成核对。停止后按状态 5 且速度为 0 清空单次指标，保留累计。10 秒未确认锁定一般控制，停止请求仍可用。重连后重新获取状态。无控制重放、无定时启动。蓝牙命令不是硬件急停。

## 决策 002 · 快捷启动

Workout.launch 只接受有效的用户操作。待机沿用三帧零速、无故障、设备目标 1.0 的条件，暂停恢复需两帧稳定。queued 只保存本次启动意图，不持久化、不跨连接。前台收到连续两帧稳定运行后由 followUp 取出一次目标，目标一致时无需补发。停止、离开运动页、进入后台、断开、超时、故障均取消后续调速。预设存于 SharedPreferences 的 preset0 至 preset3，单位 0.1 km/h。

## 决策 003 · 本地课程

Course 定义模板、阶段和循环展开。CourseStore 使用 courses.db，plans 存自建计划和 JSON 阶段，stars 存收藏。Courses 管理浏览、编辑和详情。Lesson 是纯 Java 时钟。Training 在同一 Activity 内跨标签持有会话。模拟使用单调时钟，真实课程从设备样本取时间，自动模式等待稳定反馈才推进，墙钟时间可长于标称时长。手动覆盖仅改当前段，面板变速可能使自动模式退出。停止优先。Coach 只选择无需联网的中文语音。Main.render 按页面控制公共按钮可见性。


## 0.5.4

Main.data 在 Workout 清零前通知 Journal，采样后读取有效时间和里程。History 在内存计算功率及分段。Journal 单线程串行事务写 history.db，runs 表含课程计划快照和体重，points 按相对毫秒保存采样及状态变化，baseline 一次性保存旧累计。重启把未完成记录转为中断。Records 和 Trace 只读汇总和曲线，Archive 经系统文档选择器读写，PosterProvider 仅授权单张临时 PNG。记录模块没有设备控制调用。


## 0.6.4

Profile 负责个人中心与各子页面，MillArt 本地绘制设备示意图。Goals 统一周月目标计算和偏好范围校验。Records 保留两个一级页状态，管理模式复用记录详情。runs.status 新增 3 表示待保存，无需重建表。Diagnostics 使用 1000 行内存队列，可选写入私有目录。Treadmill.Events 传递状态回调名称，SDK 属性与应用请求按来源分别记录。Archive 以 XQRun-2 头和 Extras 元数据扩展旧数组，兼容 XQRun-1，按 UUID 合并运动与课程。恢复先校验设置和课程。课程库、记录库和偏好跨存储，无跨库原子提交保证。


## 0.7.4
GoalSetup 管理设置及 runGoals 偏好，Extras 负责备份。
GoalRun 用纯 Java 记录目标值和首次越线状态。
Training 复用课程启动与调速，独立判定目标完成，不按课程阶段时钟结算。
Main 仅在有设备回调时检查达标，目标停止优先取消待发调速。
Journal 在 Workout 清零前结算，plan 列用 T分钟:速度十分位或 D百米数:速度十分位标识目标跑。
Archive 和 Records 同步识别，旧课程格式不变。



## 0.8.0
Main 在同一 FrameLayout 内切换原页面和 WidePanel。Activity 接收方向、窗口尺寸变化，不在旋转回调创建新蓝牙连接、会话或下发速度。PanelState 处理方向阈值与锁定，WidePanel 在前台监听传感器，读取现有 Workout、Lesson、GoalRun 状态，沿用已有控件和动作。无新服务和权限。


## 0.8.1
DailyTotals 为纯 Java 按本地开始日期聚合已保存的非测试、非待保存记录，Records 查询后缓存供日历和 Training 复用；Training 的本日累计另加 Journal 当前会话的实时 meters 与 active。普通课程的实时页及 WidePanel 不再创建或展示快捷档，保留加减速与原控件动作。Lesson 区分 autoChoice（用户选择的自动模式）与 auto（当前是否允许自动调速）：interrupt 只暂停并关闭 auto，显式 resume 在 autoTargetValid 时恢复；面板改变目标或进入停机流程调用 cancelAuto。返回前台及权限回调不发送启动、继续或调速，只有用户点继续且状态复核通过后才恢复自动跟随。无新权限、服务、蓝牙协议或表结构。


## 0.8.2
DurationText 为纯 Java 中文时长格式化，Training/WidePanel 共用 `todayTime` 偏好切换本日累计距离或时间，旧备份缺少该键时为距离。Goals 数组扩为五项并新增 goal4 / on4，Extras 布尔白名单扩展 on[0-4] 与 todayTime，Goals.valid 接受 goal[0-4]；旧备份缺键沿用默认值。TrainingSnapshot 是独立带版本文本快照，只捕获真实普通课程且不保存命令或锁；Training 使用单独的 training-state SharedPreferences，不进入 Extras 备份。Main 在蓝牙断开时对可恢复普通课程调用 detach 而非 end，Journal 仍将已采集段保存为中断；进程重启时 Training 构造恢复 Lesson 为暂停/自动关闭，Main 在首次新鲜数据或 onResume 且数据新鲜时调用 reconnect 仅切到训练页，不发送命令。显式继续/接管经原 Workout 状态复核后才恢复计时及 autoChoice；明确结束、完成、停止或重新开始清除快照。无新权限、服务、蓝牙协议或数据库表变更。


## 0.8.3
DeviceBindingStore 使用独立 device-bindings 本机偏好保存跑步机/心率设备的名称与地址，不进入 Extras 或诊断；Treadmill 的扫描与 attach 改用绑定地址，并新增通用附近设备发现列表；未绑定由 Main.connection 引导至 Profile 设备绑定页。HeartSensor 是独立 GATT central：扫描标准 BLE 设备（优先标记 0x180D），连接后订阅 0x2A37 通知，只读不写；HeartRate.parse 处理 8/16 位与接触位，HeartRate 维护 5 秒新鲜与 10 秒历史。绑定候选需收到首个有效样本才落盘。Home 指标 15 改读 HeartRate，其余编号稳定。HeartAuto 是纯 Java 控制器，只输出一次有界目标；Workout.hrTarget 以独立 hrStep 校验 RUN、fresh、pending=0、speed=target、stable>=2、误差不超过一步后写入 pending，复用 Main.write 发送。Training 在目标跑 startGoal 且心率新鲜时默认 start，tick/onFrame 前台评估，任何暂停/手动/面板改速/断连/后台/陈旧/设置变更/达标调用 cancel；不把心率开关或状态写入备份，不新增后台服务或自动调速恢复。Goals.valid 扩展 hrLow/hrHigh/hrMaxSpeed/hrStep，Extras 校验区间合法；旧备份缺键用默认值。


## 0.8.4
Main.ensureBluetooth 的契约修正为：权限已具备时立即执行传入动作并返回 true；缺失时保存为 pendingPermissionAction、发起申请并返回 false，授权回调恢复执行原动作，拒绝时清空。Main.connection 只传入 ble.scan，不再在调用后再手动 scan，避免重复或递归。Profile 的扫描绑定、直接连接心率、更换绑定等所有调用点沿用该契约，权限已授权的常规路径不再空操作。


## 0.8.5
Workout.STEPS / validStep 统一支持 {1,3,5,8,10}，Goals.valid 与 Profile 两处调速步长复用；validPreset 仍保持课程阶段0.5步进，Profile.apply 对旧偏好非法值回退0.5。HeartAuto.rearm(now) 在保持 enabled 的前提重置 startedAt 与冷却；Training.manual 对开启心率自动的目标跑设置 hrExpected=手动目标并 rearm，heartTick 在 RUN 稳定时把实体面板新目标同样认作新基准，phase=1 过渡等待不取消；onFrame 不再因面板调速 cancelHeartAuto。原退出条件保留。Training 目标页在 quick 区之后使用 78dp 心率卡：大号 hrValue、♥、bpm、hrNote 与右侧 Switch，renderHeart 同时更新开/关文字、区间、颜色与无障碍描述；WidePanel 的 target 顶部 info 前缀心率。Treadmill 的商厂连接状态监听处理 onUpdateConnectStatus 并 close；onBikeAutErr/onConnectErrResult 按 received 选择中断文案。Main.changed 在 render 后调用 Profile.refreshBindings 重建绑定页按钮。


## 0.8.9
Workout 新增 STOPPING=2，status 返回停止中；现有积分只在 RUN，canTune/allowed 已自然拒绝状态2，STOP 等 IDLE0 确认的既有逻辑保留，Home 主按钮/提示特判停止中，WidePanel 状态覆盖停止中，Training.onFrame/ heartTick 对状态2取消心率自动并暂停，GoalRun.stopped 仍只认 IDLE0。WidePanel 新增独立 goalScroll(ScrollView, verticalScrollBarEnabled(false)) 和 goalTiles，目标跑时隐藏原 tiles、显示 goalScroll；goalHeart 为 80dp 大号 Heart 卡，下接固定高度 2x2 的 goalStats/goalLabels 原四数据卡，总高超过视口可纵向滑动，不改变自由跑/普通课程权重布局。Training 竖屏心率卡前保留12dp间距。


## 0.9.0
NAS 支持手动操作与 FR62 后台任务。NasStore 使用 nas-sync 偏好保存 HTTPS WebDAV 目录、用户名、证书指纹和 lastId；密码用 AndroidKeyStore AES/GCM 加密封装，不进入其他备份。WebDavClient 使用 TLS 套接字，拒绝非 https URL；自签证书用 X509TrustManager 精确 SHA-256 指纹固定并在测试失败时用临时信任探测证书指纹，用户确认后重试。syncToNas 在 IO 线程先 prepare/readManifest 检查冲突，再在 Journal 单线程捕获 NasSnapshot（Archive.backupString+Extras+DeviceBindingStore），上传 .part MOVE 后写 manifest.tmp MOVE；manifest 是无敏感字段的 SyncManifest 文本。restoreLatest 下载后校验 size/SHA/id/count，提交 Journal.worker 捕获本机安全快照，再 NasSnapshot.apply→Archive.restoreText(replace=true)，Archive 在历史事务内 DELETE runs/points 并调用 Extras.merge(replace=true) 清空 plans/stars/runGoals/courses prefs 后写快照；baseline直接替换；prefs仍保留 mm/active/logging，auto强制false安全例外，随后写回设备绑定。任何异常尝试用安全快照回退并通知 UI，成功后 Journal.totals 重算并 Profile.reload。Manifest 使用纯 Java 便于测试；INTERNET 权限与运动大屏共用，build.py 由拒绝改为要求该权限。

## 0.9.3 目标跑控制边界

Workout 在内存区分目标跑 STOP 确认和通用启动检查。HeartAuto 分离本轮开启意愿和实际评估状态，Training 在前台定时复核，不从重连回调调速。目标跑断线保留内存现场和本次记录，不积分缺失时段，不跨进程恢复。WidePanel 复用原有按钮动作和 HeartCard，不持有设备。

## 0.9.4 展示层
WidePanel 按 PanelState 切换三栏，同一数据网格按模式放在中栏或右栏。Home 与 Training 共用竖屏操作键。HeartCard 只读模式不挂载开关，StageStrip 只读取 Lesson。Workout.STEPS 同时驱动偏好选项和 Goals 校验，未增加存储字段。

## 1.0.0 外观与存储
Ui 统一创建并刷新 Surface、文字、背景与导航。Appearance 仅操作外观首选项，预览不引用真实控制对象。角色配色取决于指标类型。ThemePrefs 在 JVM 中完成十一项默认值和类型校验。Extras 将外观隔离在可选元数据对象内，防止旧版 settings 对陌生整型字段的校验阻断恢复。NAS 沿用 Archive 和 Extras，无新增端点或权限。恢复完成后 Profile.reload 重新读取外观。

### FR59–60
SportScreen 在应用存活期间发布白名单 JSON 快照，ScreenStats 有界曲线与有效时长积分。ScreenServer 使用固定工作线程、受限请求和无缓存响应，浏览器每 500ms 轮询，无需配对，前台和后台共用监听器，前台立即检查，后台尽力保活，端口失败重试。开关仅保存在 local_screen，独立于备份。无控制端点，没有 Treadmill 引用。静态 assets/screen.html 随 APK 打包。

### FR61–62 · 1.1.2
WindowLayout 统一窗口显示，EdgeSpace 对可见系统栏、键盘、手势及挖孔取重叠最大值。横屏对边列和按钮局部避让。
NasJob 由持久化 JobScheduler 和前台补查触发，与手动上传恢复串行，后台只读打开 history.db，不实例化 Journal 或蓝牙。Archive 与 Extras 共用快照写入逻辑。变动摘要覆盖 XQRun-2 及绑定，按记录 ID、元数据键和收藏排序，排除生成时间、版本和随机 ID。nas-sync 私有偏好保存任务开关、上次成功时间和摘要。自动上传创建唯一快照，再次核对远端 ID，条件 PUT 清单。已有清单要求强 ETag，首次要求 If-None-Match。冲突或网络中断可能留下未被清单引用的文件。
