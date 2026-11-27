package com.charlotte.android.net;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

/** Minimal HTTP client on top of HttpURLConnection. No third-party deps. */
public final class Http {

    public static final String UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    public static final class Resp {
        public final int code;
        public final String body;
        public final Map<String, String> headers;
        Resp(int c, String b, Map<String, String> h) { code = c; body = b; headers = h; }
        public boolean ok() { return code >= 200 && code < 400; }
    }

    private Http() {}

    public static Resp get(String url, Map<String, String> headers, String cookie) {
        return request("GET", url, null, headers, cookie, "application/json");
    }

    public static Resp get(String url) { return get(url, null, null); }

    /** 桌面浏览器 UA（部分站按 UA 返回不同 HTML，移动 UA 拿到的只是壳）。 */
    public static final String UA_DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    /** 抓 HTML（Accept: text/html + 桌面 UA）。 */
    public static Resp getHtml(String url, Map<String, String> headers, String cookie) {
        Map<String, String> h = headers == null ? new HashMap<String, String>() : headers;
        if (!h.containsKey("User-Agent")) h.put("User-Agent", UA_DESKTOP);
        h.put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        h.put("Accept-Language", "zh-CN,zh;q=0.9");
        return request("GET", url, null, h, cookie, "text/html");
    }

    public static Resp postForm(String url, String body, Map<String, String> headers, String cookie) {
        return request("POST", url, body, headers, cookie, "application/x-www-form-urlencoded");
    }

    public static Resp postJson(String url, String body, Map<String, String> headers, String cookie) {
        return request("POST", url, body, headers, cookie, "application/json");
    }

    /** 部分国内 CDN（如 mobilecdn.kugou.com）证书链不匹配，需要关掉校验。 */
    private static javax.net.ssl.SSLSocketFactory insecureFactory;

    private static synchronized javax.net.ssl.SSLSocketFactory insecure() {
        if (insecureFactory != null) return insecureFactory;
        try {
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(null, new javax.net.ssl.TrustManager[] { new javax.net.ssl.X509TrustManager() {
                public void checkClientTrusted(java.security.cert.X509Certificate[] c, String a) {}
                public void checkServerTrusted(java.security.cert.X509Certificate[] c, String a) {}
                public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                    return new java.security.cert.X509Certificate[0];
                }
            } }, new java.security.SecureRandom());
            insecureFactory = ctx.getSocketFactory();
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
        return insecureFactory;
    }

