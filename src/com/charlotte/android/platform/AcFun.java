package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * AcFun（acfun.cn）UP 主搜索 —— 无需登录、无需签名。
 *
 * <p>GET www.acfun.cn/rest/pc-direct/search/user?keyword=&pageNo=1&pageSize=10
 * 返回 { result:0, totalNum, userList:[{userId,userName,signature,fansCount,
 * fansCountStr,contentCountStr,verifiedType,userImg}] }。
 */
public class AcFun extends Platform {

    public AcFun() {
        super("acfun", "AcFun", GROUP_VIDEO, "短视频", false,
                "rest/pc-direct/search/user，UP 主昵称直查（无签名）");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://www.acfun.cn/rest/pc-direct/search/user?keyword="
                   + Http.enc(keyword) + "&pageNo=1&pageSize=10";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://www.acfun.cn/",
                                           "Origin", "https://www.acfun.cn"), null);
        if (!r.ok()) return "AcFun HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        if (root.optInt("result", -1) != 0)
            return "AcFun 返回错误：result=" + root.optInt("result");

        JSONArray list = root.optJSONArray("userList");
        if (list == null || list.length() == 0)
            return "AcFun: 未找到用户「" + keyword + "」";

        int total = root.optInt("totalNum", list.length());
        StringBuilder sb = new StringBuilder();
        sb.append("共 ").append(total).append(" 个结果\n\n");
        for (int i = 0; i < list.length() && i < 8; i++) {
            JSONObject u = list.optJSONObject(i);
            if (u == null) continue;
            String uid = u.optString("userId");
            String name = u.optString("userName");
            String fans = u.optString("fansCountStr");
            if (fans.length() == 0) fans = u.optString("fansCount");
            String sig = u.optString("signature");
            sb.append("• ").append(name).append("  ·  uid ").append(uid);
            if (fans.length() > 0 && !fans.equals("0")) sb.append("  ·  粉丝 ").append(fans);
            if (u.optInt("verifiedType", 0) > 0) sb.append("  ✓认证");
            if (sig.length() > 0) sb.append("\n   ").append(Miyoushe.cut(sig, 40));
            sb.append("\n   https://www.acfun.cn/u/").append(uid).append("\n");
        }
        return sb.toString();
    }
}
