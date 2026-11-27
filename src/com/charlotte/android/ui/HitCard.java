package com.charlotte.android.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.charlotte.android.Hit;

/**
 * 一条搜索结果卡片 —— Material 3 的 list-item 结构。
 *
 * <p>v2.0 之前是「照抄 sherlock 终端输出」（等宽字体 + <code>[+] 平台: 昵称</code> + 缩进 URL），
 * 信息密度够但一眼看过去像 1990 年的控制台。这一版换成三个高 star 项目通用的做法
 * （Material 3 list item / Now in Android 的卡片行）：
 *
 * <pre>
 * ┌─────────────────────────────────────────────┐
 * │ (头)  昵称                     粉丝 1.4万  › │   ← 头像 + 主标题 + 尾部元数据
 * │       抖音号 222xxx · 简介一句话…            │   ← 副标题（单行省略）
 * │       douyin.com/user/MS4wLj…               │   ← 第三行小号弱色（可点）
 * └─────────────────────────────────────────────┘
 * </pre>
 *
 * <p>关键手法：头像用昵称首字 + 品牌色圆角方块（**不发网络请求**，列表滚动不卡）；
 * 主标题和尾部元数据同一行、副标题最多一行、链接最多一行。这样一屏能放 6–8 条，
 * 比原来那种「一条占四行」的终端样式信息密度更高，但层级更清楚。
 */
public final class HitCard {

    private HitCard() {}

