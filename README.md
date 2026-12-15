# OptimezRiff v1.5.0
Game lobby dan monitor performa untuk Android.

## Baru di 1.5.0
- Integrasi **Shizuku**: satu izin untuk semuanya. Setelah Shizuku aktif dan OptimezRiff diizinkan, semua izin (overlay, Jangan Ganggu, ubah setelan, DNS) diberikan otomatis.
- Tombol **OPTIMEZ** di Lobi, tanpa pengaturan: hapus sampah/cache semua aplikasi, tutup aplikasi latar, skala animasi 0, buffer log 64K. Tombol **Kembalikan Normal** memulihkan nilai asli.
- Per game: **OPTIMEZ Otomatis** (jalan sebelum game dibuka) dan **Mode Game Performa** (Android 12+).
- Desain baru yang lebih lembut dan font Plus Jakarta Sans yang lebih tebal di seluruh aplikasi.

## Tanpa Shizuku
Hapus sampah (cache aplikasi sendiri dan trik sistem Android 8+) dan tutup aplikasi latar tetap jalan. Animasi, log, dan Mode Game butuh Shizuku.

## Build
Upload semua file (termasuk 3 file .ttf) ke root repo, boleh rata, workflow merapikan strukturnya otomatis.
Tab Actions > Build OptimezRiff APK > Run workflow > unduh APK dari Artifacts.
Build memerlukan internet untuk mengunduh library Shizuku (dev.rikka.shizuku:api dan provider 13.1.5).
