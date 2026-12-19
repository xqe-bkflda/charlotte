package com.sherlock.android;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一轮搜索的<b>实时进度</b>，进程内共享。
 *
 * <p>v2.0 的进度页是「2/31」一个大数字杵在黑屏上 —— 用户不知道在查谁、
 * 不知道还剩多少、更不敢离开（离开就断）。这一版把进度摊开成一张清单：
 * 每个平台一个状态（待查 / 正在查 / 已查 / 失败）+ 实时命中数。
 *
 * <p>这份状态放在静态类里而不是 Activity 里，是为了让两处界面读同一份：
 * <ul>
 *   <li>{@link WebApiActivity} 进度页 —— 边跑边更新</li>
 *   <li>{@code ui.SearchPage} 主界面 —— 用户点「回到主界面」后仍然能看进度</li>
 * </ul>
 *
 * <p>所有方法都是 synchronized —— 进度由后台线程写、UI 线程读，
 * 不加锁会读到半截状态（列表数量对不上）。
 */
public final class Progress {

    /** 还没开始查。 */
    public static final int PENDING = 0;
    /** 正在查（网页平台在跑 WebView，直连平台在跑线程）。 */
    public static final int RUNNING = 1;
    /** 查完了，没结果。 */
    public static final int DONE = 2;
    /** 查完了，出错（风控 / 需要登录 / 超时）。 */
    public static final int FAILED = 3;
    /** 命中（可能是多个，但状态上算「已查」）。 */
    public static final int HIT = 4;

    public interface Listener {
        void onProgress();
    }

    private static final Map<String, Integer> STATES = new LinkedHashMap<String, Integer>();
    private static final Map<String, String> NOTES = new LinkedHashMap<String, String>();
    private static final Map<String, Integer> ORDER = new LinkedHashMap<String, Integer>();

    private static String keyword = "";
    private static String current = "";
    private static int total;
    private static int done;
    private static int hits;
    private static int failed;
    private static volatile boolean cancelled;
    private static volatile boolean active;
    private static volatile Listener listener;

    private Progress() {}

    // ───────────────────────── 生命周期 ─────────────────────────

    /** 新一轮开始：清空上一轮的状态。 */
    public static synchronized void reset(String kw, List<Platform> ps) {
        STATES.clear();
        NOTES.clear();
        ORDER.clear();
        keyword = kw == null ? "" : kw;
        total = ps == null ? 0 : ps.size();
        done = 0;
        hits = 0;
        failed = 0;
        current = "";
        cancelled = false;
        active = true;
        if (ps != null) {
            for (int i = 0; i < ps.size(); i++) {
                Platform p = ps.get(i);
                STATES.put(p.id, PENDING);
                NOTES.put(p.id, "");
                ORDER.put(p.id, i);
            }
        }
        fire();
    }

    /** 主界面注册自己，收到进度变化就刷新。 */
    public static void setListener(Listener l) { listener = l; }

    public static Listener listener() { return listener; }

    // ───────────────────────── 更新 ─────────────────────────

    /** 某个平台开始查了。 */
    public static synchronized void markRunning(String id, String label) {
        if (id == null) return;
        Integer s = STATES.get(id);
        if (s == null) { STATES.put(id, RUNNING); ORDER.put(id, STATES.size()); }
        else STATES.put(id, RUNNING);
        current = label == null ? id : label;
        fire();
    }

    /**
     * 某个平台查完了。
     *
     * @param hitCount 命中条数（&gt;0 时状态记 HIT）
     * @param error    出错原因（null 表示没出错）
     */
    public static synchronized void markDone(String id, int hitCount, String error) {
        if (id == null) return;
        if (hitCount > 0) {
            STATES.put(id, HIT);
            hits += hitCount;
        } else if (error != null && error.length() > 0) {
            STATES.put(id, FAILED);
            failed++;
            NOTES.put(id, error);
        } else {
            STATES.put(id, DONE);
        }
        done++;
        if (done >= total) active = false;
        current = "";
        fire();
    }

    /** 全局扫描（sherlock / maigret 站点表）补充的命中数。 */
    public static synchronized void addHits(int n) {
        if (n <= 0) return;
        hits += n;
        fire();
    }

    /** 取消搜索。队列会看到 cancelled 就停。 */
    public static void cancel() {
        cancelled = true;
        active = false;
        fire();
    }

    public static boolean isCancelled() { return cancelled; }

    /** 这一轮是否还在跑（后台进度悬浮窗据此显示/收起）。 */
    public static synchronized boolean isActive() { return active && !cancelled; }

    /** 整轮收尾（正常结束 / 取消 / 出错）。 */
    public static synchronized void finish() {
        active = false;
        fire();
    }

    // ───────────────────────── 读取 ─────────────────────────

    public static synchronized int stateOf(String id) {
        Integer s = STATES.get(id);
        return s == null ? PENDING : s;
    }

    public static synchronized String noteOf(String id) {
        String n = NOTES.get(id);
        return n == null ? "" : n;
    }

    public static synchronized String keyword() { return keyword; }
    public static synchronized String current() { return current; }
    public static synchronized int total() { return total; }
    public static synchronized int done() { return done; }
    public static synchronized int hits() { return hits; }
    public static synchronized int failed() { return failed; }

    /** 按平台顺序返回 id 列表（进度页的清单顺序跟搜索顺序一致）。 */
    public static synchronized List<String> ids() {
        List<String> out = new ArrayList<String>();
        for (String k : ORDER.keySet()) out.add(k);
        return out;
    }

    private static void fire() {
        Listener l = listener;
        if (l != null) {
            try { l.onProgress(); } catch (Throwable ignored) {}
        }
    }
}
