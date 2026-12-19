# DragonRiff (perubahan terbaru)

## 2.20.31
- **Grafik MC dipasang sejak intro mulai**: pemasangan di latar kini dimulai begitu MAIN pertama ditekan (sekitar 7 detik lebih awal dari sebelumnya), jadi sudah selesai jauh sebelum MAIN kedua.
- Jeda sebelum game dibuka setelah MAIN dipangkas dari 520 ms menjadi 180 ms.
- versionName 2.20.31, versionCode 91.

## 2.20.30
- **Grafik MC dipasang saat Lobi terbuka, bukan saat MAIN**: begitu Lobi game muncul (dan saat panel Grafik MC ditutup atau di-reset), ANGLE dipasang di latar. Saat MAIN ditekan, pengaturan sudah terpasang, jadi game langsung dibuka tanpa menunggu ADB.
- Bila Lobi ditutup tanpa bermain (Kembali), driver dikembalikan normal.
- versionName 2.20.30, versionCode 90.

## 2.20.29
- **Loading Grafik MC dipercepat (penyebab sebenarnya)**: setiap keluar game, daftar ANGLE dihapus, jadi setiap MAIN harus memasang ulang lewat ADB. Pemasangan itu sebelumnya membaca status lewat ADB dan antre di belakang pembacaan FPS/CPU dan perintah Game Mode, sehingga bisa memakan sampai 8 detik. Kini status dibaca lokal (tanpa ADB); bila sudah terpasang tidak ada perintah ADB sama sekali.
- Bila perlu dipasang: satu panggilan ADB saja (tulis, verifikasi, dan tutup game hanya bila prosesnya memang berjalan, lewat `pidof`). Batas total 6 detik, dengan satu kali coba ulang bila jalur sibuk.
- Game Mode dijalankan setelah game diluncurkan dan menunggu Grafik MC selesai, supaya tidak berebut jalur ADB.
- `mcInfo()` menyimpan waktu pemasangan terakhir untuk diagnosis.
- versionName 2.20.29, versionCode 89.

## 2.20.28
- **Loading Grafik MC tidak lagi lama**: sebelumnya setiap tekan MAIN dengan Grafik MC aktif selalu menutup paksa game (`am force-stop`) walau pengaturan ANGLE sudah sama, sehingga game yang masih ada di memori harus start dingin. Kini game hanya ditutup bila daftar ANGLE atau nilai fitur benar-benar berubah; bila sama, game langsung dibuka/dilanjutkan.
- Pemasangan Grafik MC digabung jadi satu panggilan ADB (tulis, verifikasi, tutup game), sebelumnya 3 sampai 4 panggilan berurutan.
- versionName 2.20.28, versionCode 88.

## 2.20.27
- **Macet lalu balik ke Lobi diperbaiki**: timer cadangan yang menutup Lobi 15 detik setelah MAIN dinaikkan menjadi 45 detik dan kini memberi tahu "Game belum terbuka" (sebelumnya Lobi tertutup diam-diam sementara game masih disiapkan, lalu game muncul belakangan).
- **ADB yang menggantung tidak lagi menahan game**: pemasangan Grafik MC dibatasi sekitar 8 detik total (tiap perintah maksimal 4 detik); bila ADB tidak menjawab, game dibuka tanpa Grafik MC kali ini dan daftar ANGLE milikmu tidak ditimpa. OPTIMEZ sebelum membuka game juga dibatasi 20 detik; lewat itu game dibuka tanpa menunggunya.
- **Resume palsu tidak menutup Lobi**: native hanya menganggap "kembali dari game" bila aplikasi memang sempat berhenti (`onStop`), tidak hanya berdasar jeda 2,5 detik.
- versionName 2.20.27, versionCode 87.

## 2.20.26
- **Heksagon merah dan layar hitam saat MAIN diperbaiki (penyebab sebenarnya)**: panel Lobi diberi class `go` saat MAIN ditekan, dan class itu bentrok dengan gaya tombol heksagon `.go` di daftar game, sehingga seluruh panel menciut jadi heksagon merah 46 px di pojok kiri atas dan sisanya hitam. Class Lobi diganti `hgo`. Kilatan merah (`#hFlash`) dan pemudaran panel dihapus; panel tetap tampil dengan tulisan "Memuat game" sampai game benar-benar terbuka.
- **Loading game tidak lagi terasa membeku**: pemasangan Grafik MC berjalan di latar dan memakai sekitar 3 panggilan ADB (sebelumnya sekitar 8, dijalankan sambil menahan halaman). Bersih RAM juga berjalan di latar dan tidak menutup proses game yang akan dibuka, supaya game yang masih ada di memori langsung dilanjutkan.
- versionName 2.20.26, versionCode 86.

## 2.20.25
- **Heksagon merah dihapus** dari Lobi landscape: logo game kini tampil sebagai kotak polos (tanpa heksagon merah, cahaya merah, dan cincin merah).
- **Grafik MC tidak gepeng lagi**: tombol Grafik MC memakai thumbnail persegi, dan semua pratinjau menggambar ikon dengan proporsi asli (crop tengah), bukan ditarik melebar.
- **Logo game ikut efek Grafik MC**: logo di Lobi dilukis ulang lewat mesin efek yang sama dengan pratinjau, jadi makin tinggi level Texture Filtering makin bures, langsung terlihat saat slider digeser.
- **Piksel Tajam nyata**: tanpa penghalusan sama sekali (turun-ukuran dan naik-ukuran sama-sama nearest, `image-rendering: pixelated`), blok minimal 3 piksel supaya efeknya terlihat bahkan di level Normal.
- versionName 2.20.25, versionCode 85.

## 2.20.24
- **Grafik MC** didesain ulang: tombol ringkas di halaman landscape membuka panel dengan pratinjau dari ikon game itu sendiri, slider Texture Filtering (Normal + 4 set: Ringan, Lebih Ringan, Sangat Ringan, Super Ringan) dan toggle Piksel Tajam.
- Set memakai `forceTextureLodOffset1..4` (nama fitur ANGLE yang valid); sebelumnya set pertama memakai offset 0 yang tidak ada sehingga hasilnya menyerupai set lain. `forceNearestFiltering` kini dipisah sebagai toggle Piksel Tajam.
- Pemasangan ANGLE diserialkan (kunci) dan nilai `debug.angle.feature_overrides_enabled` diverifikasi ulang sebelum game dibuka.
- versionName 2.20.24, versionCode 84.

## 2.20.20
- Intro Main memenuhi layar landscape (video `cover`), video latar blur ("kaca") dihapus, ikon play bawaan WebView disembunyikan.
- Halaman miring tidak ditutup lewat JS saat pindah ke game; orientasi direset native setelah jeda sehingga lobi APK tidak sempat terlihat.
- versionName 2.20.20, versionCode 80.

