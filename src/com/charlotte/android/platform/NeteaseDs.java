package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONObject;

/**
 * 网易大神 —— 精确昵称查主页（`inf.ds.163.com`）。
 *
 * <p>大神网页端**没有**搜索页（`ds.163.com/search` 一律返回「您访问到页面不存在_大神」，
 * bodyLen=0），App 的 `/search/user` 走 `inf.ds.163.com/v1/web/search/user`
 * 但要求 csrf（缺则 `{"code":804,"errmsg":"csrf参数验证异常"}`）。
 *
 * <p>实测可用的是**精确昵称**接口：
 * <pre>POST https://inf.ds.163.com/v1/web/user/getUserInfoByNick  {"nick":"半季秋辞灬"}
 * → {"result":{"user":{"uid":"5b4ca08cb89147f6e8e6f83a773b7cf3","nick":"半季秋辞灬",
 *                     "icon":"https://ok.166.net/...","intro":"","createTime":1655738986837}},
 *    "code":200,"errmsg":"OK"}</pre>
 * 昵称不存在时返回 `{"code":808,"errmsg":"目标不存在"}`。
 * 主页 URL 是 `https://m.ds.163.com/user/<uid>/`（uid 是 32 位 hex 内部 id，不是加密昵称）。
 * 注意：只做**精确匹配**（"老番茄"、"影之刃"、"网易" 之类都返回 808），不做模糊搜索。
 */
public class NeteaseDs extends Platform {

    private static final String API = "https://inf.ds.163.com/v1/web/user/getUserInfoByNick";

    public NeteaseDs() {
        super("ds163", "网易大神", GROUP_FORUM, "论坛", false,
              "精确昵称→主页（无搜索页）");
    }

    @Override
    public String search(String keyword) throws Exception {
        String body = "{\"nick\":" + JSONObject.quote(keyword) + "}";
        Http.Resp r = Http.postJson(API, body, Http.h(
                "User-Agent", "netease-gl/4.27.0 (Android)",
                "Referer", "https://ds.163.com/",
                "Origin", "https://ds.163.com"), null);
        if (!r.ok()) return "搜索异常：HTTP " + r.code;
        JSONObject o = new JSONObject(r.body);
        int code = o.optInt("code", -1);
        if (code == 808) return "⚠ 未找到";
        if (code != 200) {
            String msg = o.optString("errmsg", "");
            if (code == 804 && msg.contains("csrf"))
                return "⚠ 需 App 签名（/search/user 要 csrf，只支持精确昵称查询）";
            return "搜索异常：" + code + " " + msg;
        }
        JSONObject user = o.optJSONObject("result");
        if (user != null) user = user.optJSONObject("user");
        if (user == null) return "⚠ 未找到";

        String nick = user.optString("nick", keyword);
        String uid = user.optString("uid", "");
        String intro = user.optString("intro", "");
        long created = user.optLong("createTime", 0);

        StringBuilder sb = new StringBuilder();
        sb.append("账号存在\n");
        if (uid.length() > 0) sb.append("   https://m.ds.163.com/user/").append(uid).append("/\n");
        if (intro.length() > 0) sb.append("   ").append(intro).append('\n');
        if (created > 0) sb.append("   注册 ").append(created / 1000L / 86400L).append(" 天前\n");
        sb.append("   精确匹配：").append(nick);
        return sb.toString();
    }

    @Override
    public String hint() { return "只支持精确昵称（大神网页端无搜索页）"; }
}
