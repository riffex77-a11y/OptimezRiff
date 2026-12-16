package com.optimezriff.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.storage.StorageManager;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.view.Display;
import java.util.ArrayList;
import java.util.List;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.PowerManager;
import android.os.BatteryManager;
import android.provider.Settings;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.util.Locale;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.json.JSONArray;
import rikka.shizuku.Shizuku;
import org.json.JSONObject;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.Service;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;

public class MainActivity extends Activity {
    static final java.util.regex.Pattern PKG_OK = java.util.regex.Pattern.compile("[A-Za-z0-9_.]{1,255}");
    static final java.util.regex.Pattern HOST_OK = java.util.regex.Pattern.compile("[A-Za-z0-9.\\-]{1,253}");
    WebView web;
    String pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String pk0 = getIntent().getStringExtra("pkg");
        pending = pk0 != null && PKG_OK.matcher(pk0).matches() ? pk0 : null;
        getWindow().setStatusBarColor(0xFF050507);
        getWindow().setNavigationBarColor(0xFF050507);
        web = new WebView(this);
        web.setBackgroundColor(0xFF050507);
        web.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        // Kunci WebView: hanya konten lokal aplikasi, tidak boleh membuka halaman luar yang bisa memakai jembatan Native
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith("file:///android_asset/");
            }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String p = i.getStringExtra("pkg");
        // pkg datang dari intent (Activity ini exported): hanya terima nama paket valid, cegah injeksi JS
        if (p != null && PKG_OK.matcher(p).matches()) js("openGame('" + p + "')");
    }

    @Override protected void onPause() {
        super.onPause();
        stopBoot();
        web.onPause();
        web.pauseTimers();
    }

    @Override protected void onResume() {
        super.onResume();
        web.resumeTimers();
        web.onResume();
        web.evaluateJavascript("if(window.back)back()", null);
    }

    @Override protected void onDestroy() {
        stopBoot();
        try { web.removeJavascriptInterface("Native"); web.destroy(); } catch (Throwable e) { }
        super.onDestroy();
    }

    // ===== Suara pembuka bergaya ROG (disintesis, tanpa file audio) =====
    AudioTrack bootTrack;

    AudioTrack xTrack;

    synchronized void stopX() {
        if (xTrack == null) return;
        try { xTrack.setVolume(0f); xTrack.stop(); } catch (Throwable e) { }
        try { xTrack.release(); } catch (Throwable e) { }
        xTrack = null;
    }

    // Suara Mode X: ON = lonjakan daya + hantaman + akor merah, OFF = penurunan daya
    static short[] synthX(int sr, boolean on) {
        final double TAU = Math.PI * 2;
        double dur = on ? 1.7 : 0.95, H = 0.42;        // H = momen hantaman (ON)
        int n = (int) (sr * dur);
        float[] o = new float[n];
        java.util.Random rnd = new java.util.Random(on ? 11 : 12);
        double pSw = 0, lp = 0;
        double[] cf = {110, 165, 220, 330};
        double[] cp = new double[cf.length];
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (on) {
                if (t < H) {
                    double u = t / H;
                    // tiga ketukan "engage" cepat
                    for (int k = 0; k < 3; k++) {
                        double d = t - 0.07 * k;
                        if (d >= 0 && d < 0.05) v += 0.14 * Math.exp(-d * 40) * (Math.sin(TAU * 660 * d) > 0 ? 1 : -1);
                    }
                    // sapuan naik + desir
                    double f = 120 * Math.pow(12, u);
                    pSw += TAU * f / sr;
                    double saw = 2 * ((pSw / TAU) % 1.0) - 1;
                    v += 0.20 * u * (0.6 * saw + 0.4 * Math.sin(pSw));
                    lp += (0.05 + 0.5 * u) * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.45 * u * u * lp;
                } else {
                    double d = t - H;
                    double fb = 36 + 52 * Math.exp(-d * 10);
                    v += 0.9 * Math.exp(-d * 3.6) * Math.sin(TAU * fb * d);
                    if (d < 0.025) v += 0.4 * (1 - d / 0.025) * (rnd.nextDouble() * 2 - 1);
                    for (int k = 0; k < cf.length; k++) {
                        cp[k] += TAU * cf[k] / sr;
                        double sw = 2 * ((cp[k] / TAU) % 1.0) - 1;
                        v += 0.09 * Math.exp(-d * 2.2) * (0.55 * Math.sin(cp[k]) + 0.45 * sw * Math.exp(-d * 3));
                    }
                    // dua blip logam khas ROG, lalu denting
                    double[] bt = {0.06, 0.14}, bfq = {1175, 1568};
                    for (int k = 0; k < 2; k++) {
                        double bd = d - bt[k];
                        if (bd >= 0 && bd < 0.1) v += 0.13 * Math.exp(-bd * 26) * (Math.sin(TAU * bfq[k] * bd) > 0 ? 1 : -1);
                    }
                    v += 0.09 * Math.exp(-d * 3.2) * Math.sin(TAU * 2093 * d);
                }
            } else {
                double u = t / 0.55;
                if (u < 1) {
                    double f = 900 * Math.pow(0.1, u);
                    pSw += TAU * f / sr;
                    double saw = 2 * ((pSw / TAU) % 1.0) - 1;
                    v += 0.22 * (1 - u) * (0.5 * saw + 0.5 * Math.sin(pSw));
                    lp += (0.4 - 0.35 * u) * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.25 * (1 - u) * lp;
                }
                double d = t - 0.5;
                if (d >= 0) {
                    v += 0.55 * Math.exp(-d * 9) * Math.sin(TAU * (30 + 25 * Math.exp(-d * 14)) * d);
                    if (d < 0.02) v += 0.2 * (1 - d / 0.02) * (rnd.nextDouble() * 2 - 1);
                }
            }
            o[i] = (float) Math.tanh(v * 1.25);
        }
        short[] out = new short[n];
        int fade = sr / 20;
        for (int i = 0; i < n; i++) {
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (o[i] * g * 0.82f * 32767);
        }
        return out;
    }

    // Suara notifikasi ROG: dua blip logam naik (normal) atau dua dengung rendah (peringatan)
    static short[] synthN(int sr, boolean warn) {
        final double TAU = Math.PI * 2;
        int n = (int) (sr * 0.6);
        short[] out = new short[n];
        java.util.Random rnd = new java.util.Random(5);
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (!warn) {
                double[] st = {0, 0.09}, fq = {1175, 1568};
                for (int k = 0; k < 2; k++) {
                    double d = t - st[k];
                    if (d >= 0 && d < 0.3) v += 0.30 * Math.exp(-d * 14) * (0.55 * (Math.sin(TAU * fq[k] * d) > 0 ? 1 : -1) + 0.45 * Math.sin(TAU * fq[k] * 2 * d));
                }
                if (t < 0.12) v += 0.18 * (1 - t / 0.12) * (rnd.nextDouble() * 2 - 1);
                if (t >= 0.09) v += 0.12 * Math.exp(-(t - 0.09) * 9) * Math.sin(TAU * 2349 * (t - 0.09));
            } else {
                double[] st = {0, 0.14};
                for (int k = 0; k < 2; k++) {
                    double d = t - st[k];
                    if (d >= 0 && d < 0.3) {
                        double saw = 2 * ((220 * d) % 1.0) - 1;
                        v += 0.34 * Math.exp(-d * 12) * (0.6 * saw + 0.4 * (Math.sin(TAU * 392 * d) > 0 ? 1 : -1));
                    }
                }
            }
            float g = i > n - sr / 25 ? (n - i) / (float) (sr / 25) : 1f;
            out[i] = (short) (Math.tanh(v * 1.2) * g * 0.8 * 32767);
        }
        return out;
    }

    // Suara hapus: sapuan turun logam + retakan glitch + dentuman rendah (all = lebih panjang dan berat)
    static short[] synthD(int sr, boolean all) {
        final double TAU = Math.PI * 2;
        int n = (int) (sr * (all ? 0.85 : 0.42));
        short[] out = new short[n];
        java.util.Random rnd = new java.util.Random(all ? 21 : 22);
        double ph = 0, lp = 0, sw = all ? 0.34 : 0.18;
        int bursts = all ? 4 : 2;
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (t < sw) {
                double u = t / sw, f = (all ? 1800 : 1500) * Math.pow(0.16, u);
                ph += TAU * f / sr;
                v += 0.26 * (1 - u) * (0.55 * (Math.sin(ph) > 0 ? 1 : -1) + 0.45 * Math.sin(ph * 0.5));
            }
            for (int k = 0; k < bursts; k++) {
                double d = t - (0.03 + k * (all ? 0.09 : 0.06));
                if (d >= 0 && d < 0.03) {
                    lp += 0.6 * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.22 * (1 - d / 0.03) * (Math.round(lp * 3) / 3.0);
                }
            }
            double bd = t - (all ? 0.30 : 0.12);
            if (bd >= 0) {
                double fb = (all ? 30 : 48) + (all ? 26 : 30) * Math.exp(-bd * 14);
                v += (all ? 0.85 : 0.6) * Math.exp(-bd * (all ? 4.2 : 9)) * Math.sin(TAU * fb * bd);
                if (bd < 0.02) v += 0.25 * (1 - bd / 0.02) * (rnd.nextDouble() * 2 - 1);
            }
            int fade = sr / 25;
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (Math.tanh(v * 1.25) * g * 0.8 * 32767);
        }
        return out;
    }

    synchronized void stopBoot() {
        stopX();
        if (bootTrack == null) return;
        try { bootTrack.setVolume(0f); bootTrack.stop(); } catch (Throwable e) { }
        try { bootTrack.release(); } catch (Throwable e) { }
        bootTrack = null;
    }

    static short[] synthBoot(int sr) {
        final double TAU = Math.PI * 2, T = 1.85;          // T = momen "hantaman" saat bilah muat penuh
        int n = (int) (sr * 3.0);
        float[] o = new float[n];
        java.util.Random rnd = new java.util.Random(7);
        double pSub = 0, pSw = 0, lp = 0;
        double[] bf = {392, 466, 587, 698, 880};            // nada tiap bilah equalizer
        double[] cf = {220, 330, 440, 660};                 // akor penutup
        double[] cp = new double[cf.length];
        float glitch = 0; int gl = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (t < T) {
                double u = t / T;
                // dengung rendah yang naik
                pSub += TAU * (38 + 62 * u) / sr;
                v += 0.34 * Math.pow(u, 1.4) * Math.sin(pSub);
                // desir angin yang makin terang
                if (t > 0.25) {
                    double a = 0.015 + 0.55 * u * u;
                    lp += a * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.9 * Math.pow((t - 0.25) / (T - 0.25), 2) * lp;
                }
                // sapuan naik (riser)
                if (t > 0.5) {
                    double f = 170 * Math.pow(10, (t - 0.5) / 1.35 * 1.0);
                    pSw += TAU * Math.min(f, 2400) / sr;
                    double ph = (pSw / TAU) % 1.0;
                    double saw = 2 * ph - 1;
                    double e = (t - 0.5) / (T - 0.5);
                    v += 0.10 * e * (0.6 * saw + 0.4 * Math.sin(pSw));
                }
                // bilah equalizer: lima bunyi "tung" naik
                for (int k = 0; k < 5; k++) {
                    double st = 0.10 + 0.10 * k, d = t - st;
                    if (d >= 0 && d < 0.14) {
                        double env = Math.exp(-d * 24);
                        double sq = Math.sin(TAU * bf[k] * d) > 0 ? 1 : -1;
                        v += 0.11 * env * (0.55 * sq + 0.45 * Math.sin(TAU * bf[k] * 2 * d));
                    }
                }
                // glitch: retakan derau pendek mengikuti teks merah-cyan
                if (t > 0.18 && t < 1.2) {
                    if (gl <= 0) {
                        gl = (int) (sr * (0.012 + rnd.nextDouble() * 0.02));
                        glitch = rnd.nextInt(5) == 0 ? 0.16f : 0f;
                        if (rnd.nextInt(9) == 0) gl += (int) (sr * 0.06);
                    }
                    gl--;
                    if (glitch > 0) v += glitch * (Math.round((rnd.nextDouble() * 2 - 1) * 3) / 3.0);
                }
            } else {
                double d = t - T;
                // hantaman: boom rendah + klik + akor + denting tinggi
                double fb = 34 + 46 * Math.exp(-d * 9);
                v += 0.85 * Math.exp(-d * 3.2) * Math.sin(TAU * fb * d);
                if (d < 0.03) v += 0.35 * (1 - d / 0.03) * (rnd.nextDouble() * 2 - 1);
                for (int k = 0; k < cf.length; k++) {
                    cp[k] += TAU * cf[k] / sr;
                    double saw = 2 * ((cp[k] / TAU) % 1.0) - 1;
                    v += 0.07 * Math.exp(-d * 2.4) * (0.5 * Math.sin(cp[k]) + 0.5 * saw * Math.exp(-d * 3));
                }
                v += 0.10 * Math.exp(-d * 4.5) * Math.sin(TAU * 1760 * d);
                v += 0.05 * Math.exp(-d * 3.5) * Math.sin(TAU * 2637 * d);
            }
            o[i] = (float) Math.tanh(v * 1.25);
        }
        short[] out = new short[n];
        int fade = sr / 10;
        for (int i = 0; i < n; i++) {
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (o[i] * g * 0.82f * 32767);
        }
        return out;
    }

    // U+2028/U+2029 (mis. di nama aplikasi) memutus literal string JS di WebView lama, jadi di-escape
    void js(String code) {
        final String c = code.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        runOnUiThread(() -> { if (!isDestroyed()) { try { web.evaluateJavascript(c, null); } catch (Throwable e) { } } });
    }

    class Bridge {
        @JavascriptInterface public String stats() {
            try {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
                int n = Runtime.getRuntime().availableProcessors();
                long cur = 0, max = 0;
                for (int i = 0; i < n; i++) {
                    String base = "/sys/devices/system/cpu/cpu" + i + "/cpufreq/";
                    cur = Math.max(cur, readL(base + "scaling_cur_freq"));
                    max = Math.max(max, readL(base + "cpuinfo_max_freq"));
                }
                JSONObject o = new JSONObject();
                o.put("ramT", mi.totalMem); o.put("ramA", mi.availMem);
                o.put("stT", sf.getTotalBytes()); o.put("stF", sf.getAvailableBytes());
                o.put("cpu", cur); o.put("cpuMax", max); o.put("cores", n);
                o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        long readL(String p) {
            try (BufferedReader r = new BufferedReader(new FileReader(p))) {
                return Long.parseLong(r.readLine().trim());
            } catch (Exception e) { return -1; }
        }

        @JavascriptInterface public void apps() {
            new Thread(() -> {
                try {
                    PackageManager pm = getPackageManager();
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_LAUNCHER);
                    JSONArray arr = new JSONArray();
                    for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                        String pkg = r.activityInfo.packageName;
                        if (pkg.equals(getPackageName())) continue;
                        JSONObject o = new JSONObject();
                        o.put("p", pkg);
                        o.put("n", r.loadLabel(pm).toString());
                        o.put("i", icon(r.loadIcon(pm)));
                        arr.put(o);
                    }
                    js("onApps(" + arr + ")");
                } catch (Exception e) { js("onApps([])"); }
            }).start();
        }

        String icon(Drawable d) {
            int sz = 72;
            Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, sz, sz);
            d.draw(new Canvas(bm));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.PNG, 100, bo);
            bm.recycle();
            return "data:image/png;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        }

        @JavascriptInterface public boolean launch(String pkg) {
            if (pkg == null || !PKG_OK.matcher(pkg).matches()) return false;
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        }

        int killBg() {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            int n = 0;
            for (ApplicationInfo a : getPackageManager().getInstalledApplications(0)) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(getPackageName())) continue;
                am.killBackgroundProcesses(a.packageName);
                n++;
            }
            return n;
        }

        @JavascriptInterface public int clean() { return killBg(); }

        // ===== SHIZUKU =====
        int shzState() {
            try {
                if (!Shizuku.pingBinder()) return 0;
                return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ? 2 : 1;
            } catch (Throwable t) { return 0; }
        }

        @JavascriptInterface public int shz() { return shzState(); }

        @JavascriptInterface public void shzAsk() {
            try {
                if (Shizuku.pingBinder()) {
                    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(77);
                    return;
                }
            } catch (Throwable t) { }
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"));
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }

        @JavascriptInterface public void shzGrant() {
            new Thread(() -> {
                JSONArray r = new JSONArray();
                try {
                    if (shzState() == 2) {
                        String p = getPackageName();
                        String[][] c = {
                            {"WRITE_SECURE_SETTINGS", "pm grant " + p + " android.permission.WRITE_SECURE_SETTINGS"},
                            {"WRITE_SETTINGS", "appops set " + p + " WRITE_SETTINGS allow"},
                            {"DND", "cmd notification allow_dnd " + p},
                            {"OVERLAY", "appops set " + p + " SYSTEM_ALERT_WINDOW allow"}};
                        for (String[] x : c) {
                            Sh s = run(x[1]);
                            r.put(st(x[0], s.rc == 0, s.out.trim()));
                        }
                    }
                    JSONObject o = new JSONObject();
                    o.put("r", r);
                    js("onShz(" + o + ")");
                } catch (Exception e) { js("onShz({\"r\":[]})"); }
            }).start();
        }

        // ===== OPTIMEZ =====
        class Sh { int rc = -1; String out = ""; }

        // Jalankan perintah shell: lewat Shizuku bila siap, kalau tidak sebagai aplikasi biasa
        Sh run(String line) {
            Shell.R x = Shell.run(line);
            Sh r = new Sh();
            r.rc = x.rc; r.out = x.out;
            return r;
        }

        JSONObject st(String k, boolean ok, String d) throws Exception {
            JSONObject o = new JSONObject();
            o.put("k", k); o.put("ok", ok); o.put("d", d);
            return o;
        }

        SharedPreferences pr() { return getSharedPreferences("opz", MODE_PRIVATE); }

        void remember(String k, float cur) {
            if (!pr().contains(k)) pr().edit().putFloat(k, cur).apply();
        }

        long freeBytes() { return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes(); }

        long wipe(File d) {
            long n = 0;
            File[] k = d == null ? null : d.listFiles();
            if (k == null) return 0;
            for (File c : k) {
                if (c.isDirectory()) n += wipe(c); else n += c.length();
                c.delete();
            }
            return n;
        }

        // Tanpa Shizuku (Android 8+): meminta ruang besar membuat sistem membuang cache semua aplikasi
        boolean trimSystemCache() {
            if (Build.VERSION.SDK_INT < 26) return false;
            File f = new File(getCacheDir(), "trim.tmp");
            try {
                StorageManager sm = (StorageManager) getSystemService(Context.STORAGE_SERVICE);
                long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
                long free = freeBytes();
                if (can - free < (16L << 20)) return true;
                try (FileOutputStream o = new FileOutputStream(f)) {
                    sm.allocateBytes(o.getFD(), can - (8L << 20));
                }
                return true;
            } catch (Exception e) { return false; }
            finally { f.delete(); }
        }

        JSONObject junk() throws Exception {
            long before = freeBytes();
            wipe(getCacheDir());
            wipe(getExternalCacheDir());
            boolean sys = shzState() == 2 ? run("pm trim-caches 999G").rc == 0 : trimSystemCache();
            try { Thread.sleep(400); } catch (InterruptedException e) { }
            long freed = Math.max(0, freeBytes() - before);
            String d = freed > 1048576 ? (freed / 1048576) + " MB sampah dibersihkan" : "Sudah bersih";
            if (!sys) d += " (cache aplikasi lain tidak terjangkau)";
            JSONObject o = st("opJunk", true, d);
            o.put("freed", freed);
            return o;
        }

        JSONObject bg() throws Exception {
            int n = killBg();
            if (shzState() == 2) run("am kill-all");
            JSONObject o = st("opBg", true, n + " aplikasi latar ditutup");
            o.put("n", n);
            return o;
        }

        String[] ANIM = {Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE, Settings.Global.ANIMATOR_DURATION_SCALE};

        boolean putAnim(String k, float v) {
            if (shzState() == 2) run("settings put global " + k + " " + v);
            else {
                try { Settings.Global.putFloat(getContentResolver(), k, v); } catch (SecurityException e) { return false; }
            }
            return Settings.Global.getFloat(getContentResolver(), k, -1f) == v;
        }

        JSONObject anim() throws Exception {
            boolean ok = true;
            for (String k : ANIM) {
                remember("a_" + k, Settings.Global.getFloat(getContentResolver(), k, 1f));
                ok &= putAnim(k, 0f);
            }
            return st("opAnim", ok, ok ? "Animasi jendela, transisi, dan animator = 0x" : "Butuh Shizuku agar animasi bisa dimatikan");
        }

        boolean restoreAnim() {
            boolean ok = true;
            for (String k : ANIM) {
                float cur = Settings.Global.getFloat(getContentResolver(), k, 1f);
                if (pr().contains("a_" + k)) ok &= putAnim(k, pr().getFloat("a_" + k, 1f));
                else if (cur == 0f) ok &= putAnim(k, 1f);   // tersisa 0x tapi nilai asal tidak tercatat
                pr().edit().remove("a_" + k).apply();
            }
            return ok;
        }

        boolean logIs(String kb) {
            String o = run("logcat -g").out.toLowerCase(Locale.US);
            return o.contains("ring buffer is " + kb + " kib") || o.contains("ring buffer is " + kb + "kb");
        }

        JSONObject logBuf() throws Exception {
            run("logcat -G 64K");
            boolean ok = logIs("64");
            return st("opLog", ok, ok ? "Buffer log = 64K" : "Butuh Shizuku agar buffer log bisa diubah");
        }

        boolean on(JSONObject c, String k) { return c.optBoolean(k, false) || c.optInt(k, 0) != 0; }

        @JavascriptInterface public void optimez(String cfg) {
            new Thread(() -> {
                try {
                    JSONObject c = new JSONObject(cfg);
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    long ramB = mi.availMem;
                    JSONArray r = new JSONArray();
                    if (on(c, "opJunk")) r.put(junk());
                    if (on(c, "opBg")) r.put(bg());
                    if (on(c, "opAnim")) r.put(anim());
                    if (on(c, "opLog")) r.put(logBuf());
                    try { Thread.sleep(700); } catch (InterruptedException e) { }
                    am.getMemoryInfo(mi);
                    JSONObject o = new JSONObject();
                    o.put("r", r); o.put("ramB", ramB); o.put("ramA", mi.availMem);
                    js("onOptimez(" + o + ")");
                } catch (Exception e) { js("onOptimez({\"r\":[],\"err\":1})"); }
            }).start();
        }

        @JavascriptInterface public void normal(String cfg) {
            new Thread(() -> {
                try {
                    JSONObject c = new JSONObject(cfg);
                    JSONArray r = new JSONArray();
                    if (on(c, "opAnim")) r.put(st("opAnim", restoreAnim(), "Skala animasi dikembalikan"));
                    if (on(c, "opLog")) {
                        if (logIs("64")) run("logcat -G 256K");
                        r.put(st("opLog", !logIs("64"), "Buffer log kembali 256K"));
                    }
                    JSONObject o = new JSONObject();
                    o.put("r", r);
                    js("onNormal(" + o + ")");
                } catch (Exception e) { js("onNormal({\"r\":[]})"); }
            }).start();
        }

        // Game Mode (Android 12+), upaya terbaik lewat Shizuku
        @JavascriptInterface public void gameMode(String pkg, boolean on) {
            if (shzState() != 2 || pkg == null || !PKG_OK.matcher(pkg).matches()) return;
            new Thread(() -> {
                if (on) {
                    Sh r = run("cmd game set --mode performance " + pkg);
                    if (r.rc != 0 || r.out.toLowerCase(Locale.US).contains("unknown")) run("cmd game mode performance " + pkg);
                } else run("cmd game reset " + pkg);
            }).start();
        }

        @JavascriptInterface public void bootSound() {
            new Thread(() -> {
                try {
                    final int sr = 22050;
                    short[] pcm = synthBoot(sr);
                    AudioTrack tr = new AudioTrack(
                        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                        new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                        pcm.length * 2, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
                    tr.write(pcm, 0, pcm.length);
                    synchronized (MainActivity.this) {
                        if (isFinishing() || isDestroyed()) { tr.release(); return; }
                        stopBoot();
                        bootTrack = tr;
                        tr.play();
                    }
                } catch (Throwable e) { }
            }).start();
        }

        @JavascriptInterface public void bootStop() { stopBoot(); }

        void playX(short[] pcm, int sr) {
            try {
                AudioTrack tr = new AudioTrack(
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    pcm.length * 2, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
                tr.write(pcm, 0, pcm.length);
                synchronized (MainActivity.this) {
                    if (isFinishing() || isDestroyed()) { tr.release(); return; }
                    stopX();
                    xTrack = tr;
                    tr.play();
                }
            } catch (Throwable e) { }
        }

        @JavascriptInterface public void xSound(boolean on) {
            new Thread(() -> playX(synthX(22050, on), 22050)).start();
        }

        @JavascriptInterface public void notifSound(boolean warn) {
            new Thread(() -> playX(synthN(22050, warn), 22050)).start();
        }

        @JavascriptInterface public void delSound(boolean all) {
            new Thread(() -> playX(synthD(22050, all), 22050)).start();
        }

        @JavascriptInterface public void tick() {
            runOnUiThread(() -> web.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY));
        }

        long[] lastCpu = null;

        // Beban CPU dari /proc/stat (butuh Shizuku di Android 8+). -1 = tidak tersedia, -2 = sampel pertama
        @JavascriptInterface public void cpu() {
            new Thread(() -> {
                int pct = -1;
                try {
                    String line = null;
                    try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) { line = r.readLine(); } catch (Exception e) { }
                    if ((line == null || !line.startsWith("cpu")) && shzState() == 2) line = run("head -n 1 /proc/stat").out.trim();
                    if (line != null && line.startsWith("cpu")) {
                        String[] p = line.split("\\s+");
                        long idle = 0, total = 0;
                        for (int i = 1; i < p.length && i < 9; i++) {
                            long v = Long.parseLong(p[i]);
                            total += v;
                            if (i == 4 || i == 5) idle += v;
                        }
                        synchronized (Bridge.this) {
                            if (lastCpu == null || total <= lastCpu[1]) pct = -2;
                            else pct = (int) Math.round(100.0 * ((total - lastCpu[1]) - (idle - lastCpu[0])) / (total - lastCpu[1]));
                            lastCpu = new long[]{idle, total};
                        }
                    }
                } catch (Exception e) { }
                js("onCpu(" + pct + ")");
            }).start();
        }

        @JavascriptInterface public void ping() {
            new Thread(() -> {
                long ms = -1;
                try (Socket s = new Socket()) {
                    long t = System.nanoTime();
                    s.connect(new InetSocketAddress("8.8.8.8", 53), 2000);
                    ms = (System.nanoTime() - t) / 1000000;
                } catch (Exception e) { }
                js("onPing(" + ms + ")");
            }).start();
        }

        @JavascriptInterface public String battery() {
            try {
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                JSONObject o = new JSONObject();
                o.put("pct", b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                o.put("temp", b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0);
                o.put("chg", b.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING);
                o.put("v", b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));
                o.put("hl", b.getIntExtra(BatteryManager.EXTRA_HEALTH, 0));
                try {
                    BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
                    int ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                    if (ua != Integer.MIN_VALUE) {
                        int a = Math.abs(ua);
                        o.put("ma", a > 20000 ? a / 1000 : a);
                    }
                } catch (Throwable e) { }
                int th = -1;
                if (Build.VERSION.SDK_INT >= 29) {
                    try { th = ((PowerManager) getSystemService(POWER_SERVICE)).getCurrentThermalStatus(); } catch (Throwable e) { }
                }
                o.put("th", th);
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        // ===== v2.0: jaringan, clipboard =====
        @JavascriptInterface public String netInfo() {
            JSONObject o = new JSONObject();
            try {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
                String t = "none";
                if (nc != null) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) t = "wifi";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) t = "cell";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) t = "eth";
                    else t = "other";
                }
                o.put("t", t);
                if (t.equals("wifi")) {
                    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                    WifiInfo wi = wm.getConnectionInfo();
                    if (wi != null) { o.put("rssi", wi.getRssi()); o.put("link", wi.getLinkSpeed()); }
                }
            } catch (Throwable e) { }
            return o.toString();
        }

        @JavascriptInterface public void pingTest(String host, int port, int count) {
            final String h = host == null ? "" : host;
            final int pt = port > 0 && port < 65536 ? port : 53;
            final int n = Math.max(1, Math.min(count, 30));
            if (!h.matches("[A-Za-z0-9.\\-]+")) { js("onPingTest(null)"); return; }
            new Thread(() -> {
                long min = Long.MAX_VALUE, max = 0, sum = 0, prev = -1, jsum = 0;
                int ok = 0, jn = 0;
                for (int k = 0; k < n; k++) {
                    try (Socket s = new Socket()) {
                        long t = System.nanoTime();
                        s.connect(new InetSocketAddress(h, pt), 1500);
                        long ms = (System.nanoTime() - t) / 1000000;
                        ok++; sum += ms; min = Math.min(min, ms); max = Math.max(max, ms);
                        if (prev >= 0) { jsum += Math.abs(ms - prev); jn++; }
                        prev = ms;
                    } catch (Exception e) { }
                    try { Thread.sleep(150); } catch (InterruptedException e) { }
                }
                try {
                    JSONObject o = new JSONObject();
                    o.put("n", n); o.put("ok", ok);
                    o.put("avg", ok > 0 ? sum / ok : -1);
                    o.put("min", ok > 0 ? min : -1);
                    o.put("max", ok > 0 ? max : -1);
                    o.put("jit", jn > 0 ? jsum / jn : 0);
                    o.put("loss", (n - ok) * 100 / n);
                    js("onPingTest(" + o + ")");
                } catch (Exception e) { js("onPingTest(null)"); }
            }).start();
        }

        @JavascriptInterface public void copy(String text) {
            runOnUiThread(() -> {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("OptimezRiff", text));
                } catch (Exception e) { }
            });
        }

        @JavascriptInterface public String paste() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                ClipData d = cm.getPrimaryClip();
                if (d != null && d.getItemCount() > 0) {
                    CharSequence c = d.getItemAt(0).coerceToText(MainActivity.this);
                    return c == null ? "" : c.toString();
                }
            } catch (Exception e) { }
            return "";
        }

        @JavascriptInterface public boolean hasDnd() {
            return ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();
        }
        @JavascriptInterface public void askDnd() {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public void dnd(boolean on) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm.isNotificationPolicyAccessGranted())
                nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
        }

        @JavascriptInterface public boolean hasSecure() {
            return checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public boolean setDns(String host) {
            try {
                boolean ok;
                if (host == null || host.isEmpty()) {
                    ok = Settings.Global.putString(getContentResolver(), "private_dns_mode", "opportunistic");
                } else {
                    if (!HOST_OK.matcher(host).matches()) return false;
                    ok = Settings.Global.putString(getContentResolver(), "private_dns_specifier", host);
                    ok &= Settings.Global.putString(getContentResolver(), "private_dns_mode", "hostname");
                }
                return ok;
            } catch (Exception e) { return false; }
        }
        @JavascriptInterface public void dnsTest() {
            new Thread(() -> {
                String[][] d = {{"Google", "8.8.8.8", "dns.google"}, {"Cloudflare", "1.1.1.1", "one.one.one.one"},
                    {"Quad9", "9.9.9.9", "dns.quad9.net"}, {"AdGuard", "94.140.14.14", "dns.adguard.com"}};
                JSONArray arr = new JSONArray();
                for (String[] x : d) {
                    long sum = 0; int ok = 0;
                    for (int k = 0; k < 3; k++) {
                        try (Socket s = new Socket()) {
                            long t = System.nanoTime();
                            s.connect(new InetSocketAddress(x[1], 53), 2000);
                            sum += (System.nanoTime() - t) / 1000000; ok++;
                        } catch (Exception e) { }
                    }
                    try {
                        JSONObject o = new JSONObject();
                        o.put("n", x[0]); o.put("h", x[2]); o.put("ms", ok > 0 ? sum / ok : -1);
                        arr.put(o);
                    } catch (Exception e) { }
                }
                js("onDns(" + arr + ")");
            }).start();
        }

        @JavascriptInterface public String getBright() {
            try {
                JSONObject o = new JSONObject();
                o.put("v", Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128));
                o.put("m", Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 1));
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }
        @JavascriptInterface public void setBright(int v, int m) {
            try {
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, m == 0 ? 0 : 1);
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(1, Math.min(255, v)));
            } catch (Exception e) { }
        }

        @JavascriptInterface public String pending() {
            String p = pending; pending = null; return p == null ? "" : p;
        }

        @JavascriptInterface public void shortcuts(String json) {
            if (Build.VERSION.SDK_INT < 25) return;
            try {
                ShortcutManager sm = getSystemService(ShortcutManager.class);
                JSONArray a = new JSONArray(json);
                PackageManager pm = getPackageManager();
                List<ShortcutInfo> l = new ArrayList<>();
                for (int i = 0; i < a.length() && i < 4; i++) {
                    JSONObject o = a.getJSONObject(i);
                    String p = o.getString("p");
                    if (!PKG_OK.matcher(p).matches()) continue;
                    Intent in = new Intent(MainActivity.this, MainActivity.class).setAction(Intent.ACTION_VIEW).putExtra("pkg", p);
                    Drawable d = pm.getApplicationIcon(p);
                    Bitmap bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(new Canvas(bm));
                    l.add(new ShortcutInfo.Builder(MainActivity.this, p).setShortLabel(o.getString("n"))
                        .setIcon(Icon.createWithBitmap(bm)).setIntent(in).build());
                }
                sm.setDynamicShortcuts(l);
            } catch (Exception e) { }
        }

        @JavascriptInterface public float maxHz() {
            float m = 60;
            try {
                for (Display.Mode x : getWindowManager().getDefaultDisplay().getSupportedModes()) m = Math.max(m, x.getRefreshRate());
            } catch (Exception e) { }
            return m;
        }
        @JavascriptInterface public boolean canWrite() { return Settings.System.canWrite(MainActivity.this); }
        @JavascriptInterface public void askWrite() {
            startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public boolean setHz(float min, float peak) {
            try {
                if (!(min >= 0 && min <= 240 && peak >= 0 && peak <= 240)) return false;
                Settings.System.putFloat(getContentResolver(), "min_refresh_rate", min);
                Settings.System.putFloat(getContentResolver(), "peak_refresh_rate", peak);
                return true;
            } catch (Exception e) { return false; }
        }

        // ===== Game Space (overlay) =====
        @JavascriptInterface public boolean gsCan() { return Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface public void gsAsk() {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public boolean gsOn() { return GameSpaceService.running; }
        @JavascriptInterface public boolean gsStart(String pkg, String accent) {
            if (!Settings.canDrawOverlays(MainActivity.this)) return false;
            try {
                Intent i = new Intent(MainActivity.this, GameSpaceService.class)
                    .putExtra("pkg", pkg != null && PKG_OK.matcher(pkg).matches() ? pkg : "")
                    .putExtra("accent", accent == null ? "" : accent);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
                return true;
            } catch (Throwable t) { return false; }
        }
        @JavascriptInterface public void gsStop() {
            try { stopService(new Intent(MainActivity.this, GameSpaceService.class)); } catch (Throwable t) { }
        }

        @JavascriptInterface public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }

    /**
     * Game Space: tombol pemicu mengambang di tepi layar. Ketuk untuk membuka panel GAME CORNER
     * (refresh rate, monitor, DNS, crosshair, boost, kunci rotasi, DND, kunci kecerahan, respons sentuh,
     * tangkapan layar, tampilan ketukan, X-MODE). Tahan lama tombol pemicu untuk menutup Game Space.
     * Tanpa iklan, tanpa jaringan selain ping ke 8.8.8.8:53 untuk monitor.
     */
    public static class GameSpaceService extends Service {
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
                try { r = boostRun(); } catch (Throwable e) { r = "gagal"; }
                toast("Boost: " + r);
            }).start();
        }

        String boostRun() {
        Context c = getApplicationContext();
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long before = mi.availMem;
        for (ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(c.getPackageName())) continue;
            am.killBackgroundProcesses(a.packageName);
        }
        wipeDir(c.getCacheDir());
        wipeDir(c.getExternalCacheDir());
        try { Thread.sleep(700); } catch (InterruptedException e) { }
        am.getMemoryInfo(mi);
        return "RAM +" + Math.max(0, (mi.availMem - before) >> 20) + " MB";
    }

    void wipeDir(File d) {
        File[] k = d == null ? null : d.listFiles();
        if (k == null) return;
        for (File f : k) {
            if (f.isDirectory()) wipeDir(f);
            f.delete();
        }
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
}
