package com.sherlock.android;

import com.sherlock.android.platform.AcFun;
import com.sherlock.android.platform.Bilibili;
import com.sherlock.android.platform.Douyin;
import com.sherlock.android.platform.Douban;
import com.sherlock.android.platform.Douyu;
import com.sherlock.android.platform.Gitee;
import com.sherlock.android.platform.Github;
import com.sherlock.android.platform.Heybox;
import com.sherlock.android.platform.Juejin;
import com.sherlock.android.platform.Kuro;
import com.sherlock.android.platform.Skland;
import com.sherlock.android.platform.TapTap;
import com.sherlock.android.platform.Toutiao;
import com.sherlock.android.platform.Kugou;
import com.sherlock.android.platform.Migu;
import com.sherlock.android.platform.Miyoushe;
import com.sherlock.android.platform.Moyushe;
import com.sherlock.android.platform.Netease;
import com.sherlock.android.platform.NeteaseDs;
import com.sherlock.android.platform.QQMusic;
import com.sherlock.android.platform.Tieba;
import com.sherlock.android.platform.Weibo;
import com.sherlock.android.platform.Youku;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台注册表。
 *
 * <p>每个平台单独 try/catch 构造：一个类初始化失败不会把整个注册表拖死
 * （静态初始化一旦抛异常就是 NoClassDefFoundError，表现成闪退）。
 *
 * <p>两类平台：直连（API 直接返回 JSON，可并发）和网页抓取（WebView 跑真页面，
 * 签名由平台自己的 JS 算，一次只能一个）。
 */
public final class Registry {

    private static List<Platform> all;
    private static Map<String, Platform> byId = new LinkedHashMap<String, Platform>();
    private static final List<String> failed = new ArrayList<String>();

    private Registry() {}

    /** 设置里改了「主页探测」开关后调用，下次搜索重建注册表。 */
    public static synchronized void reset() {
        all = null;
        byId = new LinkedHashMap<String, Platform>();
        failed.clear();
    }

    public static synchronized List<Platform> all() {
        if (all != null) return all;
        List<Platform> l = new ArrayList<Platform>();

        // 短视频
        add(l, new Make() { public Platform make() { return new Douyin(); } });        // 网页抓取
        add(l, new Make() { public Platform make() { return new Bilibili(); } });      // 直连
        add(l, new Make() { public Platform make() { return new Douyu(); } });         // 直连
        add(l, new Make() { public Platform make() { return new AcFun(); } });         // 直连
        add(l, new Make() { public Platform make() { return new Weibo(); } });         // 网页抓取
        add(l, new Make() { public Platform make() { return new Douban(); } });        // 网页抓取
        add(l, new Make() { public Platform make() { return new Toutiao(); } });       // 网页抓取
        add(l, new Make() { public Platform make() { return new Skland(); } });        // 网页抓取
        add(l, new Make() { public Platform make() { return new Kuro(); } });          // 网页抓取
        add(l, new Make() { public Platform make() { return new TapTap(); } });        // 网页抓取
        add(l, new Make() { public Platform make() { return new Youku(); } });
        add(l, new Make() { public Platform make() { return new NeteaseDs(); } });     // 精确昵称
        add(l, new Make() { public Platform make() { return new Moyushe(); } });       // 直连（APK 逆出）

        // 音乐
        add(l, new Make() { public Platform make() { return new Netease(); } });       // 直连
        add(l, new Make() { public Platform make() { return new QQMusic(); } });       // 直连
        add(l, new Make() { public Platform make() { return new Kugou(); } });         // 直连
        add(l, new Make() { public Platform make() { return new Migu(); } });          // 直连

        // 论坛
        add(l, new Make() { public Platform make() { return new Tieba(); } });         // 直连
        add(l, new Make() { public Platform make() { return new Miyoushe(); } });      // 直连
        add(l, new Make() { public Platform make() { return new Juejin(); } });        // 直连
        add(l, new Make() { public Platform make() { return new Heybox(); } });        // 网页抓取

        // 其他
        add(l, new Make() { public Platform make() { return new Github(); } });        // 直连
        add(l, new Make() { public Platform make() { return new Gitee(); } });         // 直连

        // 用户自定义源（设置里加的）
        try {
            for (final com.sherlock.android.CustomSites.Site cs
                    : com.sherlock.android.CustomSites.enabled(
                        com.sherlock.android.Ctx.app())) {
                if (cs.enabled) {
                    add(l, new Make() {
                        public Platform make() {
                            return new com.sherlock.android.platform.CustomPlatform(cs);
                        }
                    });
                }
            }
        } catch (Throwable ignored) {}

        // 主页探测（Probes 那批中文站）——设置里可单独关掉
        if (Prefs.scanProbes(Ctx.app())) {
            for (final Probes.Rule pr : Probes.all()) {
                add(l, new Make() { public Platform make() { return new ProbePlatform(pr); } });
            }
        }

        all = l;
        return l;
    }

    private interface Make { Platform make(); }

    private static void add(List<Platform> l, Make m) {
        try {
            Platform p = m.make();
            l.add(p);
            byId.put(p.id, p);
        } catch (Throwable t) {
            failed.add(t.getClass().getSimpleName());
        }
    }

    public static Platform get(String id) {
        all();
        return byId.get(id);
    }

    public static List<Platform> byGroup(int gid) {
        List<Platform> r = new ArrayList<Platform>();
        for (Platform p : all()) if (p.groupId == gid) r.add(p);
        return r;
    }

    /** 构造失败的平台（给设置页显示）。 */
    public static List<String> failedIds() { all(); return failed; }

    /** 直连平台数（API 返回 JSON）。 */
    public static int countDirect() {
        int n = 0;
        for (Platform p : all()) if (WebExtract.has(p.id) == false) n++;
        return n;
    }

    /** 网页抓取平台数。 */
    public static int countWeb() {
        int n = 0;
        for (Platform p : all()) if (WebExtract.has(p.id)) n++;
        return n;
    }

    /** 需要登录的平台。 */
    public static List<Platform> needLogin() {
        List<Platform> r = new ArrayList<Platform>();
        for (Platform p : all()) if (p.needsLogin) r.add(p);
        return r;
    }

    public static final String[] GROUP_NAMES = { "短视频平台", "音乐平台", "论坛平台", "其他平台" };
}
