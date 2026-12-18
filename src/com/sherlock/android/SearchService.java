package com.sherlock.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/**
 * 前台服务：搜索期间把进程优先级抬到 FOREGROUND，并（在部分 ROM 上）持有
 * 一个可见通知，避免用户按 Home 之后系统把 WebView 整个冻掉。
 *
 * <p>为什么必须有它：Android 10+ 有 Background Activity Launch 限制，
 * 后台调 {@code startActivity} 会被直接拒。v2.0 已经把整个网页队列收进一个
 * Activity 内部跑（不再反复 startActivity），但 WebView 的渲染/JS 计时器在
 * 后台仍会被 Doze / App Standby 降频。前台服务是唯一稳定的解法。
 *
 * <p>targetSdk 34 要求前台服务声明类型 —— 这里用 specialUse（纯本地计算，
 * 不涉及 location/camera/mic）。低版本自动忽略。
 */
public class SearchService extends Service {

    public static final String CHANNEL = "charlotte_search";
    public static final int NOTI_ID = 0x5EAC;

    public static void start(Context c, String keyword) {
        try {
            Intent i = new Intent(c, SearchService.class);
            i.putExtra("kw", keyword);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {}
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, SearchService.class)); } catch (Throwable ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String kw = intent == null ? "" : intent.getStringExtra("kw");
        boolean ok = false;
        try { ok = goForeground(kw); } catch (Throwable ignored) {}
        if (!ok) {
            // startForeground 没成功（缺权限/ROM 拒绝）：立刻停掉自己，
            // 否则系统会在 5 秒后抛 ForegroundServiceDidNotStartInTimeException
            // 把整个进程带走（用户看到的就是「一点搜索就退出」）。
            try { stopSelf(startId); } catch (Throwable ignored) {}
        }
        return START_NOT_STICKY;
    }

    private boolean goForeground(String kw) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "搜索中",
                        NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle("Sherlock 正在搜索")
         .setContentText(kw == null || kw.length() == 0 ? "扫描各平台公开账号…" : "关键词：" + kw)
         .setSmallIcon(android.R.drawable.ic_menu_search)
         .setOngoing(true)
         .setOnlyAlertOnce(true);
        Notification n = b.build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTI_ID, n,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTI_ID, n);
            }
            return true;
        } catch (Throwable t) {
            // 旧 ROM 不认类型参数时退回两参版本
            try {
                startForeground(NOTI_ID, n);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        try { stopForeground(true); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
