package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 今日头条 —— 直连（不再是 WebView 抓取）。
 *
 * <p>2026-11-27 实测：`so.toutiao.com/search/?keyword=&pd=user` 是 **SSR** 的，
 * `curl` 一次就能拿到 1.6 MB 的完整 HTML，10 张用户卡片全在里面，不需要任何签名。
 * 原先走 WebView 是因为移动 UA 下拿到的是空壳 + 水合慢，换桌面 UA 直接出数据。
 *
 * <p>卡片结构（实测）：
 * <pre>
 * &lt;div class="result-content" cr-params="{&quot;gid&quot;:&quot;61569537050&quot;,...}"&gt;
 *   ... 老番茄 ... 35.1万粉丝·优质游戏领域创作者 ...
 * </pre>
 * 所以 `gid` 就是用户 id，主页 = `https://www.toutiao.com/c/user/&lt;gid&gt;/`。
 */
public class Toutiao extends Platform {

    // 注意从 **标签内部** 开始捕获：gid 在 cr-params 属性里，
    // 只从 ">" 之后捕获就会漏掉它。
    private static final Pattern CARD = Pattern.compile(
            "<div class=\"result-content\"[^>]*>(.*?)(?=<div class=\"result-content\"|</body>|$)",
            Pattern.DOTALL);

    // gid 写作 &quot;gid&quot;:&quot;61569537050&quot;，也见过 "gid":"61569537050"，
    // 所以用「gid 之后 12 个字符内的长数字」这种最宽松的写法。
    private static final Pattern GID = Pattern.compile("gid\\D{0,12}?(\\d{5,})");

    public Toutiao() {
        super("toutiao", "今日头条", GROUP_VIDEO, "短视频", false,
              "SSR 直连，桌面 UA 一次拿全（10 条）");
    }

    @Override
    public String search(String keyword) throws Exception {
        String url = "https://so.toutiao.com/search/?keyword=" + Http.enc(keyword)
                + "&pd=user&dvpf=pc&aid=4916";
        java.util.Map<String, String> h = Http.h("Referer", "https://so.toutiao.com/");
        Http.Resp r = Http.getHtml(url, h, null);
        if (!r.ok()) return "搜索异常: 头条 HTTP " + r.code;
        if (r.body == null || r.body.length() < 2000) return "搜索异常: 头条返回过短";

        StringBuilder sb = new StringBuilder();
        Matcher m = CARD.matcher(r.body);
        int n = 0;
        while (m.find() && n < 20) {
            String block = m.group(0);
            String gid = first(GID, block);
            String[] lines = textLines(block);
            // 昵称会分散在多个节点里（"电影" + "烂番茄"），所以先把第一段连续的短行拼起来，
            // 遇到含「粉丝」的行就停 —— 拼接结果才是完整昵称。
            StringBuilder nb = new StringBuilder();
            String meta = "";
            for (String l : lines) {
                if (l.indexOf("粉丝") >= 0) { meta = l; break; }
                if (l.length() == 0) continue;
                if (nb.length() > 0) nb.append(' ');
                nb.append(l);
                if (nb.length() > 40) break;
            }
            String name = nb.toString().trim();
            if (name.length() == 0 || name.length() > 40) continue;
            if (meta.length() == 0) continue;
            n++;
            sb.append("• ").append(name).append('\n');
            sb.append("   ").append(meta.length() > 70 ? meta.substring(0, 70) + "…" : meta).append('\n');
            if (gid.length() > 0) {
                sb.append("   https://www.toutiao.com/c/user/").append(gid).append("/\n");
            }
        }
        if (n == 0) return "今日头条: 未找到用户「" + keyword + "」";
        return n + " 个用户\n\n" + sb;
    }

    /** 把一段 HTML 去掉 script/style/标签，切成非空文本行。 */
    private static String[] textLines(String html) {
        String s = html.replaceAll("(?s)<script.*?</script>", "")
                       .replaceAll("(?s)<style.*?</style>", "")
                       .replaceAll("(?s)<!--.*?-->", "")
                       .replaceAll("<[^>]+>", "\n");
        s = unescape(s);
        String[] raw = s.split("\n");
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String one : raw) {
            String t = one.trim();
            if (t.length() > 0) out.add(t);
        }
        return out.toArray(new String[0]);
    }

    private static String unescape(String s) {
        return s.replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&nbsp;", " ").replace("&amp;", "&");
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : "";
    }
}
