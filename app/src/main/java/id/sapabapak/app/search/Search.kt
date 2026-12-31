package id.sapabapak.app.search

import id.sapabapak.app.logic.*

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.browser.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*

/** Pencarian satu tempat dan pencarian suara. */
internal fun MainActivity.startVoiceSearch() {
    if (kidLock) { toast("Mode anak terkunci. Minta orang tua membuka dengan PIN."); return }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
        toast("Pencarian suara tidak tersedia di HP ini. Ketik saja namanya.")
        showSearch(); return
    }
    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
        showDialog("Izin mikrofon",
            "NestHome memakai mikrofon hanya saat keluarga menekan " +
            "Cari dengan suara, supaya nama aplikasi yang disebut " +
            "bisa dikenali layanan suara HP. NestHome tidak merekam " +
            "atau menyimpan suara. Layar izin berikutnya dari sistem HP.",
            null, "Lanjut", {
                requestPermissions(arrayOf(
                    android.Manifest.permission.RECORD_AUDIO), 44)
                true
            })
        return
    }
    showDialog("Sebut nama aplikasinya",
        "Contoh: WhatsApp, Kamera, atau Qiblatku. Dengarkan sebentar...",
        null, null, null, "Batal")
    runCatching {
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                dismissDialog()
                if (spoken.isBlank()) {
                    toast("Suara tidak terdengar jelas. Coba lagi atau ketik.")
                    return
                }
                val hidden = hiddenApps()
                val apps = cachedApps().filter { it.pkg !in hidden }
                val idx = Logic.voiceBestMatch(spoken,
                    apps.map { it.displayLabel })
                if (idx in apps.indices) {
                    toast("Membuka ${apps[idx].displayLabel}.")
                    launchCached(apps[idx])
                } else {
                    toast("Tidak ada aplikasi bernama $spoken. " +
                        "Hasil pencarian ditampilkan.")
                    showSearch(spoken.removePrefix("buka ").trim())
                }
            }
            override fun onError(error: Int) {
                dismissDialog()
                toast("Pencarian suara gagal. Coba lagi atau ketik namanya.")
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                    when (lang) { "en" -> "en-US"; "ja" -> "ja-JP"
                        "es" -> "es-ES"; "ar" -> "ar-SA"; else -> "id-ID" })
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            })
    }.onFailure {
        dismissDialog()
        toast("Pencarian suara tidak bisa dimulai di HP ini.")
    }
}

// ---------- Cuaca asli BMKG ----------
/**
 * Prakiraan cuaca terbuka BMKG per kelurahan/desa (kode adm4
 * Kemendagri). Data diambil langsung dari BMKG, disimpan di HP
 * sebagai cache satu jam, dan sumbernya disebut di widget.
 * Gagal mengambil berarti tampil jujur belum tersedia atau data
 * terakhir dengan waktunya; cuaca tidak pernah dikarang.
 */

