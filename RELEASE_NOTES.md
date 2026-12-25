# LPE Tool v1.2

面向 vivo X500 Pro（`V2608A`）/ Android 17 / 指定 `6.18.21-android17-5` 内核的一键提权与 KernelSU LKM `late-load` 工具。

## 主要更新

- **新增 App 直提模式（默认，免 Shizuku）**：
  - 直接在 `untrusted_app_34` 域内完成 CVE-2026-143204 提权并拉起 `uid=0` 的 `root_helper`；
  - 后段通过独立的 `libxwrite.so`（基于已验证 shell exp 的 coalesce 精确写 + slabinfo 门控 + T7 验证 + 失败不 purge 隔离）关闭 `hooks_defend` 的 `load_module` kprobe 并把其模块 notifier 改指 `mrdump` 的 NOP 桩；
  - 在私有 mount namespace 中绑定挂载实时生成的完整 kallsyms（138,831 项符号）与 dummy `kptr_restrict` 后执行官方 `ksud late-load`，加载官方 KernelSU LKM；
  - 加入 `.settled` 哨兵 + 20 秒 RCU 沉降握手，避免后段写进程与 Stage C 收尾并发冲突导致 panic。
- **保留 Shizuku（shell 域）模式**：作为主界面右侧或设置里可切换的执行方式，复用已验证的 `2026143204_61821_A175` shell 域二进制（shell 域竞态更稳定），由 Shizuku 自动部署、校验 MD5、执行并监控结果。
- **重试与稳定性改进**：
  - Stage C 支持槽间清池（cleanup CPU 释放 retired spray / spray / bigtx 并沉降）与可调最大尝试槽数（设置里可选 **5 / 8 / 13，默认 8**）；达到槽数上限安全止损并建议重启，避免长时间堆几何衰减；
  - Stage B 增加 8 槽上限止损、safe-miss 槽间清池，以及 race gate miss（未发射 spray）时的零清理快速重试。

- **机型限制放宽**：不再硬卡 `V2608A` 型号；只要内核构建逐字匹配即允许尝试（如同内核的 Pro Max），非 `V2608A` 机型首次运行会弹风险确认框。

## 适用与测试状态

- **实测环境（App 直提）**：vivo X500 Pro（`V2608A`）、Android 17、内核 `6.18.21-android17-5-g9e335051de51-abogki585429938-4k`（初始 `SELinux=Enforcing`、锁定 bootloader）实机验证通过，顺利时约 1~1.5 分钟加载 KernelSU LKM。
- **内核限制**：App 直提严格仅支持上述 `g9e335` 构建。Shizuku 模式代码放行 `g3977fbeb` 旧构建（二进制内含对应 profile），但该旧构建未真机实测；其他机型、其他内核版本请直接不要运行。
- **Shizuku 集成说明**：Shizuku 模式使用的后端二进制本身为已验证可装 KernelSU LKM 的版本，但本版新接入的 Java Shizuku 界面流程尚未做端到端真机回归，建议首次使用时实测确认。

## 发布资产与校验

- 文件名：`lpe_tool-1.2.apk`
- 大小：**28,806,986 B**
- MD5：`ec6aec49bdcee2ab763a291f8328f7fc`
- SHA-256：`302c793c0ced077788a4dc981ebeba296aae6906411458848d5e7ab8f1952308`
- 签名：
  - `apksigner` v2 / v3 验证通过，`zipalign -c -p 4` 对齐校验通过；
  - 签名证书 DN：`CN=LPE Tool, O=Local Research, C=CN`；
  - 证书 SHA-256：`9ed0000e51cec0239fd91cbd3b6b54403b8934b94258ce40a45fa2be9e364f10`。

## 安装与注意事项（重要）

1. 在**干净重启、解锁屏幕、初始 `Enforcing` 且开机满 305 秒**的环境中使用；主界面默认即为 App 直提模式，点「获取 Root 权限」一次即可。
2. **不要在已有驻留 exploit 进程或运行中 KernelSU 的 boot 上执行 `adb install -r`**——包更新会按 UID 强杀应用下所有进程（含保活驻留进程），可能导致内核 panic。若设备正处于该状态，请先重启手机，再安装 APK。
3. **每次开机仅运行一次**。提权失败或槽数用尽提示重启后，不要在本 boot 重复点击或切换模式重试，也不要强杀 App 或后台驻留进程，直接重启手机后再测。
4. KernelSU 为内存态 LKM 加载，**不跨重启保留**。重启关机阶段若因驻留 fd 关闭触发一次已知 oops 并自动重启进入新系统，属于已知现象。
5. 运行提权的两三分钟内避免下载大文件或安装/更新应用，保持亮屏在前台静置；用 `adb shell su -c id`（预期 `uid=0 ... context=u:r:ksu:s0`）验证最终结果。
