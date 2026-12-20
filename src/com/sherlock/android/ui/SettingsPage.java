package com.sherlock.android.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sherlock.android.Logins;
import com.sherlock.android.Platform;
import com.sherlock.android.Prefs;
import com.sherlock.android.QApp;
import com.sherlock.android.Registry;
import com.sherlock.android.WebExtract;

import java.util.List;

/** 设置页：全网扫描开关、平台清单、状态、关于。 */
public class SettingsPage extends ScrollView {

    public SettingsPage(Context c) {
        super(c);
        setBackgroundColor(Ui.BG);
        setFillViewport(true);

        LinearLayout root = Widgets.vbox(c);
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, Ui.dp(c, 30), pad, Ui.dp(c, 32));
        addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // ── 标题区：小标签 + 衬线大标题 + 说明
        TextView kicker = Ui.text(c, "Sherlock", 12f, Ui.ACCENT, true);
        kicker.setLetterSpacing(0.08f);
        root.addView(kicker);
        TextView htitle = Ui.text(c, "设置", 34f, Ui.TEXT, true);
        htitle.setLetterSpacing(-0.01f);
        htitle.setPadding(0, Ui.dp(c, 6), 0, 0);
        root.addView(htitle);
        TextView hsub = Ui.text(c, "外观 / 扫描 / 平台 / 关于", 14f, Ui.TEXT_DIM, false);
        hsub.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        root.addView(hsub);

        // ══════ 外观
        root.addView(Widgets.sectionLabel(c, "外观"));
        root.addView(themeCard(c));

        // ══════ 全网扫描
        root.addView(Widgets.sectionLabel(c, "全网扫描"));
        root.addView(scanCard(c));

        // ══════ 悬浮窗
        root.addView(Widgets.sectionLabel(c, "悬浮窗"));
        root.addView(overlayCard(c));

        // ══════ 平台清单（31 个平台，点开官网）
        root.addView(Widgets.sectionLabel(c, "支持的平台"));
        root.addView(platformList(c));

        // ══════ 自定义搜索源
        root.addView(Widgets.sectionLabel(c, "自定义搜索源"));
        root.addView(customCard(c));

        // ══════ 赞助作者
        root.addView(Widgets.sectionLabel(c, "赞助作者"));
        root.addView(sponsorCard(c));

