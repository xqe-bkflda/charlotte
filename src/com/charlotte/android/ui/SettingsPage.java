package com.charlotte.android.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.charlotte.android.Logins;
import com.charlotte.android.Platform;
import com.charlotte.android.Prefs;
import com.charlotte.android.QApp;
import com.charlotte.android.Registry;
import com.charlotte.android.WebExtract;

import java.util.List;

/** 设置页：全网扫描开关、平台清单、状态、关于。 */
public class SettingsPage extends ScrollView {

    public SettingsPage(Context c) {
        super(c);
        setBackgroundColor(Ui.BG);
        setFillViewport(true);

        LinearLayout root = Widgets.vbox(c);
        int pad = Ui.dp(c, 16);
        root.setPadding(pad, Ui.dp(c, 22), pad, Ui.dp(c, 28));
        addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(Ui.text(c, "设置", 27f, Ui.TEXT, true));
        root.addView(Ui.spacer(c, 6));

        // ══════ 全网扫描
        root.addView(Widgets.sectionLabel(c, "全网扫描"));
        root.addView(scanCard(c));

        // ══════ 自定义搜索源
        root.addView(Widgets.sectionLabel(c, "自定义搜索源"));
        root.addView(customCard(c));

        // ══════ 后台静默抓取
        root.addView(Widgets.sectionLabel(c, "后台静默抓取"));
        root.addView(silentCard(c));

        // ══════ 关于
        root.addView(Widgets.sectionLabel(c, "关于"));
        root.addView(aboutCard(c));
    }

