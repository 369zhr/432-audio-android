# 系统级音高处理：目标、技术方案与参考案例

更新：2027-01-01  
适用设备：当前重点验证 Redmi K70 / HyperOS；不得把单机结果外推为所有 Android 设备。

## 1. 产品目标

本项目要成为真正的音律处理器，而不是仅有播放器、校准音或 EQ 的演示应用。

最终目标分成四个可独立验收的能力：

1. **音律模型**：五音、十二律、历史律制、黄钟基准、宫位等都由统一音律状态计算，UI、DSP 和检测使用同一份不可变快照。
2. **音高 DSP**：把音律目标映射为真实的处理参数。校准信号 440 Hz 输入后，处理输出必须达到计算出的目标频率；需要保时长时必须使用真正的 time-stretch + pitch-shift，而不是简单变速。
3. **系统音频接入**：目标是尽可能处理其他应用的真实播放输出。必须明确每种系统路径、输出设备和应用场景的覆盖边界。
4. **独立验证**：区分 DSP 输入/输出 PCM、AudioEffect 实例状态、AudioFlinger 路由证据、物理回采。只有独立验证通过的路径才可称为全局生效。

### 1.1 分阶段产品承诺

- **阶段 A：应用内 DSP 正确性**：440 Hz → 选定目标频率；保时长；独立分析 SoundTouch/Rubber Band 输出 PCM。它是算法验收，不是系统全局验收。
- **阶段 B：系统已有效果复用**：若 Redmi/HyperOS 已注册兼容 PitchShift/Transposer 效果，确认 UUID、参数协议、控制权和实际挂载，再实现调用。
- **阶段 C：设备输出链路**：检查厂商设备效果、HAL 和音频路由能力。若必须依赖系统签名、privileged 权限、厂商库或系统镜像改动，明确列为系统集成条件，不包装成普通 APK 能力。
- **阶段 D：多场景覆盖验收**：手机扬声器、有线/USB、蓝牙；不同应用、媒体/游戏/通话路由分别测量。报告精确标出已验证与未覆盖路径。

## 2. 技术方案：先判定入口，再选择 DSP

### 路径 1：设备已注册的 PitchShift/Transposer 效果（优先调查）

读取设备的 `audio_effects.xml` / `audio_effects.conf`、可访问的 effect descriptors 和库目录，寻找实际存在的 pitch shift / transposer / time stretch 实现。

发现某个效果名称还不够，必须继续核实：
- implementation UUID 与 effect type UUID；
- library 路径、实现者、连接模式和 flags；
- 目标输出设备/会话是否支持；
- 实例能否创建、是否 hasControl、能否 enable；
- 参数写入及回读是否符合已知契约；
- AudioFlinger/HAL 路由是否真的经过它；
- 440 Hz 校准信号的物理输出是否发生预期变化。

没有设备注册实现或参数契约时，不得随机试 UUID，也不得将 Equalizer/DynamicsProcessing 冒充 PitchShift。

### 路径 2：厂商 device effect / HAL 集成（系统级完整方案）

Android 11 起支持由厂商配置设备级前/后处理效果。实现需由厂商库注册在音效配置中，并由 HAL 设备路由支持；系统 API 的设备效果构造能力不是普通第三方 APK 可自由调用的公开权限。

若 Redmi/HyperOS 没有现成 PitchShift，这条路需要 OEM 合作、系统签名/特权部署或定制系统集成。它才是覆盖设备输出链路的正确系统架构方向，但不能承诺仅靠普通 APK 完成。

### 路径 3：AudioEffect Session 0（只作兼容/实验路径）

Session 0 表示 output mix 关联，不等于保证所有应用、线程和设备输出均被处理。Android 官方 API 已将把 insert 效果挂到全局输出混音标记为 deprecated。它可用于在目标设备上实验 EQ 或确认厂商特殊行为，但不能作为通用全局 PitchShift 的架构承诺。

参考调音台在用户 Redmi K70 上对大多数应用的 EQ 覆盖，是重要的设备实证，应复刻其服务生命周期、会话管理、路由监测和诊断思路；但 EQ 能力不代表有音高 DSP 入口。

### 路径 4：捕获后回放（不作为全局方案）

AudioPlaybackCapture 受源应用策略和系统限制；即使捕获成功，再经 AudioTrack 回放也会引入延迟、双声/回声、音量和路由问题，并且无法保证捕获所有来源。它只能是明确标注的受限辅助功能，绝不宣称无缝系统全局处理。

