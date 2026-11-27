package com.charlotte.android;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;

/**
 * 后台静默抓取用的 WebView 宿主。
 *
 * <p><b>为什么要这么绕</b>：Android 的 WebView 在没有可见窗口时，渲染和 JS 定时器
 * 会被系统节流甚至冻结（我们早前踩过：1x1 / INVISIBLE 时
 * {@code getBoundingClientRect()} 全是 0，DOM 提取和点击全失效）。
 *
 * <p>但把整个搜索做成一个全屏 Activity 又太打扰人 —— 用户切去干别的就被挡住，
 * 而且后台 {@code startActivity} 会被 Android 10+ 拒掉。
 *
 * <p>所以：**用 1x1 像素、透明度 1/255 的悬浮窗承载 WebView**。
 * 对系统来说它是个「可见窗口」，渲染不被节流；对用户来说它小到看不见、不可点、
 * 不抢焦点，可以正常用手机。
 *
 * <p>没有 {@code SYSTEM_ALERT_WINDOW} 权限时 {@link #attach} 返回 false，
 * 调用方退回全屏 Activity 方案（功能一样，只是会挡屏）。
 */
public final class HeadlessWeb {

    private final Context ctx;
    private WebView web;
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private boolean attached;

    public HeadlessWeb(Context c) {
        this.ctx = c.getApplicationContext();
    }

    /** 用户是否已授权「显示在其他应用上层」。 */
    public static boolean canOverlay(Context c) {
        try {
            if (Build.VERSION.SDK_INT < 23) return true;
            return Settings.canDrawOverlays(c);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 把 WebView 建出来并挂到 1x1 悬浮窗上。失败返回 false。 */
    public boolean attach() {
        if (!canOverlay(ctx)) return false;
        try {
            web = new WebView(ctx);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setCacheMode(WebSettings.LOAD_DEFAULT);
            // 桌面 UA：抖音在移动 UA 下会走 Lynx 纯文本，没有 a[href*="/user/"]
            s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportMultipleWindows(false);
            s.setJavaScriptCanOpenWindowsAutomatically(false);
            s.setMediaPlaybackRequiresUserGesture(true);

            wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return false;

            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;

            lp = new WindowManager.LayoutParams(
                    1, 1,                              // 1x1 像素：小到看不见
                    type,
                    // NOT_FOCUSABLE / NOT_TOUCHABLE：不抢焦点、不吃触摸，
                    // 用户在别的 App 里照常操作
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                  | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                  | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = 0;
            lp.y = 0;
            // 几乎完全透明，眼睛看不见
            lp.alpha = 0.01f;

            wm.addView(web, lp);
            attached = true;
            return true;
        } catch (Throwable t) {
            detach();
            return false;
        }
    }

    public WebView web() { return web; }

    public boolean isAttached() { return attached; }

    /** 从悬浮窗摘掉并销毁。 */
    public void detach() {
        try {
            if (wm != null && web != null && attached) wm.removeViewImmediate(web);
        } catch (Throwable ignored) {}
        attached = false;
        try {
            if (web != null) {
                web.stopLoading();
                web.destroy();
            }
        } catch (Throwable ignored) {}
        web = null;
        wm = null;
    }
}
