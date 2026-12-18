package com.sherlock.android.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Design system v5 — 「名录 / Directory」。
 *
 * <p>从「深空 HUD」彻底转向纸面编辑风格：暖纸底、墨色正文、单一朱砂强调色，
 * 衬线大标题 + 无衬线正文 + 表格数字；去掉网格、角标、发光、等宽仪表字。
 * 层级靠字号、留白和细线，不靠装饰。
 */
public final class Ui {

    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_AUTO = "auto";

    private static String mode = THEME_LIGHT;

    // ── 浅色（纸）默认
    public static int BG          = 0xFFF6F3EC;
    public static int BG_DEEP     = 0xFFEFEBE1;
    public static int SURFACE     = 0xFFFCFAF5;
    public static int SURFACE_2   = 0xFFF1EDE3;
    public static int SURFACE_3   = 0xFFE7E1D4;
    public static int BORDER      = 0xFFDDD6C7;
    public static int BORDER_2    = 0xFFC6BDAB;

    public static int TEXT        = 0xFF1C1A17;
    public static int TEXT_2      = 0xFF4A453D;
    public static int TEXT_DIM    = 0xFF7D766A;
    public static int TEXT_FAINT  = 0xFFA39B8C;

    public static int ACCENT      = 0xFFB03A2E;
    public static int ACCENT_2    = 0xFF8E2B21;
    public static int ACCENT_DK   = 0xFF7A231A;
    public static int PINK        = 0xFFB03A2E;
    public static int OK          = 0xFF2F6B45;
    public static int WARN        = 0xFF8A6116;
    public static int ERR         = 0xFFA32A1F;
    public static int ON_ACCENT   = 0xFFFBF7EF;
    public static int GLOW        = 0x00000000;
    public static int SHADOW      = 0x00000000;

    // ── 兼容旧字段
    public static int GLASS_WEAK   = SURFACE_2;
    public static int GLASS        = BG;
    public static int GLASS_STRONG = SURFACE_3;
    public static int GLASS_STROKE = BORDER;
    public static int GLASS_LINE   = BORDER;

    /** 平台品牌色（保留给 HitCard.brandOf 用，界面里不直接铺色块）。 */
    public static final int[] BRAND = {
        0xFFFE2C55, 0xFFFF6600, 0xFFFB7299, 0xFFE6162D, 0xFF2E963D, 0xFF0084FF,
        0xFF12B7F5, 0xFF1BA5E0, 0xFFFF7A00, 0xFFF04142, 0xFFC20C0C, 0xFF8B5CF6,
        0xFF00C8FF, 0xFF2A6BE4, 0xFF2DD4F5, 0xFFFBBF24,
    };

    private Ui() {}

    // ═══════════════════════ 主题 ═══════════════════════

    public static synchronized void applyTheme(Context c, String m) {
        String want = m == null ? THEME_AUTO : m;
        if (THEME_AUTO.equals(want)) {
            boolean night = false;
            try {
                int ui = c.getResources().getConfiguration().uiMode
                        & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
                night = ui == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            } catch (Throwable ignored) {}
            want = night ? THEME_DARK : THEME_LIGHT;
        }
        mode = THEME_LIGHT.equals(want) ? THEME_LIGHT : THEME_DARK;
        if (THEME_LIGHT.equals(mode)) {
            BG        = 0xFFF6F3EC;
            BG_DEEP   = 0xFFEFEBE1;
            SURFACE   = 0xFFFCFAF5;
            SURFACE_2 = 0xFFF1EDE3;
            SURFACE_3 = 0xFFE7E1D4;
            BORDER    = 0xFFDDD6C7;
            BORDER_2  = 0xFFC6BDAB;
            TEXT      = 0xFF1C1A17;
            TEXT_2    = 0xFF4A453D;
            TEXT_DIM  = 0xFF7D766A;
            TEXT_FAINT= 0xFFA39B8C;
            ACCENT    = 0xFFB03A2E;
            ACCENT_2  = 0xFF8E2B21;
            ACCENT_DK = 0xFF7A231A;
            PINK      = 0xFFB03A2E;
            OK        = 0xFF2F6B45;
            WARN      = 0xFF8A6116;
            ERR       = 0xFFA32A1F;
            ON_ACCENT = 0xFFFBF7EF;
        } else {
            BG        = 0xFF161412;
            BG_DEEP   = 0xFF100F0D;
            SURFACE   = 0xFF1E1B18;
            SURFACE_2 = 0xFF262220;
            SURFACE_3 = 0xFF2F2A26;
            BORDER    = 0xFF35302B;
            BORDER_2  = 0xFF4A433C;
            TEXT      = 0xFFF0EBE1;
            TEXT_2    = 0xFFC2BAAE;
            TEXT_DIM  = 0xFF8D8578;
            TEXT_FAINT= 0xFF625B51;
            ACCENT    = 0xFFD9694A;
            ACCENT_2  = 0xFFE88A6E;
            ACCENT_DK = 0xFFB5533A;
            PINK      = 0xFFD9694A;
            OK        = 0xFF7DB38C;
            WARN      = 0xFFD6A24A;
            ERR       = 0xFFE0705A;
            ON_ACCENT = 0xFF1A0F0B;
        }
        GLOW = 0x00000000;
        SHADOW = 0x00000000;
        GLASS_WEAK   = SURFACE_2;
        GLASS        = BG;
        GLASS_STRONG = SURFACE_3;
        GLASS_STROKE = BORDER;
        GLASS_LINE   = BORDER;
    }

    /** 兼容旧调用。 */
    public static void bindMetrics(Context c) { /* no-op */ }

