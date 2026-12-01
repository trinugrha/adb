# HMDM Installer (Android)

Port dari HMDM ADB Installer v3 (Windows) ke aplikasi Android. Perangkat teknisi menjadi "komputer ADB":
pair + connect melalui Wireless debugging ke perangkat target, memasang APK, kemudian `dpm set-device-owner`.
Tidak butuh adb.exe / PC.

## Cara membangun APK
**Opsi A – Android Studio:** File › Open folder ini › tunggu sync › Build › Build APK(s).
Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

**Opsi B – GitHub Actions:** lihat bagian *Build rilis* di bawah (workflow kini membuat APK rilis bertanda tangan, bukan debug).

## Build rilis (bertanda tangan)
APK debug dapat dibaca melalui `run-as` (kunci ADB dan hash PIN), sehingga untuk penggunaan oleh teknisi, gunakan build rilis.
1. Buat keystore sekali saja dan simpan cadangannya (bila hilang, aplikasi tidak dapat diperbarui):
   `keytool -genkeypair -v -keystore hmdm-release.jks -alias hmdm -keyalg RSA -keysize 2048 -validity 10000`
2. Di GitHub: Settings › Secrets and variables › Actions, isi `HMDM_KEYSTORE_B64` (`base64 -w0 hmdm-release.jks`),
   `HMDM_KEYSTORE_PASSWORD`, `HMDM_KEY_ALIAS`, `HMDM_KEY_PASSWORD`.
3. Actions › "Build APK" › Run workflow (atau push tag `v*`). Artifact: `HMDM-Installer-release-apk`.
4. Lokal: ekspor `HMDM_KEYSTORE_FILE` (path), `HMDM_KEYSTORE_PASSWORD`, `HMDM_KEY_ALIAS`, `HMDM_KEY_PASSWORD`, kemudian
   `gradle :app:assembleRelease`.
5. APK debug dan rilis berbeda tanda tangan: uninstall versi debug terlebih dahulu. Kunci ADB dibuat ulang, sehingga perangkat target perlu di-pair ulang.

## Cara penggunaan
1. Pasang APK ini di perangkat teknisi (izinkan "install dari sumber tidak dikenal").
2. Perangkat target: Opsi Developer › Wireless debugging (satu Wi-Fi dengan perangkat teknisi) › "Pair device with pairing code".
3. Isi IP, Port pairing, kode › **Pair**. Kemudian isi IP + Port connect (layar utama Wireless debugging) › **Connect**.
   **Alternatif tanpa mengetik: Pair dengan QR.** Ketuk **Pair dengan QR code (scan)** → QR tampil di perangkat teknisi. Di perangkat target: Wireless debugging › *Pair device with QR code* › arahkan kamera ke QR itu. Aplikasi menemukan IP/port pairing melalui mDNS, mengisi kolom IP, port, dan kode pairing otomatis, melakukan Pair, kemudian mencari port connect dan Connect otomatis (bila port tidak ketemu, isi manual kemudian Connect). Butuh satu jaringan Wi-Fi yang mengizinkan mDNS (client isolation harus nonaktif). Memakai library zxing-core untuk membuat QR.
4. **1 · Instalasi Aplikasi**: ketuk area "Pilih File APK Di Sini" (dapat memilih lebih dari satu file). Daftar aplikasi yang akan dipasang (nama + ukuran) tampil di bawahnya; ketuk ikon tempat sampah untuk membuang satu APK dari daftar. Kemudian **Pasang Aplikasi**.
5. **2 · Atur Hak Akses**: pastikan semua akun (Google dan lainnya) di perangkat target sudah dihapus, periksa Status MDM Mode, kemudian **Aktifkan MDM Mode**.
6. Atau gunakan **Proses Otomatis** (hanya Pasang Aplikasi + Aktifkan MDM Mode; Pair & Connect harus sudah dilakukan lebih dahulu). Kartu **Uninstall Aplikasi Kaspersky** berisi 3 langkah: hapus data, nonaktifkan Aplikasi Admin Kaspersky di perangkat (manual), kemudian uninstall.

Selama belum terhubung (Pair+Connect / USB), tombol **Pasang Aplikasi**, **Aktifkan MDM Mode**, **Pasang Aplikasi + Aktifkan MDM Mode**, **Hapus Data Aplikasi Kaspersky** dan **Uninstall Aplikasi Kaspersky** nonaktif (redup, tidak dapat ditekan); otomatis aktif setelah terhubung dan nonaktif kembali bila koneksi terputus.

Syarat device owner: perangkat target baru / baru saja direset ke pengaturan pabrik dan belum ada akun (Google dan lain-lain).
Satu perangkat tidak dapat memasang dirinya sendiri sebagai device owner dengan cara ini kecuali IP diisi 127.0.0.1 dan
syarat di atas terpenuhi.

