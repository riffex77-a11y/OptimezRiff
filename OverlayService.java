package com.optimezriff.app;

import android.app.ActivityManager;
import android.app.Service;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.io.File;
import java.io.FileOutputStream;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

public class OverlayService extends Service {
    WindowManager wm;
    TextView tv;
    Handler h = new Handler(Looper.getMainLooper());
    volatile long ping = -1;
    boolean alive = true;
    int breakMin = 0;
    int pos = 0;
    WindowManager.LayoutParams lp;
    long start = System.currentTimeMillis();
    Runnable tick = new Runnable() {
        public void run() {
            if (!alive) return;
            update();
            probe();
            h.postDelayed(this, 3000);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        breakMin = i != null ? i.getIntExtra("brk", 0) : 0;
        pos = i != null ? i.getIntExtra("pos", 0) : 0;
        applyPos();
        start = System.currentTimeMillis();
        return START_NOT_STICKY;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tv = new TextView(this);
        tv.setTextColor(0xFFE8ECF6);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(22, 10, 22, 10);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC07090F);
        bg.setCornerRadius(30);
        bg.setStroke(2, 0x887C5CFF);
        tv.setBackground(bg);
        lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 24; lp.y = 60;
        try { wm.addView(tv, lp); } catch (Exception e) { stopSelf(); return; }
        h.post(tick);
    }

    void applyPos() {
        if (lp == null || tv == null) return;
        lp.gravity = pos == 1 ? (Gravity.TOP | Gravity.END) : pos == 2 ? (Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL) : (Gravity.TOP | Gravity.START);
        lp.x = pos == 2 ? 0 : 24;
        lp.y = pos == 2 ? 48 : 60;
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    void update() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = -1; float t = 0;
        if (b != null) {
            int lv = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            pct = lv * 100 / sc;
            t = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        }
        boolean rest = breakMin > 0 && (System.currentTimeMillis() - start) / 60000 >= breakMin;
        long mins = (System.currentTimeMillis() - start) / 60000;
        tv.setTextColor(rest ? 0xFFFFB02E : t >= 42 ? 0xFFFF7A8A : 0xFFE8ECF6);
        tv.setText(String.format(Locale.US, "PING %s   RAM %.1fG   %.0f\u00B0C   %d%%   %dm",
            ping > 0 ? ping + "ms" : "-", mi.availMem / 1073741824f, t, pct, mins) + (rest ? "   ISTIRAHAT DULU" : ""));
    }

    void probe() {
        new Thread(() -> {
            try (Socket s = new Socket()) {
                long t = System.nanoTime();
                s.connect(new InetSocketAddress("8.8.8.8", 53), 1500);
                ping = (System.nanoTime() - t) / 1000000;
            } catch (Exception e) { ping = -1; }
        }).start();
    }

    @Override public void onDestroy() {
        alive = false;
        h.removeCallbacks(tick);
        try { wm.removeView(tv); } catch (Exception e) { }
        super.onDestroy();
    }
    // Ubin Quick Settings: OPTIMEZ sekali ketuk dari panel notifikasi, tanpa membuka aplikasi.
    public static class OptimezTile extends TileService {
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
                    sm.allocateBytes(o.getFD(), can - (8L << 20));
                }
            } catch (Exception e) {
            } finally { f.delete(); }
        }
    }
}
