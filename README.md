<div align="center">

# Charlotte · 夏洛特

**输入一个昵称，扫全网 31 个平台 —— 包括 sherlock 搜不了的中国平台。**

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84.svg)](https://developer.android.com/)
[![Stars](https://img.shields.io/github/stars/xqe-bkflda/charlotte?style=social)](https://github.com/xqe-bkflda/charlotte/stargazers)
[![Downloads](https://img.shields.io/github/downloads/xqe-bkflda/charlotte/total?style=flat-square)](https://github.com/xqe-bkflda/charlotte/releases)
[![Version](https://img.shields.io/badge/version-3.0.2--android-58a6ff.svg)](https://github.com/xqe-bkflda/charlotte/releases/latest)
[![Build](https://img.shields.io/badge/build-aapt2%20%2B%20javac%20%2B%20d8-orange.svg)](build.sh)
[![Dependencies](https://img.shields.io/badge/dependencies-0-brightgreen.svg)](build.sh)

[![⬇ 下载 APK](https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD-APK-3.0.2--android-58a6ff?style=for-the-badge)](https://github.com/xqe-bkflda/charlotte/releases/latest/download/charlotte-android-latest.apk)

[产品主页](https://xqe-bkflda.github.io/charlotte/) ·
[示例报告](https://xqe-bkflda.github.io/charlotte/demo/report-demo.html) ·
[English](README.en.md)

</div>

---

## ✨ 为什么 Charlotte

`sherlock` / `maigret` 很强，但它们的站点表几乎全是西方站点 —— 抖音、微博、小黑盒、TapTap 一个都没有。就算手动加进去，静态 `GET` 也拿不到结果：抖音要 `a_bogus`、小黑盒要 `hkey` + AES-GCM 的 `_rnd`、库街区要极验 `gcaptcha4`、快手要 `sig4` —— 签名算法都在平台自己的混淆 JS 或 `.so` 里。

Charlotte 不自己算签名。**它开一个真实的 WebView，让平台页面完整跑起来，由平台自己的 JS 去签名、去发请求，我们只读 DOM。** 于是那些静态请求拿不到的平台，也能源源出结果。

| | sherlock | Charlotte |
|---|---|---|
| 需要 Python / pip / 命令行 | 要 | 不要，装 APK 就行 |
| 中国平台（抖音、微博、豆瓣、TapTap…） | 静态请求全部失败 | 走真实 WebView，能出结果 |
| 全球站点 | 400+ 静态 GET | 478 站 sherlock 站点表（继承） |
| 数据上传 | 取决于用法 | **全本地**，不上传、不记录 |
| 构建 | Python | 无 Gradle，aapt + javac + d8 + apksigner |
| 依赖 | pip 若干 | 零第三方依赖 |

> 赛道有流量：sherlock 123k⭐、maigret 42k⭐。Charlotte 不比它们大，只是补上它们没做的那一块。

## 🔍 核心功能

- **一次搜 31 个平台** —— 22 个直连 API + 9 个真实 WebView 抓取，散落的身份聚到一屏
- **全网扫描** —— sherlock 站点 400+ / maigret 站点 6k+，[maigret 站点来源](https://github.com/soxoj/maigret)；扫更多站点会消耗更多流量，大部分网站会误报，大部分网站国内无法访问
- **签名平台照样搜** —— 抖音 / 微博 / 小黑盒 / TapTap / 优酷 / 腾讯视频 / 库街区等，让平台 JS 自己算签名
- **点搜索即授权** —— 点搜索就提示授予悬浮窗权限并跳到设置，授权回来自动开始搜索；1×1 像素 `alpha=0.01` 悬浮窗承载 WebView，退到后台也能继续跑
- **自定义站点** —— 设置里填名字 + URL 模板（`{username}` 占位），即刻加入扫描
- **导出选格式** —— 导出时可选 HTML 报告 / TXT 文本 / JSON 数据，落在 `/sdcard/Download/`
- **每次自动清缓存** —— 每次搜索自动清理上一轮缓存，设置里不再需要手动清
- **纯本地、零依赖** —— 无 Gradle、无 AndroidX、无联网上传，约 130 KB 的单 APK

## 📸 截图

<p align="center">
  <img src="docs/img/06-search-result.jpg" width="220" alt="搜索页与结果">
  <img src="docs/img/05-global-scan.jpg" width="220" alt="全网扫描结果">
  <img src="docs/img/08-scan-platforms.jpg" width="220" alt="逐平台扫描进度">
</p>
<p align="center">
  <img src="docs/img/04-export-format.jpg" width="220" alt="导出格式选择">
  <img src="docs/img/07-overlay-progress.jpg" width="220" alt="悬浮窗进度提示">
  <img src="docs/img/09-html-report-mobile.jpg" width="220" alt="HTML 报告（手机）">
</p>
<p align="center">
  <img src="docs/img/10-html-report-desktop.png" width="680" alt="导出的 HTML 报告（浏览器截图）"><br>
  <sub>导出的 HTML 报告，浏览器打开截图 · <a href="docs/demo/sherlock-xqe-bkflda-20261218-165612.html">查看原始报告</a></sub>
</p>

## 🧩 支持平台

内置平台按分组如下（`Registry.java` 为准，会随版本增减）；标记 **W** 为 WebView 抓取，其余为直连。此外还有 478 个 sherlock 全球站点与任意自定义源。

| 分组 | 平台 |
|---|---|
| 短视频 / 社区 | 抖音 **W** · 哔哩哔哩 · 斗鱼 · AcFun · 微博 **W** · 豆瓣 **W** · 今日头条 **W** · 森空岛 **W** · 库街区 **W** · TapTap **W** · 优酷 **W** · 腾讯视频 **W** · 网易大神 · 摸鱼社 |
| 音乐 | 网易云音乐 · QQ 音乐 · 酷狗音乐 · 咪咕音乐 |
| 论坛 / 社区 | 百度贴吧 · 米游社 · 掘金 · 小黑盒 **W** |
| 开发者 | GitHub · Gitee |

> 快手（`sig4`）、小红书（`x-s`/`x-t`）、汽水音乐（`X-Argus`）的签名机制已在 [`docs/FINDINGS.md`](docs/FINDINGS.md) 完整逆向记录，但配方尚未接入 App，暂不可用。

## 📦 安装

从 [Releases](https://github.com/xqe-bkflda/charlotte/releases) 下载 APK：

**[⬇ 下载最新版 APK](https://github.com/xqe-bkflda/charlotte/releases/latest/download/charlotte-android-latest.apk)**

```
版本 3.0.2-android（versionCode 302）
最低 Android 7.0（API 24）
包名 com.sherlock.android
APK 约 130 KB
```

首次启动需同意[免责声明](DISCLAIMER.md)。点搜索会提示授予悬浮窗权限并跳到设置页，授权回来后自动开始搜索；授予后抓取可在后台静默进行。

## 🚀 用法

1. 装好 APK，打开，输入昵称，点搜索。
2. 首次会提示授予悬浮窗权限并跳到设置页，打开开关后返回，搜索自动开始。
3. 直连平台并发跑，网页平台排队跑 WebView；结果实时汇总到一屏，每次搜索自动清掉上一轮缓存。
4. 跑完点「导出结果」，在弹窗里选 HTML / TXT / JSON 一种格式。

设置 → 管理自定义源可添加自己的站点；`{username}` 是占位符，判定沿用 sherlock 思路（404 或出现「用户不存在」即无，2xx 且正文够长即有）。

## 🏗 架构

```
charlotte/
├── AndroidManifest.xml        # 权限、组件声明
├── src/com/sherlock/android/
│   ├── Registry.java          # 平台注册表：构造每个平台，隔离初始化失败
│   ├── Platform.java          # 平台接口
│   ├── WebExtract.java        # WebView 抓取：BOOT/CALL 脚本、等真实锚点
│   ├── Probes.java            # sherlock 式主页探测规则
│   ├── Export.java            # 导出：HTML / TXT / JSON
│   ├── MaigretEngine.java     # maigret 6k+ 站点扫描
│   ├── CustomSites.java       # 用户自定义站点
│   └── platform/*.java        # 各平台实现（直连 / 网页抓取）
├── assets/sites.json.gz       # 全球站点数据（由 sherlock data.json 转换）
├── DISCLAIMER.md              # 免责声明
├── res/                       # 界面资源
└── build.sh                   # aapt2 → javac → d8 → zipalign → apksigner
```

**两类抓取。** 直连平台（如 bilibili、GitHub、贴吧）有干净的公开 API，一个 HTTP 请求搞定，可并发。网页平台每家一份三段式配方：

```java
PAGE  // 要加载的 URL
BOOT  // 反复注入的引导脚本，直到页面自己说「可以了」
CALL  // 真正取结果的脚本
```

`BOOT` 等的是**真实锚点**而非固定时间：优酷等「用户」tab 的 class 变成 `tab-li_K6Ygg selected-key_1GXhq`，小黑盒等页面出现至少 2 个 `Lv.N` 行。写死 `sleep(5)` 在冷/热启动差 10 秒的页面上一定翻车。

**后台抓取。** 没有可见窗口的 WebView 会被系统节流（`getBoundingClientRect()` 全返回 0，SPA 不渲染）。后台用 1×1 像素、`alpha=0.01` 的 `TYPE_APPLICATION_OVERLAY` 悬浮窗承载 —— 系统看是正常可见窗口，用户看不见也不挡屏。

**构建链。** 无 Gradle：`aapt2` 编译并链接资源 → `javac` 编译 → `d8` 生成 dex → `zipalign` 对齐 → `apksigner` 签名。资源用 `aapt2`（API 35）编译，Debian 自带的旧 `aapt` / `aapt2` 读不了新版资源表，脚本会优先用 SDK build-tools 里的版本。工具先在 PATH 找，再回落 SDK，不硬编码 x86 路径。

## 🔨 本地构建

```bash
# 需要 JDK 17、Android SDK（platform 34+ 与 build-tools 34+）
export ANDROID_HOME=/path/to/android-sdk
export KS=keys/app.bin KSPASS=你的密码 KSALIAS=appkey
./build.sh charlotte.apk
```

`KS` 指向 JKS/BKS 签名库，`KSPASS` 是库密码与 key 密码，`KSALIAS` 是别名（默认 `appkey`）。密码不写进脚本。

CI 在 `.github/workflows/release.yml`：push `main` 只构建验证，push tag（`v*`）自动构建并挂到 Release。签名优先用 GitHub Secrets（`KS_B64` / `KSPASS` / `KSALIAS`）；未配置时回落到一次性调试密钥，**仓库不含任何真实签名密钥**。详见下方「仓库元数据」与 workflow 注释。

## 🤝 贡献

欢迎任何形式的贡献：

- **报 Bug / 提需求** —— 用 [Issue 模板](https://github.com/xqe-bkflda/charlotte/issues/new/choose)，平台失效请附平台名与复现昵称（可用测试账号）。
- **新平台配方** —— 在 `src/com/sherlock/android/platform/` 加实现，并注册到 `Registry.java`；网页抓取参考 `WebExtract.java` 的三段式与现有平台。逆向过程写进 `docs/FINDINGS.md`。
- **文档 / 翻译** —— 改 README（中英同步）或 `docs/index.html` 落地页。
- **全球站点数据** —— 更新 `assets/sites.json.gz`（由 sherlock `data.json` 转换）。

流程：fork → 开分支改 → 本地 `./build.sh` 能出包 → 提 PR。CI 会在 PR 的 push 上跑构建检查。提交前保持中英 README 同步；`src/` 下的改动请单独说明。

## ⚠️ 免责声明

本工具只检索各平台**公开可见**的账号信息，不获取任何非公开数据，不上传、不收集搜索记录，所有请求都来自你的本机。请仅用于查询**自己的账号**、**已获明确授权的对象**或法律允许的正当用途；严禁用于骚扰、跟踪、人肉或侵犯他人隐私，后果由使用者自行承担。

检索结果由各平台返回，不保证准确性；平台接口与页面结构随时变化，部分来源失效属正常现象。全网扫描基于用户名启发式判断，误报率高，且大量海外站点国内无法访问。本项目与所检索平台无隶属或合作关系，名称与商标归各自所有者。

**完整条款见 [DISCLAIMER.md](DISCLAIMER.md)。**

## 🙏 致谢

- [sherlock-project/sherlock](https://github.com/sherlock-project/sherlock) —— 站点数据与判定思路来源
- [soxoj/maigret](https://github.com/soxoj/maigret) —— 早期站点表来源

## 📄 License

[MIT](LICENSE)

---

<details>
<summary>🏷 仓库元数据（维护者：在 GitHub 仓库设置里填写，勿写进源码）</summary>

- **Description**: `一个昵称扫全网 31 个平台 —— 含 sherlock 搜不了的中国平台。Android APK，全本地零依赖。`
- **Topics**: `android` `java` `osint` `username-search` `sherlock` `social-media` `privacy` `webview` `no-gradle` `chinese-platforms` `account-lookup`
- **Homepage**: `https://xqe-bkflda.github.io/charlotte/`

</details>
