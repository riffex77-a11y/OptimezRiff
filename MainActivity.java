package com.optimezriff.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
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
import android.os.PowerManager;
import android.os.BatteryManager;
import android.provider.Settings;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import org.json.JSONObject;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.Service;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.view.HapticFeedbackConstants;
import android.graphics.LinearGradient;
import android.graphics.Shader;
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
    volatile boolean fullScreen;
    String pending;
    final java.util.concurrent.ExecutorService stateEx = java.util.concurrent.Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String pk0 = getIntent().getStringExtra("pkg");
        pending = pk0 != null && PKG_OK.matcher(pk0).matches() ? pk0 : null;
        getWindow().setStatusBarColor(0xFF050507);
        getWindow().setNavigationBarColor(0xFF050507);
        web = new WebView(this);
        web.setBackgroundColor(0xFF050507);
        web.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        // targetSdk 35: Android 15 memaksa tampilan tepi-ke-tepi, jadi sisipan bilah sistem ditangani sendiri
        getWindow().getDecorView().setBackgroundColor(0xFF050507);
        web.setOnApplyWindowInsetsListener((v, ins) -> {
            int l, t, r, bt;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets si = ins.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = ins.getInsets(android.view.WindowInsets.Type.ime());
                l = si.left; t = si.top; r = si.right; bt = Math.max(si.bottom, ime.bottom);
            } else {
                l = ins.getSystemWindowInsetLeft(); t = ins.getSystemWindowInsetTop();
                r = ins.getSystemWindowInsetRight(); bt = ins.getSystemWindowInsetBottom();
            }
            if (fullScreen) { v.setPadding(0, 0, 0, 0); return ins; } // intro/halaman Main: layar penuh
            v.setPadding(l, t, r, bt);
            return ins;
        });
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false); // video intro tombol Main
        // Kunci WebView: hanya konten lokal aplikasi, tidak boleh membuka halaman luar yang bisa memakai jembatan Native
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        // Poster video bawaan WebView = ikon play abu-abu; ganti dengan bitmap transparan
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public Bitmap getDefaultVideoPoster() {
                return Bitmap.createBitmap(new int[]{0}, 1, 1, Bitmap.Config.ARGB_8888);
            }
            @Override public View getVideoLoadingProgressView() { return new View(MainActivity.this); }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith("file:///android_asset/");
            }
        });
        bridge = new Bridge();
        web.addJavascriptInterface(bridge, "Native");
        web.loadUrl("file:///android_asset/index.html");
        adbWatch(true);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String p = i.getStringExtra("pkg");
        // pkg datang dari intent (Activity ini exported): hanya terima nama paket valid, cegah injeksi JS
        if (p != null && PKG_OK.matcher(p).matches()) js("openGame('" + p + "')");
    }

    void openNotifSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable e) { }
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != 77 || perms == null) return;
        for (int k = 0; k < perms.length; k++) {
            if (!"android.permission.POST_NOTIFICATIONS".equals(perms[k])) continue;
            boolean ok = k < res.length && res[k] == PackageManager.PERMISSION_GRANTED;
            // Ditolak dan sistem tidak mau menampilkan dialog lagi: arahkan ke setelan notifikasi aplikasi
            if (!ok && Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(perms[k])) openNotifSettings();
            js("if(window.onNotif)onNotif(" + ok + ")");
        }
    }

    @Override protected void onPause() {
        super.onPause();
        lcAdd("P");
        stopBoot();
        netWatch(false);
        try { web.evaluateJavascript("if(window.svFlush)svFlush()", null); } catch (Throwable t) { }
        if (!hubHold) { web.onPause(); web.pauseTimers(); }
    }

    // Halaman Main (landscape) TIDAK disentuh saat pindah ke game: mengubah DOM/orientasi di tengah animasi
    // pindah-app membuat lobi APK sempat terlihat. Reset hanya dilakukan native, setelah jeda, saat app sudah di belakang.
    volatile boolean hubHold, hubStopped;
    long hubTs; final StringBuilder lc = new StringBuilder();
    void lcAdd(String e) { if (hubHold) lc.append(e).append('+').append(android.os.SystemClock.elapsedRealtime() - hubTs).append(' '); }
    private final Runnable hubReset = () -> {
        if (!hubHold) return;
        try { this.bridge.immersive(false); } catch (Throwable t) { }
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    };
    @Override protected void onStop() {
        super.onStop();
        lcAdd("S");
        if (hubHold) hubStopped = true;
        if (hubHold) { web.onPause(); web.pauseTimers(); }
        if (hubHold) web.postDelayed(hubReset, 2500);
    }

    @Override protected void onResume() {
        super.onResume();
        web.resumeTimers();
        web.onResume();
        web.removeCallbacks(hubReset);
        lcAdd("R");
        if (hubHold && (!hubStopped || android.os.SystemClock.elapsedRealtime() - hubTs < 2500)) {
            // resume palsu tepat setelah game dibuka: biarkan halaman miring tetap tampil
            lcAdd("skip");
        } else if (hubHold) {
            hubReset.run();
            web.setVisibility(View.INVISIBLE);
            web.evaluateJavascript("if(window.leaveHub)leaveHub();if(window.back)back()", v -> web.postDelayed(() -> web.setVisibility(View.VISIBLE), 150));
            web.postDelayed(() -> web.setVisibility(View.VISIBLE), 700);
        } else web.evaluateJavascript("if(window.back)back()", null);
        adbAuto();
        netWatch(true);
    }

    // Debugging nirkabel dinyalakan lagi (sering mati sendiri saat WiFi berganti/layar lama mati): sambung ulang otomatis
    private android.database.ContentObserver adbObs;

    void adbWatch(boolean on) {
        try {
            if (on && adbObs == null && AdbShell.supported()) {
                adbObs = new android.database.ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override public void onChange(boolean self) {
                        int en = 0;
                        try { en = Settings.Global.getInt(getContentResolver(), "adb_wifi_enabled", 0); } catch (Throwable t) { }
                        if (en != 1 || !AdbShell.paired(MainActivity.this) || AdbShell.connected()) return;
                        final Context app = getApplicationContext();
                        new Thread(() -> {
                            try { Thread.sleep(1500); } catch (InterruptedException e) { }   // beri waktu mDNS mengumumkan layanan
                            for (int i = 0; i < 6 && !AdbShell.connected(); i++) {
                                if (AdbShell.AUTO_BUSY.compareAndSet(false, true)) {
                                    try {
                                        if (AdbShell.connect(app, 3000)) { js("if(window.onAdb)onAdb(\"ok\",2)"); return; }
                                    } finally { AdbShell.AUTO_BUSY.set(false); }
                                }
                                try { Thread.sleep(2500); } catch (InterruptedException e) { }
                            }
                        }).start();
                    }
                };
                getContentResolver().registerContentObserver(Settings.Global.getUriFor("adb_wifi_enabled"), false, adbObs);
            } else if (!on && adbObs != null) {
                getContentResolver().unregisterContentObserver(adbObs);
                adbObs = null;
            }
        } catch (Throwable t) { adbObs = null; }
    }

    // Jaringan berganti (WiFi pindah): periksa sambungan ADB, bila putus coba sambung ulang beberapa kali
    private ConnectivityManager.NetworkCallback netCb;

    void netWatch(boolean on) {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            if (on && netCb == null) {
                netCb = new ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(android.net.Network n) {
                        if (!AdbShell.supported() || !AdbShell.paired(MainActivity.this)) return;
                        final Context app = getApplicationContext();
                        new Thread(() -> {
                            try { Thread.sleep(2000); } catch (InterruptedException e) { }   // beri waktu mDNS di jaringan baru
                            if (AdbShell.connected() && AdbShell.alive()) return;
                            for (int i = 0; i < 3 && !AdbShell.connected(); i++) {
                                if (AdbShell.AUTO_BUSY.compareAndSet(false, true)) {
                                    try {
                                        if (AdbShell.connect(app, 3000)) { js("if(window.onAdb)onAdb(\"ok\",2)"); return; }
                                    } finally { AdbShell.AUTO_BUSY.set(false); }
                                }
                                try { Thread.sleep(2500); } catch (InterruptedException e) { }
                            }
                        }).start();
                    }
                };
                cm.registerDefaultNetworkCallback(netCb);
            } else if (!on && netCb != null) {
                cm.unregisterNetworkCallback(netCb);
                netCb = null;
            }
        } catch (Throwable t) { netCb = null; }
    }

    // Sambung ulang otomatis ke ADB nirkabel (bila sudah pernah pairing) tanpa mengganggu tampilan
    void adbAuto() {
        // sudah pernah pairing: notifikasi "masukkan kode" tidak diperlukan lagi
        if (AdbShell.supported() && AdbShell.paired(this)) AdbPairReceiver.clearStale(this);
        if (!AdbShell.supported() || AdbShell.connected() || !AdbShell.paired(this)) return;
        if (!AdbShell.AUTO_BUSY.compareAndSet(false, true)) return;
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                if (AdbShell.connect(app, 3000)) js("if(window.onAdb)onAdb(\"ok\",2)");
            } finally { AdbShell.AUTO_BUSY.set(false); }
        }).start();
    }

    // ---- Refresh rate: tulis setelan, lalu cek hasilnya. Sebagian perangkat menormalkan atau menimpa nilai setelan
    // (mis. min 0 dibaca ulang sebagai nilai lain), padahal layar sudah berubah. Karena itu keberhasilan juga dinilai
    // dari refresh rate layar yang sebenarnya, dan pengecekan diberi jeda sampai nilainya menetap.
    static float hzMaxOf(Context c) {
        float m = 60;
        try {
            for (Display.Mode x : ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getSupportedModes()) m = Math.max(m, x.getRefreshRate());
        } catch (Throwable e) { }
        return m;
    }

    static boolean hzOk(Context c, float min, float peak) {
        try {
            ContentResolver cr = c.getContentResolver();
            float mn = Settings.System.getFloat(cr, "min_refresh_rate", -1f), pk = Settings.System.getFloat(cr, "peak_refresh_rate", -1f);
            float mx = hzMaxOf(c);
            boolean pkOk = Math.abs(pk - peak) < 0.5f || (peak >= mx - 1 && pk <= 0);
            boolean mnOk = min <= 0 || Math.abs(mn - min) < 0.5f;
            if (pkOk && mnOk) return true;
            float cur = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRefreshRate();
            if (min > 0 && min >= mx - 1) return cur >= mx - 1;
            if (peak > 0 && peak <= 61) return cur <= 61.5f;
        } catch (Throwable e) { }
        return false;
    }

    /** Jangan panggil dari thread utama (ada jeda dan perintah shell). */
    static boolean applyHz(Context c, float min, float peak) {
        try {
            ContentResolver cr = c.getContentResolver();
            try {
                Settings.System.putFloat(cr, "min_refresh_rate", min);
                Settings.System.putFloat(cr, "peak_refresh_rate", peak);
            } catch (Throwable e) { }
            if (hzOk(c, min, peak)) return true;
            if (Shell.ready()) {
                Shell.run(String.format(Locale.US, "settings put system min_refresh_rate %.1f; settings put system peak_refresh_rate %.1f", min, peak));
            }
            for (int i = 0; i < 8; i++) {
                if (hzOk(c, min, peak)) return true;
                try { Thread.sleep(150); } catch (InterruptedException e) { break; }
            }
            return hzOk(c, min, peak);
        } catch (Throwable e) { return false; }
    }

    @Override protected void onDestroy() {
        adbWatch(false);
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

    static final int REQ_BK_SAVE = 4101, REQ_BK_LOAD = 4102;
    String bkPending;

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_BK_SAVE && req != REQ_BK_LOAD) return;
        final String pend = bkPending;
        bkPending = null;
        if (res != RESULT_OK || data == null || data.getData() == null) { js("onBackup({\"cancel\":1})"); return; }
        final Uri u = data.getData();
        new Thread(() -> {
            try {
                if (req == REQ_BK_SAVE) {
                    if (pend == null) throw new Exception("kosong");
                    try (java.io.OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                        o.write(pend.getBytes("UTF-8"));
                    }
                    js("onBackup({\"ok\":1})");
                } else {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] b = new byte[8192];
                    int n;
                    long tot = 0;
                    try (InputStream in = getContentResolver().openInputStream(u)) {
                        while ((n = in.read(b)) > 0) {
                            tot += n;
                            if (tot > 2000000) throw new Exception("terlalu besar");
                            bo.write(b, 0, n);
                        }
                    }
                    js("onBackup({\"ok\":1,\"data\":" + JSONObject.quote(bo.toString("UTF-8")) + "})");
                }
            } catch (Throwable e) { js("onBackup({\"err\":1})"); }
        }).start();
    }

    // U+2028/U+2029 (mis. di nama aplikasi) memutus literal string JS di WebView lama, jadi di-escape
    void js(String code) {
        final String c = code.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        runOnUiThread(() -> { if (!isDestroyed()) { try { web.evaluateJavascript(c, null); } catch (Throwable e) { } } });
    }

    Bridge bridge;
    class Bridge {
        @JavascriptInterface public void hubHold(boolean on) { hubHold = on; if (on) { hubTs = android.os.SystemClock.elapsedRealtime(); hubStopped = false; lc.setLength(0); } }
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
                        String ck = pkg + "|" + new File(r.activityInfo.applicationInfo.sourceDir).lastModified();
                        String ic = iconCache.get(ck);
                        if (ic == null) { ic = icon(r.loadIcon(pm)); iconCache.put(ck, ic); }
                        o.put("i", ic);
                        arr.put(o);
                    }
                    js("onApps(" + arr + ")");
                } catch (Exception e) { js("onApps([])"); }
            }).start();
        }

        // WebP kecil (jauh lebih ringan dari PNG) dan di-cache per paket, jadi membuka daftar aplikasi berikutnya cepat
        final java.util.concurrent.ConcurrentHashMap<String, String> iconCache = new java.util.concurrent.ConcurrentHashMap<>();

        String icon(Drawable d) {
            int sz = 72;
            Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, sz, sz);
            d.draw(new Canvas(bm));
            ByteArrayOutputStream bo = new ByteArrayOutputStream(4096);
            bm.compress(Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP, 85, bo);
            bm.recycle();
            return "data:image/webp;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        }

        // Layar penuh sungguhan (tanpa bilah sistem & poni) untuk intro dan halaman Main
        @JavascriptInterface public void immersive(boolean on) {
            runOnUiThread(() -> {
                fullScreen = on;
                android.view.Window w = getWindow();
                if (Build.VERSION.SDK_INT >= 28) {
                    WindowManager.LayoutParams lp = w.getAttributes();
                    lp.layoutInDisplayCutoutMode = on
                        ? (Build.VERSION.SDK_INT >= 30 ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES)
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                    w.setAttributes(lp);
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    android.view.WindowInsetsController c = w.getInsetsController();
                    if (c != null) {
                        if (on) {
                            c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                            c.hide(android.view.WindowInsets.Type.systemBars());
                        } else c.show(android.view.WindowInsets.Type.systemBars());
                    }
                } else {
                    w.getDecorView().setSystemUiVisibility(on
                        ? (View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
                        : View.SYSTEM_UI_FLAG_VISIBLE);
                }
                web.requestApplyInsets();
            });
        }

        // Intro tombol Main: paksa landscape saat video, kembali bebas setelahnya
        @JavascriptInterface public void orient(boolean land) {
            runOnUiThread(() -> setRequestedOrientation(land
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
        }

        @JavascriptInterface public boolean launch(String pkg) {
            if (pkg == null || !PKG_OK.matcher(pkg).matches()) return false;
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        }

        int killBg() { return killBg(null); }

        int killBg(String keep) {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            int n = 0;
            for (ApplicationInfo a : getPackageManager().getInstalledApplications(0)) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(getPackageName())) continue;
                if (keep != null && a.packageName.equals(keep)) continue;
                am.killBackgroundProcesses(a.packageName);
                n++;
            }
            return n;
        }

        // berjalan di latar supaya halaman tidak membeku saat membuka game; game yang akan dibuka tidak ikut ditutup
        @JavascriptInterface public int clean() { new Thread(() -> killBg()).start(); return 0; }

        @JavascriptInterface public void cleanKeep(String keep) {
            final String k = (keep != null && PKG_OK.matcher(keep).matches()) ? keep : null;
            new Thread(() -> killBg(k)).start();
        }

        // ===== IZIN SHELL (ADB NIRKABEL) =====
        // 0 = tidak didukung (Android 10 ke bawah), 1 = belum tersambung, 2 = tersambung
        int shzState() {
            if (!AdbShell.supported()) return 0;
            return AdbShell.connected() ? 2 : 1;
        }

        // ===== IZIN NOTIFIKASI (diminta saat aktivasi pertama, dibutuhkan untuk kode pairing) =====
        @JavascriptInterface public boolean hasNotif() {
            try { return ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled(); }
            catch (Throwable t) { return true; }
        }

        @JavascriptInterface public void askNotif() {
            runOnUiThread(() -> {
                try {
                    if (hasNotif()) { js("if(window.onNotif)onNotif(true)"); return; }
                    if (Build.VERSION.SDK_INT >= 33) {
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
                    } else {
                        openNotifSettings();
                    }
                } catch (Throwable t) { }
            });
        }

        // ===== Penyimpanan data aplikasi (cadangan native untuk localStorage WebView) =====
        @JavascriptInterface public String loadState() {
            try { return getSharedPreferences("dr_state", MODE_PRIVATE).getString("s", ""); }
            catch (Throwable t) { return ""; }
        }

        @JavascriptInterface public void saveState(final String json) {
            if (json == null || json.length() > 3000000) return;
            stateEx.execute(() -> {
                try { getSharedPreferences("dr_state", MODE_PRIVATE).edit().putString("s", json).commit(); }
                catch (Throwable t) { }
            });
        }

        @JavascriptInterface public String ver() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable t) { return ""; }
        }

        // ===== Pengecualian hemat baterai (supaya service Game Space tidak dimatikan sistem) =====
        @JavascriptInterface public boolean hasBatt() {
            try { return ((PowerManager) getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()); }
            catch (Throwable t) { return true; }
        }

        @JavascriptInterface public void askBatt() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable t) {
                    try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable e) { }
                }
            });
        }

        // Cek hidup-tidaknya sambungan ADB (ringan, tidak antre). Hasil dikirim ke JS lewat onAdbPing(true/false)
        @JavascriptInterface public void adbPing() {
            new Thread(() -> {
                boolean ok = AdbShell.alive();
                js("if(window.onAdbPing)onAdbPing(" + ok + ")");
            }).start();
        }

        // ===== ADB NIRKABEL (Android 11+) =====
        @JavascriptInterface public int adb() {
            if (!AdbShell.supported()) return 0;
            return AdbShell.connected() ? 2 : 1;
        }

        @JavascriptInterface public boolean adbPaired() { return AdbShell.supported() && AdbShell.paired(getApplicationContext()); }

        void adbDone(String msg) {
            js("if(window.onAdb)onAdb(" + JSONObject.quote(msg == null ? "" : msg) + "," + adb() + ")");
        }

        // Langkah 1 pairing: siapkan kunci, cari port pairing otomatis, tampilkan kolom kode di notifikasi, buka Opsi Pengembang
        @JavascriptInterface public void adbGuide() {
            if (!AdbShell.supported()) { adbDone("Butuh Android 11 atau lebih baru"); return; }
            final Context app = getApplicationContext();
            runOnUiThread(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
                } catch (Throwable t) { }
            });
            new Thread(() -> {
                AdbShell.warmUp(app);
                AdbShell.startPairDiscovery(app);
                AdbPairReceiver.post(app, "Buka Opsi Pengembang, aktifkan Debugging nirkabel, ketuk \"Pairing perangkat dengan kode pairing\", lalu ketik 6 angka di sini", true);
            }).start();
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable t) {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable e) { }
                }
            });
        }

        // Sambung ulang (sudah pernah pairing). Debugging nirkabel harus menyala dan WiFi aktif
        @JavascriptInterface public void adbConnect() {
            final Context app = getApplicationContext();
            new Thread(() -> {
                boolean ok = AdbShell.connect(app, 8000);
                if (ok) shzGrant();
                adbDone(ok ? "ok" : AdbShell.lastError);
            }).start();
        }

        @JavascriptInterface public void adbOff() {
            new Thread(() -> { AdbShell.disconnect(); adbDone(""); }).start();
        }

        @JavascriptInterface public int shz() { return shzState(); }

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
                            {"OVERLAY", "appops set " + p + " SYSTEM_ALERT_WINDOW allow"},
                            {"BATTERY", "cmd deviceidle whitelist +" + p},
                            {"USAGE", "appops set " + p + " GET_USAGE_STATS allow"}};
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

        // Jalankan perintah shell: lewat ADB nirkabel bila tersambung, kalau tidak sebagai aplikasi biasa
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

        // Tanpa ADB nirkabel (Android 8+): meminta ruang besar membuat sistem membuang cache semua aplikasi
        boolean trimSystemCache() {
            if (Build.VERSION.SDK_INT < 26) return false;
            File f = new File(getCacheDir(), "trim.tmp");
            try {
                StorageManager sm = (StorageManager) getSystemService(Context.STORAGE_SERVICE);
                long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
                long free = freeBytes();
                if (can - free < (16L << 20)) return true;
                try (FileOutputStream o = new FileOutputStream(f)) {
                    sm.allocateBytes(o.getFD(), can - (64L << 20));
                }
                return true;
            } catch (Exception e) { return false; }
            finally { f.delete(); }
        }

        // ===== Skrip ADB digabung: satu perintah untuk seluruh OPTIMEZ =====
        final String JUNK_CMD = "echo \"__J:$(du -sck /sdcard/Android/data/*/cache /sdcard/Android/media/*/cache 2>/dev/null | tail -n 1)\"; rm -rf /sdcard/Android/data/*/cache/* /sdcard/Android/media/*/cache/* 2>/dev/null";
        final String PS_CNT = "ps -A -o NAME 2>/dev/null | grep -c '\\.'";
        final String BG_CMD = "echo \"__P0:$(" + PS_CNT + ")\"; am kill-all; echo \"__P1:$(" + PS_CNT + ")\"";

        long t0() { return android.os.SystemClock.elapsedRealtime(); }

        long tagLong(String s, String tag) {
            try {
                int i = s == null ? -1 : s.indexOf(tag);
                if (i < 0) return 0;
                i += tag.length();
                int e = i;
                while (e < s.length() && Character.isDigit(s.charAt(e))) e++;
                return e > i ? Long.parseLong(s.substring(i, e)) : 0;
            } catch (Throwable t) { return 0; }
        }

        JSONObject junk(boolean fast, String batch) throws Exception {
            long ts = t0();
            long before = freeBytes();
            long freed = wipe(getCacheDir()) + wipe(getExternalCacheDir());
            boolean sys = true;
            if (shzState() == 2) {
                String out = batch != null ? batch : Shell.runT(JUNK_CMD, 5000).out;
                freed += tagLong(out, "__J:") * 1024L;
            } else {
                sys = trimSystemCache();
                try { Thread.sleep(fast ? 150 : 400); } catch (InterruptedException e) { }
                freed = Math.max(freed, freeBytes() - before);
            }
            String d = freed > 1048576 ? (freed / 1048576) + " MB sampah dibersihkan" : (freed > 1024 ? (freed / 1024) + " KB sampah dibersihkan" : "Sudah bersih");
            if (!sys) d += " (cache aplikasi lain tidak terjangkau)";
            JSONObject o = st("opJunk", true, d);
            o.put("freed", freed);
            o.put("ms", t0() - ts);
            return o;
        }

        JSONObject bg(String batch) throws Exception {
            long ts = t0();
            int n;
            String d;
            if (shzState() == 2) {
                String out = batch != null ? batch : Shell.runT(BG_CMD, 4000).out;
                // jumlah proses aplikasi yang benar-benar hilang (sebelum dan sesudah), bukan jumlah aplikasi terpasang
                n = (int) Math.max(0, tagLong(out, "__P0:") - tagLong(out, "__P1:"));
                d = n + " proses latar ditutup";
            } else {
                n = killBg();
                d = "Perintah tutup dikirim ke " + n + " aplikasi";
            }
            JSONObject o = st("opBg", true, d);
            o.put("n", n);
            o.put("ms", t0() - ts);
            return o;
        }

        String[] ANIM = {Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE, Settings.Global.ANIMATOR_DURATION_SCALE};

        boolean putAnim(String k, float v) {
            if (Settings.Global.getFloat(getContentResolver(), k, -1f) == v) return true;
            if (shzState() == 2) run("settings put global " + k + " " + v);
            else {
                try { Settings.Global.putFloat(getContentResolver(), k, v); } catch (SecurityException e) { return false; }
            }
            return Settings.Global.getFloat(getContentResolver(), k, -1f) == v;
        }

        String animCmd() {
            return "settings put global " + ANIM[0] + " 0; settings put global " + ANIM[1] + " 0; settings put global " + ANIM[2] + " 0";
        }

        JSONObject anim(boolean batched) throws Exception {
            long ts = t0();
            boolean ok = true;
            for (String k : ANIM) remember("a_" + k, Settings.Global.getFloat(getContentResolver(), k, 1f));
            if (!batched && shzState() == 2) run(animCmd());
            for (String k : ANIM) ok &= putAnim(k, 0f);
            JSONObject o = st("opAnim", ok, ok ? "Animasi jendela, transisi, dan animator = 0x" : "Butuh ADB nirkabel agar animasi bisa dimatikan");
            o.put("ms", t0() - ts);
            return o;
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

        // ===== Pemindaian WiFi/Bluetooth di latar: dimatikan saat OPTIMEZ, dikembalikan ke nilai asli saat Normal =====
        final String[] SCAN = {"wifi_scan_always_enabled", "ble_scan_always_enabled"};

        int gInt(String k) { return Settings.Global.getInt(getContentResolver(), k, -1); }

        void rememberScan() {
            for (String k : SCAN) if (!pr().contains("s_" + k)) pr().edit().putInt("s_" + k, gInt(k)).apply();
        }

        String scanCmd() { return "settings put global " + SCAN[0] + " 0; settings put global " + SCAN[1] + " 0"; }

        boolean putGInt(String k, int v) {
            if (gInt(k) == v) return true;
            if (shzState() == 2) run("settings put global " + k + " " + v);
            else {
                try { Settings.Global.putInt(getContentResolver(), k, v); } catch (SecurityException e) { return false; }
            }
            return gInt(k) == v;
        }

        JSONObject scan(boolean batched) throws Exception {
            long ts = t0();
            rememberScan();
            if (!batched && shzState() == 2) run(scanCmd());
            boolean ok = true;
            for (String k : SCAN) ok &= putGInt(k, 0);
            JSONObject o = st("opScan", ok, ok ? "Pemindaian WiFi/Bluetooth latar dimatikan" : "Butuh ADB nirkabel agar pemindaian latar bisa dimatikan");
            o.put("ms", t0() - ts);
            return o;
        }

        boolean restoreScan() {
            boolean ok = true;
            for (String k : SCAN) {
                String pk = "s_" + k;
                if (!pr().contains(pk)) continue;
                int v = pr().getInt(pk, -1);
                boolean done;
                if (v < 0) {   // sebelumnya belum pernah diatur: hapus nilainya
                    if (shzState() == 2) { run("settings delete global " + k); done = gInt(k) == -1; }
                    else done = false;
                } else done = putGInt(k, v);
                if (done) pr().edit().remove(pk).apply();
                ok &= done;
            }
            return ok;
        }

        boolean on(JSONObject c, String k) { return c.optBoolean(k, false) || c.optInt(k, 0) != 0; }

        boolean batchFailed(String s, boolean needOut) {
            if (s == null) return true;
            if (s.contains("ADB sibuk") || s.contains("ADB belum tersambung")) return true;
            return needOut && s.trim().isEmpty();
        }

        String sec(long ms) { return String.format(Locale.US, "%.1f", ms / 1000.0); }

        @JavascriptInterface public void optimez(String cfg) {
            new Thread(() -> {
                Shell.HOLD.incrementAndGet();   // pembacaan CPU/FPS/foreground berhenti sebentar agar tidak antre di jalur ADB
                try {
                    long tAll = t0();
                    JSONObject c = new JSONObject(cfg);
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    long ramB = mi.availMem;
                    final boolean fast = on(c, "fast");
                    boolean doJ = on(c, "opJunk"), doB = on(c, "opBg"), doA = on(c, "opAnim"), doS = on(c, "opScan");
                    String batch = null;
                    boolean busy = false;
                    long adbMs = 0;
                    Thread kt = null;
                    if (shzState() == 2) {
                        if (doA) for (String k : ANIM) remember("a_" + k, Settings.Global.getFloat(getContentResolver(), k, 1f));
                        if (doS) rememberScan();
                        StringBuilder sb = new StringBuilder();
                        if (doJ) sb.append(JUNK_CMD).append("; ");
                        if (doB) sb.append(BG_CMD).append("; ");
                        if (doA) sb.append(animCmd()).append("; ");
                        if (doS) sb.append(scanCmd()).append("; ");
                        // penutupan lewat API berjalan paralel dengan skrip ADB (ditunda sebentar supaya hitungan 'sebelum' tidak terpengaruh)
                        if (doB) {
                            kt = new Thread(() -> {
                                try { Thread.sleep(300); } catch (InterruptedException e) { }
                                try { killBg(); } catch (Throwable e) { }
                            });
                            kt.start();
                        }
                        final String script = sb.toString();
                        long ta = t0();
                        batch = Shell.runT(script, 8000).out;
                        if (batchFailed(batch, doJ || doB)) {
                            // jalur ADB sibuk atau keluaran kosong: coba sekali lagi sebelum menyerah
                            try { Thread.sleep(600); } catch (InterruptedException e) { }
                            batch = Shell.runT(script, 8000).out;
                        }
                        busy = batchFailed(batch, doJ || doB);
                        adbMs = t0() - ta;
                        if (kt != null) kt.join(3000);
                    }
                    JSONArray r = new JSONArray();
                    if (doJ) r.put(junk(fast, batch));
                    if (doB) r.put(bg(batch));
                    if (doA) r.put(anim(batch != null));
                    if (doS) r.put(scan(batch != null));
                    try { Thread.sleep(fast ? 100 : 400); } catch (InterruptedException e) { }
                    am.getMemoryInfo(mi);
                    StringBuilder det = new StringBuilder();
                    if (batch != null) det.append("adb ").append(sec(adbMs));
                    for (int i = 0; i < r.length(); i++) {
                        JSONObject x = r.getJSONObject(i);
                        String k = x.optString("k");
                        String nm = k.equals("opJunk") ? "sampah" : k.equals("opBg") ? "latar" : k.equals("opAnim") ? "animasi" : k.equals("opScan") ? "scan" : k;
                        if (det.length() > 0) det.append(" · ");
                        det.append(nm).append(' ').append(sec(x.optLong("ms")));
                    }
                    long total = t0() - tAll;
                    android.util.Log.i("OPTIMEZ", "total " + sec(total) + "s · " + det);
                    JSONObject o = new JSONObject();
                    o.put("r", r); o.put("ramB", ramB); o.put("ramA", mi.availMem);
                    o.put("ms", total); o.put("det", det.toString()); o.put("busy", busy);
                    js("onOptimez(" + o + ")");
                } catch (Exception e) { js("onOptimez({\"r\":[],\"err\":1})"); }
                finally { Shell.HOLD.decrementAndGet(); }
            }).start();
        }

        @JavascriptInterface public void normal(String cfg) {
            new Thread(() -> {
                try {
                    JSONObject c = new JSONObject(cfg);
                    JSONArray r = new JSONArray();
                    if (on(c, "opAnim")) r.put(st("opAnim", restoreAnim(), "Skala animasi dikembalikan"));
                    if (on(c, "opScan")) r.put(st("opScan", restoreScan(), "Pemindaian latar dikembalikan"));
                    JSONObject o = new JSONObject();
                    o.put("r", r);
                    js("onNormal(" + o + ")");
                } catch (Exception e) { js("onNormal({\"r\":[]})"); }
            }).start();
        }

        // ===== Grafik MC (ANGLE per game, tanpa menyentuh data game) =====
        // lvl 0..4 = forceTextureLodOffset1..4 (0 = tanpa offset); sharp = forceNearestFiltering (piksel tajam)
        private final Object mcLock = new Object();
        private final java.util.concurrent.atomic.AtomicInteger mcPending = new java.util.concurrent.atomic.AtomicInteger();

        @JavascriptInterface public boolean mcReady() { return shzState() == 2; }

        private java.util.List<String> mcSplit(String raw) {
            String s = raw == null ? "" : raw.trim();
            java.util.List<String> l = new java.util.ArrayList<>();
            if (s.isEmpty() || s.equals("null")) return l;
            for (String x : s.split(",")) if (!x.trim().isEmpty()) l.add(x.trim());
            return l;
        }

        private java.util.List<String> mcList(String key) {
            Sh r = run("settings get global " + key);
            return mcSplit(r.out);
        }

        private String mcWriteCmd(java.util.List<String> p, java.util.List<String> v) {
            if (p.isEmpty()) return "settings delete global angle_gl_driver_selection_pkgs; settings delete global angle_gl_driver_selection_values";
            return "settings put global angle_gl_driver_selection_pkgs " + android.text.TextUtils.join(",", p)
                + "; settings put global angle_gl_driver_selection_values " + android.text.TextUtils.join(",", v);
        }

        private void mcWrite(java.util.List<String> p, java.util.List<String> v) {
            if (p.isEmpty()) {
                run("settings delete global angle_gl_driver_selection_pkgs");
                run("settings delete global angle_gl_driver_selection_values");
            } else {
                run("settings put global angle_gl_driver_selection_pkgs " + android.text.TextUtils.join(",", p));
                run("settings put global angle_gl_driver_selection_values " + android.text.TextUtils.join(",", v));
            }
        }

        private String mcFeat(int lvl, boolean sharp) {
            StringBuilder f = new StringBuilder();
            if (sharp) f.append("forceNearestFiltering:disableAnisotropicFiltering");
            if (lvl >= 1 && lvl <= 4) { if (f.length() > 0) f.append(':'); f.append("forceTextureLodOffset").append(lvl); }
            return f.toString();
        }

        private void mcSetProp(String feat) {
            String want = feat.isEmpty() ? "''" : feat;
            run("setprop debug.angle.feature_overrides_enabled " + want);
            // pastikan benar-benar terpasang (jangan sampai tertinggal nilai set sebelumnya)
            Sh g = run("getprop debug.angle.feature_overrides_enabled");
            String got = g.out == null ? "" : g.out.trim();
            if (!got.equals(feat)) run("setprop debug.angle.feature_overrides_enabled " + want);
        }

        // perintah shell dengan batas waktu: ADB yang menggantung tidak boleh menahan game terlalu lama
        private Sh runBound(String line, long deadline) {
            long left = deadline - System.currentTimeMillis();
            if (left < 800) return null;
            Shell.R x = Shell.runT(line, Math.min(4000L, left));
            Sh r = new Sh();
            r.rc = x.rc; r.out = x.out;
            return r;
        }

        // pembacaan lokal tanpa ADB: Settings.Global boleh dibaca aplikasi biasa, getprop berjalan di proses sendiri
        private String localProp(String key) {
            try {
                Process pr = new ProcessBuilder("getprop", key).redirectErrorStream(true).start();
                StringBuilder sb = new StringBuilder();
                try (InputStream in = pr.getInputStream()) {
                    byte[] bf = new byte[256]; int k;
                    while ((k = in.read(bf)) > 0) sb.append(new String(bf, 0, k));
                }
                pr.destroy();
                return sb.toString().trim();
            } catch (Throwable t) { return null; }
        }

        private volatile String mcDbg = "";
        @JavascriptInterface public String mcInfo() { return mcDbg; }

        /** Dipanggil dari thread latar. Daftar ANGLE milik pengguna dipertahankan; hanya paket game ini yang diubah.
         *  Jalur cepat: status dibaca lokal (tanpa ADB); bila sudah sama, tidak ada perintah ADB sama sekali.
         *  Bila perlu diubah: SATU panggilan ADB (tulis, verifikasi, tutup game hanya bila sedang berjalan). */
        private void mcApply(String pkg, int lvl, boolean sharp) {
            synchronized (mcLock) {
                final long t0 = System.currentTimeMillis();
                final long deadline = t0 + 6000;
                String feat = mcFeat(lvl, sharp);
                java.util.List<String> p, v;
                try {
                    android.content.ContentResolver cr = getContentResolver();
                    p = mcSplit(Settings.Global.getString(cr, "angle_gl_driver_selection_pkgs"));
                    v = mcSplit(Settings.Global.getString(cr, "angle_gl_driver_selection_values"));
                } catch (Throwable e) {
                    // tidak terbaca lokal: pakai ADB seperti sebelumnya
                    Sh r = runBound("settings get global angle_gl_driver_selection_pkgs; echo @@; settings get global angle_gl_driver_selection_values", deadline);
                    if (r == null || r.out == null) return;
                    String[] part = r.out.split("@@", -1);
                    if (part.length < 2) return;
                    p = mcSplit(part[0]); v = mcSplit(part[1]);
                }
                String curProp = localProp("debug.angle.feature_overrides_enabled");
                while (v.size() < p.size()) v.add("default");
                int i = p.indexOf(pkg);
                boolean listCh = false;
                if (!feat.isEmpty()) {
                    if (i < 0) { p.add(pkg); v.add("angle"); listCh = true; }
                    else if (!"angle".equals(v.get(i))) { v.set(i, "angle"); listCh = true; }
                } else if (i >= 0) { p.remove(i); v.remove(i); listCh = true; }
                String newProp = !feat.isEmpty() ? feat : (p.isEmpty() ? "" : null);
                boolean propCh = newProp != null && (curProp == null || !newProp.equals(curProp));
                if (!listCh && !propCh) { mcDbg = "cepat (sudah terpasang) " + (System.currentTimeMillis() - t0) + " ms"; return; }
                String setP = propCh ? "setprop debug.angle.feature_overrides_enabled " + (newProp.isEmpty() ? "''" : newProp) : "";
                StringBuilder sb = new StringBuilder();
                if (listCh) sb.append(mcWriteCmd(p, v));
                if (propCh) { if (sb.length() > 0) sb.append("; "); sb.append(setP); }
                // satu panggilan: tulis, baca ulang nilai, tutup game hanya bila prosesnya ada (ANGLE baru terbaca saat proses dimulai)
                sb.append("; echo @@; getprop debug.angle.feature_overrides_enabled; if pidof ").append(pkg)
                  .append(" >/dev/null 2>&1; then am force-stop ").append(pkg).append("; fi");
                final String cmd = sb.toString();
                Sh w = runBound(cmd, deadline);
                if (w == null || w.out == null || !w.out.contains("@@")) w = runBound(cmd, deadline);   // jalur sibuk: coba sekali lagi
                if (propCh && w != null && w.out != null && w.out.contains("@@")) {
                    String[] q = w.out.split("@@", -1);
                    String got = q.length > 1 ? q[1].trim() : newProp;
                    if (!got.equals(newProp)) runBound(setP, deadline);   // belum terpasang: ulangi sekali (game belum dibuka)
                }
                mcDbg = "pasang " + (System.currentTimeMillis() - t0) + " ms" + (w == null || w.out == null || !w.out.contains("@@") ? " (ADB tidak menjawab)" : "");
            }
        }

        /** Pasang grafik MC lalu buka game. Pemasangan berjalan di latar supaya halaman tidak membeku selama menunggu ADB. */
        @JavascriptInterface public boolean launchMc(final String pkg, final int lvl, final boolean sharp) {
            if (pkg == null || !PKG_OK.matcher(pkg).matches()) return false;
            if (getPackageManager().getLaunchIntentForPackage(pkg) == null) return false;
            if (shzState() != 2) return launch(pkg);
            mcPending.incrementAndGet();      // dinaikkan di thread pemanggil: perintah ADB lain (Game Mode) menunggu giliran
            Shell.HOLD.incrementAndGet();     // pembacaan CPU/FPS berhenti sebentar agar tidak antre di jalur ADB
            new Thread(() -> {
                try { mcApply(pkg, lvl, sharp); } catch (Throwable t) { }
                finally { Shell.HOLD.decrementAndGet(); mcPending.decrementAndGet(); }
                launch(pkg);
            }).start();
            return true;
        }

        /** Pasang Grafik MC lebih awal (saat Lobi terbuka / pengaturan diubah), supaya MAIN tidak menunggu ADB. Game tidak dibuka. */
        @JavascriptInterface public void mcPre(final String pkg, final int lvl, final boolean sharp) {
            if (pkg == null || !PKG_OK.matcher(pkg).matches() || shzState() != 2) return;
            mcPending.incrementAndGet();
            Shell.HOLD.incrementAndGet();
            new Thread(() -> {
                try { mcApply(pkg, lvl, sharp); } catch (Throwable t) { }
                finally { Shell.HOLD.decrementAndGet(); mcPending.decrementAndGet(); }
            }).start();
        }

        /** Kembalikan driver normal untuk daftar paket (dipisah koma). Dipanggil setelah keluar game / Kembalikan Normal. */
        @JavascriptInterface public void mcReset(String pkgsCsv) {
            if (pkgsCsv == null || pkgsCsv.isEmpty()) return;
            final String csv = pkgsCsv;
            new Thread(() -> {
                if (shzState() != 2) return;
                synchronized (mcLock) {
                    try {
                        java.util.List<String> p = mcList("angle_gl_driver_selection_pkgs");
                        java.util.List<String> v = mcList("angle_gl_driver_selection_values");
                        while (v.size() < p.size()) v.add("default");
                        boolean ch = false;
                        for (String k : csv.split(",")) {
                            k = k.trim();
                            if (!PKG_OK.matcher(k).matches()) continue;
                            int i = p.indexOf(k);
                            if (i >= 0) { p.remove(i); v.remove(i); ch = true; }
                        }
                        if (ch) mcWrite(p, v);
                        if (p.isEmpty()) mcSetProp("");
                    } catch (Throwable t) { }
                }
            }).start();
        }

        // Game Mode (Android 12+), upaya terbaik lewat ADB nirkabel
        @JavascriptInterface public void gameMode(String pkg, boolean on) {
            if (shzState() != 2 || pkg == null || !PKG_OK.matcher(pkg).matches()) return;
            new Thread(() -> {
                for (int w = 0; w < 100 && mcPending.get() > 0; w++) { try { Thread.sleep(100); } catch (InterruptedException e) { } }   // Grafik MC lebih dulu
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

        // Beban CPU dari /proc/stat (butuh ADB nirkabel di Android 8+). -1 = tidak tersedia, -2 = sampel pertama
        @JavascriptInterface public void cpu() {
            new Thread(() -> {
                int pct = -1;
                try {
                    String line = null;
                    try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) { line = r.readLine(); } catch (Exception e) { }
                    if ((line == null || !line.startsWith("cpu")) && shzState() == 2) line = Shell.runQ("head -n 1 /proc/stat", 3000).out.trim();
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

        // ===== Cadangan lewat file (pemilih file sistem, tanpa izin penyimpanan) =====
        @JavascriptInterface public void backupSave(String json) {
            bkPending = json;
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/json");
                    i.putExtra(Intent.EXTRA_TITLE, "DragonRiff-cadangan.json");
                    startActivityForResult(i, REQ_BK_SAVE);
                } catch (Throwable e) { bkPending = null; js("onBackup({\"err\":1})"); }
            });
        }

        @JavascriptInterface public void backupLoad() {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, REQ_BK_LOAD);
                } catch (Throwable e) { js("onBackup({\"err\":1})"); }
            });
        }

        @JavascriptInterface public boolean hasDnd() {
            return ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();
        }
        @JavascriptInterface public void askDnd() {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        // Dipanggil JS sebelum game dibuka: catat DND & refresh rate asli agar bisa dipulihkan native saat keluar game
        @JavascriptInterface public void gsSnap(boolean xOn) {
            try {
                SharedPreferences sp = getSharedPreferences("gs", MODE_PRIVATE);
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                Integer rd = null; Float rmn = null, rpk = null;
                if (sp.getBoolean("a_snap", false)) {
                    if (GameSpaceService.running) return; // sesi masih berjalan: pertahankan catatan awal
                    // sisa sesi lama yang tak sempat dipulihkan (aplikasi dimatikan paksa): pulihkan dulu,
                    // supaya catatan baru memakai kondisi asli dan bukan kondisi yang sudah diubah profil game
                    try {
                        if (nm.isNotificationPolicyAccessGranted() && sp.contains("a_dnd")) {
                            rd = Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, sp.getInt("a_dnd", NotificationManager.INTERRUPTION_FILTER_ALL));
                            nm.setInterruptionFilter(rd);
                        }
                    } catch (Throwable e) { rd = null; }
                    try {
                        if (Settings.System.canWrite(MainActivity.this) && sp.contains("a_hzpk")) {
                            rmn = sp.getFloat("a_hzmn", 0f); rpk = sp.getFloat("a_hzpk", 0f);
                            ContentResolver c0 = getContentResolver();
                            Settings.System.putFloat(c0, "min_refresh_rate", rmn);
                            Settings.System.putFloat(c0, "peak_refresh_rate", rpk);
                        }
                    } catch (Throwable e) { rmn = null; rpk = null; }
                }
                SharedPreferences.Editor ed = sp.edit().putBoolean("a_snap", true);
                if (nm.isNotificationPolicyAccessGranted())
                    ed.putInt("a_dnd", xOn ? NotificationManager.INTERRUPTION_FILTER_ALL
                        : (rd != null ? rd : Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, nm.getCurrentInterruptionFilter())));
                if (Settings.System.canWrite(MainActivity.this)) {
                    ContentResolver cr = getContentResolver();
                    if (xOn) { ed.putFloat("a_hzmn", 0f).putFloat("a_hzpk", maxHz()); }
                    else {
                        ed.putFloat("a_hzmn", rmn != null ? rmn : Settings.System.getFloat(cr, "min_refresh_rate", 0f));
                        ed.putFloat("a_hzpk", rpk != null ? rpk : Settings.System.getFloat(cr, "peak_refresh_rate", 0f));
                    }
                }
                ed.apply();
            } catch (Throwable t) { }
        }
        @JavascriptInterface public void gsSnapClear() {
            try {
                getSharedPreferences("gs", MODE_PRIVATE).edit().remove("a_snap").remove("a_dnd").remove("a_hzmn").remove("a_hzpk").apply();
            } catch (Throwable t) { }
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
                    try {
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
                    } catch (Throwable e) { }   // game dihapus/rusak: lewati, shortcut lain tetap dibuat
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
                // Tulis langsung (cepat). Verifikasi + cadangan lewat shell dikerjakan di latar, karena JS menunggu
                // hasil panggilan ini dan layar Lobi membeku bila shell sedang sibuk.
                final Context app = getApplicationContext();
                try {
                    ContentResolver cr0 = app.getContentResolver();
                    Settings.System.putFloat(cr0, "min_refresh_rate", min);
                    Settings.System.putFloat(cr0, "peak_refresh_rate", peak);
                } catch (Throwable e) { }
                if (hzOk(app, min, peak)) return true;
                final float fmn = min, fpk = peak;
                new Thread(() -> applyHz(app, fmn, fpk)).start();
                return true;
            } catch (Exception e) { return false; }
        }

        // ===== Game Space (overlay) =====
        @JavascriptInterface public boolean gsCan() { return Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface public void gsAsk() {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public boolean gsOn() { return GameSpaceService.running; }
        @JavascriptInterface public boolean usageCan() { return GameSpaceService.usageOk(MainActivity.this); }
        @JavascriptInterface public void usageAsk() {
            try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable t) { }
        }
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
     * Game Space: tombol pemicu mengambang di tepi layar. Ketuk untuk membuka panel DragonRiff
     * (refresh rate, monitor, DNS, crosshair, boost, kunci rotasi, DND, kunci kecerahan, respons sentuh,
     * tangkapan layar, tampilan ketukan, MODE X). Tahan lama tombol pemicu untuk menutup Game Space.
     * Tanpa iklan, tanpa jaringan selain ping ke 8.8.8.8:53 untuk monitor.
     */
    public static class GameSpaceService extends Service {
        static final String ACT_STOP = "com.optimezriff.app.GS_STOP";
        static final String CH = "gamespace_min";
        static volatile boolean running = false;

        // id tile
        static final int HZ = 0, MON = 1, DNS = 2, XH = 3, BOOST = 4, ROT = 5, DND = 6, BR = 7, TOUCH = 8, SHOT = 9, TAPS = 10, EXIT = 11, NT = 12;
        static final String[] LABELS = {"Refresh Rate", "Monitor", "Tuner DNS", "Crosshair", "Boost Cepat", "Kunci Rotasi",
            "Jangan Ganggu", "Kunci Kecerahan", "Respons Sentuh", "Tangkapan Layar", "Tampilan Ketukan", "Hilangkan Game Space"};
        static final String[] DNS_H = {"dns.google", "one.one.one.one", "dns.adguard.com"};
        static final String[] DNS_N = {"Google", "Cloudflare", "AdGuard"};
        static final String[] XH_N = {"Mati", "Plus", "Celah", "Taktis", "Titik", "Target"};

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
        Console console;
        Slider sBr, sVol;
        static final int S_BR = 0, S_VOL = 1;
        long startedAt = 0;
        String ctxLine() {
            return gameName.isEmpty() ? "GAME SPACE" : gameName;
        }
        void cutout(WindowManager.LayoutParams lp) {
            if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        MonBar mon;
        MonHandle monH;
        MonPanel monPanel;
        WindowManager.LayoutParams mlp, hlp, plp;
        boolean monOn = false;
        static final int M_CPU = 1, M_GPU = 2, M_RAM = 4, M_BAT = 8, M_TEMP = 16, M_FPS = 32, M_CLK = 64, M_PING = 128;
        int monMask = 125, monRam = 0, monX = 0, monY = 0;
        volatile int sGpu = -1, sFps = -1;
        volatile boolean fpsBusy = false;
        String fpsLayer = null, gpuPath = null;
        int gpuFail = 0;
        volatile boolean gpuNA = false; // semua jalur GPU ditolak (mis. SELinux MediaTek): tampil "N/A"
        volatile boolean gpuFreq = false; // true: sGpu berisi frekuensi (MHz), bukan persen beban

        CrossView cross;
        WindowManager.LayoutParams clp;
        int crossStyle = 0;
        static final int[] XH_COL = {0xFFE6E6E6, 0xFFD62828, 0xFFE07A12, 0xFFD9AE1E, 0xFF2BB65A, 0xFF28AFCF};
        static final String[] XH_COLN = {"Putih", "Merah", "Oranye", "Kuning", "Hijau", "Cyan"};
        int crossCol = 1;
        // pengaturan editor crosshair
        int xhShape = 1, xhX = 0, xhY = 0, xhSize = 100, xhAlpha = 100, xhThick = 100;
        XhPanel xhPanel;
        WindowManager.LayoutParams xlp;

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
            startedAt = System.currentTimeMillis();
            crossCol = Math.max(0, Math.min(XH_COL.length - 1, prefs.getInt("xhc2", 1)));
            xhShape = Math.max(1, Math.min(5, prefs.getInt("xhs", 1)));
            xhX = prefs.getInt("xhx", 0); xhY = prefs.getInt("xhy", 0);
            xhSize = Math.max(50, Math.min(200, prefs.getInt("xhz", 100)));
            xhAlpha = Math.max(10, Math.min(100, prefs.getInt("xha", 100)));
            xhThick = Math.max(50, Math.min(300, prefs.getInt("xht", 100)));
            monMask = prefs.getInt("mm", 125); monRam = prefs.getInt("mr", 0) == 1 ? 1 : 0;
            monX = prefs.getInt("mx", 0); monY = prefs.getInt("my", -1);
            if (monY < 0) monY = dp(6);
            // sisa sesi lama (aplikasi dimatikan paksa saat di game): kembalikan dulu sebelum sesi baru
            boolean stale = prefs.getBoolean("x", false);
            for (String k : prefs.getAll().keySet()) if (k.startsWith("o_")) stale = true;
            if (stale) {
                if (prefs.getBoolean("x", false)) { try { releaseX(false); } catch (Throwable e) { } }
                final ContentResolver scr = getContentResolver();
                final NotificationManager snm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                final java.util.Map<String, String> orig0 = takeOrig(false);
                restoreQuick(snm, orig0, false);
                new Thread(() -> restoreSession(scr, snm, false, orig0)).start();
            }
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
                startWatch();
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
                removeEditor();
                if (panelOn) { hidePanel(); showPanel(); }
            }, 350);
        }

        @Override public void onDestroy() {
            running = false;
            h.removeCallbacksAndMessages(null);
            try { fgEx.shutdownNow(); fpsEx.shutdownNow(); } catch (Throwable e) { }
            hidePanel();
            removeMon();
            removeEditor();
            removeCross();
            removeRing();
            restoreBrightnessMode();
            watching = false;
            if (trig != null) {
                try { wm.removeView(trig); } catch (Throwable e) { }
                trig = null;
            }
            // keluar dari game: MODE X ikut dimatikan agar DND dan refresh rate kembali normal
            if (prefs.getBoolean("x", false)) { try { releaseX(false); } catch (Throwable e) { } }
            final ContentResolver rcr = getContentResolver();
            final NotificationManager rnm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            final java.util.Map<String, String> orig1 = takeOrig(true);
            restoreQuick(rnm, orig1, true); // langsung, sebelum proses dimatikan sistem
            new Thread(() -> restoreSession(rcr, rnm, true, orig1)).start();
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
                try { nm.deleteNotificationChannel("gamespace"); } catch (Throwable e) { }
                NotificationChannel c = new NotificationChannel(CH, "Game Space", NotificationManager.IMPORTANCE_MIN);
                c.setShowBadge(false);
                nm.createNotificationChannel(c);
            }
            PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, GameSpaceService.class).setAction(ACT_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
            b.setSmallIcon(R.drawable.dr_notif)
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
            cutout(tlp);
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
                p.setShader(new LinearGradient(0, 0, 0, hh, 0xF0202029, 0xF00A0A0E, Shader.TileMode.CLAMP));
                c.drawPath(path, p);
                p.setShader(null);
                // cahaya tepi lembut lalu garis aksen
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dn * 4f);
                p.setColor((accent & 0x00FFFFFF) | 0x30000000);
                c.drawPath(path, p);
                p.setStrokeWidth(dn * 1.6f);
                p.setColor(accent);
                c.drawPath(path, p);
                // batang aksen di sisi yang menempel ke tepi layar
                p.setStyle(Paint.Style.FILL);
                p.setColor(accent);
                if (side == 0) c.drawRect(0, k * 0.5f, dn * 2.5f, hh - k * 0.5f, p);
                else c.drawRect(w - dn * 2.5f, k * 0.5f, w, hh - k * 0.5f, p);
                try {
                    if (markBm == null) markBm = BitmapFactory.decodeResource(getResources(), R.drawable.dr_mark);
                    if (markBm != null) {
                        float pad = dn * 3f, aw = w - pad * 2 - k * 0.3f, ah = hh - pad * 2;
                        float sc2 = Math.min(aw / markBm.getWidth(), ah / markBm.getHeight());
                        float dw = markBm.getWidth() * sc2, dh = markBm.getHeight() * sc2;
                        float cx0 = w / 2f + (side == 0 ? -k * 0.15f : k * 0.15f), cy0 = hh / 2f;
                        p.setShader(null); p.setFilterBitmap(true); p.setColor(0xFFFFFFFF);
                        c.drawBitmap(markBm, null, new RectF(cx0 - dw / 2, cy0 - dh / 2, cx0 + dw / 2, cy0 + dh / 2), p);
                        return;
                    }
                } catch (Throwable ignored) { }
                float bw = dn * 3.2f, gap = dn * 2.2f, total = 4 * bw + 3 * gap;
                float x0 = (w - total) / 2f + (side == 0 ? -dn : dn), cy = hh / 2f;
                float[] ht = {10, 18, 26, 16};
                for (int i = 0; i < 4; i++) {
                    p.setColor(i % 2 == 0 ? accent : 0xFFFFFFFF);
                    float bh = dn * ht[i], x = x0 + i * (bw + gap);
                    c.drawRect(x, cy - bh / 2, x + bw, cy + bh / 2, p);
                }
            }
            Bitmap markBm;
        }

        // ===== panel DragonRiff =====
        boolean closing = false;

        void togglePanel() { if (closing) return; if (panelOn) closePanel(); else showPanel(); }

        // tutup panel dengan animasi (hanya untuk penutupan oleh pengguna)
        void closePanel() {
            if (!panelOn) return;
            if (console == null || closing) { hidePanel(); return; }
            closing = true;
            if (sBr != null) sBr.animate().alpha(0f).setDuration(120).start();
            if (sVol != null) sVol.animate().alpha(0f).setDuration(120).start();
            console.play(false, () -> { closing = false; hidePanel(); });
        }

        void showPanel() {
            if (panelOn) return;
            try {
                panelRoot = buildPanel();
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, ot(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
                cutout(lp);
                wm.addView(panelRoot, lp);
                panelOn = true;
                if (trig != null) trig.setAlpha(1f);
                refreshTiles();
                startTick();
                h.removeCallbacks(clockR);
                h.postDelayed(clockR, 1000);
            } catch (Throwable e) {
                panelRoot = null;
                toast("Gagal membuka panel");
            }
        }

        void hidePanel() {
            if (!panelOn) return;
            panelOn = false;
            closing = false;
            if (console != null && console.va != null) console.va.cancel();
            h.removeCallbacks(clockR);
            try { wm.removeView(panelRoot); } catch (Throwable e) { }
            panelRoot = null;
            console = null;
            sBr = null; sVol = null;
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
            if (land) return buildPanelLandscape(s);
            console = null;
            int cols = 4;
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
            tcol.addView(tv("DragonRiff", 16, accent, true));
            tcol.addView(tv(gameName.isEmpty() ? "Game Space" : gameName, 10, 0xFF9EA7BF, false));
            head.addView(tcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            xChip = tv("MODE X", 12, 0xFFFFFFFF, true);
            xChip.setPadding(dp(14), dp(7), dp(14), dp(7));
            xChip.setOnClickListener(v -> toggleX());
            head.addView(xChip);
            TextView close = tv("✕", 17, 0xFFFFFFFF, false);
            close.setPadding(dp(14), dp(6), dp(4), dp(6));
            close.setOnClickListener(v -> hidePanel());
            head.addView(close);
            card.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // slider kecerahan + suara
            LinearLayout sl = new LinearLayout(this);
            sl.setOrientation(LinearLayout.HORIZONTAL);
            sBr = new Slider(this, S_BR); sVol = new Slider(this, S_VOL);
            sBr.v = getBrightness01(); sVol.v = getVolume01();
            sl.addView(sBr, new LinearLayout.LayoutParams(0, dp(44) + dp(26), 1f));
            sl.addView(sVol, new LinearLayout.LayoutParams(0, dp(44) + dp(26), 1f));
            card.addView(sl, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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


        // ===== panel DragonRiff lanskap =====
        final String[] LABELS_L = {"Refresh Rate", "Information\nMonitor", "Tuner DNS", "Crosshair", "Boost Cepat", "Kunci Rotasi",
            "Jangan\nGanggu", "Kunci\nKecerahan", "Akselerasi\nSentuhan", "Tangkapan\nLayar", "Tampilan\nKetukan", "Hilangkan\nGame Space"};

        FrameLayout buildPanelLandscape(int[] s) {
            tvCpu = null; tvRam = null; tvPing = null; tvTemp = null; tvBat = null; xChip = null;
            FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(0x00000000);
            root.setOnClickListener(v -> closePanel());
            for (int i = 0; i < NT; i++) T[i] = new Tile(this, i);
            console = new Console(this);
            int pw = Math.min(s[0] - dp(8), Math.round(s[0] * 0.875f));
            int ph = Math.round(pw * 300f / 1400f);
            root.addView(console, new FrameLayout.LayoutParams(pw, ph, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            console.slide = ph * 0.45f;
            console.anim = 0f;
            console.setAlpha(0f);
            console.setTranslationY(console.slide);
            console.play(true, null);

            // slider kecerahan (kiri) dan suara (kanan), sejajar tepi atas konsol seperti di Game Corner
            sBr = new Slider(this, S_BR); sVol = new Slider(this, S_VOL);
            sBr.v = getBrightness01(); sVol.v = getVolume01();
            int hdp = dp(17);
            int trackW = Math.round(s[0] * 0.14f);
            int sw = trackW + 2 * hdp, sh = dp(44) + dp(26);
            int ty = Math.max(0, s[1] - ph - (sh - dp(22)));
            FrameLayout.LayoutParams lb = new FrameLayout.LayoutParams(sw, sh, Gravity.TOP | Gravity.START);
            lb.leftMargin = Math.round(s[0] * 0.18f) - hdp; lb.topMargin = ty;
            FrameLayout.LayoutParams lv = new FrameLayout.LayoutParams(sw, sh, Gravity.TOP | Gravity.START);
            lv.leftMargin = Math.round(s[0] * 0.68f) - hdp; lv.topMargin = ty;
            root.addView(sBr, lb);
            root.addView(sVol, lv);
            sBr.setAlpha(0f); sVol.setAlpha(0f);
            sBr.animate().alpha(1f).setStartDelay(120).setDuration(260).start();
            sVol.animate().alpha(1f).setStartDelay(120).setDuration(260).start();
            paint();
            return root;
        }



        // ===== tutup otomatis saat keluar dari game =====
        long watchStart = 0, graceUntil = 0, usageFrom = 0;
        boolean watching = false, seenGame = false;
        int miss = 0, watchN = 0;
        long lastHeatChk = 0, fgSince = 0;
        volatile boolean slowFg = false;
        String usageFg = null;
        volatile boolean fgBusy = false;
        // satu thread bersama (bukan thread baru tiap 0,6 detik) agar hemat CPU dan baterai saat bermain
        final java.util.concurrent.ExecutorService fgEx = java.util.concurrent.Executors.newSingleThreadExecutor();
        final java.util.concurrent.ExecutorService fpsEx = java.util.concurrent.Executors.newSingleThreadExecutor();

        static boolean usageOk(Context c) {
            try {
                AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
                return ao.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
            } catch (Throwable e) { return false; }
        }

        void startWatch() {
            h.removeCallbacks(watchR);
            watching = false;
            if (pkg == null || pkg.isEmpty()) return; // Uji Overlay tanpa game: tidak diawasi
            watching = true; seenGame = false; miss = 0; usageFg = null; usageFrom = 0;
            watchStart = System.currentTimeMillis();
            h.postDelayed(watchR, 2500);
        }

        final Runnable watchR = new Runnable() {
            @Override public void run() {
                if (!watching || trig == null) return;
                long now = System.currentTimeMillis();
                boolean on = true;
                try { on = ((android.os.PowerManager) getSystemService(Context.POWER_SERVICE)).isInteractive(); } catch (Throwable e) { }
                if (!on) { h.postDelayed(this, 3000); return; } // layar mati: tidak perlu memeriksa
                checkFg();
                // game stabil di depan: periksa lebih jarang; begitu ada aplikasi lain, kembali cepat
                boolean steady = seenGame && miss == 0 && missSince == 0 && now - fgSince > 8000;
                h.postDelayed(this, slowFg ? (steady ? 2000 : 1200) : (steady ? 900 : 600));
            }
        };

        void checkFg() {
            if (fgBusy) return;
            fgBusy = true;
            try {
                fgEx.execute(() -> {
                    String fg = null;
                    try { fg = foregroundPkg(); } catch (Throwable e) { }
                    final String f = fg;
                    fgBusy = false;
                    h.post(() -> onFg(f));
                });
            } catch (Throwable e) { fgBusy = false; }
        }

        String foregroundPkg() {
            if (usageOk(this)) {
                android.app.usage.UsageStatsManager u = (android.app.usage.UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
                if (u != null) {
                    long now = System.currentTimeMillis();
                    android.app.usage.UsageEvents ev = u.queryEvents(usageFrom == 0 ? now - 6 * 3600000L : usageFrom, now);
                    usageFrom = now - 1000;
                    android.app.usage.UsageEvents.Event e = new android.app.usage.UsageEvents.Event();
                    while (ev != null && ev.hasNextEvent()) {
                        ev.getNextEvent(e);
                        int t = e.getEventType();
                        if (t == 1) usageFg = e.getPackageName();            // MOVE_TO_FOREGROUND / ACTIVITY_RESUMED
                        else if (t == 2 && e.getPackageName() != null && e.getPackageName().equals(usageFg)) usageFg = null; // ke latar
                    }
                    if (usageFg != null) { slowFg = false; return usageFg; }
                }
            }
            if (Shell.ready()) {
                slowFg = true;
                Shell.R r = Shell.runQ("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity:' | head -n 3", 5000);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\bu\\d+\\s+([A-Za-z0-9_.]+)/").matcher(r.out);
                if (m.find()) return m.group(1);
                r = Shell.runQ("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 2", 5000);
                m = java.util.regex.Pattern.compile("\\bu\\d+\\s+([A-Za-z0-9_.]+)/").matcher(r.out);
                if (m.find()) return m.group(1);
            }
            return null; // tidak bisa mendeteksi (tanpa ADB nirkabel dan tanpa Akses Penggunaan)
        }

        static final java.util.regex.Pattern SYS_OK = java.util.regex.Pattern.compile(
            "(?i)^(android|com\\.android\\.(systemui|settings|permissioncontroller|packageinstaller)|com\\.google\\.android\\.(packageinstaller|permissioncontroller)"
            + "|.*(screenshot|screencap|screenrecord|inputmethod|keyboard|gboard|smartcapture).*)$");
        long missSince = 0;

        void onFg(String f) {
            if (!watching || trig == null || f == null) return;
            long now = System.currentTimeMillis();
            if (f.equals(pkg)) { if (!seenGame || miss > 0 || missSince != 0 || fgSince == 0) fgSince = now; seenGame = true; miss = 0; missSince = 0; return; }
            // layar sistem sementara (screenshot, keyboard, izin, bilah status) bukan tanda keluar game
            if (now < graceUntil || SYS_OK.matcher(f).matches()) return;
            if (!seenGame) { if (now - watchStart > 45000) closeGs(); return; } // game tak pernah terbuka
            if (missSince == 0) missSince = now;
            fgSince = 0;
            miss++;
            // keluar bila aplikasi lain di depan terus-menerus >= 1,3 dtk dan terbaca minimal 2 kali berturut-turut
            if (miss >= 2 && now - missSince >= 1300) closeGs();
        }

        void closeGs() {
            watching = false;
            h.removeCallbacks(watchR);
            // sembunyikan overlay seketika, jangan menunggu service dihancurkan
            try { hidePanel(); removeMon(); removeEditor(); removeCross(); } catch (Throwable e) { }
            if (trig != null) { try { wm.removeView(trig); } catch (Throwable e) { } trig = null; }
            toast("Keluar dari game, Game Space ditutup");
            stopSelf();
        }

        // ===== slider kecerahan & suara =====
        final Runnable clockR = new Runnable() {
            @Override public void run() {
                if (!panelOn) return;
                if (console != null) console.invalidate();
                syncSliders();
                if ((batN++ % 15) == 0) readBat();
                h.postDelayed(this, 1000);
            }
        };

        int batN = 0;
        void readBat() {
            try {
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (b == null) return;
                int sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                sBat = sc > 0 ? b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / sc : 0;
            } catch (Throwable e) { }
        }

        void syncSliders() {
            if (sBr != null && !sBr.drag) { sBr.v = getBrightness01(); sBr.invalidate(); }
            if (sVol != null && !sVol.drag) { sVol.v = getVolume01(); sVol.invalidate(); }
        }

        float getBrightness01() {
            try {
                int v = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
                return Math.max(0f, Math.min(1f, (v - 1) / 254f));
            } catch (Throwable e) { return 0.5f; }
        }

        void setBrightness01(float f) {
            if (!canWrite()) { askWrite(); return; }
            try {
                ContentResolver cr = getContentResolver();
                int mode = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                if (mode != 0) {
                    // kecerahan otomatis diabaikan sistem saat kita ubah manual, jadi matikan sementara
                    if (!prefs.contains("sbm")) prefs.edit().putInt("sbm", mode).apply();
                    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                }
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, 1 + Math.round(Math.max(0f, Math.min(1f, f)) * 254f));
            } catch (Throwable e) { toast("Gagal mengubah kecerahan"); }
        }

        // Game Space ditutup: kembalikan semua setelan yang diubah tile selama sesi (hanya yang benar-benar diubah)
        // set DND lalu pastikan benar-benar berlaku (sistem kadang menimpa/menunda perubahan)
        void setDndVerified(NotificationManager nm, int f) {
            f = Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, f);
            for (int i = 0; i < 4; i++) {
                try { nm.setInterruptionFilter(f); } catch (Throwable e) { }
                try { Thread.sleep(500); } catch (InterruptedException ie) { }
                try { if (nm.getCurrentInterruptionFilter() == f) return; } catch (Throwable e) { return; }
            }
        }

        // Ambil semua catatan setelan asli (o_*) dan hapus dari prefs SEKARANG (di thread pemanggil),
        // sehingga pemulihan yang berjalan di latar tidak menghapus catatan milik sesi baru.
        java.util.Map<String, String> takeOrig(boolean full) {
            java.util.Map<String, String> m = new java.util.HashMap<>();
            SharedPreferences.Editor ed = prefs.edit();
            for (java.util.Map.Entry<String, ?> en : prefs.getAll().entrySet()) {
                String k = en.getKey();
                if (k.startsWith("o_") || (full && (k.equals("a_snap") || k.equals("a_dnd") || k.equals("a_hzmn") || k.equals("a_hzpk")))) {
                    m.put(k, String.valueOf(en.getValue()));
                    ed.remove(k);
                }
            }
            ed.apply();
            return m;
        }

        // Target Jangan Ganggu saat keluar game: kondisi SEBELUM game dibuka (catatan Lobi) lebih diutamakan,
        // sebab catatan tile bisa saja terambil setelah profil game menyalakan DND
        int dndTarget(java.util.Map<String, String> o, boolean full) {
            try {
                if (full && "true".equals(o.get("a_snap")) && o.containsKey("a_dnd")) return Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, Integer.parseInt(o.get("a_dnd")));
                if (o.containsKey("o_dnd")) return Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, Integer.parseInt(o.get("o_dnd")));
            } catch (Throwable e) { }
            return -1;
        }

        // Pemulihan cepat yang dijalankan LANGSUNG (di thread utama) saat Game Space ditutup, sebelum proses
        // sempat dimatikan sistem: Jangan Ganggu dan refresh rate. Sisanya menyusul di thread latar.
        void restoreQuick(NotificationManager nm, java.util.Map<String, String> o, boolean full) {
            try {
                int dt = dndTarget(o, full);
                if (dt > 0 && nm != null && nm.isNotificationPolicyAccessGranted()) nm.setInterruptionFilter(dt);
            } catch (Throwable e) { }
            try {
                if (canWrite()) {
                    ContentResolver cr = getContentResolver();
                    if (full && "true".equals(o.get("a_snap")) && o.containsKey("a_hzpk")) {
                        Settings.System.putFloat(cr, "min_refresh_rate", Float.parseFloat(og(o, "a_hzmn", "0")));
                        Settings.System.putFloat(cr, "peak_refresh_rate", Float.parseFloat(og(o, "a_hzpk", "0")));
                    } else if (o.containsKey("o_hzmn")) {
                        Settings.System.putFloat(cr, "min_refresh_rate", Float.parseFloat(og(o, "o_hzmn", "0")));
                        Settings.System.putFloat(cr, "peak_refresh_rate", Float.parseFloat(og(o, "o_hzpk", "0")));
                    }
                }
            } catch (Throwable e) { }
        }

        static String og(java.util.Map<String, String> o, String k, String d) { String v = o.get(k); return v == null ? d : v; }

        void restoreSession(ContentResolver cr, NotificationManager nm, boolean full, final java.util.Map<String, String> o) {
            // Jangan Ganggu paling dulu (dan dipastikan benar-benar berlaku), sebelum langkah lambat seperti DNS lewat ADB nirkabel
            try {
                int dt = dndTarget(o, full);
                if (dt > 0 && nm != null && nm.isNotificationPolicyAccessGranted()) setDndVerified(nm, dt);
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_hzmn") && canWrite()) {
                    Settings.System.putFloat(cr, "min_refresh_rate", Float.parseFloat(og(o, "o_hzmn", "0")));
                    Settings.System.putFloat(cr, "peak_refresh_rate", Float.parseFloat(og(o, "o_hzpk", "0")));
                }
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_dnsm")) {
                    String m = og(o, "o_dnsm", ""), sp = og(o, "o_dnss", "");
                    if (m.isEmpty()) m = "opportunistic";
                    if (!m.matches("[a-z_]+")) m = "opportunistic";
                    boolean ok = false;
                    try {
                        if (!sp.isEmpty() && sp.matches("[A-Za-z0-9.\\-]+")) Settings.Global.putString(cr, "private_dns_specifier", sp);
                        ok = Settings.Global.putString(cr, "private_dns_mode", m);
                    } catch (Throwable e) { }
                    if (!ok && Shell.ready()) {
                        if (!sp.isEmpty() && sp.matches("[A-Za-z0-9.\\-]+")) Shell.run("settings put global private_dns_specifier " + sp);
                        Shell.run("settings put global private_dns_mode " + m);
                    }
                }
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_rot") && canWrite())
                    Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, Integer.parseInt(og(o, "o_rot", "1")));
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_lp")) {
                    int v = Integer.parseInt(og(o, "o_lp", "400"));
                    boolean ok = false;
                    try { ok = Settings.Secure.putInt(cr, "long_press_timeout", v); } catch (Throwable e) { }
                    if (!ok && Shell.ready()) Shell.run("settings put secure long_press_timeout " + v);
                }
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_tp")) {
                    int v = Integer.parseInt(og(o, "o_tp", "0"));
                    boolean ok = false;
                    try { if (canWrite()) { Settings.System.putInt(cr, "show_touches", v); ok = true; } } catch (Throwable e) { }
                    if (!ok && Shell.ready()) Shell.run("settings put system show_touches " + v);
                }
            } catch (Throwable e) { }
            try {
                if (o.containsKey("o_vol")) {
                    AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                    int mx = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(mx, Integer.parseInt(og(o, "o_vol", "0")))), 0);
                }
            } catch (Throwable e) { }
            // setelan sisi aplikasi (profil game / Mode X di Lobi): kembalikan ke kondisi sebelum game dibuka,
            // tanpa menunggu aplikasi dibuka lagi
            if (full && "true".equals(o.get("a_snap"))) {
                try {
                    if (o.containsKey("a_hzpk") && canWrite()) {
                        Settings.System.putFloat(cr, "min_refresh_rate", Float.parseFloat(og(o, "a_hzmn", "0")));
                        Settings.System.putFloat(cr, "peak_refresh_rate", Float.parseFloat(og(o, "a_hzpk", "0")));
                    }
                } catch (Throwable e) { }
                try { if (pkg != null && !pkg.isEmpty() && Shell.ready()) Shell.run("cmd game reset " + pkg); } catch (Throwable e) { }
            }
            // pastikan Jangan Ganggu akhir sesuai target (tidak ditimpa langkah lain)
            try {
                int dt2 = dndTarget(o, full);
                if (dt2 > 0 && nm != null && nm.isNotificationPolicyAccessGranted() && nm.getCurrentInterruptionFilter() != dt2) setDndVerified(nm, dt2);
            } catch (Throwable e) { }
        }

        // Game Space ditutup: kembalikan mode kecerahan (otomatis/manual) seperti sebelum sesi, termasuk bila Kunci Kecerahan aktif
        void restoreBrightnessMode() {
            try {
                Integer mode = null;
                if (prefs.getBoolean("bl", false) && prefs.contains("bm")) mode = prefs.getInt("bm", 1);
                else if (prefs.contains("sbm")) mode = prefs.getInt("sbm", 1);
                if (mode != null && canWrite())
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, mode);
            } catch (Throwable e) { }
            prefs.edit().remove("sbm").remove("bl").remove("bm").apply();
        }

        float getVolume01() {
            try {
                AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
                int mx = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                return mx > 0 ? a.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) mx : 0f;
            } catch (Throwable e) { return 0.5f; }
        }

        void setVolume01(float f) {
            try {
                AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
                int mx = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int v = Math.round(Math.max(0f, Math.min(1f, f)) * mx);
                int cur = a.getStreamVolume(AudioManager.STREAM_MUSIC);
                if (v != cur) {
                    if (!prefs.contains("o_vol")) prefs.edit().putString("o_vol", String.valueOf(cur)).apply();
                    a.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0);
                }
            } catch (Throwable e) { }
        }

        /** Slider belah ketupat merah (ikon matahari = kecerahan, not = suara). */
        class Slider extends View {
            final int kind;
            float v = 0.5f;
            boolean drag = false;
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path = new Path();
            long lastApply = 0;
            long showUntil = 0;

            Slider(Context c, int kind) { super(c); this.kind = kind; setClickable(true); }

            float hd() { return dp(15); }
            float x0() { return hd() + dp(2); }
            float x1() { return getWidth() - hd() - dp(2); }

            @Override protected void onDraw(Canvas c) {
                float cy = getHeight() - dp(22), a = x0(), b = x1(), hd = hd();
                float hx = a + v * (b - a);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(dn * 2f);
                p.setColor(0x55FFFFFF);
                c.drawLine(a, cy, b, cy, p);
                p.setStrokeWidth(dn * 2.6f);
                p.setColor(accent);
                c.drawLine(a, cy, hx, cy, p);
                if (drag) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor((accent & 0x00FFFFFF) | 0x44000000);
                    c.drawCircle(hx, cy, hd * 1.55f, p);
                }
                path.reset();
                path.moveTo(hx, cy - hd); path.lineTo(hx + hd, cy); path.lineTo(hx, cy + hd); path.lineTo(hx - hd, cy);
                path.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(accent);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dn * 1.3f);
                p.setStrokeJoin(Paint.Join.MITER);
                p.setColor(0xCCFFFFFF);
                c.drawPath(path, p);
                p.setColor(0xFFFFFFFF);
                p.setStrokeWidth(dn * 1.4f);
                if (kind == S_BR) {
                    c.drawCircle(hx, cy, hd * 0.22f, p);
                    for (int i = 0; i < 8; i++) {
                        double an = Math.toRadians(i * 45);
                        float cs = (float) Math.cos(an), sn = (float) Math.sin(an);
                        c.drawLine(hx + hd * 0.36f * cs, cy + hd * 0.36f * sn, hx + hd * 0.52f * cs, cy + hd * 0.52f * sn, p);
                    }
                } else {
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(hx - hd * 0.14f, cy + hd * 0.26f, hd * 0.2f, p);
                    p.setStyle(Paint.Style.STROKE);
                    c.drawLine(hx + hd * 0.05f, cy + hd * 0.26f, hx + hd * 0.05f, cy - hd * 0.42f, p);
                    c.drawLine(hx + hd * 0.05f, cy - hd * 0.42f, hx + hd * 0.3f, cy - hd * 0.2f, p);
                }
                if (drag || System.currentTimeMillis() < showUntil) {
                    String txt = Math.round(v * 100) + "%";
                    p.setStyle(Paint.Style.FILL);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
                    p.setTextSize(dn * 13f);
                    float tw = p.measureText(txt);
                    float bw = tw + dn * 14f, bh = dn * 22f;
                    float bx = Math.max(bw / 2f, Math.min(getWidth() - bw / 2f, hx));
                    float bt = Math.max(dn * 1f, cy - hd * 1.55f - bh - dn * 2f);
                    p.setColor(0xEE101018);
                    c.drawRoundRect(bx - bw / 2f, bt, bx + bw / 2f, bt + bh, dn * 6f, dn * 6f, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dn * 1.2f);
                    p.setColor(accent);
                    c.drawRoundRect(bx - bw / 2f, bt, bx + bw / 2f, bt + bh, dn * 6f, dn * 6f, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0xFFFFFFFF);
                    c.drawText(txt, bx, bt + bh / 2f + dn * 4.6f, p);
                }
            }

            void upd(float x) {
                float a = x0(), b = x1();
                v = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
                long now = System.currentTimeMillis();
                if (kind == S_BR) {
                    if (!canWrite()) { drag = false; askWrite(); return; }
                    if (now - lastApply >= 30) { lastApply = now; setBrightness01(v); }
                } else setVolume01(v);
                invalidate();
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    drag = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    upd(e.getX());
                } else if (a == MotionEvent.ACTION_MOVE) {
                    if (drag) upd(e.getX());
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    if (drag && a == MotionEvent.ACTION_UP) {
                        drag = false;
                        if (kind == S_BR) setBrightness01(v); else setVolume01(v);
                    }
                    drag = false;
                    showUntil = System.currentTimeMillis() + 1000;
                    invalidate();
                    postDelayed(this::invalidate, 1050);
                }
                return true;
            }
        }

        int al(int col, int a) { return (col & 0x00FFFFFF) | (a << 24); }

        int mix(int a, int b, float t) {
            int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
            int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
            int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
            return Color.rgb(r, g, bl);
        }

        /** Konsol lebar bergaya ROG. Semua digambar di kanvas pada ruang desain 1400 x 300. */
        class Console extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path = new Path();
            final RectF rf = new RectF();
            final float[] COLX = {223, 336, 449, 952, 1065, 1178};
            final int[][] CELLS = {{HZ, MON, DNS, XH, BOOST, EXIT}, {ROT, DND, BR, TOUCH, SHOT, TAPS}};
            final float[] ROWY = {97, 204};
            // bentuk sayap dan 6 pita CPU/RAM diukur dari foto referensi (kanvas 1400 x 300)
            final float[] WING = {140, 50, 540, 50, 600, 104, 500, 300, 63, 300, 2, 239};
            final float[][] BARS = {
                {140, 50, 203, 50, 172, 85, 117, 85},
                {111, 93, 165, 93, 139, 128, 84, 128},
                {75, 136, 131, 136, 107, 171, 52, 171},
                {42, 179, 97, 179, 66, 213, 19, 213},
                {35, 222, 63, 222, 63, 257, 30, 257, 2, 239},
                {30, 265, 60, 265, 97, 300, 63, 300}};
            final float[] TAB = {628, 6, 772, 6, 890, 48, 846, 90, 554, 90, 510, 48};
            final float[] TABI = {638, 13, 762, 13, 878, 50, 840, 83, 560, 83, 522, 50};
            final Typeface tfB = Typeface.create("sans-serif", Typeface.BOLD), tfM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            final float[] MID = {600, 104, 800, 104, 900, 300, 500, 300};
            final float[] BODY = {556, 90, 844, 90, 800, 104, 900, 300, 500, 300, 600, 104};
            int al(int col, int a) { return (col & 0x00FFFFFF) | (a << 24); }
            final SimpleDateFormat clock = new SimpleDateFormat("a hh:mm", Locale.US);
            float sc = 1f;

            float anim = 1f, slide = 0f;
            android.animation.ValueAnimator va;

            Console(Context c) { super(c); setWillNotDraw(false); setClickable(true); }

            // animasi masuk (in = true) atau keluar; end dipanggil bila selesai tanpa dibatalkan
            void play(final boolean in, final Runnable end) {
                if (va != null) va.cancel();
                va = android.animation.ValueAnimator.ofFloat(anim, in ? 1f : 0f);
                va.setDuration(in ? 320 : 190);
                va.setInterpolator(in ? new android.view.animation.DecelerateInterpolator(1.6f) : new android.view.animation.AccelerateInterpolator());
                va.addUpdateListener(a -> {
                    anim = (Float) a.getAnimatedValue();
                    setAlpha(Math.min(1f, anim * 1.8f));
                    setTranslationY(slide * (1f - anim));
                    invalidate();
                });
                va.addListener(new android.animation.AnimatorListenerAdapter() {
                    boolean cancelled = false;
                    @Override public void onAnimationCancel(android.animation.Animator an) { cancelled = true; }
                    @Override public void onAnimationEnd(android.animation.Animator an) { if (!cancelled && end != null) end.run(); }
                });
                va.start();
            }

            float[] mir(float[] a) {
                float[] b = new float[a.length];
                for (int i = 0; i < a.length; i++) b[i] = (i % 2 == 0) ? 1400f - a[i] : a[i];
                return b;
            }

            void poly(Canvas c, float[] a) {
                path.reset();
                path.moveTo(a[0] * sc, a[1] * sc);
                for (int i = 2; i < a.length; i += 2) path.lineTo(a[i] * sc, a[i + 1] * sc);
                path.close();
                c.drawPath(path, p);
            }

            // arsiran diagonal halus di dalam sayap (gaya ROG)
            void hatch(Canvas c, float[] a) {
                path.reset();
                path.moveTo(a[0] * sc, a[1] * sc);
                for (int i = 2; i < a.length; i += 2) path.lineTo(a[i] * sc, a[i + 1] * sc);
                path.close();
                c.save();
                c.clipPath(path);
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f * sc); p.setColor(0x0DFFFFFF);
                for (float xx = -300; xx < 1400; xx += 12) c.drawLine(xx * sc, 300 * sc, (xx + 300) * sc, 0, p);
                c.restore();
            }

            void fill(Canvas c, float[] a, int col) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(col); poly(c, a); }

            void line(Canvas c, float[] a, int col, float w) {
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * sc); p.setColor(col);
                p.setStrokeJoin(Paint.Join.MITER); poly(c, a);
            }

            void text(Canvas c, String t, float x, float y, float size, int col, boolean bold, float maxW) {
                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(bold ? tfB : tfM);
                p.setTextAlign(Paint.Align.CENTER);
                float ts = size * sc;
                p.setTextSize(ts);
                if (maxW > 0) while (p.measureText(t) > maxW * sc && ts > 6) { ts -= 0.5f; p.setTextSize(ts); }
                p.setColor(col);
                c.drawText(t, x * sc, y * sc, p);
            }

            // 6 batang bergradasi merah-ungu; menyala dari bawah sesuai beban (mirror = true untuk sisi kanan)
            void stripes(Canvas c, boolean mirror, int pct) {
                int lit = Math.max(1, Math.min(6, (int) Math.ceil(Math.max(0, pct) * 6 / 100.0) + 1));
                for (int i = 0; i < 6; i++) {
                    int col = mix(accent, 0xFF7A3CFF, i / 5f);
                    boolean on = i >= 6 - lit;
                    fill(c, mirror ? mir(BARS[i]) : BARS[i], on ? col : al(col, 0x45));
                }
            }

            @Override protected void onDraw(Canvas c) {
                sc = getWidth() / 1400f;
                boolean xon = prefs.getBoolean("x", false);
                int dark = mix(accent, 0xFF000000, 0.4f);

                // sayap kiri dan kanan (semi transparan) + pita CPU / RAM
                float[] wr = mir(WING);
                float off = (1f - anim) * 230f * sc; // sayap meluncur dari tepi saat konsol muncul / hilang
                c.save(); c.translate(-off, 0);
                fill(c, WING, 0xCC0D0D13);
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * sc); p.setColor(0x26FFFFFF);
                c.drawLine(140 * sc, 50 * sc, 540 * sc, 50 * sc, p);
                hatch(c, WING);
                line(c, WING, al(accent, 0x55), 1.2f);
                stripes(c, false, sCpu);
                text(c, "CPU", 112, 242, 27, 0xFFFF2A22, true, 0);
                text(c, sCpu >= 0 ? sCpu + "%" : "–", 112, 218, 17, 0xFFFFFFFF, true, 0);
                c.restore();
                c.save(); c.translate(off, 0);
                fill(c, wr, 0xCC0D0D13);
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * sc); p.setColor(0x26FFFFFF);
                c.drawLine(860 * sc, 50 * sc, 1260 * sc, 50 * sc, p);
                hatch(c, wr);
                line(c, wr, al(accent, 0x55), 1.2f);
                stripes(c, true, sRam);
                text(c, "RAM", 1288, 242, 27, 0xFFFF2A22, true, 0);
                text(c, sRam + "%", 1288, 218, 17, 0xFFFFFFFF, true, 0);
                c.restore();

                // tengah: dua garis merah tipis yang menyempit ke atas
                // badan tengah: hitam transparan menyatu dengan tombol MODE X
                fill(c, BODY, 0xC4000000);
                p.setShader(new LinearGradient(0, 90 * sc, 0, 300 * sc, 0x33000000, 0x66000000, Shader.TileMode.CLAMP));
                p.setStyle(Paint.Style.FILL);
                poly(c, BODY);
                p.setShader(null);
                hatch(c, BODY);
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.BUTT);
                p.setColor(accent); p.setStrokeWidth(1.6f * sc);
                c.drawLine(600 * sc, 104 * sc, 500 * sc, 300 * sc, p);
                c.drawLine(800 * sc, 104 * sc, 900 * sc, 300 * sc, p);
                p.setStrokeWidth(3.4f * sc);
                c.drawLine(578 * sc, 104 * sc, 600 * sc, 104 * sc, p);
                c.drawLine(800 * sc, 104 * sc, 822 * sc, 104 * sc, p);

                // jam + baterai
                String tm = clock.format(new Date());
                text(c, tm, 650, 110, 17, 0xFFB9BDC9, false, 90);
                int segs = Math.max(0, Math.min(10, Math.round(sBat / 10f)));
                for (int i = 0; i < 10; i++) {
                    p.setShader(null); p.setStyle(Paint.Style.FILL);
                    p.setColor(i < segs ? 0xFF2BE36E : 0x33FFFFFF);
                    c.drawRect((698 + i * 4f) * sc, 98 * sc, (701 + i * 4f) * sc, 112 * sc, p);
                }
                text(c, sBat + "%", 768, 110, 17, 0xFFB9BDC9, false, 50);

                // judul
                text(c, ctxLine(), 700, 178, 16, 0xFFD2D4DC, true, 230);
                text(c, "DragonRiff", 700, 216, 36, 0xFFE9E5EA, true, 236);

                // ikon bawah tengah: logo dan roda gigi
                hexLogo(c, 555, 254);
                gear(c, 846, 254);

                // tombol MODE X: gradasi tiga warna, bingkai dalam, kilau bergerak, halo berdenyut saat aktif
                long now = System.currentTimeMillis();
                float pulse = xon ? 0.5f + 0.5f * (float) Math.sin((now % 1600) / 1600.0 * 2 * Math.PI) : 0f;
                if (xon) {
                    line(c, TAB, al(accent, 0x28 + (int) (0x40 * pulse)), 10f);
                    line(c, TAB, al(accent, 0x50 + (int) (0x40 * pulse)), 5f);
                }
                int topC = mix(accent, 0xFFFFFFFF, xon ? 0.22f : 0.10f);
                int midC = xon ? accent : mix(accent, 0xFF000000, 0.15f);
                int botC = mix(accent, 0xFF000000, xon ? 0.55f : 0.70f);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 6 * sc, 0, 90 * sc, new int[]{al(topC, 0xF2), al(midC, 0xEE), al(botC, 0xF0)},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                poly(c, TAB);
                p.setShader(null);
                // kilau diagonal yang menyapu tombol
                if (xon) {
                    path.reset();
                    path.moveTo(TAB[0] * sc, TAB[1] * sc);
                    for (int i = 2; i < TAB.length; i += 2) path.lineTo(TAB[i] * sc, TAB[i + 1] * sc);
                    path.close();
                    c.save();
                    c.clipPath(path);
                    float bx = 480 + ((now % 2200) / 2200f) * 480;
                    p.setStyle(Paint.Style.FILL); p.setColor(0x38FFFFFF);
                    path.reset();
                    path.moveTo((bx + 18) * sc, 0); path.lineTo((bx + 46) * sc, 0); path.lineTo((bx + 8) * sc, 96 * sc); path.lineTo((bx - 20) * sc, 96 * sc);
                    path.close();
                    c.drawPath(path, p);
                    c.restore();
                }
                line(c, TABI, 0x40FFFFFF, 1f);
                line(c, TAB, xon ? 0xFFFFFFFF : mix(accent, 0xFFFFFFFF, 0.38f), xon ? 2.4f : 1.6f);
                // garis bawah terang + penanda sudut
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.BUTT);
                p.setColor(mix(accent, 0xFFFFFFFF, 0.55f)); p.setStrokeWidth(2.6f * sc);
                c.drawLine(560 * sc, 90 * sc, 840 * sc, 90 * sc, p);
                p.setColor(0xCCFFFFFF); p.setStrokeWidth(2f * sc);
                c.drawLine(510 * sc, 48 * sc, 526 * sc, 48 * sc, p); c.drawLine(874 * sc, 48 * sc, 890 * sc, 48 * sc, p);
                // panah tutup (naik-turun halus saat aktif)
                float bob = xon ? 1.6f * (float) Math.sin((now % 1600) / 1600.0 * 2 * Math.PI) : 0f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f * sc); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(0xFFF2EEF2);
                path.reset(); path.moveTo(686 * sc, (21 + bob) * sc); path.lineTo(700 * sc, (12 + bob) * sc); path.lineTo(714 * sc, (21 + bob) * sc);
                c.drawPath(path, p);
                text(c, "MODE X", 701.5f, 63.5f, 28, 0x88000000, true, 170);
                text(c, "MODE X", 700, 62, 28, 0xFFFFFFFF, true, 170);
                text(c, xon ? "● AKTIF" : "SIAGA", 700, 81, 12, xon ? 0xFFFFE0E4 : 0xCCF0C8CE, true, 0);
                if (xon && isAttachedToWindow()) postInvalidateDelayed(120);

                if (pDown == 1) fill(c, TAB, 0x33FFFFFF);
                if (pDown == 4) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x33FFFFFF); c.drawCircle(846 * sc, 254 * sc, 24 * sc, p); }

                // tile
                for (int r = 0; r < 2; r++) {
                    for (int k = 0; k < 6; k++) {
                        int id = CELLS[r][k];
                        float cx = COLX[k], cy = ROWY[r];
                        boolean on = T[id] != null && T[id].on;
                        p.setShader(null); p.setStyle(Paint.Style.FILL);
                        p.setColor(on ? al(mix(accent, 0xFF000000, 0.38f), 0xF0) : 0x99000000);
                        c.drawCircle(cx * sc, cy * sc, 21 * sc, p);
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * sc);
                        p.setColor(on ? mix(accent, 0xFFFFFFFF, 0.15f) : 0x44FFFFFF);
                        c.drawCircle(cx * sc, cy * sc, 21 * sc, p);
                        if (T[id] != null)
                            T[id].icon(c, id == EXIT ? 99 : id, cx * sc, cy * sc, 24 * sc, on ? 0xFFFFFFFF : 0xFFE6E8EE);
                        if (pDown == 3 && pR == r && pK == k) {
                            p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x44FFFFFF);
                            c.drawCircle(cx * sc, cy * sc, 25 * sc, p);
                        }
                        String[] ln = LABELS_L[id].split("\n");
                        float ly = (r == 0 ? 134 : 240);
                        for (int q = 0; q < ln.length; q++)
                            text(c, ln[q], cx, ly + q * 18 + 6, 18, 0xFFE6E6EA, false, 108);
                        if (T[id] != null && !T[id].sub.isEmpty())
                            text(c, T[id].sub, cx, ly + (ln.length - 1) * 18 + 24, 13, T[id].on ? mix(accent, 0xFFFFFFFF, 0.4f) : 0xFF8A93AB, false, 108);
                    }
                }
            }

            void gear(Canvas c, float cx, float cy) {
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f * sc); p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0xFFDADDE6);
                c.drawCircle(cx * sc, cy * sc, 9 * sc, p);
                c.drawCircle(cx * sc, cy * sc, 3.5f * sc, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    float co = (float) Math.cos(a), si = (float) Math.sin(a);
                    c.drawLine((cx + 11 * co) * sc, (cy + 11 * si) * sc, (cx + 15 * co) * sc, (cy + 15 * si) * sc, p);
                }
            }

            Bitmap logoBm;
            void hexLogo(Canvas c, float cx, float cy) {
                try {
                    if (logoBm == null) {
                        Bitmap raw = BitmapFactory.decodeResource(getResources(), R.drawable.dr_logo);
                        if (raw != null) logoBm = Bitmap.createScaledBitmap(raw, 96, 96, true);
                    }
                    if (logoBm != null) {
                        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setFilterBitmap(true);
                        float r = 22 * sc;
                        c.drawBitmap(logoBm, null, new RectF(cx * sc - r, cy * sc - r, cx * sc + r, cy * sc + r), p);
                        return;
                    }
                } catch (Throwable ignored) { }
                p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f * sc); p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(0xFFDADDE6);
                path.reset();
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(60 * i - 30);
                    float x = (float) (cx + 19 * Math.cos(a)) * sc, y = (float) (cy + 19 * Math.sin(a)) * sc;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo((cx - 8) * sc, (cy + 8) * sc); path.lineTo(cx * sc, (cy - 9) * sc); path.lineTo((cx + 8) * sc, (cy + 8) * sc);
                c.drawPath(path, p);
            }

            // status sentuhan: 0 tidak ada, 1 tombol X, 2 panah tutup, 3 tile, 4 roda gigi
            int pDown = 0, pR = -1, pK = -1, hitType = 0, hitR = -1, hitK = -1;
            boolean gearLong = false, tileLong = false;
            final Runnable gearLP = () -> { gearLong = true; toast("Game Space ditutup"); stopSelf(); };

            void hitTest(float x, float y) {
                hitType = 0; hitR = -1; hitK = -1;
                if (x >= 505 && x <= 895 && y <= 92) { hitType = y < 28 ? 2 : 1; return; }
                if (Math.abs(x - 846) <= 30 && Math.abs(y - 254) <= 30) { hitType = 4; return; }
                for (int r = 0; r < 2; r++) {
                    float top = r == 0 ? 62 : 168;
                    if (y < top || y > top + 104) continue;
                    for (int k = 0; k < 6; k++)
                        if (Math.abs(x - COLX[k]) <= 56) { hitType = 3; hitR = r; hitK = k; return; }
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                float x = e.getX() / sc, y = e.getY() / sc;
                if (a == MotionEvent.ACTION_DOWN) {
                    hitTest(x, y);
                    pDown = hitType; pR = hitR; pK = hitK;
                    gearLong = false;
                    tileLong = false;
                    if (pDown == 4) h.postDelayed(gearLP, 800);
                    if (pDown != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    invalidate();
                } else if (a == MotionEvent.ACTION_UP) {
                    h.removeCallbacks(gearLP);
                    int t = pDown, r0 = pR, k0 = pK;
                    pDown = 0;
                    invalidate();
                    if (gearLong || tileLong || t == 0) return true;
                    hitTest(x, y);
                    if (hitType != t || hitR != r0 || hitK != k0) return true;
                    if (t == 1) toggleX();
                    else if (t == 2) closePanel();
                    else if (t == 4) toast("Tahan roda gigi untuk menutup Game Space");
                    else {
                        int id = CELLS[r0][k0];
                        tap(id);
                        refreshTiles();
                    }
                } else if (a == MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(gearLP);
                    pDown = 0;
                    invalidate();
                }
                return true;
            }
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
                // badan: gradasi gelap dari atas ke bawah
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 0, 0, hh, 0xF71C1C25, 0xF70A0A0F, Shader.TileMode.CLAMP));
                c.drawPath(path, p);
                p.setShader(null);
                c.save();
                c.clipPath(path);
                // arsiran diagonal halus
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dn * 1f); p.setColor(0x09FFFFFF);
                for (float xx = -hh; xx < w; xx += dn * 10) c.drawLine(xx, hh, xx + hh, 0, p);
                // cahaya aksen dari atas
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 0, 0, dn * 46, al(accent, 0x3A), al(accent, 0), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, dn * 46, p);
                p.setShader(null);
                c.restore();
                // tepi
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dn * 1.3f);
                p.setColor(al(accent, 0x99));
                c.drawPath(path, p);
                // garis aksen atas (memudar ke ujung)
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(k, 0, w - k, 0,
                    new int[]{al(accent, 0x00), accent, accent, al(accent, 0x00)}, new float[]{0f, 0.25f, 0.75f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(k, 0, w - k, dn * 2.5f, p);
                // garis aksen bawah (memudar ke kanan)
                p.setShader(new LinearGradient(0, 0, w, 0, accent, al(accent, 0x22), Shader.TileMode.CLAMP));
                c.drawRect(0, hh - dn * 3, w, hh, p);
                p.setShader(null);
                // siku sudut bawah
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dn * 1.6f); p.setColor(0x88FFFFFF);
                float t = dn * 9, m = dn * 5;
                c.drawLine(m, hh - dn * 8 - t, m, hh - dn * 8, p); c.drawLine(m, hh - dn * 8, m + t, hh - dn * 8, p);
                c.drawLine(w - m, hh - dn * 8 - t, w - m, hh - dn * 8, p); c.drawLine(w - m, hh - dn * 8, w - m - t, hh - dn * 8, p);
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

            boolean need = false;   // izin/ADB belum ada: keterangan tampil kuning
            Shader gSh; float gH = -1; boolean gOn, gEx; int gAc;

            void set(boolean o, String s) { set(o, s, false); }

            void set(boolean o, String s, boolean n) { on = o; sub = s == null ? "" : s; need = n; invalidate(); }

            @Override public void setPressed(boolean pr) { super.setPressed(pr); setAlpha(pr ? 0.8f : 1f); setScaleX(pr ? 0.95f : 1f); setScaleY(pr ? 0.95f : 1f); }

            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), hh = getHeight(), k = dn * 7;
                path.reset();
                path.moveTo(k, 0); path.lineTo(w, 0); path.lineTo(w, hh - k); path.lineTo(w - k, hh); path.lineTo(0, hh); path.lineTo(0, k);
                path.close();
                boolean act = id == BOOST || id == SHOT || id == EXIT; // tile aksi (tanpa status nyala/mati)
                boolean ex = id == EXIT;
                int edge = ex ? 0xFFFF4D5E : accent;
                bg.setStyle(Paint.Style.FILL);
                // gradien dipakai ulang: tidak dibuat baru tiap gambar (mengurangi sampah memori saat game berjalan)
                if (gSh == null || gH != hh || gOn != on || gEx != ex || gAc != accent) {
                    gSh = new LinearGradient(0, 0, 0, hh,
                        on ? al(accent, 0x70) : (ex ? 0xFF2A161B : 0xFF22222B),
                        on ? al(accent, 0x1C) : (ex ? 0xFF170D10 : 0xFF14141A), Shader.TileMode.CLAMP);
                    gH = hh; gOn = on; gEx = ex; gAc = accent;
                }
                bg.setShader(gSh);
                c.drawPath(path, bg);
                bg.setShader(null);
                bg.setStyle(Paint.Style.STROKE);
                bg.setStrokeWidth(dn * (on ? 1.5f : 1.1f));
                bg.setColor(on ? accent : (ex ? 0x66FF4D5E : 0x2EFFFFFF));
                c.drawPath(path, bg);
                // penanda aksen di tepi atas
                bg.setStyle(Paint.Style.FILL);
                bg.setColor(on || ex ? edge : 0x40FFFFFF);
                c.drawRect(k, 0, k + dn * 16, dn * 2.2f, bg);
                // lampu status (hanya tile yang punya status)
                if (!act) {
                    float lx = w - dn * 9, ly = dn * 9;
                    if (on) { bg.setColor(al(accent, 0x40)); c.drawCircle(lx, ly, dn * 5f, bg); }
                    bg.setColor(on ? accent : 0x44FFFFFF);
                    c.drawCircle(lx, ly, dn * 2.3f, bg);
                }
                // halo di belakang ikon
                if (on) { bg.setColor(al(accent, 0x2A)); c.drawCircle(w / 2f, hh * 0.30f, dn * 16, bg); }

                icon(c, id, w / 2f, hh * 0.30f, dn * 22, ex ? 0xFFFF8A94 : (on ? 0xFFFFFFFF : 0xFFC9CEDB));

                float ts = dn * 11f;
                tp.setTextSize(ts);
                while (tp.measureText(LABELS[id]) > w - dn * 8 && ts > dn * 7) { ts -= dn * 0.5f; tp.setTextSize(ts); }
                tp.setColor(0xFFE8EAF2);
                c.drawText(LABELS[id], w / 2f, hh * 0.68f, tp);
                if (!sub.isEmpty()) {
                    float ss = dn * 10f;
                    tp.setTextSize(ss);
                    while (tp.measureText(sub) > w - dn * 6 && ss > dn * 6.5f) { ss -= dn * 0.5f; tp.setTextSize(ss); }
                    tp.setColor(need ? 0xFFFFB02E : (on ? accent : 0xFF9AA3BA));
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
                        rf.set(3, 5, 21, 18); c.drawRoundRect(rf, 2.5f, 2.5f, p);
                        c.drawLine(8, 21, 16, 21, p);
                        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
                        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                        p.setTextSize(6.2f); c.drawText("AUTO", 12, 11.2f, p);
                        p.setTextSize(4.6f); c.drawText("Hz", 16.5f, 15.8f, p);
                        break;
                    case MON:
                        c.drawCircle(12, 12, 9.5f, p); c.drawLine(12, 11, 12, 17, p);
                        p.setStyle(Paint.Style.FILL); c.drawCircle(12, 7.6f, 1.1f, p);
                        break;
                    case DNS:
                        p.setStyle(Paint.Style.FILL); c.drawCircle(12, 18.5f, 1.4f, p); p.setStyle(Paint.Style.STROKE);
                        for (int q = 1; q <= 3; q++) { float rr = 4.2f * q; rf.set(12 - rr, 18.5f - rr, 12 + rr, 18.5f + rr); c.drawArc(rf, -135, 90, false, p); }
                        break;
                    case XH:
                        c.drawCircle(12, 12, 6, p);
                        c.drawLine(12, 2, 12, 7, p); c.drawLine(12, 17, 12, 22, p); c.drawLine(2, 12, 7, 12, p); c.drawLine(17, 12, 22, 12, p);
                        break;
                    case BOOST:
                        rf.set(3, 4, 21, 22); c.drawArc(rf, 150, 240, false, p);
                        c.drawLine(12, 13, 16.5f, 8.5f, p);
                        p.setStyle(Paint.Style.FILL); c.drawCircle(12, 13, 1.6f, p);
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
                        break;
                    case TAPS:
                        c.drawCircle(12, 12, 8, p);
                        p.setStyle(Paint.Style.FILL); c.drawCircle(12, 12, 3f, p);
                        break;
                    case 99:
                        c.drawCircle(15.5f, 12, 4.8f, p);
                        c.drawLine(3, 8.5f, 10, 8.5f, p); c.drawLine(1.5f, 12, 9, 12, p); c.drawLine(3, 15.5f, 10, 15.5f, p);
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
                case MON: openMonEditor(); break;
                case DNS: dns(); break;
                case XH: openXhEditor(); break;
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
            graceUntil = System.currentTimeMillis() + 90000;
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

        // Pilihan terakhir dari tile (selama sesi). Dipakai karena sebagian perangkat menimpa balik
        // min/peak_refresh_rate, sehingga pembacaan setelan selalu "auto" dan tile macet di Auto.
        String hzSel = null;

        String hzMode() {
            if (hzSel != null) return hzSel;
            ContentResolver cr = getContentResolver();
            float mx = maxHz();
            float mn = Settings.System.getFloat(cr, "min_refresh_rate", 0f), pk = Settings.System.getFloat(cr, "peak_refresh_rate", 0f);
            if (mn >= mx - 1) return "max";
            if (pk > 0 && pk <= 61) return "60";
            return "auto";
        }

        // simpan nilai asli sekali per sesi agar bisa dipulihkan saat keluar game
        void keep(String k, String v) { if (!prefs.contains(k)) prefs.edit().putString(k, v == null ? "" : v).apply(); }

        // Cadangan bila setelan sistem diabaikan perangkat: minta refresh rate lewat jendela overlay yang terlihat
        void hzHint(float hz) {
            try {
                if (trig == null || tlp == null) return;
                tlp.preferredRefreshRate = hz;
                wm.updateViewLayout(trig, tlp);
            } catch (Throwable e) { }
        }

        void hz() {
            if (!canWrite()) { askWrite(); return; }
            try {
                ContentResolver c0 = getContentResolver();
                keep("o_hzmn", String.valueOf(Settings.System.getFloat(c0, "min_refresh_rate", 0f)));
                keep("o_hzpk", String.valueOf(Settings.System.getFloat(c0, "peak_refresh_rate", 0f)));
            } catch (Throwable e) { }
            float mx = maxHz();
            String m = hzMode();
            final float a, b;
            if (m.equals("auto")) { a = mx; b = mx; hzSel = "max"; }
            else if (m.equals("max")) { a = 0; b = 60; hzSel = "60"; }
            else { a = 0; b = mx; hzSel = "auto"; }
            final Context app = getApplicationContext();
            // ditulis dan dicek di thread latar: jeda penetapan nilai dan perintah shell tidak boleh di thread utama
            new Thread(() -> {
                final boolean ok = applyHz(app, a, b);
                if (!ok) h.post(() -> toast("Perangkat menolak mengubah refresh rate (setelan sistem ditimpa pabrikan)"));
            }).start();
            hzHint(a >= mx - 1 ? mx : (b > 0 && b <= 61 ? 60f : 0f));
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
            try {
                ContentResolver c0 = getContentResolver();
                keep("o_dnsm", Settings.Global.getString(c0, "private_dns_mode"));
                keep("o_dnss", Settings.Global.getString(c0, "private_dns_specifier"));
            } catch (Throwable e) { }
            int nx = dnsIdx() + 1;
            final String host = nx >= DNS_H.length ? null : DNS_H[nx];
            new Thread(() -> {
                final boolean ok = setDns(host);
                h.post(() -> {
                    if (!ok) toast("Tuner DNS butuh ADB nirkabel atau izin WRITE_SECURE_SETTINGS");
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
                keep("o_rot", String.valueOf(Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1)));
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
            keep("o_dnd", String.valueOf(nm.getCurrentInterruptionFilter()));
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
                    int mode = prefs.contains("sbm") ? prefs.getInt("sbm", 1) : Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 1);
                    int v = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128);
                    prefs.edit().putBoolean("bl", true).putInt("bm", mode).remove("sbm").apply();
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
            keep("o_lp", String.valueOf(cur));
            final boolean fast = cur <= 300;
            final int to = fast ? prefs.getInt("lp", 400) : 250;
            if (!fast) prefs.edit().putInt("lp", cur).apply();
            new Thread(() -> {
                boolean ok = false;
                try { ok = Settings.Secure.putInt(getContentResolver(), "long_press_timeout", to); } catch (Throwable e) { }
                if (!ok && Shell.ready()) ok = Shell.run("settings put secure long_press_timeout " + to).rc == 0;
                final boolean f = ok;
                h.post(() -> { if (!f) toast("Respons Sentuh butuh ADB nirkabel atau izin WRITE_SECURE_SETTINGS"); refreshTiles(); });
            }).start();
        }

        void taps() {
            final ContentResolver cr = getContentResolver();
            keep("o_tp", String.valueOf(Settings.System.getInt(cr, "show_touches", 0)));
            final int to = Settings.System.getInt(cr, "show_touches", 0) == 1 ? 0 : 1;
            new Thread(() -> {
                boolean ok = false;
                if (canWrite()) {
                    try { Settings.System.putInt(cr, "show_touches", to); } catch (Throwable e) { }
                    ok = Settings.System.getInt(cr, "show_touches", -1) == to;
                }
                if (!ok && Shell.ready()) ok = Shell.run("settings put system show_touches " + to).rc == 0;
                final boolean f = ok;
                h.post(() -> { if (!f) toast("Tampilan Ketukan butuh ADB nirkabel atau izin Ubah Setelan"); refreshTiles(); });
            }).start();
        }

        // Boost dari MODE X: berjalan diam-diam
        void boostQuiet() {
            new Thread(() -> {
                String r;
                try { r = boostRun(); } catch (Throwable e) { r = "gagal"; }
                toast("Boost: " + r);
            }).start();
        }

        // Boost Cepat: overlay Game Space disembunyikan, cincin animasi tampil selama pembersihan, lalu overlay muncul lagi
        BoostRing ring;
        boolean boosting = false;

        void boost() {
            if (boosting) return;
            boosting = true;
            graceUntil = System.currentTimeMillis() + 45000; miss = 0;
            hidePanel();
            setOverlayVisible(false);
            showRing();
            final long t0 = System.currentTimeMillis();
            new Thread(() -> {
                String r;
                try { r = boostRun(); } catch (Throwable e) { r = "gagal"; }
                long wait = 2400 - (System.currentTimeMillis() - t0);
                if (wait > 0) { try { Thread.sleep(wait); } catch (InterruptedException ie) { } }
                final String res = r;
                h.post(() -> {
                    if (ring != null) { ring.done = true; ring.msg = res; ring.invalidate(); }
                    h.postDelayed(() -> {
                        removeRing();
                        boosting = false;
                        if (!running) return;
                        graceUntil = System.currentTimeMillis() + 3000; miss = 0;
                        setOverlayVisible(true);
                        if (trig != null) { trig.setAlpha(1f); fade(); }
                    }, 1000);
                });
            }).start();
        }

        void showRing() {
            try {
                ring = new BoostRing(this);
                int sz = dp(70);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(sz, sz, ot(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                lp.y = dp(24);
                lp.alpha = 0.8f;
                cutout(lp);
                wm.addView(ring, lp);
            } catch (Throwable e) { ring = null; }
        }

        void removeRing() {
            if (ring != null) { try { wm.removeView(ring); } catch (Throwable e) { } ring = null; }
        }

        class BoostRing extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path hex = new Path();
            final long t0 = System.currentTimeMillis();
            boolean done = false;
            String msg = "";

            BoostRing(Context c) { super(c); }

            void hexPath(float cx, float cy, float r) {
                hex.reset();
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(30 + 60 * i);
                    float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
                    if (i == 0) hex.moveTo(x, y); else hex.lineTo(x, y);
                }
                hex.close();
            }

            @Override protected void onDraw(Canvas c) {
                final float D0 = dp(112), k0 = getWidth() / D0;
                c.save(); c.scale(k0, k0);
                float cx = D0 / 2f, cy = D0 / 2f, R = D0 / 2f - dp(3);
                long t = System.currentTimeMillis() - t0;
                int col = done ? 0xFF2BE36E : accent;
                p.setShader(null);
                // bingkai heksagon hitam transparan
                hexPath(cx, cy, R);
                p.setStyle(Paint.Style.FILL); p.setColor(0xCC050508);
                c.drawPath(hex, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.MITER);
                p.setStrokeWidth(dp(1.6f)); p.setColor(col);
                c.drawPath(hex, p);
                hexPath(cx, cy, R * 0.9f);
                p.setStrokeWidth(dp(0.8f)); p.setColor(al(col, 0x55));
                c.drawPath(hex, p);
                // 24 batang melingkar, kepala terang berputar (gaya Aura ROG)
                float head = (t * 0.32f) % 360f;
                p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeWidth(dp(2.4f));
                for (int i = 0; i < 24; i++) {
                    float ang = i * 15f;
                    int a;
                    if (done) a = 0xFF;
                    else {
                        float d = (head - ang + 360f) % 360f;
                        a = d < 150f ? 0x40 + (int) (0xBF * (1f - d / 150f)) : 0x30;
                    }
                    p.setColor(al(col, a));
                    double r = Math.toRadians(ang);
                    float cs = (float) Math.cos(r), sn = (float) Math.sin(r);
                    c.drawLine(cx + cs * R * 0.56f, cy + sn * R * 0.56f, cx + cs * R * 0.74f, cy + sn * R * 0.74f, p);
                }
                // tulisan
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(0xFFFFFFFF); p.setTextSize(dp(15));
                c.drawText("BOOST", cx, cy + dp(2), p);
                String sub = done ? (msg.contains(" · ") ? msg.substring(0, msg.indexOf(" · ")) : msg) : "CLEANING";
                float ts = dp(8.5f);
                p.setTextSize(ts); p.setColor(done ? 0xFF2BE36E : 0xFFD2D4DC);
                while (p.measureText(sub) > R * 1.0f && ts > dp(6)) { ts -= 0.5f; p.setTextSize(ts); }
                c.drawText(sub, cx, cy + dp(14), p);
                c.restore();
                if (isAttachedToWindow()) postInvalidateDelayed(33);
            }
        }

        // Boost Cepat (pembersihan mendalam). Game yang sedang dimainkan dikecualikan dari penghapusan cache eksternalnya
        // supaya aset/shader-nya tidak diunduh ulang.
        long freeNow() {
            try { return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes(); } catch (Throwable e) { return 0; }
        }

        static long tagL(String out, String tag) {
            int i = out == null ? -1 : out.indexOf(tag);
            if (i < 0) return 0;
            i += tag.length();
            int j = i;
            while (j < out.length() && Character.isDigit(out.charAt(j))) j++;
            try { return Long.parseLong(out.substring(i, j)); } catch (Exception e) { return 0; }
        }

        // Tanpa ADB nirkabel (Android 8+): meminta ruang besar supaya sistem membuang cache semua aplikasi
        void trimSys() {
            if (Build.VERSION.SDK_INT < 26) return;
            File f = new File(getCacheDir(), "trim.tmp");
            try {
                StorageManager sm = (StorageManager) getSystemService(Context.STORAGE_SERVICE);
                long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
                if (can - freeNow() < (16L << 20)) return;
                try (FileOutputStream o = new FileOutputStream(f)) { sm.allocateBytes(o.getFD(), can - (64L << 20)); }
            } catch (Throwable e) { }
            finally { f.delete(); }
        }

        String boostRun() {
        Context c = getApplicationContext();
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long before = mi.availMem, stBefore = freeNow();
        // 1) tutup semua proses aplikasi pengguna di latar (kecuali game dan aplikasi ini)
        for (ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(c.getPackageName())) continue;
            if (pkg != null && a.packageName.equals(pkg)) continue; // jangan ganggu game yang sedang dimainkan
            am.killBackgroundProcesses(a.packageName);
        }
        // 2) cache aplikasi ini
        wipeDir(c.getCacheDir());
        wipeDir(c.getExternalCacheDir());
        long procGone = 0;
        boolean adb = Shell.ready();
        if (adb) {
            // 3) lewat ADB nirkabel, satu skrip: proses latar tersisa, cache eksternal semua aplikasi (kecuali game),
            //    thumbnail, sisa file sementara, buffer log, lalu cache internal semua aplikasi
            String keep = pkg != null && MainActivity.PKG_OK.matcher(pkg).matches() ? pkg : "";
            String ps = "ps -A -o NAME 2>/dev/null | grep -c '\\.'";
            String cmd = "echo \"__P0:$(" + ps + ")\"; am kill-all; echo \"__P1:$(" + ps + ")\"; "
                + "for d in /sdcard/Android/data/*/cache /sdcard/Android/media/*/cache; do case \"$d\" in */" + keep + "/cache) ;; *) rm -rf \"$d\"/* 2>/dev/null;; esac; done; "
                + "rm -rf /sdcard/.thumbnails/* /sdcard/DCIM/.thumbnails/* 2>/dev/null; "
                + "rm -f /data/local/tmp/*.tmp 2>/dev/null; logcat -b all -c 2>/dev/null; "
                + "pm trim-caches 999G";
            Shell.HOLD.incrementAndGet();   // jeda pembacaan latar (CPU, FPS) selama pembersihan
            try {
                Shell.R r = Shell.runT(cmd, 30000);
                procGone = Math.max(0, tagL(r.out, "__P0:") - tagL(r.out, "__P1:"));
            } catch (Throwable e) { }
            finally { Shell.HOLD.decrementAndGet(); }
        } else {
            trimSys();
        }
        try { Thread.sleep(700); } catch (InterruptedException e) { }
        am.getMemoryInfo(mi);
        long ram = Math.max(0, (mi.availMem - before) >> 20), st = Math.max(0, (freeNow() - stBefore) >> 20);
        StringBuilder sb = new StringBuilder("RAM +").append(ram).append(" MB");
        if (st > 0) sb.append(" \u00B7 ").append(st).append(" MB sampah");
        if (procGone > 0) sb.append(" \u00B7 ").append(procGone).append(" proses");
        if (!adb) sb.append(" \u00B7 tanpa ADB");
        return sb.toString();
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
            if (!Shell.ready()) { toast("Tangkapan layar butuh ADB nirkabel"); return; }
            graceUntil = System.currentTimeMillis() + 12000; miss = 0;
            hidePanel();
            setOverlayVisible(false);
            h.postDelayed(() -> new Thread(() -> {
                String name = "GameSpace_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png";
                String dir = "/sdcard/Pictures/GameSpace";
                Shell.R r = Shell.run("mkdir -p " + dir + " && screencap -p " + dir + "/" + name);
                if (r.rc == 0) Shell.run("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://" + dir + "/" + name);
                final boolean ok = r.rc == 0;
                h.post(() -> {
                    if (!running) return;
                    graceUntil = System.currentTimeMillis() + 3000; miss = 0;
                    setOverlayVisible(true);
                    if (trig != null) { trig.setAlpha(1f); fade(); }
                    toast(ok ? "Tersimpan di Pictures/GameSpace" : "Tangkapan layar gagal");
                });
            }).start(), 400);
        }

        void setOverlayVisible(boolean v) {
            int vis = v ? View.VISIBLE : View.INVISIBLE;
            if (trig != null) trig.setVisibility(vis);
            if (mon != null) mon.setVisibility(vis);
            if (monH != null) monH.setVisibility(vis);
            if (monPanel != null) monPanel.setVisibility(vis);
            if (cross != null) cross.setVisibility(vis);
            if (xhPanel != null) xhPanel.setVisibility(vis);
        }

        // MODE X: DND + refresh rate maksimal + boost. Setelan lama disimpan dan dipulihkan saat dimatikan.
        void toggleX() {
            if (prefs.getBoolean("x", false)) { releaseX(true); return; }
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            boolean dndOk = nm.isNotificationPolicyAccessGranted(), wr = canWrite();
            SharedPreferences.Editor ed = prefs.edit();
            try {
                ContentResolver cr = getContentResolver();
                if (dndOk) {
                    // nilai asli = yang tercatat tile DND bila ada (supaya DND tidak "terkunci" kalau tile DND dipakai lebih dulu)
                    keep("o_dnd", String.valueOf(nm.getCurrentInterruptionFilter()));
                    int orig = NotificationManager.INTERRUPTION_FILTER_ALL;
                    try { orig = Integer.parseInt(prefs.getString("o_dnd", "1")); } catch (Exception e) { }
                    ed.putInt("xf", Math.max(NotificationManager.INTERRUPTION_FILTER_ALL, orig));
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                }
                if (wr) {
                    float mx = maxHz();
                    keep("o_hzmn", String.valueOf(Settings.System.getFloat(cr, "min_refresh_rate", 0f)));
                    keep("o_hzpk", String.valueOf(Settings.System.getFloat(cr, "peak_refresh_rate", 0f)));
                    float omn = 0f, opk = 0f;
                    try { omn = Float.parseFloat(prefs.getString("o_hzmn", "0")); opk = Float.parseFloat(prefs.getString("o_hzpk", "0")); } catch (Exception e) { }
                    ed.putFloat("xmn", omn).putFloat("xpk", opk);
                    Settings.System.putFloat(cr, "min_refresh_rate", mx);
                    Settings.System.putFloat(cr, "peak_refresh_rate", mx);
                    hzSel = "max";
                    hzHint(mx);
                }
                ed.putBoolean("xd", dndOk).putBoolean("xw", wr);
            } catch (Throwable e) { }
            ed.putBoolean("x", true).apply();
            final String gp = pkg;
            if (gp != null && !gp.isEmpty() && Shell.ready()) {
                new Thread(() -> {
                    Shell.R r = Shell.run("cmd game set --mode performance " + gp);
                    if (r.rc != 0 || r.out.toLowerCase(Locale.US).contains("unknown")) Shell.run("cmd game mode performance " + gp);
                }).start();
            }
            boostQuiet();
            String miss = (!dndOk ? "Jangan Ganggu " : "") + (!wr ? "Ubah Setelan" : "");
            toast(miss.isEmpty() ? "MODE X aktif" : "MODE X aktif, izin belum ada: " + miss.trim());
            refreshTiles();
        }

        // matikan MODE X dan kembalikan semua yang ia ubah (dipanggil juga saat Game Space ditutup)
        void releaseX(boolean verbose) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            boolean dndOk = nm.isNotificationPolicyAccessGranted(), wr = canWrite();
            try {
                ContentResolver cr = getContentResolver();
                if (prefs.getBoolean("xd", false) && dndOk)
                    nm.setInterruptionFilter(Math.max(NotificationManager.INTERRUPTION_FILTER_ALL,
                        prefs.getInt("xf", NotificationManager.INTERRUPTION_FILTER_ALL)));
                if (prefs.getBoolean("xw", false) && wr) {
                    Settings.System.putFloat(cr, "min_refresh_rate", prefs.getFloat("xmn", 0f));
                    Settings.System.putFloat(cr, "peak_refresh_rate", prefs.getFloat("xpk", 0f));
                    hzSel = null;
                    hzHint(0f);
                }
            } catch (Throwable e) { }
            prefs.edit().putBoolean("x", false).remove("xd").remove("xw").remove("xf").remove("xmn").remove("xpk").apply();
            final String gp = pkg;
            if (gp != null && !gp.isEmpty() && Shell.ready()) new Thread(() -> Shell.run("cmd game reset " + gp)).start();
            if (verbose) {
                // tile DND/refresh rate ikut kembali ke nilai awal sesi, jadi catatan "asli" boleh dihapus
                prefs.edit().remove("o_dnd").remove("o_hzmn").remove("o_hzpk").apply();
                toast("MODE X mati, setelan lama dipulihkan");
                refreshTiles();
            }
        }

        // ===== monitor mengambang =====
        void toggleMon() {
            if (monOn) { monOn = false; removeMon(); }
            else { monOn = true; addMon(); startTick(); }
            if (monPanel != null) monPanel.invalidate();
        }

        void saveMon() {
            prefs.edit().putInt("mm", monMask).putInt("mr", monRam).putInt("mx", monX).putInt("my", monY).apply();
        }

        void addMon() {
            if (mon != null) return;
            try {
                mon = new MonBar(this);
                monH = new MonHandle(this);
                int fl = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
                mlp = new WindowManager.LayoutParams(dp(60), dp(30), ot(), fl | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
                mlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                mlp.alpha = 0.8f; // Android 12+: sentuhan tembus ke game hanya bila alpha window <= 0,8
                cutout(mlp);
                hlp = new WindowManager.LayoutParams(dp(30), dp(30), ot(), fl, PixelFormat.TRANSLUCENT);
                hlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                cutout(hlp);
                relayoutMon(false);
                wm.addView(mon, mlp);
                wm.addView(monH, hlp);
                monTick = 0;
                h.removeCallbacks(monR);
                h.post(monR);
                if ((monMask & (M_GPU | M_FPS)) != 0 && !Shell.ready()) toast("GPU dan FPS butuh ADB nirkabel yang tersambung (tekan tombol status izin di Lobi)");
            } catch (Throwable e) { removeMon(); monOn = false; toast("Gagal menampilkan monitor"); }
        }

        void removeMon() {
            h.removeCallbacks(monR);
            if (mon != null) { try { wm.removeView(mon); } catch (Throwable e) { } mon = null; }
            if (monH != null) { try { wm.removeView(monH); } catch (Throwable e) { } monH = null; }
        }

        void relayoutMon(boolean update) {
            if (mon == null || mlp == null || hlp == null) return;
            int w = mon.contentW(), bh = mon.contentH();
            mlp.width = w; mlp.height = bh;
            mlp.x = monX; mlp.y = monY;
            hlp.width = bh; hlp.height = bh;
            hlp.x = monX - w / 2 - mon.gapPx() - bh / 2; hlp.y = monY;
            if (update) {
                try { wm.updateViewLayout(mon, mlp); } catch (Throwable e) { }
                try { wm.updateViewLayout(monH, hlp); } catch (Throwable e) { }
            }
            mon.invalidate();
        }

        int monTick = 0, fpsTick = 0;
        boolean diagDone = false;

        // jam dan FPS diperbarui tiap 1 detik
        final Runnable monR = new Runnable() {
            @Override public void run() {
                if (!monOn || mon == null) return;
                mon.invalidate();
                if ((monMask & M_FPS) != 0) {
                    boolean on = true;
                    try { on = ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive(); } catch (Throwable e) { }
                    // layar mati: tidak perlu membaca. Gagal beruntun: jarangkan jadi tiap 3 detik
                    if (on && (fpsMiss < 4 || (fpsTick++ % 3) == 0)) readFpsAsync();
                }
                if (!diagDone && ++monTick >= 12 && (((monMask & M_GPU) != 0 && sGpu < 0) || ((monMask & M_FPS) != 0 && sFps < 0))) {
                    diagDone = true;
                    runDiag();
                }
                h.postDelayed(this, 1000);
            }
        };

        // FPS game: dibaca dari SurfaceFlinger lewat ADB nirkabel. Tanpa itu tampil "—".
        int fpsMiss = 0;

        final int[] fpsHist = new int[3];
        int fpsHistN = 0;
        // rata-rata 3 pembacaan terakhir supaya angka tidak melompat-lompat
        int smoothFps(int v) {
            fpsHist[fpsHistN++ % 3] = v;
            int n = Math.min(fpsHistN, 3), sum = 0;
            for (int i = 0; i < n; i++) sum += fpsHist[i];
            return Math.round(sum / (float) n);
        }

        void readFpsAsync() {
            if (!Shell.ready() || pkg == null || pkg.isEmpty()) { sFps = -1; return; }
            if (fpsBusy) return;
            fpsBusy = true;
            try {
                fpsEx.execute(() -> {
                    try {
                        int v = readFps();
                        if (v > 0) { sFps = smoothFps(v); fpsMiss = 0; }
                        else if (++fpsMiss >= 4) sFps = -1; // bertahan di angka terakhir beberapa detik, bukan langsung "—"
                        if (fpsMiss == 10) toast("FPS tidak terbaca: pastikan game sedang berjalan di layar (bukan background)");
                    } catch (Throwable e) { if (++fpsMiss >= 4) sFps = -1; }
                    fpsBusy = false;
                });
            } catch (Throwable e) { fpsBusy = false; }
        }

        // Android 16: "--list" berformat "RequestedLayerState{hash NAMA parentId=...}". Ambil NAMA layer-nya saja.
        static String layerName(String ln) {
            ln = ln.trim();
            if (ln.startsWith("RequestedLayerState{")) {
                ln = ln.substring("RequestedLayerState{".length());
                if (ln.endsWith("}")) ln = ln.substring(0, ln.length() - 1);
                int cut = ln.indexOf(" parentId=");
                if (cut > 0) ln = ln.substring(0, cut);
                // Awalan hash ("47fd847 SurfaceView[...]") adalah BAGIAN dari nama layer; --latency butuh nama persis
            }
            return ln.trim();
        }

        // daftar layer milik game, urut dari yang paling mungkin: SurfaceView BLAST, SurfaceView, lainnya
        java.util.List<String> fpsCands() {
            java.util.List<String> l1 = new java.util.ArrayList<>(), l2 = new java.util.ArrayList<>(), l3 = new java.util.ArrayList<>();
            String out = Shell.runW("dumpsys SurfaceFlinger --list", 6000, 4000).out;
            for (String ln : out.split("\n")) {
                ln = ln.trim();
                if (ln.isEmpty() || !ln.contains(pkg)) continue;
                String nm = layerName(ln);
                if (nm.isEmpty() || nm.startsWith("Background for") || nm.startsWith("Bounds for") || nm.startsWith("ActivityRecord")) continue;
                if (nm.contains("SurfaceView[") && nm.contains("(BLAST)")) l1.add(nm);
                else if (nm.contains("SurfaceView[")) l2.add(nm);
                else l3.add(nm);
            }
            l1.addAll(l2); l1.addAll(l3);
            return l1;
        }

        // FPS satu layer dari riwayat waktu tampil (tidak bergantung pada jam perangkat)
        int fpsOf(String layer) {
            String out = Shell.runW("dumpsys SurfaceFlinger --latency '" + layer.replace("'", "") + "'", 6000, 4000).out;
            String[] ls = out.split("\n");
            if (ls.length < 4) return -1;
            long[] ts = new long[ls.length];
            int n = 0;
            for (int i = 1; i < ls.length; i++) {
                String[] c = ls[i].trim().split("\\s+");
                if (c.length < 3) continue;
                long t = -1;
                for (int col : new int[]{1, 2, 0}) {
                    try { t = Long.parseLong(c[col]); } catch (Exception e) { t = -1; }
                    if (t > 0 && t != Long.MAX_VALUE) break;
                    t = -1;
                }
                if (t > 0) ts[n++] = t;
            }
            if (n < 4) return -1;
            long mx = 0;
            for (int i = 0; i < n; i++) mx = Math.max(mx, ts[i]);
            long lo = Long.MAX_VALUE; int cnt = 0;
            for (int i = 0; i < n; i++) if (ts[i] >= mx - 1000000000L) { cnt++; lo = Math.min(lo, ts[i]); }
            if (cnt < 3 || mx <= lo) return -1;
            int fps = Math.round((cnt - 1) * 1e9f / (mx - lo));
            return fps > 0 && fps <= 244 ? fps : -1;
        }

        // --- FPS lewat TimeStats SurfaceFlinger (cadangan untuk Android 14+/16 saat --latency kosong) ---
        int fpsMode = 0;            // 0 = belum tahu, 1 = --latency jalan, 2 = TimeStats jalan
        boolean tsEnabled = false;
        int tsEmpty = 0;
        long tsLastT = 0;
        final java.util.HashMap<String, Long> tsLast = new java.util.HashMap<>();

        int readFpsTimeStats() {
            if (!tsEnabled) {
                Shell.run("dumpsys SurfaceFlinger --timestats -disable; dumpsys SurfaceFlinger --timestats -clear; dumpsys SurfaceFlinger --timestats -enable");
                tsEnabled = true;
            }
            String out = Shell.run("dumpsys SurfaceFlinger --timestats -dump | grep -E 'layerName|totalFrames'").out;
            long now = System.nanoTime();
            java.util.HashMap<String, Long> cur = new java.util.HashMap<>();
            String name = null;
            for (String ln : out.split("\n")) {
                ln = ln.trim();
                if (ln.startsWith("layerName")) {
                    int eq = ln.indexOf('=');
                    name = eq >= 0 ? ln.substring(eq + 1).trim() : null;
                } else if (name != null && ln.startsWith("totalFrames")) {
                    int eq = ln.indexOf('=');
                    if (eq >= 0 && name.contains(pkg)) {
                        try { cur.put(name, Long.parseLong(ln.substring(eq + 1).trim())); } catch (Exception e) { }
                    }
                    name = null;
                }
            }
            if (cur.isEmpty() && ++tsEmpty >= 5) { tsEnabled = false; tsEmpty = 0; } // layer belum tercatat: aktifkan ulang
            else if (!cur.isEmpty()) tsEmpty = 0;
            int fps = -1;
            if (tsLastT > 0 && now > tsLastT) {
                long best = 0;
                for (java.util.Map.Entry<String, Long> en : cur.entrySet()) {
                    Long prev = tsLast.get(en.getKey());
                    if (prev == null) continue;
                    long d = en.getValue() - prev;
                    if (d > best) best = d;      // layer yang paling aktif = layer render game
                }
                if (best > 0) {
                    int f = Math.round(best * 1e9f / (now - tsLastT));
                    if (f > 0 && f <= 244) fps = f;
                }
            }
            tsLast.clear(); tsLast.putAll(cur); tsLastT = now;
            return fps;
        }

        int readFps() {
            // TimeStats tidak dipakai lagi: totalFrames-nya menghitung ~4x lipat frame sebenarnya di perangkat uji (angka salah)
            int v = readFpsLatency();
            if (v > 0) { fpsMode = 1; return v; }
            return -1;
        }

        int readFpsLatency() {
            if (fpsLayer != null) {
                int v = fpsOf(fpsLayer);
                if (v > 0) return v;
                fpsLayer = null; // layer berganti, cari ulang
            }
            int tried = 0;
            for (String l : fpsCands()) {
                if (tried++ >= 3) break;
                // nama dicoba apa adanya, lalu tanpa akhiran "#id" (format nama berbeda antar versi Android)
                String bare = l.replaceAll("#\\d+$", "");
                int v = fpsOf(l);
                if (v > 0) { fpsLayer = l; return v; }
                if (!bare.equals(l)) {
                    v = fpsOf(bare);
                    if (v > 0) { fpsLayer = bare; return v; }
                }
            }
            return -1;
        }

        static final String[] GPU_PATHS = {
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage", "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_load",
            "/sys/kernel/gpu/gpu_busy", "/sys/class/misc/mali0/device/utilization", "/sys/devices/platform/mali/utilization",
            "/sys/class/kgsl/kgsl-3d0/gpubusy", "/sys/kernel/ged/hal/gpu_utilization", "/proc/mali/utilization",
            "/sys/class/devfreq/*mali*/load", "/sys/class/devfreq/*gpu*/load", "/sys/devices/platform/*mali*/utilization",
            "/sys/module/ged/parameters/gpu_loading"};
        // cadangan bila beban GPU tidak bisa dibaca (mis. MediaTek: jalur ged ditolak SELinux): frekuensi GPU saat ini
        static final String[] GPU_FREQ = {"/sys/class/devfreq/*mali*/cur_freq", "/sys/class/devfreq/*gpu*/cur_freq", "/sys/kernel/gpu/gpu_clock",
            "/sys/devices/platform/13000000.mali/devfreq/13000000.mali/cur_freq", "/sys/class/devfreq/13000000.mali/cur_freq"};

        int readGpu() {
            if (gpuPath == null && (gpuFail++ % 15) != 0) return -1;
            String[] cands;
            if (gpuPath != null) cands = new String[]{gpuPath};
            else {
                cands = new String[GPU_PATHS.length + GPU_FREQ.length];
                System.arraycopy(GPU_PATHS, 0, cands, 0, GPU_PATHS.length);
                System.arraycopy(GPU_FREQ, 0, cands, GPU_PATHS.length, GPU_FREQ.length);
            }
            for (String pth : cands) {
                boolean fq = pth.endsWith("/cur_freq") || pth.endsWith("/gpu_clock");
                String s = null;
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(pth))) { s = br.readLine(); } catch (Throwable e) { }
                if (s == null && Shell.ready()) {
                    Shell.R r = Shell.runQ("cat " + pth, 3000);
                    if (r.rc == 0) s = r.out;
                }
                if (s == null) continue;
                int v = -1;
                if (fq) {
                    long n = -1;
                    for (int i = 0; i < s.length(); i++) {
                        char ch = s.charAt(i);
                        if (ch >= '0' && ch <= '9') { n = 0; while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') { n = n * 10 + (s.charAt(i) - '0'); i++; } break; }
                    }
                    if (n <= 0) continue;
                    long mhz = n >= 1000000L ? n / 1000000L : (n >= 10000L ? n / 1000L : n); // Hz, kHz, atau MHz
                    gpuPath = pth; gpuFail = 0; gpuFreq = true; gpuNA = false;
                    return (int) Math.min(9999, mhz);
                }
                if (pth.endsWith("/gpubusy")) {
                    try {
                        String[] pr = s.trim().split("\\s+");
                        long bz = Long.parseLong(pr[0]), tt = Long.parseLong(pr[1]);
                        v = tt > 0 ? (int) (bz * 100 / tt) : 0;
                    } catch (Throwable e) { v = -1; }
                    if (v >= 0) { gpuPath = pth; gpuFail = 0; gpuFreq = false; gpuNA = false; return Math.min(100, v); }
                    continue;
                }
                for (int i = 0; i < s.length(); i++) {
                    char ch = s.charAt(i);
                    if (ch >= '0' && ch <= '9') { v = 0; while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') { v = v * 10 + (s.charAt(i) - '0'); i++; } break; }
                }
                if (v >= 0) { gpuPath = pth; gpuFail = 0; gpuFreq = false; gpuNA = false; return Math.min(100, v); }
            }
            gpuNA = Shell.ready(); // semua jalur dicoba dan gagal
            return -1;
        }

        // Diagnosa GPU/FPS: dijalankan sekali bila nilainya masih kosong. Laporan disalin ke clipboard
        // dan (bila ADB nirkabel tersambung) disimpan di Download/DragonRiff-diag.txt
        void runDiag() {
            final String gp = pkg == null ? "" : pkg;
            new Thread(() -> {
                StringBuilder sb = new StringBuilder();
                boolean sh = Shell.ready();
                String ver = "?";
                try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable e) { }
                sb.append("DragonRiff diagnosa GPU/FPS (v").append(ver).append(")\n");
                sb.append("Perangkat: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                    .append(" | board ").append(Build.BOARD).append(" | hw ").append(Build.HARDWARE)
                    .append(" | Android ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
                sb.append("Game: ").append(gp.isEmpty() ? "(kosong)" : gp).append(" | ADB nirkabel siap: ").append(sh).append("\n");
                sb.append("sGpu=").append(sGpu).append(" sFps=").append(sFps).append(" gpuPath=").append(gpuPath)
                    .append(" fpsLayer=").append(fpsLayer).append(" fpsMiss=").append(fpsMiss).append("\n");
                if (sh) {
                    try {
                        sb.append("\n== layer game ==\n");
                        String lst = Shell.run("dumpsys SurfaceFlinger --list 2>&1 | " + (gp.isEmpty() ? "head -n 15" : "grep -i '" + gp + "' | head -n 8")).out.trim();
                        sb.append(lst.isEmpty() ? "(tidak ada layer cocok)" : lst).append("\n");
                        java.util.List<String> cs = fpsCands();
                        sb.append("\n== kandidat layer (hasil parsing) ==\n");
                        for (String c1 : cs) sb.append(c1).append("\n");
                        int ti = 0;
                        for (String c1 : cs) {
                            if (ti++ >= 2) break;
                            String bare = c1.replaceAll("#\\d+$", "");
                            sb.append("\n== latency: ").append(c1).append(" ==\n");
                            sb.append(Shell.run("dumpsys SurfaceFlinger --latency '" + c1.replace("'", "") + "' 2>&1 | head -n 5").out.trim()).append("\n");
                            if (!bare.equals(c1)) {
                                sb.append("== latency tanpa #id: ").append(bare).append(" ==\n");
                                sb.append(Shell.run("dumpsys SurfaceFlinger --latency '" + bare.replace("'", "") + "' 2>&1 | head -n 5").out.trim()).append("\n");
                            }
                        }
                        sb.append("\n== timestats (fps cadangan) ==\n");
                        Shell.run("dumpsys SurfaceFlinger --timestats -disable; dumpsys SurfaceFlinger --timestats -clear; dumpsys SurfaceFlinger --timestats -enable");
                        try { Thread.sleep(3000); } catch (Throwable e) { }
                        sb.append(Shell.run("dumpsys SurfaceFlinger --timestats -dump 2>&1 | grep -i -B1 -A6 '" + gp + "' | head -n 30").out.trim()).append("\n");
                        sb.append("\n== timestats 2 sampel (jeda 4 dtk) ==\n");
                        String tsCmd = "dumpsys SurfaceFlinger --timestats -dump 2>&1 | grep -E 'layerName|totalFrames' | grep -A1 '" + gp + "' | head -n 12";
                        sb.append(Shell.run(tsCmd).out.trim()).append("\n--\n");
                        try { Thread.sleep(4000); } catch (Throwable e) { }
                        sb.append(Shell.run(tsCmd).out.trim()).append("\n");
                        sb.append("\n== frameNumber di dump SF ==\n");
                        String fnCmd = "dumpsys SurfaceFlinger 2>&1 | grep -i -E 'frameNumber|FrameNumber' | head -n 6";
                        sb.append(Shell.run(fnCmd).out.trim()).append("\n");
                        sb.append("\n== frontend (layer game) ==\n");
                        sb.append(Shell.run("dumpsys SurfaceFlinger --frontend 2>&1 | grep -i -A8 'SurfaceView\\[" + gp + "' | head -n 24").out.trim()).append("\n");
                        sb.append("\n== frametimeline ==\n");
                        sb.append(Shell.run("dumpsys SurfaceFlinger --frametimeline 2>&1 | grep -i '" + gp + "' | head -n 8").out.trim()).append("\n");
                        sb.append("\n== devfreq mali ==\n");
                        sb.append(Shell.run("ls -la /sys/class/devfreq/ /sys/class/devfreq/13000000.mali/ 2>&1 | head -n 30").out.trim()).append("\n");
                        sb.append(Shell.run("cat /sys/class/devfreq/13000000.mali/cur_freq /sys/class/devfreq/13000000.mali/available_frequencies 2>&1 | head -c 200").out.trim()).append("\n");
                        sb.append("\n== jalur GPU ==\n");
                        java.util.List<String> allp = new java.util.ArrayList<>(java.util.Arrays.asList(GPU_PATHS));
                        allp.addAll(java.util.Arrays.asList(GPU_FREQ));
                        for (String pth : allp) {
                            String o = Shell.run("cat " + pth + " 2>&1 | head -c 70").out.trim().replace("\n", " ");
                            sb.append(pth).append(" => ").append(o).append("\n");
                        }
                        sb.append("\n== isi folder ==\n");
                        sb.append(Shell.run("ls /sys/class/devfreq /sys/class/kgsl /sys/kernel/ged/hal /sys/kernel/gpu 2>&1 | head -n 40").out.trim()).append("\n");
                    } catch (Throwable e) { sb.append("galat: ").append(e).append("\n"); }
                } else {
                    sb.append("\nADB nirkabel belum tersambung, jadi GPU dan FPS memang tidak bisa dibaca.\n");
                }
                final String rep = sb.toString();
                boolean saved = false;
                if (sh) {
                    try {
                        String b64 = android.util.Base64.encodeToString(rep.getBytes("UTF-8"), android.util.Base64.NO_WRAP);
                        saved = Shell.run("mkdir -p /sdcard/Download; echo " + b64 + " | base64 -d > /sdcard/Download/DragonRiff-diag.txt").rc == 0;
                    } catch (Throwable e) { }
                }
                final boolean sv = saved;
                h.post(() -> {
                    try {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("DragonRiff diagnosa", rep));
                    } catch (Throwable e) { }
                    toast("Diagnosa GPU/FPS disalin ke clipboard" + (sv ? " dan disimpan di Download/DragonRiff-diag.txt" : "") + ". Tempel ke chat");
                });
            }).start();
        }

        // ----- batang monitor -----
        class MonBar extends View {
            // Semua digambar dalam "satuan acuan" (tinggi batang = 40), diukur dari screenshot acuan,
            // lalu diskalakan ke layar: tinggi batang = 5,56% dari sisi pendek layar.
            static final float RH = 40f, FS = 17f, ICW = 25f, GAP_IT = 6f, GAP_BT = 7f, PAD_L = 12f, PAD_R = 8f;
            static final int COL = 0xFFE9DAD0, DARK = 0xFF4B3A2E;
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final RectF rf = new RectF();
            final int[] ids = {M_CPU, M_GPU, M_RAM, M_BAT, M_TEMP, M_PING, M_FPS, M_CLK};
            final java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm:ss", Locale.US);
            final Typeface tf = Typeface.create("sans-serif-condensed", Typeface.BOLD);

            MonBar(Context c) { super(c); p.setTypeface(tf); }

            float u() { int[] sz = scr(); return Math.min(sz[0], sz[1]) * 0.0556f / RH; }

            String tmpl(int id) {
                switch (id) {
                    case M_TEMP: return "99 °C";
                    case M_GPU: return gpuFreq ? "1200 MHz" : "100 %";
                    case M_FPS: return "120";
                    case M_CLK: return "88:88:88";
                    case M_PING: return "999 ms";
                    default: return "100 %";
                }
            }

            String val(int id) {
                switch (id) {
                    case M_CPU: return sCpu >= 0 ? sCpu + " %" : "— %";
                    case M_GPU: return sGpu >= 0 ? sGpu + (gpuFreq ? " MHz" : " %") : (gpuNA ? "N/A" : (gpuFreq ? "— MHz" : "— %"));
                    case M_RAM: return (monRam == 0 ? sRam : 100 - sRam) + " %";
                    case M_BAT: return sBat + " %";
                    case M_TEMP: return Math.round(sTemp) + " °C";
                    case M_PING: return sPing > 0 ? sPing + " ms" : "— ms";
                    case M_FPS: return sFps > 0 ? String.valueOf(sFps) : "—";
                    default: return sdf.format(new java.util.Date());
                }
            }

            // lebar alami dalam satuan acuan
            float natW() {
                p.setTypeface(tf); p.setTextSize(FS);
                float w = PAD_L + PAD_R; int n = 0;
                for (int id : ids) if ((monMask & id) != 0) { w += ICW + GAP_IT + p.measureText(tmpl(id)); n++; }
                if (n > 1) w += GAP_BT * (n - 1);
                return Math.max(w, 60f);
            }

            float k() { return Math.min(1f, (scr()[0] - dp(48)) / (natW() * u())); }
            int contentW() { return Math.max(dp(20), Math.round(natW() * u() * k())); }
            int contentH() { return Math.max(dp(14), Math.round(RH * u() * k())); }
            int gapPx() { return Math.max(1, Math.round(GAP_BT * u() * k())); }

            void ctext(Canvas c, String t, float cx, float cy, float size, int col) {
                p.setStyle(Paint.Style.FILL); p.setColor(col); p.setTextSize(size); p.setTextAlign(Paint.Align.CENTER);
                c.drawText(t, cx, cy + size * 0.36f, p);
            }

            // ikon digambar di kisi 24x24 meniru acuan
            void icon(Canvas c, int id, float cx, float cy, float sz) {
                float u = sz / 24f;
                c.save(); c.translate(cx - sz / 2f, cy - sz / 2f); c.scale(u, u);
                p.setTypeface(tf);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.7f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(COL);
                switch (id) {
                    case M_CPU:
                        p.setPathEffect(new DashPathEffect(new float[]{2.4f, 2.1f}, 0));
                        p.setStrokeWidth(2.1f);
                        rf.set(1.5f, 1.5f, 22.5f, 22.5f); c.drawRoundRect(rf, 3, 3, p);
                        p.setPathEffect(null); p.setStrokeWidth(1.6f);
                        rf.set(6, 6, 18, 18); c.drawRoundRect(rf, 1.6f, 1.6f, p);
                        ctext(c, "CPU", 12, 12, 6.3f, COL);
                        break;
                    case M_GPU:
                        rf.set(1.5f, 5.5f, 22.5f, 18.5f); c.drawRoundRect(rf, 2, 2, p);
                        c.drawCircle(12, 12, 3.6f, p);
                        c.drawLine(5, 18.5f, 5, 21.5f, p);
                        break;
                    case M_RAM:
                        p.setStyle(Paint.Style.FILL);
                        rf.set(1.5f, 6.8f, 22.5f, 17.6f); c.drawRoundRect(rf, 2, 2, p);
                        for (int q = 0; q < 6; q++) {
                            float x0 = 3.2f + q * 3.55f;
                            rf.set(x0, 4f, x0 + 2.2f, 6.9f); c.drawRect(rf, p);
                            rf.set(x0, 17.5f, x0 + 2.2f, 20.4f); c.drawRect(rf, p);
                        }
                        ctext(c, "RAM", 12, 12.2f, 6.3f, DARK);
                        break;
                    case M_BAT: {
                        p.setStyle(Paint.Style.FILL);
                        rf.set(9.2f, 0.8f, 14.8f, 3.2f); c.drawRect(rf, p);
                        p.setStyle(Paint.Style.STROKE);
                        rf.set(5.5f, 3.2f, 18.5f, 23); c.drawRoundRect(rf, 2.4f, 2.4f, p);
                        p.setStyle(Paint.Style.FILL);
                        float lv = Math.max(0.05f, Math.min(100, sBat) / 100f);
                        rf.set(7.9f, 21.1f - 15.4f * lv, 16.1f, 21.1f); c.drawRect(rf, p);
                        break;
                    }
                    case M_TEMP:
                        rf.set(9.2f, 1.5f, 14.8f, 15.5f); c.drawRoundRect(rf, 2.8f, 2.8f, p);
                        c.drawCircle(12, 18.8f, 4.3f, p);
                        p.setStyle(Paint.Style.FILL);
                        rf.set(10.9f, 9f, 13.1f, 17f); c.drawRect(rf, p);
                        c.drawCircle(12, 18.8f, 2.5f, p);
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f);
                        for (int q = 0; q < 4; q++) c.drawLine(17.2f, 3.6f + q * 3f, 20.4f, 3.6f + q * 3f, p);
                        break;
                    case M_PING:
                        c.drawLine(6, 19, 6, 15, p); c.drawLine(12, 19, 12, 10, p); c.drawLine(18, 19, 18, 5, p);
                        break;
                    case M_FPS:
                        p.setStrokeWidth(1.4f);
                        rf.set(1.5f, 1.5f, 15.5f, 15.5f); c.drawRoundRect(rf, 1.5f, 1.5f, p);
                        rf.set(4.5f, 4.5f, 18.5f, 18.5f); c.drawRoundRect(rf, 1.5f, 1.5f, p);
                        p.setStyle(Paint.Style.FILL);
                        rf.set(7.5f, 7.5f, 22.5f, 22.5f); c.drawRoundRect(rf, 1.8f, 1.8f, p);
                        ctext(c, "FPS", 15, 15.2f, 5.8f, DARK);
                        break;
                    default:
                        c.drawCircle(12, 12, 10, p);
                        c.drawLine(12, 12, 12, 6, p); c.drawLine(12, 12, 15.8f, 13.8f, p);
                }
                c.restore();
            }

            @Override protected void onDraw(Canvas c) {
                float nw = natW();
                c.scale(getWidth() / nw, getWidth() / nw);
                p.setTypeface(tf);
                rf.set(0, 0, nw, RH);
                p.setStyle(Paint.Style.FILL); p.setColor(0x69000000); c.drawRoundRect(rf, 9, 9, p);
                float x = PAD_L;
                for (int id : ids) {
                    if ((monMask & id) == 0) continue;
                    icon(c, id, x + ICW / 2f, RH / 2f, 23f);
                    x += ICW + GAP_IT;
                    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.LEFT); p.setTextSize(FS);
                    int col = COL;
                    if (id == M_TEMP) col = sTemp >= 44 ? 0xFFFF7A8A : sTemp >= 40 ? 0xFFFFC857 : col;
                    else if ((id == M_CPU && sCpu >= 90) || (id == M_GPU && !gpuFreq && sGpu >= 90)) col = 0xFFFF7A8A;
                    else if (id == M_BAT && sBat <= 15) col = 0xFFFF7A8A;
                    p.setColor(col);
                    c.drawText(val(id), x, RH / 2f + FS * 0.36f, p);
                    x += p.measureText(tmpl(id)) + GAP_BT;
                }
            }
        }

        // ----- gagang geser monitor -----
        class MonHandle extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final RectF rf = new RectF();
            float sx, sy;
            int bx, by;

            MonHandle(Context c) { super(c); }

            // gagang meniru acuan: persegi merah bata bertepi merah muda, ikon empat panah putih berkepala segitiga
            @Override protected void onDraw(Canvas c) {
                float k = getWidth() / 40f;
                c.scale(k, k);
                rf.set(1, 1, 39, 39);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF9C3D27); c.drawRoundRect(rf, 9, 9, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0xFFE8AA9B); c.drawRoundRect(rf, 9, 9, p);
                p.setColor(0xFFFFFAF7); p.setStrokeWidth(2.2f); p.setStrokeCap(Paint.Cap.ROUND);
                float cx = 20, cy = 20, r = 12, hd = 5;
                c.drawLine(cx - r, cy, cx + r, cy, p); c.drawLine(cx, cy - r, cx, cy + r, p);
                p.setStyle(Paint.Style.FILL);
                arrowHead(c, cx + r, cy, 1, 0, hd); arrowHead(c, cx - r, cy, -1, 0, hd);
                arrowHead(c, cx, cy - r, 0, -1, hd); arrowHead(c, cx, cy + r, 0, 1, hd);
            }

            final Path ah = new Path();
            void arrowHead(Canvas c, float tx, float ty, float dx, float dy, float L) {
                float px = -dy, py = dx;
                ah.reset();
                ah.moveTo(tx + dx * 1.2f, ty + dy * 1.2f);
                ah.lineTo(tx - dx * L + px * L * 0.8f, ty - dy * L + py * L * 0.8f);
                ah.lineTo(tx - dx * L - px * L * 0.8f, ty - dy * L - py * L * 0.8f);
                ah.close();
                c.drawPath(ah, p);
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { sx = e.getRawX(); sy = e.getRawY(); bx = monX; by = monY; return true; }
                if (a == MotionEvent.ACTION_MOVE) {
                    int[] s = scr();
                    int w = mon == null ? dp(100) : mon.contentW();
                    int nx = bx + Math.round(e.getRawX() - sx), ny = by + Math.round(e.getRawY() - sy);
                    int bh = mon == null ? dp(30) : mon.contentH();
                    monX = Math.max(-s[0] / 2 + w / 2 + bh + dp(8), Math.min(s[0] / 2 - w / 2 - dp(4), nx));
                    monY = Math.max(0, Math.min(s[1] - bh, ny));
                    relayoutMon(true);
                    return true;
                }
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { saveMon(); return true; }
                return true;
            }
        }

        // ----- panel pengaturan monitor -----
        static final float MW = 300f, MH = 310f;
        static final String[] MROW_LB = {"Penggunaan CPU", "Penggunaan GPU", "RAM", "Level Baterai", "Suhu Baterai", "Frame Rate (FPS)", "Jam", "Ping"};
        static final int[] MROW_ID = {M_CPU, M_GPU, M_RAM, M_BAT, M_TEMP, M_FPS, M_CLK, M_PING};

        void openMonEditor() {
            closePanel();
            h.postDelayed(this::showMonEditor, 380);
        }

        void showMonEditor() {
            if (monPanel != null) return;
            removeEditor();
            try {
                monPanel = new MonPanel(this);
                int[] s = scr();
                float sc = Math.min(1f, Math.min((s[0] - dp(16)) / (MW * dn), (s[1] - dp(16)) / (MH * dn)));
                int wpx = Math.round(MW * dn * sc), hpx = Math.round(MH * dn * sc);
                plp = new WindowManager.LayoutParams(wpx, hpx, ot(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT);
                plp.gravity = Gravity.TOP | Gravity.START;
                cutout(plp);
                if (s[0] > s[1]) { plp.x = dp(12); plp.y = (s[1] - hpx) / 2; }
                else { plp.x = (s[0] - wpx) / 2; plp.y = s[1] - hpx - dp(40); }
                wm.addView(monPanel, plp);
                if (trig != null) trig.setAlpha(0.5f);
            } catch (Throwable e) {
                monPanel = null;
                toast("Gagal membuka editor monitor");
            }
        }

        void removeMonEditor() {
            if (monPanel == null) return;
            saveMon();
            try { wm.removeView(monPanel); } catch (Throwable e) { }
            monPanel = null;
            fade();
        }

        class MonPanel extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path pa = new Path();
            final RectF rf = new RectF();

            MonPanel(Context c) { super(c); }

            float sc() { return getWidth() / (MW * dn); }

            void txt(Canvas c, String s, float x, float y, float size, int col, boolean bold, Paint.Align al) {
                p.setStyle(Paint.Style.FILL); p.setColor(col); p.setTextSize(size); p.setTextAlign(al);
                p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                c.drawText(s, x, y, p);
            }

            // saklar blok bersudut potong dengan tiga lampu miring (sama persis dengan saklar editor crosshair)
            void sw(Canvas c, float x, float y, boolean on) {
                float w = 48, hh = 22, cut = 6;
                pa.reset();
                pa.moveTo(x + cut, y); pa.lineTo(x + w, y); pa.lineTo(x + w, y + hh - cut); pa.lineTo(x + w - cut, y + hh);
                pa.lineTo(x, y + hh); pa.lineTo(x, y + cut); pa.close();
                p.setStyle(Paint.Style.FILL); p.setColor(on ? 0xFF3A0C10 : 0xFF202026); c.drawPath(pa, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(on ? 0xFFE81E25 : 0x66FFFFFF); c.drawPath(pa, p);
                for (int i = 0; i < 3; i++) {
                    float lx = on ? x + 5 + i * 5 : x + 31 + i * 5;
                    pa.reset(); pa.moveTo(lx + 2.5f, y + 5); pa.lineTo(lx + 5, y + 5); pa.lineTo(lx + 2.5f, y + 17); pa.lineTo(lx, y + 17); pa.close();
                    p.setStyle(Paint.Style.FILL); p.setColor(on ? (i == 2 ? 0xFFFFFFFF : 0xFFE81E25) : 0xFF4A4A54); c.drawPath(pa, p);
                }
                txt(c, on ? "ON" : "OFF", on ? x + 33 : x + 14, y + 15.4f, 8.5f, on ? 0xFFFFFFFF : 0xFF8A8D99, true, Paint.Align.CENTER);
            }

            @Override protected void onDraw(Canvas c) {
                float s = sc() * dn;
                c.scale(s, s);
                p.setStrokeCap(Paint.Cap.ROUND);
                rf.set(0.5f, 0.5f, MW - 0.5f, MH - 0.5f);
                p.setStyle(Paint.Style.FILL); p.setColor(0xF0141418); c.drawRoundRect(rf, 14, 14, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(0x33FFFFFF); c.drawRoundRect(rf, 14, 14, p);
                txt(c, "Monitor", 18, 36, 20, 0xFFFFFFFF, true, Paint.Align.LEFT);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setColor(0xFFB8BCC8);
                c.drawLine(206, 19, 218, 31, p); c.drawLine(218, 19, 206, 31, p);
                sw(c, 236, 14, monOn);
                for (int i = 0; i < 8; i++) {
                    float top = 56 + i * 30, cy = top + 15;
                    int id = MROW_ID[i];
                    txt(c, MROW_LB[i], 18, cy + 4.5f, 13, 0xFFFFFFFF, true, Paint.Align.LEFT);
                    if (id == M_RAM) {
                        rf.set(104, cy - 11, 224, cy + 11);
                        p.setStyle(Paint.Style.FILL); p.setColor(0xFF26262C); c.drawRoundRect(rf, 6, 6, p);
                        rf.set(monRam == 0 ? 104 : 164, cy - 11, monRam == 0 ? 164 : 224, cy + 11);
                        p.setColor(0xFFE81E25); c.drawRoundRect(rf, 6, 6, p);
                        txt(c, "Terpakai", 134, cy + 3.8f, 10.5f, 0xFFFFFFFF, true, Paint.Align.CENTER);
                        txt(c, "Tersedia", 194, cy + 3.8f, 10.5f, 0xFFFFFFFF, true, Paint.Align.CENTER);
                    }
                    sw(c, 236, cy - 11, (monMask & id) != 0);
                }
                String hint = Shell.ready() ? "FPS dan GPU dibaca lewat izin shell (ADB nirkabel)" : "FPS dan GPU butuh ADB nirkabel";
                txt(c, hint, MW / 2f, MH - 8, 9, 0x77FFFFFF, false, Paint.Align.CENTER);
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_OUTSIDE) { removeMonEditor(); return true; }
                if (a != MotionEvent.ACTION_DOWN) return true;
                float s = sc() * dn;
                float x = e.getX() / s, y = e.getY() / s;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (Math.hypot(x - 212, y - 25) <= 17) { removeMonEditor(); return true; }
                if (x >= 230 && y >= 8 && y <= 42) { toggleMon(); invalidate(); return true; }
                if (y >= 56 && y < 56 + 8 * 30) {
                    int i = (int) ((y - 56) / 30);
                    int id = MROW_ID[i];
                    if (id == M_RAM && x >= 104 && x <= 224) { monRam = x < 164 ? 0 : 1; }
                    else {
                        monMask ^= id;
                        if (id == M_FPS) { fpsLayer = null; sFps = -1; fpsMode = 0; tsEnabled = false; tsLastT = 0; tsLast.clear(); fpsHistN = 0; }
                        if (id == M_GPU && (monMask & M_GPU) != 0) { gpuFail = 0; sGpu = -1; gpuNA = false; }
                        if (monOn && mon != null) { relayoutMon(true); if (id == M_PING || id == M_GPU) startTick(); }
                    }
                    if (mon != null) mon.invalidate();
                    saveMon();
                    invalidate();
                }
                return true;
            }
        }

        // ===== crosshair =====
        static final float XW = 330f, XHT = 292f; // ukuran editor (dp)

        void openXhEditor() {
            closePanel();
            h.postDelayed(this::showEditor, 380);
        }

        void ensureCross() {
            if (crossStyle == 0) return;
            if (cross == null) {
                cross = new CrossView(this);
                clp = new WindowManager.LayoutParams(dp(116), dp(116), ot(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
                clp.gravity = Gravity.CENTER;
                clp.alpha = 0.8f; // Android 12+: sentuhan tembus ke game hanya bila alpha window <= 0,8
                cutout(clp);
                clp.x = xhX; clp.y = xhY;
                try { wm.addView(cross, clp); } catch (Throwable e) { cross = null; crossStyle = 0; toast("Gagal menampilkan crosshair"); }
            } else {
                clp.x = xhX; clp.y = xhY;
                try { wm.updateViewLayout(cross, clp); } catch (Throwable e) { }
                cross.invalidate();
            }
        }

        void removeCross() {
            crossStyle = 0;
            if (cross != null) { try { wm.removeView(cross); } catch (Throwable e) { } cross = null; }
        }

        void saveCross() {
            prefs.edit().putInt("xhs", xhShape).putInt("xhx", xhX).putInt("xhy", xhY)
                .putInt("xhz", xhSize).putInt("xha", xhAlpha).putInt("xht", xhThick).putInt("xhc2", crossCol).apply();
        }

        // bentuk crosshair: u = ukuran satuan (piksel per "dp" desain). Warna dan lebar garis diatur pemanggil.
        void shapeDraw(Canvas c, int s, float cx, float cy, float u, Paint p, boolean outline) {
            float o = outline ? 0.25f : 0f;
            p.setStyle(Paint.Style.STROKE);
            switch (s) {
                case 1:
                    c.drawLine(cx - 11 * u, cy, cx + 11 * u, cy, p);
                    c.drawLine(cx, cy - 11 * u, cx, cy + 11 * u, p);
                    break;
                case 2:
                    c.drawLine(cx - 11 * u, cy, cx - 4 * u, cy, p); c.drawLine(cx + 4 * u, cy, cx + 11 * u, cy, p);
                    c.drawLine(cx, cy - 11 * u, cx, cy - 4 * u, p); c.drawLine(cx, cy + 4 * u, cx, cy + 11 * u, p);
                    p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, (1.3f + o) * u, p);
                    break;
                case 3:
                    c.drawLine(cx - 12 * u, cy, cx - 3 * u, cy, p); c.drawLine(cx + 3 * u, cy, cx + 12 * u, cy, p);
                    c.drawLine(cx, cy + 3 * u, cx, cy + 9 * u, p);
                    p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, (1.1f + o) * u, p);
                    break;
                case 4:
                    p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, (2.6f + o) * u, p);
                    break;
                default:
                    c.drawCircle(cx, cy, 7 * u, p);
                    c.drawLine(cx - 12 * u, cy, cx - 4 * u, cy, p); c.drawLine(cx + 4 * u, cy, cx + 12 * u, cy, p);
                    c.drawLine(cx, cy - 12 * u, cx, cy - 4 * u, p); c.drawLine(cx, cy + 4 * u, cx, cy + 12 * u, p);
                    p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, (1.2f + o) * u, p);
            }
        }

        class CrossView extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            CrossView(Context c) { super(c); }

            @Override protected void onDraw(Canvas c) {
                if (crossStyle == 0) return;
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float u = dn * xhSize / 100f;
                int al = Math.round(255f * xhAlpha / 100f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(((al * 3 / 5) << 24));
                float core = u * 1.7f * xhThick / 100f;
                p.setStrokeWidth(core + u * 0.55f);
                shapeDraw(c, crossStyle, cx, cy, u, p, true);
                p.setColor((XH_COL[crossCol] & 0x00FFFFFF) | (al << 24));
                p.setStrokeWidth(core);
                shapeDraw(c, crossStyle, cx, cy, u, p, false);
            }
        }

        // ===== editor crosshair =====
        void showEditor() {
            if (xhPanel != null) return;
            removeMonEditor();
            try {
                if (crossStyle == 0) { crossStyle = xhShape; ensureCross(); }
                xhPanel = new XhPanel(this);
                int[] s = scr();
                float sc = Math.min(1f, Math.min((s[0] - dp(16)) / (XW * dn), (s[1] - dp(16)) / (XHT * dn)));
                int wpx = Math.round(XW * dn * sc), hpx = Math.round(XHT * dn * sc);
                xlp = new WindowManager.LayoutParams(wpx, hpx, ot(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT);
                xlp.gravity = Gravity.TOP | Gravity.START;
                cutout(xlp);
                if (s[0] > s[1]) { xlp.x = s[0] - wpx - dp(12); xlp.y = (s[1] - hpx) / 2; }
                else { xlp.x = (s[0] - wpx) / 2; xlp.y = s[1] - hpx - dp(40); }
                wm.addView(xhPanel, xlp);
                if (trig != null) trig.setAlpha(0.5f);
            } catch (Throwable e) {
                xhPanel = null;
                toast("Gagal membuka editor crosshair");
            }
        }

        void removeEditor() {
            removeMonEditor();
            if (xhPanel == null) return;
            saveCross();
            try { wm.removeView(xhPanel); } catch (Throwable e) { }
            xhPanel = null;
            fade();
        }

        void xhSetShape(int s) {
            xhShape = s; crossStyle = s; ensureCross(); saveCross();
        }

        void xhToggle() {
            if (crossStyle > 0) removeCross(); else { crossStyle = xhShape; ensureCross(); }
            saveCross();
        }

        void xhNudge(int dir, int step) {
            int[] s = scr();
            int mx = s[0] / 2, my = s[1] / 2;
            if (dir == 0) xhY -= step; else if (dir == 1) xhX += step; else if (dir == 2) xhY += step; else xhX -= step;
            xhX = Math.max(-mx, Math.min(mx, xhX)); xhY = Math.max(-my, Math.min(my, xhY));
            if (crossStyle > 0) ensureCross();
        }

        class XhPanel extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path pa = new Path();
            final RectF rf = new RectF();
            // kontrol yang sedang ditekan: 0 tidak ada, 1 ukuran, 2 transparansi, 3 panah, 4 tengah, 5 tombol lain
            int act = 0, arrow = -1;
            long t0 = 0;
            final Runnable rep = new Runnable() {
                @Override public void run() {
                    if (act != 3) return;
                    long dt = System.currentTimeMillis() - t0;
                    int base = Math.max(1, Math.round(dn * 0.5f));
                    xhNudge(arrow, base * (dt > 2000 ? 6 : dt > 1000 ? 3 : 1));
                    invalidate();
                    h.postDelayed(this, 40);
                }
            };

            Bitmap xMark;
            float titleAnim = 0;

            XhPanel(Context c) {
                super(c);
                try { xMark = BitmapFactory.decodeResource(getResources(), R.drawable.dr_mark); } catch (Throwable e) { xMark = null; }
            }

            // bentuk bersudut potong (chamfer), gaya DragonRiff
            void cham(float l, float t, float r, float b, float cut) {
                pa.reset();
                pa.moveTo(l + cut, t); pa.lineTo(r, t); pa.lineTo(r, b - cut); pa.lineTo(r - cut, b);
                pa.lineTo(l, b); pa.lineTo(l, t + cut); pa.close();
            }

            void label(Canvas c, String t, float x, float y) {
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFE81E25); c.drawRect(x, y - 7, x + 2, y + 1, p);
                p.setLetterSpacing(0.12f);
                txt(c, t, x + 6, y, 8, 0xFF9EA3B2, true, Paint.Align.LEFT);
                p.setLetterSpacing(0f);
            }

            float sc() { return getWidth() / (XW * dn); }

            void txt(Canvas c, String s, float x, float y, float size, int col, boolean bold, Paint.Align al) {
                p.setStyle(Paint.Style.FILL); p.setColor(col); p.setTextSize(size); p.setTextAlign(al);
                p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                c.drawText(s, x, y, p);
            }

            void tri(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, boolean on) {
                pa.reset(); pa.moveTo(x1, y1); pa.lineTo(x2, y2); pa.lineTo(x3, y3); pa.close();
                p.setStyle(Paint.Style.FILL); p.setColor(on ? 0xFFFF6A6A : 0xFFE81E25);
                c.drawPath(pa, p);
            }

            // tata letak (satuan dp desain): bentuk di kiri, pad di tengah, slider ukuran di kanan,
            // alpha/tebal di bawah pad, warna di baris paling bawah. Tidak ada elemen yang saling menimpa.
            static final float PX = 200, PY = 128;

            float shapeY(int i) { return 74 + (i - 1) * 34; }

            @Override protected void onDraw(Canvas c) {
                float s = sc() * dn;
                c.scale(s, s);
                final int RED = 0xFFE81E25;
                p.setStrokeCap(Paint.Cap.ROUND);
                // latar sepenuhnya pekat supaya tidak ada yang tembus ke belakang
                cham(0.5f, 0.5f, XW - 0.5f, XHT - 0.5f, 16);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 0, 0, XHT, 0xFF1A1A22, 0xFF0B0B0F, Shader.TileMode.CLAMP));
                c.drawPath(pa, p); p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0xCCE81E25); c.drawPath(pa, p);
                // header
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF2A0F13); rf.set(1.5f, 1.5f, XW - 1.5f, 42); c.drawRect(rf, p);
                p.setColor(RED); rf.set(20, 0, 150, 2.4f); c.drawRect(rf, p);
                float tx0 = 16;
                if (xMark != null) {
                    float mh = 32, mw = mh * xMark.getWidth() / xMark.getHeight();
                    p.setFilterBitmap(true); p.setColor(0xFFFFFFFF);
                    c.drawBitmap(xMark, null, new RectF(10, 5, 10 + mw, 5 + mh), p);
                    tx0 = 16 + mw;
                }
                p.setLetterSpacing(0.14f);
                txt(c, "CROSSHAIR", tx0, 26, 13, 0xFFFFFFFF, true, Paint.Align.LEFT);
                p.setLetterSpacing(0f);
                // tutup
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setColor(0xFFB8BCC8);
                c.drawLine(240, 16, 252, 28, p); c.drawLine(252, 16, 240, 28, p);
                // saklar
                boolean on = crossStyle > 0;
                cham(266, 11, 314, 33, 6);
                p.setStyle(Paint.Style.FILL); p.setColor(on ? 0xFF3A0C10 : 0xFF202026); c.drawPath(pa, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(on ? RED : 0x66FFFFFF); c.drawPath(pa, p);
                for (int i = 0; i < 3; i++) {
                    float lx = on ? 271 + i * 5 : 297 + i * 5;
                    pa.reset(); pa.moveTo(lx + 2.5f, 16); pa.lineTo(lx + 5, 16); pa.lineTo(lx + 2.5f, 28); pa.lineTo(lx, 28); pa.close();
                    p.setStyle(Paint.Style.FILL); p.setColor(on ? (i == 2 ? 0xFFFFFFFF : RED) : 0xFF4A4A54); c.drawPath(pa, p);
                }
                txt(c, on ? "ON" : "OFF", on ? 299 : 280, 26.4f, 8.5f, on ? 0xFFFFFFFF : 0xFF8A8D99, true, Paint.Align.CENTER);
                // bentuk (kolom kiri)
                label(c, "BENTUK", 14, 56);
                for (int i = 1; i <= 5; i++) {
                    float cy = shapeY(i);
                    boolean sel = on && crossStyle == i;
                    cham(14, cy - 14, 54, cy + 14, 7);
                    p.setStyle(Paint.Style.FILL); p.setColor(sel ? 0xFF4A1217 : 0xFF1F1F26); c.drawPath(pa, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sel ? 1.8f : 1f); p.setColor(sel ? RED : 0x44FFFFFF); c.drawPath(pa, p);
                    p.setStrokeWidth(1.4f); p.setColor(sel ? 0xFFFF5A5A : 0xFFE6E8EE);
                    shapeDraw(c, i, 34, cy, 0.8f, p, false);
                }
                // pad posisi
                label(c, "POSISI", 70, 56);
                txt(c, "X " + Math.round(xhX / dn), 70, 70, 8.5f, 0xDDFFFFFF, true, Paint.Align.LEFT);
                txt(c, "Y " + Math.round(xhY / dn), 70, 82, 8.5f, 0xDDFFFFFF, true, Paint.Align.LEFT);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0x66E81E25); c.drawCircle(PX, PY, 60, p);
                p.setStrokeWidth(1f); p.setColor(0x33FFFFFF); c.drawCircle(PX, PY, 64, p);
                for (int q = 0; q < 24; q++) {
                    double ang = q * Math.PI / 12;
                    float r1 = 64, r2 = (q % 6 == 0) ? 69 : 66.5f;
                    p.setColor(q % 6 == 0 ? 0xAAE81E25 : 0x44FFFFFF);
                    c.drawLine(PX + (float) Math.cos(ang) * r1, PY + (float) Math.sin(ang) * r1, PX + (float) Math.cos(ang) * r2, PY + (float) Math.sin(ang) * r2, p);
                }
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF0E0E12); c.drawCircle(PX, PY, 22, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0x88E81E25); c.drawCircle(PX, PY, 22, p);
                tri(c, PX, PY - 54, PX - 16, PY - 28, PX + 16, PY - 28, act == 3 && arrow == 0);
                tri(c, PX + 54, PY, PX + 28, PY - 16, PX + 28, PY + 16, act == 3 && arrow == 1);
                tri(c, PX, PY + 54, PX - 16, PY + 28, PX + 16, PY + 28, act == 3 && arrow == 2);
                tri(c, PX - 54, PY, PX - 28, PY - 16, PX - 28, PY + 16, act == 3 && arrow == 3);
                txt(c, "RESET", PX, PY + 3, 7.5f, act == 4 ? 0xFFFF8A8A : RED, true, Paint.Align.CENTER);
                // ukuran (kolom kanan)
                txt(c, "SIZE", 296, 56, 8, 0xFF9EA3B2, true, Paint.Align.CENTER);
                txt(c, xhSize + "%", 296, 68, 9, 0xFFFFFFFF, true, Paint.Align.CENTER);
                float ty = SZ_BOT - (xhSize - 50) / 150f * (SZ_BOT - SZ_TOP);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(0x33FFFFFF); c.drawLine(296, SZ_TOP, 296, SZ_BOT, p);
                p.setColor(RED); c.drawLine(296, ty, 296, SZ_BOT, p);
                diamond(c, 296, ty, act == 1);
                // alpha dan tebal (di bawah pad)
                txt(c, "ALPHA " + xhAlpha + "%", 88, 216, 8.5f, 0xFFFFFFFF, true, Paint.Align.LEFT);
                txt(c, "TEBAL " + xhThick + "%", 192, 216, 8.5f, 0xFFFFFFFF, true, Paint.Align.LEFT);
                float tx = 88 + (xhAlpha - 10) / 90f * 88f;
                float tz = 192 + (xhThick - 50) / 250f * 84f;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(0x33FFFFFF);
                c.drawLine(88, 230, 176, 230, p); c.drawLine(192, 230, 276, 230, p);
                p.setColor(RED); c.drawLine(88, 230, tx, 230, p); c.drawLine(192, 230, tz, 230, p);
                diamond(c, tx, 230, act == 2);
                diamond(c, tz, 230, act == 6);
                // warna (baris paling bawah)
                label(c, "WARNA", 14, 252);
                for (int i = 0; i < XH_COL.length; i++) {
                    float cx = 76 + i * 44;
                    cham(cx - 15, 258, cx + 15, 282, 6);
                    p.setStyle(Paint.Style.FILL); p.setColor(XH_COL[i]); c.drawPath(pa, p);
                    if (i == crossCol) {
                        cham(cx - 18, 255, cx + 18, 285, 8);
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0xFFFFFFFF); c.drawPath(pa, p);
                    }
                }
            }

            static final float SZ_TOP = 88, SZ_BOT = 196;

            void diamond(Canvas c, float cx, float cy, boolean hot) {
                pa.reset(); pa.moveTo(cx, cy - 7); pa.lineTo(cx + 5.5f, cy); pa.lineTo(cx, cy + 7); pa.lineTo(cx - 5.5f, cy); pa.close();
                p.setStyle(Paint.Style.FILL); p.setColor(hot ? 0xFFFF6A6A : 0xFFE81E25); c.drawPath(pa, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(0xFFFFFFFF); c.drawPath(pa, p);
            }

            void slide(float x, float y) {
                if (act == 1) xhSize = Math.max(50, Math.min(200, 50 + Math.round((SZ_BOT - y) / (SZ_BOT - SZ_TOP) * 150f)));
                else if (act == 2) xhAlpha = Math.max(10, Math.min(100, 10 + Math.round((x - 88) / 88f * 90f)));
                else if (act == 6) xhThick = Math.max(50, Math.min(300, 50 + Math.round((x - 192) / 84f * 250f)));
                if (crossStyle > 0) ensureCross();
                invalidate();
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_OUTSIDE) { removeEditor(); return true; }
                float s = sc() * dn;
                float x = e.getX() / s, y = e.getY() / s;
                if (a == MotionEvent.ACTION_DOWN) {
                    act = 0; arrow = -1;
                    if (Math.hypot(x - 246, y - 22) <= 17) { removeEditor(); return true; }
                    if (x >= 262 && x <= 318 && y >= 6 && y <= 38) { xhToggle(); act = 5; invalidate(); return true; }
                    if (x >= 10 && x <= 58) for (int i = 1; i <= 5; i++) {
                        if (Math.abs(y - shapeY(i)) <= 16) { xhSetShape(i); act = 5; invalidate(); return true; }
                    }
                    double d = Math.hypot(x - PX, y - PY);
                    if (d <= 66) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        if (d <= 24) { xhX = 0; xhY = 0; act = 4; if (crossStyle > 0) ensureCross(); }
                        else {
                            float dx = x - PX, dy = y - PY;
                            arrow = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 1 : 3) : (dy > 0 ? 2 : 0);
                            act = 3; t0 = System.currentTimeMillis();
                            xhNudge(arrow, Math.max(1, Math.round(dn * 0.5f)));
                            h.postDelayed(rep, 350);
                        }
                        invalidate(); return true;
                    }
                    if (x >= 276 && x <= 318 && y >= SZ_TOP - 12 && y <= SZ_BOT + 12) { act = 1; slide(x, y); return true; }
                    if (y >= 218 && y <= 242) {
                        if (x >= 80 && x <= 182) { act = 2; slide(x, y); return true; }
                        if (x >= 184 && x <= 286) { act = 6; slide(x, y); return true; }
                    }
                    for (int i = 0; i < XH_COL.length; i++) {
                        if (Math.abs(x - (76 + i * 44)) <= 20 && Math.abs(y - 270) <= 16) {
                            crossCol = i; act = 5;
                            if (cross != null) cross.invalidate();
                            invalidate(); return true;
                        }
                    }
                    return true;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    if (act == 1 || act == 2 || act == 6) slide(x, y);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(rep);
                    act = 0; arrow = -1;
                    saveCross();
                    invalidate();
                }
                return true;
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
            final boolean doPing = (tickN++ % 2) == 0 && (tvPing != null || (monMask & M_PING) != 0);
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
                    if (lastCpu == null) { readCpu(); try { Thread.sleep(500); } catch (InterruptedException ie) { } }
                    sCpu = readCpu();
                    if (doPing) sPing = pingMs();
                    if ((monMask & M_GPU) != 0) sGpu = readGpu();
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
            if (panelOn && console != null) console.invalidate();
            if (monOn && mon != null) mon.invalidate();
        }

        // ===== status tile =====
        void refreshTiles() {
            if (!panelOn || T[HZ] == null) return;
            try {
                String hm = hzMode();
                boolean wr = canWrite(), adb = Shell.ready();
                boolean sec = adb || checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
                if (wr) T[HZ].set(hm.equals("max"), hm.equals("max") ? Math.round(maxHz()) + "Hz" : hm.equals("60") ? "60Hz" : "Auto");
                else T[HZ].set(false, "Izinkan", true);
                T[MON].set(monOn, monOn ? "ON" : "OFF");
                int di = dnsIdx();
                if (sec) T[DNS].set(di >= 0, di >= 0 ? DNS_N[di] : "Otomatis");
                else T[DNS].set(false, "Butuh ADB", true);
                T[XH].set(crossStyle > 0, XH_N[crossStyle]);
                T[BOOST].set(false, "");
                if (wr) T[ROT].set(rotLocked(), rotLocked() ? "Terkunci" : "Otomatis");
                else T[ROT].set(false, "Izinkan", true);
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                boolean d = nm.isNotificationPolicyAccessGranted() && dndOn(nm);
                if (nm.isNotificationPolicyAccessGranted()) T[DND].set(d, d ? "Aktif" : "Mati");
                else T[DND].set(false, "Izinkan", true);
                boolean bl = brLocked();
                if (wr) T[BR].set(bl, bl ? "Terkunci" : "Otomatis");
                else T[BR].set(false, "Izinkan", true);
                boolean fast = lpNow() <= 300;
                if (sec) T[TOUCH].set(fast, fast ? "Cepat" : "Normal");
                else T[TOUCH].set(false, "Butuh ADB", true);
                T[SHOT].set(false, adb ? "" : "Butuh ADB", !adb);
                boolean tp = Settings.System.getInt(getContentResolver(), "show_touches", 0) == 1;
                if (wr || adb) T[TAPS].set(tp, tp ? "ON" : "OFF");
                else T[TAPS].set(false, "Izinkan", true);
                T[EXIT].set(false, "");
                boolean x = prefs.getBoolean("x", false);
                if (console != null) console.invalidate();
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
