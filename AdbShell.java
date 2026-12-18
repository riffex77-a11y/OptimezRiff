package com.optimezriff.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.sun.security.x509.AlgorithmId;
import android.sun.security.x509.CertificateAlgorithmId;
import android.sun.security.x509.CertificateExtensions;
import android.sun.security.x509.CertificateIssuerName;
import android.sun.security.x509.CertificateSerialNumber;
import android.sun.security.x509.CertificateSubjectName;
import android.sun.security.x509.CertificateValidity;
import android.sun.security.x509.CertificateVersion;
import android.sun.security.x509.CertificateX509Key;
import android.sun.security.x509.KeyIdentifier;
import android.sun.security.x509.PrivateKeyUsageExtension;
import android.sun.security.x509.SubjectKeyIdentifierExtension;
import android.sun.security.x509.X500Name;
import android.sun.security.x509.X509CertImpl;
import android.sun.security.x509.X509CertInfo;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbPairingRequiredException;
import io.github.muntashirakon.adb.AdbStream;
import io.github.muntashirakon.adb.android.AdbMdns;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hak shell lewat Debug Nirkabel (Android 11+). Aplikasi menjadi klien ADB untuk perangkatnya sendiri,
 * jadi perintah shell berjalan dengan hak "shell" ADB.
 * Alur: pairing sekali (kode 6 angka) lalu sambung otomatis lewat mDNS selama Debugging nirkabel menyala.
 */
