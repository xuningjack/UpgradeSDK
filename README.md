# Jack UpgradeSDK（Android 现代应用内升级与增量差分更新框架）

`Jack UpgradeSDK` 是一套面向现代原生 Android 生态（**Android 7.0 ~ Android 16/17**）的企业级应用内更新与二进制增量补丁（`bsdiff/bspatch` + `bzip2`）SDK，全面采用 **100% Kotlin + 结构化协程 + OkHttp 4 断点续传 + CMake NDK 29 (16KB ELF Page Size)** 架构重构，深度对标 Google Modern App Architecture、Meta 与字节跳动移动端基础设施工程最佳实践。

---

## 一、Android 系统市场占有率与兼容性数理模型

### 1.1 全球活跃设备分布与 SDK 基线决策（2026）

依据 2026 年主流 Android 生态遥测分布与 Google Play 政策要求：

| Android 版本 | 代号 | API Level | 单版本市场占有率（估算） | 本 SDK 关键系统级适配机制 |
| :--- | :--- | :---: | :---: | :--- |
| **Android 17** | Cinnamon Bun | API 37 | 新旗舰增长期 | 向前兼容 `compileSdk=36`、16KB 页对齐、非锁定大屏方向 |
| **Android 16** | Baklava | API 36 | **25% – 37%** | `targetSdk=36` / `compileSdk=36`、强制 Edge-to-Edge、大屏/折叠屏自适应 |
| **Android 15** | Vanilla Ice Cream | API 35 | **15% – 17%** | **16KB ELF Page Size (`-Wl,-z,max-page-size=16384`)**、柔性页对齐 |
| **Android 14 / 13** | U / T | API 34 / 33 | 各 **11% – 15%** | 类型安全 `PackageInfoFlags` / `ApplicationInfoFlags`、细粒度权限零申请 |
| **Android 12 / 12L** | Snow Cone | API 31 / 32 | 合计 **15% – 20%**（含 API 30） | 四大组件显式 `android:exported`、`PackageInstaller` `FLAG_MUTABLE` 回调 |
| **Android 11 / 10** | R / Q | API 30 / 29 | 见上 | **分区存储（Scoped Storage）应用专属目录零权限**、移除 IMEI/IMSI/MAC 隐私红线 |
| **Android 9 / 8 / 7** | P / O / N | API 28 / 26 / 24 | 长尾覆盖 | 标准 TLS 根证书校验、`GET_SIGNING_CERTIFICATES` (v2/v3/v4 签名)、`REQUEST_INSTALL_PACKAGES` 未知来源引导、`UpgradeFileProvider` |

### 1.2 累计设备可达率数学模型

设 $p(k)$ 为 API 级别 $k$ 的全球活跃设备占比，则设定 `minSdk = m` 时的累计设备覆盖率 $R(m)$ 定义为：

$$R(m) = \sum_{k=m}^{K_{\max}} p(k)$$

* 当 $m = 24$（Android 7.0）时，$R(24) > 99.2\%$，几乎覆盖全球全部在网原生 Android 终端；
* 同时跳过 API < 24 的历史包袱，全量原生支持 **TLS 1.2+、APK Signature Scheme v2/v3/v4、Java 17/Kotlin 2.2 字节码** 与现代 Jetpack AndroidX 组件。

---

## 二、系统分层架构与响应式状态机

### 2.1 模块化分层架构图

```mermaid
flowchart TD
    subgraph Host["宿主应用 (:app / com.jack.upgrade.demo)"]
        UI["TestActivity (Edge-to-Edge 诊断台与本地沙箱)"]
    end

    subgraph SDK["核心升级引擎 (:UpgradeLibrary / com.jack.upgrade)"]
        Facade["UpgradeManager (门面入口 + UpgradeConfig)"]
        Dialog["UpgradeDialogActivity (生命周期安全 StateFlow 订阅)"]
        Engine["UpgradeHelper (Coroutines SupervisorJob 状态机编排)"]
        Transport["UpgradeTransport 接口 / UpgradeApiClient (OkHttp 4 + Range 断点续传)"]
        Security["SignUtils (v1/v2/v3/v4 SHA-256) & Constants (应用专属存储)"]
        Installer["ApkInstaller (PackageInstaller Session + UpgradeFileProvider 双模)"]
        JNI["PatchUtils JNI Bridge"]
    end

    subgraph Native["Native 增量合成引擎 (CMake 3.31 + NDK 29)"]
        CPP["libpatcher.so (16KB Page Aligned, bspatch + bzip2 安全加固版)"]
    end

    subgraph Utils["基础能力库 (:utils / com.jack.utils)"]
        Base["NetworkUtil / DeviceUtil(合规匿名ID) / SignatureUtils / EncryptUtil(AES-GCM) / FileUtil"]
    end

    UI --> Facade
    Facade --> Engine
    Facade --> Dialog
    Dialog --> Facade
    Engine --> Transport
    Engine --> Security
    Engine --> Installer
    Engine --> JNI
    JNI --> CPP
    SDK --> Utils
```

