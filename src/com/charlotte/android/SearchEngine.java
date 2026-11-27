package com.charlotte.android;

import android.os.Handler;
import android.os.Looper;

import com.charlotte.android.net.Http;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 并发调度：直连平台并行打，网页平台走 WebView 串行。
 *
 * <p>直连平台（B站/网易云/QQ音乐/酷狗/咪咕/贴吧/米游社/掘金/斗鱼/AcFun/GitHub/Gitee）
 * 返回 JSON，6 个线程并发。
 * 网页平台（抖音/快手/小红书/小黑盒）需要开 Activity 跑 WebView，一次一个，
 * 由 UI 层触发，不走这个池。
 */
public final class SearchEngine {

    public interface Listener {
        void onStart(Platform p);
        void onHits(Platform p, List<Hit> hits, String raw, long ms, String error);
        void onAllDone(int total, int ok);
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(6);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private SearchEngine() {}

    /** 搜一批直连平台。 */
    public static void searchDirect(final List<Platform> targets, final String keyword, final Listener l) {
        final int[] done = new int[] { 0, 0 };
        final int total = targets.size();
        if (total == 0) {
            UI.post(new Runnable() {
                public void run() { l.onAllDone(0, 0); }
            });
            return;
        }
        for (final Platform p : targets) {
            UI.post(new Runnable() { public void run() { l.onStart(p); } });
            POOL.execute(new Runnable() {
                public void run() {
                    long t0 = System.currentTimeMillis();
                    List<Hit> hits = new ArrayList<Hit>();
                    String raw = null;
                    String err = null;
                    boolean ok = false;
                    try {
                        raw = p.search(keyword);
                        // 平台若自己产出了 Hit（未来的直连 JSON 平台），可以用；否则 raw 当文本展示
                        ok = raw != null && !raw.startsWith("⚠") && !raw.contains("未找到")
                                && !raw.startsWith("搜索异常");
                    } catch (Throwable t) {
                        err = t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : " · " + t.getMessage());
                    }
                    // 平台自己返回「HTTP 0」时，把底层原因找出来（连不上 / 超时 / TLS）
                    if (raw != null && raw.indexOf("HTTP 0") >= 0 && err == null) {
                        try {
                            Http.Resp probe = Http.get("https://www.baidu.com/");
                            err = raw + "（网络探测 code=" + probe.code + "）";
                        } catch (Throwable ignored) {
                            err = raw + "（网络探测也失败：连不上）";
                        }
                    }
                    final long ms = System.currentTimeMillis() - t0;
                    final List<Hit> fh = hits;
                    final String fr = raw;
                    final String fe = err;
                    final boolean fok = ok;
                    synchronized (done) {
                        done[0]++;
                        if (fok) done[1]++;
                    }
                    UI.post(new Runnable() {
                        public void run() { l.onHits(p, fh, fr, ms, fe); }
                    });
                    boolean finish;
                    synchronized (done) { finish = done[0] >= total; }
                    if (finish) {
                        final int okc;
                        synchronized (done) { okc = done[1]; }
                        UI.post(new Runnable() {
                            public void run() { l.onAllDone(total, okc); }
                        });
                    }
                }
            });
        }
    }

    /** 只取直连平台。 */
    public static List<Platform> directOnly(List<Platform> in) {
        List<Platform> out = new ArrayList<Platform>();
        for (Platform p : in) if (!WebExtract.has(p.id)) out.add(p);
        return out;
    }

    /** 只取网页平台。 */
    public static List<Platform> webOnly(List<Platform> in) {
        List<Platform> out = new ArrayList<Platform>();
        for (Platform p : in) if (WebExtract.has(p.id)) out.add(p);
        return out;
    }
}
