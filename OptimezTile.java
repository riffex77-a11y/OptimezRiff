package com.optimezriff.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.io.File;
import java.io.FileOutputStream;

// Ubin Quick Settings: OPTIMEZ sekali ketuk dari panel notifikasi, tanpa membuka aplikasi.
public class OptimezTile extends TileService {
    final Handler h = new Handler(Looper.getMainLooper());
    boolean busy = false;

    Icon bolt() {
        Bitmap bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        Path pa = new Path();
        pa.moveTo(52, 8); pa.lineTo(16, 56); pa.lineTo(40, 56); pa.lineTo(36, 88); pa.lineTo(72, 40); pa.lineTo(48, 40);
        pa.close();
        new Canvas(bm).drawPath(pa, p);
        return Icon.createWithBitmap(bm);
    }

    void set(int state, String label) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(state);
        t.setLabel(label);
        t.setIcon(bolt());
        t.updateTile();
    }

    @Override public void onStartListening() { if (!busy) set(Tile.STATE_INACTIVE, "OPTIMEZ"); }

    @Override public void onClick() {
        if (busy) return;
        busy = true;
        set(Tile.STATE_ACTIVE, "Memproses...");
        final Context c = getApplicationContext();
        new Thread(() -> {
            String res;
            try { res = optimize(c); } catch (Throwable e) { res = "Gagal"; }
            final String r = res;
            h.post(() -> {
                busy = false;
                set(Tile.STATE_ACTIVE, r);
                h.postDelayed(() -> { if (!busy) set(Tile.STATE_INACTIVE, "OPTIMEZ"); }, 4000);
            });
        }).start();
    }

    static String optimize(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long before = mi.availMem;
        for (ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(c.getPackageName())) continue;
            am.killBackgroundProcesses(a.packageName);
        }
        // Bila ADB nirkabel tersambung, tutup juga proses latar yang tidak terjangkau API biasa
        if (Shell.ready()) Shell.runT("am kill-all", 5000);
        wipe(c.getCacheDir());
        wipe(c.getExternalCacheDir());
        trim(c);
        try { Thread.sleep(700); } catch (InterruptedException e) { }
        am.getMemoryInfo(mi);
        long mb = Math.max(0, (mi.availMem - before) >> 20);
        return "RAM +" + mb + " MB";
    }

    static void wipe(File d) {
        File[] k = d == null ? null : d.listFiles();
        if (k == null) return;
        for (File f : k) {
            if (f.isDirectory()) wipe(f);
            f.delete();
        }
    }

    static void trim(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        File f = new File(c.getCacheDir(), "trim.tmp");
        try {
            StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
            long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
            long free = new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes();
            if (can - free < (16L << 20)) return;
            try (FileOutputStream o = new FileOutputStream(f)) {
                sm.allocateBytes(o.getFD(), can - (64L << 20));
            }
        } catch (Exception e) {
        } finally { f.delete(); }
    }
}
