package com.sherlock.android;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 用户偏好（设置页那几个开关）。
 *
 * <p>用 SharedPreferences 存，读写都吃掉异常 —— 设置坏了不能连累搜索。
 */
public final class Prefs {

    private static final String FILE = "charlotte_prefs";
    private static final String K_SCAN_WEB = "scan_web";
    /** 全网扫描·旧「站点表扫描」开关（现在拆成 sherlock / maigret 两个）。 */
    private static final String K_SCAN_SITES = "scan_sites";
    /** 全网扫描·sherlock 站点表（400+，assets/sites.json.gz）。 */
    private static final String K_SCAN_SHERLOCK = "scan_sherlock";
    /** 全网扫描·maigret 站点表（6000+，assets/sites-maigret.json.gz）。 */
    private static final String K_SCAN_MAIGRET = "scan_maigret";
    /** 全网扫描·主页探测（Probes 那批中文站）单独开关。 */
    private static final String K_SCAN_PROBES = "scan_probes";
    private static final String K_SCAN_THREADS = "scan_threads";
    /** 旧版本写过 github_token，这里只用于清理，不再读写。 */
    private static final String K_OLD_TOKEN = "github_token";
    private static final String K_THEME = "theme_mode";
    private static final String K_HISTORY = "search_history";
    private static final String K_OVERLAY = "overlay_enabled";
    private static final String K_OVL_X = "overlay_x";
    private static final String K_OVL_Y = "overlay_y";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /**
     * 全网扫描总开关 = 两个子开关任一开。
     * 保留这个方法是为了让旧调用点（endRun 里的判断）不用改。
     */
    public static boolean scanWeb(Context c) {
        return scanSherlock(c) || scanMaigret(c) || scanProbes(c);
    }

    /** 兼容旧版：设置总开关时同时写两个子开关。 */
    public static void setScanWeb(Context c, boolean v) {
        try {
            sp(c).edit().putBoolean(K_SCAN_WEB, v)
                 .putBoolean(K_SCAN_SHERLOCK, v).putBoolean(K_SCAN_MAIGRET, v)
                 .putBoolean(K_SCAN_PROBES, v).apply();
        } catch (Throwable ignored) {}
    }

    /**
     * 站点表扫描总 compat：sherlock 或 maigret 任一开。
     * 新键没写过时沿用旧的 scan_sites / scan_web，老用户关掉的状态不会丢。
     */
    public static boolean scanSites(Context c) {
        return scanSherlock(c) || scanMaigret(c);
    }

    public static void setScanSites(Context c, boolean v) {
        setScanSherlock(c, v);
        setScanMaigret(c, v);
    }

    /** sherlock 站点表（400+）。新键没写过时沿用 scan_sites / scan_web。 */
    public static boolean scanSherlock(Context c) {
        try {
            if (sp(c).contains(K_SCAN_SHERLOCK)) return sp(c).getBoolean(K_SCAN_SHERLOCK, true);
            if (sp(c).contains(K_SCAN_SITES)) return sp(c).getBoolean(K_SCAN_SITES, true);
            return sp(c).getBoolean(K_SCAN_WEB, true);
        } catch (Throwable t) { return true; }
    }

    public static void setScanSherlock(Context c, boolean v) {
        try { sp(c).edit().putBoolean(K_SCAN_SHERLOCK, v).apply(); } catch (Throwable ignored) {}
    }

    /** maigret 站点表（6000+）。新键没写过时沿用 scan_sites / scan_web。 */
    public static boolean scanMaigret(Context c) {
        try {
            if (sp(c).contains(K_SCAN_MAIGRET)) return sp(c).getBoolean(K_SCAN_MAIGRET, true);
            if (sp(c).contains(K_SCAN_SITES)) return sp(c).getBoolean(K_SCAN_SITES, true);
            return sp(c).getBoolean(K_SCAN_WEB, true);
        } catch (Throwable t) { return true; }
    }

    public static void setScanMaigret(Context c, boolean v) {
        try { sp(c).edit().putBoolean(K_SCAN_MAIGRET, v).apply(); } catch (Throwable ignored) {}
    }