## 2.20.11
- **Aura Sync**: mode **Suhu (Otomatis)** dihapus. Mode pertama kini **Aksen**: garis cahaya mengalir dengan warna tema aksen yang dipilih (tidak lagi berubah cyan, kuning, merah menurut suhu atau RAM). Pilihan Kecepatan kini berlaku juga untuk Aksen. Pengguna lama otomatis pindah ke Aksen.
- **Dihapus**: Pangkat Gamer, Pencapaian (termasuk toast Ping Emas), dan bagian Perawatan (Bersih Mendalam, termasuk fungsi native-nya). Data cadangan lama tetap bisa dipulihkan.
- **Game-Labs dirampingkan**: sakelar **Monitor Sesi**, **Pemantau Latensi** (grafik ping), dan **Layar Selalu Menyala** dihapus, begitu juga kartu **Baterai & Suhu**. **Getaran Halus** kini selalu aktif tanpa sakelar. Layar tetap menyala selama MODE X aktif. Setelan lama dari fitur-fitur ini dibersihkan otomatis dari data tersimpan.
- **Sisa buffer log 64K dibersihkan**: perintah pengubah ukuran buffer log, pengecekan dan pemulihan ukuran aslinya saat Normal atau Mode X dimatikan, serta teks UI yang menyebutnya dihapus. OPTIMEZ memang sudah tidak mengubah buffer log sejak 2.20.10.
- **OPTIMEZ tidak diulang bila masih segar**: selain Mode X, game yang dibuka dalam 5 menit setelah OPTIMEZ terakhir selesai langsung dibuka tanpa OPTIMEZ dan tutup proses latar ulang. Tombol Normal membuat OPTIMEZ dianggap tidak segar lagi, jadi pengaturannya diterapkan ulang bila perlu.
- **Cadangan lewat file**: **Simpan ke File** dan **Pulihkan dari File** memakai pemilih file Android (tanpa izin penyimpanan tambahan), menggantikan salin dan tempel clipboard. Format cadangan tidak berubah, jadi cadangan lama yang disimpan ke file teks tetap bisa dipulihkan.
- **MODE X tidak lagi OPTIMEZ dobel**: OPTIMEZ berjalan sekali saat MODE X dinyalakan. Selama MODE X aktif dan OPTIMEZ-nya sudah selesai, membuka game dari Lobi langsung masuk tanpa OPTIMEZ atau tutup proses latar ulang. Bila game dibuka saat OPTIMEZ Mode X masih berjalan, game menunggu lalu terbuka otomatis begitu selesai. Mematikan MODE X mengosongkan status ini.

## 2.20.10
- **Dihapus**: Skor Perangkat, Statistik Bermain (jam main 7 hari, total sesi, rata-rata, game favorit), kartu Sesi Terakhir, Riwayat Sesi, Riwayat OPTIMEZ, Peringatan Suhu (di aplikasi dan di Game Space), "Perkecil Buffer Log" (OPTIMEZ tidak lagi mengubah buffer log), dan Sesi ADB Singkat.
- **Boost Cepat di Game Space** tidak lagi menampilkan hasil boost terakhir di bawah tile.

- **Pembersihan cache sistem lebih aman**: sisa ruang kosong sementara dinaikkan dari 8 MB ke 64 MB agar aplikasi lain tidak gagal menulis saat pembersihan.
- **Daftar aplikasi lebih ringan**: ikon dikirim sebagai WebP (jauh lebih kecil dari PNG) dan di-cache per paket.

## 2.20.8
- **OPTIMEZ baru: Pemindaian latar** mematikan pemindaian WiFi dan Bluetooth yang berjalan terus di latar (`wifi_scan_always_enabled`, `ble_scan_always_enabled`). Nilai asli dicatat dan dikembalikan oleh tombol Normal.
- **Perbaikan buffer log**: ukuran asli dicatat sebelum diubah ke 64K dan dikembalikan persis (sebelumnya selalu 256K walau aslinya berbeda).
- **Perbaikan shortcut**: satu game yang sudah dihapus tidak lagi membatalkan pembuatan shortcut game lain.
- **Perbaikan layar**: mode gelap, perubahan kepadatan/ukuran layar, dan lipat/buka tidak lagi memuat ulang aplikasi.
- **Ubin OPTIMEZ** ikut menutup proses latar lewat ADB nirkabel bila tersambung.

## 2.20.7
- **Panel Game Space (gaya ROG tetap)**: teks tile sedikit lebih besar dan terbaca (judul 11 dp, keterangan 10 dp, otomatis mengecil bila kepanjangan). Tile yang butuh izin atau ADB kini menampilkan keterangan kuning ("Izinkan" / "Butuh ADB") alih-alih tampil seolah aktif. Tile Boost menampilkan RAM yang dibebaskan pada boost terakhir. Gradien tile dipakai ulang agar tidak membuat objek baru tiap digambar.

## 2.20.6
- **Boost Cepat di Game Space lebih mendalam**: tutup proses latar (`am kill-all`), hapus cache eksternal semua aplikasi kecuali game yang sedang dimainkan, thumbnail, file sementara, buffer log, lalu `pm trim-caches` untuk cache internal semua aplikasi (batas waktu 25 detik lebih longgar, 30 dtk). Hasil menampilkan RAM, MB sampah, dan jumlah proses yang ditutup. Tanpa ADB nirkabel hanya cache aplikasi ini dan pembersihan sistem biasa.

## 2.20.5
- **FPS**: pembacaan FPS tidak lagi dilewati saat jalur ADB dipakai pembaca lain (CPU, aplikasi depan); kini menunggu giliran sampai 4 detik. Cadangan TimeStats dihapus karena angkanya ~4x lipat di perangkat uji.
- **Debugging nirkabel mati sendiri**: aplikasi memantau setelan `adb_wifi_enabled` dan menyambung ulang otomatis begitu Anda menyalakannya lagi. Notifikasi "masukkan kode" yang tertinggal dihapus tiap kali sambungan berhasil.
- versionName 2.20.5, versionCode 65 (sebelumnya tetap 2.20.2 di build perbaikan, sehingga diagnosa menampilkan versi lama).

## Perbaikan setelah 2.20.2
- **FPS tidak terbaca di Android 16 (diperbaiki)**: nama layer game salah dipotong (awalan hash seperti `47fd847` adalah bagian dari nama layer), sehingga `dumpsys SurfaceFlinger --latency` selalu kosong. Nama kini dipakai persis seperti di SurfaceFlinger.
- **Notifikasi "ADB nirkabel tersambung" dihapus**. Banner "Proses debug nirkabel" di atas layar berasal dari sistem Android, bukan aplikasi.
- **Beban GPU**: pada MediaTek mt6878 (Infinix X6857, Android 16) semua jalur GPU ditolak SELinux untuk ADB shell, jadi tampil N/A.
- **Izin notifikasi tidak lagi diminta saat pertama dibuka**: aplikasi langsung tampil setelah loading. Izin baru diminta saat menekan **Mulai Pairing**; setelah diizinkan, pairing langsung berjalan. Game Space juga tidak lagi meminta izin ini.
- **Game yang sudah ditambahkan tidak hilang lagi**: data disimpan di localStorage WebView dan juga disalin ke penyimpanan native (SharedPreferences). Saat aplikasi dibuka, data yang lebih baru dari keduanya dipakai.
- **Notifikasi tak berguna dihapus**: banner ROG yang hanya membenarkan aksi (mode hapus, dipulihkan, ganti profil, Mode X, bench selesai, naik pangkat) tidak tampil lagi; peringatan (suhu tinggi, belum terpulihkan, izin Mode X kurang) tetap ada. Notifikasi layanan Game Space dibuat berprioritas minimum.

# DragonRiff v2.18.2

