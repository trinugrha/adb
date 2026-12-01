package co.sat.hmdminstaller

import android.net.Uri
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.io.IOException

/*
 * Dialog pengaturan (Model Perangkat, Aplikasi dan Versi) yang dipisah dari MainActivity.
 * Dipakai sebagai fungsi ekstensi MainActivity, sehingga tetap menggunakan state dan fungsi Activity yang sama.
 */

/** Batas ukuran file impor (byte). */
private const val MAX_IMPORT_BYTES = 1_000_000

private fun MainActivity.toastLong(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

/**
 * Minta pengguna memilih lokasi file, kemudian tulis hasil [buildJson] ke sana. [what] nama data untuk pesan (mis. "model
 * Perangkat"). Alasan singkat berbahasa Indonesia untuk teknisi; teks exception mentah hanya di log DETAIL.
 */
private fun MainActivity.pickExport(what: String, fileName: String, buildJson: () -> String) {
    onExportPicked = { uri ->
        try {
            writeText(uri, buildJson())
            toastLong("Export $what berhasil. File disimpan di lokasi yang dipilih")
        } catch (e: Exception) {
            val msg = "Export $what gagal: file tidak dapat disimpan di lokasi itu. Pilih lokasi lain, kemudian coba kembali"
            toastLong(msg)
            log(LogLevel.ERR, msg)
            log(LogLevel.DETAIL, Fmt.cause(e))
        }
    }
    exportVersionsLauncher.launch(fileName)
}

/**
 * Minta pengguna memilih file JSON, kemudian serahkan isinya ke [onParsed] yang memasukkannya ke draf dan
 * mengembalikan nama jenis yang diimpor. Hasil baru berlaku setelah Simpan.
 */
private fun MainActivity.pickImport(what: String, onParsed: (String) -> Set<String>) {
    onImportPicked = { uri ->
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { readLimited(it, MAX_IMPORT_BYTES + 1) }
                ?: throw IOException("tidak dapat membuka file itu")
            if (bytes.size > MAX_IMPORT_BYTES) throw IllegalArgumentException("file terlalu besar, kemungkinan bukan file hasil Export")
            val imported = onParsed(String(bytes, Charsets.UTF_8))
            toastLong("Import $what berhasil (${imported.joinToString()}). Ketuk \"Simpan\" untuk menggunakan perubahan")
        } catch (e: Exception) {
            // Pesan dari kode ini sendiri (IllegalArgumentException / "tidak dapat ...") sudah berbahasa Indonesia
            // dan digunakan sebagai alasan; exception sistem diganti alasan umum.
            val reason = e.message?.takeIf {
                e is IllegalArgumentException || (e is IOException && it.startsWith("tidak dapat"))
            } ?: "isi file tidak dapat dibaca"
            val msg = "Import $what gagal: $reason. Pilih file yang didapat dari Export $what"
            toastLong(msg)
            log(LogLevel.ERR, msg)
            log(LogLevel.DETAIL, Fmt.cause(e))
        }
    }
    importVersionsLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
}

