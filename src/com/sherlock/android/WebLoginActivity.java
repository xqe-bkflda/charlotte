package com.sherlock.android;

import android.app.Activity;
import com.sherlock.android.AppLifecycle;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.sherlock.android.ui.Ui;
import com.sherlock.android.ui.Widgets;

/**
 * 应用内登录：打开平台真实登录页，用户自己登。
 * 退出时用 CookieManager 把该域名的 Cookie 取出来存进 Logins —— 不用抓包、不用复制粘贴。
 */
public class WebLoginActivity extends Activity {

    public static final String EXTRA_ID = "platform_id";
    public static final String EXTRA_URL = "login_url";
    public static final String EXTRA_DOMAIN = "cookie_domain";

    private WebView web;
    private String pid, domain;
    private ProgressBar bar;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Ui.applyTheme(this, Prefs.theme(this)); } catch (Throwable ignored) {}
        try { build(); } catch (Throwable t) { new android.app.AlertDialog.Builder(this)
                .setTitle("登录页打不开").setMessage(String.valueOf(t)).setPositiveButton("关闭", null).show(); }
    }

    private void build() {
        android.content.Intent in = getIntent();
        if (in == null) { finish(); return; }
        pid = in.getStringExtra(EXTRA_ID);
        domain = in.getStringExtra(EXTRA_DOMAIN);
        String url = in.getStringExtra(EXTRA_URL);

        try { Logins.init(this); } catch (Throwable ignored) {}

        LinearLayout root = Widgets.vbox(this);
        root.setBackgroundColor(Ui.BG);

        // 顶栏
        LinearLayout top = Widgets.hbox(this);
        top.setBackgroundColor(0x33000000);
        int ph = Ui.dp(this, 14), pv = Ui.dp(this, 11);
        top.setPadding(ph, pv, ph, pv);

        TextView back = Ui.text(this, "‹ 返回", 15f, Ui.ACCENT, true);
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveAndFinish(); }
        });
        top.addView(back);

        TextView title = Ui.text(this, "登录 " + labelOf(pid), 14.5f, Ui.TEXT, true);
        title.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tlp);
        top.addView(title);

        TextView done = Ui.text(this, "完成", 15f, Ui.OK, true);
        done.setClickable(true);
        done.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveAndFinish(); }
        });
        top.addView(done);
        root.addView(top);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                bar.setProgress(p);
            }
        });

        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(web, wlp);

        setContentView(root);
        if (url != null) web.loadUrl(url);
    }

    private void saveAndFinish() {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.flush();
            String cookie = cm.getCookie("https://" + domain);
            if (cookie == null || cookie.length() < 10) cookie = cm.getCookie("http://" + domain);
            if (cookie != null && cookie.length() >= 10) {
                Logins.put(pid, cookie);
                android.widget.Toast.makeText(this,
                        labelOf(pid) + " 已登录（Cookie " + cookie.length() + " 字节）",
                        android.widget.Toast.LENGTH_SHORT).show();
            } else {
                android.widget.Toast.makeText(this,
                        "没读到 Cookie —— 确认已登录成功再点「完成」",
                        android.widget.Toast.LENGTH_LONG).show();
            }
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "保存失败：" + t.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) { web.goBack(); return; }
        saveAndFinish();
    }

    private static String labelOf(String id) {
        Platform p = Registry.get(id);
        return p == null ? id : p.label;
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
