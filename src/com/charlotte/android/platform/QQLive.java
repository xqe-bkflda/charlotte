package com.charlotte.android.platform;

import com.charlotte.android.Platform;

/**
 * 腾讯视频 —— 搜索页「全部」里就有用户卡片，点「用户」tab 更干净。
 *
 * <p>卡片本身没有 href，用户 id 藏在属性 dt-params 里：
 * {@code cp_id=3342283855&cp_name=子虚动画&data_type=60&head_type=cp&...}
 * 主页 = https://v.qq.com/x/celebrity/{cp_id}
 */
public class QQLive extends WebPlatform {

    public QQLive() {
        super("qqlive", "腾讯视频", Platform.GROUP_VIDEO, "短视频", false,
              "v.qq.com/x/search 用户 tab（dt-params 里的 cp_id）");
    }
}
