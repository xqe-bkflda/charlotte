package com.charlotte.android;

import org.json.JSONObject;

/**
 * 搜索结果的一条用户记录。
 *
 * <p>四个 WebView 抓取平台（抖音 / 快手 / 小红书 / 小黑盒）都产出同一种结构，
 * UI 只认这个类，不再解析字符串。
 */
public class Hit {

    public String name = "";       // 昵称
    public String handle = "";     // 抖音号 / 快手号 / 小红书号 / 小黑盒 ID
    public String meta = "";       // 粉丝数、点赞数、等级等（已格式化）
    public String desc = "";       // 简介 / 签名
    public String url = "";        // 主页链接（可能为空）
    public String avatar = "";     // 头像 URL（可能为空）

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("n", name);
            o.put("h", handle);
            o.put("m", meta);
            o.put("d", desc);
            o.put("u", url);
            o.put("a", avatar);
        } catch (Throwable ignored) {}
        return o;
    }

    public static Hit fromJson(JSONObject o) {
        Hit h = new Hit();
        h.name = o.optString("n", "");
        h.handle = o.optString("h", "");
        h.meta = o.optString("m", "");
        h.desc = o.optString("d", "");
        h.url = o.optString("u", "");
        h.avatar = o.optString("a", "");
        return h;
    }
}
