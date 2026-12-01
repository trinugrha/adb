package co.sat.hmdminstaller

/**
 * Status perangkat target yang sudah dibaca (koneksi, MDM Mode, aplikasi, izin, model). Satu tempat supaya tampilan dan proses
 * latar menggunakan sumber yang sama. Nilai null = belum diketahui. Ditulis dari thread kerja, dibaca dari UI thread
 * (karena itu @Volatile).
 */
class TargetState {
    @Volatile var connectedAddr: String? = null
    @Volatile var connectedSince = 0L
    @Volatile var ownerState: OwnerState = OwnerState.Unknown
    /** Apakah com.kaspersky.kes terpasang di perangkat target: null = belum diketahui (tombol Kaspersky nonaktif). */
    @Volatile var kasperskyInstalled: Boolean? = null
    /** Apakah com.hmdm.launcher terpasang di perangkat target: null = belum diketahui (tombol Owner/Launcher nonaktif). */
    @Volatile var hmdmInstalled: Boolean? = null
    /** Apakah adbd perangkat target sudah berjalan dalam mode TCP/IP (port aktif): true = tombol "Aktifkan Mode Nirkabel" dinonaktifkan. */
    @Volatile var tcpipActive: Boolean? = null
    /** Status setiap aplikasi wajib di perangkat target: null = belum diketahui. */
    @Volatile var appsInstalled: Map<String, String?>? = null
    /** Jenis perangkat yang diperiksa untuk [appsInstalled]; hasil digunakan hanya bila sama dengan jenis yang sedang terpilih. */
    @Volatile var appsType: String? = null
    /** Status tiga izin com.hmdm.launcher di perangkat target: null = belum diketahui. */
    @Volatile var hmdmPerms: HmdmPermissions? = null
    /** Model perangkat target hasil baca di kartu Informasi Status (model, jenis terdeteksi atau null). */
    @Volatile var deviceModel: Pair<String, String?>? = null
    /** True hanya bila model perangkat target terbaca DAN ada di daftar. Selain itu perintah periksa instalasi & izin tidak dijalankan. */
    fun modelRecognized(): Boolean = deviceModel?.second != null
    /**
     * True bila model perangkat target dikenali (jenis diketahui) tetapi daftar aplikasi jenis itu kosong: pemeriksaan
     * instalasi & izin dihentikan.
     */
    fun modelAppListEmpty(): Boolean = deviceModel?.second?.let { VersionStore.packages(it).isEmpty() } == true
    /** Jenis perangkat yang diperiksa untuk [hmdmPerms]; hasil digunakan hanya bila sama dengan jenis yang sedang terceklis. */
    @Volatile var permType: String? = null

    /** Lupakan sambungan dan semua status yang pernah dibaca dari perangkat target (koneksi putus atau gagal). */
    fun reset() {
        connectedAddr = null
        connectedSince = 0L
        ownerState = OwnerState.Unknown
        kasperskyInstalled = null
        hmdmInstalled = null
        tcpipActive = null
        appsInstalled = null
        appsType = null
        hmdmPerms = null
        permType = null
        deviceModel = null
    }
}
