package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * bilibili 用户搜索。
 *
 * <p>Web 端 wbi 签名（api.bilibili.com/x/web-interface/wbi/search/type）：
 * 先从 /x/web-interface/nav 拿 img_key/sub_key，拼接后按固定 MIXIN 表取 32 位，
 * 参数按 key 排序 urlencode 后拼 wts 再 md5 得 w_rid。
 * 签名逻辑与网页端完全一致，纯 Java 实现无需第三方库。
 */
public class Bilibili extends Platform {

    private static final int[] MIXIN = {
        46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,27,43,5,49,33,9,42,19,29,28,
        14,39,12,38,41,13,37,48,7,16,24,55,40,61,26,17,0,1,60,51,30,4,22,25,54,21,
        56,59,6,63,57,62,11,36,20,34,44,52
    };

    private StringBuilder cookie = new StringBuilder();
    private String mixinKey;
    private long mixinAt;

    public Bilibili() {
        super("bilibili", "bilibili", GROUP_VIDEO, "短视频", false, "wbi 签名接口，无需登录");
    }

    private void ensureCookie() {
        if (cookie.length() > 0) return;
        Http.Resp r = Http.get("https://www.bilibili.com/", Http.h("Referer", "https://www.bilibili.com/"), null);
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : r.headers.entrySet()) {
            if (!"set-cookie".equals(e.getKey())) continue;
            String v = e.getValue();
            int sc = v.indexOf(';');
            sb.append(sc > 0 ? v.substring(0, sc) : v).append("; ");
        }
        cookie = sb;
    }

    private String key() throws Exception {
        if (mixinKey != null && System.currentTimeMillis() - mixinAt < 1800_000L) return mixinKey;
        ensureCookie();
        Http.Resp r = Http.get("https://api.bilibili.com/x/web-interface/nav",
                Http.h("Referer", "https://www.bilibili.com/"), cookie.toString());
        JSONObject d = new JSONObject(r.body).getJSONObject("data").getJSONObject("wbi_img");
        String img = part(d.getString("img_url"));
        String sub = part(d.getString("sub_url"));
        String raw = img + sub;
        StringBuilder sb = new StringBuilder();
        for (int idx : MIXIN) sb.append(raw.charAt(idx));
        mixinKey = sb.substring(0, 32);
        mixinAt = System.currentTimeMillis();
        return mixinKey;
    }

    private static String part(String url) {
        String f = url.substring(url.lastIndexOf('/') + 1);
        int dot = f.indexOf('.');
        return dot > 0 ? f.substring(0, dot) : f;
    }

    private static String clean(String v) {
        return v.replace("'", "").replace("!", "").replace("(", "").replace(")", "").replace("*", "");
    }

    @Override
    public String search(String keyword) throws Exception {
        String k = key();
        long wts = System.currentTimeMillis() / 1000;
        java.util.TreeMap<String, String> p = new java.util.TreeMap<String, String>();
        p.put("keyword", keyword);
        p.put("page", "1");
        p.put("page_size", "20");
        p.put("search_type", "bili_user");
        p.put("wts", String.valueOf(wts));

        StringBuilder q = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : p.entrySet()) {
            if (q.length() > 0) q.append('&');
            q.append(Http.enc(e.getKey())).append('=').append(Http.enc(clean(e.getValue())));
        }
        String wRid = md5(q.toString() + k);
        String url = "https://api.bilibili.com/x/web-interface/wbi/search/type?" + q + "&w_rid=" + wRid;

        ensureCookie();
        Http.Resp r = Http.get(url, Http.h("Referer", "https://search.bilibili.com/",
                "Origin", "https://search.bilibili.com"), cookie.toString());
        JSONObject root = new JSONObject(r.body);
        int code = root.optInt("code", -1);
        if (code != 0) return "bilibili 返回错误 code=" + code + " " + root.optString("message");
        JSONObject data = root.optJSONObject("data");
        if (data == null) return "bilibili 无数据";
        JSONArray arr = data.optJSONArray("result");
        if (arr == null || arr.length() == 0) return "bilibili: 未找到用户「" + keyword + "」";

        StringBuilder out = new StringBuilder();
        List<String> lines = new ArrayList<String>();
        for (int i = 0; i < arr.length() && i < 10; i++) {
            JSONObject u = arr.getJSONObject(i);
            String name = strip(u.optString("uname"));
            String mid = u.optString("mid");
            long fans = u.optLong("fans", 0);
            String sign = strip(u.optString("usign"));
            String url2 = "https://space.bilibili.com/" + mid;
            lines.add(name + " · " + fmt(fans) + " 粉" + (sign.isEmpty() ? "" : " · " + cut(sign, 34)) + "\n   " + url2);
        }
        out.append(lines.size()).append(" 个用户\n\n");
        for (String l : lines) out.append("• ").append(l).append("\n");
        return out.toString();
    }

    static String strip(String s) {
        return s == null ? "" : s.replaceAll("<[^>]+>", "").replace("&quot;", "\"").trim();
    }

    static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }

    static String fmt(long n) {
        if (n >= 100_000_000L) return String.format(java.util.Locale.US, "%.1f亿", n / 1e8);
        if (n >= 10_000L) return String.format(java.util.Locale.US, "%.1f万", n / 1e4);
        return String.valueOf(n);
    }

    static String md5(String s) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
        byte[] d = md.digest(s.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b & 0xff));
        return sb.toString();
    }
}