## Baru di 2.18.2 (tanpa Shizuku, izin notifikasi saat aktivasi)
- **Shizuku dihapus**: pustaka, provider di manifest, tombol "Pakai Shizuku", dan semua jalur kodenya dibuang. Izin shell kini hanya lewat **ADB nirkabel** bawaan (Android 11+). Semua teks "butuh Shizuku" diganti "butuh ADB nirkabel".
- **Izin notifikasi saat pertama dibuka**: pada aktivasi pertama aplikasi langsung meminta izin notifikasi, lalu membuka sheet ADB nirkabel supaya pairing bisa langsung dimulai. Notifikasi dibutuhkan karena kode pairing 6 angka dibalas lewat notifikasi. Bila ditolak permanen, aplikasi membuka setelan notifikasi. Izin ini juga muncul sebagai baris pertama di layar Pengaturan awal.
- Versi build: versionName 2.18.2, versionCode 49.

# DragonRiff v2.18.1

## Baru di 2.18.1 (perbaikan ADB nirkabel)
- **Pairing manual dihapus**: kolom port dan kode manual tidak ada lagi. Pairing hanya lewat tombol **Mulai Pairing** (port dicari otomatis) lalu balas notifikasi dengan 6 angka.
- **FPS dan GPU terbaca lewat ADB nirkabel**: keluaran perintah shell kini dibaca utuh walau ADB menutup aliran dengan galat (sebelumnya hasilnya hilang dan semua perintah dianggap gagal). Perintah ADB juga dijalankan satu per satu dan tidak lagi dipanggil langsung dari thread utama (soket di thread utama ditolak Android).
- **Refresh rate**: pemberitahuan galat palsu dihilangkan. Keberhasilan kini dinilai dari setelan setelah jeda singkat dan dari refresh rate layar yang sebenarnya, bukan dari pembacaan ulang setelan sesaat setelah ditulis. Penulisan dilakukan di thread latar.
- Versi build: versionName 2.18.1, versionCode 48.

Game lobby dan monitor performa untuk Android.

# DragonRiff v2.18.0

## Baru di 2.18.0 (ADB nirkabel, pengganti Shizuku)
- **Tanpa Shizuku**: DragonRiff kini punya klien ADB sendiri yang tersambung ke Debugging nirkabel perangkat itu sendiri. Hak yang didapat sama dengan Shizuku mode ADB, jadi semua fitur yang tadinya "butuh Shizuku" (OPTIMEZ penuh, GPU/FPS, tangkapan layar, Mode Game, DNS, izin otomatis) ikut aktif. Bila Shizuku juga aktif, Shizuku yang dipakai lebih dulu.
- **Syarat**: Android 11 atau lebih baru dan WiFi aktif (tidak perlu internet atau komputer). Android 10 ke bawah tetap memakai Shizuku.
- **Cara pasang (sekali saja)**:
  1. Tekan tombol status izin di Lobi, pilih **Mulai Pairing**. Opsi Pengembang terbuka dan muncul notifikasi DragonRiff.
  2. Nyalakan **Debugging nirkabel**, ketuk **Pairing perangkat dengan kode pairing**.
  3. Balas notifikasi DragonRiff dengan 6 angka kodenya. Port pairing dicari otomatis (mDNS). Cadangan: isi port dan kode manual di sheet yang sama.
- **Sambung ulang otomatis**: setelah pairing, aplikasi menyambung sendiri tiap dibuka selama Debugging nirkabel menyala. Bila dimatikan atau WiFi berpindah, tekan **Sambungkan** (tanpa pairing ulang).
- **Teknis**: `AdbShell.java` (klien ADB, kunci RSA tersimpan di penyimpanan aplikasi), `AdbPairReceiver.java` (kode pairing lewat balasan notifikasi), `Shell.java` memilih Shizuku, lalu ADB nirkabel, lalu proses biasa. Pustaka: libadb-android 3.1.1 (JitPack), sun-security-android, Conscrypt. Versi build: versionName 2.18.0, versionCode 47.

## Baru di 2.17.8
- **Game Space, slider kecerahan dan suara**: angka persen kini terlihat saat digeser (sebelumnya terpotong di atas tampilan). Angka muncul di gelembung di atas penggeser dan bertahan 1 detik setelah dilepas.

## Baru di 2.17.7
- **Game Space, Refresh Rate**: tile tidak lagi macet di "Auto". Pilihan terakhir diingat selama sesi, jadi siklus Auto, Maks, 60 Hz berjalan walau perangkat menimpa balik setelan refresh rate.
- Versi build: versionName 2.17.7, versionCode 46.

## Baru di 2.17.6
- **FPS lebih stabil**: angka dirata-rata dari 3 pembacaan terakhir, tidak lagi melompat-lompat.
- **Hemat baterai**: FPS tidak dibaca saat layar mati, dijarangkan (tiap 3 detik) bila terus gagal, dan keluaran TimeStats disaring di sisi shell.
- **Versi otomatis**: laporan diagnosa mengambil versi dari paket aplikasi, tidak lagi tertulis manual.
- Versi build: versionName 2.17.6, versionCode 45.

## Baru di 2.17.5
- **FPS**: TimeStats di-reset (`-disable`, `-clear`, `-enable`) sebelum dipakai, karena di Android 16 ia bisa macet pada layer lama.
- **Diagnosa**: menambah pemeriksaan `frameNumber` dan `--frontend` untuk jalur FPS cadangan.
- Versi build: versionName 2.17.5, versionCode 44.

## Baru di 2.17.4
- **GPU**: bila semua jalur sysfs ditolak SELinux (mis. MediaTek mt6878 lewat Shizuku ADB), tampil "N/A" alih-alih "—".
- **FPS**: TimeStats diaktifkan ulang otomatis bila layer game belum tercatat; pesan galat lebih jelas.
- **Diagnosa**: memuat dua sampel TimeStats (jeda 4 detik) dan `--frametimeline` untuk memeriksa pertumbuhan frame.
- Versi build: versionName 2.17.4, versionCode 43.

## Baru di 2.17.3
- **FPS di Android 16**: bila `dumpsys SurfaceFlinger --latency` kosong (layer BLAST), FPS kini dihitung dari TimeStats SurfaceFlinger (selisih `totalFrames`).
- **GPU MediaTek (mt6878)**: ditambah jalur `ged/parameters/gpu_loading` dan `13000000.mali/cur_freq`; diagnosa kini memuat isi devfreq mali dan TimeStats.
- Versi build: versionName 2.17.3, versionCode 42.

## Baru di 2.17.2 (fokus Game Space)
- **Perbaikan bug pemulihan setelan**: saat Game Space ditutup, proses pemulihan (Jangan Ganggu, refresh rate, DNS, rotasi, respons sentuh, tampilan ketukan, volume) berjalan di latar dan di akhir menghapus semua catatan setelan asli. Bila kamu membuka game lagi dengan cepat, catatan milik sesi baru ikut terhapus sehingga setelanmu tidak bisa dipulihkan. Kini catatan diambil dan dihapus lebih dulu (sinkron), lalu pemulihan memakai salinannya, jadi sesi baru aman.
- **Lebih hemat CPU dan baterai saat bermain**: pengawas keluar-game (tiap 0,6 dtk) dan pembaca FPS (tiap 1 dtk) sebelumnya membuat thread baru setiap kali jalan. Kini masing-masing memakai satu thread bersama yang dihentikan saat Game Space ditutup.
- **Tampilan Game Space dipercantik** (panel potret dan tombol pemicu):
  - Kartu panel: latar bergradasi dengan arsiran halus, cahaya aksen dari atas, garis aksen atas yang memudar di ujung, garis bawah bergradasi, dan siku di sudut bawah.
  - Tile: latar bergradasi, penanda aksen di tepi atas, lampu status kecil di pojok kanan atas (nyala bila aktif), halo di belakang ikon saat aktif, dan efek mengecil saat ditekan. Tile **Hilangkan Game Space** diberi nuansa merah supaya jelas berbeda dari tile lain.
  - Tombol pemicu di tepi layar: latar bergradasi, cahaya tepi lembut, dan batang aksen di sisi yang menempel ke tepi layar.
