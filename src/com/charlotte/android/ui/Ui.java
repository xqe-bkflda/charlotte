package com.charlotte.android.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/**
 * 设计系统：颜色 / 字号 / 形状。
 *
 * <p>取 GitHub 深色主题的配色（全世界最被认可的「工具类深色界面」），
 * 只保留一套灰阶 + 一个主色 + 三个语义色，不搞渐变和花活。
 *
 * <p>排版原则：正文全用无衬线（系统字体），**只有 URL 和诊断信息用等宽**。
 * 上一版把所有文字都设成等宽，看起来像 1990 年的终端，这是被吐槽的主因。
 */
public final class Ui {

    // ── 底色（GitHub dark）
    public static final int BG         = 0xFF0D1117;
    public static final int SURFACE    = 0xFF161B22;
    public static final int SURFACE_2  = 0xFF1C2128;
    public static final int SURFACE_3  = 0xFF21262D;
    public static final int BORDER     = 0xFF30363D;
    public static final int BORDER_2   = 0xFF3D444D;

    // ── 文字
    public static final int TEXT       = 0xFFE6EDF3;
    public static final int TEXT_2     = 0xFFC9D1D9;
    public static final int TEXT_DIM   = 0xFF8B949E;
    public static final int TEXT_FAINT = 0xFF6E7681;

    // ── 语义色
    public static final int ACCENT     = 0xFF2F81F7;
    public static final int ACCENT_2   = 0xFF58A6FF;
    public static final int ACCENT_DK  = 0xFF1F6FEB;
    public static final int OK         = 0xFF3FB950;
    public static final int WARN       = 0xFFD29922;
    public static final int ERR        = 0xFFF85149;
    public static final int ON_ACCENT  = 0xFFFFFFFF;

    // ── 兼容旧字段（GlassDrawable 里还在用）
    public static final int GLASS_WEAK   = 0xFF161B22;
    public static final int GLASS        = 0xFF161B22;
    public static final int GLASS_STRONG = 0xFF1C2128;
    public static final int GLASS_STROKE = 0xFF30363D;
    public static final int GLASS_LINE   = 0xFF30363D;

    /** 平台品牌色（头像圆点底色）。 */
    public static final int[] BRAND = {
        0xFFE4405F, 0xFFFF6600, 0xFFFF2442, 0xFFFB7299, 0xFFFF7A00, 0xFFFD4C5C,
        0xFFC20C0C, 0xFF31C27C, 0xFFE60026, 0xFF00C8FF,
        0xFF2A6BE4, 0xFF66CCFF, 0xFF1E80FF, 0xFFD29922,
        0xFF57606A, 0xFFC71D23,
    };

    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroked(int color, int stroke, float radiusDp, Context c) {
        GradientDrawable d = round(color, radiusDp, c);
        d.setStroke(Math.max(1, dp(c, 1)), stroke);
        return d;
    }

    public static GradientDrawable dot(int color, int sizeDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setSize(dp(c, sizeDp), dp(c, sizeDp));
        return d;
    }

    /** 卡片底的按下反馈（描边卡片 + 极轻水波）。 */
    public static Drawable glassPress(Context c, float radiusDp) {
        GradientDrawable base = roundStroked(SURFACE, BORDER, radiusDp, c);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                GradientDrawable mask = round(0xFFFFFFFF, radiusDp, c);
                return new RippleDrawable(ColorStateList.valueOf(0x1FFFFFFF), base, mask);
            } catch (Throwable ignored) {}
        }
        return base;
    }

    /** 主按钮：实心蓝，按下变深。 */
    public static Drawable accentPress(Context c, float radiusDp) {
        GradientDrawable base = round(ACCENT_DK, radiusDp, c);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                GradientDrawable mask = round(0xFFFFFFFF, radiusDp, c);
                return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), base, mask);
            } catch (Throwable ignored) {}
        }
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] { android.R.attr.state_pressed },
                round(blend(ACCENT_DK, 0xFFFFFFFF, 0.15f), radiusDp, c));
        s.addState(new int[] {}, base);
        return s;
    }

    public static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return Color.rgb(r, g, bl);
    }

    /** 正文：无衬线。 */
    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 等宽：只给 URL / 诊断信息用。 */
    public static TextView mono(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, dp(c, hDp)));
        return v;
    }

    public static View hline(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(c, 0.8f))));
        return v;
    }
}