### 2.2 有限状态机（FSM）形式化定义

升级生命周期严格建模为确定性有限状态机 $M = (S, E, \delta, s_0)$，通过 `StateFlow<UpgradeState>` 驱动 UI 与业务回调：

* 状态集合 $S = \{\text{Idle}, \text{Checking}, \text{UpToDate}, \text{UpdateAvailable}, \text{Downloading}, \text{MergingPatch}, \text{InstallPermissionRequired}, \text{Installing}, \text{Completed}, \text{Failed}\}$
* 关键状态转移函数 $\delta(s, e) \to s'$：

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Checking: check()
    Checking --> UpToDate: code=0 & needUpdate=0
    Checking --> UpdateAvailable: code=0 & needUpdate=1
    Checking --> Failed: network/server error
    UpdateAvailable --> Installing: 本地已缓存同签名APK命中
    UpdateAvailable --> Downloading: download()
    Downloading --> MergingPatch: 增量补丁下载成功
    Downloading --> Installing: 全量APK下载成功
    Downloading --> Failed: 网络中断/校验失败
    MergingPatch --> Installing: bspatch=0 & SHA-256签名一致
    MergingPatch --> Downloading: 合成/签名失败自动降级全量包
    Installing --> InstallPermissionRequired: API 26+ 未授未知来源权限
    InstallPermissionRequired --> Installing: 授权返回自动续接
    Installing --> Completed: PackageInstaller/FileProvider 启动成功
    Failed --> UpdateAvailable: 用户重试