- **Perbaikan build**: error `resource xml/data_extraction_rules not found` dihilangkan. Manifest tidak lagi merujuk `@xml/data_extraction_rules`; backup tetap mati lewat `allowBackup=false` dan `fullBackupContent=false`. `build-app.gradle` juga menyiapkan berkas itu otomatis bila ada yang masih memerlukannya.
- **FPS di Android 16 diperbaiki**: daftar layer SurfaceFlinger kini berformat `RequestedLayerState{hash NAMA parentId=...}`, sehingga seluruh teks itu terkirim sebagai nama layer dan `--latency` kosong. Kini nama layer diambil dari dalamnya, layer pembantu (Background/Bounds/ActivityRecord) dilewati, dan nama dicoba dengan serta tanpa akhiran `#id`.
- **GPU di MediaTek/Mali**: bila beban GPU tidak bisa dibaca (jalur `ged` ditolak SELinux), batang monitor menampilkan **frekuensi GPU dalam MHz** dari `devfreq`, bukan persen. Di chipset yang beban GPU-nya terbaca tetap tampil persen.
- **GPU lebih banyak terbaca**: ditambah jalur Adreno `gpubusy` (format "sibuk total" kini dihitung benar), MediaTek `ged`, dan Mali/Exynos `devfreq`.
- **Petunjuk saat GPU/FPS kosong**: bila monitor dinyalakan dengan GPU atau FPS tetapi Shizuku belum aktif, muncul pemberitahuan. Bila Shizuku aktif tetapi layer game tidak ditemukan, FPS memberi tahu setelah beberapa kali gagal.
- **Diagnosa otomatis GPU/FPS**: bila setelah 12 detik monitor menyala GPU atau FPS masih kosong, aplikasi membuat laporan (perangkat, status Shizuku, layer game di SurfaceFlinger, isi jalur GPU) lalu menyalinnya ke clipboard dan, bila Shizuku aktif, menyimpannya di `Download/DragonRiff-diag.txt`. Dijalankan sekali per sesi.
- **Pemulihan setelan saat keluar game diperbaiki** (Jangan Ganggu yang masih aktif, dll.):
  - **Dikembalikan langsung**: Jangan Ganggu dan refresh rate kini dipulihkan seketika di thread utama saat Game Space ditutup. Sebelumnya semuanya jalan di thread latar setelah langkah lambat (DNS lewat Shizuku), sehingga proses aplikasi sering lebih dulu dimatikan sistem (memori penuh karena game) dan DND tertinggal.
  - **Target DND benar**: bila ada catatan dari Lobi (kondisi sebelum game dibuka), itu yang dipakai. Sebelumnya catatan tile bisa terambil setelah profil game menyalakan DND, lalu DND dikembalikan ke kondisi "aktif".
  - **Cek akhir**: setelah semua langkah selesai, DND dicek lagi dan diulang bila ditimpa.
  - **Sisa sesi lama**: bila aplikasi sempat dimatikan paksa di tengah game, catatan lama dipulihkan dulu sebelum catatan baru dibuat, jadi kondisi "asli" tidak keliru.
  - Catatan sisi Lobi (`a_*`) kini diambil dan dihapus sekaligus saat sesi ditutup, sehingga pemulihan yang masih berjalan tidak menghapus catatan sesi baru.
- Versi build: versionName 2.17.2, versionCode 41.

# DragonRiff v2.17.1

## Baru di 2.17.1
- **Audit proyek**: versi build disamakan (versionName 2.17.1, versionCode 40, sebelumnya masih 2.17.0), `AndroidManifest.xml` kini memakai `data_extraction_rules.xml` yang selama ini hanya ada sebagai berkas, dan setelan refresh rate dari lobi kini diperiksa ulang (dicoba lewat Shizuku bila ditolak).
- **Tombol "Tutup Game Space" menjadi "Hilangkan Game Space"** (fiturnya tetap ada, hanya namanya yang berubah, di layout lanskap dan potret).
- **Batang monitor meniru acuan (diukur dari screenshot)**: tinggi batang 5,56% sisi pendek layar, hitam transparan sudut membulat tanpa garis tepi, ikon beige (CPU bergaris putus-putus, RAM chip terisi, baterai tegak dengan isi sesuai level, termometer berskala, lapisan FPS, jam), angka tebal condensed. Gagang: persegi merah bata bertepi merah muda dengan ikon empat panah berkepala segitiga, sama tinggi dengan batang.
- **Saklar monitor sama dengan saklar crosshair**: blok bersudut potong dengan tiga lampu miring dan tulisan ON/OFF.
- **Editor crosshair**: logo DragonRiff di header, latar pekat (tidak tembus), tata letak dirapikan sehingga label WARNA, ALPHA, TEBAL, dan POSISI tidak lagi menimpa tombol atau pad.

- **FPS tampil lagi**: pembacaan FPS diperkuat (mencoba beberapa layer game, menghitung dari riwayat waktu tampil, dan bertahan di angka terakhir beberapa detik, bukan langsung "—"). Tetap butuh Shizuku aktif.
- **Crosshair**: warna dibuat lebih lembut dan tepi hitam dibuat jauh lebih tipis.
- **Refresh rate**: hasil penulisan setelan diperiksa ulang, dicoba lewat Shizuku bila ditolak, dan muncul pemberitahuan bila perangkat menimpa setelannya.
- **Cincin Boost Cepat** dipindah ke bagian bawah layar.

# DragonRiff v2.17.0

## Baru di 2.17.0
- **Monitor baru**: ketuk tile Monitor untuk membuka panel pengaturan. Pilih metrik lewat saklar bergaya DragonRiff: CPU, GPU, RAM (Terpakai/Tersedia), level baterai, suhu baterai, FPS, jam, ping. Saklar kanan atas menyalakan monitor. Batang monitor di layar punya **gagang merah** untuk digeser, posisinya tersimpan. FPS dan GPU dibaca lewat Shizuku, tanpa itu tampil "—".
- **Ketebalan crosshair** bisa diatur (slider Tebal 50–300%) di editor crosshair.
- **Ganti warna lewat tahan tile Crosshair dihapus** (warna dipilih di editor).
- **Kalibrasi Gyro dihapus** (tidak berguna), diganti tombol **Hilangkan Game Space**.
- **Cincin Boost Cepat** diperkecil (112 dp menjadi 70 dp) dan animasinya diturunkan ke ±30 fps. Ping hanya diukur bila ditampilkan di monitor.

## Baru di 2.16.0 (editor crosshair)
- **Ketuk tile Crosshair** di Game Space untuk membuka editor crosshair (menutup konsol, lalu editor muncul di tepi kanan layar lanskap atau di bawah layar potret).
- **5 bentuk**: Plus, Celah, Taktis, Titik, Target.
- **Pad posisi**: ketuk atau tahan panah untuk menggeser crosshair (makin lama ditahan makin cepat), ketuk **RESET** di tengah untuk kembali ke tengah layar. Nilai X/Y ditampilkan.
- **Slider Size** (50–200%) dan **Alpha** (10–100%), 6 pilihan warna (putih, merah, oranye, kuning, hijau, cyan), sakelar nyala/mati di kanan atas.
- Semua pengaturan tersimpan. Ketuk di luar editor atau tombol ✕ untuk menutup. Tahan tile Crosshair 0,5 detik masih mengganti warna cepat.
- Catatan: Android 12+ membatasi transparansi overlay maksimum 80% agar sentuhan tetap tembus ke game, jadi Alpha 100% tampil di sekitar 80%.

