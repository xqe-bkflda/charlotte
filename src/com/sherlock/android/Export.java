package com.sherlock.android;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 结果导出：一次搜索的全部命中 → 本地文件。
 *
 * <p>两种格式同时写（用户不用选）：
 * <ul>
 *   <li>{@code .txt} —— sherlock 那套终端版式，直接能看能贴</li>
 *   <li>{@code .json} —— 结构化，方便脚本再处理</li>
 * </ul>
 *
 * <p>落盘位置按 Android 版本分：
 * <ul>
 *   <li>API 29+：App 专属外部目录 {@code Android/data/com.sherlock.android/files/exports}，
 *       不需要任何权限，用户能从文件管理器进得去</li>
 *   <li>API 24–28：{@code /sdcard/Download/Sherlock}，WRITE_EXTERNAL_STORAGE 已声明</li>
 * </ul>
 */
public final class Export {

    /** 一条导出记录。 */
    public static final class Row {
        public final String site;
        public final Hit hit;
        public Row(String site, Hit hit) { this.site = site; this.hit = hit; }
    }

    private Export() {}

    /**
     * 导出目录 —— **必须是用户能在文件管理器里看见的地方**。
     *
     * <p>v2.0 初版写到 {@code Android/data/com.sherlock.android/files/exports}，结果是：
     * Android 11+ 的文件管理器不允许进 {@code Android/data}，用户在手机里翻不到，
     * 于是「没见到保存到本地的地方」。现在统一落到公共下载目录。
     *
     * <ul>
     *   <li>API 29+：{@code /sdcard/Download/Sherlock}，走 MediaStore 不需要权限</li>
     *   <li>API 24–28：同一个路径，WRITE_EXTERNAL_STORAGE 已声明</li>
     * </ul>
     */
    public static File dir(Context c) {
        File base = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS), "Sherlock");
        if (!base.exists()) { try { base.mkdirs(); } catch (Throwable ignored) {} }
        if (!base.canWrite()) {
            // 实在写不了（极少数 ROM）再退回 App 专属目录，至少别丢结果
            File fb = c.getExternalFilesDir(null);
            if (fb != null) {
                File alt = new File(fb, "exports");
                if (!alt.exists()) { try { alt.mkdirs(); } catch (Throwable ignored) {} }
                return alt;
            }
        }
        return base;
    }

    /** 写 txt + json，返回写出的文件（txt 在前）。 */
    public static List<File> write(Context c, String keyword,
                                   List<Row> rows, List<String> errs) throws Exception {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String safe = keyword == null ? "unknown" : keyword.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (safe.length() > 40) safe = safe.substring(0, 40);
        File d = dir(c);

        File txt = new File(d, "sherlock-" + safe + "-" + stamp + ".txt");
        writeText(txt, keyword, rows, errs);

        File json = new File(d, "sherlock-" + safe + "-" + stamp + ".json");
        writeJson(json, keyword, rows, errs);

        File html = new File(d, "sherlock-" + safe + "-" + stamp + ".html");
        writeHtml(html, keyword, rows, errs);

        List<File> out = new ArrayList<File>();
        out.add(html);   // html 放第一个：分享面板默认给最直观的那个
        out.add(txt);
        out.add(json);
        return out;
    }

    /** 支持的导出格式。 */
    public static final String FMT_HTML = "HTML";
    public static final String FMT_TXT  = "TXT";
    public static final String FMT_JSON = "JSON";

    /** 只写用户选的那一种格式，返回写出的文件。 */
    public static File writeOne(Context c, String keyword, List<Row> rows,
                                List<String> errs, String fmt) throws Exception {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String safe = keyword == null ? "unknown" : keyword.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (safe.length() > 40) safe = safe.substring(0, 40);
        File d = dir(c);
        String ext;
        if (FMT_TXT.equals(fmt)) ext = "txt";
        else if (FMT_JSON.equals(fmt)) ext = "json";
        else ext = "html";
        File f = new File(d, "sherlock-" + safe + "-" + stamp + "." + ext);
        if (FMT_TXT.equals(fmt)) writeText(f, keyword, rows, errs);
        else if (FMT_JSON.equals(fmt)) writeJson(f, keyword, rows, errs);
        else writeHtml(f, keyword, rows, errs);
        return f;
    }

    /** 该格式对应的 MIME，分享时按实际格式给，不再写死 text/plain。 */
    public static String mimeOf(String fmt) {
        if (FMT_TXT.equals(fmt)) return "text/plain";
        if (FMT_JSON.equals(fmt)) return "application/json";
        return "text/html";
    }

    private static void writeText(File f, String kw, List<Row> rows, List<String> errs) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("# Sherlock ").append(version()).append(" · 用户名检索结果\n");
        sb.append("# username: ").append(kw).append('\n');
        sb.append("# time: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date())).append('\n');
        sb.append("# results: ").append(rows.size()).append('\n');
        sb.append('\n');
        sb.append("[*] checking username ").append(kw).append('\n');

        String lastSite = null;
        for (Row r : rows) {
            if (lastSite == null || !lastSite.equals(r.site)) {
                if (lastSite != null) sb.append('\n');
                lastSite = r.site;
            }
            Hit h = r.hit;
            sb.append("[+] ").append(r.site).append(": ")
              .append(h.name.length() > 0 ? h.name : h.handle).append('\n');
            StringBuilder d = new StringBuilder();
            if (h.meta.length() > 0) d.append(h.meta);
            if (h.handle.length() > 0) {
                if (d.length() > 0) d.append(" · ");
                d.append(h.handle);
            }
            if (h.desc.length() > 0) {
                if (d.length() > 0) d.append(" · ");
                d.append(h.desc);
            }
            if (d.length() > 0) sb.append("    ").append(d).append('\n');
            if (h.url.length() > 0) sb.append("    ").append(h.url).append('\n');
        }

        if (!errs.isEmpty()) {
            sb.append('\n');
            for (String e : errs) sb.append("[-] ").append(e).append('\n');
        }
        sb.append('\n');
        sb.append("[*] search completed · ").append(rows.size()).append(" results\n");

        FileOutputStream fo = new FileOutputStream(f);
        try {
            OutputStreamWriter w = new OutputStreamWriter(fo, "UTF-8");
            w.write(sb.toString());
            w.flush();
        } finally {
            try { fo.close(); } catch (Throwable ignored) {}
        }
    }

    /**
     * HTML 报告 —— 参照 maigret 的 {@code --html} 输出做的单文件版本。
     *
     * <p>特点：没有任何外部依赖（不引 CDN、不引字体、不引 JS 库），
     * 整个文件可以离线双击打开，也可以直接发微信/邮件给别人看。
     *
     * <p>结构：顶部标题 + 统计卡 → 按平台分组的命中卡片 → 底部失败清单 + 免责声明。
     * 响应式（@media），手机竖屏一列、横屏两列。
     */
    private static void writeHtml(File f, String kw, List<Row> rows, List<String> errs)
            throws Exception {
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());

        // 按平台分组（保持首次出现顺序）
        // 采集端 p.label 曾与实际命中错位（斗鱼数据显示成 AcFun、百度贴吧数据显示成掘金）。
        // 这里一律以命中链接的域名为准重新归类，域名认不出来才回退到采集时的 r.site。
        java.util.LinkedHashMap<String, List<Row>> groups =
                new java.util.LinkedHashMap<String, List<Row>>();
        for (Row r : rows) {
            String site = siteFromUrl(r.hit == null ? null : r.hit.url, r.site);
            List<Row> l = groups.get(site);
            if (l == null) { l = new ArrayList<Row>(); groups.put(site, l); }
            l.add(r);
        }

        StringBuilder h = new StringBuilder(8192);
        h.append("<!doctype html>\n<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">\n");
        h.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n");
        h.append("<title>").append(hEsc(kw)).append(" · Sherlock</title>\n");
        h.append("<style>\n").append(CSS).append("\n</style></head><body>\n");

        h.append("<header><div class=\"wrap\">\n");
        h.append("<div class=\"brand\">Sherlock<span class=\"v\">")
         .append(hEsc(version())).append("</span></div>\n");
        h.append("<h1>").append(hEsc(kw)).append("</h1>\n");
        h.append("<div class=\"meta\">").append(hEsc(stamp)).append("</div>\n");
        h.append("<div class=\"stats\">\n");
        h.append("<div class=\"stat\"><b>").append(rows.size())
         .append("</b><span>条命中</span></div>\n");
        h.append("<div class=\"stat\"><b>").append(groups.size())
         .append("</b><span>个平台</span></div>\n");
        h.append("<div class=\"stat\"><b>").append(errs.size())
         .append("</b><span>个失败</span></div>\n");
        h.append("</div></div></header>\n");

        h.append("<main class=\"wrap\">\n");

        for (java.util.Map.Entry<String, List<Row>> e : groups.entrySet()) {
            String site = e.getKey();
            List<Row> list = e.getValue();
            h.append("<section>\n<h2><i style=\"background:").append(brandHex(site))
             .append("\"></i>").append(hEsc(site))
             .append("<em>").append(list.size()).append("</em></h2>\n<div class=\"grid\">\n");
            for (Row r : list) {
                Hit hit = r.hit;
                String name = hit.name.length() > 0 ? hit.name : hit.handle;
                h.append("<article class=\"card\">\n");
                h.append("<div class=\"ava\" style=\"background:").append(brandHex(site))
                 .append("\">").append(hEsc(firstChar(name))).append("</div>\n");
                h.append("<div class=\"cbody\">\n");
                h.append("<div class=\"cname\">").append(hEsc(name)).append("</div>\n");
                StringBuilder sub = new StringBuilder();
                if (hit.meta.length() > 0) sub.append(hit.meta);
                if (hit.handle.length() > 0) {
                    if (sub.length() > 0) sub.append(" · ");
                    sub.append(hit.handle);
                }
                if (sub.length() > 0) {
                    h.append("<div class=\"cmeta\">").append(hEsc(sub.toString())).append("</div>\n");
                }
                if (hit.desc.length() > 0) {
                    h.append("<div class=\"cdesc\">").append(hEsc(hit.desc)).append("</div>\n");
                }
                if (hit.url.length() > 0) {
                    h.append("<a class=\"curl\" href=\"").append(hEsc(hit.url))
                     .append("\" target=\"_blank\" rel=\"noreferrer noopener\">")
                     .append(hEsc(shortUrl(hit.url))).append("</a>\n");
                }
                h.append("</div></article>\n");
            }
            h.append("</div></section>\n");
        }

        if (rows.isEmpty()) {
            h.append("<section><div class=\"empty\">没有命中任何账号。</div></section>\n");
        }

        if (!errs.isEmpty()) {
            h.append("<section><h2 class=\"errh\"><i style=\"background:#f85149\"></i>")
             .append("未完成的来源<em>").append(errs.size()).append("</em></h2>\n");
            h.append("<div class=\"errs\">\n");
            for (String e : errs) h.append("<div class=\"err\">").append(hEsc(e)).append("</div>\n");
            h.append("</div></section>\n");
        }

        h.append("<footer><p>").append(hEsc(SHORT_NOTE)).append("</p>\n");
        h.append("<p class=\"gen\">由 Sherlock ").append(hEsc(version()))
         .append(" 生成 · ").append(hEsc(stamp)).append("</p></footer>\n");
        h.append("</main></body></html>\n");

        FileOutputStream fo = new FileOutputStream(f);
        try {
            OutputStreamWriter w = new OutputStreamWriter(fo, "UTF-8");
            w.write(h.toString());
            w.flush();
        } finally {
            try { fo.close(); } catch (Throwable ignored) {}
        }
    }

    private static final String SHORT_NOTE =
        "本报告只包含各平台公开可见的信息，所有请求均来自导出者的本机，"
      + "不经过任何第三方服务器。请勿将本报告用于骚扰、跟踪或侵犯他人隐私。"
      + "结果准确性由各平台决定，不作保证。";

    /** 报告样式：纸面编辑风，与 App 一致，零外部依赖。 */
    private static final String CSS =
        ":root{--bg:#F6F3EC;--sf:#FCFAF5;--sf2:#F1EDE3;--bd:#DDD6C7;"
      + "--tx:#1C1A17;--t2:#4A453D;--td:#7D766A;--ac:#B03A2E;--ok:#2F6B45}\n"
      + "*{box-sizing:border-box;margin:0;padding:0}\n"
      + "body{background:var(--bg);color:var(--tx);font:14px/1.65 -apple-system,"
      + "BlinkMacSystemFont,'Segoe UI','PingFang SC','Hiragino Sans GB',"
      + "'Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased}\n"
      + ".wrap{max-width:1080px;margin:0 auto;padding:0 20px}\n"
      + "header{padding:36px 0 22px;border-bottom:1px solid var(--bd)}\n"
      + ".brand{font-size:12px;color:var(--ac);letter-spacing:.08em;font-weight:600}\n"
      + ".brand .v{margin-left:8px;color:var(--td);font-weight:400}\n"
      + "h1{font-family:Georgia,'Songti SC','Noto Serif CJK SC',serif;font-size:30px;"
      + "font-weight:700;margin:8px 0 6px;word-break:break-all}\n"
      + ".meta{color:var(--td);font-size:12px}\n"
      + ".stats{display:flex;gap:0;margin-top:18px;flex-wrap:wrap;"
      + "border-top:1px solid var(--bd)}\n"
      + ".stat{padding:12px 24px 4px 0;min-width:96px}\n"
      + ".stat b{display:block;font-size:24px;font-family:Georgia,serif;"
      + "color:var(--tx);font-weight:700}\n"
      + ".stat span{font-size:11px;color:var(--td)}\n"
      + "main{padding:26px 0 40px}\n"
      + "section{margin-bottom:28px}\n"
      + "h2{font-family:Georgia,'Songti SC',serif;font-size:17px;color:var(--tx);"
      + "display:flex;align-items:center;gap:8px;margin-bottom:8px;font-weight:700;"
      + "padding-bottom:8px;border-bottom:1px solid var(--bd)}\n"
      + "h2 i{width:8px;height:8px;border-radius:2px;display:inline-block;"
      + "background:var(--ac)}\n"
      + "h2 em{margin-left:auto;font-style:normal;font-size:11px;color:var(--td);"
      + "font-family:-apple-system,sans-serif;font-weight:400}\n"
      + ".grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(300px,1fr));"
      + "gap:0 24px}\n"
      + ".card{display:flex;gap:12px;border-bottom:1px solid var(--bd);"
      + "padding:12px 0;transition:background .15s}\n"
      + ".ava{width:34px;height:34px;border-radius:8px;flex:0 0 34px;display:flex;"
      + "align-items:center;justify-content:center;color:#fff;font-weight:700;"
      + "font-size:15px}\n"
      + ".cbody{min-width:0;flex:1}\n"
      + ".cname{font-weight:600;font-size:14px;word-break:break-all}\n"
      + ".cmeta{font-size:11.5px;color:var(--td);margin-top:2px;"
      + "overflow:hidden;text-overflow:ellipsis;white-space:nowrap}\n"
      + ".cdesc{font-size:11.5px;color:var(--td);margin-top:4px;display:-webkit-box;"
      + "-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}\n"
      + ".curl{display:block;font-size:11px;color:var(--ac);margin-top:5px;"
      + "text-decoration:none;overflow:hidden;text-overflow:ellipsis;"
      + "white-space:nowrap}\n"
      + ".curl:hover{text-decoration:underline}\n"
      + ".empty{padding:40px;text-align:center;color:var(--td);"
      + "border:1px dashed var(--bd);border-radius:8px}\n"
      + ".errh i{background:#A32A1F}\n"
      + ".errs{border-top:1px solid var(--bd)}\n"
      + ".err{font-size:11.5px;color:var(--td);padding:6px 0;"
      + "border-bottom:1px solid var(--bd);word-break:break-all}\n"
      + ".err:last-child{border-bottom:0}\n"
      + "footer{border-top:1px solid var(--bd);padding:20px 0 40px;color:var(--td);"
      + "font-size:11px;line-height:1.7}\n"
      + "footer .gen{margin-top:8px;color:var(--td)}\n"
      + "@media(max-width:520px){.grid{grid-template-columns:1fr}h1{font-size:24px}"
      + ".wrap{padding:0 14px}}\n"
      + "@media print{body{background:#fff;color:#111}header{background:#fff}"
      + ".card,.stat,.errs{background:#fff;border-color:#ddd}}";

    /**
     * 按命中链接的域名推断真实平台名。
     *
     * <p>采集阶段各平台并发回填，早期版本出现过 p.label 与命中数据错位：
     * 斗鱼的链接被记到 AcFun 组、百度贴吧的链接被记到掘金组、GitHub 的链接被记到 LOFTER 组。
     * 导出时以 URL 为准重新归类，链接认不出来才退回采集时的名字。
     */
    private static String siteFromUrl(String url, String fallback) {
        if (url == null || url.length() == 0) return fallback;
        String s = url.toLowerCase(java.util.Locale.US);
        // 顺序有讲究：先匹配更具体的二级域名，再匹配通用域名。
        if (s.contains("douyin.com")) return "抖音";
        if (s.contains("bilibili.com") || s.contains("b23.tv")) return "bilibili";
        if (s.contains("douyu.com")) return "斗鱼";
        if (s.contains("acfun.cn") || s.contains("acfun.com")) return "AcFun";
        if (s.contains("kuaishou.com") || s.contains("chenzhongtech.com")) return "快手";
        if (s.contains("xiaohongshu.com") || s.contains("xhslink.com")) return "小红书";
        if (s.contains("weibo.com") || s.contains("weibo.cn")) return "微博";
        if (s.contains("douban.com")) return "豆瓣";
        if (s.contains("zhihu.com")) return "知乎";
        if (s.contains("tieba.baidu.com") || s.contains("tieba.com")) return "百度贴吧";
        if (s.contains("baidu.com")) return "百度";
        if (s.contains("juejin.cn")) return "掘金";
        if (s.contains("github.com")) return "GitHub";
        if (s.contains("gitee.com")) return "Gitee";
        if (s.contains("taptap.cn") || s.contains("taptap.io")) return "TapTap";
        if (s.contains("youku.com")) return "优酷";
        if (s.contains("iqiyi.com")) return "爱奇艺";
        if (s.contains("163.com")) return "网易云音乐";
        if (s.contains("qq.com")) return "腾讯";
        if (s.contains("toutiao.com")) return "今日头条";
        if (s.contains("lofter.com")) return "LOFTER";
        if (s.contains("heybox.com")) return "小黑盒";
        if (s.contains("skland.com")) return "森空岛";
        if (s.contains("kurogames.com") || s.contains("库街区")) return "库街区";
        if (s.contains("miyoushe.com") || s.contains("mihoyo.com")) return "米游社";
        if (s.contains("kugou.com")) return "酷狗音乐";
        if (s.contains("migu.cn") || s.contains("migu.com")) return "咪咕音乐";
        return fallback;
    }

    /** 平台名 → 品牌色（和 App 里一致）。 */
    private static String brandHex(String site) {
        if (site == null) return "#57606a";
        if (site.contains("抖音")) return "#161823";
        if (site.contains("快手")) return "#ff4906";
        if (site.contains("B站") || site.contains("bilibili")) return "#fb7299";
        if (site.contains("微博")) return "#e6162d";
        if (site.contains("豆瓣")) return "#2e963d";
        if (site.contains("知乎")) return "#0084ff";
        if (site.contains("TapTap")) return "#12b7f5";
        if (site.contains("优酷")) return "#1ba5e0";
        if (site.contains("腾讯")) return "#ff7a00";
        if (site.contains("头条")) return "#f04142";
        if (site.contains("网易")) return "#c20c0c";
        if (site.contains("GitHub")) return "#57606a";
        if (site.contains("掘金")) return "#1e80ff";
        if (site.contains("贴吧")) return "#2a6be4";
        if (site.contains("小黑盒")) return "#d29922";
        if (site.contains("AcFun")) return "#fd4c5c";
        if (site.contains("斗鱼")) return "#ff5d23";
        if (site.contains("小红书")) return "#ff2442";
        if (site.contains("爱奇艺")) return "#00be06";
        if (site.contains("百度贴吧")) return "#2a6be4";
        if (site.contains("百度")) return "#2932e1";
        if (site.contains("LOFTER")) return "#03a9f4";
        if (site.contains("Gitee")) return "#c71d23";
        if (site.contains("森空岛")) return "#31c27c";
        if (site.contains("库街")) return "#66ccff";
        int h = 0;
        for (int i = 0; i < site.length(); i++) h = h * 31 + site.charAt(i);
        String[] pal = {"#57606a", "#2a6be4", "#c20c0c", "#d29922", "#31c27c", "#7c6bff"};
        return pal[Math.abs(h) % pal.length];
    }

    private static String firstChar(String s) {
        if (s == null || s.length() == 0) return "?";
        int cp = s.codePointAt(0);
        return new String(Character.toChars(cp)).toUpperCase();
    }

    private static String shortUrl(String u) {
        String s = u.replace("https://", "").replace("http://", "");
        return s.length() > 64 ? s.substring(0, 61) + "…" : s;
    }

    /** HTML 转义。 */
    private static String hEsc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '&': b.append("&amp;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&#39;"); break;
                default:
                    if (ch < 0x20 && ch != '\n') b.append(' ');
                    else b.append(ch);
            }
        }
        return b.toString();
    }

    /**
     * 手写 JSON——不依赖 org.json。
     *
     * <p>理由：导出是纯字符串拼装，用库反而在单元环境下踩 Android stub
     * （{@code org.json.JSONObject} 在 host JVM 里是 {@code RuntimeException: Stub!}），
     * 手写之后这个模块在任何环境都能直接跑通验证。
     */
    private static void writeJson(File f, String kw, List<Row> rows, List<String> errs) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"app\": \"").append(esc("Sherlock")).append("\",\n");
        sb.append("  \"version\": \"").append(esc(version())).append("\",\n");
        sb.append("  \"username\": \"").append(esc(kw == null ? "" : kw)).append("\",\n");
        sb.append("  \"time\": \"").append(new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                .format(new Date())).append("\",\n");
        sb.append("  \"count\": ").append(rows.size()).append(",\n");
        sb.append("  \"results\": [");
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (i > 0) sb.append(',');
            sb.append("\n    {");
            sb.append("\"platform\":\"").append(esc(r.site)).append("\",");
            sb.append("\"name\":\"").append(esc(r.hit.name)).append("\",");
            sb.append("\"handle\":\"").append(esc(r.hit.handle)).append("\",");
            sb.append("\"meta\":\"").append(esc(r.hit.meta)).append("\",");
            sb.append("\"desc\":\"").append(esc(r.hit.desc)).append("\",");
            sb.append("\"url\":\"").append(esc(r.hit.url)).append("\"");
            sb.append('}');
        }
        sb.append(rows.isEmpty() ? "],\n" : "\n  ],\n");
        sb.append("  \"errors\": [");
        for (int i = 0; i < errs.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("\n    \"").append(esc(errs.get(i))).append("\"");
        }
        sb.append(errs.isEmpty() ? "]\n" : "\n  ]\n");
        sb.append("}\n");

        FileOutputStream fo = new FileOutputStream(f);
        try {
            OutputStreamWriter w = new OutputStreamWriter(fo, "UTF-8");
            w.write(sb.toString());
            w.flush();
        } finally {
            try { fo.close(); } catch (Throwable ignored) {}
        }
    }

    /** JSON 字符串转义。 */
    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) b.append(String.format(Locale.US, "\\u%04x", (int) ch));
                    else b.append(ch);
            }
        }
        return b.toString();
    }

    private static String version() {
        try { return QApp.VERSION; } catch (Throwable t) { return "3.0.7-android"; }
    }

    /** 分享/打开用。 */
    public static Intent shareIntent(File f, String mime) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_STREAM, Uri.fromFile(f));
        return i;
    }
}
