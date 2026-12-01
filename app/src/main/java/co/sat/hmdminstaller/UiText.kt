package co.sat.hmdminstaller

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan

/* Pemformat teks murni untuk popup, alasan gagal, dan isian alamat; dipisah dari MainActivity. */

/**
 * Merapikan teks isi popup supaya mudah dipindai:
 * - label ("Penyebab:", "Periksa:", "Langkah berikutnya:", "Catatan:", "Perhatian:") ditebalkan, diberi warna sendiri,
 *   dan ditaruh di barisnya sendiri; isinya turun ke baris di bawahnya ("Perintah:" tetap satu baris, monospace);
 * - baris "• " diberi indent gantung selebar tanda "• ", sehingga baris lanjutan sejajar tepat dengan isi;
 * - baris kosong pemisah antarbagian dibuat setengah tinggi supaya bagian terpisah jelas tanpa terlalu renggang.
 */
internal fun Context.formatPopupMessage(text: String): CharSequence {
    val labelRe = Regex("^(Penyebab|Periksa|Langkah berikutnya|Catatan|Perhatian|Perintah):[ \\t]*")
    val strong = colorOf(R.color.text)
    val danger = colorOf(R.color.danger)
    val amber = colorOf(R.color.amber_text)
    // Lebar "• " pada ukuran teks isi popup, supaya indent gantung pas.
    val bulletWidth = Paint().apply { textSize = resources.getDimension(R.dimen.text_body) }
        .measureText("• ").toInt()
    val sb = SpannableStringBuilder()
    val lines = text.split("\n")
    for ((i, line) in lines.withIndex()) {
        val last = i == lines.lastIndex
        val start = sb.length
        if (line.isBlank()) {
            // Baris kosong = jeda antarbagian; setengah tinggi saja.
            if (!last) {
                sb.append('\n')
                sb.setSpan(RelativeSizeSpan(0.5f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            continue
        }
        val m = labelRe.find(line)
        if (m != null) {
            val label = m.value.trim()
            val rest = line.substring(m.value.length)
            val color = when (m.groupValues[1]) {
                "Penyebab" -> danger
                "Perhatian" -> amber
                else -> strong
            }
            sb.append(label)
            sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (rest.isNotEmpty()) {
                if (m.groupValues[1] == "Perintah") {
                    sb.append(' ')
                    val restStart = sb.length
                    sb.append(rest)
                    sb.setSpan(
                        android.text.style.TypefaceSpan("monospace"),
                        restStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                } else {
                    // Isi label turun ke baris sendiri, tepat di bawah labelnya.
                    sb.append('\n').append(rest)
                }
            }
        } else if (line.startsWith("• ")) {
            sb.append(line)
            sb.setSpan(
                LeadingMarginSpan.Standard(0, bulletWidth),
                start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        } else {
            sb.append(line)
        }
        if (!last) sb.append('\n')
    }
    return sb
}

/**
 * Isi satu butir "Penyebab" di popup: baris ✗ tanpa awalan "<Aksi> gagal: " / "Gagal: ", karena judul popup
 * sudah memuat aksinya ("Connect USB gagal"). Huruf pertama dibuat kapital.
 */
internal fun errReason(s: String): String {
    val stripped = s.replace(Regex("^(?:[^:]{1,60}? )?[Gg]agal: "), "")
    // Kapitalkan hanya bila awalan benar-benar dibuang; baris seperti "agent.apk: ..." dibiarkan.
    return plainReason(if (stripped.length != s.length) stripped.replaceFirstChar { it.uppercase() } else s)
}

/** Popup berbahasa sehari-hari: kode teknis install (mis. "(INSTALL_FAILED_...)") hanya tampil di log. */
internal fun plainReason(s: String): String = s.replace(Regex(" \\(INSTALL_[A-Z_]+\\)"), "")

/**
 * Pecah isi baris ✗ menjadi alasan singkat dan saran (kalimat setelah ". " pertama; null bila tidak ada saran).
 * Popup menampilkan alasan di butir "Penyebab" dan saran di "Langkah berikutnya", bukan satu butir panjang.
 */
internal fun splitAdvice(s: String): Pair<String, String?> {
    val i = s.indexOf(". ")
    if (i <= 0) return s to null
    return s.substring(0, i) to s.substring(i + 2).trim().takeIf { it.isNotEmpty() }
}

/** Buang spasi dan tanda kutip dari isian IP / port. */
internal fun clean(s: String) = s.trim().replace("\"", "").replace(" ", "")

/** Standar IP: IPv4, empat angka 0-255 dipisah titik, tanpa nol di depan (mis. 192.168.1.20). */
private val ipv4Re = Regex("^(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}$")
private val portRe = Regex("^[1-9]\\d{0,4}$")

internal fun isValidIpv4(s: String) = ipv4Re.matches(s)

/** IPv6 dalam kurung siku, mis. [fe80::1%wlan0] (hasil Pair dengan QR dapat berupa IPv6 bila perangkat tidak memberi IPv4). */
private val ipv6Re = Regex("^\\[[0-9A-Fa-f:.]+(%[A-Za-z0-9_.-]+)?\\]$")

internal fun isValidIp(s: String) = isValidIpv4(s) || ipv6Re.matches(s)

/** Pecah "ip:port" yang ditempel di kolom IP; null bila tidak ada port di sana (IPv6 dalam kurung tidak ikut terpecah). */
private fun splitPasted(ip: String): Pair<String, String>? {
    val i = ip.lastIndexOf(':')
    if (i <= 0) return null
    val ok = if (ip.startsWith("[")) ip.lastIndexOf(']') < i else ip.indexOf(':') == i
    return if (ok) ip.substring(0, i) to ip.substring(i + 1) else null
}

/** Standar port: angka saja, 1-65535, tanpa nol di depan. */
internal fun isValidPort(s: String) = portRe.matches(s) && s.toInt() <= 65535

/**
 * Bagian isian IP / port yang tidak sesuai standar ([isValidIpv4], [isValidPort]). Kolom kosong dilewati (urusan
 * pesan "Isi ... terlebih dahulu"); kosong = semua yang terisi sesuai. Pemisahan "ip:port" yang ditempel di kolom IP
 * sama dengan [addr].
 */
internal fun addressProblems(ipText: String, portText: String): List<String> {
    var ip = clean(ipText)
    var port = clean(portText)
    if (port.isEmpty()) splitPasted(ip)?.let { (a, p) -> ip = a; port = p }
    val out = mutableListOf<String>()
    if (ip.isNotEmpty() && !isValidIp(ip)) out += "IP \"${Fmt.clip(ip, 30)}\" tidak valid"
    if (port.isNotEmpty() && !isValidPort(port)) out += "Port \"${Fmt.clip(port, 30)}\" tidak valid"
    return out
}

private val pairCodeRe = Regex("^\\d{6}$")

/**
 * Standar kode pairing: tepat 6 digit angka (spasi diabaikan). Null bila sesuai atau kolom kosong; teksnya tidak
 * memuat isi kode, karena kode itu rahasia dan di log pun disamarkan.
 */
internal fun pairCodeProblem(codeText: String): String? {
    val code = clean(codeText)
    return if (code.isNotEmpty() && !pairCodeRe.matches(code)) "Kode pairing tidak valid" else null
}

/** Gabung IP + port jadi "ip:port"; toleran bila user menempel "ip:port" di kolom IP. */
internal fun addr(ipText: String, portText: String): String {
    var ip = clean(ipText)
    var port = clean(portText)
    if (port.isEmpty()) splitPasted(ip)?.let { (a, p) -> ip = a; port = p }
    return if (ip.isEmpty() || port.isEmpty()) "" else "$ip:$port"
}
