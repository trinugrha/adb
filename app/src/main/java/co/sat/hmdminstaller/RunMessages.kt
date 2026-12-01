package co.sat.hmdminstaller

/**
 * Judul proses yang dijalankan melalui tombol. Dipakai sebagai judul HEAD di log, judul popup hasil,
 * dan kunci untuk memilih teks di [RunMessages].
 */
object RunTitle {
    const val PAIR = "Pair"
    const val PAIR_QR = "Pair dengan QR"
    const val CONNECT = "Connect"
    const val CONNECT_USB = "Connect USB"
    const val DISCONNECT = "Disconnect"
    const val INSTALL = "Pasang Aplikasi"
    const val SET_OWNER = "Aktifkan MDM Mode"
    const val INSTALL_AND_OWNER = "Pasang Aplikasi + Aktifkan MDM Mode"
    const val CLEAR_KASPERSKY = "Hapus Data Aplikasi Kaspersky"
    const val UNINSTALL_KASPERSKY = "Uninstall Aplikasi Kaspersky"
    const val ENABLE_TCPIP = "Aktifkan Mode Nirkabel"
    const val CHECK_OWNER = "Periksa Status MDM Mode"
    const val CHECK_STATUS = "Periksa Status"

    /** Proses yang memasang APK ("Pasang Aplikasi" saja atau bersama "Aktifkan MDM Mode"). */
    fun isInstall(title: String) = title == INSTALL || title == INSTALL_AND_OWNER
}

/** Teks popup hasil proses. Murni (tanpa state), supaya [MainActivity] hanya mengurus tampilan. */
object RunMessages {

    /**
     * Peringatan bahwa MDM Mode tidak dapat dibatalkan. Satu sumber untuk popup konfirmasi "Aktifkan MDM Mode" dan
     * "Pasang Aplikasi + Aktifkan MDM Mode", supaya kalimatnya tidak berbeda.
     */
    const val OWNER_WARNING =
        "Perhatian: MDM Mode tidak dapat dinonaktifkan melalui aplikasi ini. " +
            "Satu-satunya cara adalah reset pabrik perangkat target, dan semua datanya akan hilang. " +
            "Sebelum lanjut, hapus terlebih dahulu semua akun (Google dan lainnya) dari perangkat target."

    /**
     * Isi popup gagal untuk proses tanpa baris ✗ (Pair dengan QR habis waktu, tidak ada perangkat target di port USB):
     * butir "Penyebab", daftar "Periksa" ([checklist]), kemudian [AdbMessages.SEE_LOG]. Satu bentuk dengan popup gagal biasa.
     */
    fun failureWithCause(cause: String, checklist: String): String =
        "Penyebab:\n• ${cause.replaceFirstChar { it.uppercase() }}\n\n$checklist\n\n${AdbMessages.SEE_LOG}"

    /** Daftar "Periksa" berbutir; satu bentuk untuk semua popup gagal. */
    private fun checklist(vararg items: String): String =
        "Periksa:\n" + items.joinToString("\n") { "• $it" }

    /** Judul popup bila isian IP / port (dan kode pairing) tidak sesuai standar (Pair dan Connect). */
    const val INVALID_ADDRESS_TITLE = "Isian Belum Benar"

    /** Saran untuk isian yang salah. Satu sumber untuk baris ✗ di log dan popup; [pair] = kode pairing ikut diisi. */
    fun invalidInputAdvice(pair: Boolean): String =
        "Ketik ulang ${if (pair) "IP, port, dan kode pairing" else "IP dan port"} persis seperti yang tampil di layar perangkat target, kemudian coba kembali"

    /** Standar isian; ditampilkan sebagai daftar "Periksa" di popup format tidak valid. */
    private fun inputStandard(pair: Boolean): String = checklist(
        "IP: empat angka dipisah titik, setiap angka antara 0 dan 255 (contoh: 192.168.1.20)",
        "Port: angka saja, antara 1 dan 65535 (contoh: 37215)",
        *(if (pair) arrayOf("Kode pairing: tepat 6 angka (contoh: 123456)") else arrayOf<String>())
    )

