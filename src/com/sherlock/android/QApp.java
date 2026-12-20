package com.sherlock.android;

import android.app.Application;

/**
 * 进程入口。崩溃处理器必须在任何界面代码之前装好 —— 否则 Application 初始化阶段的
 * 异常会让 App 连「错误页」都出不来，用户只看到闪退。
 */
public class QApp extends Application {

    public static final String APP_NAME = "Sherlock";

    public static final String VERSION = "3.0.7-android";

    @Override
    public void onCreate() {
        super.onCreate();
        try { Crash.install(this); } catch (Throwable ignored) {}
        try { Ctx.init(this); } catch (Throwable ignored) {}
    }
}
