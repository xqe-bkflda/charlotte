package com.charlotte.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.charlotte.android.ui.Ui;
import com.charlotte.android.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

/**
 * 无界面的「API 抓取器」：加载平台页面 → 调它自己的 JS 客户端发搜索 → 拿 JSON。
 *
 * <p><b>v2.0 的两个结构性改动：</b>
 *
 * <p>1. <b>一次启动跑完整个网页队列。</b>
 * 旧写法是「一个平台 startActivity 一次 / 抓完 finish / MainActivity.onResume 再起下一个」。
 * 用户按 Home 之后 App 进后台，Android 10+ 的 Background Activity Launch 限制会直接拒掉
 * {@code startActivity}（logcat: {@code Background activity start ... blocked}），
 * 队列就断在第二个平台上 —— 这就是「放后台就不搜索」的真正原因，WakeLock 防不了这个。
 * 现在队列在这个 Activity 内部流转，只换 URL 重跑，不再跨进程/跨界面，后台照样跑到底。
 *
 * <p>2. <b>每个平台由它自己的 BOOT 脚本判定"可以抓了"。</b>
 * 抖音要等它自己 probe 视口后 reload 完；TapTap 清 Cookie 后会进「搜索加载失败」，要点重载；
 * 豆瓣可能落风控页要点「继续访问」；优酷要点「用户」tab 且校验 selected-key。
 */
public class WebApiActivity extends Activity {

    public static final String EXTRA_ID = "platform_id";
    public static final String EXTRA_KW = "keyword";
    /** 逗号分隔的平台 id 列表；给了它就跑整队。 */
    public static final String EXTRA_IDS = "platform_ids";

    private static final int BOOT_RETRY_MS = 700;
    private static final int MAX_BOOT_MS = 30000;
    /** CALL 超时。腾讯视频/优酷的页面极慢，单独放宽（否则 BOOT 一过就超时）。 */
    private static int callWait(String id) {
        if ("qqlive".equals(id)) return 60000;
        if ("youku".equals(id)) return 45000;
        if ("douban".equals(id)) return 40000;   // 豆瓣要点风控按钮 + 等跳回
        return 35000;
    }

    /**
     * 每个平台页面的最短渲染等待（毫秒）。BOOT 已经会自己判定就绪，
     * 这里只是「就算 BOOT 说好了也别急着抓」的保险值。
     */
    private static int renderWait(String id) {
        if ("douyin".equals(id)) return 2500;
        if ("heybox".equals(id)) return 3000;
        if ("weibo".equals(id)) return 2500;
        if ("douban".equals(id)) return 1500;
        if ("toutiao".equals(id)) return 3000;
        if ("skland".equals(id)) return 2500;
        if ("kuro".equals(id)) return 2500;
        if ("taptap".equals(id)) return 1500;
        if ("youku".equals(id)) return 2500;
        if ("qqlive".equals(id)) return 3000;
        return 2000;
    }

    private WebView web;
    private HeadlessWeb headless;
    /** true = 用 1x1 悬浮窗跑（不挡屏），false = 全屏 Activity 跑。 */
    private boolean silent;
    private String kw;
    private TextView status;
    private TextView progressText;
    private ProgressBar bar;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private final List<String> queue = new ArrayList<String>();
    private String pid;
    private int queuePos;
    private int bootElapsed;
    private boolean booted;
    private boolean called;
    private boolean done;
    /** 本平台已重试次数（抓空/超时时 +1，最多 MAX_RETRY）。 */
    private int retries;
    private static final int MAX_RETRY = 2;
    /** 「本轮结束」是否已经通知过 SearchPage（onDestroy 兜底用）。 */
    private boolean finishedNotified;

    public class Bridge {
        @JavascriptInterface
        public void deliver(String json) {
            if (done) return;
            done = true;
            final String t = json == null ? "{}" : json;
            ui.post(new Runnable() { public void run() { store(t, null); } });
        }

        @JavascriptInterface
        public void error(String msg) {
            if (done) return;
            done = true;
            final String m = msg == null ? "unknown" : msg;
            ui.post(new Runnable() { public void run() { store(null, m); } });
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { build(); } catch (Throwable t) { finishErr(String.valueOf(t)); }
    }

