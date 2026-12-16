# OptimezRiff v2.12.0
Game lobby dan monitor performa untuk Android.

## Baru di 2.12.0 (perampingan)
- **Suara ROG selalu aktif**: sakelarnya dihapus dari Game-Labs. Suara pembuka, Mode X, notifikasi, dan hapus selalu diputar (mengikuti volume media).
- **Garis Pindai CRT selalu aktif**: sakelarnya dihapus. Animasi garis pindai tetap bisa dihentikan lewat **Kurangi Animasi**.
- **Crosshair dihapus total**: kartu di Game-Labs, pilihan per game di ⚙, kode native (`XhView`), dan setelan tersimpan. Overlay kini hanya muncul bila **Overlay Monitor** aktif di profil game (atau lewat Mode X dan profil Performa).
- **Skin Overlay dihapus**: HUD dan Bar dibuang, tampilan Minimal (satu baris) jadi satu-satunya tampilan. Kartu di Game-Labs berganti nama menjadi **Overlay Monitor** dan hanya berisi Ukuran dan Transparansi. FPS di overlay tetap berwarna (kuning di bawah 50, merah di bawah 30).
- **Perpustakaan Game dipindah ke atas** di Lobi, tepat di bawah panel OPTIMEZ dan satu baris Armoury. Telemetri ada di bawah daftar game.
- **Mode X digabung ke Armoury**: tombol Mode X besar dihapus karena sama dengan **Turbo**. Ketuk Turbo untuk menyalakan, ketuk lagi untuk mematikan. Tombol Shizuku dan Kembalikan Normal dijadikan satu baris.
- **Optimasi performa dan perbaikan layar hitam/teks hilang saat scroll**:
  - Animasi halaman dan kartu tidak lagi memakai `fill-mode: both` (menahan seluruh halaman sebagai satu lapisan GPU raksasa); kini `backwards`.
  - Mode X: vinyet layar penuh tidak lagi menganimasikan `box-shadow` (digambar ulang tiap frame) dan tidak lagi menumpuk garis pindai kedua.
  - Garis CRT statis (sapuan bergerak dihapus), animasi latar `drift` dihapus, blur bar navigasi dihapus.
  - Pekerjaan berulang tiap 2 detik dikurangi: grafik mingguan hanya digambar di tab Profil, pangkat dihitung tiap 15 detik, dan variabel warna Aura hanya ditulis bila berubah.
- **Native**: bridge `overlay` dan `overlayX` digabung menjadi `overlay(on, pkg, size, alpha)`. Workflow build tidak berubah.
- **Migrasi otomatis**: setelan lama (`skin`, `xh`, `xhc`, `xhs`, sakelar `snd` dan `crt`, serta pilihan skin/crosshair per game) dibersihkan saat aplikasi dibuka dan saat Pulihkan cadangan, jadi cadangan dari versi lama tetap bisa dipulihkan.

## Sebelumnya di 2.11.0 (Armoury)
- **Profil Armoury** di Lobi: **Manual**, **Silent** (refresh rate 60 Hz + Jangan Ganggu, tanpa OPTIMEZ/Mode Game), **Performa** (OPTIMEZ, Mode Game, refresh maksimal, DND, overlay di setiap game), dan **Turbo** (= Mode X). Opsi di profil game yang diatur profil terkunci.
- **Telemetri Real-time**: grafik CPU, RAM, dan ping 2 menit terakhir di Lobi (bisa dimatikan di Game-Labs).
- **Aura Sync**: Suhu (otomatis), Statis, Napas, Pelangi, Siklus Warna, Strobo, Mati, dengan 3 kecepatan dan opsi Bingkai Penuh (garis kiri-kanan).
- **Crosshair**: Titik, Plus, Lingkaran, Bidik; 6 warna, 3 ukuran, tembus sentuhan. Global di Game-Labs atau per game di ⚙. Butuh izin Tampil di Atas Aplikasi.
- **Laporan sesi**: FPS rata-rata dan terendah, ping, suhu maks, dan penurunan baterai, dihitung overlay selama bermain (butuh Overlay Monitor aktif; FPS butuh Shizuku). Tampil sebagai notifikasi ROG, di Profil, dan di statistik tiap game.
- **Pangkat Gamer** (8 tingkat, XP dari jam main, sesi, OPTIMEZ, Mode X, bench, pencapaian) dan **9 pencapaian baru** (total 19).
- **ROG Bench**: uji CPU integer, CPU float, memori, dan grafis; skor relatif + riwayat.
- **Tampilan grid** Perpustakaan Game (tombol di sebelah HAPUS).
- **Peringatan Suhu** (44°C ke atas, saat aplikasi terbuka), **Suara ROG** (sakelar), **Garis Pindai CRT**, **Kurangi Animasi**.
- **Server uji jaringan kustom** (host atau host:port), 3 tema aksen baru (Emas, Cyber, Sakura).
- Cadangan data mencakup data baru. Native: bridge `overlayX`, `report`, `repClear` (tanpa file baru, workflow tidak berubah).

