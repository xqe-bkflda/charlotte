package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 掘金（juejin.cn）用户搜索。
 *
 * <p>GET api.juejin.cn/search_api/v1/search?query=&id_type=1&search_type=1&cursor=0&limit=10
 * id_type=1 / search_type=1 才是「用户」；只给 query 会返回 err_no:2 路由不存在。
 * 返回 data[].result_model.{user_name, user_id, description, follower_count}
 */
public class Juejin extends Platform {

    public Juejin() {
        super("juejin", "掘金", GROUP_FORUM, "论坛", false,
                "search_api/v1/search（id_type=1 才是用户）");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://api.juejin.cn/search_api/v1/search?query=" + Http.enc(keyword)
                   + "&id_type=1&cursor=0&limit=10&search_type=1&uuid=1";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://juejin.cn/",
                                           "Origin", "https://juejin.cn"), null);
        if (!r.ok()) return "掘金 HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        if (root.optInt("err_no", -1) != 0)
            return "掘金返回错误：" + root.optString("err_msg");

        JSONArray arr = root.optJSONArray("data");
        if (arr == null || arr.length() == 0)
            return "掘金: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(arr.length()).append(" 条结果\n\n");
        int shown = 0;
        for (int i = 0; i < arr.length() && shown < 8; i++) {
            JSONObject it = arr.optJSONObject(i);
            if (it == null) continue;
            JSONObject m = it.optJSONObject("result_model");
            if (m == null) continue;
            String name = m.optString("user_name");
            String uid = m.optString("user_id");
            if (name.length() == 0 || uid.length() == 0) continue;
            String desc = m.optString("description");
            int fans = m.optInt("follower_count", 0);
            sb.append("• ").append(name).append("  ·  ").append(fans).append(" 关注");
            if (desc.length() > 0) sb.append("\n   ").append(cut(desc, 44));
            sb.append("\n   https://juejin.cn/user/").append(uid).append("\n");
            shown++;
        }
        if (shown == 0) return "掘金: 未找到用户「" + keyword + "」";
        return sb.toString();
    }

    static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }
}