    private void build() {
        Intent in = getIntent();
        if (in == null) { finish(); return; }
        kw = in.getStringExtra(EXTRA_KW);
        String csv = in.getStringExtra(EXTRA_IDS);
        if (csv != null && csv.length() > 0) {
            // 整队：直连 + 网页都进来（直连的会走 runDirect 分支）
            for (String one : csv.split(",")) {
                String s = one.trim();
                if (s.length() > 0 && Registry.get(s) != null) queue.add(s);
            }
        } else {
            pid = in.getStringExtra(EXTRA_ID);
            if (pid != null) queue.add(pid);
        }
        if (queue.isEmpty()) { finish(); return; }
        try { Logins.init(this); } catch (Throwable ignored) {}

        // ── 优先静默模式：1x1 悬浮窗承载 WebView，用户看不到任何界面，
        //    可以照常用手机；没有悬浮窗权限才退回全屏 Activity。
        headless = new HeadlessWeb(this);
        silent = headless.attach();
        web = silent ? headless.web() : null;

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        if (web == null) {
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setCacheMode(WebSettings.LOAD_DEFAULT);
            // 全部用桌面 UA。抖音在移动 UA 下会走 Lynx 纯文本渲染，
            // 一个 a[href*="/user/"] 都没有（见 FINDINGS 第八轮），那是空结果的根因。
            s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportMultipleWindows(false);
            s.setJavaScriptCanOpenWindowsAutomatically(false);
        }

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "QuanSo");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                if (done || called) return;
                // 迟到的加载回调：此时队列可能已经推进到别的平台了
                if (!WebExtract.has(pid)) return;
                Platform lp = Registry.get(pid);
                status.setText(lp == null ? "等页面就绪…" : ("正在查 " + lp.label));
                ui.postDelayed(new Runnable() { public void run() { tryBoot(); } }, 900);
            }
        });

        // ── 进度页：整屏只放「N/31」+ 下面一条进度条。
        //    WebView 铺在最底层（必须有真实尺寸，否则 SPA 不渲染、DOM 全 0）。
        int pad = Ui.dp(this, 24);
        LinearLayout overlay = Widgets.vbox(this);
        overlay.setBackgroundColor(0xF70D1117);
        overlay.setPadding(pad, pad, pad, pad);
        overlay.setGravity(android.view.Gravity.CENTER);

        // 圆环进度（大号 N/31）
        progressText = Ui.text(this, "0/" + queue.size(), 44f, Ui.TEXT, true);
        progressText.setGravity(android.view.Gravity.CENTER);
        overlay.addView(progressText);

        status = Ui.text(this, "准备中…", 13f, Ui.TEXT_DIM, false);
        status.setGravity(android.view.Gravity.CENTER);
        status.setPadding(0, Ui.dp(this, 10), 0, 0);
        overlay.addView(status);

        // 细进度条
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                Ui.dp(this, 220), Ui.dp(this, 4));
        blp.topMargin = Ui.dp(this, 22);
        bar.setLayoutParams(blp);
        overlay.addView(bar);

        // 进度页**始终显示**（用户要求：点搜索就进一个只显示 N/31 的界面）。
        // 静默模式的区别只是 WebView 挂在 1x1 悬浮窗上而不是铺在这个界面里 ——
        // 好处是用户按 Home 切走后，抓取仍然继续（悬浮窗里的 WebView 不被节流）。
        if (!silent) {
            root.addView(web, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        }
        root.addView(overlay, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        startNext();
    }

    // ───────────────────────── 队列推进 ─────────────────────────

    private void startNext() {
        if (queuePos >= queue.size()) { finishAll(); return; }
        pid = queue.get(queuePos);
        queuePos++;
        done = false;
        booted = false;
        called = false;
        bootElapsed = 0;
        retries = 0;

        Platform p = Registry.get(pid);
        String label = p == null ? pid : p.label;
        // 大号数字只显示「已完成 / 总数」，下面一行说明当前在查谁
        int doneN = queuePos - 1;
        if (progressText != null) progressText.setText(doneN + "/" + queue.size());
        status.setText("正在查 " + label);
        if (bar != null) bar.setProgress(Math.max(2, doneN * 100 / Math.max(1, queue.size())));

        // 直连平台：不需要 WebView，起个线程打完就推进
        if (!WebExtract.has(pid)) {
            runDirect(pid, kw);
            return;
        }

        String page = WebExtract.page(pid, kw);
        if (page == null) { startNext(); return; }

        // 抖音/快手：每次换页前清掉它自己的 Cookie（「架空曲奇」）。
        // 只清这两个平台的域，不动 TapTap 等其它平台的会话（那会让它首屏进错误页）。
        try { CookieClear.clearFor(CookieManager.getInstance(), pid); } catch (Throwable ignored) {}
        // 每换一个平台重新注入它自己的 Cookie（不同平台域不同）
        try { injectCookies(CookieManager.getInstance()); } catch (Throwable ignored) {}
        // 每个平台开一张干净的「页面状态」：不清 storage（清了 TapTap 会报加载失败），
        // 但把上一轮的 JS 变量清掉，避免 BOOT 计数器串到下一个平台。
        try { web.clearHistory(); } catch (Throwable ignored) {}
        try { web.loadUrl(page); } catch (Throwable t) { record(pid, null, String.valueOf(t)); }
    }

    /**
     * 把已保存的 Cookie 写进 WebView 的 CookieManager。
     *
     * <p>用户可能在「账号」页用应用内 WebView 真登录过（拿到了平台下发的完整 Cookie），
     * 也可能手动粘了一串。两种都从 Logins 读，逐条 setCookie。
     */
    private void injectCookies(CookieManager cm) {
        try {
            String domain = LoginInfo.domain(pid);
            String raw = Logins.get(pid);
            if (raw == null || raw.length() == 0) return;
            String host = domain != null ? domain : guessHost(pid);
            if (host == null || host.length() == 0) return;
            String[] parts = raw.split(";");
            for (String one : parts) {
                String kv = one.trim();
                if (kv.length() == 0) continue;
                String low = kv.toLowerCase();
                if (low.startsWith("domain=") || low.startsWith("path=")
                        || low.startsWith("expires=") || low.startsWith("max-age=")
                        || low.startsWith("secure") || low.startsWith("httponly")
                        || low.startsWith("samesite")) continue;
                cm.setCookie("https://" + host, kv);
                if (host.indexOf('.') > 0) cm.setCookie("https://." + host, kv);
            }
            cm.flush();
        } catch (Throwable ignored) {}
    }

    private String guessHost(String id) {
        if ("douyin".equals(id)) return "douyin.com";
        if ("heybox".equals(id)) return "xiaoheihe.cn";
        if ("weibo".equals(id)) return "weibo.com";
        if ("douban".equals(id)) return "douban.com";
        if ("taptap".equals(id)) return "taptap.cn";
        if ("youku".equals(id)) return "youku.com";
        if ("qqlive".equals(id)) return "qq.com";
        if ("toutiao".equals(id)) return "toutiao.com";
        if ("skland".equals(id)) return "skland.com";
        if ("kuro".equals(id)) return "kurobbs.com";
        return null;
    }

    /**
     * 直连平台：后台线程打一次 API，结果塞进 WebExtract 的同一个信箱，
     * UI 那边用同一条链路收取 —— 进度页只负责推进，不用关心平台类型。
     */
    private void runDirect(final String id, final String keyword) {
        new Thread(new Runnable() {
            public void run() {
                final Platform p = Registry.get(id);
                String raw = null;
                String err = null;
                long t0 = System.currentTimeMillis();
                try {
                    if (p == null) err = "未注册";
                    else raw = p.search(keyword);
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName()
                        + (t.getMessage() == null ? "" : " · " + t.getMessage());
                }
                final long ms = System.currentTimeMillis() - t0;
                final String fraw = raw;
                final String ferr = err;

                ui.post(new Runnable() {
                    public void run() {
                        if (done) return;
                        done = true;
                        String payload;
                        if (ferr != null) {
                            payload = null;
                        } else {
                            // 直连返回的是文本，包成 {users:[...]} 让 UI 统一处理
                            java.util.List<com.charlotte.android.Hit> hs =
                                    com.charlotte.android.TextHits.parse(fraw, id);
                            if (hs.isEmpty()) {
                                // 解析不出结构化条目 → 直接把原文交给 UI
                                payload = "{\"raw\":" + quote(fraw == null ? "" : fraw)
                                        + ",\"_ms\":" + ms + "}";
                            } else {
                                StringBuilder b = new StringBuilder("{\"users\":[");
                                for (int i = 0; i < hs.size(); i++) {
                                    if (i > 0) b.append(',');
                                    b.append(hs.get(i).toJson().toString());
                                }
                                b.append("],\"_ms\":").append(ms).append('}');
                                payload = b.toString();
                            }
                        }
                        if (ferr != null) {
                            record(id, null, ferr);
                        } else {
                            store(payload, null);
                        }
                    }
                });
            }
        }, "direct-" + id).start();
    }

    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch == '\n') b.append("\\n");
            else if (ch == '\r') b.append("\\r");
            else if (ch == '\t') b.append("\\t");
            else if (ch < 0x20) b.append(" ");
            else b.append(ch);
        }
        return b.append('"').toString();
    }

    /** 反复尝试注入引导脚本，直到它自己说「可以抓了」。 */
    private void tryBoot() {
        if (done || called) return;
        // 迟到的 BOOT 回调可能已经在处理下一个（直连）平台了，别串过去
        if (!WebExtract.has(pid)) { startNext(); return; }
        if (booted) { doCall(); return; }

        bootElapsed += BOOT_RETRY_MS;
        // 腾讯视频的搜索页要 12~20 秒才把「用户」tab 和结果画出来，
        // 统一 30 秒不够，单独放宽到 45 秒。
        // 单平台预算：腾讯视频最慢（要 10~20 秒才画出用户 tab），
        // 快手可能直接是错误页（预算给长了就是干等），其余按默认。
        int budget = MAX_BOOT_MS;
        if ("qqlive".equals(pid)) budget = 55000;
        else if ("youku".equals(pid)) budget = 40000;
        if (bootElapsed > budget) {
            record(pid, null, "页面没就绪（可能被风控或需要登录）");
            return;
        }

        String boot = WebExtract.boot(pid);
        if (boot == null) { doCall(); return; }

        web.evaluateJavascript(boot, new android.webkit.ValueCallback<String>() {
            public void onReceiveValue(String v) {
                if (done || called) return;
                boolean ok = v != null && v.contains("true");
                bar.setProgress(Math.min(85, 4 + bootElapsed * 80 / MAX_BOOT_MS));
                if (ok) {
                    booted = true;
                    ui.postDelayed(new Runnable() { public void run() { doCall(); } }, renderWait(pid));
                } else {
                    status.setText("等页面就绪… " + (bootElapsed / 1000) + "s");
                    ui.postDelayed(new Runnable() { public void run() { tryBoot(); } }, BOOT_RETRY_MS);
                }
            }
        });
    }

    /** 用页面的 JS 客户端发搜索请求。 */
    private void doCall() {
        if (done || called) return;
        final String callPid = pid;

        // ── 守卫：只有网页平台才该走到这里。
        //    上一版没有这道判断，上一个网页的 onPageFinished 迟到时
        //    （pid 已经换成下一个直连平台）会对着直连平台调 call()，
        //    必然拿到 null，然后报「no call for p_zhihu」这种莫名其妙的错误。
        if (!WebExtract.has(callPid)) {
            // 直连平台由 runDirect 负责，这里直接放行让它去跑
            startNext();
            return;
        }

        called = true;
        final String call = WebExtract.call(callPid, kw);
        if (call == null) { record(callPid, null, "这个平台还没配抓取脚本"); return; }

        bar.setProgress(92);
        status.setText("(" + queuePos + "/" + queue.size() + ") 搜索「" + kw + "」…");
        try { web.evaluateJavascript(call, null); } catch (Throwable t) { }

        ui.postDelayed(new Runnable() {
            public void run() {
                if (done) return;
                if (!callPid.equals(pid)) return;
                record(callPid, null, "接口没有返回（可能被风控或需要登录）");
            }
        }, callWait(callPid));
    }

    // ───────────────────────── 收结果 ─────────────────────────

    /**
     * 单平台结果落库，然后推进队列。
     *
     * <p><b>抓空要重试</b>：这些平台的结果是异步渲染的，BOOT 判定「就绪」和结果真正
     * 画进 DOM 之间还有一段窗口。用户反馈的「刚刚还能搜到库街区 / TapTap / 优酷，
     * 现在就搜不到」就是这个窗口在抖 —— 同一次安装、同一套代码，结果时有时无。
     *
     * <p>所以：解析出 0 条就重来一遍（最多 {@link #MAX_RETRY} 次），
     * 还空才把空结果交回去。这是把「不稳定」变成「慢一点但稳定」最直接的办法。
     */
    private void store(String json, String err) {
        final String id = pid;
        // 直连平台重试没意义（它不像网页有渲染窗口），只对网页平台做空重试
        boolean empty = WebExtract.has(pid) && isEmptyResult(json);
        if (empty && err == null && retries < MAX_RETRY) {
            retries++;
            // 重试前把上一轮的 JS 计数清掉，否则 BOOT 里的 __qxx 计数会让它直接放行
            try {
                web.evaluateJavascript(
                    "(function(){window.__qdy=0;window.__qtt=0;window.__qdb=0;window.__qdb2=0;"
                  + "window.__qsk=0;window.__qkr=0;window.__qqv=0;window.__qyk=0;"
                  + "window.__qhb=0;window.__qwb=0;return true;})()", null);
            } catch (Throwable ignored) {}
            done = false; booted = false; called = false; bootElapsed = 0;
            bar.setProgress(6);
            status.setText("(" + queuePos + "/" + queue.size() + ") 结果为空，重试 "
                    + retries + "/" + MAX_RETRY);
            ui.postDelayed(new Runnable() {
                public void run() {
                    String page = WebExtract.page(id, kw);
                    if (page == null) { startNext(); return; }
                    try { web.loadUrl(page); } catch (Throwable t) { startNext(); }
                }
            }, 1200);
            return;
        }

        retries = 0;
        if (progressText != null) progressText.setText(queuePos + "/" + queue.size());
        try {
            if (err != null) WebExtract.putError(id, err);
            else WebExtract.put(id, json);
        } catch (Throwable ignored) {}
        WebExtract.putPending(id);
        try { com.charlotte.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        bar.setProgress(100);
        ui.postDelayed(new Runnable() {
            public void run() {
                try { web.stopLoading(); } catch (Throwable ignored) {}
                startNext();
            }
        }, 350);
    }

    /** 这个 JSON 里有没有解析出用户。 */
    private boolean isEmptyResult(String json) {
        if (json == null) return true;
        try {
            List<com.charlotte.android.Hit> hs = WebExtract.parse(pid, json);
            return hs.isEmpty();
        } catch (Throwable t) {
            return true;
        }
    }

    private void record(String id, String json, String err) {
        if (err != null) {
            try { WebExtract.putError(id, err); WebExtract.putPending(id); } catch (Throwable ignored) {}
        } else {
            try { WebExtract.put(id, json); WebExtract.putPending(id); } catch (Throwable ignored) {}
        }
        try { com.charlotte.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        startNext();
    }

    private void finishAll() {
        try {
            if (!finishedNotified) {
                finishedNotified = true;
                // 先通知结果页填数据，再关掉进度页 —— 用户按返回就能看到结果
                com.charlotte.android.ui.SearchPage.notifyDone();
            }
        } catch (Throwable ignored) {}
        // 进度走满一帧再关，避免用户看不到 100%
        try {
            if (progressText != null) progressText.setText(queue.size() + "/" + queue.size());
            if (bar != null) bar.setProgress(100);
        } catch (Throwable ignored) {}
        ui.postDelayed(new Runnable() {
            public void run() { finish(); }
        }, 600);
    }

    private void finishErr(String msg) {
        try { WebExtract.putError(pid, msg); WebExtract.putPending(pid); } catch (Throwable ignored) {}
        try { com.charlotte.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        finish();
    }

    @Override
    public void onBackPressed() {
        // 后台跑的时候别让人误关
        if (queuePos < queue.size() || !done) return;
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        // ── 关键兜底：不管是正常结束、被系统杀、还是用户返回，
        //    都要把「本轮结束」通知出去。否则 SearchPage.running 永远是 true，
        //    界面就卡在「checking … 23/31」、按钮停在「...」，再点也没反应
        //    （这就是用户截图里那个状态）。
        try {
            if (!finishedNotified) {
                finishedNotified = true;
                com.charlotte.android.ui.SearchPage.notifyDone();
            }
        } catch (Throwable ignored) {}

        ui.removeCallbacksAndMessages(null);
        if (headless != null && headless.isAttached()) {
            try {
                if (web != null) web.removeJavascriptInterface("QuanSo");
            } catch (Throwable ignored) {}
            headless.detach();
            web = null;
        }
        if (web != null) {
            try {
                web.stopLoading();
                web.removeJavascriptInterface("QuanSo");
                web.destroy();
            } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }
}
