package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.WebExtract;

/**
 * 走 WebView 抓取的平台。
 *
 * <p>子孙类只声明 id / 名字 / 分组 / 是否需要登录；真正的搜索由
 * {@link com.charlotte.android.WebSearchActivity} 在 WebView 里跑 {@link WebExtract#script(String)} 完成。
 * 这里的 {@link #search} 不会真的发请求 —— 它返回一句提示，告诉 UI 该走网页路径。
 */
public class WebPlatform extends Platform {

    public WebPlatform(String id, String label, int groupId, String group, boolean needsLogin, String note) {
        super(id, label, groupId, group, needsLogin, note);
    }

    @Override
    public String search(String keyword) throws Exception {
        return "⚠ 需要网页抓取";
    }
}
