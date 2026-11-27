package com.charlotte.android.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 底部导航：三页切换。
 *
 * <p>GitHub 移动端那种做法 —— 顶边 1px 分隔线，标签用文字，选中态只换颜色加粗，
 * 底下一条 2dp 主色短线。不做色块、不做图标，避免和内容抢注意力。
 */
public class BottomBar extends LinearLayout {

    public interface OnPick { void onPick(int index); }

    private static final String[] LABELS = { "搜索", "设置" };
    private final TextView[] items = new TextView[2];
    private final View[] lines = new View[2];
    private int current = 0;

    public BottomBar(Context c, OnPick pick) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(new BarBackground());
        setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 2));

        for (int i = 0; i < 2; i++) {
            final int idx = i;
            LinearLayout col = Widgets.vbox(c);
            LayoutParams clp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            col.setLayoutParams(clp);
            col.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView t = new TextView(c);
            t.setText(LABELS[i]);
            t.setTextSize(12.5f);
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 6));
            col.addView(t, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            View line = new View(c);
            LayoutParams llp = new LayoutParams(Ui.dp(c, 18), Ui.dp(c, 2));
            line.setLayoutParams(llp);
            col.addView(line);

            col.setClickable(true);
            col.setFocusable(true);
            col.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { pick.onPick(idx); }
            });
            items[i] = t;
            lines[i] = line;
            addView(col);
        }
        paint();
    }

    public void select(int i) { current = i; paint(); }

    public int current() { return current; }

    private void paint() {
        for (int i = 0; i < 2; i++) {
            boolean on = (i == current);
            items[i].setTextColor(on ? Ui.TEXT : Ui.TEXT_DIM);
            items[i].setTypeface(android.graphics.Typeface.DEFAULT,
                    on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            lines[i].setBackgroundColor(on ? Ui.ACCENT : 0x00000000);
        }
    }

    /** 底板：SURFACE 实色 + 顶边 1px BORDER。 */
    static class BarBackground extends Drawable {
        private final Paint p = new Paint();
        private final Paint line = new Paint();

        BarBackground() {
            p.setColor(Ui.SURFACE);
            line.setColor(Ui.BORDER);
        }

        @Override public void draw(Canvas cv) {
            android.graphics.Rect r = getBounds();
            cv.drawRect(r.left, r.top, r.right, r.bottom, p);
            cv.drawRect(r.left, r.top, r.right, r.top + 1, line);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }
}
