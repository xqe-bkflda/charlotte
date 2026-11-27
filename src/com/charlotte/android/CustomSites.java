package com.charlotte.android;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 自定义搜索源。
 *
 * <p>用户可以自己往里加站点，规则和 sherlock 的 data.json 一样：
 * 一个带 <code>{}</code> 的 URL 模板（这里写 <code>{username}</code>），
 * 加上「什么算没找到」的判据。加进来之后可以单独开关，
 * 关掉的源不进搜索列表。
 *
 * <p>存 SharedPreferences（一个 JSON 数组），不写文件 —— 换进程/重启都不丢。
 *
 * <p>为什么不直接读 sherlock 的 data.json：那个文件 104 KB / 482 条，
 * 用户真正需要的往往只是自己补几个中文站。做成「用户自己加」比内置一份死数据灵活。
 */
public final class CustomSites {

    /** 一条自定义源。 */
    public static final class Site {
        public String name = "";
        public String url = "";        // 含 {username}
        public String note = "";       // 备注/说明
        public boolean enabled = true;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("n", name);
                o.put("u", url);
                o.put("d", note);
                o.put("e", enabled);
            } catch (Throwable ignored) {}
            return o;
        }

        public static Site fromJson(JSONObject o) {
            Site s = new Site();
            s.name = o.optString("n", "");
            s.url = o.optString("u", "");
            s.note = o.optString("d", "");
            s.enabled = o.optBoolean("e", true);
            return s;
        }
    }

    private static final String SP = "charlotte_custom_sites";
    private static final String KEY = "sites";

    private CustomSites() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    /** 全部自定义源（含已关闭的）。 */
    public static synchronized List<Site> all(Context c) {
        List<Site> out = new ArrayList<Site>();
        try {
            String raw = sp(c).getString(KEY, "");
            if (raw == null || raw.length() == 0) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Site s = Site.fromJson(o);
                if (s.url.length() == 0) continue;
                out.add(s);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** 启用的自定义源（进搜索列表）。 */
    public static List<Site> enabled(Context c) {
        List<Site> out = new ArrayList<Site>();
        for (Site s : all(c)) if (s.enabled) out.add(s);
        return out;
    }

    public static synchronized void save(Context c, List<Site> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Site s : list) arr.put(s.toJson());
            sp(c).edit().putString(KEY, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static synchronized void add(Context c, Site s) {
        List<Site> l = all(c);
        // 同名覆盖，避免重复堆积
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).name.equalsIgnoreCase(s.name)) { l.set(i, s); save(c, l); return; }
        }
        l.add(s);
        save(c, l);
    }

    public static synchronized void remove(Context c, int index) {
        List<Site> l = all(c);
        if (index >= 0 && index < l.size()) { l.remove(index); save(c, l); }
    }

    public static synchronized void setEnabled(Context c, int index, boolean on) {
        List<Site> l = all(c);
        if (index >= 0 && index < l.size()) { l.get(index).enabled = on; save(c, l); }
    }

    /**
     * 校验一条规则能不能用。
     *
     * @return 空串表示通过，否则是给用户看的原因
     */
    public static String validate(String name, String url) {
        if (name == null || name.trim().length() == 0) return "名称不能为空";
        String u = url == null ? "" : url.trim();
        if (u.length() == 0) return "URL 不能为空";
        if (!u.startsWith("http://") && !u.startsWith("https://")) return "URL 要以 http(s):// 开头";
        if (!u.contains("{username}") && !u.contains("{}")) return "URL 里要包含 {username} 占位符";
        return "";
    }

    /** 把模板里的占位符换成真实用户名。 */
    public static String buildUrl(String tpl, String username) {
        String enc;
        try { enc = java.net.URLEncoder.encode(username, "UTF-8"); }
        catch (Throwable t) { enc = username; }
        return tpl.replace("{username}", enc).replace("{}", enc);
    }
}
