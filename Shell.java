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
    private static R adb(String line, long killMs, long lockMs) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) return AdbShell.exec(line, killMs, lockMs);
        R r = new R();
        try {
            // thread utama: tunggu paling lama 3 dtk supaya layar tidak membeku
            return ADB_EX.submit(() -> AdbShell.exec(line, killMs, lockMs)).get(3, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable e) { r.out = String.valueOf(e.getMessage()); }
        return r;
    }

    static R run(String line) { return run(line, 15000, 20000); }

    /** Perintah berat/opsional: batas waktu pendek dan tidak antre lama di belakang perintah lain. */
    static R runT(String line, long ms) { return run(line, ms, ms); }

    /** Dipakai OPTIMEZ: selama > 0, pembacaan latar (CPU, FPS, foreground) dilewati. */
    static final java.util.concurrent.atomic.AtomicInteger HOLD = new java.util.concurrent.atomic.AtomicInteger();

    /** Pembacaan berkala (CPU, FPS, foreground): langsung dilewati bila jalur ADB sedang dipakai perintah lain, tidak pernah antre. */
    static R runQ(String line, long ms) {
        R r = new R();
        if (HOLD.get() > 0) { r.out = "ADB sibuk"; return r; }
        return run(line, ms, 0);
    }

    /** Pembacaan berkala yang penting (FPS): boleh menunggu giliran sebentar, tidak langsung dilewati saat jalur ADB dipakai pembaca lain. */
    static R runW(String line, long killMs, long waitMs) {
        R r = new R();
        if (HOLD.get() > 0) { r.out = "ADB sibuk"; return r; }
        return run(line, killMs, waitMs);
    }

    private static R run(String line, long killMs, long lockMs) {
        R r = new R();
        if (AdbShell.connected()) return adb(line, killMs, lockMs);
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
