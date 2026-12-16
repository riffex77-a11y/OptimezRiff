package com.optimezriff.app;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.FileReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Game Space: tombol pemicu mengambang di tepi layar. Ketuk untuk membuka panel GAME CORNER
 * (refresh rate, monitor, DNS, crosshair, boost, kunci rotasi, DND, kunci kecerahan, respons sentuh,
 * tangkapan layar, tampilan ketukan, X-MODE). Tahan lama tombol pemicu untuk menutup Game Space.
 * Tanpa iklan, tanpa jaringan selain ping ke 8.8.8.8:53 untuk monitor.
 */
public class GameSpaceService extends Service {
    static final String ACT_STOP = "com.optimezriff.app.GS_STOP";
    static final String CH = "gamespace";
    static volatile boolean running = false;

    // id tile
    static final int HZ = 0, MON = 1, DNS = 2, XH = 3, BOOST = 4, ROT = 5, DND = 6, BR = 7, TOUCH = 8, SHOT = 9, TAPS = 10, EXIT = 11, NT = 12;
    static final String[] LABELS = {"Refresh Rate", "Monitor", "Tuner DNS", "Crosshair", "Boost Cepat", "Kunci Rotasi",
        "Jangan Ganggu", "Kunci Kecerahan", "Respons Sentuh", "Tangkapan Layar", "Tampilan Ketukan", "Keluar"};
    static final String[] DNS_H = {"dns.google", "one.one.one.one", "dns.adguard.com"};
    static final String[] DNS_N = {"Google", "Cloudflare", "AdGuard"};
    static final String[] XH_N = {"Mati", "Titik", "Plus", "Cincin"};

    final Handler h = new Handler(Looper.getMainLooper());
    WindowManager wm;
    SharedPreferences prefs;
    float dn = 3f;
    int accent = 0xFFFF0A3C;
    String pkg = "";
    String gameName = "";

    Trigger trig;
    WindowManager.LayoutParams tlp;
    FrameLayout panelRoot;
    boolean panelOn = false;
    final Tile[] T = new Tile[NT];
    TextView tvCpu, tvRam, tvPing, tvTemp, tvBat, xChip;

    TextView mon;
    WindowManager.LayoutParams mlp;
    boolean monOn = false;

    CrossView cross;
    WindowManager.LayoutParams clp;
    int crossStyle = 0;

