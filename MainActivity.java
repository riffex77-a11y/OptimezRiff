package com.optimezriff.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.view.Display;
import java.util.ArrayList;
import java.util.List;
import android.content.IntentFilter;
import android.net.Uri;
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
import android.webkit.WebView;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.FileReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    WebView web;
    String pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pending = getIntent().getStringExtra("pkg");
        getWindow().setStatusBarColor(0xFF07090F);
        getWindow().setNavigationBarColor(0xFF07090F);
        web = new WebView(this);
        web.setBackgroundColor(0xFF07090F);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String p = i.getStringExtra("pkg");
        if (p != null) js("openGame('" + p + "')");
    }

    void js(String code) { runOnUiThread(() -> web.evaluateJavascript(code, null)); }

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
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        }

        @JavascriptInterface public int clean() {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            int n = 0;
            for (ApplicationInfo a : getPackageManager().getInstalledApplications(0)) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(getPackageName())) continue;
                am.killBackgroundProcesses(a.packageName);
                n++;
            }
            return n;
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
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        @JavascriptInterface public boolean canOverlay() { return Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface public void askOverlay() {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public void overlay(boolean on, int brk) {
            Intent i = new Intent(MainActivity.this, OverlayService.class).putExtra("brk", brk);
            if (on) { if (Settings.canDrawOverlays(MainActivity.this)) startService(i); }
            else stopService(i);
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
                if (host == null || host.isEmpty()) {
                    Settings.Global.putString(getContentResolver(), "private_dns_mode", "opportunistic");
                } else {
                    Settings.Global.putString(getContentResolver(), "private_dns_specifier", host);
                    Settings.Global.putString(getContentResolver(), "private_dns_mode", "hostname");
                }
                return true;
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
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, m);
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, v);
            } catch (Exception e) { }
        }

        @JavascriptInterface public String pending() {
            String p = pending; pending = null; return p == null ? "" : p;
        }

        @JavascriptInterface public void shortcuts(String json) {
            try {
                ShortcutManager sm = getSystemService(ShortcutManager.class);
                JSONArray a = new JSONArray(json);
                PackageManager pm = getPackageManager();
                List<ShortcutInfo> l = new ArrayList<>();
                for (int i = 0; i < a.length() && i < 4; i++) {
                    JSONObject o = a.getJSONObject(i);
                    String p = o.getString("p");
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
                Settings.System.putFloat(getContentResolver(), "min_refresh_rate", min);
                Settings.System.putFloat(getContentResolver(), "peak_refresh_rate", peak);
                return true;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }
}
