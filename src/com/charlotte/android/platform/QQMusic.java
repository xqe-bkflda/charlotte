package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * QQ 音乐搜索。
 *
 * <p>踩过的接口：
 *  - c.y.qq.com/soso/fcgi-bin/client_search_cp  → 现在恒返回 totalnum=0（已废）
 *  - u.y.qq.com/cgi-bin/musicu.fcg DoSearchForQQMusicDesktop → req.code=500003 需签名
 *  - c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg → **可用**，无需签名
 *    返回 data.{album,mv,singer,song}.itemlist，每项含 id/mid/name/pic。
 * QQ 音乐没有公开的「用户」搜索，只有歌手/歌曲/专辑/MV。
 */
public class QQMusic extends Platform {

    public QQMusic() {
        super("qqmusic", "QQ音乐", GROUP_MUSIC, "音乐", false, "smartbox_new 建议接口，无用户搜索");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key="
                + Http.enc(keyword) + "&g_tk=5381&inCharset=utf-8&outCharset=utf-8";
        Http.Resp r = Http.get(url, Http.h("Referer", "https://y.qq.com/"), null);
        if (!r.ok()) return "QQ音乐 HTTP " + r.code;
        JSONObject root = new JSONObject(r.body);
        JSONObject data = root.optJSONObject("data");
        if (data == null) return "QQ音乐无结果";

        StringBuilder sb = new StringBuilder();
        int total = 0;
        String[] labels = { "singer", "song", "album", "mv" };
        String[] titles = { "【歌手】", "【歌曲】", "【专辑】", "【MV】" };
        for (int i = 0; i < labels.length; i++) {
            JSONObject sec = data.optJSONObject(labels[i]);
            if (sec == null) continue;
            JSONArray items = sec.optJSONArray("itemlist");
            if (items == null || items.length() == 0) continue;
            total += items.length();
            sb.append(titles[i]).append('\n');
            for (int j = 0; j < items.length() && j < 5; j++) {
                JSONObject o = items.optJSONObject(j);
                if (o == null) continue;
                String name = o.optString("name");
                String mid = o.optString("mid");
                sb.append("• ").append(name);
                if ("singer".equals(labels[i]) && !mid.isEmpty())
                    sb.append("\n   https://y.qq.com/n/ryqq/singer/").append(mid);
                else if (!mid.isEmpty())
                    sb.append("\n   https://y.qq.com/n/ryqq/songDetail/").append(mid);
                sb.append('\n');
            }
            sb.append('\n');
        }
        if (total == 0) return "QQ音乐: 未找到「" + keyword + "」";
        return sb.toString().trim();
    }
}