/** Baca paling banyak [max] byte, supaya file yang terlalu besar tidak dimuat utuh ke memori. */
private fun readLimited(input: java.io.InputStream, max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < max) {
        val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

private fun MainActivity.writeText(uri: Uri, text: String) {
    contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        ?: throw IOException("tidak dapat menulis file")
}

/**
 * Dialog Pengaturan Model Perangkat: tambah/hapus model (ro.product.model) untuk POS / PDA / TABLET.
 * Model ini digunakan kartu Informasi Status untuk memilih jenis perangkat otomatis. Disimpan saat menekan Simpan.
 */
internal fun MainActivity.showModelSettings() {
    if (isFinishing || busy) return
    ModelSettingsDialog().show(this)
}

/**
 * Isi dialog Model Perangkat. Draf ditahan di sini (juga saat pindah jenis) dan baru ditulis ke [ModelStore] saat
 * Simpan. Fungsi anggota berbentuk ekstensi MainActivity supaya tetap menggunakan Activity yang sama (konteks, log, state)
 * tanpa parameter tambahan.
 */
private class ModelSettingsDialog {
    private val types = DeviceCatalog.DEVICE_MODELS.keys.toList()
    private val draft = LinkedHashMap<String, MutableList<String>>()
    private var current = types.first()
    private lateinit var ui: SettingsUi
    private lateinit var scroll: ScrollView
    private lateinit var list: LinearLayout

    fun show(act: MainActivity) {
        with(act) {
            for (t in types) draft[t] = ModelStore.models(t).toMutableList()
            if (deviceType in types) current = deviceType

            ui = SettingsUi(this)
            scroll = ScrollView(this)
            list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val btnAdd = ui.addButton("Tambah model")
            val btnExport = ui.outlinedButton("Export", R.drawable.ic_upload_file)
            val btnImport = ui.outlinedButton("Import", R.drawable.ic_download)

            // Pilihan jenis perangkat: tombol segmen (POS / TABLET / PDA).
            val segment = ui.typeSegment(types, { current }) { t ->
                current = t
                buildList()
            }
            btnAdd.setOnClickListener { showAddDialog() }
            btnExport.setOnClickListener {
                // Ekspor daftar yang sedang tampil di dialog (termasuk perubahan yang belum disimpan).
                pickExport("model perangkat", "model-perangkat.json") { ModelStore.toJson(types, draft) }
            }
            btnImport.setOnClickListener {
                pickImport("model perangkat") { text ->
                    val parsed = ModelStore.parseJson(text, types)
                    for ((t, l) in parsed) draft[t] = l.toMutableList()
                    buildList()
                    parsed.keys
                }
            }

            scroll.addView(ui.body(segment.view, btnAdd, btnExport, btnImport, list))
            buildList()

            showPopup(
                "Pengaturan Model Perangkat",
                "Daftarkan model perangkat target di sini. Model yang terdaftar akan dikenali otomatis sebagai POS, PDA, atau TABLET.",
                icon = R.drawable.ic_settings, content = scroll, ownScroll = true, hasInput = true,
                positive = "Simpan", negative = getString(R.string.action_cancel)
            ) { save() }
        }
    }

    private fun norm(s: String) = DeviceCatalog.normModel(s)

    /** Jenis yang sudah memuat model [m], atau null. */
    private fun dupType(m: String): String? =
        types.firstOrNull { t -> draft.getValue(t).any { norm(it) == norm(m) } }

    private fun MainActivity.buildList() {
        list.removeAllViews()
        val items = draft.getValue(current)
        list.addView(ui.sectionLabel("DAFTAR MODEL · ${items.size}"), ui.lpTop(R.dimen.section_gap))
        for (m in items.toList()) {
            val del = ui.iconButton(R.drawable.ic_delete, ui.cDanger, "Hapus $m") {
                draft.getValue(current).remove(m)
                buildList()
            }
            list.addView(ui.itemCard(m, current, false, del), ui.lpTop(R.dimen.card_gap))
        }
    }

    private fun MainActivity.showAddDialog() {
        val inModel = ui.field("contoh: SM-T225", "", capitalize = true)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.label("Nama model", bold = true, color = ui.cText))
            addView(inModel, ui.lpField())
        }
        showPopup(
            "Tambah Model ke $current", icon = R.drawable.ic_add, content = form, hasInput = true,
            positive = "Tambah", negative = getString(R.string.action_cancel)
        ) {
            // Isian belum valid: popup tetap terbuka (return false).
            val m = inModel.text?.toString()?.trim().orEmpty()
            val d = dupType(m)
            when {
                norm(m).isEmpty() -> {
                    toastLong("Nama model belum diisi. Contoh: SM-T225")
                    false
                }
                d != null -> {
                    toastLong("Model $m sudah ada di daftar $d. Hapus terlebih dahulu dari daftar $d jika ingin memindahkannya")
                    false
                }
                else -> {
                    draft.getValue(current).add(m)
                    buildList()
                    scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                    true
                }
            }
        }
    }

    /** Tulis draf ke penyimpanan dan buang hasil periksa lama. Selalu true (popup ditutup). */
    private fun MainActivity.save(): Boolean {
        for (t in types) ModelStore.save(t, draft.getValue(t))
        target.deviceModel = null
        // Daftar model berubah: hasil periksa lama tidak berlaku, Status Instalasi dan Status Izin kembali "Belum
        // diperiksa".
        clearAppChecks()
        refreshApps()
        refreshPerms()
        applyButtonState(busy)
        toastLong("Pengaturan Model Perangkat disimpan. Ketuk \"Periksa Status\" untuk memeriksa ulang")
        return true
    }
}