## Baru di 2.15.7 (logo)
- **Logo baru** (naga + R + tulisan DragonRiff) dipakai di ikon aplikasi (adaptive icon), layar pembuka, konsol Game Space, ikon notifikasi, dan **tombol pemicu Game Space** di tepi layar (sebelumnya empat batang).
- Berkas logo baru, unggah semua ke folder paling atas repo: `dr_icon.png`, `dr_icon.xml`, `dr_icon_fg.png`, `dr_logo.png`, `dr_mark.png`, `dr_notif.png`. **Hapus `ic_launcher.png` / `ic_launcher.xml` lama dari repo.**
- versionCode 37 supaya Android mengenali sebagai pembaruan.

## Perubahan merek
- Aplikasi dinamai ulang menjadi **DragonRiff** dengan logo baru (naga + huruf R). Ikon aplikasi kini `ic_launcher.png` (menggantikan `ic_launcher.xml`, jadi hapus berkas lama itu dari repo dan unggah yang baru). Logo yang sama dipakai di animasi pembuka dan konsol Game Space.
- Nama paket (`com.optimezriff.app`), kunci penyimpanan data, dan keystore sengaja tidak diubah supaya update menimpa versi lama dan data pengguna tetap aman. Nama fitur **OPTIMEZ** tidak berubah.

## Baru di 2.15.6 (perbaikan teknis)
- **Izin notifikasi Android 13+**: `POST_NOTIFICATIONS` ditambahkan dan diminta saat Game Space pertama kali dinyalakan, supaya notifikasi layanan (tombol Tutup) tampil.
- **targetSdk 35 (compileSdk 35, AGP 8.6.1)**: tampilan tepi-ke-tepi Android 15 ditangani lewat sisipan bilah sistem, notch, dan keyboard pada WebView, sehingga konten tidak tertutup bilah status/navigasi.
- **Backup Google dimatikan**: `allowBackup=false` plus `data_extraction_rules.xml` (berkas baru, unggah ulang seluruh isi zip). Gunakan Cadangan data di Profil untuk memindahkan data.
- **Refresh rate lebih andal**: selain `min/peak_refresh_rate`, Game Space kini juga meminta refresh rate lewat jendela overlay (`preferredRefreshRate`) sebagai cadangan di perangkat yang mengabaikan setelan sistem. Dilepas saat MODE X mati atau Game Space ditutup.
- **Pengawas game lebih hemat baterai**: pemeriksaan dijeda saat layar mati, dan melambat (0,9 dtk Akses Penggunaan, 2 dtk Shizuku) saat game sudah stabil di depan lebih dari 8 detik. Begitu aplikasi lain terdeteksi, kembali ke interval cepat. Pengecekan suhu kini tiap 5 detik berbasis waktu.

## Baru di 2.15.5
- **Volume dipulihkan**: bila kamu mengubah volume lewat slider Game Space, volume media dikembalikan ke nilai awal saat Game Space ditutup (hanya bila slider dipakai).
- **Deteksi keluar game lebih akurat**: layar sistem sementara (screenshot berbagai merek, keyboard, izin, pemasang aplikasi, bilah status) diabaikan. Keluar baru dianggap terjadi bila aplikasi lain di depan terus-menerus minimal 1,3 detik dan terbaca 2 kali berturut-turut.
- **Animasi konsol**: saat dibuka, sayap kiri dan kanan meluncur dari tepi sambil konsol naik; saat ditutup (ketuk panah, ketuk di luar, atau tombol pemicu) animasi berjalan terbalik dengan sliders memudar. Penutupan otomatis saat keluar game tetap seketika.

## Baru di 2.15.4
- **Pita CPU/RAM lebih presisi**: bentuk sayap dan 6 pita jajargenjang diukur langsung dari foto referensi (garis tepi lurus ke ujung runcing, pita ke-5 berujung panah, pita ke-6 miring ke bawah). Gradasi merah → ungu, menyala dari bawah sesuai beban, pita mati tampak redup. Sayap kanan (RAM) merupakan cermin sayap kiri.

## Baru di 2.15.3
- **Pita CPU dan RAM kotak-kotak kembali** di sayap kiri/kanan konsol (lengkap dengan label dan persen). Baris statistik, suhu, ping, dan lama bermain tetap tidak ada.
- **Latar hitam transparan di bawah MODE X** dibuat lebih padat (hitam transparan + arsiran halus) sehingga tidak tembus ke tampilan di belakangnya.
- **Cincin Boost Cepat** dibuat kecil, sedikit di bawah tengah layar, bergaya ROG: bingkai heksagon, 24 batang melingkar dengan kepala terang berputar, berubah hijau saat selesai.

## Baru di 2.15.2
- **Badan hitam transparan di bawah tombol MODE X tetap ada** (dibuat sedikit lebih pekat agar jelas terlihat).
- **Tangkapan layar**: overlay disembunyikan saat memotret lalu muncul lagi, termasuk logo/tombol pemicu. Penyebab Game Space ikut tertutup: pengawas keluar-game menganggap layar screenshot sistem sebagai "keluar game". Kini ada masa tenggang selama proses.
- **Boost Cepat**: overlay Game Space disembunyikan, **cincin animasi** tampil di tengah (denyut + cincin berputar, lalu hijau saat selesai), lalu overlay muncul lagi otomatis. Pembersihan: proses latar (game dilewati), cache aplikasi sendiri, dan dengan Shizuku juga cache semua aplikasi (`pm trim-caches`) serta cache eksternal.
- **Optimasi**: pengawas game memakai interval 0,6 dtk bila Akses Penggunaan aktif, dan 1,2 dtk bila lewat Shizuku (lebih hemat CPU saat bermain); pengecekan suhu lebih jarang.

## Baru di 2.15.1
- **Telemetri Real-time dihapus**: kartu grafik di Lobi, kodenya, dan sakelar **Grafik Telemetri** di Game-Labs.
- **Game Space lebih polos**: grafik/pita CPU dan RAM, baris statistik (CPU, RAM, PING, WAKTU), suhu, ping, dan lama bermain dihapus dari konsol (lanskap) dan panel (potret). Yang tersisa: tombol MODE X, jam, baterai, nama game, slider kecerahan/suara, dan semua tile. Sampling CPU/RAM/ping kini hanya berjalan bila tile **Information Monitor** dinyalakan, jadi lebih hemat.
- **Keluar game: semuanya kembali normal**
  - Jangan Ganggu yang kadang masih aktif: diperbaiki. Penyebab utama: DND dari profil game/Mode X di Lobi hanya dipulihkan saat aplikasi dibuka lagi. Kini aplikasi mencatat DND dan refresh rate asli sebelum game dibuka (`gsSnap`) dan Game Space memulihkannya sendiri begitu game ditutup, lalu memastikan DND benar-benar berubah (dicoba ulang bila sistem menimpa).
  - Tile DND dan MODE X tidak lagi saling menimpa nilai "asli" (sebelumnya DND bisa terkunci bila tile DND dipakai sebelum MODE X).
  - Sisa sesi yang tertinggal karena aplikasi dimatikan paksa dipulihkan saat Game Space dibuka berikutnya.
  - **Mode X di Lobi ikut dimatikan** saat kamu keluar dari game dan kembali ke aplikasi.
  - Kunci Kecerahan kini dikembalikan (sebelumnya mode kecerahan otomatis bisa tertinggal manual).
