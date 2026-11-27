package com.charlotte.android;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 全局未捕获异常兜底。
 *
 * <p>没有真机 / 没有 logcat 的时候，崩溃是黑盒。这里把堆栈同时：
 *  1. 写到 {@code files/crash.txt}（下次启动读出来直接显示在主界面顶部）；
 *  2. 落一份到外部 {@code /sdcard/Download/DSH-Go/charlotte-crash.txt}，取出来贴给开发看。
 *
 * <p>install() 必须在 Application/Activity 的最前面调用，否则捕获不到更早的崩溃。
 */
public final class Crash {

    private static File lastFile;

    private Crash() {}

    public static void install(final Context app) {
        final Context ctx = app.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();

        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try { save(ctx, t, e); } catch (Throwable ignored) {}
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    private static synchronized void save(Context ctx, Thread t, Throwable e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("=== Charlotte 崩溃报告 ===");
        pw.println("时间: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
        pw.println("线程: " + (t == null ? "?" : t.getName()));
        pw.println("设备: " + Build.MANUFACTURER + " " + Build.MODEL
                 + " / Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("应用: " + QApp.APP_NAME + " " + QApp.VERSION);
        pw.println();
        e.printStackTrace(pw);
        pw.flush();
        String text = sw.toString();

        // 1) 内部存储，启动时读出来显示
        try {
            FileOutputStream fo = ctx.openFileOutput("crash.txt", Context.MODE_PRIVATE);
            fo.write(text.getBytes("UTF-8"));
            fo.close();
        } catch (Throwable ignored) {}

        // 2) 应用专属外部目录（免权限，Android 10+ 也能写）
        try {
            File dir = ctx.getExternalFilesDir(null);
            if (dir != null) {
                File out = new File(dir, "crash.txt");
                FileOutputStream fo = new FileOutputStream(out, true);
                fo.write(("\n\n" + text).getBytes("UTF-8"));
                fo.close();
                lastFile = out;
            }
        } catch (Throwable ignored) {}

        // 3) 公共下载目录（老系统能写；新系统失败就算了，上面那份一定在）
        try {
            File dir = new File("/sdcard/Download/DSH-Go");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, "charlotte-crash.txt");
            FileOutputStream fo = new FileOutputStream(out, true);
            fo.write(("\n\n" + text).getBytes("UTF-8"));
            fo.close();
            if (lastFile == null) lastFile = out;
        } catch (Throwable ignored) {}
    }

    /** 上次有没有崩溃过；有就返回堆栈文本，没有返回 null。 */
    public static String takeLast(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), "crash.txt");
            if (!f.exists() || f.length() == 0) return null;
            byte[] buf = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(buf);
            in.close();
            f.delete();
            return n <= 0 ? null : new String(buf, 0, n, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static File lastFile() { return lastFile; }
}
