package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * GitHub 用户搜索 —— 走官方 REST API（github.com 网页在本机被 TLS 阻断，API 可达）。
 *
 * <p>GET /search/users?q=<kw>  再对前几名 GET /users/{login} 补全 followers/repos/bio。
 * 未认证限速 10 次/分钟，所以补全只做前 3 个。
 *
 * <p>v2.0 起不再提供 Token 输入（设置页已移除），一律匿名请求。
 */
public class Github extends Platform {

    public Github() {
        super("github", "GitHub", GROUP_OTHER, "其他平台", false,
                "REST API，匿名 10 次/分");
    }

    private static java.util.Map<String, String> headers() {
        return Http.h("Accept", "application/vnd.github+json",
                "X-GitHub-Api-Version", "2022-11-28");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://api.github.com/search/users?q=" + Http.enc(keyword) + "&per_page=10";
        Http.Resp r = Http.get(url, headers(), null);
        if (r.code == 403 || r.code == 429)
            return "GitHub 触发限速（匿名 10 次/分钟）。稍后再试。";
        if (!r.ok()) return "GitHub HTTP " + r.code + " " + r.body;
        JSONObject root = new JSONObject(r.body);
        int total = root.optInt("total_count", 0);
        JSONArray items = root.optJSONArray("items");
        if (items == null || items.length() == 0)
            return "GitHub: 未找到用户「" + keyword + "」（total_count=0）";

        StringBuilder sb = new StringBuilder();
        sb.append(total).append(" 个匹配，显示前 ").append(Math.min(items.length(), 6)).append(" 个\n\n");
        int enrich = Math.min(items.length(), 3);
        for (int i = 0; i < items.length() && i < 6; i++) {
            JSONObject u = items.getJSONObject(i);
            String login = u.optString("login");
            sb.append("• ").append(login);
            if (i < enrich) {
                Http.Resp d = Http.get("https://api.github.com/users/" + Http.enc(login), headers(), null);
                if (d.ok()) {
                    JSONObject p = new JSONObject(d.body);
                    String name = p.optString("name");
                    String bio = p.optString("bio");
                    if (!name.isEmpty() && !name.equals(login)) sb.append(" (").append(name).append(")");
                    sb.append("\n   ").append(p.optInt("followers", 0)).append(" followers · ")
                      .append(p.optInt("public_repos", 0)).append(" repos");
                    if (!bio.isEmpty()) sb.append(" · ").append(bio.length() > 40 ? bio.substring(0, 40) + "…" : bio);
                }
            }
            sb.append("\n   https://github.com/").append(login).append("\n");
        }
        return sb.toString();
    }
}
