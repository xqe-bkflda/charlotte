package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 百度贴吧用户搜索。
 *
 * <p>接口：tieba.baidu.com/mo/q/search/user?word=&pn=
 * 返回 exactMatch（精确昵称）+ fuzzyMatch（模糊），无需登录。
 * 老版 home/main?un= 已被 403 挡（风控），不要用。
 */
public class Tieba extends Platform {

    public Tieba() {
        super("tieba", "百度贴吧", GROUP_FORUM, "论坛", false, "mo/q/search/user，返回 exact+fuzzy");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://tieba.baidu.com/mo/q/search/user?word=" + Http.enc(keyword) + "&pn=0";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://tieba.baidu.com/"), null);
        if (!r.ok()) return "贴吧 HTTP " + r.code;
        JSONObject root = new JSONObject(r.body);
        if (root.optInt("no", -1) != 0) return "贴吧返回错误: " + root.optString("error");
        JSONObject data = root.optJSONObject("data");
        if (data == null) return "贴吧无数据";

        JSONArray exact = data.optJSONArray("exactMatch");
        JSONArray fuzzy = data.optJSONArray("fuzzyMatch");
        int nExact = exact == null ? 0 : exact.length();
        int nFuzzy = fuzzy == null ? 0 : fuzzy.length();
        if (nExact == 0 && nFuzzy == 0) return "百度贴吧: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append("精确 ").append(nExact).append(" · 模糊 ").append(nFuzzy).append("\n\n");
        if (nExact > 0) {
            sb.append("【精确匹配】\n");
            appendUsers(sb, exact, 5);
        }
        if (nFuzzy > 0) {
            sb.append(nExact > 0 ? "\n【模糊匹配】\n" : "");
            appendUsers(sb, fuzzy, 6);
        }
        return sb.toString();
    }

    private void appendUsers(StringBuilder sb, JSONArray arr, int limit) {
        for (int i = 0; i < arr.length() && i < limit; i++) {
            JSONObject u = arr.optJSONObject(i);
            if (u == null) continue;
            String nick = u.optString("show_nickname", u.optString("user_nickname"));
            String name = u.optString("name");
            String enc = u.optString("encry_uid");
            String intro = u.optString("intro");
            sb.append("• ").append(nick);
            if (!name.isEmpty() && !name.equals(nick)) sb.append(" (@").append(name).append(")");
            if (!intro.isEmpty()) sb.append(" — ").append(intro.length() > 22 ? intro.substring(0, 22) + "…" : intro);
            sb.append("\n   https://tieba.baidu.com/home/main?un=").append(Http.enc(name)).append("&id=").append(enc).append("\n");
        }
    }
}
