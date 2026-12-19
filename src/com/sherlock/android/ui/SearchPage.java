package com.sherlock.android.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.Export;
import com.sherlock.android.Hit;
import com.sherlock.android.MaigretEngine;
import com.sherlock.android.Platform;
import com.sherlock.android.Prefs;
import com.sherlock.android.Progress;
import com.sherlock.android.Registry;
import com.sherlock.android.SearchService;
import com.sherlock.android.SearchEngine;
import com.sherlock.android.WebApiActivity;
import com.sherlock.android.WebExtract;

import android.os.PowerManager;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页 · Signal Desk：一个昵称，扫全部平台节点。
 *
 * <pre>
 * ▸ SCANNING · @lost7 · 27 NODES
 * ▸ COMPLETE · 3 HITS / 27 NODES
 * </pre>
 *
 * 版式是等宽信号台风格：方角细线、细线网格、数据格统计。
 * 未找到的平台不占一行 —— 只有命中才画。全部未找到时给一行总结。
 */
public class SearchPage extends ScrollView {

    /** 当前活着的首页实例。WebApiActivity 抓完直接推结果，不必等 onResume。 */
    private static volatile SearchPage LIVE;
    /**
     * 当前搜索轮次号（不随 View detach 清空）。
     * 关键：WebApiActivity 在新的 task 里跑，MainActivity 转入后台时
     * SearchPage 可能被 detach，LIVE 会被置 null。若 currentRun() 依赖 LIVE，
     * 就会返回 0，而 WebApiActivity 的 myRun=seq≠0 —— stale() 误判为「旧回调」
     * 直接 stopCancelled()，表现就是「点搜索进度页秒关且一个都不扫」。
     */
    private static volatile int CURRENT_RUN = 0;
    /** 点了搜索但还没悬浮窗权限时暂存的用户名，授权回来自动开搜。 */
    private static volatile String PENDING_KW = null;

    public static void notifyPending() {
        final SearchPage p = LIVE;
        if (p == null) return;
        p.post(new Runnable() { public void run() { p.flushAllWeb(); } });
    }

    /** 当前搜索轮次号（旧一轮的异步回调据此丢弃）。 */
    public static int currentRun() {
        return CURRENT_RUN;
    }

    /** WebApiActivity 把整队跑完了（或用户取消 / Activity 被销毁时的兜底调用）。 */
    public static void notifyDone(final int run) {
        final SearchPage p = LIVE;
        if (p == null) return;
        p.post(new Runnable() { public void run() {
            if (run != 0 && run != p.runSeq) return;
            p.webQueueDone();
        } });
    }

    /** 一轮结束（无论正常、取消、超时）：复位按钮、显示结果、允许重新搜索。 */
    private void endRun(String text, int color, boolean cancelled) {
        running = false;
        runStartedAt = 0;
        try { Progress.finish(); } catch (Throwable ignored) {}
        try { com.sherlock.android.ProgressOverlay.hide(getContext()); } catch (Throwable ignored) {}
        markRunning(false);
        try {
            if (watchdog != null) removeCallbacks(watchdog);
        } catch (Throwable ignored) {}
        watchdog = null;
        releaseWake();
        try { SearchService.stop(getContext()); } catch (Throwable ignored) {}
        try { goBtn.setText("搜索"); } catch (Throwable ignored) {}
        refreshExport();
        summary.setText(text);
        summary.setTextColor(color);
        if (!cancelled && Prefs.scanWeb(getContext())) scanWeb();
    }

    /**
     * 本轮结束的持久化标记。
     *
     * <p>写 SharedPreferences 而不是只留内存标志 —— 进程被系统杀掉后重建时，
     * 内存里的 running 没了，但界面必须知道「上一轮已经结束」，否则要么卡在
     * checking、要么永远不敢再开始。
     */
    private void markRunning(boolean v) {
        try {
            getContext().getApplicationContext()
                .getSharedPreferences("charlotte_run", Context.MODE_PRIVATE)
                .edit().putBoolean("running", v)
                .putLong("started", v ? System.currentTimeMillis() : 0L)
                .apply();
        } catch (Throwable ignored) {}
    }

