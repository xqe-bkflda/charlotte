package com.charlotte.android;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/** 登录态存本地（SharedPreferences），键 = 平台 id，值 = 原样 Cookie 串。 */
public final class Logins {

    private static SharedPreferences sp;
    private static final Map<String, String> cache = new HashMap<String, String>();

    private Logins() {}

    public static void init(Context c) {
        if (sp != null) return;
        sp = c.getApplicationContext().getSharedPreferences("charlotte_logins", Context.MODE_PRIVATE);
    }

    public static String get(String platformId) {
        if (sp == null) return "";
        if (cache.containsKey(platformId)) return cache.get(platformId);
        String v = sp.getString(platformId, "");
        cache.put(platformId, v);
        return v;
    }

    public static void put(String platformId, String cookie) {
        if (sp == null) return;
        String v = cookie == null ? "" : cookie.trim();
        sp.edit().putString(platformId, v).apply();
        cache.put(platformId, v);
    }

    public static void clear(String platformId) {
        if (sp == null) return;
        sp.edit().remove(platformId).apply();
        cache.remove(platformId);
    }

    public static boolean has(String platformId) {
        String v = get(platformId);
        return v != null && v.length() > 0;
    }

    public static int countAll() {
        int n = 0;
        for (Platform p : Registry.all()) if (has(p.id)) n++;
        return n;
    }
}
