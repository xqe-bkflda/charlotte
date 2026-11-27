package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONObject;

/**
 * 酷狗音乐艺人搜索。
 *
 * <p>酷狗没有公开的「用户」搜索端点（/api/v3/search/user 全 404），只有 singer 与 song。
 * 只查 singer（可以当账号看），**不查歌曲** —— 搜人名出一堆歌单毫无意义，
 * 用户要的是"这个昵称在酷狗有没有号"，没有就明确说没找到。
 *
 * <p>mobilecdn 证书是自签/不匹配，需关闭校验。
 */
public class Kugou extends Platform {

    public Kugou() {
        super("kugou", "酷狗音乐", GROUP_MUSIC, "音乐", false, "只有艺人接口，无用户搜索");
    }

    @Override
    public String search(String keyword) throws Exception {
        String sUrl = "https://mobilecdn.kugou.com/api/v3/search/singer?format=json&keyword="
                + Http.enc(keyword) + "&page=1&pagesize=8";
        Http.Resp sr = Http.getInsecure(sUrl, Http.h("Referer", "https://www.kugou.com/"), null);
        org.json.JSONArray singers = null;
        if (sr.ok()) {
            try { singers = new JSONObject(sr.body).optJSONArray("data"); } catch (Throwable ignored) {}
        }
        int ns = singers == null ? 0 : singers.length();
        if (ns == 0) return "⚠ 未找到";

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ns; i++) {
            JSONObject o = singers.optJSONObject(i);
            if (o == null) continue;
            String nm = o.optString("singername", "");
            if (nm.length() == 0) continue;
            sb.append("• ").append(nm).append('\n')
              .append("   https://www.kugou.com/singer/")
              .append(o.optString("singerid")).append(".html\n");
        }
        return sb.length() == 0 ? "⚠ 未找到" : sb.toString();
    }
}
