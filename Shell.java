package com.optimezriff.app;

import java.io.InputStream;

/** Eksekusi perintah shell: lewat ADB nirkabel bawaan bila tersambung, kalau tidak sebagai aplikasi biasa. Dipakai Activity dan Service. */
final class Shell {
    static final class R { int rc = -1; String out = ""; }

    private Shell() { }

    /** Hak shell tersedia lewat ADB nirkabel bawaan. */
    static boolean ready() {
        return AdbShell.connected();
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
        if (AdbShell.connected()) return adb(line);
        try {
            Process p = new ProcessBuilder("sh", "-c", line + " 2>&1").start();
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