    /** Isi popup format tidak valid: butir "Penyebab" per isian yang salah, saran, kemudian standar formatnya. */
    fun invalidInput(problems: List<String>, pair: Boolean): String =
        "Penyebab:\n" + problems.joinToString("\n") { "• $it" } +
            "\n\nLangkah berikutnya: ${invalidInputAdvice(pair)}.\n\n${inputStandard(pair)}\n\n${AdbMessages.SEE_LOG}"

    /** Daftar "Periksa" untuk Pair dengan QR; satu teks digunakan popup waktu habis dan popup proses gagal. */
    val QR_PAIR_CHECKLIST = checklist(
        "Layar \"Pair device with QR code\" di perangkat target masih terbuka dan kamera mengarah ke QR di perangkat ini",
        "Kedua perangkat menggunakan Wi-Fi yang sama (bukan Wi-Fi tamu)"
    )

    /** Daftar "Periksa" saat tidak ada perangkat target di port USB (popup Connect USB sebelum proses dimulai). */
    val NO_USB_TARGET_CHECKLIST = checklist(
        "Kabel OTG terpasang dengan kuat di perangkat target (coba lepaskan kemudian sambungkan kembali)",
        "USB debugging di perangkat target sudah aktif",
        "Mode USB di perangkat target dipilih \"Transfer file\""
    )

    /**
     * Daftar "Periksa" pada popup gagal untuk proses [title]; kosong bila tidak perlu. [installFailed] hanya berlaku
     * untuk "Pasang Aplikasi + Aktifkan MDM Mode": false (APK terpasang semua) berarti yang gagal langkah MDM Mode,
     * jadi daftarnya menggunakan daftar "Aktifkan MDM Mode".
     */
    fun failureHint(title: String, installFailed: Boolean = true): String = when (title) {
        RunTitle.PAIR_QR -> QR_PAIR_CHECKLIST
        RunTitle.PAIR -> checklist(
            "IP, port, dan kode 6 angka sama persis dengan layar \"Pair device with pairing code\" di perangkat target",
            "Kode masih berlaku (jika sudah lama, tutup kemudian buka kembali layar itu untuk mendapat kode baru)",
            "Kedua perangkat menggunakan Wi-Fi yang sama"
        )
        RunTitle.CONNECT_USB -> checklist(
            "Kabel USB terpasang dengan kuat di kedua perangkat",
            "Izin akses USB di layar perangkat ini sudah dijawab \"Izinkan\"",
            "\"Izinkan USB debugging?\" di perangkat target sudah dijawab \"OK\" (centang \"Selalu izinkan\")",
            "Mode USB di perangkat target dipilih \"Transfer file\""
        )
        RunTitle.CONNECT -> checklist(
            "IP dan port sama dengan layar utama Wireless debugging di perangkat target (port berubah setiap Wireless debugging diaktifkan ulang)",
            "Kedua perangkat menggunakan Wi-Fi yang sama",
            "Perangkat target sudah pernah di-pair (jika belum, ketuk \"Pair\" terlebih dahulu)"
        )
        RunTitle.INSTALL_AND_OWNER ->
            if (installFailed) failureHint(RunTitle.INSTALL) else failureHint(RunTitle.SET_OWNER)
        RunTitle.INSTALL -> checklist(
            "Layar perangkat target menyala dan koneksi masih tersambung",
            "Penyimpanan perangkat target masih cukup",
            "Versi APK sama atau lebih baru dari yang terpasang di perangkat target",
            "Jika ada pertanyaan di layar perangkat target, pilih setuju / izinkan"
        )
        RunTitle.SET_OWNER -> checklist(
            "Semua akun (Google dan lainnya) sudah dihapus dari perangkat target",
            "Perangkat target masih baru atau baru direset pabrik",
            "Belum ada aplikasi lain yang menggunakan MDM Mode di perangkat target"
        )
        RunTitle.CLEAR_KASPERSKY -> checklist(
            "Perangkat ini masih tersambung ke perangkat target",
            "Aplikasi Kaspersky masih terpasang di perangkat target"
        )
        RunTitle.UNINSTALL_KASPERSKY -> checklist(
            "Aplikasi Admin Kaspersky sudah dinonaktifkan di perangkat target (Langkah 2)",
            "Aplikasi Kaspersky masih terpasang di perangkat target"
        )
        RunTitle.ENABLE_TCPIP -> checklist(
            "Kabel USB masih terpasang dengan kuat",
            "Layar perangkat target menyala dan USB debugging masih aktif"
        )
        RunTitle.DISCONNECT -> ""
        else -> checklist(
            "Perangkat ini masih tersambung ke perangkat target"
        )
    }