    public static String mode() { return mode; }
    public static boolean isLight() { return THEME_LIGHT.equals(mode); }

    public static void applyWindow(Activity a) {
        if (a == null) return;
        try {
            Window w = a.getWindow();
            if (w == null) return;
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                w.setStatusBarColor(BG);
                w.setNavigationBarColor(BG);
            }
            w.setBackgroundDrawable(new ColorDrawable(BG));
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                int flags = w.getDecorView().getSystemUiVisibility();
                if (isLight()) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (android.os.Build.VERSION.SDK_INT >= 26)
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (android.os.Build.VERSION.SDK_INT >= 26)
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                w.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    // ═══════════════════════ 字体 ═══════════════════════

    /** 兼容旧签名；不再使用等宽仪表字，返回系统无衬线。 */
    public static Typeface mono(Context c) {
        return Typeface.DEFAULT;
    }

    public static Typeface serif(Context c, boolean bold) {
        return Typeface.create(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    // ═══════════════════════ 形状 ═══════════════════════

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

    public static GradientDrawable accentGradient(Context c, float radiusDp) {
        return round(ACCENT, radiusDp, c);
    }

    public static GradientDrawable heroGradient(Context c, float radiusDp) {
        return round(SURFACE, radiusDp, c);
    }

    public static Drawable cardBg(Context c, float radiusDp) {
        GradientDrawable d = round(SURFACE, radiusDp, c);
        d.setStroke(Math.max(1, dp(c, 1)), BORDER);
        return d;
    }

    public static Drawable accentPress(Context c, float radiusDp) {
        Drawable base = round(ACCENT, radiusDp, c);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                GradientDrawable mask = round(0xFFFFFFFF, radiusDp, c);
                int ripple = isLight() ? 0x33FFFFFF : 0x33FFFFFF;
                return new RippleDrawable(ColorStateList.valueOf(ripple), base, mask);
            } catch (Throwable ignored) {}
        }
        return base;
    }

    public static Drawable glassPress(Context c, float radiusDp) {
        Drawable base = roundStroked(SURFACE_2, BORDER, radiusDp, c);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                GradientDrawable mask = round(0xFFFFFFFF, radiusDp, c);
                return new RippleDrawable(ColorStateList.valueOf(
                        isLight() ? 0x14000000 : 0x22FFFFFF), base, mask);
            } catch (Throwable ignored) {}
        }
        return base;
    }

    public static Drawable ghostPress(Context c, float radiusDp) {
        GradientDrawable base = roundStroked(SURFACE, BORDER_2, radiusDp, c);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                GradientDrawable mask = round(0xFFFFFFFF, radiusDp, c);
                return new RippleDrawable(ColorStateList.valueOf(
                        isLight() ? 0x14000000 : 0x22FFFFFF), base, mask);
            } catch (Throwable ignored) {}
        }
        return base;
    }

    /** 纯色圆角按钮底（无光晕）。 */
    public static Drawable glowButton(int color, float radiusDp, Context c) {
        return round(color, radiusDp, c);
    }

    /** 面板底：SURFACE + 1px 描边 + 圆角。 */
    public static Drawable hudCardBg(Context c) {
        return cardBg(c, 12);
    }

    /** 兼容旧调用：不再画角标。 */
    public static Drawable cornerFrame(int color, Context c) {
        return new ColorDrawable(0x00000000);
    }

    /** 纸面底：纯色（不再画网格）。 */
    public static Drawable gridBackground(Context c) {
        return new ColorDrawable(BG);
    }

    /** 细分隔线。 */
    public static View hudRule(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color == 0 ? BORDER : color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    public static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    public static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return Color.rgb((int) (ar + (br - ar) * t), (int) (ag + (bg - ag) * t),
                (int) (ab + (bb - ab) * t));
    }

    // ═══════════════════════ 文字 ═══════════════════════

    /** 正文：系统无衬线。 */
    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 标题：衬线。 */
    public static TextView serifText(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(serif(c, bold));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 兼容旧签名：改为无衬线 + 表格数字（tnum），不再用等宽仪表字。 */
    public static TextView mono(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT);
        t.setFontFeatureSettings("tnum");
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView num(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color, true);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    /** 大号读数：衬线数字。 */
    public static TextView bigNum(Context c, String s, float sp, int color) {
        TextView t = serifText(c, s, sp, color, true);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    /** 小标签：无衬线，略加字距，不再强制大写。 */
    public static TextView kicker(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color, true);
        t.setLetterSpacing(0.06f);
        return t;
    }

    public static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, hDp)));
        return v;
    }

    public static View hline(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color == 0 ? BORDER : color);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    public static View vline(Context c, int hDp) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                Math.max(1, dp(c, 1)), dp(c, hDp)));
        return v;
    }

    public static View accentBar(Context c, int color, int hDp) {
        View v = new View(c);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 3), dp(c, hDp)));
        return v;
    }

    // ═══════════════════════ 兼容旧类 ═══════════════════════

    /** 兼容旧调用：透明。 */
    public static class CornerDrawable extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public CornerDrawable(int color, int arm, int thick) {
            p.setColor(0x00000000);
        }
        @Override public void draw(Canvas cv) {}
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSPARENT; }
    }

    /** 兼容旧调用：纯色底。 */
    public static class GridDrawable extends Drawable {
        private final Paint fill = new Paint();
        public GridDrawable(int bg, int gridColor, int smallStep, int bigStep,
                            int margin, int arm) {
            fill.setColor(bg);
        }
        @Override public void draw(Canvas cv) {
            Rect r = getBounds();
            cv.drawRect(r.left, r.top, r.right, r.bottom, fill);
        }
        @Override public void setAlpha(int a) { fill.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { fill.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
