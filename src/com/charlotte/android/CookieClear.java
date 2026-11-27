package com.charlotte.android;

import android.webkit.CookieManager;

/**
 * 按域清 Cookie（「架空曲奇」）。
 *
 * <p>为什么不能直接 {@code removeAllCookies()}：那会把一起在用的别的平台会话
 * 全抹掉。实测（FINDINGS 第八轮）TapTap 在 Cookie 被清掉后首屏会直接进
 * 「搜索加载失败 / 请检查网络连接后重试」，一个用户链接都没有 —— 这正是
 * 「taptap 前几版还好好的，现在不行了」的成因。
 *
 * <p>所以只清明确需要「每次重来」的平台：抖音、快手（用户要求每轮清），
 * 而它们各自的域用 getCookie 枚举出每一个 name，再逐个 Max-Age=0 删，
 * 这样父域/子域、Path=/ 各种写法都能一起干掉。
 */
public final class CookieClear {

    private CookieClear() {}

    /**
     * 这些平台每次搜索前清空自己的 Cookie（「架空曲奇」）。
     *
     * <p>目前只剩抖音 —— 快手平台已被整体移除，其余平台清了反而会翻车
     * （TapTap 清掉会话后首屏直接进「搜索加载失败」）。
     */
    public static boolean wantsFreshCookies(String platformId) {
        return "douyin".equals(platformId);
    }

    /** 清掉一组 host 下的所有 cookie。 */
    public static void clear(CookieManager cm, String... hosts) {
        if (cm == null) return;
        for (String host : hosts) {
            if (host == null || host.length() == 0) continue;
            clearOne(cm, "https://" + host);
            if (host.indexOf('.') > 0) clearOne(cm, "https://." + host);
        }
        try { cm.flush(); } catch (Throwable ignored) {}
    }

    /** 按平台 id 清。 */
    public static void clearFor(CookieManager cm, String platformId) {
        if (!wantsFreshCookies(platformId)) return;
        if ("douyin".equals(platformId)) {
            clear(cm, "douyin.com", "iesdouyin.com", "snssdk.com", "amemv.com");
        }
    }

    private static void clearOne(CookieManager cm, String url) {
        String raw;
        try { raw = cm.getCookie(url); } catch (Throwable t) { return; }
        if (raw == null || raw.length() == 0) return;
        for (String one : raw.split(";")) {
            String kv = one.trim();
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            String name = kv.substring(0, eq).trim();
            if (name.length() == 0) continue;
            try {
                // 三种 Path 都写一遍，覆盖 /、子路径、以及父域
                cm.setCookie(url, name + "=; Max-Age=0; Path=/");
                cm.setCookie(url, name + "=; Max-Age=0; Path=/; Expires=Thu, 01 Jan 1970 00:00:00 GMT");
            } catch (Throwable ignored) {}
        }
    }
}
