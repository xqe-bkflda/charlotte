package com.sherlock.android.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 底部导航：纸面底 + 顶部细线；两枚文字 tab，选中项墨色加粗 + 下方短朱砂线。
 */
public class BottomBar extends LinearLayout {

    public interface OnPick { void onPick(int index); }

    private static final String[] LABELS = { "扫描", "设置" };
    private final TextView[] items = new TextView[2];
    private final View[] indicators = new View[2];
    private int current = 0;

    public BottomBar(Context c, OnPick pick) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(new BarBackground());
        setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);

        for (int i = 0; i < 2; i++) {
            final int idx = i;
            LinearLayout slot = new LinearLayout(c);
            slot.setOrientation(VERTICAL);
            slot.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.setLayoutParams(new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            slot.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 10));
            slot.setClickable(true);
            slot.setFocusable(true);
            slot.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { pick.onPick(idx); }
            });

            TextView t = Ui.text(c, LABELS[i], 14f, Ui.TEXT_DIM, false);
            t.setGravity(Gravity.CENTER);
            items[i] = t;
            slot.addView(t);

            View ind = new View(c);
            ind.setBackground(Ui.round(Ui.ACCENT, 2, c));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    Ui.dp(c, 18), Ui.dp(c, 2));
            ilp.topMargin = Ui.dp(c, 8);
            ind.setLayoutParams(ilp);
            indicators[i] = ind;
            slot.addView(ind);
            addView(slot);
        }
        paint();
    }

    public void select(int i) { current = i; paint(); }
    public int current() { return current; }

    private void paint() {
        for (int i = 0; i < 2; i++) {
            boolean on = (i == current);
            items[i].setTextColor(on ? Ui.TEXT : Ui.TEXT_DIM);
            items[i].setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            indicators[i].setVisibility(on ? VISIBLE : INVISIBLE);
        }
    }

    /** 底板：BG_DEEP + 顶部 1px 细线。 */
    static class BarBackground extends Drawable {
        private final Paint p = new Paint();
        private final Paint line = new Paint();

        BarBackground() {
            p.setColor(Ui.BG_DEEP);
            line.setColor(Ui.BORDER);
        }

        @Override public void draw(Canvas cv) {
            android.graphics.Rect r = getBounds();
            cv.drawRect(r.left, r.top, r.right, r.bottom, p);
            cv.drawRect(r.left, r.top, r.right, r.top + 1, line);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); line.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) {
            p.setColorFilter(f); line.setColorFilter(f);
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }
}
