package com.sherlock.android;

import android.app.Activity;
import android.content.Context;

/**
 * 记录当前前台 Activity 的数量。
 *
 * <p>搜索由 MainActivity 发起、WebApiActivity 执行，两者切换时计数保持 1；
 * 用户按 Home / 返回桌面后计数归零，此时如果扫描还在跑就弹出进度悬浮窗。
 */
public final class AppLifecycle {

    private static int started;

    private AppLifecycle() {}

    public static synchronized void onStart(Activity a) {
        started++;
        try { ProgressOverlay.hide(a); } catch (Throwable ignored) {}
    }

    public static synchronized void onStop(Activity a) {
        if (started > 0) started--;
        if (started == 0) {
            try { ProgressOverlay.sync(a); } catch (Throwable ignored) {}
        }
    }

    public static synchronized boolean inBackground() { return started <= 0; }

    public static synchronized void sync(Context c) {
        if (started == 0) {
            try { ProgressOverlay.sync(c); } catch (Throwable ignored) {}
        }
    }
}
