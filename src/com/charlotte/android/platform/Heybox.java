package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 小黑盒 —— `app/search/list?q=&search_type=user`，无需登录。
 *
 * <p>卡片文本形如「昵称 / Lv.N / 粉丝N·内容N / 关注」。
 * 底层接口 `/bbs/app/api/general/search/v1` 要 `hkey` + `_rnd=16:<AES-GCM>` 签名，
 * 由页面 JS 计算。
 */
public class Heybox extends WebPlatform {

    public Heybox() {
        super("heybox", "小黑盒", Platform.GROUP_FORUM, "论坛", false,
              "app/search/list 用户页，无需登录");
    }
}
