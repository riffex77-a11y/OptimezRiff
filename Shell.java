package com.optimezriff.app;

import android.content.pm.PackageManager;
import java.io.InputStream;
import rikka.shizuku.Shizuku;

/** Eksekusi perintah shell: lewat Shizuku bila siap, lalu ADB nirkabel bawaan, kalau tidak sebagai aplikasi biasa. Dipakai Activity dan Service. */
final class Shell {
    static final class R { int rc = -1; String out = ""; }

    private Shell() { }

    /** Shizuku aktif dan sudah diizinkan. */
    static boolean shizukuReady() {
        try { return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    /** Hak shell tersedia: lewat Shizuku, atau lewat ADB nirkabel bawaan (tanpa Shizuku). */
    static boolean ready() {
        return shizukuReady() || AdbShell.connected();
    }

    private static final java.util.concurrent.ExecutorService ADB_EX = java.util.concurrent.Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "adb-exec");
        t.setDaemon(true);
        return t;
    });

    /** Soket tidak boleh dipakai di thread utama (NetworkOnMainThreadException), jadi dari sana dijalankan di thread lain. */
    private static R adb(String line) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) return AdbShell.exec(line);
        R r = new R();
        try {
            return ADB_EX.submit(() -> AdbShell.exec(line)).get(20, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable e) { r.out = String.valueOf(e.getMessage()); }
        return r;
    }

    static R run(String line) {
        R r = new R();
        if (!shizukuReady() && AdbShell.connected()) return adb(line);
        try {
            Process p;
            if (shizukuReady()) {
                java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
                m.setAccessible(true);
                p = (Process) m.invoke(null, new Object[]{new String[]{"sh", "-c", line + " 2>&1"}, null, null});
            } else {
                p = new ProcessBuilder("sh", "-c", line + " 2>&1").start();
            }
            StringBuilder sb = new StringBuilder();
            try (InputStream in = p.getInputStream()) {
                byte[] b = new byte[4096]; int k;
                while ((k = in.read(b)) > 0) sb.append(new String(b, 0, k));
            }
            r.rc = p.waitFor();
            r.out = sb.toString();
            p.destroy();
        } catch (Throwable e) { r.out = String.valueOf(e.getMessage()); }
        return r;
    }
}