    /** 关掉 TLS 校验的 GET，仅用于证书异常的国内 CDN。 */
    public static Resp getInsecure(String url, Map<String, String> headers, String cookie) {
        javax.net.ssl.HttpsURLConnection c = null;
        try {
            c = (javax.net.ssl.HttpsURLConnection) new URL(url).openConnection();
            c.setSSLSocketFactory(insecure());
            c.setHostnameVerifier(new javax.net.ssl.HostnameVerifier() {
                public boolean verify(String h, javax.net.ssl.SSLSession s) { return true; }
            });
            c.setRequestMethod("GET");
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "*/*");
            if (cookie != null && cookie.length() > 0) c.setRequestProperty("Cookie", cookie);
            if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getValue() != null) c.setRequestProperty(e.getKey(), e.getValue());
            }
            int code = c.getResponseCode();
            InputStream in = (code >= 400) ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : read(in);
            Map<String, String> hs = new HashMap<String, String>();
            return new Resp(code, text, hs);
        } catch (Throwable t) {
            return new Resp(0, "ERR " + t.getClass().getSimpleName() + ": " + t.getMessage(), new HashMap<String, String>());
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    public static Resp request(String method, String url, String body,
                               Map<String, String> headers, String cookie, String contentType) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "*/*");
            c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
            c.setRequestProperty("Accept-Encoding", "gzip, deflate");
            if (contentType != null && body != null) c.setRequestProperty("Content-Type", contentType);
            if (cookie != null && cookie.length() > 0) c.setRequestProperty("Cookie", cookie);
            if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getValue() != null) c.setRequestProperty(e.getKey(), e.getValue());
            }
            if (body != null) {
                c.setDoOutput(true);
                byte[] raw = body.getBytes("UTF-8");
                c.setFixedLengthStreamingMode(raw.length);
                OutputStream os = c.getOutputStream();
                os.write(raw);
                os.flush();
                os.close();
            }
            int code = c.getResponseCode();
            InputStream in = (code >= 400) ? c.getErrorStream() : c.getInputStream();
            String text;
            try {
                text = in == null ? "" : read(in);
            } catch (Throwable t) {
                // 读 body 失败但响应头已经拿到了 —— 保留真实状态码，
                // 不要因为读流异常把它抹成 0（那样排查时完全看不出是 200 还是 403）。
                text = "";
            }
            Map<String, String> hs = new HashMap<String, String>();
            for (Map.Entry<String, java.util.List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() != null && e.getValue() != null && !e.getValue().isEmpty()) {
                    hs.put(e.getKey().toLowerCase(java.util.Locale.ROOT), e.getValue().get(0));
                }
            }
            return new Resp(code, text, hs);
        } catch (Throwable t) {
            return new Resp(0, "ERR " + t.getClass().getSimpleName() + ": " + t.getMessage(), new HashMap<String, String>());
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    /**
     * 读完整流并解码。
     *
     * <p>**必须自己判 gzip**：服务器常常不管有没有发 `Accept-Encoding` 就压回来
     * （今日头条就是），不解压就是一堆乱码 —— 之前头条直连返回「过短」正是这个原因。
     */
    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        // 注意是 != -1：read() 返回 0 是合法的「暂时没数据」，用 > 0 会提前截断 body，
        // 截断的 gzip 再解压就抛 EOF，整个请求变成 code=0（这就是「HTTP 0」的来源之一）。
        while ((n = in.read(buf)) != -1) {
            if (n > 0) bo.write(buf, 0, n);
        }
        in.close();
        byte[] raw = bo.toByteArray();

        if (raw.length > 2 && (raw[0] & 0xFF) == 0x1F && (raw[1] & 0xFF) == 0x8B) {
            // gzip：解压失败不能连累整个请求，退回原始字节（至少还能当文本看）
            try {
                java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(
                        new java.io.ByteArrayInputStream(raw));
                ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length * 4);
                byte[] b2 = new byte[16384];
                int m;
                while ((m = gz.read(b2)) != -1) {
                    if (m > 0) out.write(b2, 0, m);
                }
                gz.close();
                raw = out.toByteArray();
            } catch (Throwable ignored) {
                // 保持原样
            }
        } else if (raw.length > 2 && (raw[0] & 0xFF) == 0x78
                && (raw[1] & 0xFF) == 0x9C || (raw.length > 2 && (raw[0] & 0xFF) == 0x78
                && (raw[1] & 0xFF) == 0x01) || (raw.length > 2 && (raw[0] & 0xFF) == 0x78
                && (raw[1] & 0xFF) == 0xDA)) {
            try {
                java.util.zip.InflaterInputStream inf = new java.util.zip.InflaterInputStream(
                        new java.io.ByteArrayInputStream(raw));
                ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length * 4);
                byte[] b2 = new byte[16384];
                int m;
                while ((m = inf.read(b2)) != -1) {
                    if (m > 0) out.write(b2, 0, m);
                }
                inf.close();
                raw = out.toByteArray();
            } catch (Throwable ignored) {
            }
        }
        return new String(raw, "UTF-8");
    }

    public static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    /** 短超时 GET（批量探测用）。 */
    public static Resp getFast(String url, Map<String, String> headers, String cookie, int timeoutMs) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setRequestMethod("GET");
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
            if (cookie != null && cookie.length() > 0) c.setRequestProperty("Cookie", cookie);
            if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getValue() != null) c.setRequestProperty(e.getKey(), e.getValue());
            }
            int code = c.getResponseCode();
            InputStream in = (code >= 400) ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : read(in);
            return new Resp(code, text, new HashMap<String, String>());
        } catch (Throwable t) {
            return new Resp(0, "", new HashMap<String, String>());
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    public static Map<String, String> h(String... kv) {
        Map<String, String> m = new HashMap<String, String>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }
}
