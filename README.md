# Xsavé

Download video dan foto dari X (Twitter) gratis. Tinggal tempel link postingannya, pilih kualitas, langsung download.

- Gratis, tanpa login, tanpa iklan
- Ukuran APK cuma 623 KB, ringan di HP
- Preview semua foto/video di satu link, lengkap dengan resolusi dan ukuran file sebelum download
- Bisa juga lewat menu Bagikan dari aplikasi X ke Xsavé

Catatan: ini khusus buat yang belum centang biru. Yang sudah centang biru kan sudah bisa download langsung dari X. Yang mau-mau aja, tidak maksa. Kalau tidak mau install aplikasi, bisa juga via web, sama saja tinggal tempel link lalu download.

## Cara install

1. Download `Xsave.apk` dari halaman Releases repo ini (versi terbaru v2.1, 623 KB).
2. Buka file APK-nya di HP Android, izinkan install dari sumber ini kalau diminta.
3. Buka Xsavé, tempel link postingan X, pilih kualitas, download. File tersimpan di folder Download.

Tidak bisa untuk akun privat atau konten yang dibatasi umur.

## Source

Source Android native (Java) ada di folder `src/`. Build manual pakai Android SDK command line: compile `MainActivity.java`, package dengan `AndroidManifest.xml` dan folder `res/`, lalu sign APK-nya. File font dan gambar header tidak ikut di repo ini.

Dibuat oleh db.
