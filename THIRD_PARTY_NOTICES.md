# Third-Party Notices

LPE Tool is distributed under the GNU General Public License v3.0 (see `LICENSE`).
It bundles or links against the following third-party components, which remain under their own licenses:

- **KernelSU** — https://github.com/tiann/KernelSU — **GPL-3.0**  
  Bundled files (KernelSU v3.3.2, redistributed unmodified):
  - `android/assets/ksud`
  - `android/assets/kernelsu.ko`
  - `android/assets/kernelsu_manager.apk`  
  Corresponding source for these binaries: https://github.com/tiann/KernelSU/tree/v3.3.2 (commit `fdd2012b811825045f757d6dc502707558f140f7`).  
  Written offer: for at least three years from the date of distribution, the distributor of this repository will provide the complete corresponding source code of the KernelSU binaries listed above to any recipient who requests it.  
  License text: `LICENSE` (GNU General Public License v3.0).

- **Shizuku** — https://github.com/RikkaApps/Shizuku — Apache-2.0  
  Bundled libraries (Shizuku API 13.1.5, redistributed unmodified): `android/libs/api.jar`, `android/libs/aidl.jar`, `android/libs/shared.jar`, `android/libs/provider.jar`  
  License text: `LICENSES/Apache-2.0.txt`.

- **AndroidX Annotation** — https://developer.android.com/jetpack/androidx — Apache-2.0  
  Bundled library (redistributed unmodified): `android/libs/annotation.jar`  
  License text: `LICENSES/Apache-2.0.txt`.

- **研究参考与技术致谢（非二进制捆绑）**
  - CVE-2026-143204 原始漏洞研究：Hyunwoo Kim（@v4bel）。
  - App 域 UMH 链（`exploit/umh/uar_61821.c` / `race_61821.inc`）源自 6.18.21 `untrusted_app` 链的移植与适配；KernelSU `ksud` 符号表通过私有 mount namespace 绑定挂载规避 `kptr_restrict` / `hooks_defend` sysctl 拦截的思路参考自 AwesomeHyper 的 vivo KernelSU 适配工作。
