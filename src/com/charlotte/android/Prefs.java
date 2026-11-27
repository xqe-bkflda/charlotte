package com.charlotte.android;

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
    private static final String K_SCAN_THREADS = "scan_threads";
    /** 旧版本写过 github_token，这里只用于清理，不再读写。 */
    private static final String K_OLD_TOKEN = "github_token";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** 全网扫描（maigret 站点表）默认开。 */
    public static boolean scanWeb(Context c) {
        try { return sp(c).getBoolean(K_SCAN_WEB, true); } catch (Throwable t) { return true; }
    }

    public static void setScanWeb(Context c, boolean v) {
        try { sp(c).edit().putBoolean(K_SCAN_WEB, v).apply(); } catch (Throwable ignored) {}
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
}