## Sebelumnya di 2.10.1
- **FPS cadangan lewat gfxinfo**: bila layer SurfaceFlinger tidak terbaca, FPS dihitung dari selisih `Total frames rendered` (`dumpsys gfxinfo`). Hanya berlaku untuk game yang digambar lewat HWUI, jadi game OpenGL/Vulkan tetap mengandalkan jalur SurfaceFlinger.
- Versi dinaikkan agar mudah dipastikan APK baru sudah terpasang: tab Profil harus menampilkan **v2.10.1**.

## Sebelumnya di 2.10.0
- **FPS di overlay lebih andal**: sebelumnya hanya satu layer yang dicoba, jadi sering tetap `--`. Sekarang beberapa kandidat layer game dicoba dan dipilih yang FPS-nya tertinggi (layer gambar game, bukan jendela UI). Bila kolom waktu `actualPresent` kosong, kolom lain dipakai sebagai cadangan. Layer dicari ulang otomatis saat game berpindah dari menu ke pertandingan. Deteksi "tidak ada frame baru" kini tidak bergantung pada jam sistem.
- **Alasan tampil di overlay** menggantikan `--` bila FPS gagal dibaca: `Shizuku` (Shizuku belum siap atau belum diberi izin), `layer` (layer game tidak ditemukan), `data` (layer ada tapi tidak memberi cap waktu frame), `error`. Angka `--` hanya muncul sebentar saat pertama kali mencari atau saat pratinjau.
- **Mode Hitam Pekat dihapus** dari Game-Labs.
- **Efek Aura kini selalu aktif**: sakelarnya dihapus.

## Sebelumnya di 2.9.0
- **Overlay per game**: di profil game (⚙) ada bagian **Overlay game ini** untuk memilih Skin, Ukuran, Transparansi, dan FPS khusus game tersebut. Pilihan **Global** (bawaan) tetap mengikuti Game-Labs, jadi game yang tidak diatur berperilaku seperti sebelumnya.
- Pilihan per game ikut tersimpan di Cadangan data dan ikut kembali saat Batalkan (Undo) hapus. Nilai yang tidak valid dari cadangan diabaikan.


## Sebelumnya di 2.8.0
- **FPS di overlay**: sakelar **FPS di Overlay** di Game-Labs menambahkan angka FPS game di ketiga skin (kuning di bawah 50, merah di bawah 30). Dibaca lewat SurfaceFlinger, jadi **butuh Shizuku**; tanpa Shizuku tampil `Shizuku` (sebelum 2.10.0: `--`). Ini upaya terbaik: hasilnya bergantung versi Android dan cara game menggambar. Bila layar game tidak ditemukan, angka tetap `--`.
- **Update menimpa versi lama**: APK kini bisa ditandatangani dengan keystore tetap lewat GitHub Secrets (lihat bagian Build). Tanpa itu build tetap jalan dengan APK debug seperti sebelumnya.
- **Struktur proyek standar** (`app/src/main/...`), bisa dibuka langsung di Android Studio. Workflow tidak lagi memindah-mindahkan file.
- Perintah shell dipusatkan di `Shell.java` agar dipakai bersama oleh Activity dan Service.

