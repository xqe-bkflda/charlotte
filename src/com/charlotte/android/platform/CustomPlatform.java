package com.charlotte.android.platform;

import com.charlotte.android.CustomSites;
import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

/**
 * 一条用户自定义的搜索源，包装成普通的 {@link Platform}。
 *
 * <p>这样它就能和内置平台一样进 {@code Registry}、被勾选开关、
 * 参与直连并发搜索 —— 不需要为「自定义」再写一套调度。
 *
 * <p>判定沿用 sherlock 的思路：拉一次页面，
 * 404/410 或命中「不存在」痕迹就算没有，2xx 且正文够长就算有。
 */
public class CustomPlatform extends Platform {

    private final CustomSites.Site site;

    public CustomPlatform(CustomSites.Site s) {
        super("custom:" + s.name, s.name, GROUP_OTHER, "自定义",
              false, s.url);
        this.site = s;
    }

    public CustomSites.Site site() { return site; }

    @Override
    public String search(String keyword) throws Exception {
        String url = CustomSites.buildUrl(site.url, keyword);
        Http.Resp r = Http.getHtml(url, Http.h("Referer", url), null);
        if (r.code == 0) return "⚠ " + label + ": 连不上（" + url + "）";
        if (r.code == 404 || r.code == 410) return "⚠ " + label + ": 未找到用户「" + keyword + "」";
        if (r.code < 200 || r.code >= 400) return "⚠ " + label + ": HTTP " + r.code;

        String body = r.body == null ? "" : r.body;
        String lower = body.toLowerCase(java.util.Locale.ROOT);
        String[] absent = {
            "404", "not found", "page not found", "user not found",
            "用户不存在", "页面不存在", "该用户不存在", "找不到"
        };
        for (String a : absent) {
            if (lower.contains(a)) return "⚠ " + label + ": 未找到用户「" + keyword + "」";
        }
        if (body.length() < 500) return "⚠ " + label + ": 未找到用户「" + keyword + "」";

        // 抓个标题当结果，链接就是主页
        String title = keyword;
        int ts = lower.indexOf("<title>");
        if (ts >= 0) {
            int te = lower.indexOf("</title>", ts);
            if (te > ts) {
                String t = body.substring(ts + 7, Math.min(te, ts + 120)).trim();
                if (t.length() > 0) title = t;
            }
        }
        return "• " + title + "\n   " + label + " 命中\n   " + url;
    }
}
