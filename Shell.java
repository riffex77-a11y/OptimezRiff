package com.optimezriff.app;

import android.content.pm.PackageManager;
import java.io.InputStream;
import rikka.shizuku.Shizuku;

/** Eksekusi perintah shell: lewat Shizuku bila siap, kalau tidak sebagai aplikasi biasa. Dipakai Activity dan Service. */
final class Shell {
    static final class R { int rc = -1; String out = ""; }

    private Shell() { }

    static boolean ready() {
        try { return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    static R run(String line) {
        R r = new R();
        try {
            Process p;
            if (ready()) {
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
