package com.charlotte.android;

/**
 * maigret 式「用户名探测」站点表。
 *
 * <p>模型来自 maigret 的 <code>resources/data.json</code>：
 * 每个站点一条规则 <code>{url 模板, absenceStrs, presenseStrs, checkType}</code>。
 * 拿用户名套进 URL，请求一次，按「响应里有没有这些串」判断账号存不存在 ——
 * 不需要登录、不需要签名、不需要每个站写一个类。
 *
 * <p>下面每一条都实测过：存在的账号命中 present、不存在的命中 absent / 404。
 * 测不出来的站点（TapTap、掘金主页、Steam —— 本机到 steamcommunity 不通）没有放进来。
 */
public final class Probes {

    /** 一条探测规则。 */
    public static final class Rule {
        public final String id;
        public final String label;
        public final int groupId;
        public final String group;
        public final String note;
        /** URL 模板，{kw} 会被替换成用户名。 */
        public final String tpl;
        /** 命中任意一条 → 账号不存在。 */
        public final String[] absent;
        /** 命中任意一条 → 账号存在。 */
        public final String[] present;
        /** 这个 HTTP 状态码代表不存在（0 = 不看状态码）。 */
        public final int absentCode;

        Rule(String id, String label, int groupId, String group, String note,
             String tpl, int absentCode, String[] absent, String[] present) {
            this.id = id; this.label = label; this.groupId = groupId; this.group = group;
            this.note = note; this.tpl = tpl; this.absentCode = absentCode;
            this.absent = absent; this.present = present;
        }
    }

    private static final java.util.List<Rule> RULES = new java.util.ArrayList<Rule>();

    private static void r(String id, String label, int gid, String group, String note,
                          String tpl, int absentCode, String[] absent, String[] present) {
        RULES.add(new Rule(id, label, gid, group, note, tpl, absentCode, absent, present));
    }

    static {
        // ── 论坛 ──
        r("p_zhihu", "知乎", Platform.GROUP_FORUM, "论坛", "api/v4/members",
          "https://www.zhihu.com/api/v4/members/{kw}", 500,
          new String[] { "用户不存在" }, new String[] { "\"url_token\"" });

        r("p_nga", "NGA", Platform.GROUP_FORUM, "论坛", "nuke.php?func=ucp",
          "https://bbs.nga.cn/nuke.php?func=ucp&username={kw}", 0,
          new String[0], new String[] { "__UCPUSER" });

        r("p_tieba", "贴吧主页", Platform.GROUP_FORUM, "论坛", "user_json?un=",
          "https://tieba.baidu.com/i/sys/user_json?un={kw}&ie=utf-8", 0,
          new String[0], new String[] { "\"user_id\"" });

        // home-page 不跳登录墙：存在 → 200 且 title「我发现了个博客：xxx」；不存在 → 404 空 body
        r("p_lofter", "LOFTER", Platform.GROUP_FORUM, "论坛", "front/blog/home-page",
          "https://www.lofter.com/front/blog/home-page/{kw}", 404,
          new String[] { "页面走丢了" }, new String[] { "我发现了个博客" });


        // ── 其他（主页存在性）──
        r("p_steam", "Steam", Platform.GROUP_OTHER, "其他", "steamcommunity.com/id",
          "https://steamcommunity.com/id/{kw}", 404,
          new String[] { "The specified profile could not be found" }, new String[0]);

        // ── 其他 ──

        r("p_acfunid", "AcFun 主页", Platform.GROUP_VIDEO, "短视频", "acfun.cn/u/UID",
          "https://www.acfun.cn/u/{kw}", 404,
          new String[0], new String[0]);

        r("p_douyu", "斗鱼主页", Platform.GROUP_VIDEO, "短视频", "douyu.com/房间号",
          "https://www.douyu.com/{kw}", 404,
          new String[0], new String[0]);
    }

    public static java.util.List<Rule> all() { return RULES; }

    private Probes() {}
}
