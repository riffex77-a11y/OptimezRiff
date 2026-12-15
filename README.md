# OptimezRiff v1.4.0
Game lobby dan monitor performa untuk Android.

## Baru di 1.4.0
- Lobi: tombol **OPTIMEZ** (menggantikan RAM kosong, ping, dan Boost). Sekali tekan: hapus sampah/cache, tutup aplikasi latar, skala animasi 0, buffer log 64K, matikan pemindaian latar.
- Aksi OPTIMEZ bisa dipilih satu per satu di Game-Labs, dan ada tombol **Kembalikan Normal**.
- Font baru Plus Jakarta Sans di seluruh aplikasi (termasuk overlay).
- Lebih ringan: polling berhenti saat tidak di Profil, WebView dijeda saat app di latar, animasi berhenti di luar Lobi, blur dihapus.

## Izin lanjutan (sekali saja, lewat ADB/Shizuku)
    pm grant com.optimezriff.app android.permission.WRITE_SECURE_SETTINGS
    pm grant com.optimezriff.app android.permission.READ_LOGS
WRITE_SECURE_SETTINGS dipakai untuk skala animasi, pemindaian latar, dan DNS. READ_LOGS untuk buffer log 64K.

## Build
Upload semua file (termasuk 3 file .ttf) ke root repo, boleh rata, workflow merapikan strukturnya otomatis.
Tab Actions > Build OptimezRiff APK > Run workflow > unduh APK dari Artifacts.