    volatile int sCpu = -1, sRam = 0, sPing = -1, sBat = 0;
    volatile double sTemp = 0;
    long[] lastCpu = null;
    boolean tickOn = false;
    volatile boolean sampling = false;
    int tickN = 0;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("gs", MODE_PRIVATE);
        dn = getResources().getDisplayMetrics().density;
    }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        if (in != null && ACT_STOP.equals(in.getAction())) { stopSelf(); return START_NOT_STICKY; }
        String p = in == null ? null : in.getStringExtra("pkg");
        if (p != null && MainActivity.PKG_OK.matcher(p).matches()) pkg = p;
        String a = in == null ? null : in.getStringExtra("accent");
        if (a != null && !a.trim().isEmpty()) {
            try { accent = Color.parseColor(a.trim()); } catch (Exception e) { }
        }
        accent |= 0xFF000000;
        gameName = label(pkg);
        goForeground();
        if (!Settings.canDrawOverlays(this)) {
            toast("Izin Tampil di Atas Aplikasi belum aktif");
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (trig == null) buildTrigger();
            else { trig.invalidate(); if (panelOn) { hidePanel(); showPanel(); } }
            running = true;
        } catch (Throwable e) {
            toast("Gagal menampilkan overlay");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        h.postDelayed(() -> {
            if (trig == null) return;
            placeTrigger(prefs.getInt("side", 0), prefs.getFloat("fy", 0.38f));
            try { wm.updateViewLayout(trig, tlp); } catch (Throwable e) { }
            trig.invalidate();
            if (panelOn) { hidePanel(); showPanel(); }
        }, 350);
    }

    @Override public void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        hidePanel();
        removeMon();
        removeCross();
        if (trig != null) {
            try { wm.removeView(trig); } catch (Throwable e) { }
            trig = null;
        }
        super.onDestroy();
    }

    // ===== util =====
    int dp(float v) { return Math.round(v * dn); }

    void toast(final String m) {
        h.post(() -> Toast.makeText(getApplicationContext(), m, Toast.LENGTH_SHORT).show());
    }

    int ot() {
        return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
    }

    int[] scr() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);
        return new int[]{m.widthPixels, m.heightPixels};
    }

    String label(String p) {
        if (p == null || p.isEmpty()) return "";
        try {
            PackageManager pm = getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)));
        } catch (Throwable e) { return p; }
    }

    void goForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
            NotificationChannel c = new NotificationChannel(CH, "Game Space", NotificationManager.IMPORTANCE_LOW);
            c.setShowBadge(false);
            nm.createNotificationChannel(c);
        }
        PendingIntent stop = PendingIntent.getService(this, 1,
            new Intent(this, GameSpaceService.class).setAction(ACT_STOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Game Space aktif")
            .setContentText(gameName.isEmpty() ? "Ketuk tombol di tepi layar untuk membuka panel" : gameName)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Tutup", stop);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(7, n);
    }

    // ===== tombol pemicu =====
    void buildTrigger() {
        trig = new Trigger(this);
        tlp = new WindowManager.LayoutParams(dp(38), dp(46), ot(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        tlp.gravity = Gravity.TOP | Gravity.START;
        placeTrigger(prefs.getInt("side", 0), prefs.getFloat("fy", 0.38f));
        trig.setAlpha(0.9f);
        trig.setOnTouchListener(touch);
        wm.addView(trig, tlp);
        fade();
    }

    void placeTrigger(int side, float fy) {
        int[] s = scr();
        tlp.x = side == 0 ? 0 : s[0] - tlp.width;
        tlp.y = Math.max(0, Math.min(s[1] - tlp.height, (int) (fy * s[1])));
        if (trig != null) trig.side = side;
    }

    void clampT() {
        int[] s = scr();
        tlp.x = Math.max(0, Math.min(s[0] - tlp.width, tlp.x));
        tlp.y = Math.max(0, Math.min(s[1] - tlp.height, tlp.y));
    }

    void snap() {
        int[] s = scr();
        int side = (tlp.x + tlp.width / 2) < s[0] / 2 ? 0 : 1;
        float fy = tlp.y / (float) s[1];
        prefs.edit().putInt("side", side).putFloat("fy", fy).apply();
        placeTrigger(side, fy);
        try { wm.updateViewLayout(trig, tlp); } catch (Throwable e) { }
        trig.invalidate();
    }

    final Runnable fadeR = () -> { if (trig != null && !panelOn) trig.setAlpha(0.5f); };
    void fade() { h.removeCallbacks(fadeR); h.postDelayed(fadeR, 2500); }

    final View.OnTouchListener touch = new View.OnTouchListener() {
        float dx, dy;
        int sx, sy;
        boolean drag, lp;
        final Runnable longP = () -> { lp = true; toast("Game Space ditutup"); stopSelf(); };

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dx = e.getRawX(); dy = e.getRawY(); sx = tlp.x; sy = tlp.y;
                    drag = false; lp = false;
                    trig.setAlpha(1f);
                    h.postDelayed(longP, 1000);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float mx = e.getRawX() - dx, my = e.getRawY() - dy;
                    if (!drag && Math.hypot(mx, my) > dp(8)) { drag = true; h.removeCallbacks(longP); }
                    if (drag) {
                        tlp.x = (int) (sx + mx);
                        tlp.y = (int) (sy + my);
                        clampT();
                        try { wm.updateViewLayout(trig, tlp); } catch (Throwable ex) { }
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    h.removeCallbacks(longP);
                    if (lp) return true;
                    if (drag) snap(); else togglePanel();
                    fade();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(longP);
                    fade();
                    return true;
                default:
                    return false;
            }
        }
    };

    class Trigger extends View {
        int side = 0;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();

        Trigger(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), k = dn * 9;
            path.reset();
            if (side == 0) {
                path.moveTo(0, 0); path.lineTo(w - k, 0); path.lineTo(w, k); path.lineTo(w, hh - k); path.lineTo(w - k, hh); path.lineTo(0, hh);
            } else {
                path.moveTo(w, 0); path.lineTo(k, 0); path.lineTo(0, k); path.lineTo(0, hh - k); path.lineTo(k, hh); path.lineTo(w, hh);
            }
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xEE0B0B10);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dn * 1.6f);
            p.setColor(accent);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            float bw = dn * 3.2f, gap = dn * 2.2f, total = 4 * bw + 3 * gap;
            float x0 = (w - total) / 2f + (side == 0 ? -dn : dn), cy = hh / 2f;
            float[] ht = {10, 18, 26, 16};
            for (int i = 0; i < 4; i++) {
                p.setColor(i % 2 == 0 ? accent : 0xFFFFFFFF);
                float bh = dn * ht[i], x = x0 + i * (bw + gap);
                c.drawRect(x, cy - bh / 2, x + bw, cy + bh / 2, p);
            }
        }
    }

    // ===== panel GAME CORNER =====
    void togglePanel() { if (panelOn) hidePanel(); else showPanel(); }

    void showPanel() {
        if (panelOn) return;
        try {
            panelRoot = buildPanel();
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, ot(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
            wm.addView(panelRoot, lp);
            panelOn = true;
            if (trig != null) trig.setAlpha(1f);
            refreshTiles();
            startTick();
        } catch (Throwable e) {
            panelRoot = null;
            toast("Gagal membuka panel");
        }
    }

    void hidePanel() {
        if (!panelOn) return;
        panelOn = false;
        try { wm.removeView(panelRoot); } catch (Throwable e) { }
        panelRoot = null;
        for (int i = 0; i < NT; i++) T[i] = null;
        fade();
    }

    TextView tv(String s, float size, int col, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(col);
        t.setTypeface(Typeface.create("sans-serif-condensed", bold ? Typeface.BOLD_ITALIC : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    LinearLayout stat(String lbl) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        TextView a = tv(lbl, 9, 0xFF9EA7BF, false);
        TextView v = tv("–", 13, 0xFFFFFFFF, true);
        c.addView(a);
        c.addView(v);
        c.setTag(v);
        return c;
    }

    LinearLayout.LayoutParams wt(int hgt) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, hgt, 1f);
        l.setMargins(dp(3), dp(3), dp(3), dp(3));
        return l;
    }

    FrameLayout buildPanel() {
        int[] s = scr();
        boolean land = s[0] > s[1];
        int cols = land ? 6 : 4;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x88000000);
        root.setOnClickListener(v -> hidePanel());

        Chamfer card = new Chamfer(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(14));
        card.setOnClickListener(v -> { });
        int pw = Math.min(s[0] - dp(16), dp(land ? 760 : 460));
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(pw, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        fl.bottomMargin = dp(land ? 6 : 24);
        root.addView(card, fl);

        // header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout tcol = new LinearLayout(this);
        tcol.setOrientation(LinearLayout.VERTICAL);
        tcol.addView(tv("GAME CORNER", 16, accent, true));
        tcol.addView(tv(gameName.isEmpty() ? "Game Space" : gameName, 10, 0xFF9EA7BF, false));
        head.addView(tcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        xChip = tv("X-MODE", 12, 0xFFFFFFFF, true);
        xChip.setPadding(dp(14), dp(7), dp(14), dp(7));
        xChip.setOnClickListener(v -> toggleX());
        head.addView(xChip);
        TextView close = tv("✕", 17, 0xFFFFFFFF, false);
        close.setPadding(dp(14), dp(6), dp(4), dp(6));
        close.setOnClickListener(v -> hidePanel());
        head.addView(close);
        card.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // statistik
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.HORIZONTAL);
        st.setPadding(0, dp(8), 0, dp(6));
        LinearLayout c1 = stat("CPU"), c2 = stat("RAM"), c3 = stat("PING"), c4 = stat("SUHU"), c5 = stat("BATERAI");
        tvCpu = (TextView) c1.getTag(); tvRam = (TextView) c2.getTag(); tvPing = (TextView) c3.getTag();
        tvTemp = (TextView) c4.getTag(); tvBat = (TextView) c5.getTag();
        for (LinearLayout c : new LinearLayout[]{c1, c2, c3, c4, c5})
            st.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(st, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // tile
        for (int i = 0; i < NT; i++) {
            final int id = i;
            T[i] = new Tile(this, id);
            T[i].setOnClickListener(v -> tap(id));
        }
        for (int i = 0; i < NT; i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < i + cols; j++) {
                if (j < NT) row.addView(T[j], wt(dp(66)));
                else row.addView(new View(this), wt(dp(66)));
            }
            card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        paint();
        return root;
    }

    class Chamfer extends LinearLayout {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();

        Chamfer(Context c) { super(c); setWillNotDraw(false); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), k = dn * 16;
            path.reset();
            path.moveTo(k, 0); path.lineTo(w - k, 0); path.lineTo(w, k); path.lineTo(w, hh); path.lineTo(0, hh); path.lineTo(0, k);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xF2101015);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dn * 1.5f);
            p.setColor((accent & 0x00FFFFFF) | 0xAA000000);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(accent);
            c.drawRect(0, hh - dn * 3, w, hh, p);
        }
    }

    class Tile extends View {
        final int id;
        boolean on = false;
        String sub = "";
        final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG), ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path(), tmp = new Path(), tmp2 = new Path();
        final RectF rf = new RectF();

        Tile(Context c, int id) {
            super(c);
            this.id = id;
            setClickable(true);
            tp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            tp.setTextAlign(Paint.Align.CENTER);
        }

        void set(boolean o, String s) { on = o; sub = s == null ? "" : s; invalidate(); }

        @Override public void setPressed(boolean pr) { super.setPressed(pr); setAlpha(pr ? 0.65f : 1f); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), k = dn * 7;
            path.reset();
            path.moveTo(k, 0); path.lineTo(w, 0); path.lineTo(w, hh - k); path.lineTo(w - k, hh); path.lineTo(0, hh); path.lineTo(0, k);
            path.close();
            bg.setStyle(Paint.Style.FILL);
            bg.setColor(on ? ((accent & 0x00FFFFFF) | 0x44000000) : 0xFF18181E);
            c.drawPath(path, bg);
            bg.setStyle(Paint.Style.STROKE);
            bg.setStrokeWidth(dn * 1.2f);
            bg.setColor(on ? accent : 0x22FFFFFF);
            c.drawPath(path, bg);

            icon(c, id, w / 2f, hh * 0.30f, dn * 22, on ? 0xFFFFFFFF : 0xFFC9CEDB);

            float ts = dn * 10.5f;
            tp.setTextSize(ts);
            while (tp.measureText(LABELS[id]) > w - dn * 8 && ts > dn * 7) { ts -= dn * 0.5f; tp.setTextSize(ts); }
            tp.setColor(0xFFE8EAF2);
            c.drawText(LABELS[id], w / 2f, hh * 0.68f, tp);
            if (!sub.isEmpty()) {
                tp.setTextSize(dn * 9f);
                tp.setColor(on ? accent : 0xFF8A93AB);
                c.drawText(sub, w / 2f, hh * 0.89f, tp);
            }
        }

        void icon(Canvas c, int ic, float cx, float cy, float sz, int col) {
            Paint p = ip;
            p.setColor(col);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.9f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            c.save();
            c.translate(cx - sz / 2f, cy - sz / 2f);
            c.scale(sz / 24f, sz / 24f);
            switch (ic) {
                case HZ:
                    rf.set(3, 4, 21, 22); c.drawArc(rf, 180, 180, false, p);
                    c.drawLine(12, 13, 17, 8, p); c.drawLine(3, 13, 5.5f, 13, p); c.drawLine(18.5f, 13, 21, 13, p);
                    break;
                case MON:
                    rf.set(3, 4, 21, 16); c.drawRoundRect(rf, 2.5f, 2.5f, p);
                    c.drawLine(9, 20, 15, 20, p); c.drawLine(12, 16, 12, 20, p);
                    tmp.reset(); tmp.moveTo(6, 11); tmp.lineTo(9, 11); tmp.lineTo(10.5f, 7.5f); tmp.lineTo(13, 13); tmp.lineTo(14.5f, 11); tmp.lineTo(18, 11);
                    c.drawPath(tmp, p);
                    break;
                case DNS:
                    c.drawCircle(12, 12, 9, p); c.drawLine(3, 12, 21, 12, p);
                    rf.set(7.5f, 3, 16.5f, 21); c.drawOval(rf, p);
                    break;
                case XH:
                    c.drawCircle(12, 12, 6, p);
                    c.drawLine(12, 2, 12, 7, p); c.drawLine(12, 17, 12, 22, p); c.drawLine(2, 12, 7, 12, p); c.drawLine(17, 12, 22, 12, p);
                    break;
                case BOOST:
                    p.setStyle(Paint.Style.FILL);
                    tmp.reset(); tmp.moveTo(13, 2); tmp.lineTo(5, 14); tmp.lineTo(11, 14); tmp.lineTo(10, 22); tmp.lineTo(19, 10); tmp.lineTo(13, 10); tmp.close();
                    c.drawPath(tmp, p);
                    break;
                case ROT:
                    rf.set(4, 4, 20, 20); c.drawArc(rf, 40, 280, false, p);
                    c.drawLine(18.1f, 6.9f, 14.6f, 6.4f, p); c.drawLine(18.1f, 6.9f, 19.2f, 10.2f, p);
                    rf.set(10, 9, 14, 15); c.drawRoundRect(rf, 1, 1, p);
                    break;
                case DND:
                    p.setStyle(Paint.Style.FILL);
                    tmp.reset(); tmp.addCircle(12, 12, 8.5f, Path.Direction.CW);
                    tmp2.reset(); tmp2.addCircle(17, 8.5f, 7.5f, Path.Direction.CW);
                    tmp.op(tmp2, Path.Op.DIFFERENCE);
                    c.drawPath(tmp, p);
                    break;
                case BR:
                    c.drawCircle(12, 12, 4, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.toRadians(i * 45);
                        float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                        c.drawLine(12 + 7 * cs, 12 + 7 * sn, 12 + 10 * cs, 12 + 10 * sn, p);
                    }
                    break;
                case TOUCH:
                    tmp.reset(); tmp.moveTo(6, 3); tmp.lineTo(6, 18); tmp.lineTo(10, 14); tmp.lineTo(13, 21); tmp.lineTo(15.5f, 20); tmp.lineTo(12.5f, 13.5f); tmp.lineTo(18, 13); tmp.close();
                    c.drawPath(tmp, p);
                    break;
                case SHOT:
                    c.drawLine(3, 8, 3, 3, p); c.drawLine(3, 3, 8, 3, p);
                    c.drawLine(16, 3, 21, 3, p); c.drawLine(21, 3, 21, 8, p);
                    c.drawLine(21, 16, 21, 21, p); c.drawLine(21, 21, 16, 21, p);
                    c.drawLine(8, 21, 3, 21, p); c.drawLine(3, 21, 3, 16, p);
                    c.drawCircle(12, 12, 3.5f, p);
                    break;
                case TAPS:
                    p.setStyle(Paint.Style.FILL); c.drawCircle(12, 12, 2.6f, p);
                    p.setStyle(Paint.Style.STROKE); c.drawCircle(12, 12, 6.5f, p); c.drawCircle(12, 12, 10, p);
                    break;
                default:
                    rf.set(4.5f, 5, 19.5f, 20); c.drawArc(rf, -50, 280, false, p);
                    c.drawLine(12, 2, 12, 12, p);
                    break;
            }
            c.restore();
        }
    }

    // ===== aksi tile =====
    void tap(int id) {
        switch (id) {
            case HZ: hz(); break;
            case MON: toggleMon(); break;
            case DNS: dns(); break;
            case XH: cycleCross(); break;
            case BOOST: boost(); break;
            case ROT: rot(); break;
            case DND: dnd(); break;
            case BR: bright(); break;
            case TOUCH: touchResp(); break;
            case SHOT: shot(); break;
            case TAPS: taps(); break;
            default: toast("Game Space ditutup"); stopSelf(); return;
        }
        refreshTiles();
    }

    boolean canWrite() { return Settings.System.canWrite(this); }

    void need(Intent i, String msg) {
        hidePanel();
        toast(msg);
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable e) { }
    }

    void askWrite() {
        need(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())),
            "Izinkan Ubah Setelan Sistem, lalu buka panel lagi");
    }

    // Refresh rate: Auto -> Maks (terkunci) -> 60 Hz -> Auto
    float maxHz() {
        float m = 60;
        try {
            for (Display.Mode x : wm.getDefaultDisplay().getSupportedModes()) m = Math.max(m, x.getRefreshRate());
        } catch (Throwable e) { }
        return m;
    }

    String hzMode() {
        ContentResolver cr = getContentResolver();
        float mx = maxHz();
        float mn = Settings.System.getFloat(cr, "min_refresh_rate", 0f), pk = Settings.System.getFloat(cr, "peak_refresh_rate", 0f);
        if (mn >= mx - 1) return "max";
        if (pk > 0 && pk <= 61) return "60";
        return "auto";
    }

    void hz() {
        if (!canWrite()) { askWrite(); return; }
        float mx = maxHz();
        String m = hzMode();
        float a, b;
        if (m.equals("auto")) { a = mx; b = mx; }
        else if (m.equals("max")) { a = 0; b = 60; }
        else { a = 0; b = mx; }
        try {
            ContentResolver cr = getContentResolver();
            Settings.System.putFloat(cr, "min_refresh_rate", a);
            Settings.System.putFloat(cr, "peak_refresh_rate", b);
        } catch (Throwable e) { toast("Gagal mengubah refresh rate"); }
    }

    // DNS pribadi: Otomatis -> Google -> Cloudflare -> AdGuard -> Otomatis
    int dnsIdx() {
        try {
            ContentResolver cr = getContentResolver();
            String m = Settings.Global.getString(cr, "private_dns_mode"), s = Settings.Global.getString(cr, "private_dns_specifier");
            if ("hostname".equals(m) && s != null)
                for (int i = 0; i < DNS_H.length; i++) if (DNS_H[i].equals(s)) return i;
        } catch (Throwable e) { }
        return -1;
    }

    void dns() {
        int nx = dnsIdx() + 1;
        final String host = nx >= DNS_H.length ? null : DNS_H[nx];
        new Thread(() -> {
            final boolean ok = setDns(host);
            h.post(() -> {
                if (!ok) toast("Tuner DNS butuh Shizuku atau izin WRITE_SECURE_SETTINGS");
                refreshTiles();
            });
        }).start();
    }

    boolean setDns(String host) {
        try {
            ContentResolver cr = getContentResolver();
            boolean ok;
            if (host == null) ok = Settings.Global.putString(cr, "private_dns_mode", "opportunistic");
            else {
                ok = Settings.Global.putString(cr, "private_dns_specifier", host);
                ok &= Settings.Global.putString(cr, "private_dns_mode", "hostname");
            }
            if (ok) return true;
        } catch (Throwable e) { }
        if (!Shell.ready()) return false;
        Shell.R r = host == null ? Shell.run("settings put global private_dns_mode opportunistic")
            : Shell.run("settings put global private_dns_specifier " + host + " && settings put global private_dns_mode hostname");
        return r.rc == 0;
    }

    void rot() {
        if (!canWrite()) { askWrite(); return; }
        try {
            ContentResolver cr = getContentResolver();
            if (rotLocked()) Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1);
            else {
                Settings.System.putInt(cr, Settings.System.USER_ROTATION, wm.getDefaultDisplay().getRotation());
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0);
            }
        } catch (Throwable e) { toast("Gagal mengunci rotasi"); }
    }

    boolean rotLocked() {
        return Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1) == 0;
    }

    boolean dndOn(NotificationManager nm) {
        return nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
    }

    void dnd() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (!nm.isNotificationPolicyAccessGranted()) {
            need(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), "Izinkan akses Jangan Ganggu, lalu buka panel lagi");
            return;
        }
        nm.setInterruptionFilter(dndOn(nm) ? NotificationManager.INTERRUPTION_FILTER_ALL : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        h.postDelayed(this::refreshTiles, 300);
    }

    // Kunci kecerahan: matikan kecerahan otomatis dan tahan di level manual sekarang
    boolean brLocked() {
        return prefs.getBoolean("bl", false)
            && Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 1) == 0;
    }

    void bright() {
        if (!canWrite()) { askWrite(); return; }
        try {
            ContentResolver cr = getContentResolver();
            if (!brLocked()) {
                int mode = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 1);
                int v = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128);
                prefs.edit().putBoolean("bl", true).putInt("bm", mode).apply();
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, v);
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
            } else {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, prefs.getInt("bm", 1));
                prefs.edit().putBoolean("bl", false).apply();
            }
        } catch (Throwable e) { toast("Gagal mengunci kecerahan"); }
    }

    // Respons sentuh: percepat batas tekan-tahan (long_press_timeout)
    int lpNow() {
        try { return Settings.Secure.getInt(getContentResolver(), "long_press_timeout", 400); } catch (Throwable e) { return 400; }
    }

    void touchResp() {
        final int cur = lpNow();
        final boolean fast = cur <= 300;
        final int to = fast ? prefs.getInt("lp", 400) : 250;
        if (!fast) prefs.edit().putInt("lp", cur).apply();
        new Thread(() -> {
            boolean ok = false;
            try { ok = Settings.Secure.putInt(getContentResolver(), "long_press_timeout", to); } catch (Throwable e) { }
            if (!ok && Shell.ready()) ok = Shell.run("settings put secure long_press_timeout " + to).rc == 0;
            final boolean f = ok;
            h.post(() -> { if (!f) toast("Respons Sentuh butuh Shizuku atau izin WRITE_SECURE_SETTINGS"); refreshTiles(); });
        }).start();
    }

    void taps() {
        final ContentResolver cr = getContentResolver();
        final int to = Settings.System.getInt(cr, "show_touches", 0) == 1 ? 0 : 1;
        new Thread(() -> {
            boolean ok = false;
            if (canWrite()) {
                try { Settings.System.putInt(cr, "show_touches", to); } catch (Throwable e) { }
                ok = Settings.System.getInt(cr, "show_touches", -1) == to;
            }
            if (!ok && Shell.ready()) ok = Shell.run("settings put system show_touches " + to).rc == 0;
            final boolean f = ok;
            h.post(() -> { if (!f) toast("Tampilan Ketukan butuh Shizuku atau izin Ubah Setelan"); refreshTiles(); });
        }).start();
    }

    void boost() {
        toast("Boost berjalan…");
        new Thread(() -> {
            String r;
            try { r = OptimezTile.optimize(getApplicationContext()); } catch (Throwable e) { r = "gagal"; }
            toast("Boost: " + r);
        }).start();
    }

    void shot() {
        if (!Shell.ready()) { toast("Tangkapan layar butuh Shizuku aktif"); return; }
        hidePanel();
        setOverlayVisible(false);
        h.postDelayed(() -> new Thread(() -> {
            String name = "GameSpace_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png";
            String dir = "/sdcard/Pictures/GameSpace";
            Shell.R r = Shell.run("mkdir -p " + dir + " && screencap -p " + dir + "/" + name);
            if (r.rc == 0) Shell.run("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://" + dir + "/" + name);
            final boolean ok = r.rc == 0;
            h.post(() -> {
                setOverlayVisible(true);
                toast(ok ? "Tersimpan di Pictures/GameSpace" : "Tangkapan layar gagal");
            });
        }).start(), 400);
    }

    void setOverlayVisible(boolean v) {
        int vis = v ? View.VISIBLE : View.INVISIBLE;
        if (trig != null) trig.setVisibility(vis);
        if (mon != null) mon.setVisibility(vis);
        if (cross != null) cross.setVisibility(vis);
    }

    // X-MODE: DND + refresh rate maksimal + boost
    void toggleX() {
        boolean on = !prefs.getBoolean("x", false);
        prefs.edit().putBoolean("x", on).apply();
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm.isNotificationPolicyAccessGranted())
                nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
            if (canWrite()) {
                float mx = maxHz();
                ContentResolver cr = getContentResolver();
                Settings.System.putFloat(cr, "min_refresh_rate", on ? mx : 0f);
                Settings.System.putFloat(cr, "peak_refresh_rate", mx);
            }
        } catch (Throwable e) { }
        if (on) boost();
        toast(on ? "X-MODE aktif" : "X-MODE mati");
        refreshTiles();
    }

    // ===== monitor mengambang =====
    void toggleMon() {
        if (monOn) { monOn = false; removeMon(); }
        else { monOn = true; addMon(); startTick(); }
    }

    void addMon() {
        mon = new TextView(this);
        mon.setTextColor(0xFFFFFFFF);
        mon.setTextSize(11);
        mon.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        mon.setPadding(dp(10), dp(3), dp(10), dp(3));
        mon.setText("…");
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xB0000000);
        g.setCornerRadius(dp(8));
        g.setStroke(dp(1), accent);
        mon.setBackground(g);
        mlp = new WindowManager.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, ot(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        mlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        mlp.y = dp(6);
        try { wm.addView(mon, mlp); } catch (Throwable e) { mon = null; monOn = false; toast("Gagal menampilkan monitor"); }
    }

    void removeMon() {
        if (mon != null) { try { wm.removeView(mon); } catch (Throwable e) { } mon = null; }
    }

    // ===== crosshair =====
    void cycleCross() {
        crossStyle = (crossStyle + 1) % 4;
        if (crossStyle == 0) { removeCross(); return; }
        if (cross == null) {
            cross = new CrossView(this);
            clp = new WindowManager.LayoutParams(dp(44), dp(44), ot(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
            clp.gravity = Gravity.CENTER;
            try { wm.addView(cross, clp); } catch (Throwable e) { cross = null; crossStyle = 0; toast("Gagal menampilkan crosshair"); }
        } else cross.invalidate();
    }

    void removeCross() {
        crossStyle = 0;
        if (cross != null) { try { wm.removeView(cross); } catch (Throwable e) { } cross = null; }
    }

    class CrossView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        CrossView(Context c) { super(c); }

        void shape(Canvas c, float cx, float cy, boolean ring) {
            if (crossStyle == 1) { p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, dn * 2.6f, p); return; }
            p.setStyle(Paint.Style.STROKE);
            if (crossStyle == 2) {
                c.drawLine(cx - dn * 11, cy, cx - dn * 3, cy, p); c.drawLine(cx + dn * 3, cy, cx + dn * 11, cy, p);
                c.drawLine(cx, cy - dn * 11, cx, cy - dn * 3, p); c.drawLine(cx, cy + dn * 3, cx, cy + dn * 11, p);
            } else {
                c.drawCircle(cx, cy, dn * 9, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, dn * 1.8f, p);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF000000);
            p.setStrokeWidth(dn * 3.6f);
            shape(c, cx, cy, true);
            if (crossStyle == 1) { p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, dn * 3.6f, p); }
            p.setColor(accent);
            p.setStrokeWidth(dn * 1.8f);
            shape(c, cx, cy, false);
        }
    }

    // ===== statistik =====
    void startTick() {
        if (tickOn) return;
        tickOn = true;
        h.post(tickR);
    }

    final Runnable tickR = new Runnable() {
        @Override public void run() {
            if (!running && trig == null) { tickOn = false; return; }
            if (!(panelOn || monOn)) { tickOn = false; return; }
            sample();
            h.postDelayed(this, 2000);
        }
    };

    void sample() {
        if (sampling) return;
        sampling = true;
        final boolean doPing = (tickN++ % 2) == 0;
        new Thread(() -> {
            try {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                sRam = mi.totalMem > 0 ? (int) Math.round(100.0 * (1.0 - (double) mi.availMem / mi.totalMem)) : 0;
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (b != null) {
                    int sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    sBat = sc > 0 ? b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / sc : 0;
                    sTemp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
                }
                sCpu = readCpu();
                if (doPing) sPing = pingMs();
            } catch (Throwable e) { }
            sampling = false;
            h.post(this::paint);
        }).start();
    }

    int readCpu() {
        String line = null;
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) { line = r.readLine(); } catch (Exception e) { }
        if ((line == null || !line.startsWith("cpu")) && Shell.ready()) line = Shell.run("head -n 1 /proc/stat").out.trim();
        if (line == null || !line.startsWith("cpu")) return -1;
        try {
            String[] p = line.split("\\s+");
            long idle = 0, total = 0;
            for (int i = 1; i < p.length && i < 9; i++) {
                long v = Long.parseLong(p[i]);
                total += v;
                if (i == 4 || i == 5) idle += v;
            }
            int pct = -1;
            if (lastCpu != null && total > lastCpu[1])
                pct = (int) Math.round(100.0 * ((total - lastCpu[1]) - (idle - lastCpu[0])) / (total - lastCpu[1]));
            lastCpu = new long[]{idle, total};
            return pct < 0 ? sCpu : Math.max(0, Math.min(100, pct));
        } catch (Exception e) { return -1; }
    }

    int pingMs() {
        try (Socket s = new Socket()) {
            long t = System.nanoTime();
            s.connect(new InetSocketAddress("8.8.8.8", 53), 1500);
            return (int) ((System.nanoTime() - t) / 1000000);
        } catch (Exception e) { return -1; }
    }

    void paint() {
        String cpu = sCpu >= 0 ? sCpu + "%" : "–", png = sPing > 0 ? sPing + " ms" : "–";
        if (panelOn && tvCpu != null) {
            tvCpu.setText(cpu);
            tvRam.setText(sRam + "%");
            tvPing.setText(png);
            tvPing.setTextColor(sPing >= 100 ? 0xFFFF7A8A : sPing >= 50 ? 0xFFFFC857 : 0xFFFFFFFF);
            tvTemp.setText(String.format(Locale.US, "%.1f°C", sTemp));
            tvTemp.setTextColor(sTemp >= 44 ? 0xFFFF7A8A : sTemp >= 40 ? 0xFFFFC857 : 0xFFFFFFFF);
            tvBat.setText(sBat + "%");
        }
        if (monOn && mon != null)
            mon.setText("CPU " + cpu + "   RAM " + sRam + "%   " + (sPing > 0 ? sPing + "ms" : "– ms")
                + "   " + String.format(Locale.US, "%.1f°C", sTemp) + "   BAT " + sBat + "%");
    }

    // ===== status tile =====
    void refreshTiles() {
        if (!panelOn || T[HZ] == null) return;
        try {
            String hm = hzMode();
            T[HZ].set(hm.equals("max"), hm.equals("max") ? Math.round(maxHz()) + "Hz" : hm.equals("60") ? "60Hz" : "Auto");
            T[MON].set(monOn, monOn ? "ON" : "OFF");
            int di = dnsIdx();
            T[DNS].set(di >= 0, di >= 0 ? DNS_N[di] : "Otomatis");
            T[XH].set(crossStyle > 0, XH_N[crossStyle]);
            T[BOOST].set(false, "");
            T[ROT].set(rotLocked(), rotLocked() ? "Terkunci" : "Otomatis");
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            boolean d = nm.isNotificationPolicyAccessGranted() && dndOn(nm);
            T[DND].set(d, d ? "Aktif" : "Mati");
            boolean bl = brLocked();
            T[BR].set(bl, bl ? "Terkunci" : "Otomatis");
            boolean fast = lpNow() <= 300;
            T[TOUCH].set(fast, fast ? "Cepat" : "Normal");
            T[SHOT].set(false, Shell.ready() ? "" : "Butuh Shizuku");
            boolean tp = Settings.System.getInt(getContentResolver(), "show_touches", 0) == 1;
            T[TAPS].set(tp, tp ? "ON" : "OFF");
            T[EXIT].set(false, "");
            boolean x = prefs.getBoolean("x", false);
            if (xChip != null) {
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(dp(4));
                g.setColor(x ? accent : 0xFF1B1B22);
                g.setStroke(dp(1), accent);
                xChip.setBackground(g);
            }
        } catch (Throwable e) { }
    }
}