        // ══════ 关于
        root.addView(Widgets.sectionLabel(c, "关于"));
        root.addView(aboutCard(c));
    }

    /** 外观：跟随系统 / 深色 / 浅色，三选一。 */
    private LinearLayout themeCard(Context c) {
        final Context ctx = c;
        LinearLayout card = Widgets.card(c, 0);
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 15), Ui.dp(c, 14), Ui.dp(c, 15), Ui.dp(c, 14));

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "主题", 14.5f, Ui.TEXT, false));
        final TextView sub = Ui.text(c, themeLabel(Prefs.theme(c)),
                11.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);

        final TextView val = Ui.text(c, themeLabel(Prefs.theme(c)), 13f,
                Ui.ACCENT_2, true);
        val.setPadding(Ui.dp(c, 10), Ui.dp(c, 5), Ui.dp(c, 10), Ui.dp(c, 5));
        val.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER_2, 3, c));
        row.addView(val);

        View.OnClickListener cycle = new View.OnClickListener() {
            public void onClick(View v) {
                String[] modes = { Ui.THEME_AUTO, Ui.THEME_DARK, Ui.THEME_LIGHT };
                String cur = Prefs.theme(ctx);
                int next = 0;
                for (int i = 0; i < modes.length; i++) {
                    if (modes[i].equals(cur)) { next = (i + 1) % modes.length; break; }
                }
                String nm = modes[next];
                Prefs.setTheme(ctx, nm);
                Ui.applyTheme(ctx, nm);
                // 已构建的 View 颜色是创建时读的静态字段，切主题必须重建 Activity
                // 才能全部刷新（否则只有新开的页面是对的）。
                try {
                    if (ctx instanceof android.app.Activity) {
                        ((android.app.Activity) ctx).recreate();
                    }
                } catch (Throwable ignored) {}
            }
        };
        row.setOnClickListener(cycle);
        val.setOnClickListener(cycle);
        card.addView(row);
        return card;
    }

    private static String themeLabel(String mode) {
        if (Ui.THEME_LIGHT.equals(mode)) return "浅色";
        if (Ui.THEME_DARK.equals(mode)) return "深色";
        return "跟随系统";
    }

    /** 全网扫描：sherlock / maigret 两张站点表 + 主页探测，各自独立开关。 */
    private LinearLayout scanCard(final Context c) {
        final Context ctx = c;
        LinearLayout card = Widgets.card(c, 0);

        // ── 开关 1：sherlock 站点表（400+）
        card.addView(scanRow(c, "Sherlock", "额外扫 400+ 个 sherlock 站点",
                Prefs.scanSherlock(c), new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setScanSherlock(ctx, !Prefs.scanSherlock(ctx));
                refreshScanCard();
            }
        }));

        // ── 开关 2：maigret 站点表（6000+）
        card.addView(scanRow(c, "Maigret", "额外扫 6000+ 个 maigret 站点",
                Prefs.scanMaigret(c), new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setScanMaigret(ctx, !Prefs.scanMaigret(ctx));
                refreshScanCard();
            }
        }));

        // ── 开关 3：主页探测（Probes 那批中文站，随进度页跑）
        card.addView(scanRow(c, "主页探测", "额外扫知乎 / NGA / 贴吧等主页探测站",
                Prefs.scanProbes(c), new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setScanProbes(ctx, !Prefs.scanProbes(ctx));
                com.sherlock.android.Registry.reset(); // 下次搜索重建平台表
                refreshScanCard();
            }
        }));

        // 两个站点表来源链接 + 说明
        {
            LinearLayout engines = Widgets.vbox(c);
            engines.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 14), Ui.dp(c, 13));
            TextView mLine = Ui.text(c, "站点来源：sherlock 400+ · maigret 6k+  ▸ 查看",
                    12f, Ui.ACCENT_2, false);
            mLine.setPadding(0, Ui.dp(c, 5), 0, 0);
            mLine.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    try {
                        ctx.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/soxoj/maigret")));
                    } catch (Throwable ignored) {}
                }
            });
            engines.addView(mLine);
            TextView note = Ui.text(c,
                    "扫更多站点会消耗更多流量；大部分网站会误报，且大部分网站国内无法访问。",
                    11f, Ui.TEXT_DIM, false);
            note.setPadding(0, Ui.dp(c, 8), 0, 0);
            engines.addView(note);
            card.addView(engines);
        }
        return card;
    }

    /** 一个「标题 + 说明 + 开/关」的行，返回行本身，点击整行都能切。 */
    private LinearLayout scanRow(Context c, String title, String desc,
                                 boolean on, View.OnClickListener flip) {
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 11), Ui.dp(c, 14), Ui.dp(c, 11));
        row.setBackgroundColor(0x00000000);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, title, 14f, Ui.TEXT, false));
        TextView sub = Ui.text(c, on ? "已开启 · " + desc : "已关闭 · " + desc,
                11.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);

        TextView toggle = Ui.text(c, on ? "开" : "关", 13f, on ? Ui.OK : Ui.TEXT_DIM, true);
        toggle.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 12), Ui.dp(c, 5));
        toggle.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER_2, 3, c));
        row.addView(toggle);

        row.setOnClickListener(flip);
        toggle.setOnClickListener(flip);
        return row;
    }

    /** 开关变化后重建整个设置页，让两行状态立刻刷新。 */
    private void refreshScanCard() {
        try {
            if (getContext() instanceof android.app.Activity) {
                ((android.app.Activity) getContext()).recreate();
            }
        } catch (Throwable ignored) {}
    }

    /** 后台进度悬浮窗开关（扫描时退到桌面显示的小卡片，可拖动）。 */
    private LinearLayout overlayCard(Context c) {
        final Context ctx = c;
        LinearLayout card = Widgets.card(c, 0);
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "后台进度悬浮窗", 14f, Ui.TEXT, false));
        final TextView sub = Ui.text(c,
                Prefs.overlayEnabled(c) ? "已开启 · 退到桌面时显示，可拖动位置"
                                        : "已关闭 · 抓取时只在 App 内显示进度",
                11.5f, Ui.TEXT_DIM, false);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);
        row.addView(col);

        final TextView toggle = Ui.text(c, Prefs.overlayEnabled(c) ? "开" : "关", 13f,
                Prefs.overlayEnabled(c) ? Ui.OK : Ui.TEXT_DIM, true);
        toggle.setPadding(Ui.dp(c, 12), Ui.dp(c, 5), Ui.dp(c, 12), Ui.dp(c, 5));
        toggle.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER_2, 3, c));
        row.addView(toggle);

        View.OnClickListener flip = new View.OnClickListener() {
            public void onClick(View v) {
                boolean nv = !Prefs.overlayEnabled(ctx);
                Prefs.setOverlayEnabled(ctx, nv);
                toggle.setText(nv ? "开" : "关");
                toggle.setTextColor(nv ? Ui.OK : Ui.TEXT_DIM);
                sub.setText(nv ? "已开启 · 退到桌面时显示，可拖动位置"
                               : "已关闭 · 抓取时只在 App 内显示进度");
                if (nv) {
                    if (com.sherlock.android.Progress.isActive()
                            && com.sherlock.android.HeadlessWeb.canOverlay(ctx)) {
                        com.sherlock.android.ProgressOverlay.show(ctx);
                    }
                } else {
                    com.sherlock.android.ProgressOverlay.hide(ctx);
                }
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
        row.setBackgroundColor(0x00000000);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, "管理自定义源", 14f, Ui.TEXT, false));
        int n = com.sherlock.android.CustomSites.enabled(c).size();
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

    /** 支持的平台：默认折叠，点击展开完整清单。 */
    private LinearLayout platformList(final Context c) {
        final LinearLayout card = Widgets.card(c, 0);
        final Context ctx = c;

        int count = 0;
        for (int g = 0; g < 4; g++) count += Registry.byGroup(g).size();

        // ── 折叠头：点击展开/收起
        LinearLayout header = Widgets.hbox(c);
        header.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14));
        header.setClickable(true);
        header.setFocusable(true);
        LinearLayout hcol = Widgets.vbox(c);
        hcol.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hcol.addView(Ui.text(c, "已支持 " + count + " 个平台 · 点击展开", 13.5f, Ui.TEXT, false));
        TextView hnote = Ui.text(c, "短视频 / 音乐 / 社区 / 代码托管 / 主页探测",
                11f, Ui.TEXT_FAINT, false);
        hnote.setPadding(0, Ui.dp(c, 3), 0, 0);
        hcol.addView(hnote);
        header.addView(hcol);
        final TextView arrow = Ui.text(c, "▾", 18f, Ui.ACCENT_2, true);
        arrow.setPadding(Ui.dp(c, 10), 0, 0, 0);
        header.addView(arrow);
        card.addView(header);

        // ── 折叠内容：完整平台清单，默认收起
        final LinearLayout contentList = Widgets.vbox(c);
        contentList.setVisibility(View.GONE);
        card.addView(contentList);

        final boolean[] expanded = { false };
        header.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                expanded[0] = !expanded[0];
                contentList.setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
                arrow.setText(expanded[0] ? "▴" : "▾");
            }
        });

        boolean firstGroup = true;
        for (int g = 0; g < 4; g++) {
            List<Platform> ps = Registry.byGroup(g);
            if (ps.isEmpty()) continue;

            if (!firstGroup) {
                View div = new View(c);
                div.setBackgroundColor(Ui.SURFACE_2);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 8)));
                contentList.addView(div);
            }
            firstGroup = false;

            TextView gh = Ui.text(c, Registry.GROUP_NAMES[g], 11f, Ui.TEXT_FAINT, true);
            gh.setLetterSpacing(0.05f);
            gh.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 6));
            contentList.addView(gh);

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
                contentList.addView(row);

                if (i < ps.size() - 1) contentList.addView(Widgets.rowDivider(c, 14));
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

    /** 赞助作者：收款码放 assets，点击放大。 */
    private LinearLayout sponsorCard(final Context c) {
        LinearLayout card = Widgets.card(c, 14);
        card.addView(Ui.text(c, "赞助作者", 14f, Ui.TEXT, true));
        TextView tip = Ui.text(c, "如果 Sherlock 帮到了你，可以请作者喝杯咖啡。",
                11.5f, Ui.TEXT_DIM, false);
        tip.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(tip);

        android.widget.ImageView qr = new android.widget.ImageView(c);
        int size = Ui.dp(c, 210);
        qr.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) qr.getLayoutParams();
        lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        lp.topMargin = Ui.dp(c, 14);
        lp.bottomMargin = Ui.dp(c, 8);
        qr.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        qr.setBackground(Ui.round(Ui.SURFACE, 8, c));
        qr.setClickable(true);
        qr.setFocusable(true);
        try {
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(
                    c.getAssets().open("sponsor-qr.png"));
            if (bm != null) qr.setImageBitmap(bm);
        } catch (Throwable ignored) {}
        card.addView(qr);

        TextView credit = Ui.text(c, "此码由 Taocrypt/wxcode-studio 生成",
                10.5f, Ui.TEXT_FAINT, false);
        credit.setGravity(android.view.Gravity.CENTER);
        card.addView(credit);

        qr.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showQrDialog(c); }
        });
        return card;
    }

    /** 点击收款码，弹出全屏预览。 */
    private void showQrDialog(Context c) {
        android.widget.ImageView big = new android.widget.ImageView(c);
        int size = Ui.dp(c, 300);
        big.setLayoutParams(new android.view.ViewGroup.LayoutParams(size, size));
        big.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        big.setAdjustViewBounds(true);
        try {
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(
                    c.getAssets().open("sponsor-qr.png"));
            if (bm != null) big.setImageBitmap(bm);
        } catch (Throwable ignored) {}
        LinearLayout box = Widgets.vbox(c);
        box.setPadding(Ui.dp(c, 20), Ui.dp(c, 20), Ui.dp(c, 20), Ui.dp(c, 12));
        box.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        box.addView(big);
        TextView cap = Ui.text(c, "此码由 Taocrypt/wxcode-studio 生成", 11f, Ui.TEXT_DIM, false);
        cap.setPadding(0, Ui.dp(c, 10), 0, 0);
        box.addView(cap);
        new android.app.AlertDialog.Builder(c)
                .setTitle("赞助作者")
                .setView(box)
                .setPositiveButton("关闭", null)
                .show();
    }

    /** 关于。 */
    private LinearLayout aboutCard(Context c) {
        LinearLayout card = Widgets.card(c, 14);
        card.addView(Ui.text(c, "Sherlock", 15f, Ui.TEXT, true));

        LinearLayout v = Widgets.vbox(c);
        Widgets.marginTop(c, v, 8);
        card.addView(v);

        v.addView(kv(c, "名称", "Sherlock"));
        v.addView(kv(c, "作者", "github.com/xqe-bkflda"));
        v.addView(kv(c, "版本", com.sherlock.android.QApp.VERSION));

        TextView dtitle = Ui.text(c, com.sherlock.android.Disclaimer.TITLE, 13f, Ui.WARN, true);
        dtitle.setPadding(0, Ui.dp(c, 16), 0, 0);
        card.addView(dtitle);

        TextView body = Ui.text(c, com.sherlock.android.Disclaimer.SHORT,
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
