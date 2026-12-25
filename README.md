# LPE Tool

基于 **CVE-2026-143204** 的 Android 本地提权与 KernelSU LKM late-load 工具，适配 **vivo X500 Pro（`V2608A`）/ Android 17 / Kernel `6.18.21-android17-5`**。

支持两种执行方式，可在主界面「获取 Root 权限」按钮右侧选择器或「设置 → 执行方式」中随时切换：

- **App 直提（默认，免 Shizuku）**：不依赖 Shizuku，直接在应用自身的 `untrusted_app_34` 域内完成提权，随后自动中和 `hooks_defend` 拦截并在私有 mount namespace 中执行 `ksud late-load` 加载官方 KernelSU LKM。
- **Shizuku（备选模式，shell 域更稳定）**：借助 Shizuku（uid 2000，shell 域）部署并运行内置的 shell 域 exploit（`2026143204_61821_A175`），利用 shell 域更高的竞态稳定性完成提权与 KernelSU LKM 加载。

两种模式加载完成后均会获取本次开机有效的 KernelSU root（`su` 上下文为 `u:r:ksu:s0`）。KernelSU 加载成功后会把 SELinux **自动恢复为 `Enforcing`**，属正常现象，不影响后续 `su` 使用。

> [!WARNING]
> **仅限自有设备上的安全研究。** 本工具强依赖精确的内核偏移与模块内部布局。其他机型、不同构建号的内核强行运行可能直接引发内核 panic、循环重启或数据损坏。使用前请做好数据备份，并优先在全新干净启动、解锁后的设备上测试。

## 适用环境与验证状态

| 项目 | 说明 |
| --- | --- |
| 机型 | vivo X500 Pro（`V2608A`，实测基准机型）；内核逐字匹配的其他机型（如 Pro Max）可尝试 |
| 系统 | Android 17（GKI），初始 SELinux `Enforcing`，Bootloader 锁定状态可用 |
| App 直提目标内核 | 仅 `6.18.21-android17-5-g9e335051de51-abogki585429938-4k`（逐字精确匹配） |
| Shizuku 模式内核 | 代码放行 `g9e335051de51-abogki585429938-4k` 与旧构建 `g3977fbeb3462-abogki563184321-4k`（见下方内核兼容性说明） |
| Root 方案 | 官方 KernelSU v3.3.2（LKM `late-load`，内置 `ksud` / `kernelsu.ko` / 管理器） |
| 前置条件 | 开机满 **305 秒**、屏幕解锁、同一 `boot_id` 本 boot 内未运行过 exploit |

**实机验证**：App 直提模式已在 **vivo X500 Pro（`V2608A`）**、Android 17、内核 `6.18.21-android17-5-g9e335051de51-abogki585429938-4k`（初始 `SELinux=Enforcing`、锁定 bootloader）上实测通过，干净启动后点击一次约 1~1.5 分钟即可加载 KernelSU LKM 并恢复 Enforcing。Shizuku 模式后端为已验证的 shell 域二进制，本版新接入的界面流程建议首次自行实测。

## 实现流程

### 1. App 直提（`untrusted_app_34` 域内）
1. **Stage A**：利用 CVE-2026-143204（TCP 连接/ehash 迁移缺陷）触发 UAF 与受控重占，泄漏 KASLR slide 并定位受控页 `P`。
2. **Stage B**：重占假 `sk_buff` 触发 `sock_rmem_free` 析构减法写，将 `selinux_state.enforcing` 由 `1` 减为 `0`（最多尝试 8 槽，槽间清理池，gate-miss 零清理快速重试）。
3. **Stage C**：同一重占机制将析构改为 `sock_wfree`，经 `sock_def_wakeup` → `__wake_up` → `aio_poll_wake` → `queue_work_on` 触发受控页上的 `call_usermodehelper_exec_work`，以 root 权限启动内置 `libroothelper.so`（槽数 5/8/13 可调，默认 8；未命中可安全止损并提示重启）。
4. **沉降握手**：`libpayload` 在 cleanup CPU 释放干净大池并写 `.settled` 哨兵；`root_helper` 等哨兵后再等待 20 秒让异步 RCU 释放沉降，避免并发冲突。
5. **后段写（`libxwrite.so`）**：复用 shell exp 的 coalesce 16 字节精确写（带 slabinfo T6 门控与 `splice` T7 读验证，失败不破坏性 purge，驻留持有 fd）：
   - 优先关闭 `hooks_defend` 的 `load_module` kprobe（清零 `pre_handler`）；
   - 将 `hooks_defend` 模块 notifier `nb->notifier_call` 改指 `mrdump` 模块的 `mcb` NOP 桩，绕过模块加载黑名单回调；
   - 额外对 `kallsyms_open`、`proc_sysadmin` kprobe 各做 1 次 best-effort 关闭（非必需，失败不阻塞）。
