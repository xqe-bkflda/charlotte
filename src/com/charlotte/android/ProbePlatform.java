package com.charlotte.android;

import com.charlotte.android.net.Http;

/**
 * 由 {@link Probes.Rule} 驱动的通用平台 —— 照 maigret 的判定逻辑：
 * 请求一次，命中 absent 或状态码匹配 → 不存在；命中 present → 存在；否则按状态码 200 算存在。
 */
public class ProbePlatform extends Platform {

    private final Probes.Rule rule;

    public ProbePlatform(Probes.Rule r) {
        super(r.id, r.label, r.groupId, r.group, false, r.note);
        this.rule = r;
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = rule.tpl.replace("{kw}", Http.enc(keyword));
        Http.Resp resp = Http.get(url, Http.h("Referer", "https://" + hostOf(url) + "/"), null);

        String body = resp.body == null ? "" : resp.body;

        if (rule.absentCode != 0 && resp.code == rule.absentCode) {
            return "⚠ " + rule.label + ": 未找到用户「" + keyword + "」（HTTP " + resp.code + "）";
        }
        for (String a : rule.absent) {
            if (a.length() > 0 && body.contains(a)) {
                return "⚠ " + rule.label + ": 未找到用户「" + keyword + "」";
            }
        }
        boolean hit = rule.present.length == 0 ? resp.ok() : false;
        for (String p : rule.present) {
            if (p.length() > 0 && body.contains(p)) { hit = true; break; }
        }
        if (!hit) {
            return "⚠ " + rule.label + ": 未找到用户「" + keyword + "」（HTTP " + resp.code + "）";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("账号存在\n");
        sb.append(url).append('\n');
        String title = titleOf(body);
        if (title.length() > 0) sb.append("标题 ").append(title).append('\n');
        sb.append("HTTP ").append(resp.code).append(" · ").append(body.length()).append(" 字节");
        return sb.toString();
    }

    private static String hostOf(String url) {
        int i = url.indexOf("://");
        if (i < 0) return "";
        int j = url.indexOf('/', i + 3);
        return j < 0 ? url.substring(i + 3) : url.substring(i + 3, j);
    }

    private static String titleOf(String html) {
        int i = html.indexOf("<title");
        if (i < 0) return "";
        int a = html.indexOf('>', i);
        int b = html.indexOf("</title>", a);
        if (a < 0 || b < 0) return "";
        String t = html.substring(a + 1, b).trim().replaceAll("\\s+", " ");
        return t.length() > 60 ? t.substring(0, 60) + "…" : t;
    }
}