internal fun MainActivity.showSearch(initialQuery: String = "") {
    if (kidLock) { gatePin { prefs.edit().putBoolean("kid_lock", false).apply(); showSearch() }; return }
    screen = "search"
    val p = page()
    p.addView(settingsHero(t("search"), t("search_all"),
        R.drawable.ic_search, teal))
    val (searchBox, search) = searchField(t("search_all"))
    p.addView(searchBox.apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
    })
    val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    p.addView(holder)
    fun resultRow(icon: View, title: String, desc: String,
                  action: () -> Unit): LinearLayout =
        row(icon, col(text(title, 18f, ink, true).oneLine(),
                text(desc, 13f, muted).oneLine()
                    .apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(12), 0, dp(6), 0)
                         layoutParams = lp(0, -2, 1f) },
            ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron); setColorFilter(gold)
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            }).apply {
            background = GradientDrawable().apply {
                setColor(card); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), cardStroke)
            }
            setPadding(dp(13), dp(11), dp(13), dp(11))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
            isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(); action() }
            contentDescription = title
        }
    fun render(query: String) {
        holder.removeAllViews()
        val q = query.trim()
        var shown = 0
        fun section(title: String) {
            holder.addView(sectionHeader(R.drawable.ic_search, teal, title))
        }
        // Aplikasi, termasuk ganda/profil kerja, tanpa yang tersembunyi.
        val hidden = hiddenApps()
        val apps = cachedApps()
            .filter { it.pkg !in hidden }
            .filter { Logic.searchMatches(q, it.displayLabel, it.pkg) }
            .sortedWith(compareBy({ Logic.searchRank(q, it.displayLabel) },
                { it.displayLabel.lowercase() }))
            .take(if (q.isBlank()) 6 else 20)
        if (apps.isNotEmpty()) {
            section("Aplikasi")
            apps.forEach { app ->
                holder.addView(resultRow(appIconViewCached(app, 46),
                    app.displayLabel,
                    if (app.profileLabel.isBlank()) "Aplikasi"
                    else "Aplikasi ${app.profileLabel.lowercase()}, terpisah") {
                    launchCached(app)
                }); shown++
            }
        }
        val contacts = contactList().filter {
            Logic.searchMatches(q, it.first, it.third, it.second) }
        if (contacts.isNotEmpty() && q.isNotBlank()) {
            section("Kontak keluarga")
            contacts.forEach { (name, number, relation) ->
                holder.addView(resultRow(
                    iconBadge(R.drawable.ic_people, teal, 46), name,
                    relation.ifBlank { "Telepon keluarga" }) {
                    callContact(name, number)
                }); shown++
            }
        }
        val folders = orderedFolderKeys().filter {
            Logic.searchMatches(q, folderTitle(it), it) }
        if (folders.isNotEmpty() && q.isNotBlank()) {
            section("Folder")
            folders.forEach { key ->
                val (icon, color) = folderIcon(key)
                holder.addView(resultRow(iconBadge(icon, color, 46),
                    folderTitle(key), "Folder aplikasi") { showFolder(key) })
                shown++
            }
        }
        val widgets = Logic.widgets.filter {
            Logic.searchMatches(q, it.name, it.desc) }
        if (widgets.isNotEmpty() && q.isNotBlank()) {
            section("Widget Beranda")
            widgets.take(6).forEach { widget ->
                val (icon, color) = widgetIcon(widget.id)
                holder.addView(resultRow(iconBadge(icon, color, 46),
                    widget.name, widget.desc) {
                    gatePin { showSettingsGroup("widget") }
                }); shown++
            }
        }
        val groups = Logic.searchSettingsGroups(q)
        if (groups.isNotEmpty() && q.isNotBlank()) {
            section("Pengaturan")
            groups.forEach { group ->
                val (icon, color) = groupIcon(group.id)
                holder.addView(resultRow(iconBadge(icon, color, 46),
                    t("group_" + group.id), t("group_" + group.id + "_desc")) {
                    gatePin { showSettingsGroup(group.id) }
                }); shown++
            }
        }
        if (q.isNotBlank()) {
            section("Internet")
            holder.addView(resultRow(
                iconBadge(R.drawable.ic_globe, settingColor("#2563A8"), 46),
                "Cari \"$q\" di internet",
                "Peramban NestHome dengan blokir iklan") {
                showBrowser("https://www.google.com/search?q=" + Uri.encode(q))
            }); shown++
        }
        if (shown == 0) {
            holder.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
                addView(text("Tidak ditemukan. Coba kata lain, " +
                    "atau cari di internet dari hasil di bawah.",
                    16f, ink).apply { setLineSpacing(0f, 1.25f) })
            })
        }
    }
    if (initialQuery.isNotBlank()) search.setText(initialQuery)
    render(initialQuery)
    search.addTextChangedListener(object : android.text.TextWatcher {
        override fun afterTextChanged(s: android.text.Editable?) =
            render(s?.toString() ?: "")
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    // Cari dengan suara: sebut nama aplikasi, langsung terbuka.
    p.addView(settingAction("Cari dengan suara",
        "Sebut nama aplikasinya, contoh: WhatsApp. Mikrofon hanya " +
        "dipakai saat tombol ini diketuk.",
        R.drawable.ic_chat, settingColor("#C2487A")) { startVoiceSearch() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    setContent(scroll(p))
    if (initialQuery.isBlank()) search.post { search.requestFocus() }
}

// ---------- Panel geser bawah: notifikasi + pengaturan cepat ----------
/**
 * Geser bawah dari Beranda membuka panel ini: notifikasi besar dan
 * pengaturan cepat besar buatan NestHome sendiri. Wi-Fi, Bluetooth,
 * dan kecerahan adalah pengaturan sistem HP, dijelaskan sebelum dibuka.
 */
