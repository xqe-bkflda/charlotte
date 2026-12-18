package com.sherlock.android.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * 卡片底板（类名保留，调用点不用改）。
 * Nova 风格：SURFACE 底 + 极淡描边 + 大圆角，不再搞"液态玻璃"那套发灰的半透明。
 */
public class GlassDrawable extends Drawable {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;

    private GlassDrawable(Context c, float radiusDp, int color) {
        this.radius = Ui.dp(c, radiusDp);
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        stroke.setColor(Ui.BORDER);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1);
    }

    public static GlassDrawable weak(Context c, float radiusDp) {
        return new GlassDrawable(c, radiusDp, Ui.SURFACE_2);
    }

    public static GlassDrawable normal(Context c, float radiusDp) {
        return new GlassDrawable(c, radiusDp, Ui.SURFACE);
    }

    public static GlassDrawable strong(Context c, float radiusDp) {
        return new GlassDrawable(c, radiusDp, Ui.SURFACE_3);
    }

    public static GlassDrawable accented(Context c, float radiusDp, int color) {
        GlassDrawable d = new GlassDrawable(c, radiusDp, Ui.SURFACE);
        d.stroke.setColor(color);
        return d;
    }

    @Override
    public void draw(Canvas canvas) {
        RectF r = getRect();
        canvas.drawRoundRect(r, radius, radius, fill);
        float inset = stroke.getStrokeWidth() / 2f;
        r.inset(inset, inset);
        canvas.drawRoundRect(r, radius - inset, radius - inset, stroke);
    }

    private RectF getRect() {
        android.graphics.Rect b = getBounds();
        rect.set(b.left, b.top, b.right, b.bottom);
        return rect;
    }

    @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); }
    @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
    }
    @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
}
