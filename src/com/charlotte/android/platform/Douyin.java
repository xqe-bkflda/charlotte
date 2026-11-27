package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 抖音 —— so.douyin.com 移动搜索页，无需 Cookie、无需登录。
 *
 * <p>关键：URL 参数必须带全（traffic_source / original_source / in_tfs / in_ogs /
 * search_entrance / enter_method / pd=user），少一个就只回"搜索结果为空"。
 * 页面是 SPA，结果由 WebView 抓取，见 {@link com.charlotte.android.WebExtract#script(String)}。
 */
public class Douyin extends WebPlatform {

    public Douyin() {
        super("douyin", "抖音", Platform.GROUP_VIDEO, "短视频", false,
              "so.douyin.com 移动搜索页，无需 Cookie");
    }
}
