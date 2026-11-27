package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 库街区（库洛游戏社区）—— `kurobbs.com/mc/search?q=`，参数是 q 不是 keyword。
 *
 * <p>默认 tab 是「综合」，必须点「用户」。文本「昵称 / 签名 / 关注」。
 * App 端 `api.kurobbs.com/user/searchUser` 要访问令牌（返回 code 220），走网页。
 */
public class Kuro extends WebPlatform {

    public Kuro() {
        super("kuro", "库街区", Platform.GROUP_OTHER, "其他", false,
              "kurobbs.com 需点用户 tab");
    }
}
