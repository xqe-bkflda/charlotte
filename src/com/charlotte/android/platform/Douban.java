package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 豆瓣 —— `douban.com/search?cat=1005&q=`（1005 = 人物）。
 *
 * <p>结果 `div.result`，文本形如「昵称 / 18人关注 / 简介」。
 * 链接是 `link2?url=<encoded>` 的跳转，真实地址在 `url=` 参数里，要解一次 URL 编码。
 */
public class Douban extends WebPlatform {

    public Douban() {
        super("douban", "豆瓣", Platform.GROUP_FORUM, "论坛", false,
              "search?cat=1005 人物搜索");
    }
}
