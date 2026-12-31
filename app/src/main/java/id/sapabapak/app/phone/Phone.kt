package id.sapabapak.app.phone

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.location.LocationManager
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Telepon, pesan, kontak keluarga, dan SOS opsional. */

// ---------- Telepon & pesan besar di dalam aplikasi ----------
internal fun MainActivity.contactList(): List<Triple<String, String, String>> =
    (0..2).map { i ->
        Triple(prefs.getString("contact_name_$i", listOf("Anak","Ibu","Cucu")[i])
            ?: listOf("Anak","Ibu","Cucu")[i],
            prefs.getString("contact_number_$i", "") ?: "",
            prefs.getString("contact_relation_$i", "") ?: "")
    }



// ---------- Pencarian suara ----------
/**
 * Sebut nama aplikasi, langsung terbuka. Izin mikrofon dijelaskan
 * bahasa awam dulu; pengenalan suara memakai layanan suara HP,
 * NestHome tidak merekam atau mengirim suara sendiri.
 */

internal fun MainActivity.showPhone() {
    screen = "phone"
    val p = page()
    p.addView(text("Telepon keluarga", 28f, ink, true))
    p.addView(text("Ketuk nama untuk menelepon. Tombol besar, tidak perlu mencari nomor.",
        16f, muted).apply { setPadding(0, dp(6), 0, dp(12)); setLineSpacing(0f, 1.25f) })
    contactList().forEachIndexed { i, (name, number, relation) ->
        val colors = listOf(teal, Color.parseColor("#C13584"), Color.parseColor("#D97706"))
        val avatar = FrameLayout(this).apply { background = circle(colors[i]) }
        avatar.addView(text(name.take(1).uppercase(), 28f, Color.WHITE, true, true),
            FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        avatar.layoutParams = LinearLayout.LayoutParams(dp(68), dp(68))
        p.addView(row(avatar,
            col(text(name, 23f, ink, true).oneLine(),
                text(when {
                    number.isBlank() -> "Nomor belum diisi keluarga"
                    relation.isNotBlank() -> relation
                    else -> number
                }, 15f, muted).oneLine())
                .apply { setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_phone, teal, 52)).apply {
            background = rounded(card, 20)
            setPadding(dp(16), dp(14), dp(16), dp(14)); isClickable = true
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            setOnClickListener { callContact(name, number) }
            contentDescription = "Telepon $name"
        })
        if (number.isNotBlank()) p.addView(gridRow(listOf(
            wideButton("WhatsApp $name", R.drawable.ic_chat, card, ink) {
                openWhatsApp(name, number)
            },
            wideButton("Pesan SMS", R.drawable.ic_chat, card, ink) {
                openSms(name, number)
            }
        )).apply { setPadding(0, dp(4), 0, 0) })
    }
    // Papan nomor besar untuk nomor lain.
    var dialed = ""
    val dialText = text("Nomor lain", 24f, ink, true, true).apply {
        background = rounded(card, 16); setPadding(dp(12), dp(16), dp(12), dp(16))
        layoutParams = lp(-1, -2).apply { topMargin = dp(18) }
    }
    p.addView(dialText)
    listOf(listOf("1","2","3"), listOf("4","5","6"), listOf("7","8","9"),
           listOf("Hapus","0","+")).forEach { rowKeys ->
        p.addView(gridRow(rowKeys.map { key ->
            text(key, 24f, ink, true, true).apply {
                background = rounded(card, 16)
                setPadding(dp(8), dp(16), dp(8), dp(16)); isClickable = true
                setOnClickListener {
                    dialed = when (key) {
                        "Hapus" -> dialed.dropLast(1)
                        else -> (dialed + key).take(18)
                    }
                    dialText.text = dialed.ifBlank { "Nomor lain" }
                }
                contentDescription = "Angka $key"
            }
        }).apply { setPadding(0, dp(4), 0, 0) })
    }
    p.addView(wideButton("Telepon nomor ini", R.drawable.ic_phone, teal, Color.WHITE) {
        if (dialed.isBlank()) toast("Ketik nomornya dulu.")
        else callContact(dialed, dialed)
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    setContent(scroll(p))
}

internal fun MainActivity.openWhatsApp(name: String, number: String) {
    val digits = number.filter { it.isDigit() }
    val intl = when {
        digits.startsWith("62") -> digits
        digits.startsWith("0") -> "62" + digits.drop(1)
        else -> digits
    }
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$intl")))
    }.onFailure { toast("WhatsApp tidak bisa dibuka.") }
}

internal fun MainActivity.openSms(name: String, number: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")))
    }.onFailure { toast("Pesan SMS tidak bisa dibuka.") }
}

internal fun MainActivity.showMessages() {
    screen = "messages"
    val p = page()
    p.addView(text("Pesan keluarga", 28f, ink, true))
    p.addView(text("Pilih keluarga, lalu WhatsApp atau SMS. Hurufnya besar.",
        16f, muted).apply { setPadding(0, dp(6), 0, dp(12)) })
    contactList().forEach { (name, number, relation) ->
        val box = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        }
        box.addView(text(name, 23f, ink, true).oneLine())
        box.addView(text(if (number.isBlank()) "Nomor belum diisi keluarga"
            else relation.ifBlank { number }, 15f, muted).oneLine()
            .apply { setPadding(0, dp(3), 0, dp(10)) })
        if (number.isNotBlank()) box.addView(gridRow(listOf(
            wideButton("WhatsApp", R.drawable.ic_chat,
                Color.parseColor("#1FA855"), Color.WHITE) { openWhatsApp(name, number) },
            wideButton("SMS", R.drawable.ic_chat, card, ink) { openSms(name, number) }
        )))
        p.addView(box)
    }
    p.addView(wideButton("Buka WhatsApp", R.drawable.ic_chat, card, ink) {
        launchPackage(listOf("com.whatsapp"), "WhatsApp")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
    setContent(scroll(p))
}


// ---------- SOS opsional ----------
internal fun MainActivity.confirmSos() {
    val target = contactList().firstOrNull { it.second.isNotBlank() }
    if (target == null) {
        toast("Nomor keluarga belum diisi. Minta keluarga mengisinya di Pengaturan.")
        return
    }
    showDialog("Minta tolong keluarga?",
        "Pesan SOS akan disiapkan untuk ${target.first}. " +
        "Bila izin lokasi diberikan, tautan lokasi ikut disertakan. " +
        "Kamu masih bisa memeriksa pesannya sebelum terkirim.",
        null, "Siapkan pesan SOS", { sendSos(target.first, target.second); true })
}

internal fun MainActivity.sendSos(name: String, number: String) {
    var locationText = ""
    runCatching {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED) {
            val lm = getSystemService(Context.LOCATION_SERVICE)
                as android.location.LocationManager
            val loc = lm.getLastKnownLocation(
                android.location.LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(
                    android.location.LocationManager.PASSIVE_PROVIDER)
            if (loc != null)
                locationText = " Lokasi saya: https://maps.google.com/?q=" +
                    "${loc.latitude},${loc.longitude}"
        } else {
            requestPermissions(arrayOf(
                android.Manifest.permission.ACCESS_COARSE_LOCATION), 11)
        }
    }
    val body = "SOS, saya ${fatherName()} minta tolong. Tolong hubungi saya." + locationText
    runCatching {
        startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
            .putExtra("sms_body", body))
    }.onFailure {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://wa.me/${number.filter { it.isDigit() }}?text=" +
                    Uri.encode(body))))
        }.onFailure { toast("Pesan SOS tidak bisa disiapkan.") }
    }
}

internal fun MainActivity.callContact(name: String, number: String) {
    if (number.isBlank()) {
        toast("Nomor $name belum diisi. Minta keluarga mengisinya di Pengaturan keluarga.")
        return
    }
    val uri = Uri.parse("tel:$number")
    if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
        startActivity(Intent(Intent.ACTION_CALL, uri))
    } else {
        showDialog("Izin menelepon",
            "HP akan meminta izin menelepon. Layar izin itu dari sistem " +
            "HP, tampilannya tidak bisa kami ubah. Ketuk Izinkan supaya " +
            "telepon keluarga bisa langsung tersambung.",
            null, "Lanjut", {
                requestPermissions(arrayOf(android.Manifest.permission.CALL_PHONE), 7)
                startActivity(Intent(Intent.ACTION_DIAL, uri))
                true
            })
    }
}
