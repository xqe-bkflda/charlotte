package com.sherlock.android.ui;

import android.app.Activity;
import com.sherlock.android.AppLifecycle;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.Disclaimer;
import com.sherlock.android.MainActivity;

/**
 * 首次启动的免责声明确认页。
 *
 * <p>必须先同意才能进主界面 —— 用户点「不同意」直接退出应用。
 * 同意状态记在 SharedPreferences（{@code consent_v1=true}），
 * 后续启动直接进 {@link MainActivity}。
 *
 * <p>版本号带上（v1）：将来条款有实质修改时改成 v2，
 * 老用户会被重新要求同意一次。
 */
public class ConsentActivity extends Activity {

    public static final String SP = "charlotte_consent";
    public static final String KEY = "consent_v1";

    /** 用户是否已经同意过。 */
    public static boolean agreed(android.content.Context c) {
        try {
            return c.getApplicationContext()
                    .getSharedPreferences(SP, MODE_PRIVATE)
                    .getBoolean(KEY, false);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void save(android.content.Context c) {
        try {
            c.getApplicationContext()
                    .getSharedPreferences(SP, MODE_PRIVATE)
                    .edit().putBoolean(KEY, true).apply();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Ui.applyTheme(this, com.sherlock.android.Prefs.theme(this)); } catch (Throwable ignored) {}
        try { Ui.applyWindow(this); } catch (Throwable ignored) {}
        try { build(); } catch (Throwable t) { goMain(); }
    }

    private void build() {
        LinearLayout root = Widgets.vbox(this);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 34), pad, Ui.dp(this, 20));

        // ── Nova 品牌行：渐变标记 + 名称
        LinearLayout brand = Widgets.hbox(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = Ui.text(this, "C", 15f, Ui.ON_ACCENT, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(Ui.accentGradient(this, 9));
        int mk = Ui.dp(this, 30);
        LinearLayout.LayoutParams mkLp = new LinearLayout.LayoutParams(mk, mk);
        mkLp.rightMargin = Ui.dp(this, 9);
        mark.setLayoutParams(mkLp);
        brand.addView(mark);
        brand.addView(Ui.text(this, "Sherlock", 15f, Ui.TEXT_DIM, true));
        root.addView(brand);

        TextView title = Ui.text(this, Disclaimer.TITLE, 26f, Ui.TEXT, true);
        title.setPadding(0, Ui.dp(this, 8), 0, 0);
        root.addView(title);

        TextView sub = Ui.text(this, "使用前请阅读并同意以下内容", 12.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 16));
        root.addView(sub);

        // 条款正文（可滚动）
        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sv.setLayoutParams(slp);

        LinearLayout box = Widgets.card(this, 16);
        TextView body = Ui.text(this, Disclaimer.BODY, 12.5f, Ui.TEXT_2, false);
        body.setLineSpacing(Ui.dp(this, 5), 1f);
        body.setTextIsSelectable(true);
        box.addView(body);
        sv.addView(box);
        root.addView(sv);

        // 按钮
        TextView agree = Widgets.primaryButton(this, "同意并继续");
        agree.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Widgets.marginTop(this, agree, 16);
        agree.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save(ConsentActivity.this);
                goMain();
            }
        });
        root.addView(agree);

        TextView deny = Widgets.ghostButton(this, "不同意，退出");
        deny.setTextColor(Ui.TEXT_DIM);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        deny.setLayoutParams(dlp);
        Widgets.marginTop(this, deny, 8);
        deny.setGravity(Gravity.CENTER);
        deny.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finishAffinity();
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
        root.addView(deny);

        setContentView(root);
    }

    private void goMain() {
        try {
            startActivity(new Intent(this, MainActivity.class));
        } catch (Throwable ignored) {}
        finish();
    }

    @Override
    public void onBackPressed() {
        // 不同意就退出，别留在后台
        finishAffinity();
    }

    @Override
    protected void onStart() {
        super.onStart();
        try { AppLifecycle.onStart(this); } catch (Throwable ignored) {}
    }

    @Override
    protected void onStop() {
        super.onStop();
        try { AppLifecycle.onStop(this); } catch (Throwable ignored) {}
    }

}
