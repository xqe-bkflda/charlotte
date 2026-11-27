package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 微博 —— `s.weibo.com/user?q=`，免登录能看前 20 个用户。
 *
 * <p>卡片 class 是 `card-user-b`，文本形如「昵称 / 游戏博主 / 粉丝：380.5万 / 关注」。
 * 微博有 Sina Visitor System 反爬，页面需要走真实浏览器（WebView）才能拿到；
 * 直接 curl 会落到 passport.weibo.com 的验证页。
 */
public class Weibo extends WebPlatform {

    public Weibo() {
        super("weibo", "微博", Platform.GROUP_FORUM, "论坛", false,
              "s.weibo.com/user 免登录可看前 20 个");
    }
}
