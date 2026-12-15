package com.optimezriff.app;

import android.app.ActivityManager;
import android.app.Service;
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
}