## Pengaturan aplikasi & versi
Ketuk ikon **gerigi** di kartu **Informasi Status** (pojok kanan atas kartu) untuk mengubah daftar aplikasi dan versi yang diharapkan pada daftar periksa Status Instalasi, tanpa build ulang.
- Ikon **+** di samping gerigi (kartu Informasi Status) membuka Pengaturan Model Perangkat (tampilan sama dengan Pengaturan Aplikasi dan Versi): tambah/hapus model per jenis (disimpan di `ModelStore.kt`), dengan tombol Export/Import JSON (`model-perangkat.json`); hasil Import baru berlaku setelah Simpan.
- Saat **Periksa Status** ditekan, model perangkat target dibaca (`ro.product.model`) dan jenis dipilih otomatis sesuai daftar di Pengaturan Model Perangkat (daftar bawaan kosong; isi sendiri atau Import). Model di luar daftar ditampilkan "tidak dikenal"; Status Instalasi dan Status Izin tetap "Belum diperiksa" (perintah periksa tidak dijalankan) sampai model ditambahkan ke daftar kemudian **Periksa Status** ditekan kembali.
- Pilih jenis perangkat (POS / TABLET / PDA), ubah kolom versionName per aplikasi. Kolom kosong = aplikasi hanya diperiksa terpasang.
- **+ Tambah aplikasi**: isi nama paket (mis. `com.contoh.app`) dan versi (wajib diisi). Setelah ditambahkan, versi dapat dikosongkan melalui ikon pensil (aplikasi hanya diperiksa terpasang).
- Ikon **sampah** di samping setiap aplikasi: hapus dari daftar jenis itu.
- **Reset ke bawaan** mengembalikan daftar dan versi jenis yang dipilih ke nilai di `DeviceCatalog.kt` (`DEVICE_PACKAGES`, `EXPECTED_VERSIONS`).
- Semua perubahan baru disimpan saat menekan **Simpan** (Batal = dibuang). Penyimpanan: `VersionStore.kt`.

## Opsi USB debugging (kabel)
Alternatif tanpa Wi-Fi / Pair:
1. Perangkat target: Opsi Developer › aktifkan **USB debugging** (mode USB: Transfer file).
2. Sambungkan perangkat target ke perangkat teknisi menggunakan kabel OTG (perangkat teknisi = USB host).
3. Di kartu **USB Debugging (Kabel)** ketuk **Pilih Perangkat**; izinkan akses USB di perangkat teknisi, kemudian di perangkat target
   setujui dialog "Izinkan USB debugging?" (centang "Selalu izinkan").
4. Lanjut seperti biasa: Pasang APK, set-device-owner, atau Proses Otomatis.
Cara kerja: paket ADB dikirim melalui soket loopback kemudian diteruskan ke endpoint bulk USB (`UsbAdbBridge.kt`).

## Login PIN
- PIN 4 digit. PIN awal: **4321** (dibuat otomatis saat pertama kali dibuka). Untuk mengganti PIN, ubah `DEFAULT_PIN` di `PinStore.kt` kemudian build ulang.
- Setelah itu setiap buka aplikasi harus memasukkan PIN (otomatis diperiksa setelah digit ke-4; PIN benar langsung masuk).
- Tombol **Keluar** (header) meminta konfirmasi, kemudian memutus koneksi ADB, menghentikan service, mengosongkan daftar APK, dan menutup aplikasi (daftar APK juga selalu dikosongkan saat aplikasi dibuka baru; hanya dipulihkan bila Android membuat ulang layar setelah proses dinonaktifkan sistem) dan menghapusnya dari daftar aplikasi terbaru. Aplikasi tetap terkunci PIN saat dibuka kembali.
- **Timer sesi** di status bar header menghitung mundur 30 menit sejak login (TIDAK direset oleh sentuhan layar; ditahan/di-pause di sisa waktu
  saat operasi install/pair berjalan, kemudian lanjut menghitung setelah selesai, tidak direset ke 30 menit). Waktu habis → terkunci otomatis. Batas waktu: `LOCK_TIMEOUT_MS` di `MainActivity.kt`.
- Salah 5 kali berturut-turut → terkunci sementara (30 detik, kemudian 1, 2, 4 menit ... maks 15 menit).
- PIN disimpan sebagai hash PBKDF2-SHA256 + salt (`PinStore.kt`), bukan teks asli.
- Kunci terkunci sementara kemudian perangkat di-reboot: lama kunci diulang penuh setelah reboot (mengubah jam sistem tidak mempercepatnya).
- Kunci privat ADB (`adb_key.pk8`) dibungkus AES-GCM dengan kunci Android Keystore (`KeyVault.kt`). Bila Keystore di perangkat tidak dapat digunakan, kunci disimpan seperti biasa. Kunci lama (teks biasa) otomatis dibungkus saat aplikasi dibuka. Bila bungkusan tidak dapat dibuka (mis. data aplikasi dipulihkan ke perangkat lain), kunci ADB dibuat ulang dan perangkat target harus di-pair ulang.

