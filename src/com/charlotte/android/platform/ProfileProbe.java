package com.charlotte.android.platform;

import com.charlotte.android.Platform;
import com.charlotte.android.net.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 主页存在性探测（sherlock 那一套），用于没有公开搜索 API 的平台。
 *
 * <p>设计：请求用户主页模板 {@code https://host/path/<kw>}，按 HTTP 状态码
 * 或正文关键字判定「存在 / 不存在 / 需登录」。社交媒体普遍把未登录的搜索
 * 接口用签名挡掉（抖音 a_bogus、小红书 x-s、快手 cookie），但主页路由基本
 * 仍是公开的，因此这是最稳的兜底路径。
 *
 * <p>不支持模板的平台（如按内部数字 id 而非昵称）在配置里把
 * {@code probeable} 设为 false，只走登录后的 API。
 */
public class ProfileProbe extends Platform {

    /** 判定规则。 */
    public static final class Rule {
        public final String urlTemplate;   // 用 {kw} 占位
        public final int notFoundCode;     // 命中则该状态码 = 不存在
        public final String[] notFoundText; // 正文含任一 = 不存在
        public final boolean probeable;

        public Rule(String urlTemplate, int notFoundCode, String[] notFoundText, boolean probeable) {
            this.urlTemplate = urlTemplate;
            this.notFoundCode = notFoundCode;
            this.notFoundText = notFoundText;
            this.probeable = probeable;
        }
    }

    private final Rule rule;
    private final String homeUrl;
    private final String apiNote;

    public ProfileProbe(String id, String label, int groupId, String group,
                        boolean needsLogin, String note, Rule rule, String homeUrl, String apiNote) {
        super(id, label, groupId, group, needsLogin, note);
        this.rule = rule;
        this.homeUrl = homeUrl;
        this.apiNote = apiNote;
    }

    @Override
    public String search(String keyword) throws Exception {
        String cookie = com.charlotte.android.Logins.get(id);

        // 1) 若填了 Cookie，先试平台自己的 Web 搜索页（很多平台带登录态会返回结果页）
        if (cookie != null && cookie.length() > 0 && apiNote != null && apiNote.length() > 0) {
            Http.Resp api = Http.get(apiNote.replace("{kw}", Http.enc(keyword)),
                    Http.h("Referer", homeUrl), cookie);
            String parsed = tryParseApi(api);
            if (parsed != null) return parsed;
        }

        if (!rule.probeable)
            return label + "：只能按内部 ID 查询，无法用昵称直接命中。\n"
                 + "请在「登录」页填入 Cookie 后重试，或直接访问 " + homeUrl;

        // 2) 主页存在性探测
        String url = rule.urlTemplate.replace("{kw}", Http.enc(keyword));
        Http.Resp r = Http.get(url, Http.h("Referer", homeUrl), cookie);

        if (r.code == 0) return label + "：请求失败（" + r.body + "）";
        if (r.code >= 500) return label + "：服务端 " + r.code + "，稍后再试";

        boolean notFound = (rule.notFoundCode > 0 && r.code == rule.notFoundCode);
        if (!notFound && rule.notFoundText != null) {
            for (String t : rule.notFoundText) if (r.body.contains(t)) { notFound = true; break; }
        }

        StringBuilder sb = new StringBuilder();
        if (notFound) {
            sb.append("✗ 未找到「").append(keyword).append("」\n");
            sb.append("   探测：").append(url).append(" → ").append(r.code).append('\n');
            if (cookie == null || cookie.length() == 0)
                sb.append("   该平台建议登录后搜索，结果更准。");
            return sb.toString();
        }

        // 尝试从页面里抽标题/昵称
        String title = extract(r.body, "<title>", "</title>");
        String ogTitle = extract(r.body, "property=\"og:title\" content=\"", "\"");
        if (ogTitle.isEmpty()) ogTitle = extract(r.body, "content=\"", "\" property=\"og:title\"");

        sb.append("✓ 命中：").append(keyword).append('\n');
        if (!title.isEmpty()) sb.append("   标题：").append(trim(title, 60)).append('\n');
        if (!ogTitle.isEmpty() && !ogTitle.equals(title)) sb.append("   名称：").append(trim(ogTitle, 40)).append('\n');
        sb.append("   ").append(url).append('\n');
        sb.append("   状态 ").append(r.code).append(" · 正文 ").append(r.body.length()).append(" 字节");
        return sb.toString();
    }

    /** 有登录 Cookie 时，尝试直接用平台的 Web 搜索 JSON 接口。 */
    private String tryParseApi(Http.Resp r) {
        if (r == null || !r.ok()) return null;
        String b = r.body.trim();
        if (!b.startsWith("{") && !b.startsWith("[")) return null;
        try {
            JSONObject o = new JSONObject(b);
            // 常见失败标志
            for (String k : new String[] { "status_code", "code", "status" }) {
                if (o.has(k)) {
                    int v = o.optInt(k, 0);
                    if (v == 2483) return label + "：接口要求登录态，请在「登录」页填入有效 Cookie。";
                    if (v != 0 && v != 1 && v != 200) {
                        String msg = o.optString("status_msg", o.optString("message", o.optString("msg", "")));
                        if (!msg.isEmpty()) return label + "：" + msg;
                    }
                }
            }
            StringBuilder sb = new StringBuilder("（登录态）" + label + " 返回数据：\n");
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                Object v = o.opt(k);
                if (v instanceof JSONArray) {
                    JSONArray a = (JSONArray) v;
                    sb.append("• ").append(k).append(": ").append(a.length()).append(" 条\n");
                    for (int i = 0; i < a.length() && i < 3; i++) {
                        sb.append("   ").append(trim(String.valueOf(a.opt(i)), 120)).append('\n');
                    }
                }
            }
            return sb.length() > 20 ? sb.toString() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String extract(String s, String a, String b) {
        int i = s.indexOf(a);
        if (i < 0) return "";
        i += a.length();
        int j = s.indexOf(b, i);
        return j > i ? s.substring(i, j) : "";
    }

    private static String trim(String s, int n) {
        String t = s.replace('\n', ' ').replace('\r', ' ').trim();
        return t.length() <= n ? t : t.substring(0, n) + "…";
    }
}
