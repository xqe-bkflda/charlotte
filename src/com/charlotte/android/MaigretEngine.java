package com.charlotte.android;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * maigret 式全网扫描。
 *
 * <p>数据来自 maigret 的 <code>resources/data.json</code>（11676 站点），
 * 筛出可自动验证的 3348 条打进 <code>assets/sites.json.gz</code>（96KB）。
 * 每条规则 <code>{n,u,um,p,a,t,g}</code>：名字 / URL 模板 / 主站 / 命中串 / 缺席串 / 只看状态码 / 标签。
 *
 * <p>判定逻辑与 maigret 一致：
 * <ul>
 *   <li>命中 <code>a</code>（absenceStrs）→ 不存在</li>
 *   <li>只看状态码（<code>t=1</code>）→ 404/410 不存在，2xx 存在</li>
 *   <li>命中 <code>p</code>（presenseStrs）→ 存在</li>
 *   <li>两串都没命中 → 不报告（避免假阳性）</li>
 * </ul>
 *
 * <p>只回调命中的，未命中只在收尾统计 —— 3348 个站点不会刷满屏幕。
 */
public final class MaigretEngine {

    public interface Listener {
        void onProgress(int done, int total, int found);
        void onHit(Site site, String url);
        void onDone(int total, int found, int checked);
    }

    public static final class Site {
        public final String name;
        public final String urlMain;
        public final String[] present;
        public final String[] absent;
        public final boolean statusOnly;
        public Site(String n, String um, String[] p, String[] a, boolean t) {
            name = n; urlMain = um; present = p; absent = a; statusOnly = t;
        }
    }

    private static List<Site> cache;
    private static String[] cacheTpl;

    private static final Handler UI = new Handler(Looper.getMainLooper());

    private MaigretEngine() {}

    /** 从 assets 读站点表（首次调用解压，之后走内存）。 */
    public static synchronized void load(Context ctx) throws Exception {
        if (cache != null) return;
        // aapt 会把 assets 里的 *.gz 自动解压并改名（sites.json.gz → sites.json），
        // 所以这里两个名字都试，且不假设一定是 gzip。
        InputStream raw;
        try {
            raw = ctx.getAssets().open("sites.json");
        } catch (Throwable t) {
            raw = ctx.getAssets().open("sites.json.gz");
            if (raw.markSupported()) raw.mark(2);
        }
        java.io.BufferedInputStream bi = new java.io.BufferedInputStream(raw, 32768);
        bi.mark(2);
        int b0 = bi.read(), b1 = bi.read();
        bi.reset();
        InputStream in = ((b0 == 0x1f && b1 == 0x8b))
                ? new java.util.zip.GZIPInputStream(bi) : bi;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();

        JSONArray arr = new JSONArray(new String(bo.toByteArray(), "UTF-8"));
        List<Site> list = new ArrayList<Site>(arr.length());
        String[] tpls = new String[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            tpls[i] = o.optString("u", "");
            list.add(new Site(
                    o.optString("n", ""),
                    o.optString("um", ""),
                    strs(o.optJSONArray("p")),
                    strs(o.optJSONArray("a")),
                    o.optInt("t", 0) == 1));
        }
        cacheTpl = tpls;
        cache = list;
    }

    public static int size() { return cache == null ? 0 : cache.size(); }

    private static String[] strs(JSONArray a) {
        if (a == null) return new String[0];
        String[] r = new String[a.length()];
        for (int i = 0; i < a.length(); i++) r[i] = a.optString(i, "");
        return r;
    }