## 3. 音律算法边界

### 3.1 整体移调与逐音非平均律不是一回事

一个固定 pitch ratio 只会把整段音频整体移调。它可以让 440 Hz 校准音变成目标频率，也可用于整曲统一升降调；但它不会把复音音乐中的每个音分别映射到五音或某种非平均律音阶。

真正的复音非平均律处理还需要音符/基频识别、谐波与多声部分析、音符到目标律位映射、逐声部/逐音处理及重合音处理。不能把固定 ratio 描述成已实现完整五音非平均律。

### 3.2 音高映射规则

- 先由选定律制、基准和音位得到明确的目标频率表。
- 校准测试选定一个源参考音（默认 A4=440 Hz），目标频率必须由当前选择规则计算，而不是把黄钟宫频率直接当 A4。
- 固定整体移调比例：`ratio = targetReferenceHz / sourceReferenceHz`。
- 以 `1200 * log2(ratio)` 表示音分变化，方便校验。
- 目标快照必须同时包含选中音位、源参考音、目标参考音、ratio、律制 ID 和版本号，避免 UI 与音频线程读到不同状态。

## 4. DSP 参考案例

### SoundTouch

SoundTouch 支持独立控制 tempo、pitch、rate；其 pitch 模式通过时间拉伸与采样率移调组合，目标是改变音高同时保持原时长。它适合本项目已有 PCM 引擎和应用内校准链路。它本身是 PCM 处理库，不会自动进入 Android 系统混音或 HAL。

官方资料：
- https://www.surina.net/soundtouch/readme.html
- https://soundtouch.surina.net/README.html

### Rubber Band

Rubber Band 提供实时/离线 pitch-shifting 与 time-stretching，支持动态调整，适合作为未来音质与复杂音频素材的对照评估。其移动端实时 DSP 能力不等于系统全局接入能力；采用前还要单独审查许可证及分发方式。

官方资料：
- https://www.breakfastquay.com/rubberband/
- https://www.breakfastquay.com/rubberband/technical.html

## 5. Android 全局 EQ 参考案例（仅参考系统挂载管理，不等同变调）

### 用户提供的「阿轩的调音台 2.5.64」

用户在 Redmi K70 上实测其 EQ 对大多数应用有效。静态分析可见长驻服务、AudioPlaybackCallback、AudioDeviceCallback、音效会话广播、Session 0 与播放器 session 管理、DynamicsProcessing/Equalizer 状态管理，以及 ADB/AudioFlinger 诊断线索。

可转化的设计：
- 前台服务和音频路由生命周期管理；
- 播放配置/设备变化监听；
- 多会话效果实例管理；
- 控制权、启用、参数回读分开呈现；
- 设备变化后重新探测/恢复；
- 诊断中保留 effect chain 上下文。

不能照搬的结论：EQ 在某设备某些路由有效，不代表任意自定义 PitchShift 可插入同一路径。

### AudioSync（开源 Android Global EQ 示例）

https://github.com/varuns636/AudioSync

该项目自述使用 DynamicsProcessing Session 0 作为全局 EQ，并按输出设备保存配置。可作为现代 Android 项目组织服务、EQ 配置和设备 profile 的参考，但仍属于 EQ 案例，不能证明通用系统级变调，也不能替代本机独立回采验证。

### android-equalizer（开源全局 EQ 示例）

https://github.com/0width/android-equalizer

展示 Session 0 DynamicsProcessing、前台服务、预设曲线和 limiter 等实现思路。它适合参考 EQ 状态管理和 UI，不是 PitchShift 实现。

## 6. 本项目验收红线

以下任何单项都不能独自证明全局变调：
- CI 编译成功；
- SoundTouch JNI 存在；
- AudioPlaybackCallback 检测到其他应用；
- AudioEffect 实例创建成功；
- hasControl / enabled / 参数回读通过；
- 本应用内部 PCM FFT 读数改变。

全局变调验收必须至少包含：
1. 其他应用正在播放独立测试音；
2. 系统音频效果链/设备路由有可解释的挂载证据；
3. 物理回采或等效独立测量显示频率变化与目标值相符；
4. 原始与处理输出对照、误差、延迟、失真和稳定性记录；
5. 明确标记输出设备与应用类型覆盖范围。

**在上述验收完成前，产品状态必须写“全局变调未验证/未实现”，不得写“全局生效”。**