    /** 主页探测（Probes 那批中文站，随进度页跑）。默认沿用旧的 scan_web。 */
    public static boolean scanProbes(Context c) {
        try {
            if (sp(c).contains(K_SCAN_PROBES)) return sp(c).getBoolean(K_SCAN_PROBES, true);
            return sp(c).getBoolean(K_SCAN_WEB, true);
        } catch (Throwable t) { return true; }
    }

    public static void setScanProbes(Context c, boolean v) {
        try { sp(c).edit().putBoolean(K_SCAN_PROBES, v).apply(); } catch (Throwable ignored) {}
    }

    /** 全网扫描并发数，默认 24。 */
    public static int scanThreads(Context c) {
        try { return sp(c).getInt(K_SCAN_THREADS, 24); } catch (Throwable t) { return 24; }
    }

    public static void setScanThreads(Context c, int v) {
        try { sp(c).edit().putInt(K_SCAN_THREADS, v).apply(); } catch (Throwable ignored) {}
    }

    /** 抹掉历史遗留的 token 键（v2.0 起不再需要 GitHub Token）。 */
    public static void purgeLegacyToken(Context c) {
        try {
            if (sp(c).contains(K_OLD_TOKEN)) sp(c).edit().remove(K_OLD_TOKEN).apply();
        } catch (Throwable ignored) {}
    }

    /** 后台进度悬浮窗开关，默认开。 */
    public static boolean overlayEnabled(Context c) {
        try { return sp(c).getBoolean(K_OVERLAY, true); } catch (Throwable t) { return true; }
    }

    public static void setOverlayEnabled(Context c, boolean v) {
        try { sp(c).edit().putBoolean(K_OVERLAY, v).apply(); } catch (Throwable ignored) {}
    }

    /** 悬浮窗上次拖到的位置（像素，-1 表示没设过）。 */
    public static int overlayX(Context c) {
        try { return sp(c).getInt(K_OVL_X, -1); } catch (Throwable t) { return -1; }
    }

    public static int overlayY(Context c) {
        try { return sp(c).getInt(K_OVL_Y, -1); } catch (Throwable t) { return -1; }
    }

    public static void setOverlayPos(Context c, int x, int y) {
        try { sp(c).edit().putInt(K_OVL_X, x).putInt(K_OVL_Y, y).apply(); } catch (Throwable ignored) {}
    }

    // ═══════════════════════ 主题 ═══════════════════════

    /** 主题模式：auto / dark / light，默认跟随系统。 */
    public static String theme(Context c) {
        try {
            String v = sp(c).getString(K_THEME, com.sherlock.android.ui.Ui.THEME_LIGHT);
            if (v == null || v.length() == 0) return com.sherlock.android.ui.Ui.THEME_LIGHT;
            return v;
        } catch (Throwable t) { return com.sherlock.android.ui.Ui.THEME_LIGHT; }
    }

    public static void setTheme(Context c, String mode) {
        try { sp(c).edit().putString(K_THEME, mode).apply(); } catch (Throwable ignored) {}
    }

    // ═══════════════════════ 搜索历史 ═══════════════════════

    private static final int HISTORY_MAX = 12;

    /** 最近搜过的关键词，最新的在最前面。 */
    public static java.util.List<String> history(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            String raw = sp(c).getString(K_HISTORY, "");
            if (raw == null || raw.length() == 0) return out;
            String[] parts = raw.split("\n");
            for (int i = 0; i < parts.length; i++) {
                String s = parts[i].trim();
                if (s.length() > 0) out.add(s);
                if (out.size() >= HISTORY_MAX) break;
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** 记一次搜索（同名的往前挪，不重复留两条）。 */
    public static void pushHistory(Context c, String keyword) {
        if (keyword == null) return;
        String k = keyword.trim();
        if (k.length() == 0) return;
        if (k.length() > 60) k = k.substring(0, 60);
        try {
            java.util.List<String> l = history(c);
            java.util.List<String> out = new java.util.ArrayList<String>();
            out.add(k);
            for (int i = 0; i < l.size() && out.size() < HISTORY_MAX; i++) {
                if (!l.get(i).equals(k)) out.add(l.get(i));
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < out.size(); i++) {
                if (i > 0) sb.append('\n');
                sb.append(out.get(i));
            }
            sp(c).edit().putString(K_HISTORY, sb.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void clearHistory(Context c) {
        try { sp(c).edit().remove(K_HISTORY).apply(); } catch (Throwable ignored) {}
    }
}