    private final EditText kw;
    private HorizontalScrollView historyRow;
    private final LinearLayout list;
    private final TextView summary;
    private final TextView goBtn;
    private final Map<String, View> rows = new LinkedHashMap<String, View>();
    private final List<Platform> webQueue = new ArrayList<Platform>();
    /** 全部命中，导出用（按平台顺序）。 */
    private final List<Export.Row> collected = new ArrayList<Export.Row>();
    private final List<String> errors = new ArrayList<String>();
    private TextView exportBtn;
    private android.widget.ProgressBar progress;
    private LinearLayout statHits, statDone, statFail;
    private boolean running;
    private String currentKw = "";
    private int foundCount;
    private int doneCount;
    private int totalCount;
    private PowerManager.WakeLock wake;
    /** 每次搜索自增；旧一轮的回调凭这个被丢弃，避免污染新一轮。 */
    private int runSeq;
    private long runStartedAt;
    /** 看门狗：超过这个时间还在 running 就强制复位，否则 RUN 会永久点不动。 */
    private Runnable watchdog;
    private static final long WATCHDOG_MS = 8 * 60 * 1000L;

    public SearchPage(Context c) {
        super(c);
        setBackgroundColor(Ui.BG);
        setFillViewport(true);

        LinearLayout root = Widgets.vbox(c);
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, Ui.dp(c, 30), pad, Ui.dp(c, 32));
        addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // ── 标题区：小标签 + 衬线大标题 + 一句说明
        TextView kicker = Ui.text(c, "跨平台用户名检索", 12f, Ui.ACCENT, true);
        kicker.setLetterSpacing(0.08f);
        root.addView(kicker);

        TextView title = Ui.serifText(c, "Sherlock", 40f, Ui.TEXT, true);
        title.setPadding(0, Ui.dp(c, 6), 0, 0);
        root.addView(title);