- **Game Space hilang lebih cepat**: pengecekan game di depan tiap 0,6 detik (sebelumnya 2 detik) dan overlay disembunyikan seketika saat keluar terdeteksi. Akses Penggunaan dipakai lebih dulu bila aktif (lebih ringan), Shizuku sebagai cadangan.
- **Perbaikan bug lain**: Boost Cepat tidak lagi menutup proses game yang sedang dimainkan; tangkapan layar tidak lagi memulihkan overlay setelah Game Space tertutup.

## Baru di 2.15.0 (Game Space)
- **Pemulihan otomatis saat keluar game**: setiap tile yang kamu ubah (Refresh Rate, Tuner DNS, Kunci Rotasi, Jangan Ganggu, Respons Sentuh, Tampilan Ketukan) menyimpan nilai aslinya sekali per sesi, lalu dikembalikan saat Game Space tertutup. Hanya yang benar-benar kamu ubah yang dipulihkan.
- **MODE X memasang Mode Game Performa** untuk game yang sedang dimainkan (butuh Shizuku, Android 12+) dan melepasnya saat MODE X mati atau game ditutup.
- **Peringatan suhu**: toast bila baterai mencapai 45°C ke atas (maks. sekali tiap 2 menit), tanpa perlu panel terbuka.
- **Warna crosshair**: tahan tile Crosshair 0,5 detik untuk ganti warna (tema, hijau, kuning, cyan, putih). Pilihan tersimpan.
- Animasi tombol MODE X diturunkan ke ±8 fps agar overlay lebih ringan.

## Baru di 2.14.2 (Game Space)
- **Badan tengah hitam transparan** di bawah tombol MODE X (menyatu dengan tombol), berisi jam, baterai, baris CPU/RAM/PING/WAKTU yang dibingkai garis merah, judul, suhu dan ping, seperti di Game Corner.
- **Game Space tertutup otomatis saat keluar dari game** (Home, ganti aplikasi, atau game ditutup). Pengawas membaca aplikasi di depan tiap 2 detik lewat **Shizuku**, atau lewat **Akses Penggunaan** bila tanpa Shizuku (tombol baru di Game-Labs > Game Space, opsional). Tanpa keduanya, penutupan otomatis tidak bisa mendeteksi dan Game Space tetap bisa ditutup manual (tahan tombol 1 detik). Layar izin, bilah status, dan notifikasi tidak dianggap keluar game; butuh dua kali pembacaan berturut-turut sebelum menutup.
- **MODE X ikut dimatikan saat Game Space tertutup**, jadi Jangan Ganggu dan refresh rate kembali ke setelan semula (sebelumnya tetap menyala sampai dimatikan manual).
- Izin opsional baru: `PACKAGE_USAGE_STATS` (Akses Penggunaan).

## Baru di 2.14.1 (Game Space)
- **Slider Kecerahan dan Suara** seperti Game Corner: dua belah ketupat merah di atas konsol (kiri = kecerahan dengan ikon matahari, kanan = suara dengan ikon not). Geser untuk mengubah, persen tampil saat digeser. Posisi ikut tersinkron bila volume atau kecerahan diubah dari tombol HP. Di layar potret, dua slider ada di bawah baris statistik.
  - Kecerahan butuh izin **Ubah Setelan Sistem** (sudah dipakai tile Kunci Kecerahan). Bila kecerahan otomatis menyala, slider mematikannya sementara, lalu mengembalikannya saat Game Space ditutup (kecuali Kunci Kecerahan aktif).
  - Suara mengatur volume **media** (tanpa izin tambahan).
- **Tombol MODE X dibuat ulang**: gradasi tiga warna, bingkai dalam, garis bawah terang, penanda sudut. Saat aktif: halo berdenyut, kilau menyapu tombol, panah bergerak, dan label ● AKTIF (saat mati: SIAGA).
- **Area kosong di bawah MODE X diisi** baris statistik: CPU, RAM, PING, dan WAKTU (lama bermain jj:mm:dd, berjalan tiap detik). Nilai menguning/memerah saat beban tinggi.
- **Perbaikan**: jam di konsol kini bergerak tiap detik (sebelumnya hanya tiap 2 detik saat statistik diambil); objek Typeface tidak lagi dibuat ulang tiap frame (lebih hemat CPU di dalam game); area ketuk tombol MODE X disesuaikan dengan bentuk baru; Kunci Kecerahan memakai mode kecerahan asli, bukan mode yang diubah slider.

## Overlay Game Space DragonRiff (lanskap)
- Panel **DragonRiff** di layar lanskap kini berupa konsol lebar di bawah layar: tombol **MODE X** di tengah atas (ketuk = MODE X, panah ︿ = tutup), jam dan baterai, judul DragonRiff, pita CPU di kiri dan RAM di kanan, dan 12 tile (kiri: Refresh Rate, Information Monitor, Tuner DNS, Kunci Rotasi, Jangan Ganggu, Kunci Kecerahan; kanan: Crosshair, Boost Cepat, Kalibrasi Gyro, Akselerasi Sentuhan, Tangkapan Layar, Tampilan Ketukan). Tile aktif berlingkar merah.
- **Kalibrasi Gyro**: letakkan HP diam, tile mengukur drift sensor gyro 3 detik lalu menampilkan hasil (Stabil/Drift). Ini pengukuran, bukan penulisan kalibrasi ke sistem.
- **Detail tambahan**: status kecil di bawah tiap tile, persen CPU/RAM di sisi kiri/kanan (pita menyala sesuai beban), nama game dan lama bermain di atas judul, suhu dan ping di bawah tengah, arsiran halus di sayap, tulisan AKTIF di tombol MODE X saat nyala, animasi geser naik, efek tekan, dan getar singkat.
- **Perbaikan bug Game Space**: (1) sentuhan ke game tidak lagi terblokir oleh overlay monitor/crosshair di Android 12+ (alpha window 0,8); (2) MODE X menyimpan lalu memulihkan Jangan Ganggu dan refresh rate lama saat dimatikan, serta memberi tahu izin yang belum ada; (3) tombol pemicu dan panel tidak tertutup notch; (4) CPU langsung terbaca saat panel dibuka; (5) pendengar gyro dilepas bila Game Space ditutup saat pengukuran.
- **Hilangkan Game Space**: tahan ikon roda gigi (bawah tengah) 0,8 detik, atau tahan tombol pemicu 1 detik, atau tombol Tutup di notifikasi. Layar potret tetap memakai panel kartu lama.

