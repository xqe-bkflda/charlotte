package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 摸鱼社（FcxGame）用户搜索。
 *
 * <p>从一个 91.7MB 的 APK（com.hero.time v3.23.0）里逆出来的：
 * HomeApiService 上的 <code>searchUser(keyword, pageIndex, pageSize)</code>，
 * 注解 <code>@FormUrlEncoded @POST("user/searchUser")</code>，
 * base 是 <code>https://herobox.yingxiong.com:25362/</code>。
 *
 * <p>关键在于请求头：只带 UA 会返回 <code>{"code":500,"msg":"系统异常"}</code>，
 * 必须补齐 v.a(Context,String) 里那组设备头（source/version/versionCode/lang/
 * countryCode/devCode/osVersion/market/model）才通；签名（jt.c 的
 * MD5+字符交换+@字节偏移）是可选的，服务端不校验。
 *
 * <p>返回 data.userList[]：{userId, userName, headUrl, fansCount, postCount,
 * isOfficial, userModeratorIdentity}，主页 https://moyu.yingxiong.com/m/user/{userId}。
 */
public class Moyushe extends Platform {

    private static final String API = "https://herobox.yingxiong.com:25362/user/searchUser";

    public Moyushe() {
        super("moyushe", "摸鱼社", GROUP_FORUM, "论坛", false,
                "user/searchUser（APK 逆出，需设备头）");
    }

    @Override
    public String search(String keyword) throws Exception {
        java.util.Map<String, String> h = Http.h(
                "Referer", "https://moyu.yingxiong.com/",
                "User-Agent", "okhttp/4.9.0",
                "Content-Type", "application/x-www-form-urlencoded",
                "source", "android",
                "version", "3.23.0",
                "versionCode", "3230",
                "lang", "zh_CN",
                "countryCode", "CN",
                "devCode", "a1b2c3d4e5f60718",
                "osVersion", "33",
                "market", "hero",
                "model", "SM-G991B");

        String body = "keyword=" + Http.enc(keyword) + "&pageIndex=1&pageSize=10";
        Http.Resp r = Http.postForm(API, body, h, null);
        if (!r.ok()) return "摸鱼社 HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        if (root.optInt("code", 0) != 200)
            return "摸鱼社: " + root.optString("msg", "查询失败");

        JSONObject data = root.optJSONObject("data");
        JSONArray arr = data == null ? null : data.optJSONArray("userList");
        if (arr == null || arr.length() == 0)
            return "摸鱼社: 未找到用户「" + keyword + "」";

        StringBuilder sb = new StringBuilder();
        sb.append(arr.length()).append(" 个用户\n\n");
        for (int i = 0; i < arr.length() && i < 10; i++) {
            JSONObject u = arr.optJSONObject(i);
            if (u == null) continue;
            String name = u.optString("userName");
            String uid = u.optString("userId");
            long fans = u.optLong("fansCount", 0);
            int posts = u.optInt("postCount", 0);
            boolean official = u.optInt("isOfficial", 0) == 1;

            sb.append("• ").append(name);
            if (official) sb.append("  ✓");
            if (fans > 0) sb.append("  ·  ").append(Douyu.fmt(fans)).append(" 粉丝");
            if (posts > 0) sb.append("  ·  ").append(posts).append(" 帖");
            sb.append("\n   https://moyu.yingxiong.com/m/user/").append(uid).append("\n");
        }
        return sb.toString();
    }
}