/**
 * Dialog Setting: ubah daftar aplikasi (tambah/hapus) dan versi yang diharapkan per jenis perangkat
 * (POS / TABLET / PDA). Kolom versi dikosongkan = aplikasi hanya diperiksa terpasang, versinya tidak dibandingkan.
 * Perubahan ditahan sebagai draf (juga saat pindah jenis) dan baru disimpan saat menekan Simpan.
 */
internal fun MainActivity.showVersionSettings() {
    if (isFinishing || busy) return
    VersionSettingsDialog().show(this)
}

/** Isi dialog Aplikasi dan Versi; struktur sama seperti [ModelSettingsDialog]. */
private class VersionSettingsDialog {
    private val types = DeviceCatalog.DEVICE_PACKAGES.keys.toList()
    // Draf per jenis: daftar paket (berurutan) dan versinya, awalnya dari nilai yang berlaku sekarang.
    private val draftPkgs = LinkedHashMap<String, MutableList<String>>()
    private val draftVers = LinkedHashMap<String, MutableMap<String, String>>()
    private var current = types.first()
    private lateinit var ui: SettingsUi
    private lateinit var scroll: ScrollView
    private lateinit var list: LinearLayout

    fun show(act: MainActivity) {
        with(act) {
            for (t in types) {
                draftPkgs[t] = VersionStore.packages(t).toMutableList()
                draftVers[t] = VersionStore.expected(t).toMutableMap()
            }
            if (deviceType in types) current = deviceType

            ui = SettingsUi(this)
            scroll = ScrollView(this)
            list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val btnAdd = ui.addButton("Tambah aplikasi")
            val btnExport = ui.outlinedButton("Export", R.drawable.ic_upload_file)
            val btnImport = ui.outlinedButton("Import", R.drawable.ic_download)

            // Pilihan jenis perangkat: tombol segmen (POS / TABLET / PDA).
            val segment = ui.typeSegment(types, { current }) { t ->
                current = t
                buildFields()
            }
            btnAdd.setOnClickListener { showAddDialog() }
            btnExport.setOnClickListener {
                // Ekspor daftar yang sedang tampil di dialog (termasuk perubahan yang belum disimpan), sama seperti Model.
                pickExport("versi aplikasi", "versi-aplikasi.json") { VersionStore.toJson(types, draftPkgs, draftVers) }
            }
            btnImport.setOnClickListener {
                pickImport("versi aplikasi") { text ->
                    val parsed = VersionStore.parseJson(text, types)
                    for ((t, pv) in parsed) {
                        draftPkgs[t] = pv.first.toMutableList()
                        draftVers[t] = pv.second.toMutableMap()
                    }
                    buildFields()
                    parsed.keys
                }
            }

            scroll.addView(ui.body(segment.view, btnAdd, btnExport, btnImport, list))
            // Isi kolom SEBELUM dialog tampil. Android memeriksa ada-tidaknya kolom ketik saat dialog dibuka;
            // bila kosong, keyboard diblokir (FLAG_ALT_FOCUSABLE_IM) dan versi tidak dapat diketik.
            buildFields()

            showPopup(
                "Pengaturan Aplikasi dan Versi",
                "Daftar aplikasi dan versi yang harus terpasang di setiap jenis perangkat target. Daftar ini diperiksa saat \"Periksa Status\".",
                icon = R.drawable.ic_settings, content = scroll, ownScroll = true, hasInput = true,
                positive = "Simpan", negative = getString(R.string.action_cancel)
            ) { save() }
        }
    }

