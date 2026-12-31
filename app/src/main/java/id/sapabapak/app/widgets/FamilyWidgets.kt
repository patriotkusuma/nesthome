package id.sapabapak.app.widgets

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.media.MediaPlayer
import android.media.MediaRecorder
import java.io.File
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.R
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Widget foto keluarga berganti dan pesan suara keluarga. */
internal fun MainActivity.voiceFile() = File(filesDir, "pesan-suara-keluarga.m4a")


/** Widget foto keluarga: foto pilihan keluarga berganti otomatis tiap jam, ketuk foto berikutnya. */
internal fun MainActivity.familyPhotoWidget(): View {
    val box = cardBox()
    box.addView(row(iconBadge(R.drawable.ic_photo, settingColor("#7C3AED"), 28),
        text(t("photo_family"), 14f, ink, true).oneLine().apply {
            setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
    val photos = prefList("family_photos")
    if (photos.isEmpty()) {
        box.addView(text("Pilih foto keluarga, nanti tampil berganti otomatis di sini.",
            15f, muted).apply { setPadding(0, dp(10), 0, 0); setLineSpacing(0f, 1.25f) })
        box.addView(wideButton("Pilih foto keluarga", R.drawable.ic_photo, teal, Color.WHITE) {
            pickFamilyPhotos()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    } else {
        var index = ((System.currentTimeMillis() / 3600000L) % photos.size).toInt()
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(bg, 18)
            layoutParams = lp(-1, dp(170)).apply { topMargin = dp(10) }
            contentDescription = t("photo_family")
        }
        fun showPhoto() {
            runCatching { image.setImageURI(Uri.parse(photos[index])) }
                .onFailure { image.setImageResource(R.drawable.ic_photo) }
        }
        showPhoto()
        image.isClickable = true
        image.setOnClickListener { index = (index + 1) % photos.size; showPhoto() }
        box.addView(image)
        box.addView(row(
            text("Ketuk foto untuk berikutnya", 12f, muted).apply { layoutParams = lp(0, -2, 1f) },
            text("Ganti foto", 13f, teal, true).apply {
                isClickable = true; setOnClickListener { pickFamilyPhotos() } }
        ).apply { setPadding(0, dp(8), 0, 0) })
    }
    return box
}

internal fun MainActivity.pickFamilyPhotos() {
    runCatching {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }, 41)
    }.onFailure { toast("Pemilih foto tidak bisa dibuka.") }
}


/** Widget pesan suara keluarga: rekam dan putar lokal, izin mikrofon dijelaskan. */
internal fun MainActivity.voiceWidget(): View {
    val box = cardBox()
    box.addView(row(iconBadge(R.drawable.ic_chat, settingColor("#C2487A"), 28),
        text(t("voice_family"), 14f, ink, true).oneLine().apply {
            setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
    val state = text(
        if (voiceFile().exists()) "Ada pesan suara keluarga. Ketuk Putar untuk mendengar."
        else "Belum ada pesan. Keluarga bisa merekam sapaan untuk Beranda.",
        15f, muted).apply { setPadding(0, dp(10), 0, 0); setLineSpacing(0f, 1.25f) }
    box.addView(state)
    lateinit var recordBtn: TextView
    fun chip(label: String, primary: Boolean, action: () -> Unit) =
        text(label, 16f, if (primary) Color.WHITE else ink, true, true).oneLine().apply {
            background = rounded(if (primary) teal else bg, 16)
            setPadding(dp(12), dp(13), dp(12), dp(13)); isClickable = true
            setOnClickListener { action() }; contentDescription = label
        }
    recordBtn = chip(t("record"), true) {
        if (voiceRecorder != null) {
            runCatching { voiceRecorder?.stop() }
            runCatching { voiceRecorder?.release() }; voiceRecorder = null
            recordBtn.text = t("record")
            state.text = "Pesan suara tersimpan di HP ini."
            toast("Pesan suara tersimpan.")
        } else if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED) {
            showDialog("Izin mikrofon",
                "NestHome memakai mikrofon hanya saat keluarga menekan Rekam " +
                "untuk pesan suara di Beranda. Rekaman disimpan di HP ini saja, " +
                "tidak dikirim ke mana pun. Layar izin berikutnya dari sistem HP.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 43); true })
        } else startVoiceRecord(state, recordBtn)
    }
    box.addView(gridRow(listOf(recordBtn, chip(t("play"), false) {
        if (!voiceFile().exists()) { toast("Belum ada pesan suara."); return@chip }
        runCatching {
            voicePlayer?.release()
            voicePlayer = MediaPlayer().apply {
                setDataSource(voiceFile().absolutePath); prepare(); start()
                setOnCompletionListener { it.release(); voicePlayer = null }
            }
            state.text = "Memutar pesan suara keluarga."
        }.onFailure { toast("Pesan suara tidak bisa diputar.") }
    })).apply { setPadding(0, dp(10), 0, 0) })
    return box
}

internal fun MainActivity.startVoiceRecord(state: TextView, recordBtn: TextView) {
    runCatching {
        voiceRecorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(voiceFile().absolutePath)
            prepare(); start()
        }
        recordBtn.text = t("stop")
        state.text = "Sedang merekam. Ketuk Berhenti bila selesai."
    }.onFailure { toast("Mikrofon tidak bisa dipakai.") }
}
