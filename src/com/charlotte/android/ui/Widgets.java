package com.charlotte.android.ui;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 组件工厂。
 *
 * <p>规则：方块 + 1px 描边 + 8dp 圆角，不用渐变、不用阴影、不堆叠多层半透明。
 * 所有文字默认无衬线；只有 URL 用 {@link #urlLine} 走等宽。
 */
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

    /** 标准卡片：SURFACE 底 + 1px BORDER 描边 + 8dp 圆角。 */
    public static LinearLayout card(Context c) {
        return card(c, 14);
    }

    public static LinearLayout card(Context c, int padDp) {
        LinearLayout l = vbox(c);
        l.setBackground(Ui.roundStroked(Ui.SURFACE, Ui.BORDER, 10, c));
        int p = Ui.dp(c, padDp);
        l.setPadding(p, p, p, p);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** 透明底的卡片（用在已经分组的列表里）。 */
    public static LinearLayout flatCard(Context c) {
        LinearLayout l = vbox(c);
        l.setBackgroundColor(Ui.SURFACE);
        l.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** 兼容旧调用。 */
    public static LinearLayout glassCard(Context c) { return card(c); }

    public static LinearLayout glassCardStrong(Context c) { return card(c); }

    /** 主按钮：实心蓝 + 白字 + 8dp 圆角。 */
    public static TextView primaryButton(Context c, String label) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextColor(Ui.ON_ACCENT);
        b.setTextSize(14.5f);
        b.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.accentPress(c, 8));
        b.setPadding(Ui.dp(c, 16), Ui.dp(c, 13), Ui.dp(c, 16), Ui.dp(c, 13));
        b.setClickable(true);
        b.setFocusable(true);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    /** 次按钮：透明底 + 描边 + 主色字。 */
    public static TextView ghostButton(Context c, String label) {
        TextView b = new TextView(c);
        b.setText(label);
        b.setTextColor(Ui.TEXT);
        b.setTextSize(13f);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.glassPress(c, 8));
        b.setPadding(Ui.dp(c, 14), Ui.dp(c, 9), Ui.dp(c, 14), Ui.dp(c, 9));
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

    /** 平台筛选胶囊：选中实心蓝，未选中描边灰。 */
    public static TextView chip(Context c, String label, boolean active) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(12f);
        t.setTextColor(active ? Ui.ON_ACCENT : Ui.TEXT_2);
        t.setGravity(Gravity.CENTER);
        t.setBackground(active ? Ui.accentPress(c, 14) : Ui.glassPress(c, 14));
        t.setPadding(Ui.dp(c, 11), Ui.dp(c, 6), Ui.dp(c, 11), Ui.dp(c, 6));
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
        e.setTextSize(15f);
        e.setSingleLine(true);
        e.setBackground(Ui.roundStroked(Ui.SURFACE_3, Ui.BORDER, 8, c));
        int ph = Ui.dp(c, 13), pv = Ui.dp(c, 11);
        e.setPadding(ph, pv, ph, pv);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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

    /** 分组标题：小号大写灰字。 */
    public static TextView sectionLabel(Context c, String s) {
        TextView t = Ui.text(c, s.toUpperCase(), 11.5f, Ui.TEXT_DIM, true);
        t.setLetterSpacing(0.06f);
        t.setPadding(Ui.dp(c, 2), Ui.dp(c, 18), 0, Ui.dp(c, 8));
        return t;
    }

    /** 结果块头：状态点 + 平台名 + 右侧统计。 */
    public static LinearLayout resultHeader(Context c, String name, String meta, int tone) {
        LinearLayout h = hbox(c);
        TextView t = Ui.text(c, name, 14f, Ui.TEXT, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h.addView(t);
        if (meta != null && meta.length() > 0) {
            TextView m = Ui.text(c, meta, 11.5f, tone, false);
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

    /** 分组列表的一行：标题 + 副标题 + 右侧值。 */
    public static LinearLayout row(Context c, String title, String sub, String value,
                                   boolean first, boolean last) {
        LinearLayout r = hbox(c);
        int py = Ui.dp(c, 12), px = Ui.dp(c, 14);
        r.setPadding(px, py, px, py);
        r.setBackgroundColor(Ui.SURFACE);

        LinearLayout col = vbox(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, title, 14f, Ui.TEXT, false));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.text(c, sub, 11.5f, Ui.TEXT_DIM, false);
            s.setPadding(0, Ui.dp(c, 3), 0, 0);
            col.addView(s);
        }
        r.addView(col);

        if (value != null && value.length() > 0) {
            TextView v = Ui.text(c, value, 12.5f, Ui.TEXT_DIM, false);
            v.setPadding(Ui.dp(c, 10), 0, 0, 0);
            r.addView(v);
        }
        return r;
    }

    public static View rowDivider(Context c, int indentDp) {
        View v = new View(c);
        v.setBackgroundColor(Ui.BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 0.8f)));
        lp.leftMargin = Ui.dp(c, indentDp);
        v.setLayoutParams(lp);
        return v;
    }

    /** URL 行：等宽 + 小号 + 蓝色，溢出中间省略。 */
    public static TextView urlLine(Context c, String url) {
        TextView t = Ui.mono(c, url, 10.5f, Ui.ACCENT_2);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        return t;
    }

    public static void marginBottom(Context c, View v, int dp) {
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
        lp.bottomMargin = Ui.dp(c, dp);
        v.setLayoutParams(lp);
    }

    public static void marginTop(Context c, View v, int dp) {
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
        lp.topMargin = Ui.dp(c, dp);
        v.setLayoutParams(lp);
    }
}
