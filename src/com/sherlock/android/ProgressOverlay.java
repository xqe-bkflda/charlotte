package com.sherlock.android;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.sherlock.android.ui.Ui;

/**
 * 扫描期间退到桌面时显示的小进度窗。
 *
 * <p>可拖动：按下移动超过 touchSlop 就更新窗口坐标，松手存进 Prefs；
 * 没拖动就当作点击，回到 App。设置里可以关掉。
 */
public final class ProgressOverlay {

    private static WindowManager wm;
    private static LinearLayout card;
    private static TextView title;
    private static TextView line;
    private static ProgressBar bar;
    private static WindowManager.LayoutParams lp;
    private static boolean attached;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Runnable TICK = new Runnable() {
        public void run() {
            if (!attached) return;
            update();
            if (!Progress.isActive() || !Prefs.overlayEnabled(Ctx.app())) { hide(null); return; }
            H.postDelayed(this, 500);
        }
    };

    private ProgressOverlay() {}

    public static void sync(Context c) {
        if (Progress.isActive() && Prefs.overlayEnabled(c) && HeadlessWeb.canOverlay(c)) show(c);
        else hide(c);
    }

    public static void show(final Context c) {
        if (!Prefs.overlayEnabled(c)) { hide(c); return; }
        if (attached) { update(); return; }
        if (!HeadlessWeb.canOverlay(c)) return;
        try {
            final Context app = c.getApplicationContext();
            WindowManager manager = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
            if (manager == null) return;

            LinearLayout box = new LinearLayout(app);
            box.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setColor(Ui.SURFACE);
            bg.setCornerRadius(Ui.dp(app, 10));
            bg.setStroke(Math.max(1, Ui.dp(app, 1)), Ui.BORDER);
            box.setBackground(bg);
            box.setPadding(Ui.dp(app, 9), Ui.dp(app, 6), Ui.dp(app, 9), Ui.dp(app, 6));

            title = new TextView(app);
            title.setText("Sherlock · 扫描中");
            title.setTextColor(Ui.TEXT);
            title.setTextSize(11f);
            box.addView(title);

            line = new TextView(app);
            line.setTextColor(Ui.TEXT_2);
            line.setTextSize(10f);
            line.setPadding(0, Ui.dp(app, 1), 0, Ui.dp(app, 3));
            box.addView(line);

            bar = new ProgressBar(app, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(app, 104), Ui.dp(app, 2)));
            box.addView(bar);

            final int slop = ViewConfiguration.get(app).getScaledTouchSlop();
            box.setOnTouchListener(new View.OnTouchListener() {
                private float downX, downY;
                private int startX, startY;
                private boolean moved;

                public boolean onTouch(View v, MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX = e.getRawX(); downY = e.getRawY();
                            startX = lp.x; startY = lp.y;
                            moved = false;
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = e.getRawX() - downX;
                            float dy = e.getRawY() - downY;
                            if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) moved = true;
                            if (moved && lp != null && wm != null) {
                                // gravity 是 TOP|END，x 是离右边缘的距离，往右拖 x 变小
                                lp.x = Math.max(0, startX - (int) dx);
                                lp.y = Math.max(0, startY + (int) dy);
                                try { wm.updateViewLayout(box, lp); } catch (Throwable ignored) {}
                            }
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (moved) {
                                try { Prefs.setOverlayPos(app, lp.x, lp.y); } catch (Throwable ignored) {}
                            } else {
                                // 关键：点击悬浮窗只是把界面带回前台，绝不销毁正在跑的抓取页。
                                // 旧写法用 CLEAR_TOP 拉 MainActivity，会把 WebApiActivity 所在
                                // 的 task 清掉 → onDestroy 把 web 置 null → 延迟回调 tryBoot()
                                // 对着 null 调 evaluateJavascript，就是那个 main 线程 NPE 崩溃，
                                // 表现成「卡在 8/30，一点悬浮窗就崩溃重启」。
                                if (com.sherlock.android.WebApiActivity.alive()) {
                                    com.sherlock.android.WebApiActivity.bringToFront(app);
                                } else {
                                    try {
                                        Intent i = new Intent(app, MainActivity.class);
                                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                        app.startActivity(i);
                                    } catch (Throwable ignored) {}
                                }
                                hide(app);
                            }
                            return true;
                    }
                    return false;
                }
            });

            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            lp = new WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            int sx = Prefs.overlayX(app);
            int sy = Prefs.overlayY(app);
            lp.x = sx < 0 ? Ui.dp(app, 8) : sx;
            lp.y = sy < 0 ? Ui.dp(app, 48) : sy;

            manager.addView(box, lp);
            wm = manager;
            card = box;
            attached = true;
            update();
            H.removeCallbacks(TICK);
            H.postDelayed(TICK, 500);
        } catch (Throwable t) {
            attached = false;
            wm = null;
            card = null;
        }
    }

    private static void update() {
        try {
            if (!attached) return;
            int total = Math.max(1, Progress.total());
            int done = Progress.done();
            title.setText("Sherlock · 扫描中");
            line.setText(Progress.keyword() + " · " + done + "/" + total
                    + " · " + Progress.hits() + "命中");
            bar.setProgress(done * 100 / total);
        } catch (Throwable ignored) {}
    }

    public static void hide(Context c) {
        H.removeCallbacks(TICK);
        if (!attached) return;
        try { if (wm != null && card != null) wm.removeViewImmediate(card); } catch (Throwable ignored) {}
        attached = false;
        wm = null;
        card = null;
        title = null;
        line = null;
        bar = null;
        lp = null;
    }

    public static boolean isShowing() { return attached; }
}
