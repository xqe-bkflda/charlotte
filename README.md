# Charlotte · 夏洛特

跨平台用户名检索工具（Android）。输入一个昵称，一次查遍 **31 个平台**，把散落在各处的同一身份聚到一屏里。

灵感与站点数据来自 **[sherlock-project/sherlock](https://github.com/sherlock-project/sherlock)** —— 那个跑了 400+ 站点的 Python 命令行工具。Charlotte 是它在 Android 上的重写：不再是「发 HTTP 请求看状态码」，而是**真的把平台页面加载出来**，让平台自己的 JS 去算签名、去调接口，我们只负责点 tab、读 DOM。

<p align="center">
  <img src="docs/img/01-search.jpg" width="300" alt="搜索结果">
  <img src="docs/img/02-progress.jpg" width="300" alt="逐平台进度">
</p>

---

## 为什么不是「再写一个 sherlock」

sherlock 的做法是：对每个站点发一次 `GET`，看返回码是不是 200，或者看页面里有没有那句「用户不存在」。这个方法对静态站有效，但中文平台基本全军覆没：

| 平台 | 静态请求的结果 |
|---|---|
| 抖音 | 空壳 HTML 1595 字节，接口回 `2483 请先登录` |
| 小黑盒 | 要 `hkey` + 每次不同的 `_rnd`（AES-GCM），还有腾讯验证码 |
| 库街区 | 极验 `gcaptcha4`，`gt4.js` 动态下发挑战 |
| 快手 | 请求要 `sig4` 签名，算法在混淆过的 JS 闭包里 |
| 豆瓣 | 直接 302 到 `sec.douban.com` 风控页 |
| TapTap | Nuxt 空壳 165KB，数据全靠 XHR |

这些平台不是「防爬」，是**它们自己也不打算让没有 JS 环境的客户端用**。所以 Charlotte 换个思路：开一个真实的 WebView，让它把页面完整跑起来。

<p align="center">
  <img src="docs/img/03-global.jpg" width="300" alt="全球站点扫描">
</p>

---

## 两种抓法

**直连（22 个）** —— 有干净的公开 API 就走这条。bilibili、GitHub、Gitee、掘金、NGA、贴吧、Steam、AcFun、网易云、QQ音乐、知乎…… 一个 HTTP 请求搞定，快且稳。

**网页抓取（9 个）** —— 上表那些硬骨头。每个平台一份配方，三样东西：

```java
PAGE  // 要加载哪个 URL
BOOT  // 反复注入的引导脚本，直到它自己说「可以了」
CALL  // 真正去拿结果的脚本
```

`BOOT` 的核心是**等真实锚点**，不是等时间。比如优酷要等到「用户」tab 的 class 变成 `tab-li_K6Ygg selected-key_1GXhq` 才放行；腾讯视频要等到 tab 字色变成 `rgb(255,255,255)`；小黑盒要等页面上出现至少 2 个 `Lv.N` 的行。写死 `sleep(5)` 在这些平台上一定会翻车——同一个页面，冷启动和热启动差 10 秒是常事。

---

## 一些踩过的坑

写在 `FINDINGS.md` 里，这里挑几个有意思的：

**抖音按 UA 给两套 DOM。** 桌面 UA 出完整的用户卡片，10 个 `a[href*="/user/"]`；移动 UA 走 Lynx 渲染，整个 body 只有 354 字节的纯文本、一个 a 标签都没有。早期版本给抖音写死了移动 UA 却去找 a 标签，结果永远是空——看起来像「被风控」，其实只是问错了人。

**服务器不管你要不要 gzip 都会压。** 头条就是，`Accept-Encoding` 没发也照样回压缩流。不解压就是乱码，然后被误判成「返回过短」。这个 bug 藏了很久，因为表现是「偶尔失败」，实际是「一直失败但偶尔碰巧能读」。

**后台不搜索不是 WakeLock 的问题。** 旧写法是「跑一个平台 → `startActivity` 起下一个」，用户按 Home 之后 Android 10+ 的 Background Activity Launch 限制直接把 `startActivity` 拒掉（logcat: `Background activity start ... blocked`）。WakeLock 锁得住 CPU，锁不住这个。真正的解法是整队塞进同一个 Activity 内部流转，只换 URL 不换界面。

**WebView 没可见窗口会被节流。** 想让它后台跑又不想打扰用户，设成 `INVISIBLE` 或者 1×1 都不行——`getBoundingClientRect()` 全返回 0，SPA 直接不渲染。最后用的是 1×1 像素、`alpha=0.01` 的 `TYPE_APPLICATION_OVERLAY` 悬浮窗：对系统来说它是个正常可见的窗口，对用户来说它小到看不见。

---

## 安装

从 [Releases](../../releases) 下载 APK，或者自己构建。

```
最低 Android 7.0（API 24）
包名 com.charlotte.android
```

首次启动会要求同意免责声明。想用「后台静默抓取」需要在设置里给悬浮窗权限，不给也能用，只是抓取时界面会占着屏幕。

## 构建

没有 Gradle，没有 AndroidX，没有第三方依赖。就是 aapt + javac + d8 + apksigner。

```bash
# 需要：JDK 17、Android SDK（platform 34 + build-tools）
export ANDROID_HOME=/path/to/android-sdk
export KS=keys/your.jks KSPASS=你的密码     # 用自己的签名，密码不写进脚本
./build.sh charlotte.apk
```

`build.sh` 会自动找 `aapt` / `zipalign`：先看 PATH，再回落到 SDK。
（SDK 里带的通常是 x86 二进制，在 ARM 机器上跑不起来，所以别硬编码路径。）

代码量不大：62 个 Java 文件，没有一行是从别处抄的依赖。

## 自定义站点

设置 → 管理自定义源，填名字和 URL 模板：

```
站点名称：Example
URL 模板：https://example.com/u/{username}
```

`{username}` 是占位符。判定规则沿用 sherlock 的思路：404 或页面上有「用户不存在」之类的痕迹就算没有，2xx 且正文够长就算有。加完会实时出现在平台清单里，可以单独开关。

站点表在 `assets/sites.json.gz`，是 sherlock `data.json` 转出来的 478 条，字段做了压缩：

```
n 名称 · u 模板 · um 主页 · p 存在判定正则 · a 不存在文案 · t 用状态码判定 · g 分组
```

## 导出

跑完点「导出结果」，一次产出三份：

- **HTML** —— 单文件，零外部依赖，双击能开，发微信也能看
- TXT —— 纯文本
- JSON —— 结构化数据

文件落在 `/sdcard/Download/Charlotte/`。

---

## 免责声明

本工具只检索各平台**公开可见**的账号信息，不获取任何非公开数据，不上传、不收集用户的搜索记录，所有请求都来自你的本机。

请仅用于查询**你自己的账号**、**已获得明确授权的对象**，或法律允许的正当用途。严禁用于骚扰、跟踪、人肉搜索或侵犯他人隐私。因使用方式产生的一切后果由使用者自行承担。

检索结果由各平台返回，不对其准确性作任何保证。各平台接口和页面结构随时可能变化，部分来源失效属于正常现象。

本项目与所检索的任何平台均无隶属或合作关系，相关名称与商标归各自所有者所有。

## 致谢

- [sherlock-project/sherlock](https://github.com/sherlock-project/sherlock) —— 站点数据与判定思路的来源
- [soxoj/maigret](https://github.com/soxoj/maigret) —— 更早一版的站点表（3348 站）来自这里

## License

MIT
