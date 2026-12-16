package com.optimezriff.app;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.pm.PackageManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import java.io.File;
import org.json.JSONObject;
import java.io.FileOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class OverlayService extends Service {
    static final int RED = 0xFFFF0A3C, AMBER = 0xFFFFB02E, CYAN = 0xFF22D3EE, GREY = 0xFF8A93AB, WHITE = 0xFFE8ECF6;
    WindowManager wm;
    TextView tv;
    GradientDrawable bg;
    WindowManager.LayoutParams lp;
    Handler h = new Handler(Looper.getMainLooper());
    volatile long ping = -1;
    volatile int fps = -1;
    boolean showFps = false, fpsBusy = false;
    String layer = null;
    long layerTry = 0, lastScan = 0, lastMaxTs = 0, lastMaxChange = 0, lastGfx = 0, lastGfxTime = 0;
    volatile String fpsNote = "";
    int fn = 0;
    boolean alive = true;
    String game = "";
    String fg = "";
    boolean seen = false, shown = true;
    int miss = 0, n = 0;
    long usageFrom = 0, awaySince = 0;
    int skin = 0, size = 1, alpha = 100;
    // crosshair + laporan sesi (v2.11)
    static final int[] XHC = {0xFFFF0A3C, 0xFF22D3EE, 0xFF8AFF00, 0xFFFFD60A, 0xFFFFFFFF, 0xFFFF2BD6};
    boolean mon = true;
    int xhStyle = 0, xhColor = 0, xhSize = 1;
    XhView xh;
    WindowManager.LayoutParams xlp;
    float lastT = 0, repTMax = 0, repTSum = 0;
    int lastPct = -1, repB0 = -1, repTN = 0, repFN = 0, repFMin = 0, repPN = 0;
    long repPSum = 0, repFSum = 0, repSaved = 0;
    static OverlayService inst;
    int sx, sy;
    float dx, dy;
    long start = System.currentTimeMillis();
    Runnable tick = new Runnable() {
        public void run() {
            if (!alive) return;
            watch();
            if (shown && (n++ % 7) == 0) { update(); probe(); repTick(); }
            if (shown && showFps && (fn++ % 3) == 0) sampleFps();
            boolean idle = !shown && awaySince > 0 && System.currentTimeMillis() - awaySince > 30000;
            h.postDelayed(this, idle ? 1500 : 400);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (!alive) return START_NOT_STICKY;
        game = i != null && i.getStringExtra("pkg") != null ? i.getStringExtra("pkg") : "";
        skin = i != null ? i.getIntExtra("skin", 0) : 0;
        size = i != null ? i.getIntExtra("size", 1) : 1;
        alpha = i != null ? Math.max(30, Math.min(100, i.getIntExtra("alpha", 100))) : 100;
        mon = i == null || i.getBooleanExtra("mon", true);
        xhStyle = i != null ? Math.max(0, Math.min(4, i.getIntExtra("xh", 0))) : 0;
        xhColor = i != null ? Math.max(0, Math.min(5, i.getIntExtra("xhc", 0))) : 0;
        xhSize = i != null ? Math.max(0, Math.min(2, i.getIntExtra("xhs", 1))) : 1;
        repReset();
        start = System.currentTimeMillis();
        showFps = pr().getBoolean("ovfps", false);
        fps = -1; fpsNote = ""; layer = null; layerTry = 0; lastScan = 0; lastMaxTs = 0; lastMaxChange = 0; lastGfx = 0; lastGfxTime = 0;
        usageFrom = start - 5000; fg = ""; seen = false; miss = 0; awaySince = 0;
        setShown(true);
        applyStyle();
        applyXh();
        update();
        return START_NOT_STICKY;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tv = new TextView(this);
        tv.setTextColor(WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(22, 10, 22, 10);
        bg = new GradientDrawable();
        bg.setColor(0xE6050507);
        bg.setCornerRadius(8);
        bg.setStroke(2, CYAN);
        tv.setBackground(bg);
        lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 24; lp.y = 60;
        // Geser dengan jari ke mana saja; ketuk dua kali untuk kembali ke posisi awal
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) { resetPos(); return true; }
        });
        tv.setOnTouchListener((v, e) -> {
            gd.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    sx = lp.x; sy = lp.y; dx = e.getRawX(); dy = e.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lp.x = skin == 2 ? 0 : sx + (int) (e.getRawX() - dx);
                    lp.y = sy + (int) (e.getRawY() - dy);
                    clampPos();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    savePos();
                    return true;
            }
            return false;
        });
        inst = this;
        try { wm.addView(tv, lp); } catch (Exception e) { alive = false; stopSelf(); return; }
        h.post(tick);
    }

    // Skin: 0 = Minimal, 1 = HUD, 2 = Bar
    void applyStyle() {
        if (lp == null || tv == null) return;
        boolean bar = skin == 2, hud = skin == 1;
        lp.width = bar ? WindowManager.LayoutParams.MATCH_PARENT : WindowManager.LayoutParams.WRAP_CONTENT;
        loadPos();
        tv.setGravity(bar ? Gravity.CENTER : Gravity.START);
        tv.setTypeface(hud ? Typeface.MONOSPACE : Typeface.DEFAULT, Typeface.BOLD);
        float k = size == 0 ? 0.85f : size == 2 ? 1.25f : 1f;
        tv.setTextSize((hud ? 10.5f : 11f) * k);
        tv.setPadding((int) ((hud ? 28 : 22) * k), (int) ((hud ? 18 : 10) * k), (int) ((hud ? 28 : 22) * k), (int) ((hud ? 18 : 10) * k));
        tv.setAlpha(alpha / 100f);
        bg.setCornerRadius(bar ? 0 : 8);
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    SharedPreferences pr() { return getSharedPreferences("opz", MODE_PRIVATE); }

    void loadPos() {
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = skin == 2 ? 0 : pr().getInt("ovx", 24);
        lp.y = pr().getInt("ovy", 60);
    }

    void savePos() { pr().edit().putInt("ovx", lp.x).putInt("ovy", lp.y).apply(); }

    void resetPos() {
        pr().edit().remove("ovx").remove("ovy").apply();
        loadPos();
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    // Jaga overlay tetap di dalam layar (juga setelah layar diputar)
    void clampPos() {
        if (lp == null || tv == null) return;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int mx = Math.max(0, dm.widthPixels - Math.max(tv.getWidth(), 1));
        int my = Math.max(0, dm.heightPixels - Math.max(tv.getHeight(), 1));
        lp.x = skin == 2 ? 0 : Math.min(Math.max(lp.x, 0), mx);
        lp.y = Math.min(Math.max(lp.y, 0), my);
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    void add(SpannableStringBuilder sb, String k, String v, int c, boolean nl) {
        int a = sb.length();
        sb.append(k);
        sb.setSpan(new ForegroundColorSpan(GREY), a, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int b = sb.length();
        sb.append(v);
        sb.setSpan(new ForegroundColorSpan(c), b, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (nl) sb.append("\n");
    }

    void update() {
        if (tv == null) return;
        clampPos();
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
        lastT = t; lastPct = pct;
        long mins = (System.currentTimeMillis() - start) / 60000;
        float gb = mi.availMem / 1073741824f;
        int state = t >= 42 ? RED : t >= 38 ? AMBER : CYAN;   // warna tepi ikut kondisi (Aura)
        bg.setStroke(2, state);
        String pg = ping > 0 ? ping + "ms" : "-";
        String fs = fps >= 0 ? String.valueOf(fps) : (fpsNote.isEmpty() ? "--" : fpsNote);
        int fc = fps < 0 ? (fpsNote.isEmpty() ? WHITE : AMBER) : fps < 30 ? RED : fps < 50 ? AMBER : WHITE;
        if (skin == 1) {
            SpannableStringBuilder sb = new SpannableStringBuilder();
            if (showFps) add(sb, "FPS  ", fs, fc, true);
            add(sb, "PING ", ping > 0 ? ping + " ms" : "--", ping >= 100 ? RED : ping >= 50 ? AMBER : WHITE, true);
            add(sb, "RAM  ", String.format(Locale.US, "%.1f GB", gb), WHITE, true);
            add(sb, "SUHU ", String.format(Locale.US, "%.0f\u00B0C", t), t >= 42 ? RED : t >= 38 ? AMBER : WHITE, true);
            add(sb, "BATT ", pct + "%", WHITE, true);
            add(sb, "MAIN ", mins + " mnt", WHITE, false);
            tv.setTextColor(WHITE);
            tv.setText(sb);
        } else if (skin == 2) {
            tv.setTextColor(WHITE);
            tv.setText((showFps ? "FPS " + fs + "  |  " : "") + String.format(Locale.US, "PING %s  |  RAM %.1fG  |  %.0f\u00B0C  |  %d%%  |  %dm", pg, gb, t, pct, mins));
        } else {
            tv.setTextColor(t >= 42 ? RED : WHITE);
            tv.setText((showFps ? "FPS " + fs + "   " : "") + String.format(Locale.US, "PING %s   RAM %.1fG   %.0f\u00B0C   %d%%   %dm", pg, gb, t, pct, mins));
        }
    }

    boolean hasUsage() {
        try {
            AppOpsManager a = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            int m = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
            return m == AppOpsManager.MODE_ALLOWED
                || (m == AppOpsManager.MODE_DEFAULT && checkSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED);
        } catch (Throwable e) { return false; }
    }

    void setShown(boolean on) {
        shown = on;
        if (tv != null) tv.setVisibility(on && mon ? View.VISIBLE : View.GONE);
        if (xh != null) xh.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    // Crosshair: tembus sentuhan, di tengah layar
    void applyXh() {
        if (wm == null) return;
        if (xhStyle == 0) {
            if (xh != null) { try { wm.removeView(xh); } catch (Exception e) { } xh = null; }
            return;
        }
        float k = xhSize == 0 ? 0.8f : xhSize == 2 ? 1.35f : 1f;
        int px = (int) (46 * getResources().getDisplayMetrics().density * k);
        if (xh == null) {
            xh = new XhView(this);
            xlp = new WindowManager.LayoutParams(px, px,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
            xlp.gravity = Gravity.CENTER;
            xh.cfg(xhStyle, XHC[xhColor], k);
            try { wm.addView(xh, xlp); } catch (Exception e) { xh = null; return; }
        } else {
            xlp.width = px; xlp.height = px;
            xh.cfg(xhStyle, XHC[xhColor], k);
            try { wm.updateViewLayout(xh, xlp); } catch (Exception e) { }
        }
        xh.setVisibility(shown ? View.VISIBLE : View.GONE);
    }

    static final class XhView extends View {
        int style = 1, color = 0xFFFF0A3C;
        float k = 1f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        XhView(Context c) { super(c); }
        void cfg(int s, int c, float kk) { style = s; color = c; k = kk; invalidate(); }
        void arms(Canvas c, float cx, float cy, float a, float b) {
            c.drawLine(cx - b, cy, cx - a, cy, p); c.drawLine(cx + a, cy, cx + b, cy, p);
            c.drawLine(cx, cy - b, cx, cy - a, p); c.drawLine(cx, cy + a, cx, cy + b, p);
        }
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density * k;
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            for (int pass = 0; pass < 2; pass++) {
                boolean dark = pass == 0;
                p.setColor(dark ? 0xCC000000 : color);
                p.setStrokeWidth((dark ? 4.4f : 2f) * d);
                p.setStrokeCap(Paint.Cap.ROUND);
                if (style == 1) {
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy, (dark ? 4f : 2.6f) * d, p);
                } else if (style == 2) {
                    p.setStyle(Paint.Style.STROKE);
                    arms(c, cx, cy, 4f * d, 13f * d);
                } else if (style == 3) {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawCircle(cx, cy, 11f * d, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy, (dark ? 3.2f : 1.8f) * d, p);
                } else {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawCircle(cx, cy, 8f * d, p);
                    arms(c, cx, cy, 11f * d, 19f * d);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy, (dark ? 3.2f : 1.6f) * d, p);
                }
            }
        }
    }

    // Laporan sesi: dirata-rata selama overlay tampil, disimpan ke prefs "rep" (dibaca JS saat kembali ke aplikasi)
    void repReset() {
        lastT = 0; lastPct = -1; repTMax = 0; repTSum = 0; repTN = 0; repPSum = 0; repPN = 0;
        repFSum = 0; repFN = 0; repFMin = 0; repB0 = -1; repSaved = System.currentTimeMillis();
    }

    void repTick() {
        if (lastPct < 0) return;
        if (repB0 < 0) repB0 = lastPct;
        repTN++; repTSum += lastT; repTMax = Math.max(repTMax, lastT);
        if (ping > 0) { repPSum += ping; repPN++; }
        int f = fps;
        if (showFps && f > 0) { repFSum += f; repFN++; repFMin = repFMin == 0 ? f : Math.min(repFMin, f); }
        if (System.currentTimeMillis() - repSaved > 60000) repSave();
    }

    void repSave() {
        repSaved = System.currentTimeMillis();
        if (repTN == 0 || game.isEmpty() || game.equals("__test__")) return;
        try {
            JSONObject o = new JSONObject();
            o.put("p", game); o.put("t0", start); o.put("d", repTN * 2800L); o.put("n", repTN);
            o.put("fa", repFN > 0 ? Math.round(repFSum / (float) repFN) : -1);
            o.put("fm", repFN > 0 ? repFMin : -1);
            o.put("pa", repPN > 0 ? Math.round(repPSum / (float) repPN) : -1);
            o.put("tm", Math.round(repTMax * 10) / 10.0);
            o.put("ta", Math.round(repTSum / repTN * 10) / 10.0);
            o.put("b0", repB0); o.put("b1", lastPct);
            pr().edit().putString("rep", o.toString()).apply();
        } catch (Exception e) { }
    }

    // Pantau aplikasi di layar: overlay disembunyikan begitu game ditinggalkan, dan dihentikan bila terlalu lama pergi
    void watch() {
        if (game.equals("__test__")) {   // pratinjau dari Game-Labs: berhenti sendiri setelah 12 detik
            if (System.currentTimeMillis() - start > 12000) stopSelf();
            return;
        }
        if (game.isEmpty() || !hasUsage()) return;
        try {
            UsageStatsManager u = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents ev = u.queryEvents(usageFrom, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                int ty = e.getEventType();
                String pk = e.getPackageName();
                if (ty == UsageEvents.Event.MOVE_TO_FOREGROUND) fg = pk;
                else if (ty == UsageEvents.Event.MOVE_TO_BACKGROUND && pk != null && pk.equals(fg)) fg = "";
            }
            usageFrom = now - 1500;
            if (game.equals(fg)) {
                seen = true; miss = 0; awaySince = 0;
                if (!shown) { setShown(true); update(); }
            } else if (seen || now - start > 25000) {
                if (++miss >= 2) {
                    if (shown) setShown(false);
                    if (awaySince == 0) awaySince = now;
                    else if (now - awaySince > 180000) stopSelf();
                }
            }
        } catch (Throwable e) { }
    }

    void setFps(boolean on) {
        showFps = on;
        if (!on) { fps = -1; fpsNote = ""; }
        if (shown) update();
    }

    // FPS game lewat SurfaceFlinger (butuh Shizuku). Upaya terbaik: tergantung versi Android dan jenis rendering game.
    // Bila gagal, fpsNote berisi alasannya (tampil di overlay menggantikan "--").
    void setFpsState(int v, String note) {
        boolean ch = v != fps || !note.equals(fpsNote);
        fps = v; fpsNote = note;
        if (ch && alive && shown) update();
    }

    void sampleFps() {
        if (fpsBusy) return;
        if (game.isEmpty() || game.equals("__test__")) { setFpsState(-1, ""); return; }
        if (!Shell.ready()) { setFpsState(-1, "Shizuku"); return; }
        fpsBusy = true;
        final String g = game;
        new Thread(() -> {
            int v = -1; String note = "";
            try {
                long now = System.currentTimeMillis();
                boolean rescan = layer == null ? now - layerTry > 3000
                    : (now - lastScan > 15000 || (fps >= 0 && fps <= 2 && now - lastScan > 4000));
                if (rescan) {
                    layerTry = now; lastScan = now;
                    String[] r = pickLayer(g);
                    layer = r[0];
                    if (layer == null) note = r[1];
                    else { v = Integer.parseInt(r[1]); lastMaxTs = 0; lastMaxChange = now; }
                } else if (layer != null) {
                    Sample sm = sample(layer);
                    if (sm == null) { layer = null; note = "data"; }   // layer berganti (mis. game dibuka ulang): cari lagi
                    else {
                        if (sm.max != lastMaxTs) { lastMaxTs = sm.max; lastMaxChange = now; }
                        v = now - lastMaxChange > 2000 ? 0 : fpsOf(sm);   // tak ada frame baru > 2 dtk
                    }
                } else {
                    note = fpsNote;   // menunggu jeda sebelum mencari layer lagi
                }
                if (layer == null) {   // cadangan: game yang digambar lewat HWUI terbaca di gfxinfo
                    int g2 = gfxFps(g, now);
                    if (g2 >= 0) { v = g2; note = ""; }
                }
            } catch (Throwable e) { note = "error"; }
            final int fv = v; final String fn2 = note;
            fpsBusy = false;
            h.post(() -> { if (alive) setFpsState(fv, fn2); });
        }).start();
    }

    // Cadangan bila layer SurfaceFlinger tak terbaca: selisih "Total frames rendered" dari gfxinfo (hanya untuk aplikasi HWUI).
    int gfxFps(String pkg, long now) {
        String out = Shell.run("dumpsys gfxinfo " + pkg).out;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Total frames rendered:\\s*(\\d+)").matcher(out);
        if (!m.find()) return -1;
        long tot = Long.parseLong(m.group(1));
        int r = -1;
        if (lastGfxTime > 0 && tot > lastGfx && now - lastGfxTime >= 500)
            r = (int) Math.min(240, Math.round((tot - lastGfx) * 1000.0 / (now - lastGfxTime)));
        lastGfx = tot; lastGfxTime = now;
        return r;
    }

    static final class Sample { long max, min; int n; }

    // Daftar layer milik game, diurutkan dari yang paling mungkin (SurfaceView + BLAST di depan).
    static List<String> findLayers(String pkg) {
        String[] ls = Shell.run("dumpsys SurfaceFlinger --list").out.split("\n");
        final List<String[]> found = new ArrayList<>();
        for (String raw : ls) {
            String l = raw.trim();
            if (!l.contains(pkg) || l.contains("'")) continue;
            if (l.startsWith("Background for") || l.startsWith("Bounds for") || l.contains("Splash Screen")
                || l.contains("ActivityRecordInputSink") || l.contains("Letterbox") || l.startsWith("Task=")) continue;
            int score = 1;
            if (l.contains("(BLAST)")) score += 1;
            if (l.startsWith("SurfaceView")) score += 2;
            found.add(new String[]{String.valueOf(9 - score), l});
        }
        Collections.sort(found, (x, y) -> x[0].compareTo(y[0]));
        List<String> out = new ArrayList<>();
        for (String[] f : found) { if (!out.contains(f[1])) out.add(f[1]); if (out.size() >= 6) break; }
        return out;
    }

    // Coba beberapa kandidat lalu pilih yang FPS-nya tertinggi (layer gambar game, bukan jendela UI).
    // Hasil: {layer atau null, fps atau alasan gagal}
    static String[] pickLayer(String pkg) {
        List<String> cs = findLayers(pkg);
        if (cs.isEmpty()) return new String[]{null, "layer"};
        Sample[] sm = new Sample[cs.size()];
        long gmax = 0;
        for (int i = 0; i < cs.size(); i++) { sm[i] = sample(cs.get(i)); if (sm[i] != null) gmax = Math.max(gmax, sm[i].max); }
        int bi = -1, bf = -1;
        for (int i = 0; i < cs.size(); i++) {
            if (sm[i] == null) continue;
            int f = gmax - sm[i].max > 2_000_000_000L ? 0 : fpsOf(sm[i]);   // layer yang berhenti menggambar dianggap 0
            if (f > bf) { bf = f; bi = i; }
        }
        if (bi < 0) return new String[]{null, "data"};
        return new String[]{cs.get(bi), String.valueOf(bf)};
    }

    // Baca cap waktu frame dari "--latency". Kolom actualPresent dipakai dulu; bila kosong, frameReady atau desiredPresent.
    static Sample sample(String layer) {
        String[] ls = Shell.run("dumpsys SurfaceFlinger --latency '" + layer + "'").out.split("\n");
        long[][] cols = new long[3][ls.length];
        int[] cnt = new int[3];
        for (int i = 1; i < ls.length; i++) {
            String[] p = ls[i].trim().split("\\s+");
            if (p.length < 3) continue;
            for (int k = 0; k < 3; k++) {
                try {
                    long t = Long.parseLong(p[k]);
                    if (t > 0 && t != Long.MAX_VALUE) cols[k][cnt[k]++] = t;
                } catch (NumberFormatException e) { }
            }
        }
        int[] order = {1, 2, 0};
        for (int k : order) {
            if (cnt[k] < 2) continue;
            long max = 0;
            for (int i = 0; i < cnt[k]; i++) max = Math.max(max, cols[k][i]);
            Sample s = new Sample();
            s.max = max; s.min = max;
            for (int i = 0; i < cnt[k]; i++) if (cols[k][i] >= max - 1_000_000_000L) { s.n++; s.min = Math.min(s.min, cols[k][i]); }
            return s;
        }
        return null;
    }

    static int fpsOf(Sample s) {
        if (s.n < 2 || s.max == s.min) return 0;
        return (int) Math.min(240, Math.round((s.n - 1) * 1e9 / (s.max - s.min)));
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
        repSave();
        if (xh != null) { try { wm.removeView(xh); } catch (Exception e) { } xh = null; }
        if (inst == this) inst = null;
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
