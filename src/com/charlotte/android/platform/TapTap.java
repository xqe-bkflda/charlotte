package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * TapTap —— `www.taptap.cn/search/users/<kw>`（**路径式，不是 query 参数**），免登录。
 *
 * <p>桌面 UA 直出 10 条：「老番茄 ⏎ 著名B站UP主 ⏎ ID: 1165900 ⏎ 5117 粉丝 ⏎ 关注」，
 * 卡片链接 `/user/1165900`。直接 curl 只能拿到 165KB 的 Nuxt 壳（用户数据靠 JS 渲染），
 * 所以必须走 WebView。`/search?kw=&type=user` 与 `webapiv2/search/v4/*` 全 404，
 * 只有 `webapiv2/search/v4/placeholder` 是活的。
 */
public class TapTap extends WebPlatform {

    public TapTap() {
        super("taptap", "TapTap", Platform.GROUP_FORUM, "论坛", false,
              "taptap.cn/search/users/ 路径式");
    }
}
