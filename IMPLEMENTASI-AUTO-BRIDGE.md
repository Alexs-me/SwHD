# Implementasi otomatis SwCiputih

## Perubahan
- SelfHostManager sekarang otomatis menjalankan SelfHostService dan menghubungkan socket bridge saat aplikasi dibuka.
- Bridge yang masih hidup tetap dipakai ulang; service baru hanya dimulai jika bridge lama tidak valid.
- Tombol start/reconnect manual tetap tersedia sebagai fallback jika Android menghentikan service atau runtime gagal dimulai.
- FFmpeg membatasi encoder ke 2 thread dan memakai log level warning untuk mengurangi beban paralel/log pada perangkat mobile.

## Catatan teknis
- Pairing WhatsApp tetap memerlukan persetujuan pengguna melalui QR atau kode pairing. Otomatisasi hanya menghilangkan klik manual untuk menyalakan bot dan menghubungkan bridge; aplikasi tidak dapat menautkan akun WhatsApp tanpa tindakan pemilik akun.
- Runtime Node/Baileys berjalan di foreground service terpisah seperti implementasi WAstatus.
- Build Android belum dijalankan dalam lingkungan ini; lakukan build dan uji di perangkat ARM64.
