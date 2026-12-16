#!/usr/bin/env bash
# Membuat keystore tetap untuk menandatangani APK OptimezRiff. Jalankan SEKALI di PC/Termux (butuh keytool).
# Simpan hasilnya baik-baik: kalau keystore hilang, update tidak bisa lagi menimpa aplikasi yang terpasang.
set -e
command -v keytool >/dev/null || { echo "keytool tidak ditemukan. Pasang JDK dulu."; exit 1; }
PASS=$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 20)
ALIAS=optimezriff
keytool -genkeypair -keystore optimezriff.jks -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 36500 \
  -storepass "$PASS" -keypass "$PASS" -dname "CN=OptimezRiff, O=OptimezRiff, C=ID" >/dev/null 2>&1
B64=$(base64 -w0 optimezriff.jks 2>/dev/null || base64 optimezriff.jks | tr -d '\n')
{
  echo "Isi 4 Secret ini di GitHub: Settings > Secrets and variables > Actions > New repository secret"
  echo
  echo "KEYSTORE_PASSWORD = $PASS"
  echo "KEY_PASSWORD      = $PASS"
  echo "KEY_ALIAS         = $ALIAS"
  echo "KEYSTORE_BASE64   = $B64"
} > keystore-rahasia.txt
echo "Selesai. Berkas dibuat: optimezriff.jks dan keystore-rahasia.txt"
echo "1) Salin 4 nilai di keystore-rahasia.txt ke GitHub Secrets."
echo "2) Cadangkan optimezriff.jks ke tempat aman. JANGAN diunggah ke repo."
echo "3) Hapus keystore-rahasia.txt setelah selesai."
