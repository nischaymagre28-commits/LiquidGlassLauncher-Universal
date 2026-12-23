package com.liquidglass.launcher;

import android.app.Application;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

public class LiquidGlassApp extends Application {
    private static final String TAG = "LiquidGlassApp";
    private static LiquidGlassApp sInstance;
    public static final String CRASH_LOG_FILE = "last_crash.txt";

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        installCrashHandler();
    }

    public static LiquidGlassApp get() {
        return sInstance;
    }

    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                String report = buildCrashReport(thread, throwable);
                Log.e(TAG, report);
                File f = new File(getFilesDir(), CRASH_LOG_FILE);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(report.getBytes(StandardCharsets.UTF_8));
                }
                Intent intent = new Intent(this, CrashActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.putExtra("error", report);
                startActivity(intent);
                try {
                    Thread.sleep(350);
                } catch (InterruptedException ignored) {
                }
            } catch (Throwable inner) {
                if (previous != null) {
                    previous.uncaughtException(thread, throwable);
                    return;
                }
            }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(1);
        });
    }

    public static String buildCrashReport(Thread thread, Throwable t) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("Liquid Glass Launcher Crash Report");
        pw.println("Device: " + Build.MANUFACTURER + " " + Build.MODEL);
        pw.println("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("ABI: " + (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0
                ? String.join(", ", Build.SUPPORTED_ABIS) : Build.CPU_ABI));
        pw.println("Thread: " + (thread != null ? thread.getName() : "unknown"));
        pw.println();
        t.printStackTrace(pw);
        pw.flush();
        return sw.toString();
    }
}
