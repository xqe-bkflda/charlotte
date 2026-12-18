package com.sherlock.android.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sherlock.android.Hit;

/**
 * 命中行：纸面列表项。左侧小号品牌色方块（首字），右侧三级信息：
 * 标识（粗体）/ 平台 · 账号 / 链接（强调色）。点击打开。
 */
public final class HitCard {

    private HitCard() {}

    public static LinearLayout found(Context c, String site, Hit h, final Runnable onOpen) {
        LinearLayout card = Widgets.hbox(c);
        card.setBackgroundColor(Ui.SURFACE);
        int pv = Ui.dp(c, 12), ph = Ui.dp(c, 14);
        card.setPadding(ph, pv, ph, pv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);

        String display = h.name.length() > 0 ? h.name : h.handle;
        int brand = brandOf(site);

        TextView glyph = Ui.num(c, firstChar(display), 15f, Ui.ON_ACCENT);
        glyph.setGravity(Gravity.CENTER);
        glyph.setBackground(Ui.round(brand, 8, c));
        int gw = Ui.dp(c, 34);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(gw, gw);
        glp.rightMargin = Ui.dp(c, 12);
        glyph.setLayoutParams(glp);
        card.addView(glyph);

        LinearLayout col = Widgets.vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = Ui.text(c, display, 15.5f, Ui.TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(name);

        StringBuilder sub = new StringBuilder(site);
        if (h.handle.length() > 0) sub.append(" · @").append(h.handle);
        if (h.meta.length() > 0) sub.append(" · ").append(shortMeta(h.meta));
        TextView st = Ui.text(c, sub.toString(), 12f, Ui.TEXT_DIM, false);
        st.setMaxLines(1);
        st.setEllipsize(TextUtils.TruncateAt.END);
        st.setPadding(0, Ui.dp(c, 4), 0, 0);
        col.addView(st);

        if (h.url.length() > 0) {
            TextView url = Ui.text(c, prettyUrl(h.url), 11.5f, Ui.ACCENT_2, false);
            url.setMaxLines(1);
            url.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            url.setPadding(0, Ui.dp(c, 4), 0, 0);
            col.addView(url);
        }
        card.addView(col);

        if (onOpen != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onOpen.run(); }
            });
        }
        return card;
    }

    /** 平台分组头：衬线平台名 + 右侧计数 + 细线。 */
    public static LinearLayout groupHeader(Context c, String site, int count) {
        LinearLayout row = Widgets.vbox(c);
        row.setPadding(Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 6));

        LinearLayout head = Widgets.hbox(c);
        TextView t = Ui.text(c, site, 14.5f, Ui.TEXT, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(t);
        if (count > 1) head.addView(Ui.num(c, String.valueOf(count), 12f, Ui.TEXT_DIM));
        row.addView(head);
        row.addView(Ui.hline(c, Ui.BORDER));
        return row;
    }

    /** 失败行：朱砂点 + 平台 + 原因。 */
    public static LinearLayout notFound(Context c, String site, String reason) {
        LinearLayout row = Widgets.hbox(c);
        row.setPadding(Ui.dp(c, 2), Ui.dp(c, 9), Ui.dp(c, 2), Ui.dp(c, 9));

        View dot = new View(c);
        dot.setBackground(Ui.dot(Ui.ERR, 6, c));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(c, 6), Ui.dp(c, 6));
        dlp.rightMargin = Ui.dp(c, 10);
        dot.setLayoutParams(dlp);
        row.addView(dot);

        TextView st = Ui.text(c, site, 13f, Ui.TEXT_2, false);
        row.addView(st);

        String suffix = (reason == null || reason.length() == 0) ? "无结果" : reason;
        TextView r = Ui.text(c, suffix, 12f, Ui.TEXT_DIM, false);
        r.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setPadding(Ui.dp(c, 9), 0, 0, 0);
        r.setMaxLines(1);
        r.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(r);
        return row;
    }

    /** 纯文本块：纸面卡片 + 平台名 + 正文。 */
    public static LinearLayout rawText(Context c, String site, String body, long ms) {
        LinearLayout card = Widgets.vbox(c);
        card.setBackground(Widgets.hudPanel(c));
        card.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 13));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);

        LinearLayout head = Widgets.hbox(c);
        TextView t = Ui.text(c, site, 14f, Ui.TEXT, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(t);
        if (ms > 0) head.addView(Ui.text(c, ms + "ms", 11f, Ui.TEXT_DIM, false));
        card.addView(head);

        TextView txt = Ui.text(c, body == null ? "" : body.trim(), 12.5f, Ui.TEXT_2, false);
        txt.setPadding(0, Ui.dp(c, 8), 0, 0);
        txt.setLineSpacing(Ui.dp(c, 3), 1f);
        txt.setTextIsSelectable(true);
        card.addView(txt);
        return card;
    }

    private static String shortMeta(String m) {
        if (m == null) return "";
        String s = m.trim();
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
        if (s.contains("抖音")) return 0xFFFE2C55;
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
        if (s.contains("GitHub")) return 0xFF8B5CF6;
        int h = 0;
        for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return Ui.BRAND[Math.abs(h) % Ui.BRAND.length];
    }
}
