package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 斗鱼主播搜索。
 *
 * <p>GET www.douyu.com/japi/search/api/searchUser?kw=&page=&pageSize=
 * 返回 data.relateUser[].anchorInfo.{nickName, rid, fansCount, cateName, avatar}
 * 无需登录。
 */
public class Douyu extends Platform {

    public Douyu() {
        super("douyu", "斗鱼", GROUP_VIDEO, "短视频", false,
                "japi/search/api/searchUser，按主播昵称搜");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://www.douyu.com/japi/search/api/searchUser?kw="
                   + Http.enc(keyword) + "&page=1&pageSize=10";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://www.douyu.com/"), null);
        if (!r.ok()) return "斗鱼 HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        JSONObject data = root.optJSONObject("data");
        JSONArray arr = data == null ? null : data.optJSONArray("relateUser");
        if (arr == null || arr.length() == 0)
            return "斗鱼: 未找到主播「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(arr.length()).append(" 个主播\n\n");
        for (int i = 0; i < arr.length() && i < 8; i++) {
            JSONObject it = arr.optJSONObject(i);
            if (it == null) continue;
            JSONObject a = it.optJSONObject("anchorInfo");
            if (a == null) continue;
            String nick = a.optString("nickName");
            String rid = a.optString("rid");
            long fans = a.optLong("fansCount", 0);
            String cate = a.optString("cateName");
            sb.append("• ").append(nick);
            if (fans > 0) sb.append("  ·  ").append(fmt(fans)).append(" 关注");
            if (cate.length() > 0) sb.append("  ·  ").append(cate);
            sb.append("\n   https://www.douyu.com/").append(rid).append("\n");
        }
        return sb.toString();
    }

    static String fmt(long n) {
        if (n >= 10_000L) return String.format(java.util.Locale.US, "%.1f万", n / 1e4);
        return String.valueOf(n);
    }
}