    /** 一条命中。 */
    public static LinearLayout found(Context c, String site, Hit h, final Runnable onOpen) {
        LinearLayout card = Widgets.vbox(c);
        int px = Ui.dp(c, 14), py = Ui.dp(c, 12);
        card.setPadding(px, py, px, py);
        card.setBackground(Ui.glassPress(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);

        LinearLayout row = Widgets.hbox(c);
        row.setGravity(Gravity.TOP);
        card.addView(row);

        // ── 头像：首字 + 品牌色
        String display = h.name.length() > 0 ? h.name : h.handle;
        TextView avatar = new TextView(c);
        avatar.setText(firstChar(display));
        avatar.setTextColor(0xFFFFFFFF);
        avatar.setTextSize(16f);
        avatar.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.round(brandOf(site), 12, c));
        int av = Ui.dp(c, 40);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(av, av);
        alp.rightMargin = Ui.dp(c, 12);
        avatar.setLayoutParams(alp);
        row.addView(avatar);

        // ── 中间：主标题 + 副标题 + 链接
        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(col);

        LinearLayout titleRow = Widgets.hbox(c);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(titleRow);

        TextView name = Ui.text(c, display, 15f, Ui.TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleRow.addView(name);

        // 尾部元数据（粉丝数之类），右对齐弱色小字
        String badge = h.meta;
        if (badge.length() > 0) {
            TextView meta = Ui.text(c, shortMeta(badge), 11.5f, Ui.TEXT_DIM, false);
            meta.setMaxLines(1);
            meta.setPadding(Ui.dp(c, 8), 0, 0, 0);
            titleRow.addView(meta);
        }

        // 副标题：平台名 + 账号 + 简介，一行装不下就省略
        StringBuilder sub = new StringBuilder();
        sub.append(site);
        if (h.handle.length() > 0) sub.append(" · ").append(h.handle);
        if (h.desc.length() > 0) sub.append(" · ").append(h.desc);
        if (sub.length() > 0) {
            TextView st = Ui.text(c, sub.toString(), 12f, Ui.TEXT_DIM, false);
            st.setMaxLines(1);
            st.setEllipsize(TextUtils.TruncateAt.END);
            st.setPadding(0, Ui.dp(c, 3), 0, 0);
            col.addView(st);
        }

        // 链接：小号、弱色，单独一行
        if (h.url.length() > 0) {
            TextView url = Ui.text(c, prettyUrl(h.url), 11f, Ui.ACCENT_2, false);
            url.setMaxLines(1);
            url.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            url.setPadding(0, Ui.dp(c, 3), 0, 0);
            col.addView(url);
        }

        if (onOpen != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onOpen.run(); }
            });
        }
        return card;
    }

    /** 一个平台分组头：品牌色竖条 + 平台名 + 条数。 */
    public static LinearLayout groupHeader(Context c, String site, int count) {
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 6));

        View bar = new View(c);
        bar.setBackgroundColor(brandOf(site));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                Ui.dp(c, 3), Ui.dp(c, 14));
        blp.rightMargin = Ui.dp(c, 8);
        bar.setLayoutParams(blp);
        row.addView(bar);

        TextView t = Ui.text(c, site, 13f, Ui.TEXT_2, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);

        if (count > 1) {
            TextView n = Ui.text(c, count + " 条", 11.5f, Ui.TEXT_FAINT, false);
            row.addView(n);
        }
        return row;
    }

    /** [-] 平台: reason（只在出错时用）。 */
    public static LinearLayout notFound(Context c, String site, String reason) {
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 4), Ui.dp(c, 7), Ui.dp(c, 4), Ui.dp(c, 7));

        View dot = new View(c);
        dot.setBackground(Ui.dot(0x66F85149, 6, c));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(c, 6), Ui.dp(c, 6));
        dlp.rightMargin = Ui.dp(c, 8);
        dot.setLayoutParams(dlp);
        row.addView(dot);

        TextView st = Ui.text(c, site, 12f, Ui.TEXT_DIM, false);
        row.addView(st);

        String suffix = (reason == null || reason.length() == 0) ? "无结果" : reason;
        TextView r = Ui.text(c, suffix, 11.5f, Ui.TEXT_FAINT, false);
        r.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setPadding(Ui.dp(c, 8), 0, 0, 0);
        r.setMaxLines(1);
        r.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(r);
        return row;
    }

    /** 纯文本块（音乐类直连平台的文字结果）。 */
    public static LinearLayout rawText(Context c, String site, String body, long ms) {
        LinearLayout card = Widgets.vbox(c);
        int px = Ui.dp(c, 14), py = Ui.dp(c, 12);
        card.setPadding(px, py, px, py);
        card.setBackground(Ui.glassPress(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);

        LinearLayout head = Widgets.hbox(c);
        TextView t = Ui.text(c, site, 14f, Ui.TEXT, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(t);
        if (ms > 0) head.addView(Ui.text(c, ms + "ms", 11f, Ui.TEXT_FAINT, false));
        card.addView(head);

        TextView txt = Ui.mono(c, body == null ? "" : body.trim(), 11f, Ui.TEXT_2);
        txt.setPadding(0, Ui.dp(c, 8), 0, 0);
        txt.setTextIsSelectable(true);
        card.addView(txt);
        return card;
    }

    /**
     * 尾部元数据的短样式。
     *
     * <p>优先只留「粉丝 N」那一段 —— 直连平台的 meta 常是
     * 「uid 3463821 · 粉丝 2」这种长串，全塞到标题右侧会把昵称挤没。
     */
    private static String shortMeta(String m) {
        if (m == null) return "";
        String s = m.trim();
        // 只保留含「粉丝 / 获赞 / 万」的那一段
        String[] parts = s.split(" · ");
        String pick = null;
        for (String p : parts) {
            if (p.indexOf("粉丝") >= 0 || p.indexOf("获赞") >= 0) { pick = p; break; }
        }
        if (pick == null && parts.length > 0) pick = parts[parts.length - 1];
        if (pick == null) pick = s;
        if (pick.length() > 12) pick = pick.substring(0, 12) + "…";
        return pick;
    }

    /** 只留 host+短路径，长链接中间省略交给 TextView。 */
    private static String prettyUrl(String u) {
        try {
            return u.replace("https://", "").replace("http://", "");
        } catch (Throwable t) {
            return u;
        }
    }

    private static String firstChar(String s) {
        if (s == null || s.length() == 0) return "?";
        int cp = s.codePointAt(0);
        return new String(Character.toChars(cp)).toUpperCase();
    }

    /** 按名字稳定映射到品牌色。 */
    public static int brandOf(String s) {
        if (s == null || s.length() == 0) return Ui.BRAND[0];
        // 常见平台直接给准色，其余按名字哈希
        if (s.contains("抖音")) return 0xFF161823;
        if (s.contains("快手")) return 0xFFFF4906;
        if (s.contains("B站") || s.contains("bilibili")) return 0xFFFB7299;
        if (s.contains("微博")) return 0xFFE6162D;
        if (s.contains("豆瓣")) return 0xFF2E963D;
        if (s.contains("知乎")) return 0xFF0084FF;
        if (s.contains("TapTap")) return 0xFF12B7F5;
        if (s.contains("优酷")) return 0xFF1BA5E0;
        if (s.contains("腾讯")) return 0xFFFF7A00;
        if (s.contains("头条")) return 0xFFF04142;
        if (s.contains("网易")) return 0xFFC20C0C;
        if (s.contains("GitHub")) return 0xFF57606A;
        int h = 0;
        for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return Ui.BRAND[Math.abs(h) % Ui.BRAND.length];
    }
}