6. **KernelSU late-load**：仅在必需写入（`lm=1` 且 `nb_ok=1`）确认成功后，由 `root_helper` 在子进程中创建私有 mount namespace（`unshare(CLONE_NEWNS)` + `MS_PRIVATE`），把按当前 slide 实时生成真实地址的 `ksyms_live.txt`（来自内置 138,831 项 `ksyms_off.txt`）bind 到 `/proc/kallsyms`、内容为 `0\n` 的普通文件 bind 到 `/proc/sys/kernel/kptr_restrict`，绕过内核 `kptr_restrict` 恢复机制后执行官方 `/data/adb/ksud late-load`。

### 2. Shizuku 模式（shell 域）
1. 通过 `ShizukuBridge` 在 shell 域执行环境探测与载荷部署：把 `2026143204_61821_A175`、`ksud`、`kernelsu.ko` 经远端进程 stdin 流式写入 `/data/local/tmp`，逐一核对 MD5 后赋予执行权限。
2. 通过 `setsid` 脱离会话后台启动 `2026143204_61821_A175 --exploit`，实时读取 `/data/local/tmp/lpe_run.log` 更新日志，并通过 Shizuku 轮询 `/proc/modules` 与 `su -c id` 确认 KernelSU 加载状态。
3. 该二进制内部完成 shell 域提权、关闭 `hooks_defend` kprobe、改写 notifier 以及调用 `ksud late-load`；如设备未安装 KernelSU 管理器，会尝试安装内置管理器。

## 使用方法

### App 直提
1. 重启手机并解锁（初始 `Enforcing`），开机满 305 秒。
2. 安装 APK（若之前运行过提权，请先重启再安装）：
   ```sh
   adb install -r lpe_tool.apk
   ```
3. 打开 **LPE Tool**，选择 **App 直提**，点击「**获取 Root 权限**」。
4. 保持前台亮屏，等待约 1~3 分钟。若提示失败/建议重启，不要在本 boot 内重试，重启后再试。
5. 界面显示成功后验证：
   ```sh
   adb shell su -c id
   # 预期：uid=0(root) gid=0(root) groups=0(root) context=u:r:ksu:s0
   ```

### Shizuku 模式
1. 通过无线调试或 ADB 启动 Shizuku：
   ```sh
   adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
   ```
2. 在主界面按钮右侧或设置里把执行方式切到 **Shizuku**，按提示打开 Shizuku 并授予本应用权限。
3. 同样要求干净开机满 305 秒，点击「获取 Root 权限」，等待完成并出现 KernelSU Live 提示后用 `su -c id` 验证。

## 注意事项与限制

- **重启失效**：KernelSU 通过 LKM `late-load` 在内存中加载，不修改 boot/init_boot 分区；**每次重启后失效，需重新执行提权**。
- **单次开机只跑一次**：两种模式共享 `boot_id` 运行记录。失败后驻留的竞态 socket 和内存现场无法安全复原，请勿在同一 boot 重复运行或换模式再试。
- **切勿强杀驻留进程**：提权后请勿强行停止 LPE Tool 应用，也不要手动结束 `libpayload.so`、`libroothelper.so`、`libxwrite.so` 或 `2026143204_61821_A175` 及 keeper 进程。这些进程持有竞态期间保留的内核引用，被 SIGKILL 时集中关闭 socket 可能触发 kCFI 校验失败导致内核 panic。同理，**在驻留进程存活时执行 `adb install -r` 覆盖安装也会按 UID 强杀它们**，请务必先重启再做包更新。
- **关机/重启阶段的已知现象**：重启关机时系统向驻留进程发 SIGKILL，可能触发一次关机期 `tcp_close` / `__kfree_skb` oops 并伴随一次 `kernel_panic` 重启；新启动后系统恢复正常 `Enforcing`，属于已知驻留模型边界。
- **内核防护开启**：目标内核启用 `CONFIG_PANIC_ON_OOPS=y`、`CONFIG_UBSAN_TRAP=y` 与 kCFI。任何内核 oops 都可能直接 panic 重启。
- **运行期间少下载/少装包**：下载大流量文件或安装 APK 会增加网络软中断、内核内存页与 socket 缓存扰动，降低竞态命中率；保持平时正常 Wi-Fi 连接静置即可，无需切飞行模式（开关网络接口反而引入额外状态变化）。

## 关于前一代/其他内核的兼容性

