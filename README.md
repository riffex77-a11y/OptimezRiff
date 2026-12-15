# OptimezRiff v1.8.0
Game lobby dan monitor performa untuk Android.

## Baru di 1.8.0
- Panel real-time (CPU, RAM, Disk, Ping, Baterai, Suhu) menyatu di kartu OPTIMEZ: tombol di kiri, metrik di kanan. Daftar game jadi lebih terlihat.
- Hasil optimasi di bawah tombol (sampah, cache, ringkasan) dihapus. Ringkasan singkat muncul sebagai notifikasi.
- Hint satu baris: pemakaian RAM, saran OPTIMEZ, dan peringatan HP panas.
- Nilai ping dan suhu berwarna kuning atau merah saat tinggi. Baterai menampilkan ikon petir saat mengisi.
- Daftar game diurutkan dari yang terakhir dimainkan, dan seluruh kartu game bisa diketuk untuk membuka.
- Game-Labs: sakelar baru **Panel Real-time** dan **Getaran Halus**.
- Profil menampilkan spesifikasi perangkat (RAM, penyimpanan, CPU maks).

## Sebelumnya di 1.7.0
- Penjelasan OPTIMEZ diganti panel **Real-time** langsung di Lobi: CPU, RAM, penyimpanan, ping, baterai, dan suhu, diperbarui tiap 2 detik.
- Beban CPU (%) dibaca lewat Shizuku. Tanpa Shizuku, yang tampil kecepatan CPU bila sistem mengizinkan.
- Di bawah tombol ada saran singkat sesuai pemakaian RAM saat ini.
- Perbaikan: "Optimasi gagal dijalankan" (perintah dikirim sebagai angka 1, bukan true).
- Profil dirapikan: blok real-time pindah ke Lobi, sisanya jadi Statistik Bermain.
- Opsi "Bersihkan RAM" per game dihapus karena sudah tercakup di OPTIMEZ Otomatis.

## Sebelumnya di 1.6.0
- Perbaikan: tombol **OPTIMEZ** sekarang bisa ditekan (sebelumnya tertutup lapisan animasi).
- Animasi cincin berdenyut dan berputar saat OPTIMEZ berjalan, lalu kilatan hijau saat selesai.
- Penjelasan OPTIMEZ untuk HP ada tepat di bawah tombol, menggantikan baris "Sampah & cache · Aplikasi latar · Animasi 0 · Log 64K".
- Ringkasan hasil: RAM bebas, sampah dibuang, dan jumlah aplikasi ditutup.
- Desain baru yang lebih lembut dan mengalir: latar bergerak halus, transisi antar halaman, navigasi yang mengembang, daftar game yang muncul bertahap.
- Font memakai font bawaan HP (file .ttf dihapus, tidak perlu diunggah lagi).
- Getaran halus saat OPTIMEZ ditekan dan selesai.

## Sebelumnya di 1.5.0
- Integrasi **Shizuku**: satu izin untuk semuanya. Setelah Shizuku aktif dan OptimezRiff diizinkan, semua izin (overlay, Jangan Ganggu, ubah setelan, DNS) diberikan otomatis.
- Tombol **OPTIMEZ** di Lobi, tanpa pengaturan: hapus sampah/cache semua aplikasi, tutup aplikasi latar, skala animasi 0, buffer log 64K. Tombol **Kembalikan Normal** memulihkan nilai asli.
- Per game: **OPTIMEZ Otomatis** (jalan sebelum game dibuka) dan **Mode Game Performa** (Android 12+).

## Tanpa Shizuku
Hapus sampah (cache aplikasi sendiri dan trik sistem Android 8+) dan tutup aplikasi latar tetap jalan. Animasi, log, dan Mode Game butuh Shizuku.

## Build
Upload semua file ke root repo, boleh rata, workflow merapikan strukturnya otomatis.
Tab Actions > Build OptimezRiff APK > Run workflow > unduh APK dari Artifacts.
Build memerlukan internet untuk mengunduh library Shizuku (dev.rikka.shizuku:api dan provider 13.1.5).
