package co.sat.hmdminstaller

/**
 * Judul proses yang dijalankan lewat tombol. Dipakai sebagai judul HEAD di log, judul popup hasil,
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
    const val CHECK_OWNER = "Cek Status MDM Mode"
    const val CHECK_STATUS = "Cek Status"

    /** Proses yang memasang APK ("Pasang Aplikasi" saja atau bersama "Aktifkan MDM Mode"). */
    fun isInstall(title: String) = title == INSTALL || title == INSTALL_AND_OWNER
}

/** Teks popup hasil proses. Murni (tanpa state), supaya [MainActivity] hanya mengurus tampilan. */
object RunMessages {

    /**
     * Peringatan bahwa MDM Mode tidak bisa dibatalkan. Satu sumber untuk popup konfirmasi "Aktifkan MDM Mode" dan
     * "Pasang Aplikasi + Aktifkan MDM Mode", supaya kalimatnya tidak berbeda.
     */
    const val OWNER_WARNING =
        "Perhatian: setelah aktif, MDM Mode hanya bisa dimatikan dengan mereset HP target ke pengaturan pabrik. " +
            "Sebelum lanjut, pastikan semua akun (Google dan lainnya) di HP target sudah dihapus."

    /**
     * Isi popup gagal untuk proses tanpa baris ✗ (Pair dengan QR habis waktu, tidak ada HP target di port USB):
     * butir "Penyebab", daftar "Periksa" ([checklist]), lalu [AdbMessages.SEE_LOG]. Satu bentuk dengan popup gagal biasa.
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
        "Isi ulang ${if (pair) "IP, port, dan kode pairing" else "IP dan port"} sesuai yang tampil di HP target, lalu coba lagi"

    /** Standar isian; ditampilkan sebagai daftar "Periksa" di popup format tidak valid. */
    private fun inputStandard(pair: Boolean): String = checklist(
        "IP: empat angka 0–255 dipisah titik, contoh 192.168.1.20",
        "Port: angka saja, 1–65535, contoh 37215",
        *(if (pair) arrayOf("Kode pairing: tepat 6 angka, contoh 123456") else arrayOf<String>())
    )

    /** Isi popup format tidak valid: butir "Penyebab" per isian yang salah, saran, lalu standar formatnya. */
    fun invalidInput(problems: List<String>, pair: Boolean): String =
        "Penyebab:\n" + problems.joinToString("\n") { "• $it" } +
            "\n\nLangkah berikutnya: ${invalidInputAdvice(pair)}.\n\n${inputStandard(pair)}\n\n${AdbMessages.SEE_LOG}"

    /** Daftar "Periksa" untuk Pair dengan QR; satu teks dipakai popup waktu habis dan popup proses gagal. */
    val QR_PAIR_CHECKLIST = checklist(
        "Layar \"Pair device with QR code\" di HP target masih terbuka dan kameranya mengarah ke QR",
        "HP target dan HP ini memakai Wi-Fi yang sama (bukan Wi-Fi tamu)"
    )

    /** Daftar "Periksa" saat tidak ada HP target di port USB (popup Connect USB sebelum proses dimulai). */
    val NO_USB_TARGET_CHECKLIST = checklist(
        "Kabel OTG tertancap kuat di HP target",
        "USB debugging sudah dinyalakan di Opsi Developer HP target",
        "Mode USB di HP target diset ke \"Transfer file\""
    )

