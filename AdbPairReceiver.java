package com.optimezriff.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;

/**
 * Menerima kode pairing yang diketik di notifikasi. Jendela pairing sistem hilang bila aplikasi dibuka,
 * jadi kode dimasukkan lewat balasan notifikasi (cara yang sama dipakai aplikasi ADB lain).
 */
public class AdbPairReceiver extends BroadcastReceiver {
    static final String ACT = "com.optimezriff.app.ADB_PAIR";
    static final String KEY = "code";
    static final String CH = "adb_pair";
    static final int NID = 7701;

    @Override public void onReceive(Context c, Intent i) {
        if (Build.VERSION.SDK_INT < 30 || i == null || !ACT.equals(i.getAction())) return;
        Bundle r = RemoteInput.getResultsFromIntent(i);
        CharSequence cs = r == null ? null : r.getCharSequence(KEY);
        final String code = cs == null ? "" : cs.toString().trim();
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        post(app, "Memproses pairing…", false);
        new Thread(() -> {
            try {
                String res = AdbShell.pairAndConnect(app, code, 0, 6000);
                if ("ok".equals(res)) clear(app); // tanpa notifikasi "tersambung": cukup hapus notifikasi pairing
                else post(app, res + ". Ketuk untuk coba lagi", true);
            } catch (Throwable t) {
                post(app, "Pairing gagal", true);
            } finally {
                pr.finish();
            }
        }).start();
    }

    /** Tampilkan notifikasi; withInput = true menampilkan kolom kode pairing. */
    static void post(Context c, String text, boolean withInput) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            nm.createNotificationChannel(new NotificationChannel(CH, "Pairing ADB nirkabel", NotificationManager.IMPORTANCE_HIGH));
            Notification.Builder b = new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.dr_notif)
                .setContentTitle("DragonRiff · ADB nirkabel")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setOnlyAlertOnce(true)
                .setAutoCancel(!withInput);
            if (withInput) {
                RemoteInput ri = new RemoteInput.Builder(KEY).setLabel("Kode pairing 6 angka").build();
                Intent in = new Intent(c, AdbPairReceiver.class).setAction(ACT).setPackage(c.getPackageName());
                PendingIntent pi = PendingIntent.getBroadcast(c, 0, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                Notification.Action a = new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.dr_notif), "Masukkan kode", pi)
                    .addRemoteInput(ri).build();
                b.addAction(a).setOngoing(true);
            }
            if (withInput) guideT = System.currentTimeMillis();
            nm.notify(NID, b.build());
        } catch (Throwable t) { }
    }

    static volatile long guideT = 0;

    /** Hapus notifikasi kode pairing yang tertinggal, kecuali pairing baru dimulai beberapa menit terakhir. */
    static void clearStale(Context c) {
        if (guideT != 0 && System.currentTimeMillis() - guideT < 600000L) return;
        clear(c);
    }

    static void clear(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NID);
        } catch (Throwable t) { }
    }
}
