package com.charlotte.android.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.charlotte.android.Export;
import com.charlotte.android.Hit;
import com.charlotte.android.MaigretEngine;
import com.charlotte.android.Platform;
import com.charlotte.android.Prefs;
import com.charlotte.android.Registry;
import com.charlotte.android.SearchService;
import com.charlotte.android.SearchEngine;
import com.charlotte.android.WebApiActivity;
import com.charlotte.android.WebExtract;

import android.os.PowerManager;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页：一个昵称，扫全部平台。版式照抄 sherlock 的 CLI 输出。
 *
 * <pre>
 * [*] checking username lost7 on 27 sites
 * [+] Bilibili: lost7
 *     https://space.bilibili.com/123
 * [*] search completed · 3 results on 27 sites
 * </pre>
 *
 * 未找到的平台不占一行 —— 只有命中才画。全部未找到时给一行总结。
 */
public class SearchPage extends ScrollView {

    /** 当前活着的首页实例。WebApiActivity 抓完直接推结果，不必等 onResume。 */
    private static volatile SearchPage LIVE;

    public static void notifyPending() {
        final SearchPage p = LIVE;
        if (p == null) return;
        p.post(new Runnable() { public void run() { p.flushWebResult(); } });
    }

    /** WebApiActivity 把整队跑完了（或 Activity 被销毁时的兜底调用）。 */
    public static void notifyDone() {
        final SearchPage p = LIVE;
        if (p == null) return;
        p.post(new Runnable() { public void run() { p.webQueueDone(); } });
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
        int pad = Ui.dp(c, 16);
        root.setPadding(pad, Ui.dp(c, 24), pad, Ui.dp(c, 28));
        addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // ── 顶部标题区（Material 3 的 large top app bar 风格）
        LinearLayout headRow = Widgets.hbox(c);
        headRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = Widgets.vbox(c);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = Ui.text(c, "charlotte-android", 22f, Ui.TEXT, true);
        title.setLetterSpacing(-0.02f);
        titleCol.addView(title);
        TextView sub = Ui.text(c, Registry.all().size() + " 个平台 · v"
                + com.charlotte.android.QApp.VERSION, 12f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 2), 0, 0);
        titleCol.addView(sub);
        headRow.addView(titleCol);