        TextView sub = Ui.text(c, "输入一个用户名，查遍 " + Registry.all().size() + " 个平台",
                14f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 8), 0, 0);
        root.addView(sub);

        TextView ver = Ui.text(c, "v" + com.sherlock.android.QApp.VERSION
                + "  ·  直连 + 网页", 11.5f, Ui.TEXT_FAINT, false);
        ver.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 22));
        root.addView(ver);

        // ── 搜索卡片：输入框 + 实色搜索按钮
        LinearLayout searchCard = Widgets.vbox(c);
        searchCard.setBackground(Widgets.hudPanel(c));
        searchCard.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
        LinearLayout searchBar = Widgets.hbox(c);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);

        kw = Widgets.input(c, "输入用户名…");
        kw.setTextSize(17f);
        kw.setPadding(Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12));
        kw.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        kw.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int a, android.view.KeyEvent e) {
                start();
                return true;
            }
        });
        searchBar.addView(kw);

        goBtn = Widgets.primaryButton(c, "搜索");
        goBtn.setPadding(Ui.dp(c, 20), Ui.dp(c, 11), Ui.dp(c, 20), Ui.dp(c, 11));
        goBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { start(); }
        });
        searchBar.addView(goBtn);
        searchCard.addView(searchBar);
        root.addView(searchCard);

        // ── 搜索历史（点一下直接搜）
        historyRow = Widgets.hscroll(c);
        LinearLayout.LayoutParams hrlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrlp.topMargin = Ui.dp(c, 12);
        historyRow.setLayoutParams(hrlp);
        root.addView(historyRow);
        renderHistory(c);

        // ── 进度条：细线
        progress = new android.widget.ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 2));
        plp.topMargin = Ui.dp(c, 10);
        progress.setLayoutParams(plp);
        root.addView(progress);

        // ── 统计行：三列读数，上方细线
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 1)));
        ruleLp.topMargin = Ui.dp(c, 18);
        View rule = Ui.hline(c, Ui.BORDER);
        rule.setLayoutParams(ruleLp);
        root.addView(rule);

        LinearLayout stats = Widgets.hbox(c);
        stats.setGravity(Gravity.TOP);
        statHits = Widgets.statTile(c, "命中", "0", Ui.OK);
        statDone = Widgets.statTile(c, "已查", "0", Ui.TEXT);
        statFail = Widgets.statTile(c, "失败", "0", Ui.ERR);
        stats.addView(statHits);
        stats.addView(statDone);
        stats.addView(statFail);
        root.addView(stats);

        // ── 状态行
        summary = Ui.text(c, "待命 · 输入昵称开始扫描", 13f, Ui.TEXT_DIM, false);
        summary.setTextIsSelectable(true);
        summary.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 6));
        root.addView(summary);

        // ── 导出按钮（常显，没结果时点了给提示）
        exportBtn = Widgets.ghostButton(c, "导出结果（0）");
        exportBtn.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = Ui.dp(c, 4);
        elp.bottomMargin = Ui.dp(c, 10);
        exportBtn.setLayoutParams(elp);
        exportBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doExport(); }
        });
        root.addView(exportBtn);

        list = Widgets.vbox(c);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(c, 10);
        list.setLayoutParams(llp);
        root.addView(list);

        // 进程被杀后重建：如果上次标记为「在跑」但已经超时，说明那次没正常收尾
        // （WebApiActivity 被杀 / 系统回收），直接把状态拉回空闲，
        // 否则按钮会一直是「...」，点也点不动（用户截图里的 23/31 卡死）。
        try {
            android.content.SharedPreferences sp = c.getApplicationContext()
                    .getSharedPreferences("charlotte_run", Context.MODE_PRIVATE);
            boolean wasRunning = sp.getBoolean("running", false);
            long started = sp.getLong("started", 0L);
            if (wasRunning) {
                boolean stale = started == 0
                        || System.currentTimeMillis() - started > 90 * 1000L;
                if (stale) {
                    sp.edit().putBoolean("running", false).putLong("started", 0L).apply();
                } else {
                    // 上一次确实还在跑：先按空闲处理，用户点 RUN 会强制重来
                    sp.edit().putBoolean("running", false).putLong("started", 0L).apply();
                }
            }
        } catch (Throwable ignored) {}

        LIVE = this;
        // 进度页在另一个 Activity 里跑，用户点「回到主界面」后还能在这看到进度。
        try {
            Progress.setListener(new Progress.Listener() {
                public void onProgress() { post(new Runnable() {
                    public void run() { refreshStats(); }
                }); }
            });
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // 从设置页切回来时复用的是同一个 SearchPage 实例，构造不会重跑。
        // 这里把 LIVE 恢复，否则 WebApiActivity 抓完的结果刷新会因 LIVE==null 被丢掉。
        LIVE = this;
        try { refreshStats(); } catch (Throwable ignored) {}
    }

    /** 把共享进度同步到主界面的三格统计卡。 */
    private void refreshStats() {
        if (statHits == null) return;
        Widgets.setStatValue(statHits, String.valueOf(Progress.hits()), Ui.OK);
        Widgets.setStatValue(statDone, Progress.done() + "/" + Progress.total(), Ui.TEXT);
        Widgets.setStatValue(statFail, String.valueOf(Progress.failed()), Ui.ERR);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (LIVE == this) LIVE = null;
        releaseWake();
        super.onDetachedFromWindow();
    }

    /** 渲染搜索历史胶囊（点一下填进输入框并直接搜）。 */
    private void renderHistory(final Context c) {
        if (historyRow == null) return;
        historyRow.removeAllViews();
        final List<String> hs = Prefs.history(c);
        if (hs.isEmpty()) { historyRow.setVisibility(View.GONE); return; }
        historyRow.setVisibility(View.VISIBLE);
        LinearLayout chips = Widgets.hbox(c);
        chips.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        for (final String h : hs) {
            TextView chip = Widgets.miniButton(c, h, Ui.ACCENT_2);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    kw.setText(h);
                    start();
                }
            });
            chips.addView(chip);
        }
        TextView clr = Widgets.miniButton(c, "清空", Ui.TEXT_FAINT);
        clr.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.clearHistory(c);
                renderHistory(c);
            }
        });
        chips.addView(clr);
        historyRow.addView(chips);
    }

    /**
     * 从系统设置页授权回来后调用：有权限了就把暂存的那次搜索接着跑完。
     *
     * <p>MainActivity.onResume 每次回前台都会调，但只有 PENDING_KW 非空、
     * 且悬浮窗权限真的拿到了才动手，避免重复搜索。
     */
    public void resumePendingIfAuthorized() {
        final String q = PENDING_KW;
        if (q == null) return;
        if (!com.sherlock.android.HeadlessWeb.canOverlay(getContext())) return;
        PENDING_KW = null;
        try { kw.setText(q); } catch (Throwable ignored) {}
        start();
    }

    private void start() {
        // 悬浮窗权限是搜索的前置条件：没授权就弹提示 + 跳系统设置，
        // 授权回来（MainActivity.onResume）自动继续这次搜索。
        final Context ctx = getContext();
        if (!com.sherlock.android.HeadlessWeb.canOverlay(ctx)) {
            final String pending = kw.getText().toString().trim();
            if (pending.length() > 0) PENDING_KW = pending;
            android.widget.Toast.makeText(ctx,
                    "搜索需要「显示在其他应用上层」权限，正在打开设置",
                    android.widget.Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + ctx.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Throwable t) {
                try {
                    ctx.startActivity(new Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable ignored) {}
            }
            return;
        }
        PENDING_KW = null;
        // 上一轮如果因为 Activity 被杀 / 进程重启 / 异常没走到 finishAll，
        // running 会永远是 true，于是点 RUN 一点反应都没有（用户报的「不能再搜」）。
        // 这里做双层兜底：看门狗超时 + 手动强制复位（点第二次必然能跑）。
        if (running) {
            // 点第二下强制重启：停掉旧的一轮，然后继续往下开新一轮
            forceReset();
        }
        final String q = kw.getText().toString().trim();
        if (q.length() == 0) {
            kw.setError("先输入一个用户名");
            kw.requestFocus();
            return;
        }
        // 清 Cookie 不在这里做 —— 抖音/快手在 WebApiActivity 换页前按域清（见 CookieClear），
        // 这样不会顺手把 TapTap 等其它平台的会话一起抹掉（那会让 taptap 首屏进错误页）。

        Prefs.pushHistory(getContext(), q);
        renderHistory(getContext());
        List<Platform> ts = Registry.all();
        currentKw = q;
        running = true;
        foundCount = 0;
        doneCount = 0;
        totalCount = ts.size();
        list.removeAllViews();
        rows.clear();
        webQueue.clear();
        collected.clear();
        errors.clear();
        // 每次搜索自动清掉上一轮缓存（原设置页的「清理缓存」已移除）。
        clearLastCache();

        // 收键盘：不然结果列表被遮掉一半
        try {
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)
                getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(getWindowToken(), 0);
            kw.clearFocus();
        } catch (Throwable ignored) {}

        runStartedAt = System.currentTimeMillis();
        markRunning(true);
        runSeq++;
        final int seq = runSeq;
        CURRENT_RUN = seq;
        acquireWake();
        SearchService.start(getContext(), q);
        // 看门狗：无论中间发生什么（Activity 被杀、平台超时、回调丢失），
        // 到点一定把 running 复位，保证还能再搜。
        try {
            if (watchdog != null) removeCallbacks(watchdog);
            watchdog = new Runnable() {
                public void run() {
                    if (running && runSeq == seq) {
                        summary.setText("超时 · 有节点卡住，已强制收尾，可重新搜索");
                        summary.setTextColor(Ui.WARN);
                        finishAll();
                    }
                }
            };
            postDelayed(watchdog, WATCHDOG_MS);
        } catch (Throwable ignored) {}
        summary.setText("扫描中 · @" + q + " · " + totalCount + " 个节点");
        summary.setTextColor(Ui.ACCENT_2);
        goBtn.setText("···");

        // ── 全部平台都进「进度页」跑：用户点搜索就跳到那个界面，
        //    里面按顺序跑 直连 + 网页，进度是完整的 N/31。
        //    这样进度数字和实际平台数永远对得上，也不会出现
        //    「主界面显示 22/31、其实网页队列还没开始」的错位。
        StringBuilder ids = new StringBuilder();
        for (Platform p : ts) {
            if (ids.length() > 0) ids.append(',');
            ids.append(p.id);
        }
        try {
            Intent it = new Intent(getContext(), WebApiActivity.class);
            it.putExtra(WebApiActivity.EXTRA_IDS, ids.toString());
            it.putExtra(WebApiActivity.EXTRA_KW, q);
            it.putExtra(WebApiActivity.EXTRA_RUN, seq);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(it);
        } catch (Throwable t) {
            // 起不来就退回本地直连（至少别什么都不做）
            errors.add("进度页启动失败: " + t);
            List<Platform> direct = SearchEngine.directOnly(ts);
            SearchEngine.searchDirect(direct, q, new SearchEngine.Listener() {
                public void onStart(Platform p) { }
                public void onHits(Platform p, List<Hit> hits, String raw, long ms, String error) {
                    if (runSeq != seq) return;
                    fill(p, hits, raw, error, ms);
                }
                public void onAllDone(int total, int ok) {
                    if (runSeq != seq) return;
                    finishAll();
                }
            });
        }
    }

    /**
     * 切后台时调一次：把还没送达的结果补取一遍。
     *
     * <p>注意<b>不能</b>在这里 releaseWake() —— 搜索还在跑，锁一放 CPU 就睡了，
     * 后台那半截网页队列会卡死。释放只发生在 finishAll / 真正 detach。
     */
    public void keepAlive() {
        try { flushWebResult(); } catch (Throwable ignored) {}
    }

    /** 上一轮是不是卡死了（超时没结束）。 */
    private boolean staleRunning() {
        return runStartedAt > 0 && System.currentTimeMillis() - runStartedAt > WATCHDOG_MS;
    }

    /** 把状态强行拉回空闲：停服务、放锁、复位按钮。 */
    private void forceReset() {
        running = false;
        markRunning(false);
        try { com.sherlock.android.WebApiActivity.cancelCurrent(); } catch (Throwable ignored) {}
        try { Progress.cancel(); } catch (Throwable ignored) {}
        runSeq++;
        CURRENT_RUN = runSeq;
        try { releaseWake(); } catch (Throwable ignored) {}
        try { SearchService.stop(getContext()); } catch (Throwable ignored) {}
        try { goBtn.setText("搜索"); } catch (Throwable ignored) {}
        try {
            if (watchdog != null) removeCallbacks(watchdog);
        } catch (Throwable ignored) {}
        watchdog = null;
        runStartedAt = 0;
    }

    /**
     * 每次搜索前清掉上一轮的缓存：内存里的抓取结果/错误/待抓队列，
     * 以及 WebView 的磁盘缓存（原设置页手动「清理缓存」按钮已移除，改为自动）。
     */
    private void clearLastCache() {
        try { com.sherlock.android.WebExtract.clearAll(); } catch (Throwable ignored) {}
        try {
            Context ctx = getContext();
            if (ctx != null) {
                android.webkit.WebView wv = new android.webkit.WebView(ctx);
                wv.clearCache(true);
                wv.clearHistory();
                wv.destroy();
            }
        } catch (Throwable ignored) {}
    }

    private Context c() { return getContext(); }

    /** 顶部数据条的一格：中文标签 + 大号仪表读数。 */
    private static LinearLayout metaCell(Context c, String label, String value, int color) {
        LinearLayout cell = Widgets.vbox(c);
        cell.addView(Ui.text(c, label, 11.5f, Ui.TEXT_DIM, false));
        TextView v = Ui.bigNum(c, value, 22f, color);
        v.setPadding(0, Ui.dp(c, 4), 0, 0);
        cell.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cell.setLayoutParams(lp);
        return cell;
    }

    /**
     * 起网页队列。
     *
     * <p><b>v2.0 关键改动</b>：把整队 id 一次交给 WebApiActivity，由它内部逐个换 URL 跑完。
     * 旧写法是「一个平台 startActivity 一次」，用户按 Home 后 Android 10+ 会拒掉
     * 后台 startActivity，队列就断在第二个平台 —— 这才是「放后台就不搜索」的根因。
     */
    private void runNextWeb() {
        if (webQueue.isEmpty()) { finishAll(); return; }
        StringBuilder sb = new StringBuilder();
        for (Platform p : webQueue) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p.id);
        }
        webQueue.clear();
        try {
            Intent it = new Intent(getContext(), WebApiActivity.class);
            it.putExtra(WebApiActivity.EXTRA_IDS, sb.toString());
            it.putExtra(WebApiActivity.EXTRA_KW, currentKw);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(it);
        } catch (Throwable t) {
            errors.add("网页队列启动失败: " + t);
            finishAll();
        }
    }

    /** WebApiActivity 整队跑完（或中途挂了 / 用户取消）。 */
    void webQueueDone() {
        flushAllWeb();
        if (!running) return;
        if (Progress.isCancelled()) {
            endRun("已取消 · 已抓到 " + foundCount + " 处命中 / 已查 "
                    + doneCount + "/" + totalCount + " 节点", Ui.WARN, true);
        } else {
            finishAll();
        }
    }

    /** 后台也继续跑：拿一个 CPU 锁，页面/线程不被系统挂起。 */
    private void acquireWake() {
        try {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            releaseWake();
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "charlotte:search");
            wake.setReferenceCounted(false);
            wake.acquire(10 * 60 * 1000L);
        } catch (Throwable ignored) {}
    }

    private void releaseWake() {
        try {
            if (wake != null && wake.isHeld()) wake.release();
        } catch (Throwable ignored) {}
        wake = null;
    }

    private void finishAll() {
        if (foundCount > 0) {
            endRun("完成 · " + foundCount + " 处命中 / 已查 " + doneCount + "/" + totalCount + " 节点",
                    Ui.OK, false);
        } else {
            endRun("完成 · 0 处命中 / 已查 " + doneCount + "/" + totalCount + " 节点", Ui.WARN, false);
        }
    }

    /** 全网扫描：sherlock / maigret 两张站点表各扫各的，开关互相独立。 */
    private void scanWeb() {
        final String q = currentKw;
        if (q == null || q.length() == 0) return;
        final android.content.Context ctx = getContext();
        boolean doSherlock = Prefs.scanSherlock(ctx);
        boolean doMaigret = Prefs.scanMaigret(ctx);
        // 两张表都关掉就整段跳过（主页探测的开关在 Registry 里生效）
        if (!doSherlock && !doMaigret) return;
        if (doSherlock) {
            try { MaigretEngine.load(ctx, MaigretEngine.SHERLOCK); } catch (Throwable ignored) {}
        }
        if (doMaigret) {
            try { MaigretEngine.load(ctx, MaigretEngine.MAIGRET); } catch (Throwable ignored) {}
        }
        final int nSherlock = doSherlock ? MaigretEngine.size(MaigretEngine.SHERLOCK) : 0;
        final int nMaigret = doMaigret ? MaigretEngine.size(MaigretEngine.MAIGRET) : 0;
        final int totalAll = nSherlock + nMaigret;
        final TextView prog = Ui.text(c(), "全球扫描 · " + totalAll
                + " 个站点排队中", 12.5f, Ui.TEXT_DIM, false);
        prog.setPadding(0, Ui.dp(c(), 12), 0, 0);
        list.addView(prog);
        // 两张表各自一个 listener，各自带 done/found 的累加基准，进度才不会互相覆盖。
        final int[] doneSum = { 0 };
        final int[] foundSum = { 0 };
        final int[] tablesLeft = { (nSherlock > 0 ? 1 : 0) + (nMaigret > 0 ? 1 : 0) };

        MaigretEngine.Listener lSherlock = webListener(prog, 0, doneSum, foundSum, tablesLeft);
        MaigretEngine.Listener lMaigret = webListener(prog, nSherlock, doneSum, foundSum, tablesLeft);
        if (nSherlock > 0) {
            MaigretEngine.scan(q, Prefs.scanThreads(ctx), 150000L, MaigretEngine.SHERLOCK, lSherlock);
        }
        if (nMaigret > 0) {
            MaigretEngine.scan(q, Prefs.scanThreads(ctx), 150000L, MaigretEngine.MAIGRET, lMaigret);
        }
    }

    /** 给一张站点表造一个 listener：baseDone 是它前面已排队的站点数。 */
    private MaigretEngine.Listener webListener(final TextView prog, final int baseDone,
                                                final int[] doneSum, final int[] foundSum,
                                                final int[] tablesLeft) {
        return new MaigretEngine.Listener() {
            public void onProgress(final int done, final int total, final int found) {
                int shownDone = doneSum[0] + done;
                int shownFound = foundSum[0] + found;
                prog.setText("全球扫描 · " + shownDone + "/" + (baseDone + total)
                        + " · " + shownFound + " 处命中");
                prog.setTextColor(shownFound > 0 ? Ui.OK : Ui.TEXT_DIM);
            }
            public void onHit(MaigretEngine.Site site, final String url) {
                LinearLayout card = HitCard.found(getContext(), site.name, hitOf(site.name, url),
                        openRunnable(url));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Ui.dp(getContext(), 6);
                card.setLayoutParams(lp);
                list.addView(card);
                foundCount++;
            }
            public void onDone(int total, int found, int checked) {
                doneSum[0] += checked;
                foundSum[0] += found;
                int left = --tablesLeft[0];
                if (left <= 0) {
                    prog.setText("全球扫描完成 · " + foundSum[0] + " 处命中 / 已查 " + doneSum[0] + " 站点");
                    prog.setTextColor(foundSum[0] > 0 ? Ui.OK : Ui.WARN);
                }
            }
        };
    }

    /** 跑完才显示导出按钮；没结果就藏起来。 */
    private void refreshExport() {
        try {
            if (exportBtn == null) return;
            exportBtn.setVisibility(View.VISIBLE);
            exportBtn.setText("导出结果（" + collected.size() + "）");
        } catch (Throwable ignored) {}
    }

    /** 导出：先选格式，只写那一种，然后弹分享面板。 */
    private void doExport() {
        if (collected.isEmpty()) {
            android.widget.Toast.makeText(getContext(), "还没有抓到结果",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] fmts = { Export.FMT_HTML, Export.FMT_TXT, Export.FMT_JSON };
        final String[] labels = { "HTML 报告（图文，推荐）", "TXT 文本", "JSON 数据" };
        new android.app.AlertDialog.Builder(getContext())
                .setTitle("选择导出格式")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        exportAs(fmts[which]);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 按选中的格式写文件并分享。 */
    private void exportAs(final String fmt) {
        try {
            final File f = Export.writeOne(getContext(), currentKw, collected, errors, fmt);
            if (f == null) return;
            android.widget.Toast.makeText(getContext(),
                    "已保存 " + fmt + " 到 " + f.getParentFile().getAbsolutePath(),
                    android.widget.Toast.LENGTH_LONG).show();
            try {
                Intent si = Export.shareIntent(f, Export.mimeOf(fmt));
                si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(Intent.createChooser(si, "导出结果")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            android.widget.Toast.makeText(getContext(), "导出失败: " + t,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private static Hit hitOf(String name, String url) {
        Hit h = new Hit();
        h.name = name;
        h.url = url;
        return h;
    }

    /**
     * 一个平台的结果。命中 -> 画 [+] 行。
     * 未找到 -> 什么都不画（用户要"未找到就不显示"）。
     */
    private void fill(Platform p, List<Hit> hits, String raw, String error, long ms) {
        doneCount++;
        Context c = getContext();

        if (error != null) {
            errors.add(p.label + ": " + errShort(error));
            LinearLayout card = HitCard.notFound(c, p.label, errShort(error));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(c, 4);
            card.setLayoutParams(lp);
            list.addView(card);
            rows.put(p.id, card);
            bump(null);
            return;
        }

        int hitN = hits == null ? 0 : hits.size();
        if (hitN > 0) {
            for (int i = 0; i < hitN && i < 20; i++) {
                final Hit h = hits.get(i);
                collected.add(new Export.Row(p.label, h));
                LinearLayout card = HitCard.found(c, p.label, h, openRunnable(h.url));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Ui.dp(c, 6);
                card.setLayoutParams(lp);
                list.addView(card);
                if (i == 0) { rows.put(p.id, card); foundCount++; }
            }
            if (hitN > 20) {
                TextView more = Ui.mono(c, "    ... 还有 " + (hitN - 20) + " 条", 11f, Ui.TEXT_FAINT);
                more.setPadding(0, 0, 0, Ui.dp(c, 6));
                list.addView(more);
            }
            refreshExport();
            bump(p.label + " +" + hitN);
            return;
        }

        if (raw != null && raw.trim().length() > 0 && !looksNotFound(raw)) {
            // 直连平台的文本先尝试解析成结构化条目 —— 能解析就用同一套卡片渲染，
            // 解析不出来才退回纯文本块（避免格式一变就什么都不显示）。
            List<Hit> textHits = com.sherlock.android.TextHits.parse(raw, p.label);
            if (!textHits.isEmpty()) {
                int shown = 0;
                for (int i = 0; i < textHits.size() && i < 20; i++) {
                    Hit h = textHits.get(i);
                    collected.add(new Export.Row(p.label, h));
                    LinearLayout card = HitCard.found(c, p.label, h, openRunnable(h.url));
                    list.addView(card);
                    if (shown == 0) { rows.put(p.id, card); }
                    shown++;
                }
                foundCount++;
                refreshExport();
                bump(p.label + " +" + shown);
                return;
            }
            LinearLayout card = HitCard.rawText(c, p.label, raw.trim(), ms);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(c, 6);
            card.setLayoutParams(lp);
            list.addView(card);
            rows.put(p.id, card);
            foundCount++;
            refreshExport();
            bump(p.label + " ok");
            return;
        }

        // 未找到：不画
        bump(null);
    }

    private void bump(String note) {
        if (!running) return;
        String base = "扫描中 · @" + currentKw + " · " + doneCount + "/" + totalCount
                + " · " + foundCount + " 处命中";
        summary.setText(note == null ? base : base + " · " + note);
        summary.setTextColor(foundCount > 0 ? Ui.OK : Ui.TEXT_DIM);
    }

    private static String errShort(String e) {
        if (e == null) return "error";
        String s = e.length() > 90 ? e.substring(0, 90) + "..." : e;
        return s.replace('\n', ' ');
    }

    private static boolean looksNotFound(String raw) {
        return raw.startsWith("⚠") || raw.contains("未找到") || raw.contains("Not Found")
                || raw.startsWith("搜索异常") || raw.contains("返回错误");
    }

    /** 网页平台抓完回填（由 MainActivity.onResume 调）。 */
    public void flushWebResult() {
        flushAllWeb();
    }

    /** 把队列里已经到达的结果全部回填到界面（旧版单槽会丢）。 */
    private void flushAllWeb() {
        for (int guard = 0; guard < 256; guard++) {
            String pid = WebExtract.takePending();
            if (pid == null) break;
            String json = WebExtract.take(pid);
            Platform p = Registry.get(pid);
            if (p != null) {
                List<Hit> hits = WebExtract.parse(pid, json);
                String err = WebExtract.takeError(pid);
                String raw = WebExtract.rawOf(json);
                if (hits.isEmpty() && err != null) {
                    fill(p, null, null, err, 0);
                } else if (hits.isEmpty() && raw != null && raw.trim().length() > 0) {
                    // 直连平台兜底的纯文本结果：交给 fill 解析 / 原样展示
                    fill(p, null, raw, null, 0);
                } else if (hits.isEmpty()) {
                    String diag = WebExtract.diagnostic(json);
                    fill(p, null, null, diag.length() > 0 ? "empty · " + diag : null, 0);
                } else {
                    fill(p, hits, null, null, 0);
                }
            }
        }
        refreshExport();
        // 队列推进在 WebApiActivity 内部完成，这里不再 startActivity
        // （后台 startActivity 会被 Android 10+ 拒掉，那正是"放后台就停"的根因）
    }

    private Runnable openRunnable(final String url) {
        if (url == null || url.length() == 0) return null;
        return new Runnable() {
            public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                } catch (Throwable ignored) {}
            }
        };
    }

    public void showCrash(final String stack) {
        Context c = getContext();
        LinearLayout box = Widgets.card(c, 12);
        box.setBackground(Ui.roundStroked(Ui.SURFACE, Ui.ERR, 10, c));
        box.addView(Ui.text(c, "上次启动崩溃了", 14f, Ui.ERR, true));

        TextView body = Ui.mono(c, stack.length() > 900 ? stack.substring(0, 900) + "..." : stack,
                9.5f, Ui.TEXT_DIM);
        body.setPadding(0, Ui.dp(c, 8), 0, 0);
        body.setTextIsSelectable(true);
        box.addView(body);

        TextView copy = Widgets.ghostButton(c, "复制堆栈");
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", stack));
                    android.widget.Toast.makeText(getContext(), "已复制",
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {}
            }
        });
        Widgets.marginTop(c, copy, 10);
        box.addView(copy);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 10);
        box.setLayoutParams(lp);
        list.addView(box, 0);
    }

    public void showInitError(String msg) {
        Context c = getContext();
        LinearLayout box = Widgets.card(c, 12);
        box.setBackground(Ui.roundStroked(Ui.SURFACE, Ui.WARN, 10, c));
        box.addView(Ui.text(c, "启动警告", 13.5f, Ui.WARN, true));
        TextView body = Ui.mono(c, msg, 10f, Ui.TEXT_DIM);
        body.setPadding(0, Ui.dp(c, 6), 0, 0);
        body.setTextIsSelectable(true);
        box.addView(body);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 10);
        box.setLayoutParams(lp);
        list.addView(box, 0);
    }
}
