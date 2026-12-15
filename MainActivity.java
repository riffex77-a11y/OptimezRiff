package com.optimezriff.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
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

        @JavascriptInterface public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }
}