- **同内核构建、不同机型**（如 X500 Pro Max 同 OriginOS 构建）：不硬卡型号。只要 `uname -r` 内核版本逐字一致即放行（非 `V2608A` 首次运行会弹风险确认框）；若厂商 `hooks_defend`/`mrdump` 模块编译布局存在机型差异则需额外适配。
- **上一代 OTA 内核构建**（同 `6.18.21-android17-5` 系列但 build hash 不同的 `g3977fbeb3462-abogki563184321`）：
  - **Shizuku 模式理论上支持**：二进制源码 `exploit/2026143204_61821_A175.c` 的 `g_profiles` 包含该构建的 `selinux_state`、`load_module`、`kallsyms_open` 等内核偏移与代码签名，`kernelsu.ko` 也同属 `android17-6.18` GKI KMI。但 `hooks_defend` 的 kprobe 偏移、`nb` 偏移与 `mrdump` 的 `mcb` 桩偏移在两个 profile 中共用宏常量，未在该旧构建真机实测，若模块编译布局不同则需单独适配。
  - **App 直提不支持**：`profile.json`、`libxwrite` 的 `OFF_MODULES` 以及 `ksyms_off.txt` 均按 `g9e335` 构建生成，启动时会硬性拒绝其他内核构建。如需支持需为该构建单独提取 `vmlinux` 符号偏移表与 profile 偏移。
- **上一代内核大版本**（如 `6.6.x` / `6.12.x`、Android 15/16 GKI）：当前版本不支持。除了结构体偏移、tracepoint 与竞态时序差异外，厂商防护模块布局不同，且 `android17-6.18` KMI 的 `kernelsu.ko` 无法通过 KMI 校验加载到 `6.12` 内核。移植需要匹配 KMI 的 `kernelsu.ko`、对应 `vmlinux` 偏移以及重新调校的时序参数。

## 目录结构

```text
.
├── android/                        # Android 客户端（纯 Java + framework Views，无 Gradle/AndroidX）
│   ├── build.sh                    # aapt2 → javac → d8 → zip -0 → zipalign → apksigner（缺 .so 时自动调 NDK 编译）
│   ├── AndroidManifest.xml         # extractNativeLibs=true，声明 Shizuku / Internet / WAKE_LOCK 权限
│   ├── java/com/lpe/tool/          # MainActivity（双模式与进度显示）、ShizukuBridge、自定义视图
│   ├── native-libs/arm64-v8a/      # 预编译的 libpayload.so / libroothelper.so / libxwrite.so（由 exploit/umh 生成）
│   ├── libs/                       # Shizuku API 13.1.5 与 AndroidX annotation jar
│   └── assets/                     # 内置二进制与配置：A175、ksud、kernelsu.ko、kernelsu_manager.apk、profile.json、ksyms_off.txt
├── exploit/
│   ├── 2026143204_61821_A175.c      # Shizuku shell 域 exp 源码（与随附二进制 ceda16e2… 精确对应）
│   ├── 2026143204_61821_A175        # Shizuku shell 域 exp 二进制
│   └── umh/                        # App 直提 native 源码与构建脚本
│       ├── uar_61821.c             # App 域 Stage A/B/C 主链与 UMH helper 参数构造
│       ├── race_61821.inc          # 竞态、groom、decoy 与槽位管理
│       ├── root_helper.c           # Stage C UMH root helper：libxwrite 调度、root 命令服务、私有 mount ns ksud late-load
│       ├── xwrite_ksu.c            # libxwrite.so 源码：基于 A175 写原语改造的 --ksu-enablers-only 模式
│       ├── profile.c / profile.h   # JSON profile 解析
│       └── build_native.sh         # 使用 NDK clang 编译上述三个 .so 到 android/native-libs/arm64-v8a/
├── LICENSE                         # GPL-3.0
├── THIRD_PARTY_NOTICES.md          # 第三方组件许可与源码说明
└── RELEASE_NOTES.md                # 当前版本发布说明与校验值
```

## 构建

### 构建 APK（JDK 17 + Android SDK Build-Tools 36.0.0 + `platforms/android-34`）

仓库已自带预编译的 `android/native-libs/arm64-v8a/*.so`（与当前 `exploit/umh` 源码一致，可字节级复现），因此仅打 APK 不需要安装 NDK；若 `.so` 缺失，`android/build.sh` 会自动调用 `exploit/umh/build_native.sh` 编译。

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
cd android

# 默认使用 android/signing.keystore（不存在则自动生成，仅适合自测）
./build.sh

