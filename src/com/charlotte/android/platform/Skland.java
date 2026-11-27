package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 森空岛（鹰角网络社区）—— `skland.com/search?keyword=&cate=2`。
 *
 * <p>`cate=2` 就是「用户」tab（点 tab 之后地址栏也会变成 cate=2），可直接拼 URL。
 * 文本「昵称 / 签名或"停泊信息尚未录入" / N粉丝 / 关注」。
 *
 * <p>App 端接口是 `zonai.skland.com/api/v1/user/search`，但要求鹰角登录态
 * （裸调 401），所以走网页。
 */
public class Skland extends WebPlatform {

    public Skland() {
        super("skland", "森空岛", Platform.GROUP_OTHER, "其他", false,
              "skland.com cate=2 用户搜索");
    }
}