## Baru di 2.7.1 (perbaikan dan pengerasan)
- **Overlay kini jalan di Android 7.0/7.1**: sebelumnya memakai tipe jendela yang hanya ada di Android 8+, sehingga overlay gagal muncul diam-diam di versi lama.
- **WebView dikunci**: akses file dimatikan dan navigasi ke luar `android_asset` diblokir, jadi halaman luar tidak bisa memakai jembatan `Native`.
- **Validasi input dari JS**: nama paket (launch, shortcut, Mode Game, overlay), host DNS, kecerahan, dan refresh rate kini diperiksa dan dibatasi di sisi native. Nama paket dari intent juga disaring saat aplikasi pertama dibuka, bukan hanya saat `onNewIntent`.
- **Hasil DNS** kini dilaporkan benar-benar berhasil atau tidak (sebelumnya selalu dianggap berhasil).
- **Teks aman untuk JS**: karakter pemisah baris Unicode (U+2028/2029) di nama aplikasi tidak lagi bisa merusak pemanggilan balik ke WebView.
- **Pemulihan cadangan** menolak kunci `__proto__`, `constructor`, `prototype`.
- Pembersihan WebView saat Activity dihancurkan, dan pemanggilan JS ke Activity yang sudah hancur diabaikan (mencegah crash langka).
- **Build**: workflow diberi batas waktu, pembatalan build ganda, izin minimal (`contents: read`), dan gagal jelas bila APK tidak terbentuk.


## Sebelumnya di 2.7.0
- **Mode Hapus** di Perpustakaan Game (Lobi). Tekan **HAPUS**: tiap kartu game berubah jadi merah dengan tombol heksagon sampah. Ketuk untuk menghapus, kartu pecah glitch lalu menyusut keluar. **Hapus Semua** (dua ketukan untuk konfirmasi; saat kolom pencarian terisi jadi **Hapus Hasil**, hanya game yang tampil). Tekan **SELESAI** untuk keluar.
- **Batalkan (Undo)**: setiap hapus memunculkan bar ROG dengan garis hitung mundur 5 detik. Beberapa hapusan beruntun bisa dibatalkan sekaligus, lengkap dengan profil, favorit, dan jam main.
- **Suara hapus** bergaya ROG (sapuan turun, retakan glitch, dentuman; versi lebih berat untuk Hapus Semua), disintesis di aplikasi. Suara blip saat menambah game dan saat Batalkan.
- **Hapus dari ⚙** (profil game) memakai alur yang sama: animasi, suara, dan bisa dibatalkan.
- **Game baru** yang ditambahkan menyala sekilas di daftar.
- **Keamanan**: nama paket dari intent kini disaring sebelum diteruskan ke WebView (sebelumnya aplikasi lain bisa menyisipkan kode lewat shortcut/intent).

## Sebelumnya di 2.6.0
- **Overlay bisa digeser**: pengaturan Posisi Overlay dihapus. Saat di dalam game, geser overlay dengan jari ke mana saja; posisinya diingat untuk game berikutnya. Ketuk dua kali untuk mengembalikan ke posisi awal. Overlay tetap di dalam layar walau layar diputar. Hanya area overlay yang menangkap sentuhan, sisanya tetap diteruskan ke game.
- **Ukuran Overlay** (Kecil, Sedang, Besar) dan **Transparansi** (100, 80, 60, 40 persen) di Game-Labs.
- **Reset Posisi** dan **Coba Overlay** (kini 12 detik, cukup untuk mencoba menggeser) di Game-Labs.

## Sebelumnya di 2.5.0
- **Perbaikan tema aksen saat Mode X aktif**: Mode X tidak lagi memaksa warna merah. Tombol, bingkai, vinyet denyut, garis Aura, dan banner Mode X semuanya mengikuti tema aksen yang dipilih (sebelumnya hanya cincin Skor Perangkat yang berubah). Warna bawaan ROG Merah tetap tampil merah seperti biasa.
- **Overlay hilang lebih cepat saat keluar game**: pemantauan tiap 0,4 detik (sebelumnya 1,5 detik) dan disembunyikan setelah sekitar 0,8 detik (sebelumnya ±3 detik).
- **3 tema aksen baru**: Magenta, Zamrud, dan Violet.

