package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 咪咕音乐（music.migu.cn）歌手搜索 —— 中国移动旗下，无需登录。
 *
 * <p>GET app.c.nf.migu.cn/MIGUM2.0/v1.0/content/search_all.do?text=&searchSwitch={"singer":1,...}
 * 返回 { code:"000000", singerResultData:{ totalCount, result:[{id,name}] } }。
 * 注意 searchSwitch 里只开 singer，其余关键字置 0，返回体最小。
 */
public class Migu extends Platform {

    /** 只开 singer 的开关，避免拉回一堆歌曲/专辑。 */
    private static final String SWITCH =
        "%7B%22singer%22:1,%22album%22:0,%22song%22:0,%22mv%22:0," +
        "%22playlist%22:0,%22column%22:0,%22user%22:0,%22dj%22:0%7D";

    public Migu() {
        super("migu", "咪咕音乐", GROUP_MUSIC, "音乐", false,
                "MIGUM2.0/search_all.do，歌手名直查（无签名）");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/search_all.do?text="
                   + Http.enc(keyword) + "&pageNo=1&pageSize=10&searchSwitch=" + SWITCH;
        Http.Resp r = Http.get(url, Http.h("Referer", "https://music.migu.cn/",
                                           "Origin", "https://music.migu.cn"), null);
        if (!r.ok()) return "咪咕音乐 HTTP " + r.code;

        JSONObject root = new JSONObject(r.body);
        if (!"000000".equals(root.optString("code")))
            return "咪咕音乐返回错误：" + root.optString("info");

        JSONObject sd = root.optJSONObject("singerResultData");
        JSONArray arr = sd == null ? null : sd.optJSONArray("result");
        if (arr == null || arr.length() == 0)
            return "咪咕音乐: 未找到歌手「" + keyword + "」";

        String total = sd.optString("totalCount", String.valueOf(arr.length()));
        StringBuilder sb = new StringBuilder();
        sb.append("共 ").append(total).append(" 位歌手\n\n");
        for (int i = 0; i < arr.length() && i < 8; i++) {
            JSONObject u = arr.optJSONObject(i);
            if (u == null) continue;
            String name = u.optString("name");
            String id = u.optString("id");
            if (name.length() == 0) continue;
            sb.append("• ").append(name);
            sb.append("\n   https://music.migu.cn/v3/music/artist/").append(id).append("\n");
        }
        return sb.toString();
    }
}