final class AdbShell {
    private static final Object LOCK = new Object();
    private static final Pattern RC = Pattern.compile("__RC:(-?\\d+)\\s*$");
    private static final ScheduledExecutorService WATCHDOG = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "adb-watchdog");
        t.setDaemon(true);
        return t;
    });

    private static Mgr mgr;
    private static AdbMdns pairMdns;
    private static volatile String pairHost;
    private static volatile int pairPort = -1;
    static volatile String lastError = "";
    // Penanda sambungan tanpa mengunci manajer (isConnected() menunggu bila autoConnect sedang berjalan)
    private static volatile boolean up;
    static final java.util.concurrent.atomic.AtomicBoolean AUTO_BUSY = new java.util.concurrent.atomic.AtomicBoolean(false);

    private AdbShell() { }

    static boolean supported() { return Build.VERSION.SDK_INT >= 30; }

    static boolean connected() { return up && mgr != null; }

    /** Uji ringan apakah sambungan masih hidup. Jalur sibuk dianggap hidup. Bila mati, penanda up dimatikan agar UI meminta sambung ulang. */
    static boolean alive() {
        if (!connected()) return false;
        Shell.R r = exec("echo ok", 3000, 0);
        String o = r.out == null ? "" : r.out;
        if (o.contains("ADB sibuk") || o.contains("ok")) return true;
        up = false;
        return false;
    }

    /** Sudah pernah pairing berhasil di perangkat ini (kunci tersimpan dan ditandai). */
    static boolean paired(Context c) {
        return prefs(c).getBoolean("paired", false);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("adb", Context.MODE_PRIVATE);
    }

    // ---------- kunci dan sertifikat ----------
    private static final class Mgr extends AbsAdbConnectionManager {
        private final PrivateKey priv;
        private final Certificate cert;

        Mgr(Context c) throws Exception {
            setApi(Build.VERSION.SDK_INT);
            setTimeout(20, TimeUnit.SECONDS);
            File kf = new File(c.getFilesDir(), "adb_key.der");
            File cf = new File(c.getFilesDir(), "adb_cert.der");
            PrivateKey p = null;
            Certificate ce = null;
            try {
                if (kf.exists() && cf.exists()) {
                    p = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(readAll(kf)));
                    try (InputStream in = new FileInputStream(cf)) {
                        ce = CertificateFactory.getInstance("X.509").generateCertificate(in);
                    }
                }
            } catch (Exception e) { p = null; ce = null; }
            if (p == null || ce == null) {
                KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
                g.initialize(2048, new SecureRandom());
                KeyPair kp = g.generateKeyPair();
                PublicKey pub = kp.getPublic();
                p = kp.getPrivate();
                String alg = "SHA512withRSA";
                Date from = new Date();
                Date to = new Date(System.currentTimeMillis() + 10L * 365L * 86400000L);
                CertificateExtensions ext = new CertificateExtensions();
                ext.set("SubjectKeyIdentifier", new SubjectKeyIdentifierExtension(new KeyIdentifier(pub).getIdentifier()));
                ext.set("PrivateKeyUsage", new PrivateKeyUsageExtension(from, to));
                X500Name name = new X500Name("CN=DragonRiff");
                X509CertInfo info = new X509CertInfo();
                info.set("version", new CertificateVersion(2));
                info.set("serialNumber", new CertificateSerialNumber(new java.util.Random().nextInt() & Integer.MAX_VALUE));
                info.set("algorithmID", new CertificateAlgorithmId(AlgorithmId.get(alg)));
                info.set("subject", new CertificateSubjectName(name));
                info.set("key", new CertificateX509Key(pub));
                info.set("validity", new CertificateValidity(from, to));
                info.set("issuer", new CertificateIssuerName(name));
                info.set("extensions", ext);
                X509CertImpl impl = new X509CertImpl(info);
                impl.sign(p, alg);
                ce = impl;
                writeAll(kf, p.getEncoded());
                writeAll(cf, ce.getEncoded());
            }
            priv = p;
            cert = ce;
        }

        @Override protected PrivateKey getPrivateKey() { return priv; }
        @Override protected Certificate getCertificate() { return cert; }
        @Override protected String getDeviceName() { return "DragonRiff"; }
    }

    private static byte[] readAll(File f) throws Exception {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[2048];
            int k;
            while ((k = in.read(b)) > 0) bo.write(b, 0, k);
            return bo.toByteArray();
        }
    }

    private static void writeAll(File f, byte[] d) throws Exception {
        try (OutputStream o = new FileOutputStream(f)) { o.write(d); }
    }

    private static Mgr mgr(Context c) throws Exception {
        synchronized (LOCK) {
            if (mgr == null) mgr = new Mgr(c.getApplicationContext());
            return mgr;
        }
    }

    /** Buat kunci lebih dulu (lambat ±1 dtk) supaya pairing nanti cepat. Panggil dari thread latar. */
    static void warmUp(Context c) {
        try { mgr(c); } catch (Throwable t) { lastError = String.valueOf(t.getMessage()); }
    }

    // ---------- pairing ----------
    static void startPairDiscovery(Context c) {
        if (!supported()) return;
        stopPairDiscovery();
        pairPort = -1;
        pairHost = null;
        try {
            AdbMdns m = new AdbMdns(c.getApplicationContext(), AdbMdns.SERVICE_TYPE_TLS_PAIRING, (host, port) -> {
                if (host != null && port > 0) { pairHost = host.getHostAddress(); pairPort = port; }
                else pairPort = -1;
            });
            m.start();
            pairMdns = m;
        } catch (Throwable t) { lastError = String.valueOf(t.getMessage()); }
    }

    static void stopPairDiscovery() {
        AdbMdns m = pairMdns;
        pairMdns = null;
        try { if (m != null) m.stop(); } catch (Throwable t) { }
    }

    /**
     * Pairing dengan kode lalu langsung menyambung. Hasil: "ok" bila tersambung, selain itu pesan galat singkat.
     * manualPort &lt;= 0 berarti pakai port pairing yang ditemukan otomatis.
     */
    static String pairAndConnect(Context c, String code, int manualPort, long connectMs) {
        if (!supported()) return "Butuh Android 11 atau lebih baru";
        code = code == null ? "" : code.trim();
        if (!code.matches("\\d{6}")) return "Kode pairing harus 6 angka";
        int port = manualPort > 0 ? manualPort : pairPort;
        if (port <= 0) return "Port pairing belum terdeteksi. Buka \"Pairing perangkat dengan kode pairing\" lalu coba lagi, atau isi port manual";
        String host = manualPort > 0 || pairHost == null ? "127.0.0.1" : pairHost;
        try {
            Mgr m = mgr(c);
            m.pair(host, port, code);
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage());
            return "Pairing gagal: kode salah atau jendela pairing sudah ditutup";
        }
        prefs(c).edit().putBoolean("paired", true).apply();
        stopPairDiscovery();
        try { Thread.sleep(700); } catch (InterruptedException e) { }
        return connect(c, connectMs) ? "ok" : "Pairing berhasil, tetapi belum tersambung: " + lastError;
    }

    // ---------- sambungan ----------
    static boolean connect(Context c, long timeoutMs) {
        if (!supported()) { lastError = "Butuh Android 11 atau lebih baru"; return false; }
        try {
            Mgr m = mgr(c);
            if (m.isConnected()) { up = true; AdbPairReceiver.clearStale(c); return true; }
            boolean ok = m.autoConnect(c.getApplicationContext(), timeoutMs);
            if (ok || m.isConnected()) { up = true; lastError = ""; AdbPairReceiver.clearStale(c); return true; }
            up = false;
            lastError = "Tidak bisa tersambung";
            return false;
        } catch (AdbPairingRequiredException e) {
            up = false;
            prefs(c).edit().putBoolean("paired", false).apply();
            lastError = "Perlu pairing ulang";
            return false;
        } catch (Throwable t) {
            up = false;
            lastError = "Debugging nirkabel belum menyala atau WiFi tidak aktif";
            return false;
        }
    }

    // ---------- sesi singkat ----------
    // Debugging nirkabel dinyalakan hanya selama dibutuhkan lalu dimatikan lagi, jadi banner sistem "Proses debug
    // nirkabel terhubung" tidak tampil terus. Butuh pairing sebelumnya dan izin WRITE_SECURE_SETTINGS (diberikan sekali lewat ADB).
    static volatile boolean SESSION = false;
    private static final Object SLOCK = new Object();
    private static int sUsers = 0;
    private static boolean sOwned = false;

    /** true = sesi dibuka/dipakai bersama oleh pemanggil, yang WAJIB memanggil closeSession() setelah selesai.
     *  false = tidak ada yang perlu ditutup (sudah tersambung oleh pengguna, tidak diizinkan, atau gagal). Panggil dari thread latar. */
    static boolean openSession(Context c) {
        if (!supported() || !paired(c)) return false;
        Context app = c.getApplicationContext();
        synchronized (SLOCK) {
            if (sOwned) { sUsers++; return true; }
            if (connected()) return false;
            android.content.ContentResolver cr = app.getContentResolver();
            boolean wasOn = false;
            try { wasOn = android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1; } catch (Throwable t) { }
            if (wasOn) {   // dinyalakan sendiri oleh pengguna: sambung saja dan jangan dimatikan
                for (int i = 0; i < 3 && !connected(); i++) {
                    if (connect(app, 3000)) break;
                    try { Thread.sleep(1000); } catch (InterruptedException e) { }
                }
                return false;
            }
            if (app.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
            SESSION = true;
            try {
                android.provider.Settings.Global.putInt(cr, "adb_wifi_enabled", 1);
                try { Thread.sleep(1500); } catch (InterruptedException e) { }   // beri waktu mDNS mengumumkan layanan
                for (int i = 0; i < 6; i++) {
                    if (connect(app, 3000)) { sOwned = true; sUsers = 1; return true; }
                    try { Thread.sleep(1200); } catch (InterruptedException e) { }
                }
            } catch (Throwable t) { lastError = String.valueOf(t.getMessage()); }
            try { android.provider.Settings.Global.putInt(cr, "adb_wifi_enabled", 0); } catch (Throwable t) { }
            SESSION = false;
            return false;
        }
    }

    /** Pasangan openSession(): sesi baru benar-benar ditutup bila pemakai terakhir selesai. */
    static void closeSession(Context c) {
        synchronized (SLOCK) {
            if (!sOwned) return;
            if (--sUsers > 0) return;
            sOwned = false;
            try { disconnect(); } catch (Throwable t) { }
            try { android.provider.Settings.Global.putInt(c.getApplicationContext().getContentResolver(), "adb_wifi_enabled", 0); } catch (Throwable t) { }
            SESSION = false;
        }
    }

    /** Dipakai saat mode sesi singkat dinyalakan: matikan debugging nirkabel yang tadinya menyala terus. */
    static void releaseIdle(Context c) {
        synchronized (SLOCK) {
            if (sOwned) return;
            try { disconnect(); } catch (Throwable t) { }
            try { android.provider.Settings.Global.putInt(c.getApplicationContext().getContentResolver(), "adb_wifi_enabled", 0); } catch (Throwable t) { }
        }
    }

    static void disconnect() {
        up = false;
        Mgr m = mgr;
        try { if (m != null) m.disconnect(); } catch (Throwable t) { }
    }

    // ---------- eksekusi ----------
    // Satu perintah pada satu waktu: FPS, GPU, dan CPU dibaca dari thread berbeda, dan antrean ini mencegah
    // aliran ADB saling menimpa. Perintah yang menggantung dihentikan watchdog setelah 15 detik.
    private static final java.util.concurrent.locks.ReentrantLock EXEC_LOCK = new java.util.concurrent.locks.ReentrantLock();

    static Shell.R exec(String line) { return exec(line, 15000, 20000); }

    /** killMs = batas waktu perintah sebelum aliran ditutup; lockMs = batas menunggu giliran (jangan antre lama di belakang perintah berat). */
    static Shell.R exec(String line, long killMs, long lockMs) {
        Shell.R r = new Shell.R();
        Mgr m = mgr;
        if (m == null || !connected()) { r.out = "ADB belum tersambung"; return r; }
        boolean locked = false;
        try { locked = EXEC_LOCK.tryLock(lockMs, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { }
        if (!locked) { r.out = "ADB sibuk"; return r; }
        AdbStream s = null;
        ScheduledFuture<?> dog = null;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        String err = null;
        try {
            s = m.openStream("shell:(" + line + ") 2>&1; echo __RC:$?");
            final AdbStream fs = s;
            dog = WATCHDOG.schedule(() -> { try { fs.close(); } catch (Throwable t) { } }, killMs, TimeUnit.MILLISECONDS);
            InputStream in = s.openInputStream();
            byte[] b = new byte[4096];
            try {
                int k;
                // read() bisa mengembalikan -1 ATAU melempar IOException saat shell menutup aliran.
                // Keduanya berarti selesai: keluaran yang sudah terkumpul tetap dipakai.
                while ((k = in.read(b, 0, b.length)) != -1) { if (k > 0) bo.write(b, 0, k); }
            } catch (java.io.IOException ioe) {
                if (bo.size() == 0) err = String.valueOf(ioe.getMessage());
            }
        } catch (Throwable e) {
            err = String.valueOf(e.getMessage());
            // Sambungan putus (Debugging nirkabel dimatikan atau WiFi berpindah): tandai supaya UI meminta sambung ulang
            try { if (!m.isConnected()) up = false; } catch (Throwable t) { }
        } finally {
            if (dog != null) dog.cancel(false);
            try { if (s != null) s.close(); } catch (Throwable t) { }
            EXEC_LOCK.unlock();
        }
        // Layanan "shell:" klasik memakai PTY, jadi akhir baris berupa \r\n
        String out = new String(bo.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        Matcher mt = RC.matcher(out);
        if (mt.find()) {
            try { r.rc = Integer.parseInt(mt.group(1)); } catch (Exception e) { }
            out = out.substring(0, mt.start());
        } else if (err != null && out.isEmpty()) {
            out = err;
        }
        r.out = out;
        return r;
    }
}