        // 右上角：清空按钮（Material 3 的 trailing icon action）
        TextView clearBtn = Ui.text(c, "清空", 12.5f, Ui.TEXT_DIM, false);
        clearBtn.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
        clearBtn.setBackground(Ui.glassPress(c, 10));
        clearBtn.setClickable(true);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                kw.setText("");
                list.removeAllViews();
                rows.clear();
                collected.clear();
                errors.clear();
                foundCount = 0;
                doneCount = 0;
                summary.setText("输入昵称开始搜索");
                summary.setTextColor(Ui.TEXT_DIM);
                exportBtn.setVisibility(View.GONE);
            }
        });
        headRow.addView(clearBtn);
        root.addView(headRow);

        root.addView(Ui.spacer(c, 16));

        // ── 搜索栏（Material 3 search bar：圆角胶囊 + 内嵌按钮）
        LinearLayout searchBar = Widgets.hbox(c);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setPadding(Ui.dp(c, 14), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
        searchBar.setBackground(Ui.roundStroked(Ui.SURFACE_2, Ui.BORDER, 28, c));

        TextView icon = Ui.text(c, "⌕", 20f, Ui.TEXT_FAINT, false);
        icon.setPadding(0, 0, Ui.dp(c, 8), 0);
        searchBar.addView(icon);

        kw = Widgets.input(c, "搜一个昵称…");
        kw.setBackground(null);
        kw.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f));
        kw.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        kw.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int a, android.view.KeyEvent e) {
                start();
                return true;
            }
        });
        searchBar.addView(kw);

        goBtn = Widgets.primaryButton(c, "搜索");
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                Ui.dp(c, 68), Ui.dp(c, 40));
        glp.rightMargin = Ui.dp(c, 2);
        goBtn.setLayoutParams(glp);
        goBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { start(); }
        });
        searchBar.addView(goBtn);
        root.addView(searchBar);

        root.addView(Ui.spacer(c, 10));

        // ── 进度条（跑的时候才显示，Material 3 linear progress）
        progress = new android.widget.ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 3));
        plp.topMargin = Ui.dp(c, 2);
        progress.setLayoutParams(plp);
        root.addView(progress);

        summary = Ui.text(c, "输入昵称开始搜索", 12.5f, Ui.TEXT_DIM, false);
        summary.setTextIsSelectable(true);
        summary.setPadding(0, Ui.dp(c, 8), 0, 0);
        root.addView(summary);

        // ── 导出按钮（跑完才亮）
        exportBtn = Widgets.ghostButton(c, "导出结果");
        exportBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = Ui.dp(c, 8);
        exportBtn.setLayoutParams(elp);
        exportBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doExport(); }
        });
        root.addView(exportBtn);

        list = Widgets.vbox(c);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(c, 8);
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
    }

    @Override
    protected void onDetachedFromWindow() {
        if (LIVE == this) LIVE = null;
        releaseWake();
        super.onDetachedFromWindow();
    }

    private void start() {
        // 上一轮如果因为 Activity 被杀 / 进程重启 / 异常没走到 finishAll，
        // running 会永远是 true，于是点 RUN 一点反应都没有（用户报的「不能再搜」）。
        // 这里做双层兜底：看门狗超时 + 手动强制复位（点第二次必然能跑）。
        if (running) {
            if (!staleRunning()) {
                // 真的还在跑：给个明确反馈，别让用户以为按钮坏了
                summary.setText("[*] 还在跑上一轮，再点一次可强制重来");
                summary.setTextColor(Ui.WARN);
                return;
            }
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
        acquireWake();
        SearchService.start(getContext(), q);
        // 看门狗：无论中间发生什么（Activity 被杀、平台超时、回调丢失），
        // 到点一定把 running 复位，保证还能再搜。
        try {
            if (watchdog != null) removeCallbacks(watchdog);
            watchdog = new Runnable() {
                public void run() {
                    if (running && runSeq == seq) {
                        summary.setText("[*] 超时收尾（可能有个平台卡住了），可以重新搜索");
                        summary.setTextColor(Ui.WARN);
                        finishAll();
                    }
                }
            };
            postDelayed(watchdog, WATCHDOG_MS);
        } catch (Throwable ignored) {}
        summary.setText("[*] checking username " + q + " on " + totalCount + " sites");
        summary.setTextColor(Ui.TEXT_DIM);
        goBtn.setText("...");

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
        runSeq++;
        try { releaseWake(); } catch (Throwable ignored) {}
        try { SearchService.stop(getContext()); } catch (Throwable ignored) {}
        try { goBtn.setText("RUN"); } catch (Throwable ignored) {}
        try {
            if (watchdog != null) removeCallbacks(watchdog);
        } catch (Throwable ignored) {}
        watchdog = null;
        runStartedAt = 0;
    }

    private Context c() { return getContext(); }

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

    /** WebApiActivity 整队跑完（或中途挂了）。 */
    void webQueueDone() {
        if (running) finishAll();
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
        running = false;
        runStartedAt = 0;
        markRunning(false);
        try {
            if (watchdog != null) removeCallbacks(watchdog);
        } catch (Throwable ignored) {}
        watchdog = null;
        releaseWake();
        try { SearchService.stop(getContext()); } catch (Throwable ignored) {}
        goBtn.setText("RUN");
        refreshExport();
        if (foundCount > 0) {
            summary.setText("[*] search completed · " + foundCount + " results on "
                    + doneCount + "/" + totalCount + " sites");
            summary.setTextColor(Ui.OK);
        } else {
            summary.setText("[*] search completed · 0 results on " + doneCount + "/" + totalCount
                    + " sites");
            summary.setTextColor(Ui.WARN);
        }
        if (Prefs.scanWeb(getContext())) scanWeb();
    }

    private void scanWeb() {
        final String q = currentKw;
        if (q == null || q.length() == 0) return;
        try {
            MaigretEngine.load(getContext());
        } catch (Throwable t) {
            return;
        }
        final TextView prog = Ui.mono(c(), "[*] scanning " + MaigretEngine.size()
                + " global sites...", 11.5f, Ui.TEXT_DIM);
        prog.setPadding(0, Ui.dp(c(), 10), 0, 0);
        list.addView(prog);

        MaigretEngine.scan(q, Prefs.scanThreads(getContext()), 150000L, new MaigretEngine.Listener() {
            public void onProgress(final int done, final int total, final int found) {
                prog.setText("[*] scanning " + done + "/" + total + " · " + found + " hits");
                prog.setTextColor(found > 0 ? Ui.OK : Ui.TEXT_DIM);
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
                prog.setText("[*] global scan done · " + found + " hits / " + checked + " checked");
                prog.setTextColor(found > 0 ? Ui.OK : Ui.WARN);
            }
        });
    }

    /** 跑完才显示导出按钮；没结果就藏起来。 */
    private void refreshExport() {
        try {
            if (exportBtn == null) return;
            exportBtn.setVisibility(collected.isEmpty() ? View.GONE : View.VISIBLE);
            if (!collected.isEmpty()) exportBtn.setText("导出结果（" + collected.size() + "）");
        } catch (Throwable ignored) {}
    }

    /** 一键导出：同时写 txt + json，然后弹分享面板。 */
    private void doExport() {
        if (collected.isEmpty()) return;
        try {
            final List<File> files = Export.write(getContext(), currentKw, collected, errors);
            if (files.isEmpty()) return;
            final File txt = files.get(0);
            android.widget.Toast.makeText(getContext(),
                    "已保存到 " + txt.getParentFile().getAbsolutePath(),
                    android.widget.Toast.LENGTH_LONG).show();
            // 分享 txt（用户在手机上最常用的一步）
            try {
                Intent si = Export.shareIntent(txt, "text/plain");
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
                TextView more = Ui.mono(c, "    ... " + (hitN - 20) + " more", 11f, Ui.TEXT_FAINT);
                more.setPadding(0, 0, 0, Ui.dp(c, 6));
                list.addView(more);
            }
            bump(p.label + " +" + hitN);
            return;
        }

        if (raw != null && raw.trim().length() > 0 && !looksNotFound(raw)) {
            // 直连平台的文本先尝试解析成结构化条目 —— 能解析就用同一套卡片渲染，
            // 解析不出来才退回纯文本块（避免格式一变就什么都不显示）。
            List<Hit> textHits = com.charlotte.android.TextHits.parse(raw, p.label);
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
            bump(p.label + " ok");
            return;
        }

        // 未找到：不画
        bump(null);
    }

    private void bump(String note) {
        if (!running) return;
        String base = "[*] checking " + currentKw + " · " + doneCount + "/" + totalCount
                + " · " + foundCount + " hits";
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
        String pid = WebExtract.takePending();
        if (pid != null) {
            String json = WebExtract.take(pid);
            Platform p = Registry.get(pid);
            if (p != null) {
                List<Hit> hits = WebExtract.parse(pid, json);
                String err = WebExtract.takeError(pid);
                if (hits.isEmpty() && err != null) {
                    fill(p, null, null, err, 0);
                } else if (hits.isEmpty()) {
                    String diag = WebExtract.diagnostic(json);
                    fill(p, null, null, diag.length() > 0 ? "empty · " + diag : null, 0);
                } else {
                    fill(p, hits, null, null, 0);
                }
            }
        }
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
