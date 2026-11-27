package com.charlotte.android;

import java.util.ArrayList;
import java.util.List;

/**
 * 把直连平台返回的纯文本解析成 {@link Hit} 列表。
 *
 * <p>直连平台（网易云 / QQ音乐 / 掘金 / 贴吧 / 今日头条 / GitHub …）的
 * {@code search()} 返回的是人读的文本，格式各家略不同但骨架一致：
 *
 * <pre>
 * N 个用户 / N 条结果          ← 首行统计，丢掉
 *
 * • 昵称                       ← 条目标记
 *   说明 · 数据                 ← 缩进的详情
 *   https://...                ← 缩进的链接
 * </pre>
 *
 * <p>解析出来之后 UI 就能用统一的卡片渲染，不再是一坨等宽文字 ——
 * 这是「界面丑」的主要来源（一个平台 5 条结果挤在一个黑框里）。
 */
public final class TextHits {

    private TextHits() {}

    /** 解析。解析不出来就返回空列表，调用方退回原始文本展示。 */
    public static List<Hit> parse(String raw, String site) {
        List<Hit> out = new ArrayList<Hit>();
        if (raw == null) return out;
        String[] lines = raw.split("\n");

        Hit cur = null;
        StringBuilder detail = null;
        boolean sawBullet = false;

        for (String one : lines) {
            String line = one.replace("\r", "");
            String t = line.trim();
            if (t.length() == 0) { continue; }

            boolean bullet = t.startsWith("•") || t.startsWith("- ") || t.startsWith("* ");
            boolean indented = line.startsWith("  ") || line.startsWith("\t");

            if (bullet) {
                sawBullet = true;
                if (cur != null) flush(cur, detail, out);
                cur = new Hit();
                cur.name = t.substring(1).trim();
                detail = new StringBuilder();
                continue;
            }

            if (cur == null) continue;   // 还没进入第一条，跳过表头

            if (indented && t.startsWith("http")) {
                cur.url = t;
                continue;
            }
            if (!indented) {
                // 没缩进又不是条目 —— 可能是平台换了格式的名字行
                continue;
            }
            if (detail == null) detail = new StringBuilder();
            if (detail.length() > 0) detail.append(" · ");
            detail.append(t);
        }
        if (cur != null) flush(cur, detail, out);

        // 一条都没识别到（格式不标准）→ 返回空，让调用方显示原文
        if (!sawBullet) return new ArrayList<Hit>();
        return out;
    }

    private static void flush(Hit h, StringBuilder detail, List<Hit> out) {
        if (h.name == null || h.name.length() == 0) return;
        // 「昵称 — 简介」这种把破折号后面拆到 desc
        int dash = h.name.indexOf(" — ");
        if (dash > 0) {
            h.desc = h.name.substring(dash + 3).trim();
            h.name = h.name.substring(0, dash).trim();
        }
        // 直连平台的条目行常写成「昵称 · uid N · 粉丝 N」——
        // 只把昵称留在标题，其余塞进 meta，否则标题行会被数据挤爆。
        String raw = h.name;
        int sep = raw.indexOf(" · ");
        if (sep > 0) {
            h.name = raw.substring(0, sep).trim();
            StringBuilder mb = new StringBuilder();
            for (String part : raw.substring(sep + 3).split(" · ")) {
                String q = part.trim();
                if (q.length() == 0) continue;
                if (mb.length() > 0) mb.append(" · ");
                mb.append(q);
            }
            if (mb.length() > 0) {
                if (h.meta == null || h.meta.length() == 0) h.meta = mb.toString();
                else h.meta = h.meta + " · " + mb;
            }
        }
        if (detail != null) {
            String d = detail.toString();
            if (d.length() > 0) {
                if (h.desc == null || h.desc.length() == 0) h.desc = d;
                else h.desc = h.desc + " · " + d;
            }
        }
        if (h.desc == null) h.desc = "";
        if (h.name.length() > 0 && out.size() < 30) out.add(h);
    }
}