## Format log
Setiap proses tampil sebagai satu blok berwarna: judul + jam, isi, kemudian penutup berisi nama proses dan lama waktunya.
```
── Pasang Aplikasi · 14:02:11
[1/2] hmdm-launcher.apk (12.3 MB)
> adb install -r hmdm-launcher.apk
✓ Berhasil dipasang · 4.2 detik
[2/2] agent.apk (3.1 MB)
> adb install -r agent.apk
✗ Gagal: versi lebih rendah dari yang terpasang (INSTALL_FAILED_VERSION_DOWNGRADE)
Ringkasan: 1 APK berhasil dipasang, 1 gagal (dari 2 APK)
✗ agent.apk: versi lebih rendah dari yang terpasang
✗ Gagal: Pasang Aplikasi · 6.0 detik
```
Contoh proses Pair (manual): IP connect terisi otomatis dari IP pairing, port connect diisi teknisi.
```
── Pair · 14:01:40
> adb pair 192.168.1.20:37215 ******
✓ Pair berhasil dengan 192.168.1.20:37215
IP untuk Connect sudah diisi otomatis: 192.168.1.20
Berikutnya: isi port di kolom Connect (ada di layar utama Wireless debugging di perangkat target), kemudian ketuk "Connect"
✓ Selesai: Pair · 1.3 detik
```
Output mentah perangkat target (baris rincian) hanya ditampilkan bila menambah informasi: stack trace, baris "Performing ...", dan baris yang mengulang alasan di atasnya dibuang. Proses baru selalu didahului satu baris kosong. Baris yang terlipat sejajar dengan isi pesan.

Penyebab teknis (alasan putus koneksi, galat tak terduga, jejak crash) tampil di baris rincian abu-abu di bawah baris ✗ / !, bukan di dalamnya. Baris rincian yang terlalu panjang dipotong dan diakhiri "…".

Nama tombol di pesan log, popup, dan Toast ditulis dengan kutip ganda (ketuk "Periksa Status"); penyebab putus koneksi di popup berbahasa non-teknis, rincian teknisnya hanya di log.

Popup gagal memecah baris ✗: alasan singkat menjadi butir "Penyebab", kalimat saran menjadi "Langkah berikutnya", kemudian daftar "Periksa".

Frasa yang berulang (cara menyambung, petunjuk setelah terhubung dan setelah Pair, petunjuk Connect manual, alasan Pair dengan QR habis waktu, penutup "Rincian lengkap ada di log", peringatan model tidak dikenal) hanya ditulis sekali di `AdbMessages`, sehingga log, popup, dan teks status selalu sama.

Warna ditentukan oleh `LogLevel`, format angka oleh `Fmt`. Aturan penulisan pesan ada di KDoc `LogLevel.kt`.

## Catatan teknis
- ADB menggunakan library [libadb-android](https://github.com/MuntashirAkon/libadb-android) (JitPack) + Conscrypt (TLS 1.3).
- Kunci/sertifikat ADB dibuat sekali (`AdbManager.kt`) dan disimpan; pairing terikat pada kunci ini.
- Install = `cmd package install -r -S <ukuran>` melalui stream `exec:` (setara `adb install -r`).
- Package id `co.sat.hmdminstaller`, minSdk 28 (Android 9+), build debug dan rilis.

## Catatan verifikasi
Revisi terakhir kode ini diperiksa dan diedit tanpa Android SDK/Maven, sehingga belum dikompilasi atau diuji di perangkat.
Jalankan workflow *Build Debug* terlebih dahulu setelah mengganti kode. Bila ada error, periksa terutama `AdbManager.kt` / `AdbController.kt`
(nama method libadb-android) dan versi `libadb-android` di `app/build.gradle.kts` (periksa tag terbaru di JitPack).

## Panduan tampilan (UI)
Semua ukuran, jarak, dan warna diambil dari resource, termasuk untuk tampilan yang dibuat melalui kode Kotlin. Jangan menulis angka langsung seperti `12 * density` atau `textSize = 14f`, dan jangan menggunakan `Color.rgb(...)`.
- **Jarak**: `space_xs 4 · sm 8 · md 12 · lg 16 · xl 20 · 2xl 24` dp (`dimens.xml`). Di Kotlin: `px(R.dimen.space_md)`.
- **Teks**: `text_caption 12 · body 14 · card_title 16 · dialog_title 18 · title 20` sp. Di Kotlin: `setTextSizeRes(R.dimen.text_body)`. Angka PIN menggunakan `text_pin_digit`.
- **Garis & elevasi**: `stroke_width`, `stroke_width_strong`, `overlay_elevation`, `dialog_elevation`.
- **Warna**: `colors.xml`; gaya komponen: `themes.xml`.

## Gaya kode
- Konfigurasi editor di `.editorconfig` (UTF-8, LF, indentasi 4 spasi, maks. 150 karakter per baris Kotlin).
- Belum ada workflow lint otomatis (`.github/workflows` hanya berisi `build-debug.yml` dan `build-apk.yml`). Batas 150 karakter
  per baris dijaga manual melalui `.editorconfig`.