```

---

## 三、增量差分更新与 16KB 页对齐数理化分析

### 3.1 带宽节省率与端到端耗时临界模型

设旧版本 APK 大小为 $|A_{\text{old}}|$，新版本全量 APK 大小为 $|A_{\text{new}}|$，二进制差分补丁包大小为 $|P|$，当前网络有效吞吐带宽为 $B$（bytes/s），设备端 `bspatch` 合成速率为 $v_{\text{patch}}$（bytes/s），则：

1. **差分流量压缩率（带宽节省率）**：

$$\eta = 1 - \frac{|P|}{|A_{\text{new}}|}$$

在典型 Android 版本迭代中，$|P| \approx (0.15 \sim 0.35)|A_{\text{new}}|$，平均可节约 **65% – 85%** 的 CDN 流量成本。

2. **增量更新 vs 全量更新端到端耗时对比**：

$$T_{\text{full}} = \frac{|A_{\text{new}}|}{B}, \qquad T_{\text{patch}} = \frac{|P|}{B} + \frac{|A_{\text{old}}| + |A_{\text{new}}|}{v_{\text{patch}}}$$

当满足以下条件时，增量更新不仅省流量，而且总耗时严格小于全量更新（$T_{\text{patch}} < T_{\text{full}}$）：

$$B < \frac{|A_{\text{new}}| - |P|}{|A_{\text{old}}| + |A_{\text{new}}|} \cdot v_{\text{patch}}$$

### 3.2 Native C 引擎复杂度与内存安全证明

* **时间复杂度**：$O(|A_{\text{old}}| + |A_{\text{new}}|)$，单次线性扫描控制块（`control`）、差异流（`diff`）与附加流（`extra`）。
* **空间复杂度**：$O(|A_{\text{old}}| + |A_{\text{new}}|)$，并在 `patcher_jni.c` 中引入安全上限 `MAX_SUPPORTED_APK_SIZE = 1 GiB`。
* **整数溢出防护不变式**：在控制三元组 $(x, y, z) = (\text{ctrl}[0], \text{ctrl}[1], \text{ctrl}[2])$ 的每次迭代中，强制校验：

$$x \ge 0,\quad y \ge 0,\quad x \le |A_{\text{new}}| - \text{newpos},\quad y \le |A_{\text{new}}| - (\text{newpos} + x)$$

使用减法上界替代加法求和，彻底消除 64 位有符号整数溢出导致的堆越界写风险；所有错误路径统一跳转至单一 `cleanup:` 出口释放 `BZFILE*`、`FILE*`、文件描述符与堆内存，杜绝空指针 `SIGSEGV` 与资源泄漏。

### 3.3 Android 15/16/17 16KB ELF Page Size 对齐约束

对于 16KB 内存页设备（页面大小 $P_{\text{sys}} = 2^{14} = 16384\text{ bytes} = \text{0x4000}$），ELF 动态库每个 `PT_LOAD` 段的虚拟地址 $v_{\text{addr}}$ 与文件偏移 $f_{\text{off}}$ 必须满足：

$$v_{\text{addr}} \equiv f_{\text{off}} \pmod{2^{14}}, \qquad \text{p\_align} \ge \text{0x4000}$$

本工程通过 NDK 29 + CMake `-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON` 与链接器参数 `-Wl,-z,max-page-size=16384`，确保产出的 `arm64-v8a`、`armeabi-v7a`、`x86_64`、`x86` 全部 `.so` 均原生满足 16KB 对齐。

---

## 四、安全、隐私合规与版权说明

1. **零敏感权限隐私合规**：彻底移除 `READ_PHONE_STATE`、`READ_EXTERNAL_STORAGE`、`WRITE_EXTERNAL_STORAGE`，不采集 IMEI、IMSI、MAC、手机号、硬件序列号与 APN 配置，仅使用应用专属持久化匿名 `UUID` 摘要。
2. **传输与包完整性安全**：采用 OkHttp 4 + 系统标准根证书链 TLS 校验，支持 `Range` 断点续传与 `.part` 原子落盘；支持 APK/Patch SHA-256 校验，并通过 `PackageManager.GET_SIGNING_CERTIFICATES` 校验 APK Signature Scheme v1/v2/v3/v4 签名一致性。
3. **双模安装机制**：优先使用 Google 官方 `PackageInstaller` Session 流式安装（`UpgradeInstallReceiver` 响应 `STATUS_PENDING_USER_ACTION`），兼容 `UpgradeFileProvider`（独立子类防宿主 Manifest 合并冲突）兜底，并在 Android 8.0+ 自动引导授权未知来源安装后无感续接。
4. **开源与版权合规**：
   * 本项目源码版权归属 **Jack**，采用 **Apache License 2.0**；
   * `UpgradeLibrary/src/main/cpp/patcher_jni.c` 中的差分算法源自 Colin Percival 的 `bspatch`（2-Clause BSD License）；
   * `UpgradeLibrary/src/main/cpp/bzip2/` 完整保留 Julian Seward 的 `bzip2` 源码及原始 BSD-style 许可证文件 `readme.txt`。

---

## 五、快速接入指南（Kotlin）

### 5.1 初始化与配置

```kotlin
val upgradeManager = UpgradeManager.initialize(
    context = applicationContext,
    config = UpgradeConfig(
        appId = 1000,
        appKey = "your_app_key",
        apiDomain = "https://api.jack.com",
        permittedPatchChannels = emptySet(), // 空集合代表全渠道默认允许增量更新
        usePackageInstallerSession = true,
        enableCrashHandler = false           // 默认不劫持宿主全局崩溃处理器
    )
)
```

### 5.2 检查更新与响应式状态监听

```kotlin
lifecycleScope.launch {
    upgradeManager.upgradeState.collect { state ->
        when (state) {
            is UpgradeState.Downloading -> { /* state.progressPercent */ }
            UpgradeState.MergingPatch -> { /* 正在 Native 增量合成 */ }
            is UpgradeState.InstallPermissionRequired -> { /* 等待未知来源安装授权 */ }
            is UpgradeState.Failed -> { /* 错误处理 */ }
            else -> Unit
        }
    }
}

upgradeManager.check()
```

---

## 六、构建与验证命令

```bash
# 1. 运行全量单元测试、Debug/Release APK 打包与 Lint 检查
./gradlew clean test assembleDebug assembleRelease lintDebug

# 2. 查看构建产物
ls -lh app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/release/app-release.apk
```
