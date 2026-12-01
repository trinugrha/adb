package co.sat.hmdminstaller

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Looper
import android.util.Log
import java.io.File
import java.security.Security
import org.conscrypt.Conscrypt

class App : Application() {

    /** Pendengar log milik Activity yang sedang tampil (null bila Activity tidak ada). */
    @Volatile var logListener: ((LogLevel, String) -> Unit)? = null

    /**
     * Koneksi ADB hidup di level aplikasi, BUKAN di Activity. Dengan begitu koneksi tidak ikut putus
     * ketika Activity ditutup / dibuat ulang; koneksi hanya putus bila user menekan Disconnect,
     * Perangkat target memutus, atau proses benar-benar dinonaktifkan.
     */
    val adb: AdbController by lazy {
        AdbController(this) { level, line -> logListener?.invoke(level, line) }
    }

    override fun onCreate() {
        super.onCreate()
        VersionStore.init(this)
        ModelStore.init(this)
        installCrashGuard()
        watchWifi()
        // Wireless debugging menggunakan TLS 1.3; Conscrypt dibutuhkan oleh libadb-android.
        Security.insertProviderAt(Conscrypt.newProvider(), 1)
    }

    /**
     * Pengaman crash. Saat Wi-Fi putus, soket ADB nonaktif dan thread (termasuk thread internal library ADB)
     * dapat melempar exception yang tidak tertangkap; itu terlebih dahulu langsung mematikan aplikasi.
     * - Thread latar: exception dicatat saja, proses tetap hidup (koneksi dianggap putus oleh pemantau).
     * - Main thread: jejaknya disimpan ke file kemudian crash diteruskan seperti biasa (ditampilkan di log saat dibuka
     *   kembali).
     */
    private fun installCrashGuard() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val mainThread = Looper.getMainLooper().thread
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            // Main thread dan Error (OutOfMemoryError, NoSuchMethodError, dst) adalah crash sungguhan: disimpan lalu
            // diteruskan. Hanya Exception di thread latar yang ditelan, karena tidak mematikan aplikasi.
            if (t === mainThread || e is Error) {
                quietly {
                    val report = "${Fmt.stamp(System.currentTimeMillis())}, thread ${t.name}\n${Log.getStackTraceString(e)}"
                    File(filesDir, CRASH_FILE).writeText(report)
                }
                previous?.uncaughtException(t, e)
            } else {
                quietly { Log.w("App", "Exception di thread ${t.name}", e) }
                quietly {
                    logListener?.invoke(LogLevel.WARN, "Terjadi kesalahan di proses latar, tetapi aplikasi tetap berjalan")
                    logListener?.invoke(LogLevel.DETAIL, "Thread ${t.name}: ${Fmt.cause(e)}")
                }
            }
        }
    }

    /** Wi-Fi hilang = sesi ADB wireless pasti nonaktif: tutup lebih awal, tanpa menunggu timeout soket. */
    private fun watchWifi() {
        quietly {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return
            val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) {
                    quietly { adb.onWifiLost() }
                }
            })
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}