## Sebelumnya di 2.4.2
- **Perizinan tidak muncul lagi bila sudah lengkap**: layar "Siapkan OptimezRiff" dilewati kalau izin Overlay, Jangan Ganggu, Ubah Setelan, dan Akses Penggunaan sudah aktif. Kalau layar itu muncul otomatis dan semua izin baru saja lengkap, layar menutup sendiri. Tombol "Periksa Izin Aplikasi" di Profil tetap bisa dipakai kapan saja.
- **Notifikasi ROG**: banner miring dengan ikon heksagon, efek kilau, teks glitch, dan garis hitung mundur, menggantikan toast untuk Kembalikan Normal dan Mode X. Cyan untuk normal, merah untuk Mode X, kuning bila ada yang belum berhasil. Dilengkapi suara blip logam singkat.
- Pesan "skala animasi, buffer log" saat mengembalikan normal dihapus, diganti banner singkat.

## Sebelumnya di 2.4.1
- **Suara Mode X** bergaya ROG. Saat dinyalakan: tiga ketukan cepat, sapuan naik, hantaman bass, akor berat, dua blip logam, lalu denting. Saat dimatikan: sapuan turun dan dentuman rendah. Disintesis di aplikasi, mengikuti volume media.

## Sebelumnya di 2.4.0
- **Dihapus dari setelan game**: Pengingat Istirahat dan Kecerahan Maksimal (juga dari Mode X dan dari overlay).
- **Tombol Kembalikan Normal** di Lobi, di samping status Shizuku. Selalu tampil. Mengembalikan skala animasi dan buffer log yang diubah OPTIMEZ (butuh Shizuku). Kalau Mode X sedang aktif, tombol ini mematikan Mode X sekalian beserta semua yang ia ubah. Nilai asli animasi dipulihkan, dan nilai lain yang tidak pernah diubah OPTIMEZ tidak disentuh.
- **Overlay monitor hilang saat keluar game**: overlay memantau aplikasi di layar dan menyembunyikan dirinya begitu game ditinggalkan (ke layar utama atau aplikasi lain), muncul lagi bila kembali ke game, dan berhenti sendiri setelah 3 menit pergi. Butuh izin baru **Akses Penggunaan**, yang diberikan otomatis lewat Shizuku (Izinkan Semua) atau manual di Pengaturan. Tanpa izin ini overlay baru hilang saat OptimezRiff dibuka kembali, dan aplikasi memberi tahu.

## Sebelumnya di 2.3.0
- **Suara pembuka** bergaya ROG: dengung rendah naik, lima nada "tung" tiap bilah equalizer, retakan glitch, sapuan naik, lalu hantaman bass dan denting saat bilah muat penuh. Disintesis langsung di aplikasi (tanpa file audio), mengikuti volume media. Ketuk layar pembuka untuk melewati, suara ikut berhenti.
- **Animasi pembuka wajib**: sakelar "Animasi Pembuka" di Game-Labs dihapus, animasi selalu tampil.
- **Mode X menyalakan semuanya**: di setiap game, semua opsi profil game otomatis aktif: OPTIMEZ Otomatis, Mode Game Performa, Jangan Ganggu, Overlay Monitor, Refresh Rate Maksimal, dan Pembersih RAM. Saat Mode X dinyalakan, Mode Game Performa juga langsung dipasang untuk semua game di Lobi (butuh Shizuku), dan Mode X memberi tahu izin apa yang belum aktif. Sheet profil game menampilkan semua sakelar menyala dan terkunci selama Mode X aktif.
- Perbaikan: selesai bermain tidak lagi mematikan DND, refresh rate, atau Mode Game yang masih dipegang Mode X.

## Sebelumnya di 2.2.0 (ROG lebih dalam)
- **Efek Aura**: garis cahaya RGB mengalir di tepi atas dan bawah layar. Cyan saat dingin, kuning saat hangat, merah saat panas atau RAM hampir penuh, putih cepat saat OPTIMEZ berjalan. Halo tombol OPTIMEZ dan tepi kartu ikut berubah warna. Bisa dimatikan di Game-Labs.
- **Mode X**: tombol besar di Lobi. Menyalakan OPTIMEZ penuh, Jangan Ganggu, refresh rate maksimal, dan layar tetap menyala (sesuai izin yang ada). Seluruh antarmuka berubah merah menyala dengan vinyet berdenyut. Saat game dibuka, Mode Game, overlay, dan DND ikut aktif. Matikan untuk mengembalikan semuanya.
- **Animasi pembuka** bergaya boot ROG: logo equalizer, teks glitch merah-cyan, garis pindai, dan bilah muat. Ketuk untuk melewati.
- **Skin Overlay**: Minimal, HUD (panel vertikal berlabel), dan Bar (strip tipis selebar layar). Warna tepi overlay ikut suhu seperti Aura. Pilih di Game-Labs.

