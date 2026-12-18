package com.sherlock.android.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sherlock.android.Platform;
import com.sherlock.android.Progress;
import com.sherlock.android.Registry;

import java.util.List;

/**
 * 节点清单：每个平台一行（待查 / 扫描中 / 命中 / 未找到 / 失败）+ 顶部实时读数。
 * 细线分隔，无发光点，状态用文字颜色表达。
 */
public final class ProgressPanel extends LinearLayout {

    private final Context c;
    private TextView headline;
    private LinearLayout rows;
    private TextView empty;

    public ProgressPanel(Context c) {
        super(c);
        this.c = c;
        setOrientation(VERTICAL);

        headline = Ui.text(c, "", 13f, Ui.TEXT_2, false);
        headline.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 10));
        addView(headline);
        addView(Ui.hline(c, Ui.BORDER));

        empty = Ui.text(c, "", 12.5f, Ui.TEXT_DIM, false);
        empty.setPadding(0, Ui.dp(c, 11), 0, 0);
        addView(empty);

        rows = Widgets.vbox(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 4);
        rows.setLayoutParams(lp);
        addView(rows);
    }

    /** 按当前共享进度重画整张清单。 */
    public void refresh() {
        try { render(); } catch (Throwable ignored) {}
    }

    private void render() {
        if (rows == null) return;
        List<String> ids = Progress.ids();
        if (ids.isEmpty()) {
            headline.setText("");
            empty.setText("");
            rows.removeAllViews();
            return;
        }

        headline.setText("@" + Progress.keyword() + "  ·  " + Progress.done() + "/"
                + Progress.total() + " 已查  ·  " + Progress.hits() + " 命中  ·  "
                + Progress.failed() + " 失败");
        headline.setTextColor(Progress.hits() > 0 ? Ui.OK : Ui.TEXT_2);

        rows.removeAllViews();
        for (String id : ids) {
            Platform p = Registry.get(id);
            String label = p == null ? id : p.label;
            int st = Progress.stateOf(id);
            rows.addView(rowOf(label, st, Progress.noteOf(id)));
        }
    }

    /** 一行状态：平台名 + 右侧状态字，底部细线。 */
    private View rowOf(String label, int state, String note) {
        LinearLayout r = Widgets.vbox(c);
        r.setPadding(0, Ui.dp(c, 9), 0, Ui.dp(c, 9));

        LinearLayout line = Widgets.hbox(c);
        line.setGravity(Gravity.CENTER_VERTICAL);

        int mc;
        switch (state) {
            case Progress.RUNNING: mc = Ui.ACCENT; break;
            case Progress.HIT:     mc = Ui.OK; break;
            case Progress.FAILED:  mc = Ui.ERR; break;
            default:               mc = Ui.TEXT_FAINT; break;
        }
        View dot = new View(c);
        dot.setBackground(Ui.dot(mc, 6, c));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(c, 6), Ui.dp(c, 6));
        dlp.rightMargin = Ui.dp(c, 10);
        dot.setLayoutParams(dlp);
        line.addView(dot);

        TextView name = Ui.text(c, label, 13f,
                state == Progress.RUNNING ? Ui.TEXT : Ui.TEXT_2,
                state == Progress.RUNNING);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        String right;
        int rc;
        switch (state) {
            case Progress.RUNNING: right = "扫描中"; rc = Ui.ACCENT_2; break;
            case Progress.HIT:     right = "命中";   rc = Ui.OK; break;
            case Progress.FAILED:  right = clip(note); rc = Ui.ERR; break;
            case Progress.DONE:    right = "未找到"; rc = Ui.TEXT_FAINT; break;
            default:               right = "待查";   rc = Ui.TEXT_FAINT; break;
        }
        TextView rt = Ui.text(c, right, 11.5f, rc, false);
        rt.setMaxLines(1);
        rt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        rt.setPadding(Ui.dp(c, 8), 0, 0, 0);
        line.addView(rt);
        r.addView(line);
        r.addView(Ui.hline(c, Ui.BORDER));
        return r;
    }

    private static String clip(String s) {
        if (s == null || s.length() == 0) return "失败";
        String t = s.replace('\n', ' ').trim();
        return t.length() > 14 ? t.substring(0, 14) + "…" : t;
    }
}