# 覆盖安装官方历史版本时，必须指定与历史版本一致的签名密钥：
KEYSTORE=/path/to/release.keystore KS_ALIAS=lpe KS_PASS=lpetool OUT=lpe_tool.apk ./build.sh
```

- 其他可选环境变量：`BUILD_TOOLS_VERSION`（默认 `36.0.0`）、`JAVA_HOME`。
- 打包使用 `zip -0` 不压缩 `.so` 并 `zipalign -p 4` 对齐，配合 `extractNativeLibs="true"` 保证 App 域可直接执行 `nativeLibraryDir` 下的 ELF 文件。
- 官方历史版本（v1.0 起）签名证书 SHA-256 为 `9ed0000e51cec0239fd91cbd3b6b54403b8934b94258ce40a45fa2be9e364f10`（`CN=LPE Tool`）。使用不同密钥签名的包无法直接 `adb install -r` 覆盖旧包。

### 从源码重编 native 库（需要 Android NDK）

```sh
export ANDROID_NDK_HOME=/path/to/ndk   # 也可设置 ANDROID_NDK 或 ANDROID_SDK_ROOT 自动查找 ndk/* 目录
bash exploit/umh/build_native.sh       # 输出到 android/native-libs/arm64-v8a/{libpayload,libroothelper,libxwrite}.so
```

也可显式设置 `ANDROID_NDK_CLANG` 指定 `aarch64-linux-android35-clang` 完整路径。

### 重编 Shizuku 模式使用的 shell 域二进制

已验证以下命令编译出的二进制与仓库内 `exploit/2026143204_61821_A175`（MD5 `ceda16e288b31908e5a0443793b8b7e2`）**字节级完全一致**：

```sh
aarch64-linux-android35-clang -O2 -static -pthread exploit/2026143204_61821_A175.c -o 2026143204_61821_A175
# 如需替换打包资产：
cp 2026143204_61821_A175 android/assets/2026143204_61821_A175
```

## 文件校验

### 内置载荷与预编译 native 库（MD5）

| 文件 | 大小 (B) | MD5 |
| --- | ---: | --- |
| `exploit/2026143204_61821_A175` / `android/assets/2026143204_61821_A175` | 2315864 | `ceda16e288b31908e5a0443793b8b7e2` |
| `android/assets/ksud` | 6976520 | `35711fdcdf67ba12161fa070b30a0872` |
| `android/assets/kernelsu.ko` | 437176 | `68cf863fcbdadd5a75c37284b8ca9131` |
| `android/assets/kernelsu_manager.apk` | 14877611 | `b3ad06ba1a5887d7434a9c69b6f7b07b` |
| `android/assets/profile.json` | 2302 | `99e7eef2ba671658884cb9ade93a7960` |
| `android/assets/ksyms_off.txt` | 5077854 | `ba4875332ebe32cdc23b46bde1d664b9` |
| `android/native-libs/arm64-v8a/libpayload.so` | 2398624 | `dab9d7d0d8534e17a43fc437648ce201` |
| `android/native-libs/arm64-v8a/libroothelper.so` | 2273144 | `22d84f26a70d8b7a16bf133f565be752` |
| `android/native-libs/arm64-v8a/libxwrite.so` | 2364384 | `5f12edcf02058a2e23952826a2936ae5` |

- `exploit/`、`ksud`、`kernelsu.ko`、`kernelsu_manager.apk` 由 Shizuku 模式部署到 `/data/local/tmp` 时进行 MD5 核对，不一致会自动重写；`profile.json` 与 `ksyms_off.txt` 在 App 直提启动前从 assets 释放到应用私有目录。
- `ksyms_off.txt` 为针对 `g9e335` 目标 `vmlinux` 提取的 138,831 个去重内核符号偏移表（每行 `<相对 _text 偏移 hex> <类型字母> <符号名>`，含弱符号），不含内核代码。

### 源码可复现性

`exploit/umh/build_native.sh` 从当前 `exploit/umh/*.c` 编译生成的三个 `.so` 与上表 `android/native-libs/` 中的预编译文件 MD5 完全一致；`exploit/2026143204_61821_A175.c` 编译结果亦与 `exploit/2026143204_61821_A175` 完全一致。签名后的 APK 哈希见 [RELEASE_NOTES.md](RELEASE_NOTES.md)。

## 参考与许可

- CVE 公告：<https://lists.openwall.net/linux-cve-announce/2026/12/03/460>
- 上游修复：<https://github.com/torvalds/linux/commit/8cc3aef0cb198049805ecc061a2cc7b79b0ae43e.patch>
- 原始漏洞研究：Hyunwoo Kim（@v4bel）
- AwesomeHyper CVE-2026-143204（私有 mount namespace kallsyms 思路参考）：<https://github.com/AwesomeHyper/CVE-2026-143204>
- Honor 6.6.139 unprivileged 链参考资料：<https://github.com/zxcvbnm23333/CVE-2026-143204-honor-6.6.139-unprivileged>
- KernelSU：<https://github.com/tiann/KernelSU>（GPL-3.0）
- Shizuku：<https://github.com/RikkaApps/Shizuku>（Apache-2.0）

本项目以 GPL-3.0 发布，详见 [LICENSE](LICENSE)；第三方组件许可与源码获取方式见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

本项目仅作安全研究及自有设备测试用途，请勿用于未授权设备，使用产生的设备损坏或数据丢失由使用者自行承担。