## Baru di 2.14.0 (Game Space)
- **Game Space**: overlay di dalam game. Satu **tombol kecil di tepi layar** (bisa digeser, otomatis menempel ke kiri/kanan). **Ketuk** untuk membuka panel **DragonRiff**, ketuk di luar panel atau tombol ✕ untuk menutup. **Tahan 1 detik** untuk menutup Game Space.
- Isi panel: **Refresh Rate** (Auto, Maks terkunci, 60 Hz), **Monitor** (CPU, RAM, ping, suhu, baterai di atas layar), **Tuner DNS** (Otomatis, Google, Cloudflare, AdGuard), **Crosshair** (titik, plus, cincin), **Boost Cepat**, **Kunci Rotasi**, **Jangan Ganggu**, **Kunci Kecerahan**, **Respons Sentuh**, **Tangkapan Layar**, **Tampilan Ketukan**, dan **MODE X** (DND + refresh rate maksimal + boost). Statistik CPU/RAM/ping/suhu/baterai tampil langsung di panel.
- Overlay muncul otomatis saat game dibuka dari Lobi, dan ditutup saat kamu kembali ke DragonRiff. Sakelar dan izin ada di **Game-Labs > Game Space**; tombol **Uji Overlay** menyalakannya tanpa game.
- Izin baru: **Tampil di Atas Aplikasi** (`SYSTEM_ALERT_WINDOW`) plus layanan latar (`FOREGROUND_SERVICE`). Dengan Shizuku, izin ini ikut diberikan otomatis. Kode overlay ada di dalam `MainActivity.java` (kelas bersarang `GameSpaceService`), jadi tidak ada file baru.
- Butuh izin: Refresh Rate, Kunci Rotasi, Kunci Kecerahan (Ubah Setelan Sistem); Jangan Ganggu (Akses DND); Tuner DNS dan Respons Sentuh (WRITE_SECURE_SETTINGS atau Shizuku); Tangkapan Layar dan Tampilan Ketukan (Shizuku). Tile yang izinnya belum ada akan membuka layar izin yang tepat.
- Hasil tangkapan layar disimpan di `Pictures/GameSpace`.
- Tanpa iklan dan tanpa pelacakan. Satu-satunya akses jaringan overlay adalah ping ke 8.8.8.8:53 untuk monitor.

## Baru di 2.13.0
- **Mode Turbo diganti X**: bacaan **Turbo** di Armoury (Lobi) kini **X**, juga pada pencapaian (**X Pertama**). Perilakunya tetap Mode X: ketuk untuk menyalakan, ketuk lagi untuk mematikan.
- **Overlay Monitor dan FPS dihapus total**: kartu di Game-Labs, sakelar **FPS di Overlay**, opsi Overlay Monitor di profil game, pilihan Overlay game ini, serta laporan sesi dan statistik FPS/suhu per game. **Monitor Sesi** (durasi, RAM, ping) tetap ada.
- **Izin ikut dirampingkan**: Tampil di Atas Aplikasi dan Akses Penggunaan tidak lagi diminta, baik di layar izin, di Mode X, maupun saat Shizuku memberi izin otomatis. Manifest tidak lagi memuat `SYSTEM_ALERT_WINDOW` dan `PACKAGE_USAGE_STATS`.
- **Native**: layanan overlay dihapus. Ubin Quick Settings OPTIMEZ dipindah ke berkas sendiri, `OptimezTile.java` (nama berkas baru, jadi unggah ulang seluruh isi zip). Workflow build sudah disesuaikan.
- **Migrasi otomatis**: setelan overlay lama dan statistik FPS tersimpan dibersihkan saat aplikasi dibuka dan saat Pulihkan cadangan, jadi cadangan dari versi lama tetap bisa dipulihkan.

## Baru di 2.12.0 (perampingan)
- **Suara ROG selalu aktif**: sakelarnya dihapus dari Game-Labs. Suara pembuka, Mode X, notifikasi, dan hapus selalu diputar (mengikuti volume media).
- **Garis Pindai CRT selalu aktif**: sakelarnya dihapus. Animasi garis pindai tetap bisa dihentikan lewat **Kurangi Animasi**.
- **Perpustakaan Game dipindah ke atas** di Lobi, tepat di bawah panel OPTIMEZ dan satu baris Armoury. Telemetri ada di bawah daftar game.
- **Mode X digabung ke Armoury**: tombol Mode X besar dihapus karena sama dengan **X**. Ketuk X untuk menyalakan, ketuk lagi untuk mematikan. Tombol Shizuku dan Kembalikan Normal dijadikan satu baris.
- **Optimasi performa dan perbaikan layar hitam/teks hilang saat scroll**:
  - Animasi halaman dan kartu tidak lagi memakai `fill-mode: both` (menahan seluruh halaman sebagai satu lapisan GPU raksasa); kini `backwards`.
  - Mode X: vinyet layar penuh tidak lagi menganimasikan `box-shadow` (digambar ulang tiap frame) dan tidak lagi menumpuk garis pindai kedua.
  - Garis CRT statis (sapuan bergerak dihapus), animasi latar `drift` dihapus, blur bar navigasi dihapus.
  - Pekerjaan berulang tiap 2 detik dikurangi: grafik mingguan hanya digambar di tab Profil, pangkat dihitung tiap 15 detik, dan variabel warna Aura hanya ditulis bila berubah.

## Sebelumnya di 2.11.0 (Armoury)
- **Profil Armoury** di Lobi: **Manual**, **Silent** (refresh rate 60 Hz + Jangan Ganggu, tanpa OPTIMEZ/Mode Game), **Performa** (OPTIMEZ, Mode Game, refresh maksimal, DND), dan **X** (= Mode X). Opsi di profil game yang diatur profil terkunci.
- **Telemetri Real-time**: grafik CPU, RAM, dan ping 2 menit terakhir di Lobi (bisa dimatikan di Game-Labs).
- **Aura Sync**: Suhu (otomatis), Statis, Napas, Pelangi, Siklus Warna, Strobo, Mati, dengan 3 kecepatan dan opsi Bingkai Penuh (garis kiri-kanan).
- **Pangkat Gamer** (8 tingkat, XP dari jam main, sesi, OPTIMEZ, Mode X, bench, pencapaian) dan **9 pencapaian baru** (total 19).
- **ROG Bench**: uji CPU integer, CPU float, memori, dan grafis; skor relatif + riwayat.
- **Tampilan grid** Perpustakaan Game (tombol di sebelah HAPUS).
- **Peringatan Suhu** (44°C ke atas, saat aplikasi terbuka), **Suara ROG** (sakelar), **Garis Pindai CRT**, **Kurangi Animasi**.
- **Server uji jaringan kustom** (host atau host:port), 3 tema aksen baru (Emas, Cyber, Sakura).
- Cadangan data mencakup data baru.

## Sebelumnya di 2.10.1
- Versi dinaikkan agar mudah dipastikan APK baru sudah terpasang: tab Profil harus menampilkan **v2.10.1**.

## Sebelumnya di 2.10.0
- **Mode Hitam Pekat dihapus** dari Game-Labs.
- **Efek Aura kini selalu aktif**: sakelarnya dihapus.



## Sebelumnya di 2.8.0
- **Update menimpa versi lama**: APK kini bisa ditandatangani dengan keystore tetap lewat GitHub Secrets (lihat bagian Build). Tanpa itu build tetap jalan dengan APK debug seperti sebelumnya.
- **Struktur proyek standar** (`app/src/main/...`), bisa dibuka langsung di Android Studio. Workflow tidak lagi memindah-mindahkan file.
- Perintah shell dipusatkan di `Shell.java` agar dipakai bersama oleh Activity dan Service.