    /**
     * Isi popup berhasil untuk proses [title]; null bila prosesnya tidak punya popup. [connNow] alamat tersambung,
     * [inst] ringkasan instalasi terakhir.
     */
    fun success(title: String, connNow: String?, inst: AdbController.InstallSummary?): String? {
        val nextAfterConnect = "Langkah berikutnya: ${AdbMessages.NEXT_AFTER_CONNECT}."
        val installed =
            if (inst != null && inst.total > 0) "${inst.total} APK berhasil dipasang" else "Semua APK berhasil dipasang"
        return when (title) {
            RunTitle.PAIR ->
                "Perangkat ini berhasil dipasangkan (pair) dengan perangkat target.\n\nLangkah berikutnya: ${AdbMessages.NEXT_AFTER_PAIR}."
            RunTitle.PAIR_QR ->
                if (connNow != null) "Pair berhasil, dan perangkat ini sudah tersambung ke $connNow.\n\n$nextAfterConnect"
                else {
                    "Pair berhasil, tetapi nomor port untuk Connect belum ditemukan otomatis." +
                        "\n\nLangkah berikutnya: ${AdbMessages.CONNECT_MANUALLY}."
                }
            RunTitle.CONNECT -> "Perangkat ini sudah tersambung ke ${connNow ?: "perangkat target"}.\n\n$nextAfterConnect"
            RunTitle.CONNECT_USB -> "Perangkat ini sudah tersambung ke perangkat target melalui kabel USB.\n\n$nextAfterConnect"
            RunTitle.DISCONNECT ->
                "Koneksi ke perangkat target sudah diputus." +
                    "\n\nLangkah berikutnya: jika ingin menyambung kembali, gunakan ${AdbMessages.HOW_TO_CONNECT}."
            RunTitle.INSTALL -> "$installed di perangkat target."
            RunTitle.SET_OWNER -> "MDM Mode sudah aktif di perangkat target, dan HMDM menjadi pengelolanya."
            RunTitle.INSTALL_AND_OWNER -> "$installed, dan MDM Mode sudah aktif di perangkat target dengan HMDM sebagai pengelolanya."
            RunTitle.CLEAR_KASPERSKY -> "Data dan pengaturan aplikasi Kaspersky berhasil dihapus dari perangkat target."
            RunTitle.UNINSTALL_KASPERSKY -> "Aplikasi Kaspersky berhasil di-uninstall dari perangkat target."
            // Sesi USB masih tersambung (connNow ada) = mode nirkabel sudah aktif sebelumnya dan tidak diubah; sama dengan
            // baris ✓ di log ("sudah aktif ... tidak perlu diubah kembali"). Setelah diaktifkan, sesi USB putus (connNow null).
            RunTitle.ENABLE_TCPIP -> {
                val head =
                    if (connNow != null) "Mode nirkabel sudah aktif di perangkat target, sehingga tidak perlu diaktifkan kembali."
                    else "Mode nirkabel di perangkat target sudah aktif."
                "$head\n\nLangkah berikutnya: ${AdbMessages.nextAfterTcpip(AdbController.TCPIP_PORT)}."
            }
            else -> null
        }
    }
}
