package com.sherlock.android.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.LoginInfo;
import com.sherlock.android.Logins;
import com.sherlock.android.Platform;
import com.sherlock.android.Registry;
import com.sherlock.android.WebExtract;
import com.sherlock.android.WebLoginActivity;

import java.util.List;

/**
 * 账号页：给需要登录态的平台存 Cookie。
 *
 * <p>两条路：① 点「登录」在应用内打开真登录页，登录完自动把 Cookie 收下来
 * （不用抓包，WebView 的 CookieManager 直接读得到）；② 手动粘一串。
 */
public class LoginPage extends ScrollView {

    private final LinearLayout list;
    private final TextView head;
    private final Context ctx;

    public LoginPage(Context c) {
        super(c);
        this.ctx = c;
        setBackgroundColor(Ui.BG);
        setFillViewport(true);

        LinearLayout root = Widgets.vbox(c);
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, Ui.dp(c, 30), pad, Ui.dp(c, 32));
        addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lk = Ui.text(c, "平台登录", 12f, Ui.ACCENT, true);
        lk.setLetterSpacing(0.08f);
        root.addView(lk);
        TextView ltitle = Ui.text(c, "账号", 34f, Ui.TEXT, true);
        ltitle.setLetterSpacing(-0.01f);
        ltitle.setPadding(0, Ui.dp(c, 6), 0, 0);
        root.addView(ltitle);
        head = Ui.text(c, "", 13f, Ui.TEXT_DIM, false);
        head.setPadding(0, Ui.dp(c, 8), 0, 0);
        root.addView(head);

        root.addView(Ui.spacer(c, 16));

        list = Widgets.vbox(c);
        root.addView(list);

        root.addView(Ui.spacer(c, 22));

        // 指引
        LinearLayout help = Widgets.card(c, 14);
        help.addView(Ui.text(c, "为什么要登录", 13.5f, Ui.TEXT, true));
        TextView hb = Ui.text(c,
            "抖音、快手、小红书、微博、豆瓣、小黑盒这些平台，用户搜索接口要么挂着签名校验，"
          + "要么必须登录后才返回数据。\n\n"
          + "点「登录」会在应用内打开它们的真实登录页，你正常登录（手机号、扫码都行），"
          + "返回时自动把 Cookie 存下来。之后搜索就能带上登录态。\n\n"
          + "Cookie 只存在本机，不上传任何地方。",
            12f, Ui.TEXT_DIM, false);
        hb.setPadding(0, Ui.dp(c, 8), 0, 0);
        hb.setLineSpacing(Ui.dp(c, 3), 1f);
        help.addView(hb);
        root.addView(help);

        reload();
    }

    public void reload() {
        list.removeAllViews();
        List<Platform> need = Registry.needLogin();
        int have = 0;
        for (Platform p : need) if (Logins.has(p.id)) have++;

        if (need.isEmpty()) {
            head.setText("当前没有需要登录的平台");
            return;
        }
        head.setText("已登录 " + have + " / " + need.size());
        head.setTextColor(have == need.size() ? Ui.OK : Ui.TEXT_DIM);

        for (final Platform p : need) {
            list.addView(card(p, have));
        }
    }

    private LinearLayout card(final Platform p, int have) {
        final Context c = ctx;
        LinearLayout card = Widgets.card(c, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 10);
        card.setLayoutParams(lp);

        // 头：名字 + 状态
        LinearLayout headRow = Widgets.hbox(c);
        headRow.addView(Ui.text(c, p.label, 15f, Ui.TEXT, true));
        TextView badge = Ui.text(c, Logins.has(p.id) ? "已登录" : "未登录", 11.5f,
                Logins.has(p.id) ? Ui.OK : Ui.TEXT_FAINT, false);
        badge.setPadding(Ui.dp(c, 8), 0, 0, 0);
        headRow.addView(badge);
        card.addView(headRow);

        if (p.note != null && p.note.length() > 0) {
            TextView n = Ui.text(c, p.note, 11.5f, Ui.TEXT_DIM, false);
            n.setPadding(0, Ui.dp(c, 4), 0, 0);
            card.addView(n);
        }

        // 已保存的 Cookie 摘要
        if (Logins.has(p.id)) {
            String raw = Logins.get(p.id);
            int n = raw == null ? 0 : raw.length();
            TextView sl = Ui.text(c, "已存 " + n + " 字符", 11f, Ui.OK, false);
            sl.setPadding(0, Ui.dp(c, 6), 0, 0);
            card.addView(sl);
        }

        // 主按钮：应用内登录
        if (LoginInfo.known(p.id)) {
            TextView go = Widgets.primaryButton(c, "登录 " + p.label);
            go.setTextSize(13.5f);
            Widgets.marginTop(c, go, 12);
            go.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    try {
                        Intent it = new Intent(c, WebLoginActivity.class);
                        it.putExtra(WebLoginActivity.EXTRA_ID, p.id);
                        it.putExtra(WebLoginActivity.EXTRA_URL, LoginInfo.url(p.id));
                        it.putExtra(WebLoginActivity.EXTRA_DOMAIN, LoginInfo.domain(p.id));
                        ((Activity) c).startActivity(it);
                    } catch (Throwable ignored) {}
                }
            });
            card.addView(go);
        }

        // 手动粘贴
        final EditText box = Widgets.multiline(c, "或手动粘贴 Cookie", 2);
        Widgets.marginTop(c, box, 10);
        box.setText(Logins.has(p.id) ? Logins.get(p.id) : "");
        card.addView(box);

        LinearLayout btns = Widgets.hbox(c);
        Widgets.marginTop(c, btns, 10);

        TextView save = Widgets.ghostButton(c, "保存");
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String raw = box.getText().toString().trim();
                if (raw.length() == 0) { box.setError("粘贴 Cookie 或点上面登录"); return; }
                Logins.put(p.id, raw);
                android.widget.Toast.makeText(c, "已保存 " + raw.length() + " 字符",
                        android.widget.Toast.LENGTH_SHORT).show();
                reload();
            }
        });
        btns.addView(save);

        if (Logins.has(p.id)) {
            TextView clr = Widgets.dangerButton(c, "清除");
            Widgets.marginTop(c, clr, 0);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.leftMargin = Ui.dp(c, 8);
            clr.setLayoutParams(clp);
            clr.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Logins.clear(p.id);
                    box.setText("");
                    reload();
                }
            });
            btns.addView(clr);
        }
        card.addView(btns);
        return card;
    }
}