    /**
     * 并发扫全网。
     *
     * @param budgetMs 总时间预算，到点就收尾（默认 120 秒）
     */
    public static void scan(final String username, final int threads,
                            final long budgetMs, final Listener l) {
        if (cache == null) { l.onDone(0, 0, 0); return; }

        final int total = cache.size();
        final AtomicInteger done = new AtomicInteger();
        final AtomicInteger found = new AtomicInteger();
        final long deadline = System.currentTimeMillis() + budgetMs;
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        final String kw = username;

        for (int i = 0; i < total; i++) {
            final int idx = i;
            final Site s = cache.get(i);
            final String url = cacheTpl[i].replace("{username}", Http.enc(kw))
                                            .replace("{user}", Http.enc(kw));
            pool.execute(new Runnable() {
                public void run() {
                    try {
                        if (System.currentTimeMillis() > deadline) return;
                        if (check(s, url)) {
                            final int f = found.incrementAndGet();
                            UI.post(new Runnable() {
                                public void run() { l.onHit(s, url); }
                            });
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        int d = done.incrementAndGet();
                        if (d % 40 == 0 || d == total) {
                            final int fd = d, ff = found.get();
                            UI.post(new Runnable() {
                                public void run() { l.onProgress(fd, total, ff); }
                            });
                        }
                    }
                }
            });
        }
        pool.shutdown();

        // 收尾：等预算耗尽或全部跑完
        new Thread(new Runnable() {
            public void run() {
                while (System.currentTimeMillis() < deadline && !pool.isTerminated()) {
                    try { Thread.sleep(250); } catch (InterruptedException e) { break; }
                }
                pool.shutdownNow();
                final int d = done.get(), f = found.get();
                UI.post(new Runnable() {
                    public void run() { l.onDone(total, f, d); }
                });
            }
        }, "maigret-finish").start();
    }

    /**
     * 扫用户自定义的源。
     *
     * <p>用同一套判定（状态码 + absent 串），只是数据来自
     * {@link CustomSites} 而不是 assets 里的 sherlock 表。
     *
     * @param budgetMs 总时间预算
     */
    public static void scanCustom(final android.content.Context ctx, final String username,
                                  final int threads, final long budgetMs, final Listener l) {
        final List<CustomSites.Site> list = CustomSites.enabled(ctx);
        if (list.isEmpty()) { l.onDone(0, 0, 0); return; }

        final int total = list.size();
        final AtomicInteger done = new AtomicInteger();
        final AtomicInteger found = new AtomicInteger();
        final long deadline = System.currentTimeMillis() + budgetMs;
        final ExecutorService pool = Executors.newFixedThreadPool(Math.min(threads, total));

        for (int i = 0; i < total; i++) {
            final CustomSites.Site cs = list.get(i);
            pool.execute(new Runnable() {
                public void run() {
                    try {
                        if (System.currentTimeMillis() > deadline) return;
                        String url = CustomSites.buildUrl(cs.url, username);
                        // 自定义源没有 absent 串就按「状态码 folding」判：
                        // 404/410 = 不存在，2xx 且有内容 = 存在
                        Site shim = new Site(cs.name, "", new String[0], new String[0], true);
                        if (check(shim, url)) {
                            final int f = found.incrementAndGet();
                            UI.post(new Runnable() {
                                public void run() { l.onHit(shim, url); }
                            });
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        int d = done.incrementAndGet();
                        if (d % 4 == 0 || d == total) {
                            final int fd = d, ff = found.get();
                            UI.post(new Runnable() {
                                public void run() { l.onProgress(fd, total, ff); }
                            });
                        }
                    }
                }
            });
        }
        pool.shutdown();
        new Thread(new Runnable() {
            public void run() {
                while (System.currentTimeMillis() < deadline && !pool.isTerminated()) {
                    try { Thread.sleep(200); } catch (InterruptedException e) { break; }
                }
                pool.shutdownNow();
                final int d = done.get(), f = found.get();
                UI.post(new Runnable() {
                    public void run() { l.onDone(total, f, d); }
                });
            }
        }, "custom-finish").start();
    }

    /** 通用「不存在」痕迹 —— 有这些串就绝不报命中。 */
    private static final String[] GENERIC_ABSENT = {
        "404", "410", "not found", "Not Found", "NOT_FOUND",
        "页面走丢了", "页面不存在", "用户不存在", "该用户不存在",
        "no such user", "User not found", "error-page"
    };

    /** 单站点判定 —— 宁可漏报也不假阳性。 */
    private static boolean check(Site s, String url) {
        Http.Resp r = Http.getFast(url, Http.h(
                "Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Referer", s.urlMain.isEmpty() ? url : s.urlMain), null, 9000);
        if (r.code == 0) return false;
        if (r.code == 404 || r.code == 410) return false;

        String body = r.body == null ? "" : r.body;

        // 规则自带的 absent 串优先
        for (String a : s.absent) {
            if (a.length() > 0 && body.contains(a)) return false;
        }

        // 有 present 串：只认 present。
        // 但 maigret 里不少 present 串极短（"user" / "About" / "name"），单条命中必假阳性，
        // 所以：长度 >= 10 的串单条即算；短串必须两条同时命中。
        if (s.present.length > 0) {
            int shortHits = 0;
            for (String p : s.present) {
                if (p.length() == 0) continue;
                if (!body.contains(p)) continue;
                if (p.length() >= 10) return true;
                shortHits++;
                if (shortHits >= 2) return true;
            }
            return false;
        }

        // 没有 present 串（纯 status_code 站）：2xx 且无通用 404 痕迹才算命中
        if (!(r.code >= 200 && r.code < 300)) return false;
        String lower = body.toLowerCase(java.util.Locale.ROOT);
        for (String g : GENERIC_ABSENT) {
            if (lower.contains(g.toLowerCase(java.util.Locale.ROOT))) return false;
        }
        return body.length() > 2000;
    }
}
