package com.sherlock.android.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 「名录」组件工厂：纸面卡片 + 细线 + 衬线标题 + 克制强调色。 */
public final class Widgets {

    private Widgets() {}

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** 面板：SURFACE 底 + 1px 描边 + 12dp 圆角。 */
    public static LinearLayout card(Context c) {
        return card(c, 0);
    }

    public static LinearLayout card(Context c, int padDp) {
        LinearLayout l = vbox(c);
        l.setBackground(hudPanel(c));
        int p = Ui.dp(c, padDp);
        l.setPadding(p, p, p, p);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** 面板背景：底 + 描边 + 圆角。 */
    public static Drawable hudPanel(Context c) {
        return Ui.hudCardBg(c);
    }

    public static LinearLayout flatCard(Context c) {
        LinearLayout l = vbox(c);
        l.setBackgroundColor(Ui.SURFACE);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    public static LinearLayout glassCard(Context c) { return card(c); }
    public static LinearLayout glassCardStrong(Context c) { return card(c, 4); }

    /** 主按钮：实色强调 + 无衬线粗体。 */
    public static TextView primaryButton(Context c, String label) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextColor(Ui.ON_ACCENT);
        b.setTextSize(15f);
        b.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.accentPress(c, 10));
        b.setPadding(Ui.dp(c, 20), Ui.dp(c, 13), Ui.dp(c, 20), Ui.dp(c, 13));
        b.setClickable(true);
        b.setFocusable(true);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    /** 次按钮：描边 + 墨色字。 */
    public static TextView ghostButton(Context c, String label) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextColor(Ui.TEXT);
        b.setTextSize(13.5f);
        b.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ghostPress(c, 10));
        b.setPadding(Ui.dp(c, 16), Ui.dp(c, 11), Ui.dp(c, 16), Ui.dp(c, 11));
        b.setClickable(true);
        b.setFocusable(true);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    public static TextView dangerButton(Context c, String label) {
        TextView b = ghostButton(c, label);
        b.setTextColor(Ui.ERR);
        return b;
    }

