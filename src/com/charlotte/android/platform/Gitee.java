package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Gitee 用户搜索 —— 国内代码托管，走公开 REST API。
 *
 * <p>GET gitee.com/api/v5/search/users?q=&per_page=10
 * 返回 [{id, login, name, url, avatar_url}]，无需 token（限速宽松）。
 */
public class Gitee extends Platform {

    public Gitee() {
        super("gitee", "Gitee", GROUP_OTHER, "其他平台", false,
                "api/v5/search/users，国内代码托管");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://gitee.com/api/v5/search/users?q=" + Http.enc(keyword) + "&per_page=10";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://gitee.com/",
                                           "Accept", "application/json"), null);
        if (r.code == 403 || r.code == 429)
            return "Gitee 触发限速，稍后再试。";
        if (!r.ok()) return "Gitee HTTP " + r.code;

        JSONArray arr = new JSONArray(r.body);
        if (arr.length() == 0) return "Gitee: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(arr.length()).append(" 个用户\n\n");
        for (int i = 0; i < arr.length() && i < 8; i++) {
            JSONObject u = arr.optJSONObject(i);
            if (u == null) continue;
            String login = u.optString("login");
            String name = u.optString("name");
            sb.append("• ").append(login);
            if (name.length() > 0 && !name.equals(login)) sb.append(" (").append(name).append(")");
            sb.append("\n   https://gitee.com/").append(login).append("\n");
        }
        return sb.toString();
    }
}
