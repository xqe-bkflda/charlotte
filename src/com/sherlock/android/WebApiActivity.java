package com.sherlock.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.ui.ProgressPanel;
import com.sherlock.android.ui.Ui;
import com.sherlock.android.ui.Widgets;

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
    /** 本轮搜索的序号：旧 Activity 的迟到回调凭它被丢弃，避免误杀新一轮。 */
    public static final String EXTRA_RUN = "run_seq";

    private static final int BOOT_RETRY_MS = 700;
    private static final int MAX_BOOT_MS = 30000;
    /** CALL 超时。腾讯视频/优酷的页面极慢，单独放宽（否则 BOOT 一过就超时）。 */
    private static int callWait(String id) {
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
    private com.sherlock.android.ui.ProgressPanel panel;
    private LinearLayout statHits;
    private LinearLayout statDone;
    private LinearLayout statFail;
    private TextView backBtn;
    private TextView cancelBtn;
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
    /** 用户点了取消：之后所有回调（store/record/runDirect/JS）都不再推进。 */
    private volatile boolean cancelled;
    /** Activity 已销毁：web 被置 null，所有延迟回调都要靠 stale() 挡住，别再碰 web。 */
    private volatile boolean destroyed;
    private int myRun;
    private static volatile WebApiActivity CURRENT;

    /**
     * 旧一轮的回调（延迟 post / JS / 线程）在新一轮开始后要全部丢弃。
     *
     * <p>注意：这里刻意<b>不含 done</b>。done 表示「本平台已收到结果，正在落库/推进」，
     * 而 store()/record()/startNext() 都会在完成时把 done 置 true，若 stale() 含 done，
     * 结果回调一进来就被自己挡掉 —— 表现就是「扫完一个就停」甚至「一个都不扫」。
     * 需要屏蔽「收到结果后又来一次」的地方，显式写成 {@code done || stale()}。
     */
    private boolean stale() {
        return destroyed || cancelled || Progress.isCancelled()
                || (myRun != 0 && myRun != com.sherlock.android.ui.SearchPage.currentRun());
    }

    public class Bridge {
        @JavascriptInterface
        public void deliver(String json) {
            // 同一个平台可能 deliver 多次；done 一旦置位就丢掉重复回调。
            if (done || stale()) return;
            done = true;
            final String t = json == null ? "{}" : json;
            ui.post(new Runnable() { public void run() { store(t, null); } });
        }

        @JavascriptInterface
        public void error(String msg) {
            if (done || stale()) return;
            done = true;
            final String m = msg == null ? "unknown" : msg;
            ui.post(new Runnable() { public void run() { store(null, m); } });
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Ui.applyTheme(this, Prefs.theme(this)); } catch (Throwable ignored) {}
        CURRENT = this;
        try { build(); } catch (Throwable t) { finishErr(String.valueOf(t)); }
    }

    private void build() {
        Intent in = getIntent();
        if (in == null) { finish(); return; }
        kw = in.getStringExtra(EXTRA_KW);
        myRun = in.getIntExtra(EXTRA_RUN, 0);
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
        // 把队列摊开成进度清单（每个平台一个「待查」行）
        try {
            List<com.sherlock.android.Platform> ps = new ArrayList<com.sherlock.android.Platform>();
            for (String id : queue) {
                com.sherlock.android.Platform p = Registry.get(id);
                if (p != null) ps.add(p);
            }
            com.sherlock.android.Progress.reset(kw, ps);
        } catch (Throwable ignored) {}
        try { Logins.init(this); } catch (Throwable ignored) {}

        // ── 优先静默模式：1x1 悬浮窗承载 WebView，用户看不到任何界面，
        //    可以照常用手机；没有悬浮窗权限才退回全屏 Activity。
        headless = new HeadlessWeb(this);
        silent = headless.attach();
        web = silent ? headless.web() : null;

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackground(Ui.gridBackground(this));

        if (web == null) {
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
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

        // ── 进度页：平台清单（每个平台一行状态）+ 顶部实时统计。
        //    WebView 铺在最底层（必须有真实尺寸，否则 SPA 不渲染、DOM 全 0）。
        //    v2.0 是「2/31」一个大数字杵在黑屏上 —— 用户不知道在查谁、
        //    不知道还剩多少、更不敢离开。这一版摊开成清单。
        int pad = Ui.dp(this, 20);
        LinearLayout overlay = Widgets.vbox(this);
        // 不透明纸面底：非静默模式下 WebView 铺在底层，透明叠加会让人误以为界面是透明的
        overlay.setBackgroundColor(Ui.BG);
        overlay.setPadding(pad, Ui.dp(this, 24), pad, Ui.dp(this, 16));

        // 顶部：关键词 + 大号进度数字
        LinearLayout topRow = Widgets.hbox(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout topCol = Widgets.vbox(this);
        topCol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView kwLabel = Ui.text(this, kw == null ? "" : kw, 15f, Ui.TEXT, true);
        kwLabel.setMaxLines(1);
        kwLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        topCol.addView(kwLabel);
        status = Ui.text(this, "准备中…", 12.5f, Ui.TEXT_DIM, false);
        status.setPadding(0, Ui.dp(this, 3), 0, 0);
        topCol.addView(status);
        topRow.addView(topCol);

        progressText = Ui.bigNum(this, "0/" + queue.size(), 26f, Ui.ACCENT_2);
        progressText.setGravity(Gravity.CENTER_VERTICAL);
        topRow.addView(progressText);
        overlay.addView(topRow);

        // 三格统计
        LinearLayout stats = Widgets.hbox(this);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = Ui.dp(this, 14);
        stats.setLayoutParams(stlp);
        statHits = Widgets.statTile(this, "命中", "0", Ui.OK);
        statDone = Widgets.statTile(this, "已查", "0/" + queue.size(), Ui.TEXT);
        statFail = Widgets.statTile(this, "失败", "0", Ui.ERR);
        stats.addView(statHits);
        stats.addView(statDone);
        stats.addView(statFail);
        overlay.addView(stats);

        // 细进度条
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3));
        blp.topMargin = Ui.dp(this, 14);
        bar.setLayoutParams(blp);
        overlay.addView(bar);

        // 平台清单（可滚动）
        panel = new ProgressPanel(this);
        ScrollView panelScroll = new ScrollView(this);
        panelScroll.setFillViewport(true);
        panelScroll.addView(panel, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        plp.topMargin = Ui.dp(this, 6);
        panelScroll.setLayoutParams(plp);
        overlay.addView(panelScroll);

        // 底部两个按钮：回到主界面（不杀搜索）/ 取消
        LinearLayout bottom = Widgets.hbox(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp2.topMargin = Ui.dp(this, 12);
        bottom.setLayoutParams(blp2);

        backBtn = Widgets.ghostButton(this, "后台抓取");
        backBtn.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        backBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // 只关掉进度页，搜索在后台继续跑（WebView 在悬浮窗里，不受影响）
                try { moveTaskToBack(true); } catch (Throwable ignored) {}
            }
        });
        bottom.addView(backBtn);

        cancelBtn = Widgets.ghostButton(this, "取消");
        cancelBtn.setTextColor(Ui.ERR);
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.leftMargin = Ui.dp(this, 8);
        cancelBtn.setLayoutParams(clp2);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { cancelRun(); }
        });
        bottom.addView(cancelBtn);
        overlay.addView(bottom);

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
        // 用户点了「取消」：停在这里，把已抓到的结果交给主界面
        if (stale()) { stopCancelled(); return; }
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
        try { com.sherlock.android.Progress.markRunning(pid, label); } catch (Throwable ignored) {}
        refreshPanel();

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
        if ("toutiao".equals(id)) return "toutiao.com";
        if ("skland".equals(id)) return "skland.com";
        if ("kuro".equals(id)) return "kurobbs.com";
        return null;
    }

    /** 刷新清单 + 顶部统计。 */
    private void refreshPanel() {
        try {
            if (panel != null) panel.refresh();
            Widgets.setStatValue(statHits, String.valueOf(
                    com.sherlock.android.Progress.hits()), Ui.OK);
            Widgets.setStatValue(statDone, com.sherlock.android.Progress.done() + "/"
                    + com.sherlock.android.Progress.total(), Ui.TEXT);
            Widgets.setStatValue(statFail, String.valueOf(
                    com.sherlock.android.Progress.failed()), Ui.ERR);
        } catch (Throwable ignored) {}
    }

    /** 用户点了「取消」：立刻停掉本轮，已到达的结果交给主界面。 */
    private void cancelRun() {
        if (cancelled) return;
        cancelled = true;
        done = true;
        try { com.sherlock.android.Progress.cancel(); } catch (Throwable ignored) {}
        try { status.setText("已取消"); } catch (Throwable ignored) {}
        try { cancelBtn.setEnabled(false); } catch (Throwable ignored) {}
        try { ui.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        try { if (web != null) web.stopLoading(); } catch (Throwable ignored) {}
        // 把队列里已经抓到的结果全部推给主界面（之前只推一个槽会丢）
        try { com.sherlock.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        stopCancelled();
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
                        if (stale()) return;
                        done = true;
                        String payload;
                        if (ferr != null) {
                            payload = null;
                        } else {
                            // 直连返回的是文本，包成 {users:[...]} 让 UI 统一处理
                            java.util.List<com.sherlock.android.Hit> hs =
                                    com.sherlock.android.TextHits.parse(fraw, id);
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

    /** WebView 还活着吗？Activity 被销毁后 web 被置 null，延迟回调必须靠这个挡住。 */
    private boolean webAlive() {
        return web != null && !isFinishing();
    }

    /** 本轮抓取页是否还在（悬浮窗点击据此决定带回哪个界面）。 */
    public static boolean alive() { return CURRENT != null; }

    /** 把正在跑的抓取页带回前台，不销毁它 —— 搜索在它的 1x1 WebView 里继续。 */
    public static void bringToFront(Context ctx) {
        if (CURRENT == null) return;
        Intent i = new Intent(ctx, WebApiActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { ctx.startActivity(i); } catch (Throwable ignored) {}
    }

    /** 反复尝试注入引导脚本，直到它自己说「可以抓了」。 */
    private void tryBoot() {
        if (done || stale() || called) return;
        // Activity 被销毁后（点悬浮窗 CLEAR_TOP / 系统回收）web 已是 null，
        // 但之前 postDelayed 的回调还会进来；直接 evaluateJavascript 会 NPE 崩溃。
        if (!webAlive()) return;
        // 迟到的 BOOT 回调可能已经在处理下一个（直连）平台了，别串过去
        if (!WebExtract.has(pid)) { startNext(); return; }
        if (booted) { doCall(); return; }

        bootElapsed += BOOT_RETRY_MS;
        int budget = "youku".equals(pid) ? 40000 : MAX_BOOT_MS;
        if (bootElapsed > budget) {
            record(pid, null, "页面没就绪（可能被风控或需要登录）");
            return;
        }

        String boot = WebExtract.boot(pid);
        if (boot == null) { doCall(); return; }

        web.evaluateJavascript(boot, new android.webkit.ValueCallback<String>() {
            public void onReceiveValue(String v) {
                if (done || stale() || called) return;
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
        if (done || stale() || called) return;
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
                // 结果已收到(done)就别再报「接口没返回」了；用 done||stale 而非只靠 stale。
                if (done || stale()) return;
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
        if (stale()) return;
        final String id = pid;
        // 直连平台重试没意义（它不像网页有渲染窗口），只对网页平台做空重试
        boolean empty = WebExtract.has(pid) && isEmptyResult(json);
        // 抖音曾因按昵称去重把多条合成 1 条；命中过少也当「渲染没稳」重试一次。
        boolean thin = "douyin".equals(pid) && thinResult(json);
        if ((empty || thin) && err == null && retries < MAX_RETRY) {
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
                    if (stale()) return;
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
        try { com.sherlock.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        try {
            // 命中条数在这里算准：进度页和主界面共用同一份状态
            com.sherlock.android.Progress.markDone(id,
                    err == null ? countHits(id, json) : 0, err);
        } catch (Throwable ignored) {}
        refreshPanel();
        bar.setProgress(100);
        ui.postDelayed(new Runnable() {
            public void run() {
                if (stale()) return;
                try { web.stopLoading(); } catch (Throwable ignored) {}
                startNext();
            }
        }, 350);
    }

    /** 这个 JSON 里有没有解析出用户。 */
    private boolean isEmptyResult(String json) {
        if (json == null) return true;
        try {
            List<com.sherlock.android.Hit> hs = WebExtract.parse(pid, json);
            return hs.isEmpty();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 抖音：解析出的用户少于 2 条，视为渲染还没稳，值得再试一次。 */
    private boolean thinResult(String json) {
        if (json == null) return true;
        try {
            List<com.sherlock.android.Hit> hs = WebExtract.parse(pid, json);
            return hs.size() < 2;
        } catch (Throwable t) {
            return true;
        }
    }

    private void record(String id, String json, String err) {
        if (stale()) return;
        if (err != null) {
            try { WebExtract.putError(id, err); WebExtract.putPending(id); } catch (Throwable ignored) {}
        } else {
            try { WebExtract.put(id, json); WebExtract.putPending(id); } catch (Throwable ignored) {}
        }
        try { com.sherlock.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        try {
            com.sherlock.android.Progress.markDone(id,
                    err == null ? countHits(id, json) : 0, err);
        } catch (Throwable ignored) {}
        refreshPanel();
        startNext();
    }

    /** 一条结果里解析出多少个命中（和主界面展示口径一致）。 */
    private int countHits(String id, String json) {
        if (json == null) return 0;
        try {
            List<Hit> hs = WebExtract.parse(id, json);
            if (!hs.isEmpty()) return hs.size();
            String raw = WebExtract.rawOf(json);
            if (raw != null && raw.trim().length() > 0 && !looksNotFound(raw)) {
                List<Hit> th = TextHits.parse(raw, id);
                return th.isEmpty() ? 1 : th.size();
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private static boolean looksNotFound(String raw) {
        return raw.startsWith("⚠") || raw.contains("未找到") || raw.contains("Not Found")
                || raw.startsWith("搜索异常") || raw.contains("返回错误");
    }

    private void finishAll() {
        try { com.sherlock.android.Progress.finish(); } catch (Throwable ignored) {}
        try { ProgressOverlay.hide(this); } catch (Throwable ignored) {}
        try {
            if (!finishedNotified) {
                finishedNotified = true;
                // 先通知结果页填数据，再关掉进度页 —— 用户按返回就能看到结果
                com.sherlock.android.ui.SearchPage.notifyDone(myRun);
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

    /** 用户中途取消：把已抓到的结果交回主界面，不视为「跑完」。 */
    private void stopCancelled() {
        try { com.sherlock.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        try { com.sherlock.android.Progress.finish(); } catch (Throwable ignored) {}
        try { ProgressOverlay.hide(this); } catch (Throwable ignored) {}
        try {
            if (!finishedNotified) {
                finishedNotified = true;
                com.sherlock.android.ui.SearchPage.notifyDone(myRun);
            }
        } catch (Throwable ignored) {}
        if (status != null) status.setText("已取消 · 已抓到的结果已保存");
        ui.postDelayed(new Runnable() {
            public void run() { finish(); }
        }, 300);
    }

    private void finishErr(String msg) {
        try { WebExtract.putError(pid, msg); WebExtract.putPending(pid); } catch (Throwable ignored) {}
        try { com.sherlock.android.ui.SearchPage.notifyPending(); } catch (Throwable ignored) {}
        finish();
    }

    @Override
    public void onBackPressed() {
        // 后台跑的时候别让人误关
        if (queuePos < queue.size() || !done) return;
        super.onBackPressed();
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppLifecycle.onStart(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppLifecycle.onStop(this);
    }

    /** 强制重启：停掉正在跑的上一轮抓取页。 */
    public static void cancelCurrent() {
        final WebApiActivity a = CURRENT;
        if (a != null) {
            a.runOnUiThread(new Runnable() {
                public void run() { try { a.cancelRun(); } catch (Throwable ignored) {} }
            });
        }
    }

    @Override
    protected void onDestroy() {
        // 先置位，确保 onDestroy 之后任何 postDelayed / JS 回调都在 stale() 处止步，
        // 不会再对已销毁的 web 调 evaluateJavascript（那个 main 线程 NPE 的根因）。
        destroyed = true;
        ui.removeCallbacksAndMessages(null);
        if (CURRENT == this) CURRENT = null;
        // ── 关键兜底：不管是正常结束、被系统杀、还是用户返回，
        //    都要把「本轮结束」通知出去。否则 SearchPage.running 永远是 true，
        //    界面就卡在「checking … 23/31」、按钮停在「...」，再点也没反应
        //    （这就是用户截图里那个状态）。
        try {
            if (!finishedNotified) {
                finishedNotified = true;
                com.sherlock.android.ui.SearchPage.notifyDone(myRun);
            }
        } catch (Throwable ignored) {}
        try { com.sherlock.android.Progress.finish(); } catch (Throwable ignored) {}
        try { ProgressOverlay.hide(this); } catch (Throwable ignored) {}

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
                web.clearCache(true);
                web.clearHistory();
                web.removeJavascriptInterface("QuanSo");
                web.destroy();
            } catch (Throwable ignored) {}
        }
        // 只清网页缓存，保留登录 cookie（清 WebStorage 会把各平台登录一起抹掉）
        super.onDestroy();
    }
}