    /**
     * Daftar "Periksa" pada popup gagal untuk proses [title]; kosong bila tidak perlu. [installFailed] hanya berlaku
     * untuk "Pasang Aplikasi + Aktifkan MDM Mode": false (APK terpasang semua) berarti yang gagal langkah MDM Mode,
     * jadi daftarnya memakai daftar "Aktifkan MDM Mode".
     */
    fun failureHint(title: String, installFailed: Boolean = true): String = when (title) {
        RunTitle.PAIR_QR -> QR_PAIR_CHECKLIST
        RunTitle.PAIR -> checklist(
            "IP, port, dan kode 6 angka sama persis dengan yang tampil di layar \"Pair device with pairing code\" di HP target",
            "Kode belum kedaluwarsa (tutup lalu buka lagi layar itu untuk mendapat kode baru)",
            "HP target dan HP ini memakai Wi-Fi yang sama"
        )
        RunTitle.CONNECT_USB -> checklist(
            "Kabel USB tertancap kuat",
            "Izin akses USB di layar HP ini sudah dijawab \"Izinkan\"",
            "Pertanyaan \"Izinkan USB debugging?\" di HP target sudah disetujui (centang \"Selalu izinkan\")",
            "Mode USB di HP target diset ke \"Transfer file\""
        )
        RunTitle.CONNECT -> checklist(
            "IP dan port sama dengan yang tampil di layar utama Wireless debugging HP target",
            "HP target dan HP ini memakai Wi-Fi yang sama",
            "HP target sudah pernah di-pair (bila belum, lakukan Pair dulu)"
        )
        RunTitle.INSTALL_AND_OWNER ->
            if (installFailed) failureHint(RunTitle.INSTALL) else failureHint(RunTitle.SET_OWNER)
        RunTitle.INSTALL -> checklist(
            "Layar HP target menyala dan koneksi masih tersambung",
            "Penyimpanan HP target masih cukup",
            "Versi APK tidak lebih lama dari yang sudah terpasang",
            "Jika ada pertanyaan di layar HP target, pilih setuju"
        )
        RunTitle.SET_OWNER -> checklist(
            "Semua akun (Google dan lainnya) di HP target sudah dihapus",
            "HP target baru, atau baru saja di-reset ke pengaturan pabrik",
            "Tidak ada aplikasi lain yang sudah memakai MDM Mode di HP target"
        )
        RunTitle.CLEAR_KASPERSKY -> checklist(
            "Koneksi ke HP target masih tersambung",
            "Aplikasi Kaspersky masih terpasang di HP target"
        )
        RunTitle.UNINSTALL_KASPERSKY -> checklist(
            "Aplikasi Admin Kaspersky sudah dimatikan di HP target (Langkah 2)",
            "Aplikasi Kaspersky masih terpasang di HP target"
        )
        RunTitle.ENABLE_TCPIP -> checklist(
            "Kabel USB masih terpasang kuat",
            "Layar HP target menyala dan USB debugging masih aktif"
        )
        RunTitle.DISCONNECT -> ""
        else -> checklist(
            "Koneksi ke HP target masih tersambung"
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
                "HP ini berhasil di-pair dengan HP target.\n\nLangkah berikutnya: ${AdbMessages.NEXT_AFTER_PAIR}."
            RunTitle.PAIR_QR ->
                if (connNow != null) "Pair berhasil, dan HP ini sudah tersambung ke $connNow.\n\n$nextAfterConnect"
                else "Pair berhasil, tetapi port untuk Connect belum ditemukan otomatis.\n\nLangkah berikutnya: ${AdbMessages.CONNECT_MANUALLY}."
            RunTitle.CONNECT -> "HP ini sudah tersambung ke ${connNow ?: "HP target"}.\n\n$nextAfterConnect"
            RunTitle.CONNECT_USB -> "HP ini sudah tersambung ke HP target lewat kabel USB.\n\n$nextAfterConnect"
            RunTitle.DISCONNECT -> "Koneksi ke HP target sudah diputus.\n\nLangkah berikutnya: untuk menyambung lagi, gunakan ${AdbMessages.HOW_TO_CONNECT}."
            RunTitle.INSTALL -> "$installed di HP target."
            RunTitle.SET_OWNER -> "MDM Mode sudah aktif di HP target, dengan HMDM sebagai pengelolanya."
            RunTitle.INSTALL_AND_OWNER -> "$installed, dan MDM Mode sudah aktif di HP target dengan HMDM sebagai pengelolanya."
            RunTitle.CLEAR_KASPERSKY -> "Data dan pengaturan aplikasi Kaspersky sudah dihapus dari HP target."
            RunTitle.UNINSTALL_KASPERSKY -> "Aplikasi Kaspersky sudah di-uninstall dari HP target."
            // Sesi USB masih tersambung (connNow ada) = mode nirkabel sudah aktif sebelumnya dan tidak diubah; sama dengan
            // baris ✓ di log ("sudah aktif ... tidak perlu diubah lagi"). Setelah diaktifkan, sesi USB putus (connNow null).
            RunTitle.ENABLE_TCPIP -> {
                val head =
                    if (connNow != null) "Mode nirkabel sudah aktif di HP target dan tidak perlu diaktifkan lagi."
                    else "Mode nirkabel di HP target sudah aktif."
                "$head\n\nLangkah berikutnya: ${AdbMessages.nextAfterTcpip(AdbController.TCPIP_PORT)}."
            }
            else -> null
        }
    }
}
