package com.charlotte.android;

import android.content.Context;
import android.content.Intent;

/**
 * 全局状态持有者：进程内单例，避免静态初始化顺序问题导致的 NPE / ExceptionInInitializerError。
 *
 * <p>之前 Logins.init() 在 Activity.onCreate 里调用，但 Registry 的静态字段
 * （all / byId）在第一次访问前可能是 null —— 如果任何平台构造函数或静态块抛异常，
 * 整个类初始化失败，之后每次访问都抛 NoClassDefFoundError，表现就是「一打开就崩」。
 * 这里把所有初始化收敛到一个方法，单点 try/catch，坏掉一个不影响其它。
 */
public final class Ctx {

    private static Context app;
    private static String initError;
    private static boolean ready;

    private Ctx() {}

    /** 幂等；异常不外抛，记录到 initError。 */
    public static synchronized void init(Context c) {
        if (ready) return;
        app = c.getApplicationContext();
        StringBuilder err = new StringBuilder();
        try {
            Crash.install(app);
        } catch (Throwable t) {
            err.append("Crash.install: ").append(t).append("\n");
        }
        try {
            Logins.init(app);
        } catch (Throwable t) {
            err.append("Logins.init: ").append(t).append("\n");
        }
        try {
            Prefs.purgeLegacyToken(app);
        } catch (Throwable t) {
            err.append("Prefs.purgeLegacyToken: ").append(t).append("\n");
        }
        try {
            // 提前触发注册表，把平台构造异常在这里暴露出来
            Registry.all();
        } catch (Throwable t) {
            err.append("Registry.all: ").append(t).append("\n");
        }
        initError = err.length() == 0 ? null : err.toString();
        ready = true;
    }

    public static Context app() { return app; }

    public static String initError() { return initError; }

    /** 拉起某个 Activity 的安全包装。 */
    public static boolean start(Context from, Class<?> target, Intent fill) {
        try {
            Intent it = fill != null ? fill : new Intent(from, target);
            it.setClass(from, target);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            from.startActivity(it);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