## Baru di 2.7.1 (perbaikan dan pengerasan)
- **WebView dikunci**: akses file dimatikan dan navigasi ke luar `android_asset` diblokir, jadi halaman luar tidak bisa memakai jembatan `Native`.
- **Validasi input dari JS**: nama paket (launch, shortcut, Mode Game), host DNS, kecerahan, dan refresh rate kini diperiksa dan dibatasi di sisi native. Nama paket dari intent juga disaring saat aplikasi pertama dibuka, bukan hanya saat `onNewIntent`.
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

## Sebelumnya di 2.5.0
- **Perbaikan tema aksen saat Mode X aktif**: Mode X tidak lagi memaksa warna merah. Tombol, bingkai, vinyet denyut, garis Aura, dan banner Mode X semuanya mengikuti tema aksen yang dipilih (sebelumnya hanya cincin Skor Perangkat yang berubah). Warna bawaan ROG Merah tetap tampil merah seperti biasa.
- **3 tema aksen baru**: Magenta, Zamrud, dan Violet.

## Sebelumnya di 2.4.2
- **Perizinan tidak muncul lagi bila sudah lengkap**: layar "Siapkan DragonRiff" dilewati kalau izin Jangan Ganggu dan Ubah Setelan sudah aktif. Kalau layar itu muncul otomatis dan semua izin baru saja lengkap, layar menutup sendiri. Tombol "Periksa Izin Aplikasi" di Profil tetap bisa dipakai kapan saja.
- **Notifikasi ROG**: banner miring dengan ikon heksagon, efek kilau, teks glitch, dan garis hitung mundur, menggantikan toast untuk Kembalikan Normal dan Mode X. Cyan untuk normal, merah untuk Mode X, kuning bila ada yang belum berhasil. Dilengkapi suara blip logam singkat.
- Pesan "skala animasi, buffer log" saat mengembalikan normal dihapus, diganti banner singkat.

## Sebelumnya di 2.4.1
- **Suara Mode X** bergaya ROG. Saat dinyalakan: tiga ketukan cepat, sapuan naik, hantaman bass, akor berat, dua blip logam, lalu denting. Saat dimatikan: sapuan turun dan dentuman rendah. Disintesis di aplikasi, mengikuti volume media.

## Sebelumnya di 2.4.0
- **Dihapus dari setelan game**: Pengingat Istirahat dan Kecerahan Maksimal (juga dari Mode X).
- **Tombol Kembalikan Normal** di Lobi, di samping status Shizuku. Selalu tampil. Mengembalikan skala animasi dan buffer log yang diubah OPTIMEZ (butuh Shizuku). Kalau Mode X sedang aktif, tombol ini mematikan Mode X sekalian beserta semua yang ia ubah. Nilai asli animasi dipulihkan, dan nilai lain yang tidak pernah diubah OPTIMEZ tidak disentuh.

## Sebelumnya di 2.3.0
- **Suara pembuka** bergaya ROG: dengung rendah naik, lima nada "tung" tiap bilah equalizer, retakan glitch, sapuan naik, lalu hantaman bass dan denting saat bilah muat penuh. Disintesis langsung di aplikasi (tanpa file audio), mengikuti volume media. Ketuk layar pembuka untuk melewati, suara ikut berhenti.
- **Animasi pembuka wajib**: sakelar "Animasi Pembuka" di Game-Labs dihapus, animasi selalu tampil.
- **Mode X menyalakan semuanya**: di setiap game, semua opsi profil game otomatis aktif: OPTIMEZ Otomatis, Mode Game Performa, Jangan Ganggu, Refresh Rate Maksimal, dan Pembersih RAM. Saat Mode X dinyalakan, Mode Game Performa juga langsung dipasang untuk semua game di Lobi (butuh Shizuku), dan Mode X memberi tahu izin apa yang belum aktif. Sheet profil game menampilkan semua sakelar menyala dan terkunci selama Mode X aktif.
- Perbaikan: selesai bermain tidak lagi mematikan DND, refresh rate, atau Mode Game yang masih dipegang Mode X.

## Sebelumnya di 2.2.0 (ROG lebih dalam)
- **Efek Aura**: garis cahaya RGB mengalir di tepi atas dan bawah layar. Cyan saat dingin, kuning saat hangat, merah saat panas atau RAM hampir penuh, putih cepat saat OPTIMEZ berjalan. Halo tombol OPTIMEZ dan tepi kartu ikut berubah warna. Bisa dimatikan di Game-Labs.
- **Mode X**: tombol besar di Lobi. Menyalakan OPTIMEZ penuh, Jangan Ganggu, refresh rate maksimal, dan layar tetap menyala (sesuai izin yang ada). Seluruh antarmuka berubah merah menyala dengan vinyet berdenyut. Saat game dibuka, Mode Game dan DND ikut aktif. Matikan untuk mengembalikan semuanya.
- **Animasi pembuka** bergaya boot ROG: logo equalizer, teks glitch merah-cyan, garis pindai, dan bilah muat. Ketuk untuk melewati.

## Sebelumnya di 2.1.0
**Tema ROG**
- Desain baru bergaya Republic of Gamers: hitam pekat, aksen merah, sudut bersudut miring, tombol jajargenjang, tombol game berbentuk heksagon, font kondensed, dan latar garis diagonal.
- Tema aksen default sekarang **ROG Merah** (pilihan lain: Aura, Toxic, Amber, Samudra).
- Ikon aplikasi dan warna bilah sistem disesuaikan dengan tema.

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
- Integrasi **ADB nirkabel**: satu izin untuk semuanya. Setelah tersambung, semua izin (Jangan Ganggu, ubah setelan, DNS) diberikan otomatis.
- Tombol **OPTIMEZ** di Lobi, tanpa pengaturan: hapus sampah/cache semua aplikasi, tutup aplikasi latar, skala animasi 0, buffer log 64K. Tombol **Kembalikan Normal** memulihkan nilai asli.
- Per game: **OPTIMEZ Otomatis** (jalan sebelum game dibuka) dan **Mode Game Performa** (Android 12+).

## Tanpa ADB nirkabel
Hapus sampah (cache aplikasi sendiri dan trik sistem Android 8+) dan tutup aplikasi latar tetap jalan. Animasi, log, dan Mode Game butuh ADB nirkabel.

## Build
Unggah **seluruh isi zip dengan struktur foldernya** ke repo GitHub (jangan diratakan), lalu tab Actions > Build DragonRiff APK > Run workflow > unduh APK dari Artifacts.
Build memerlukan internet untuk mengunduh library ADB nirkabel (libadb-android, sun-security-android, Conscrypt).

### Tanda tangan tetap (agar update bisa menimpa versi lama, tanpa hapus data)
1. Jalankan `./buat-keystore.sh` sekali di PC atau Termux (butuh JDK/keytool). Skrip membuat `optimezriff.jks` dan `keystore-rahasia.txt`.
2. Di GitHub: Settings > Secrets and variables > Actions, buat 4 secret dari isi `keystore-rahasia.txt`: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Cadangkan `optimezriff.jks` di tempat aman dan hapus `keystore-rahasia.txt`. Jangan unggah keduanya ke repo (sudah ada di `.gitignore`). Kalau keystore hilang, update tidak bisa lagi menimpa aplikasi terpasang.
4. Jalankan workflow lagi. Dengan secret terisi, workflow membuat APK rilis bertanda tangan tetap (`app-release.apk`).

Catatan: sekali ini perlu **uninstall versi lama** karena tanda tangannya berbeda. Setelah itu update berikutnya langsung menimpa. Gunakan Cadangan data di Profil sebelum uninstall.
