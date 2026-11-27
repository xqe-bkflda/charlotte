package com.charlotte.android;

import java.util.HashMap;
import java.util.Map;

/** 各平台的登录页地址与 Cookie 归属域，供应用内 WebView 登录用。 */
public final class LoginInfo {

    private static final Map<String, String[]> M = new HashMap<String, String[]>();

    static {
        // id -> { 登录页 URL, Cookie 域名 }
        M.put("douyin",       new String[]{ "https://www.douyin.com/",              "douyin.com" });
        M.put("bilibili",     new String[]{ "https://passport.bilibili.com/login",  "bilibili.com" });
        M.put("netease",      new String[]{ "https://music.163.com/",               "music.163.com" });
        M.put("qishui",       new String[]{ "https://music.douyin.com/",            "qishui.com" });
        M.put("qqmusic",      new String[]{ "https://y.qq.com/",                    "qq.com" });
        M.put("kugou",        new String[]{ "https://www.kugou.com/",               "kugou.com" });
        M.put("tieba",        new String[]{ "https://tieba.baidu.com/",             "tieba.baidu.com" });
        M.put("heybox",       new String[]{ "https://www.xiaoheihe.cn/",            "xiaoheihe.cn" });
        M.put("wangzhe",      new String[]{ "https://camp.qq.com/",                 "camp.qq.com" });
        M.put("heping",       new String[]{ "https://gp.qq.com/",                   "gp.qq.com" });
        M.put("github",       new String[]{ "https://github.com/login",             "github.com" });
    }

    private LoginInfo() {}

    public static String url(String id) {
        String[] v = M.get(id);
        return v == null ? null : v[0];
    }

    public static String domain(String id) {
        String[] v = M.get(id);
        return v == null ? null : v[1];
    }

    public static boolean known(String id) { return M.containsKey(id); }
}
