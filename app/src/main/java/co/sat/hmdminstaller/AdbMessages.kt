package co.sat.hmdminstaller

/**
 * Penyaring output mentah dan teks alasan gagal untuk ADB. Murni (tanpa state), digunakan [AdbController]
 * supaya logika teks terpisah dari logika koneksi.
 */
object AdbMessages {
    private val stackFrameRe = Regex("^at [\\w.$<>/]+\\(.*\\)$")
    private val moreRe = Regex("^\\.\\.\\. \\d+ more$")

    fun isRawNoise(l: String) =
        l.startsWith("Performing ") || stackFrameRe.matches(l) || moreRe.matches(l)

    fun restates(line: String, shown: String): Boolean {
        if (shown.isEmpty()) return false
        val body = line.removePrefix("Error:").trim()
        if (body.isNotEmpty() && shown.contains(body, ignoreCase = true)) return true
        val code = Regex("^Failure \\[([A-Z_]+)").find(line)?.groupValues?.get(1)
        return code != null && shown.contains(code)
    }

    private val installReasons = mapOf(
        "INSTALL_FAILED_ALREADY_EXISTS" to "sudah terpasang",
        "INSTALL_FAILED_VERSION_DOWNGRADE" to "versi APK lebih lama dari yang sudah terpasang di perangkat target",
        "INSTALL_FAILED_UPDATE_INCOMPATIBLE" to "APK ini dibuat oleh pengembang yang berbeda dari aplikasi yang sudah terpasang",
        "INSTALL_FAILED_INSUFFICIENT_STORAGE" to "ruang penyimpanan perangkat target penuh",
        "INSTALL_FAILED_INVALID_APK" to "file APK rusak atau tidak lengkap",
        "INSTALL_FAILED_NO_MATCHING_ABIS" to "APK tidak cocok dengan jenis perangkat target (prosesor berbeda)",
        "INSTALL_FAILED_OLDER_SDK" to "versi Android di perangkat target terlalu lama untuk APK ini",
        "INSTALL_FAILED_USER_RESTRICTED" to "perangkat target melarang pemasangan aplikasi",
        "INSTALL_FAILED_TEST_ONLY" to "APK ini hanya untuk uji coba, bukan versi resmi"
    )

    /** Saran perbaikan per kode install; hanya digunakan di baris ✗ akhir, ditulis sebagai kalimat sendiri. */
    private val installAdvice = mapOf(
        "INSTALL_FAILED_VERSION_DOWNGRADE" to "Pilih APK dengan versi yang sama atau lebih baru, atau uninstall terlebih dahulu aplikasi yang terpasang",
        "INSTALL_FAILED_UPDATE_INCOMPATIBLE" to "Uninstall terlebih dahulu aplikasi yang terpasang di perangkat target, kemudian pasang ulang",
        "INSTALL_FAILED_INSUFFICIENT_STORAGE" to "Kosongkan penyimpanan perangkat target (hapus file atau aplikasi yang tidak digunakan), kemudian coba kembali",
        "INSTALL_FAILED_INVALID_APK" to "Pilih ulang file APK yang utuh (bila perlu, unduh ulang)",
        "INSTALL_FAILED_NO_MATCHING_ABIS" to "Gunakan APK yang sesuai dengan jenis perangkat target",
        "INSTALL_FAILED_OLDER_SDK" to "Gunakan APK yang mendukung versi Android di perangkat target",
        "INSTALL_FAILED_USER_RESTRICTED" to "Izinkan pemasangan aplikasi di pengaturan perangkat target, kemudian coba kembali",
        "INSTALL_FAILED_TEST_ONLY" to "Gunakan APK versi resmi, bukan APK uji coba"
    )