## Sebelumnya di 2.1.0
**Tema ROG**
- Desain baru bergaya Republic of Gamers: hitam pekat, aksen merah, sudut bersudut miring, tombol jajargenjang, tombol game berbentuk heksagon, font kondensed, dan latar garis diagonal.
- Tema aksen default sekarang **ROG Merah** (pilihan lain: Aura, Toxic, Amber, Samudra).
- Overlay, ikon aplikasi, dan warna bilah sistem disesuaikan dengan tema.

**Dihapus**
- Kartu Target Hari Ini, Pengaturan Lanjutan, Preset untuk semua game, dan tombol "Lanjutkan" di Lobi.

## Sebelumnya di 2.0.0
**Ubin Quick Settings OPTIMEZ**
- Tambahkan ubin "OPTIMEZ" dari panel notifikasi (ikon pensil, Edit). Satu ketuk: tutup aplikasi latar, hapus cache, lalu tampilkan RAM yang berhasil dibebaskan, tanpa membuka aplikasi.

**Lobi**
- Pencarian game, urutan (Terakhir / Nama / Jam main), dan **favorit** (bintang). Game favorit selalu di atas dan jadi prioritas shortcut ikon aplikasi.
- Tiap kartu game menampilkan kapan terakhir dimainkan.

**Profil**
- **10 pencapaian** (Maraton, Seminggu Penuh, Ping Emas, dst).
- **Riwayat sesi** dan **riwayat OPTIMEZ** (RAM yang dibebaskan tiap run).
- **Cadangan data**: salin ke clipboard, pulihkan setelah instal ulang atau di HP lain.

**Game-Labs**
- **Uji Jaringan**: 12 sampel ping, jitter, packet loss, nilai kualitas, plus jenis jaringan, kekuatan sinyal Wi-Fi, dan kecepatan link.
- **Baterai & Suhu**: arus (mA), tegangan, kesehatan baterai, dan status termal sistem (Android 10+).

**Overlay**
- Menampilkan lama bermain, teks berubah merah saat suhu 42°C ke atas, dan posisinya bisa dipilih.

**Perbaikan**
- Shortcut ikon aplikasi tidak lagi berisiko crash di Android 7.0.
- Izin baru: ACCESS_NETWORK_STATE dan ACCESS_WIFI_STATE (untuk info jaringan).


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
Unggah **seluruh isi zip dengan struktur foldernya** ke repo GitHub (jangan diratakan), lalu tab Actions > Build OptimezRiff APK > Run workflow > unduh APK dari Artifacts.
Build memerlukan internet untuk mengunduh library Shizuku (dev.rikka.shizuku:api dan provider 13.1.5).

### Tanda tangan tetap (agar update bisa menimpa versi lama, tanpa hapus data)
1. Jalankan `./buat-keystore.sh` sekali di PC atau Termux (butuh JDK/keytool). Skrip membuat `optimezriff.jks` dan `keystore-rahasia.txt`.
2. Di GitHub: Settings > Secrets and variables > Actions, buat 4 secret dari isi `keystore-rahasia.txt`: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Cadangkan `optimezriff.jks` di tempat aman dan hapus `keystore-rahasia.txt`. Jangan unggah keduanya ke repo (sudah ada di `.gitignore`). Kalau keystore hilang, update tidak bisa lagi menimpa aplikasi terpasang.
4. Jalankan workflow lagi. Dengan secret terisi, workflow membuat APK rilis bertanda tangan tetap (`app-release.apk`).

Catatan: sekali ini perlu **uninstall versi lama** karena tanda tangannya berbeda. Setelah itu update berikutnya langsung menimpa. Gunakan Cadangan data di Profil sebelum uninstall.
