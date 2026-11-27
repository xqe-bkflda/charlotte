package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 优酷 —— `so.youku.com/search/q_<kw>`（**路径式 q_ 前缀**），免登录。
 *
 * <p>默认落在「影视」，必须点「用户」tab（class `tab-li_xxxxx`，实测坐标 x=201,y=94）。
 * 卡片 `div[class*="channel-card_"]`，文本「昵称 ⏎ 2760赞 · 399粉丝 ⏎ 关注」，
 * 主页链接 `http://www.youku.com/ku/profile/index/?uid=UODEyMTYwMjMwOA==`
 * （uid 是 base64，`UODEyMTYwMjMwOA==` 解码为 `P8121602308`）。
 *
 * <p>注意：`so.youku.com/search_video/q_xxx` 会被重定向到 `_____tmd_____/punish`
 * 滑块页（x5secdata 风控），必须用 `/search/q_` 这个路径才会正常渲染。
 */
public class Youku extends WebPlatform {

    public Youku() {
        super("youku", "优酷", Platform.GROUP_VIDEO, "短视频", false,
              "so.youku.com/search/q_ 点「用户」tab");
    }
}