    /** Alasan singkat dari keluaran `cmd package install` yang gagal. [advice] = sertakan saran perbaikan (untuk baris ✗ akhir). */
    fun installFailureReason(
        out: String, advice: Boolean, stalled: Boolean, viaUsb: Boolean, lost: Boolean = false
    ): String {
        val code = Regex("INSTALL_[A-Z_]+").find(out)?.value
        val friendly = code?.let { installReasons[it] }
        return when {
            lost ->
                if (!advice) "koneksi ke perangkat target terputus"
                else "koneksi ke perangkat target terputus, kemungkinan Wi-Fi perangkat target nonaktif atau di luar jangkauan. " +
                    "Pastikan Wi-Fi dan Wireless debugging di perangkat target aktif, ketuk \"Connect\" kembali, kemudian pasang ulang APK"
            stalled ->
                if (!advice) "pengiriman APK terhenti"
                else if (viaUsb) "pengiriman APK terhenti. Lepaskan kabel USB, sambungkan kembali, kemudian ketuk \"Pilih Perangkat\""
                else "pengiriman APK terhenti. Pastikan perangkat target menyala dan menggunakan Wi-Fi yang sama dengan perangkat ini, kemudian ketuk \"Connect\" kembali"
            friendly != null ->
                "$friendly ($code)" + (if (advice) code?.let { installAdvice[it] }?.let { ". $it" }.orEmpty() else "")
            code != null -> code
            // Kegagalan kirim tanpa kode install (stream putus, exception): teks mentahnya (sering berbahasa Inggris,
            // mis. "stream closed") hanya tampil di baris DETAIL, bukan di baris ✗.
            out.startsWith("Error:") ->
                if (advice) "pengiriman APK ke perangkat target gagal. Pastikan koneksi masih tersambung, kemudian coba kembali" else "pengiriman APK gagal"
            out.isBlank() -> "tidak ada balasan dari perangkat target"
            // Baris pertama yang bukan noise ("Performing Streamed Install", stack trace) dan tidak kosong.
            else -> out.lines().map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !isRawNoise(it) }
                ?.removePrefix("Error:")?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { Fmt.clip(it, 120) }
                ?: "penyebabnya tidak diketahui"
        }
    }

    /** Alasan singkat dari keluaran `dpm set-device-owner` yang gagal. */
    fun ownerFailureReason(out: String): String {
        val l = out.lowercase()
        return when {
            "already has a device owner" in l || "device owner is already set" in l ->
                "perangkat target sudah menggunakan MDM Mode dari aplikasi lain. Untuk menggantinya, reset perangkat target ke pengaturan pabrik"
            "accounts" in l ->
                "masih ada akun (Google dan lainnya) di perangkat target. Hapus semua akun itu, atau reset perangkat target ke pengaturan pabrik"
            "provisioned" in l || "already been set up" in l ->
                "perangkat target sudah pernah selesai disiapkan (setup awal). Reset perangkat target ke pengaturan pabrik, kemudian coba kembali"
            "unknown admin" in l || "does not exist" in l || "can't find admin" in l || ("not found" in l && "admin" in l) ->
                "HMDM belum terpasang di perangkat target. Jalankan \"Pasang Aplikasi\" terlebih dahulu, kemudian coba kembali"
            else ->
                "perangkat target menolak perintah. " +
                    "Pastikan perangkat target baru direset ke pengaturan pabrik dan belum ada akun (Google dan lainnya) di dalamnya"
        }
    }

    /** Ambil device owner dari output: Hmdm, Other (aplikasi lain), atau null bila tidak ada penanda device owner. */
    fun parseOwner(out: String): OwnerState? {
        val adminRe = Regex("admin=(?:ComponentInfo\\{)?([\\w.]+)/")
        val markerRe = Regex("device\\s*owner", RegexOption.IGNORE_CASE)
        // 1) `dpm list-owners`: satu baris berisi admin=pkg/.Cls dan penanda DeviceOwner.
        var pkg: String? = null
        for (line in out.lineSequence()) {
            if (markerRe.containsMatchIn(line)) {
                pkg = adminRe.find(line)?.groupValues?.get(1)
                if (pkg != null) break
            }
        }
        // 2) `dumpsys device_policy`: header "Device Owner:" kemudian detail di baris-baris berikutnya.
        if (pkg == null) {
            val m = Regex("device\\s+owner\\s*:", RegexOption.IGNORE_CASE).find(out) ?: return null
            val tail = out.substring(m.range.first, minOf(out.length, m.range.first + 400))
            pkg = Regex("ComponentInfo\\{([^/}\\s]+)/").find(tail)?.groupValues?.get(1)
                ?: adminRe.find(tail)?.groupValues?.get(1)
                ?: Regex("package=([\\w.]+)").find(tail)?.groupValues?.get(1)
                ?: return null
        }
        val hmdmPkg = AdbController.OWNER_COMPONENT.substringBefore('/')
        return if (pkg == hmdmPkg) OwnerState.Hmdm(pkg) else OwnerState.Other(pkg)
    }

    /** Kegagalan tanpa pesan dari pm (stream putus), bukan penolakan install seperti INSTALL_FAILED_*. */
    fun isTransient(out: String): Boolean =
        out.isBlank() || (out.startsWith("Error:") && !out.contains("INSTALL_", ignoreCase = true))

    /** Peringatan daftar aplikasi suatu jenis perangkat kosong. Satu sumber teks untuk semua pemanggil. */
    fun emptyAppList(type: String): String =
        "Daftar aplikasi untuk $type masih kosong, sehingga status pemasangan dan izin tidak diperiksa. " +
            "Tambahkan aplikasi melalui ikon gerigi di kartu \"Informasi Status\""

    /** Cara menyambung ke perangkat target. Satu sumber untuk log, popup, dan teks status header. */
    const val HOW_TO_CONNECT = "\"Pair\" kemudian \"Connect\" (melalui Wi-Fi), atau \"Pilih Perangkat\" di tab \"USB\" (melalui kabel)"

    /** Versi ringkas [HOW_TO_CONNECT] untuk teks status di header (teksnya berjalan, sehingga dibuat pendek). */
    const val HOW_TO_CONNECT_SHORT = "\"Pair\" kemudian \"Connect\", atau \"Pilih Perangkat\" di tab \"USB\""

    /**
     * Langkah setelah berhasil terhubung (Pair dengan QR, Connect, Connect USB).
     * Satu sumber untuk popup; bentuknya sama dengan [NEXT_AFTER_PAIR].
     */
    const val NEXT_AFTER_CONNECT = "pilih file APK kemudian ketuk \"Pasang Aplikasi\", atau ketuk \"Aktifkan MDM Mode\""

    /** Langkah setelah Pair manual berhasil: IP connect terisi otomatis, tinggal port. Satu sumber untuk log dan popup. */
    const val NEXT_AFTER_PAIR = "isi port di kolom Connect (ada di layar utama Wireless debugging di perangkat target), kemudian ketuk \"Connect\""

    /** Langkah bila port connect tidak ditemukan otomatis (Pair dengan QR). Satu sumber untuk log dan popup. */
    const val CONNECT_MANUALLY =
        "isi IP dan port di kolom Connect (keduanya ada di layar utama Wireless debugging di perangkat target), " +
            "kemudian ketuk \"Connect\""

    /** Alasan Pair dengan QR habis waktu. Satu sumber untuk baris ✗ di log dan isi popup. */
    fun qrPairTimeout(seconds: Long) =
        "perangkat target belum memindai QR dalam $seconds detik, atau perangkat ini tidak dapat menemukan perangkat target di Wi-Fi"

    /** Petunjuk setelah mode nirkabel (TCP/IP) aktif. Tanpa Pair: port tetap 5555, cukup Connect. Satu sumber untuk log dan popup. */
    fun nextAfterTcpip(port: Int) =
        "lepaskan kabel, buka tab \"Wireless\", isi IP perangkat target dan port $port, kemudian ketuk \"Connect\""

    /** Alasan + saran bila perintah Kaspersky ditolak tanpa kode yang dikenali; satu teks untuk hapus data dan uninstall. */
    const val KASPERSKY_COMMAND_FAILED = "perangkat target menolak perintah. Pastikan aplikasi Kaspersky masih terpasang di perangkat target"

    /** Alasan tidak ada perangkat target di port USB. Satu sumber untuk baris ✗ di log dan butir "Penyebab" di popup. */
    const val NO_USB_TARGET = "perangkat target tidak terdeteksi di port USB"

    /** Penutup semua popup gagal. */
    const val SEE_LOG = "Detail ada di panel Log."

    /** Peringatan model perangkat target belum ada di daftar; menunjuk letak ikon pengaturannya, sama seperti [emptyAppList]. */
    fun unknownModel(model: String): String =
        "Model perangkat target ($model) belum ada di daftar POS / PDA / TABLET, sehingga status pemasangan dan izin tidak diperiksa. " +
            "Tambahkan melalui ikon + di kartu \"Informasi Status\", kemudian ketuk \"Periksa Status\" kembali"

    /** Pecah "host:port" menjadi pasangan host dan port; null bila bukan bentuk itu. */
    fun splitHostPort(addr: String): Pair<String, Int>? {
        val i = addr.lastIndexOf(':')
        if (i <= 0) return null
        val port = addr.substring(i + 1).toIntOrNull() ?: return null
        var host = addr.substring(0, i)
        // IPv6 ditulis "[alamat]:port" (alamat link-local boleh memuat "%wlan0"); IPv6 tanpa kurung ambigu, ditolak.
        if (host.startsWith("[")) {
            if (!host.endsWith("]")) return null
            host = host.substring(1, host.length - 1)
        } else if (host.contains(':')) return null
        if (host.isEmpty()) return null
        return host to port
    }

    /** Gabung host dan port menjadi "host:port"; IPv6 diberi kurung siku. */
    fun joinHostPort(host: String, port: Int): String = if (host.contains(':')) "[$host]:$port" else "$host:$port"

    /** Alasan singkat (tanpa saran) dari exception saat connect. Rantai teknis lengkap dicetak terpisah sebagai DETAIL. */
    fun connectErrorReason(e: Throwable): String {
        val chain = generateSequence(e) { it.cause }.take(4).toList()
        val text = chain.joinToString(" ") { it.message.orEmpty() }.lowercase()
        return when {
            chain.any { it is java.net.SocketTimeoutException } || "timed out" in text ->
                "perangkat target tidak menjawab (waktu habis)"
            chain.any { it is java.net.ConnectException } || "refused" in text -> "perangkat target menolak sambungan, kemungkinan port salah"
            chain.any { it is java.net.UnknownHostException || it is java.net.NoRouteToHostException } || "unreachable" in text ->
                "perangkat ini tidak dapat menjangkau perangkat target di jaringan"
            chain.any { it is javax.net.ssl.SSLException } || "handshake" in text || "certificate" in text ->
                "sambungan aman ke perangkat target gagal dibuat, kemungkinan perangkat ini belum di-pair"
            else -> "terjadi masalah koneksi yang penyebabnya belum diketahui"
        }
    }
}
