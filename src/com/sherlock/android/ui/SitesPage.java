package com.sherlock.android.ui;

import android.app.Activity;
import com.sherlock.android.AppLifecycle;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.CustomSites;

import java.util.List;

/**
 * 自定义搜索源管理页。
 *
 * <p>列表里每条：名称 + URL 模板 + 开关（开=进搜索列表）+ 删除。
 * 顶部有添加表单。规则校验在 {@link CustomSites#validate}。
 */
public class SitesPage extends Activity {

    private LinearLayout root;
    private LinearLayout listBox;
    private Context c;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Ui.applyTheme(this, com.sherlock.android.Prefs.theme(this)); } catch (Throwable ignored) {}
        try { build(); } catch (Throwable t) {
            android.widget.Toast.makeText(this, "打开失败: " + t,
                    android.widget.Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void build() {
        c = this;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setFillViewport(true);

        root = Widgets.vbox(c);
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, Ui.dp(c, 30), pad, Ui.dp(c, 32));
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        // ── 顶部返回 + 标题
        LinearLayout head = Widgets.hbox(c);
        TextView back = Ui.text(c, "‹ 返回", 14f, Ui.ACCENT_2, false);
        back.setPadding(0, Ui.dp(c, 6), Ui.dp(c, 14), Ui.dp(c, 6));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { finish(); } catch (Throwable ignored) {}
            }
        });
        head.addView(back);
        root.addView(head);

        TextView sk = Ui.text(c, "搜索源", 12f, Ui.ACCENT, true);
        sk.setLetterSpacing(0.08f);
        sk.setPadding(0, Ui.dp(c, 4), 0, 0);
        root.addView(sk);
        TextView title = Ui.text(c, "自定义搜索源", 30f, Ui.TEXT, true);
        title.setLetterSpacing(-0.01f);
        title.setPadding(0, Ui.dp(c, 6), 0, 0);
        root.addView(title);

        TextView sub = Ui.text(c,
                "加一个站点，填它的主页地址，用 {username} 当占位符。\n"
              + "例：https://example.com/u/{username}",
                12f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 6), 0, 0);
        sub.setLineSpacing(Ui.dp(c, 3), 1f);
        root.addView(sub);

        root.addView(Ui.spacer(c, 16));
        root.addView(addCard(c));

        root.addView(Widgets.sectionLabel(c, "已有源"));
        listBox = Widgets.vbox(c);
        root.addView(listBox);

        renderList();
    }

    /** 添加表单。 */
    private LinearLayout addCard(Context c) {
        LinearLayout card = Widgets.card(c, 14);

        final EditText name = Widgets.input(c, "站点名称，如 Bilibili");
        card.addView(name);

        final EditText url = Widgets.input(c, "https://example.com/u/{username}");
        url.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        Widgets.marginTop(c, url, 8);
        card.addView(url);

        TextView add = Widgets.primaryButton(c, "添加");
        Widgets.marginTop(c, add, 10);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String n = name.getText().toString().trim();
                String u = url.getText().toString().trim();
                String err = CustomSites.validate(n, u);
                if (err.length() > 0) {
                    android.widget.Toast.makeText(c, err,
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                CustomSites.Site s = new CustomSites.Site();
                s.name = n;
                s.url = u.replace("{}", "{username}");
                s.enabled = true;
                CustomSites.add(c, s);
                name.setText("");
                url.setText("");
                android.widget.Toast.makeText(c, "已添加，下次搜索生效",
                        android.widget.Toast.LENGTH_SHORT).show();
                renderList();
            }
        });
        card.addView(add);
        return card;
    }

    /** 重新画列表。 */
    private void renderList() {
        listBox.removeAllViews();
        List<CustomSites.Site> all = CustomSites.all(c);

        if (all.isEmpty()) {
            TextView empty = Ui.text(c, "还没有自定义源。上面加一个。", 12.5f, Ui.TEXT_FAINT, false);
            empty.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), 0, 0);
            listBox.addView(empty);
            return;
        }

        for (int i = 0; i < all.size(); i++) {
            final int idx = i;
            final CustomSites.Site s = all.get(i);

            LinearLayout card = Widgets.card(c, 12);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = Ui.dp(c, 8);
            card.setLayoutParams(clp);

            LinearLayout row = Widgets.hbox(c);

            LinearLayout col = Widgets.vbox(c);
            col.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(c, s.name, 14f, Ui.TEXT, true));
            TextView u = Ui.mono(c, s.url, 10.5f, Ui.TEXT_DIM);
            u.setMaxLines(1);
            u.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            u.setPadding(0, Ui.dp(c, 3), 0, 0);
            col.addView(u);
            row.addView(col);

            // 开关
            final TextView toggle = Ui.text(c, s.enabled ? "开" : "关", 13f,
                    s.enabled ? Ui.OK : Ui.TEXT_DIM, true);
            toggle.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 12), Ui.dp(c, 5));
            toggle.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER, 6, c));
            toggle.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean nv = !CustomSites.all(c).get(idx).enabled;
                    CustomSites.setEnabled(c, idx, nv);
                    toggle.setText(nv ? "开" : "关");
                    toggle.setTextColor(nv ? Ui.OK : Ui.TEXT_DIM);
                }
            });
            row.addView(toggle);

            // 删除
            TextView del = Ui.text(c, "删", 13f, Ui.ERR, true);
            del.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 6), Ui.dp(c, 5));
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    CustomSites.remove(c, idx);
                    renderList();
                }
            });
            row.addView(del);

            card.addView(row);
            listBox.addView(card);
        }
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