    private fun MainActivity.buildFields() {
        list.removeAllViews()
        val pkgs = draftPkgs.getValue(current)
        val vers = draftVers.getValue(current)
        list.addView(ui.sectionLabel("DAFTAR APLIKASI · ${pkgs.size}"), ui.lpTop(R.dimen.section_gap))
        for (pkg in pkgs.toList()) {
            val edit = ui.iconButton(R.drawable.ic_edit, ui.cEdit, "Edit versi $pkg") { showEditVersionDialog(pkg) }
            val del = ui.iconButton(R.drawable.ic_delete, ui.cDanger, "Hapus $pkg") {
                draftPkgs.getValue(current).remove(pkg)
                draftVers.getValue(current).remove(pkg)
                buildFields()
            }
            val verText = vers[pkg].orEmpty()
            val badge = if (verText.isEmpty()) "tanpa pemeriksaan versi" else "v$verText"
            list.addView(ui.itemCard(pkg, badge, verText.isEmpty(), edit, del), ui.lpTop(R.dimen.card_gap))
        }
    }

    private fun MainActivity.showEditVersionDialog(pkg: String) {
        val inVer = ui.field("kosong = tanpa pemeriksaan versi", draftVers.getValue(current)[pkg].orEmpty())
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.label(pkg, bold = true, size = R.dimen.text_body, color = ui.cText))
            addView(ui.label("Versi yang seharusnya terpasang", bold = true, color = ui.cText), ui.lpTop(R.dimen.space_lg))
            addView(inVer, ui.lpField())
        }
        showPopup(
            "Edit Versi", icon = R.drawable.ic_edit, content = form, hasInput = true,
            positive = getString(R.string.action_ok), negative = getString(R.string.action_cancel)
        ) {
            val v = inVer.text?.toString()?.trim().orEmpty()
            if (v.isNotEmpty()) draftVers.getValue(current)[pkg] = v else draftVers.getValue(current).remove(pkg)
            buildFields()
            true
        }
    }

    private fun MainActivity.showAddDialog() {
        val inPkg = ui.field("com.contoh.app", "")
        val inVer = ui.field("contoh: 1.0.0", "")
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.label("Nama paket aplikasi", bold = true, color = ui.cText))
            addView(inPkg, ui.lpField())
            addView(ui.label("Versi yang seharusnya terpasang (wajib diisi)", bold = true, color = ui.cText), ui.lpTop(R.dimen.space_lg))
            addView(inVer, ui.lpField())
        }
        showPopup(
            "Tambah Aplikasi ke $current", icon = R.drawable.ic_add, content = form, hasInput = true,
            positive = "Tambah", negative = getString(R.string.action_cancel)
        ) {
            // Isian belum valid: popup tetap terbuka (return false).
            val pkg = inPkg.text?.toString()?.trim().orEmpty()
            val ver = inVer.text?.toString()?.trim().orEmpty()
            when {
                !isValidPackageName(pkg) -> {
                    toastLong("Nama paket belum benar. Contoh: com.contoh.app")
                    false
                }
                ver.isEmpty() -> {
                    toastLong("Versi belum diisi. Isi versi aplikasi yang harus terpasang di perangkat target")
                    false
                }
                pkg in draftPkgs.getValue(current) -> {
                    toastLong("Aplikasi ini sudah ada di daftar $current. Untuk mengubah versinya, ketuk ikon edit di daftar")
                    false
                }
                else -> {
                    draftPkgs.getValue(current).add(pkg)
                    draftVers.getValue(current)[pkg] = ver
                    buildFields()
                    scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                    true
                }
            }
        }
    }

    /** Tulis draf ke penyimpanan dan buang hasil periksa lama. Selalu true (popup ditutup). */
    private fun MainActivity.save(): Boolean {
        for (t in types) VersionStore.save(t, draftPkgs.getValue(t), draftVers.getValue(t))
        // Hasil periksa lama dibuat tidak berlaku karena daftar/versi berubah; status, model perangkat, dan izin kembali
        // "Belum diperiksa".
        clearAppChecks()
        target.deviceModel = null
        refreshApps()
        refreshPerms()
        applyButtonState(busy)
        toastLong("Pengaturan Aplikasi dan Versi disimpan. Ketuk \"Periksa Status\" untuk memeriksa ulang")
        return true
    }
}
