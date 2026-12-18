package com.sherlock.android;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.ui.BottomBar;
import com.sherlock.android.ui.SearchPage;
import com.sherlock.android.ui.SettingsPage;
import com.sherlock.android.ui.Ui;
import com.sherlock.android.ui.Widgets;

/**
 * 单 Activity，三页叠在 FrameLayout 里切。
 *
 * <p>配色走 GitHub 深色：纯深底 + 描边卡片 + 一个主色，不用背景图、不用渐变。
 *
 * <p>整个 onCreate 包 try/catch —— 任何异常都画错误页把堆栈显示出来。
 */
public class MainActivity extends Activity {

    private static int LAST_TAB = 0;

    private FrameLayout container;
    private SearchPage search;
    private SettingsPage settings;
    private BottomBar bar;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 主题必须在任何 View 构建之前应用 —— 所有颜色都是 Ui 的静态字段，
        // 建 View 的时候读的就是当时的值。
        try { Ui.applyTheme(this, Prefs.theme(this)); } catch (Throwable ignored) {}
        try { build(); } catch (Throwable t) { try { showFatal(t); } catch (Throwable ignored) {} }
    }

    private void build() {
        // 首次启动必须同意免责声明
        try {
            if (!com.sherlock.android.ui.ConsentActivity.agreed(this)) {
                startActivity(new android.content.Intent(this,
                        com.sherlock.android.ui.ConsentActivity.class));
                finish();
                return;
            }
        } catch (Throwable ignored) {}

        Crash.install(this);
        Ctx.init(this);
        Logins.init(this);

        Ui.applyWindow(this);
        Ui.bindMetrics(this);

        // ── 纸面底（纯色）
        FrameLayout root = new FrameLayout(this);
        root.setBackground(Ui.gridBackground(this));


        // ── 内容容器
        container = new FrameLayout(this);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.bottomMargin = Ui.dp(this, 62);
        root.addView(container, clp);

        // ── 底部导航栏
        bar = new BottomBar(this, new BottomBar.OnPick() {
            public void onPick(int i) { safeShow(i); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 62));
        blp.gravity = Gravity.BOTTOM;
        root.addView(bar, blp);

        setContentView(root);
        safeShow(LAST_TAB);

        String last = Crash.takeLast(this);
        if (last != null && search != null) search.showCrash(last);
        String ie = Ctx.initError();
        if (ie != null && search != null) search.showInitError(ie);
    }

    private void safeShow(int i) {
        try { show(i); } catch (Throwable t) { try { showFatal(t); } catch (Throwable ignored) {} }
    }

    private void show(int i) {
        if (container == null) return;
        LAST_TAB = i;
        container.removeAllViews();
        View v;
        if (i == 0) {
            if (search == null) search = new SearchPage(this);
            v = search;
        } else {
            settings = new SettingsPage(this);
            v = settings;
        }
        container.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (bar != null) bar.select(i);
    }

    private void showFatal(Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.getClass().getName());
        if (t.getMessage() != null) sb.append(": ").append(t.getMessage());
        sb.append("\n\n");
        java.io.StringWriter sw = new java.io.StringWriter();
        t.printStackTrace(new java.io.PrintWriter(sw));
        sb.append(sw.toString());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout box = Widgets.vbox(this);
        int pad = Ui.dp(this, 18);
        box.setPadding(pad, Ui.dp(this, 48), pad, pad);

        box.addView(Ui.text(this, "启动失败", 22f, Ui.ERR, true));
        TextView sub = Ui.text(this, "把下面这段截图发给我，就能定位问题。", 13f, Ui.TEXT_2, false);
        sub.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        box.addView(sub);

        ScrollView sv = new ScrollView(this);
        TextView body = Ui.mono(this, sb.toString(), 10.5f, Ui.TEXT_DIM);
        body.setTextIsSelectable(true);
        body.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        body.setBackground(GlassDrawableFor(this));
        sv.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sv.setLayoutParams(slp);
        box.addView(sv);

        TextView copy = Widgets.primaryButton(this, "复制堆栈");
        final String text = sb.toString();
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text));
                    android.widget.Toast.makeText(MainActivity.this, "已复制",
                            android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {}
            }
        });
        Widgets.marginTop(this, copy, 14);
        box.addView(copy);

        root.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private android.graphics.drawable.Drawable GlassDrawableFor(Activity a) {
        try {
            return com.sherlock.android.ui.GlassDrawable.weak(a, 12);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppLifecycle.onStart(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppLifecycle.onStop(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // WebApiActivity 抓完会直接推结果（SearchPage.notifyPending / notifyDone），
        // 这里只做一次补偿性刷新，不负责推进队列 ——
        // 队列在 WebApiActivity 内部流转，否则用户切后台时 startActivity 会被
        // Android 10+ 拒掉，搜索就断在第二个平台上。
        try {
            if (search != null) search.flushWebResult();
        } catch (Throwable ignored) {}
        // 点搜索时若无悬浮窗权限会跳系统设置；授权回来后自动续搜。
        try {
            if (search != null) search.resumePendingIfAuthorized();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 别在切后台时销毁列表：搜索还在跑，结果要接着往同一个 View 里填
        if (search != null) search.keepAlive();
    }

    @Override
    public void onBackPressed() {
        try {
            if (bar != null && bar.current() != 0) { safeShow(0); return; }
        } catch (Throwable ignored) {}
        super.onBackPressed();
    }
}
