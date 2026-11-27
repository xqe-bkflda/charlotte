package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 米游社（miyoushe.com）用户搜索 —— 米哈游官方社区的昵称搜索。
 *
 * <p>GET bbs-api.miyoushe.com/user/api/searchUser?keyword=&size=
 * 无需登录，返回 retcode=0 + data.users[{uid,nickname,introduce,avatar_url}]。
 */
public class Miyoushe extends Platform {

    public Miyoushe() {
        super("miyoushe", "米游社", GROUP_FORUM, "论坛", false,
                "bbs-api/user/api/searchUser，原神/星铁/绝区零玩家昵称");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://bbs-api.miyoushe.com/user/api/searchUser?keyword="
                   + Http.enc(keyword) + "&size=10";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://www.miyoushe.com/",
                                           "Origin", "https://www.miyoushe.com"), null);
        if (!r.ok()) return "米游社 HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        if (root.optInt("retcode", -1) != 0)
            return "米游社返回错误：retcode=" + root.optInt("retcode")
                 + " " + root.optString("message");

        JSONObject data = root.optJSONObject("data");
        JSONArray users = data == null ? null : data.optJSONArray("users");
        if (users == null || users.length() == 0)
            return "米游社: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(users.length()).append(" 个用户\n\n");
        for (int i = 0; i < users.length() && i < 8; i++) {
            JSONObject u = users.optJSONObject(i);
            if (u == null) continue;
            String nick = u.optString("nickname");
            String uid = u.optString("uid");
            String intro = u.optString("introduce");
            sb.append("• ").append(nick).append("  ·  uid ").append(uid);
            if (intro.length() > 0 && !intro.equals("…"))
                sb.append("\n   ").append(cut(intro, 40));
            sb.append("\n   https://www.miyoushe.com/ys/accountCenter/postList?id=").append(uid).append("\n");
        }
        return sb.toString();
    }

    static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }
}
