package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 网易云音乐用户搜索。
 *
 * <p>走 web 端 cloudsearch 接口，type=1002 为用户。无需登录、无签名。
 * 老接口 /api/search/get/web 已废（返回 code=400），必须用 cloudsearch。
 */
public class Netease extends Platform {

    public Netease() {
        super("netease", "网易云音乐", GROUP_MUSIC, "音乐", false, "cloudsearch type=1002，无需登录");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://music.163.com/api/cloudsearch/pc?s=" + Http.enc(keyword)
                + "&type=1002&limit=10&offset=0";
        Http.Resp r = Http.postForm(url, "",
                Http.h("Referer", "https://music.163.com/", "Cookie", "appver=8.7.01; os=android"),
                null);
        if (!r.ok()) return "网易云 HTTP " + r.code;
        JSONObject root = new JSONObject(r.body);
        JSONObject result = root.optJSONObject("result");
        if (result == null) return "网易云无结果";
        JSONArray users = result.optJSONArray("userprofiles");
        int total = result.optInt("userprofileCount", 0);
        if (users == null || users.length() == 0) return "网易云音乐: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(users.length()).append(" 个用户");
        if (total > 0) sb.append("（共 ").append(total).append("）");
        sb.append("\n\n");
        for (int i = 0; i < users.length() && i < 10; i++) {
            JSONObject u = users.getJSONObject(i);
            String nick = u.optString("nickname");
            String uid = u.optString("userId");
            String sig = u.optString("signature");
            sb.append("• ").append(nick);
            if (!sig.isEmpty()) sb.append(" — ").append(sig.length() > 30 ? sig.substring(0, 30) + "…" : sig);
            sb.append("\n   https://music.163.com/#/user/home?id=").append(uid).append("\n");
        }
        return sb.toString();
    }
}