    /** 圆角 chip。 */
    public static TextView chip(Context c, String label, boolean active) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(12.5f);
        t.setTextColor(active ? Ui.ON_ACCENT : Ui.TEXT_2);
        t.setGravity(Gravity.CENTER);
        t.setBackground(active ? Ui.accentPress(c, 20) : Ui.glassPress(c, 20));
        t.setPadding(Ui.dp(c, 13), Ui.dp(c, 7), Ui.dp(c, 13), Ui.dp(c, 7));
        t.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(c, 6);
        lp.bottomMargin = Ui.dp(c, 6);
        t.setLayoutParams(lp);
        return t;
    }

    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Ui.TEXT_FAINT);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(17f);
        e.setSingleLine(true);
        e.setBackground(null);
        int ph = Ui.dp(c, 4), pv = Ui.dp(c, 10);
        e.setPadding(ph, pv, ph, pv);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return e;
    }

    public static EditText multiline(Context c, String hint, int minLines) {
        EditText e = input(c, hint);
        e.setSingleLine(false);
        e.setMinLines(minLines);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    /** 分组标题：衬线 + 墨色，左侧无竖条。 */
    public static TextView sectionLabel(Context c, String s) {
        TextView t = Ui.text(c, s, 16f, Ui.TEXT, true);
        t.setLetterSpacing(-0.01f);
        t.setPadding(Ui.dp(c, 2), Ui.dp(c, 20), 0, Ui.dp(c, 8));
        return t;
    }

    public static LinearLayout resultHeader(Context c, String name, String meta, int tone) {
        LinearLayout h = hbox(c);
        TextView t = Ui.text(c, name, 16f, Ui.TEXT, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h.addView(t);
        if (meta != null && meta.length() > 0) {
            TextView m = Ui.num(c, meta, 12f, tone);
            h.addView(m);
        }
        return h;
    }

    public static void resultHeaderTone(View card, int toneColor) {
        try {
            if (!(card instanceof LinearLayout)) return;
            View head = ((LinearLayout) card).getChildAt(0);
            if (!(head instanceof LinearLayout)) return;
            LinearLayout hh = (LinearLayout) head;
            for (int i = 0; i < hh.getChildCount(); i++) {
                View v = hh.getChildAt(i);
                if (v instanceof TextView && i > 0) {
                    ((TextView) v).setTextColor(toneColor);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    public static LinearLayout row(Context c, String title, String sub, String value,
                                   boolean first, boolean last) {
        LinearLayout r = hbox(c);
        int py = Ui.dp(c, 14), px = Ui.dp(c, 15);
        r.setPadding(px, py, px, py);

        LinearLayout col = vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, title, 14.5f, Ui.TEXT, false));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.text(c, sub, 12f, Ui.TEXT_DIM, false);
            s.setPadding(0, Ui.dp(c, 3), 0, 0);
            col.addView(s);
        }
        r.addView(col);

        if (value != null && value.length() > 0) {
            TextView v = Ui.num(c, value, 13f, Ui.TEXT_2);
            v.setPadding(Ui.dp(c, 10), 0, 0, 0);
            r.addView(v);
        }
        return r;
    }

    public static View rowDivider(Context c, int indentDp) {
        View v = new View(c);
        v.setBackgroundColor(Ui.BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 1)));
        lp.leftMargin = Ui.dp(c, indentDp);
        v.setLayoutParams(lp);
        return v;
    }

    public static TextView urlLine(Context c, String url) {
        TextView t = Ui.text(c, url, 11.5f, Ui.ACCENT_2, false);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        return t;
    }

    /**
     * 数据格：大号读数 + 上方小标签 + 底部细线（不是卡片）。
     * 结构固定 [child0=标签, child1=数值 TextView, child2=底部线 View]，setStatValue 依赖它。
     */
    public static LinearLayout statTile(Context c, String label, String value, int valueColor) {
        LinearLayout box = vbox(c);
        box.setBackgroundColor(0x00000000);
        box.setPadding(Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 8));

        TextView l = Ui.text(c, label, 11.5f, Ui.TEXT_DIM, false);
        box.addView(l);

        TextView v = Ui.bigNum(c, value, 26f, Ui.TEXT);
        v.setPadding(0, Ui.dp(c, 4), 0, 0);
        box.addView(v);

        View bottom = new View(c);
        bottom.setBackgroundColor(Ui.BORDER);
        bottom.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 1))));
        box.addView(bottom);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(c, 14);
        box.setLayoutParams(lp);
        return box;
    }

    public static void setStatValue(LinearLayout tile, String value, int valueColor) {
        try {
            if (tile == null || tile.getChildCount() < 2) return;
            View v = tile.getChildAt(1);
            if (!(v instanceof TextView)) return;
            TextView t = (TextView) v;
            t.setText(value);
            t.setTextColor(valueColor);
        } catch (Throwable ignored) {}
    }

    public static HorizontalScrollView hscroll(Context c) {
        HorizontalScrollView s = new HorizontalScrollView(c);
        s.setHorizontalScrollBarEnabled(false);
        s.setFillViewport(false);
        s.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    public static TextView miniButton(Context c, String label, int color) {
        TextView t = Ui.text(c, label, 12f, color, false);
        t.setPadding(Ui.dp(c, 12), Ui.dp(c, 7), Ui.dp(c, 12), Ui.dp(c, 7));
        t.setBackground(Ui.glassPress(c, 18));
        t.setClickable(true);
        t.setFocusable(true);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static void marginBottom(Context c, View v, int dp) {
        setMargin(v, 0, 0, 0, dp, c);
    }

    public static void marginTop(Context c, View v, int dp) {
        setMargin(v, 0, dp, 0, 0, c);
    }

    private static void setMargin(View v, int l, int t, int r, int b, Context c) {
        if (v == null) return;
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        LinearLayout.LayoutParams lp;
        if (raw instanceof LinearLayout.LayoutParams) {
            lp = (LinearLayout.LayoutParams) raw;
        } else {
            lp = new LinearLayout.LayoutParams(
                    raw == null ? ViewGroup.LayoutParams.WRAP_CONTENT : raw.width,
                    raw == null ? ViewGroup.LayoutParams.WRAP_CONTENT : raw.height);
        }
        lp.leftMargin = Ui.dp(c, l);
        lp.topMargin = Ui.dp(c, t);
        lp.rightMargin = Ui.dp(c, r);
        lp.bottomMargin = Ui.dp(c, b);
        v.setLayoutParams(lp);
    }
}
