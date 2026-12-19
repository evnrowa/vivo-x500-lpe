# LPE Tool

基于 CVE-2026-143204 的 Android 本地提权与 KernelSU late-load 工具，适用于 **vivo X500 Pro (`V2608A`) / Android 17 / Kernel `6.18.21`**。

通过 Shizuku（无线调试或 ADB）在 shell 域中转，一键完成提权、绕过厂商模块加载拦截，并以 LKM 方式加载官方 KernelSU，获取本次开机有效的临时 root。

> [!WARNING]
> **仅限自有设备上的安全研究。** 本工具硬编码适配单一内核构建，其他机型、固件或内核版本运行可能直接引发内核 panic、循环重启或数据损坏。使用前请做好数据备份。

## 适用环境

已于 2026-12-19 在实机验证通过：

| 项目 | 说明 |
| --- | --- |
| 机型 | vivo X500 Pro（`V2608A`） |
| 系统 | Android 17（API 37，GKI） |
| 内核 | `6.18.21-android17-5-g3977fbeb3462-abogki563184321-4k`（clang 22.0.1，`Sun Sep 20 12:38:44 UTC 2026`） |
| 系统状态 | SELinux Enforcing，Bootloader 锁定（`verifiedbootstate=green`） |
| 依赖中转 | Shizuku（uid 2000，shell 域） |
| Root 方案 | 官方 KernelSU v3.3.2（LKM late-load，管理器显示「工作中 [越狱模式]」） |

启动前 App 会做硬性校验：设备型号必须为 `V2608A`，`/proc/version` 必须与上述内核构建逐字匹配（同前缀但不同构建号或编译器的内核也会被拒绝），系统已开机时间不低于 `305s`，且同一 `boot_id` 不会重复运行。加载完成后以 `su -c id` 返回 `uid=0(root)`（上下文 `u:r:ksu:s0`）为准。

| 授权 | 已加载 |
| --- | --- |
| ![permission](docs/permission.png) | ![loaded](docs/loaded.png) |

## 实现流程

1. 通过无线调试或 ADB 拉起 Shizuku，App 借由其远端进程在 shell 域执行探测与部署。
2. 将内置的 exploit、`ksud`、`kernelsu.ko`（以及必要时的 `kernelsu_manager.apk`）经 stdin 流式写入 `/data/local/tmp`，通过 MD5 核对后赋予执行权限。
3. 后台独立启动 exploit，利用 CVE-2026-143204（TCP ehash / lhash2 迁移缺陷）构造内核任意读写原语完成提权。
4. 解除厂商内核对模块加载的拦截后，调用 `ksud late-load` 加载官方 `kernelsu.ko`，并按需安装或启用 KernelSU 管理器。
5. exploit 进程会在后台保持常驻，用于持有隔离的 socket 资源。

## 使用方法

1. 安装已签名的 `lpe_tool.apk`（从 GitHub Releases 下载，或按下方「构建」自行编译）。
2. 通过无线调试或 ADB 启动 Shizuku：
   ```sh
   adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
   ```
3. 打开 **LPE Tool**，在 Shizuku 弹窗中授予权限（建议选「始终允许」）。
4. 确保系统开机时间已满 305 秒（刚重启时界面会显示剩余进度），待状态变为「就绪」。
5. 点击「加载 KernelSU」，执行期间保持亮屏、不要退出应用。
6. 界面提示「KernelSU 已激活」后，即可点击打开 KernelSU 管理器。

## 注意事项与限制

- **重启失效**：KernelSU 为 late-load 方式加载，不修改分区，重启后需要重新执行。同一次开机仅允许运行一次，若中途失败请重启后再试。
- **不要结束 exploit 进程**：重启前切勿强行停止本应用，也不要杀掉后台的 `2026143204_61821_A175` 进程（App 超时时也只会报错而不会主动杀进程），进程退出可能导致内核崩溃重启。
- **panic 风险**：目标内核开启了 `CONFIG_PANIC_ON_OOPS=y`、`CONFIG_UBSAN_TRAP=y` 与 kCFI，任何触发 WARN/oops 或符号偏移不匹配的情况都会直接 panic。

## 目录结构

```text
.
├── android/                   # Android 客户端（纯 Java + framework Views，无 Gradle/AndroidX）
│   ├── build.sh               # aapt2 → javac → d8 → zipalign → apksigner
│   ├── java/com/lpe/tool/     # MainActivity、ShizukuBridge 及自定义视图
│   ├── libs/                  # Shizuku API 13.1.5
│   └── assets/                # 打包的 exploit、ksud、kernelsu.ko、kernelsu_manager.apk
├── exploit/
│   ├── 2026143204_61821_A175.c
│   └── 2026143204_61821_A175
├── docs/                      # 界面截图
├── LICENSE                    # GPL-3.0
└── THIRD_PARTY_NOTICES.md     # 第三方组件许可与源码说明
```

## 构建

**编译 exploit**（需要 Android NDK 中的 `aarch64-linux-android35-clang`）：

```sh
cd exploit
aarch64-linux-android35-clang -O2 -static -pthread 2026143204_61821_A175.c -o 2026143204_61821_A175
cp 2026143204_61821_A175 ../android/assets/2026143204_61821_A175
```

**编译 APK**（需要 JDK 17、Android SDK Build-Tools 36.0.0 与 `platforms/android-34`）：

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
cd android && ./build.sh
# 输出：android/lpe_tool.apk（v2 / v3 签名）
```

支持通过环境变量自定义构建参数：`BUILD_TOOLS_VERSION`、`OUT`、`KEYSTORE`、`KS_ALIAS`、`KS_PASS`。

## 文件校验

| 文件 | 大小 (B) | MD5 |
| --- | ---: | --- |
| `exploit/2026143204_61821_A175` | 2314520 | `9a8b84834e844bd15ab4ee9d8ce8973a` |
| `android/assets/ksud` | 6976520 | `35711fdcdf67ba12161fa070b30a0872` |
| `android/assets/kernelsu.ko` | 437176 | `68cf863fcbdadd5a75c37284b8ca9131` |
| `android/assets/kernelsu_manager.apk` | 14877611 | `b3ad06ba1a5887d7434a9c69b6f7b07b` |

上表 4 个文件为 App 部署到 `/data/local/tmp` 时会核对的内置载荷（exploit、`ksud`、`kernelsu.ko`、`kernelsu_manager.apk`），MD5 不一致时会自动重新写入。已签名 APK 不随源码仓库分发，作为 GitHub Release 资产单独提供。

## 参考与许可

- CVE 公告：<https://lists.openwall.net/linux-cve-announce/2026/12/03/460>
- 上游修复：<https://github.com/torvalds/linux/commit/8cc3aef0cb198049805ecc061a2cc7b79b0ae43e.patch>
- KernelSU：<https://github.com/tiann/KernelSU>（GPL-3.0）
- Shizuku：<https://github.com/RikkaApps/Shizuku>（Apache-2.0）

本项目以 GPL-3.0 发布，详见 [LICENSE](LICENSE)；第三方组件许可与源码获取方式见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

本项目仅作安全研究及自有设备测试用途，请勿用于未授权设备，使用产生的设备损坏或数据丢失由使用者自行承担。
