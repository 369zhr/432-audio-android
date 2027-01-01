# 参考调音台音频架构分析与本项目转化方案

分析对象：用户提供的「阿轩的调音台 2.5.64」APK。
分析方式：APK Manifest/DEX 静态检查与字符串、方法引用关系分析；结合用户在 Redmi K70 上的实际使用反馈。
范围声明：本文记录可观察到的架构线索，不复制其代码、品牌资源或专有实现，也不把静态分析等同于设备实测。

## 1. 已确认的结构线索

### 1.1 长驻音频服务
APK 包含 MixerService、GuardAudioService、AudioEvents、WirelessReader 等组件。
MixerService 在创建时：
- 注册 AudioDeviceCallback；
- 注册 AudioPlaybackCallback；
- 注册 OPEN_AUDIO_EFFECT_CONTROL_SESSION / CLOSE_AUDIO_EFFECT_CONTROL_SESSION 广播；
- 维护前台服务和后台状态；
- 根据播放配置与音频设备变化触发重新检测/连接。

这表明它不是单次创建一个音效实例后就不再管理，而是持续观察播放会话和设备路由。

### 1.2 全局混音与播放器会话并存
APK 内部状态文案明确区分：
- 「全局混音 · 会话 0」；
- 「ADB 协同 · 全局 EQ」；
- 「播放器兼容 EQ」；
- 「播放器动态处理」；
- 「等待播放器开放会话」；
- 「仅处理已接入的播放器」。

AudioEvents 监听标准音效控制会话打开/关闭广播。MixerService 同时调用 AudioManager.getActivePlaybackConfigurations()，并根据 AudioPlaybackConfiguration 的 AudioAttributes/Usage 维护活动播放集合。

因此可确认它至少设计了两条处理路径：
1. Session 0 全局混音/设备效果路径；
2. 播放器主动开放音效会话时的 session-specific 路径。

用户在 Redmi K70 上实测它能覆盖大多数应用，这是真机反馈；但“覆盖大多数”不应被扩大成“所有应用、所有输出设备、所有场景”。

### 1.3 效果实例与参数回读
DEX 方法引用确认它使用 Android 的：
- DynamicsProcessing；
- Equalizer；
- AudioEffect 的 hasControl、setEnabled、getEnabled、getId、控制权/启用状态监听；
- DynamicsProcessing 的 Pre-EQ、MBC、Limiter 读写接口；
- Equalizer 的 bandLevel、centerFreq、bandLevelRange 等接口。

界面状态字符串显示它会区分创建、控制权、启用、参数写入和参数回读，并在效果控制权中断后尝试恢复。它还提供动态处理与兼容 EQ 之间的降级路径。

### 1.4 ADB 协同诊断
WirelessReader 组件包含对 /system/bin/dumpsys media.audio_flinger 的读取路径，配合 Shizuku/无线调试通道取得 AudioFlinger 音轨/会话状态。
这用于识别会话和诊断系统音频状态，不等于 ADB Shell 获得了替换 AudioFlinger DSP 或修改系统音频路由的权限。

## 2. 对本项目的直接启发

本项目应把“音频效果”从一次性按钮升级为受状态机管理的服务：
- 监听播放配置与设备变化；
- 分别管理全局 Session 0 和可用的播放器 session；
- 对每个实例记录创建结果、ID、控制权、启用状态、参数写入和回读；
- 控制权丢失、播放器暂停/退出、耳机切换、蓝牙切换时按状态机恢复；
- 只有有证据的实例才显示为可用；
- 明确区分全局输出、播放器专属处理、应用内 DSP 校准、播放捕获监测。

这些机制可以借鉴并独立实现，不复制参考 APK 的源码或资源。

## 3. 音高变换仍是独立缺口

参考 APK 的可见音效路径是 EQ/DynamicsProcessing；本次静态检查没有发现它注册或调用一个可确认的 PitchShift/Transposer 系统效果，也没有证据表明它实现了音高变换。

本项目现有 SoundTouch JNI 可以处理本应用持有的 PCM，但不能仅凭 JNI 库名或 Session 0 Equalizer 实例就把它注入 Android 全局输出链路。

真正的全局音高变换仍需满足以下至少一项：
- Redmi/HyperOS 音频栈提供可调用且可控制的厂商 PitchShift 效果；
- 系统已注册兼容的 PitchShift/Transposer AudioEffect，并且公开了可验证的参数接口；
- 获得可合法部署系统级 DSP/Audio HAL 插件的权限与安装路径；
- 采用明确支持全局处理的系统组件/定制系统方案。

若以上条件都不成立，普通应用的 AudioPlaybackCapture + AudioTrack 重放只能作为受限捕获/回放方案，不能冒称无缝全局处理。

## 4. 下一步实施顺序

1. 把现有诊断报告升级为结构化能力清单：效果 UUID、名称、实现者、连接模式、可创建性、控制权、实际 session ID、回读状态。
2. 还原 Redmi K70 上参考调音台使用的 Session 0 与播放器 session 路径，识别它在系统输出、播放器会话、蓝牙路由间的实际覆盖范围。
3. 先复用已证实可用的系统音效挂载/维护机制，保持 EQ 功能独立，不把 EQ 误标为变调。
4. 单独查找可用 PitchShift 插件及其参数契约；若不存在，明确列出所需系统权限/组件，不再用 Session 0 EQ 或 PCM 捕获伪装成全局变调。
5. SoundTouch 继续作为应用内 DSP 校准和未来 PCM 引擎组件；只有在存在真实的系统音频入口时，才将其接入系统级链路。

## 5. 验收边界

- AudioPlaybackCallback 收到播放配置：只证明检测到播放会话。
- AudioEffect 创建成功：只证明效果实例可创建。
- hasControl/getEnabled/参数回读通过：证明实例获得控制并接受参数，不自动证明所有应用都经过它。
- Session 0 效果在多个应用、扬声器/有线耳机/蓝牙输出下独立回采验证：才可对相应设备与场景宣称全局 EQ 生效。
- 440 Hz 校准信号经过真实目标音高 DSP 后回采到目标频率：才可宣称该 DSP 路径的音高处理正确。
- 对其他应用的音频实现同样的独立回采和对照测试：才可宣称系统全局变调生效。