    /** 全网扫描开关。 */
    private LinearLayout scanCard(Context c) {
        LinearLayout card = Widgets.card(c, 0);

        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));
        row.setBackgroundColor(Ui.SURFACE);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "扫全球站点", 14f, Ui.TEXT, false));
        final TextView sub = Ui.text(c,
                Prefs.scanWeb(c) ? "已开启 · 额外扫 478 个全球站点" : "已关闭 · 只查上面这些平台",
                11.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);

        final TextView toggle = Ui.text(c, Prefs.scanWeb(c) ? "开" : "关", 13f,
                Prefs.scanWeb(c) ? Ui.OK : Ui.TEXT_DIM, true);
        toggle.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 12), Ui.dp(c, 5));
        toggle.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER, 6, c));
        row.addView(toggle);

        final Context ctx = c;
        View.OnClickListener flip = new View.OnClickListener() {
            public void onClick(View v) {
                boolean nv = !Prefs.scanWeb(ctx);
                Prefs.setScanWeb(ctx, nv);
                toggle.setText(nv ? "开" : "关");
                toggle.setTextColor(nv ? Ui.OK : Ui.TEXT_DIM);
                sub.setText(nv ? "已开启 · 额外扫 478 个全球站点" : "已关闭 · 只查上面这些平台");
            }
        };
        row.setOnClickListener(flip);
        toggle.setOnClickListener(flip);
        card.addView(row);
        return card;
    }

    /** 自定义搜索源入口。 */
    private LinearLayout customCard(Context c) {
        LinearLayout card = Widgets.card(c, 0);
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));
        row.setBackgroundColor(Ui.SURFACE);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "管理自定义源", 14f, Ui.TEXT, false));
        int n = com.charlotte.android.CustomSites.enabled(c).size();
        TextView sub = Ui.text(c,
                n == 0 ? "还没加 · 可自己补站点，规则同 sherlock"
                       : ("已启用 " + n + " 个，会一起参与搜索"),
                11.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);
        row.addView(Ui.text(c, "›", 18f, Ui.TEXT_FAINT, false));

        final Context ctx = c;
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(ctx, SitesPage.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                } catch (Throwable t) {
                    android.widget.Toast.makeText(ctx, "打不开：" + t,
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        card.addView(row);
        return card;
    }

    /**
     * 后台静默抓取开关。
     *
     * <p>原理：把抓取用的 WebView 挂到 1x1 像素、几乎透明的悬浮窗上。
     * 对系统来说它是「可见窗口」，渲染不被节流；对用户来说完全看不到，
     * 可以照常用手机 —— 这是「放后台自动跑网页又不影响我」的唯一可行方案。
     *
     * <p>需要「显示在其他应用上层」权限，这里给一个直达授权的入口。
     */
    private LinearLayout silentCard(Context c) {
        LinearLayout card = Widgets.card(c, 0);

        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));
        row.setBackgroundColor(Ui.SURFACE);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "抓取时不挡屏", 14f, Ui.TEXT, false));
        boolean ok = com.charlotte.android.HeadlessWeb.canOverlay(c);
        final TextView sub = Ui.text(c,
                ok ? "已开启 · 后台抓网页，可以照常用手机"
                   : "未授权 · 搜索时会弹全屏界面，点这里去授权",
                11.5f, ok ? Ui.OK : Ui.WARN, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);

        TextView action = Ui.text(c, ok ? "已开" : "去授权", 13f,
                ok ? Ui.OK : Ui.ACCENT_2, true);
        action.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 12), Ui.dp(c, 5));
        action.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER, 6, c));
        row.addView(action);

        final Context ctx = c;
        View.OnClickListener go = new View.OnClickListener() {
            public void onClick(View v) {
                if (com.charlotte.android.HeadlessWeb.canOverlay(ctx)) {
                    android.widget.Toast.makeText(ctx, "已经开启了", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    Intent i = new Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + ctx.getPackageName()));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    android.widget.Toast.makeText(ctx,
                            "找到「Charlotte」并打开开关", android.widget.Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    try {
                        ctx.startActivity(new Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable ignored) {}
                }
            }
        };
        row.setOnClickListener(go);
        action.setOnClickListener(go);
        card.addView(row);
        return card;
    }

    /** 平台清单，按四组。 */
    private LinearLayout platformList(Context c) {
        LinearLayout card = Widgets.card(c, 0);
        final Context ctx = c;
        boolean firstGroup = true;

        for (int g = 0; g < 4; g++) {
            List<Platform> ps = Registry.byGroup(g);
            if (ps.isEmpty()) continue;

            if (!firstGroup) {
                View div = new View(c);
                div.setBackgroundColor(Ui.SURFACE_2);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 8)));
                card.addView(div);
            }
            firstGroup = false;

            TextView gh = Ui.text(c, Registry.GROUP_NAMES[g], 11f, Ui.TEXT_FAINT, true);
            gh.setLetterSpacing(0.05f);
            gh.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 6));
            card.addView(gh);

            for (int i = 0; i < ps.size(); i++) {
                final Platform p = ps.get(i);
                boolean web = WebExtract.has(p.id);
                boolean login = p.needsLogin;

                LinearLayout row = Widgets.hbox(c);
                row.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { openHome(ctx, p.id); }
                });

                LinearLayout col = Widgets.vbox(c);
                col.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                col.addView(Ui.text(c, p.label, 13.5f, Ui.TEXT, false));
                if (p.note != null && p.note.length() > 0) {
                    TextView n = Ui.text(c, p.note, 11f, Ui.TEXT_FAINT, false);
                    n.setPadding(0, Ui.dp(c, 2), 0, 0);
                    n.setMaxLines(1);
                    n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    col.addView(n);
                }
                row.addView(col);

                String tag = login ? (Logins.has(p.id) ? "已登录" : "需登录")
                                   : (web ? "网页" : "直连");
                int tc = login ? (Logins.has(p.id) ? Ui.OK : Ui.WARN)
                               : (web ? Ui.TEXT_DIM : Ui.TEXT_FAINT);
                row.addView(Ui.text(c, tag, 11f, tc, false));
                card.addView(row);

                if (i < ps.size() - 1) card.addView(Widgets.rowDivider(c, 14));
            }
        }
        return card;
    }

    private void openHome(Context c, String id) {
        String url = null;
        if ("douyin".equals(id)) url = "https://www.douyin.com/";
        else if ("bilibili".equals(id)) url = "https://www.bilibili.com/";
        else if ("douyu".equals(id)) url = "https://www.douyu.com/";
        else if ("acfun".equals(id)) url = "https://www.acfun.cn/";
        else if ("weibo".equals(id)) url = "https://weibo.com/";
        else if ("douban".equals(id)) url = "https://www.douban.com/";
        else if ("netease".equals(id)) url = "https://music.163.com/";
        else if ("qqmusic".equals(id)) url = "https://y.qq.com/";
        else if ("kugou".equals(id)) url = "https://www.kugou.com/";
        else if ("migu".equals(id)) url = "https://music.migu.cn/";
        else if ("tieba".equals(id)) url = "https://tieba.baidu.com/";
        else if ("miyoushe".equals(id)) url = "https://www.miyoushe.com/";
        else if ("juejin".equals(id)) url = "https://juejin.cn/";
        else if ("heybox".equals(id)) url = "https://www.xiaoheihe.cn/";
        else if ("github".equals(id)) url = "https://github.com/";
        else if ("gitee".equals(id)) url = "https://gitee.com/";
        else if ("toutiao".equals(id)) url = "https://so.toutiao.com/";
        else if ("skland".equals(id)) url = "https://www.skland.com/";
        else if ("kuro".equals(id)) url = "https://www.kurobbs.com/";
        else if ("taptap".equals(id)) url = "https://www.taptap.cn/";
        else if ("youku".equals(id)) url = "https://www.youku.com/";
        else if ("ds163".equals(id)) url = "https://ds.163.com/";
        else if ("moyushe".equals(id)) url = "https://www.fcxgame.com/";
        else if ("p_zhihu".equals(id)) url = "https://www.zhihu.com/";
        else if ("p_nga".equals(id)) url = "https://bbs.nga.cn/";
        else if ("p_lofter".equals(id)) url = "https://www.lofter.com/";
        if (url == null) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {}
    }

    /** 关于。 */
    private LinearLayout aboutCard(Context c) {
        LinearLayout card = Widgets.card(c, 14);
        card.addView(Ui.text(c, "charlotte-android", 15f, Ui.TEXT, true));

        LinearLayout v = Widgets.vbox(c);
        Widgets.marginTop(c, v, 8);
        card.addView(v);

        v.addView(kv(c, "名称", "charlotte-android"));
        v.addView(kv(c, "作者", "github.com/xqe-bkflda"));
        v.addView(kv(c, "版本", "2.0"));

        TextView dtitle = Ui.text(c, com.charlotte.android.Disclaimer.TITLE, 13f, Ui.WARN, true);
        dtitle.setPadding(0, Ui.dp(c, 16), 0, 0);
        card.addView(dtitle);

        TextView body = Ui.text(c, com.charlotte.android.Disclaimer.SHORT,
            11.5f, Ui.TEXT_DIM, false);
        body.setPadding(0, Ui.dp(c, 14), 0, 0);
        body.setLineSpacing(Ui.dp(c, 3), 1f);
        card.addView(body);
        return card;
    }

    /** 一行 key-value（关于页）。 */
    private LinearLayout kv(Context c, String k, String v) {
        LinearLayout r = Widgets.hbox(c);
        r.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
        TextView kt = Ui.text(c, k, 12.5f, Ui.TEXT_DIM, false);
        kt.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 52),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(kt);
        TextView vt = Ui.text(c, v, 12.5f, Ui.TEXT_2, false);
        vt.setTextIsSelectable(true);
        r.addView(vt);
        return r;
    }
}
