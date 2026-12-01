package co.sat.hmdminstaller

import co.sat.hmdminstaller.AdbController.Companion.USB_CONNECT_ATTEMPTS

// Connect melalui kabel USB (setara `adb -d`), dipisah dari AdbController.

/** Daftar perangkat target di port USB (setara `adb devices`). Ringan, aman dipanggil dari UI thread. */
fun AdbController.listUsbTargets(): List<UsbAdbBridge.Target> =
    try { usbBridge.findTargets() } catch (e: Throwable) { emptyList() }

/** Setara `adb connect` melalui kabel USB ke perangkat yang dipilih. Panggil dari thread latar. Mengembalikan label, atau null bila gagal. */
fun AdbController.connectUsb(t: UsbAdbBridge.Target): String? {
    val label = "USB · ${t.label}"
    logCmd("adb -d usb")
    if (!listUsbTargets().any { it.device.deviceName == t.device.deviceName }) {
        logErr("${RunTitle.CONNECT_USB} gagal: $label sudah tidak terpasang. Sambungkan ulang kabel, kemudian ketuk \"Pilih Perangkat\" kembali")
        return null
    }
    logStep("Perangkat target yang dipilih: $label")
    if (!usbBridge.hasPermission(t.device)) logWarn("Di layar perangkat ini akan muncul pertanyaan izin akses USB, ketuk \"Izinkan\"")
    if (!usbBridge.requestPermission(t.device)) {
        logErr("${RunTitle.CONNECT_USB} gagal: izin akses USB ditolak atau tidak dijawab. Ketuk \"Pilih Perangkat\" kembali, kemudian pilih \"Izinkan\"")
        return null
    }
    val port = try { usbBridge.start(t.device) } catch (e: Throwable) {
        logErr(
            "${RunTitle.CONNECT_USB} gagal: perangkat ini tidak dapat membuka sambungan USB ke perangkat target. " +
                "Sambungkan ulang kabel, kemudian coba kembali"
        )
        logCause(e)
        return null
    }
    logWarn("Di layar perangkat target mungkin muncul pertanyaan \"Izinkan USB debugging?\". Jika muncul, centang \"Selalu izinkan\", kemudian ketuk \"OK\"")
    // Percobaan pertama dapat habis waktu selagi dialog di perangkat target belum disetujui; coba kembali setelah itu.
    var ok = false
    for (attempt in 1..USB_CONNECT_ATTEMPTS) {
        if (connect("127.0.0.1:$port", verbose = false, label = label)) { ok = true; break }
        if (attempt < USB_CONNECT_ATTEMPTS) {
            logWarn("Percobaan $attempt/$USB_CONNECT_ATTEMPTS gagal ($connectReasonOrDefault), mencoba kembali…")
        }
    }
    if (!ok) {
        val pumpErr = usbBridge.lastPumpError
        usbBridge.stop()
        viaUsb = false
        logErr(
            "${RunTitle.CONNECT_USB} gagal: $connectReasonOrDefault. Pastikan USB debugging aktif, " +
                "kemudian jawab \"OK\" pada pertanyaan izin yang muncul di layar perangkat target"
        )
        // Penyebab teknis selalu di bawah baris ✗.
        if (lastConnectDetail.isNotEmpty()) logDetail(lastConnectDetail)
        if (pumpErr.isNotEmpty()) logDetail("Jembatan USB: $pumpErr")
        return null
    }
    viaUsb = true
    keepAlive(true)
    return label
}
