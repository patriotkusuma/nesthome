package id.sapabapak.app.settings.groups

import id.sapabapak.app.logic.*

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.BirthdayReminderReceiver
import id.sapabapak.app.MedicineReminderReceiver
import id.sapabapak.app.home.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

import id.sapabapak.app.settings.*

/** Pengaturan Keluarga dan kontak. */
internal fun MainActivity.settingsKeluarga(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_people, settingColor("#C13584"),
    "Kontak keluarga",
    "Tiga kontak dekat di Beranda. Sekali ketuk langsung menelepon."))
val contactColors = listOf(teal, settingColor("#C13584"), settingColor("#D97706"))
val contactFields = (0..2).map { i ->
    val def = listOf("Anak", "Ibu", "Cucu")[i]
    val card = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_people, contactColors[i], 44),
            col(text("Kontak ${i + 1}", 17f, ink, true),
                text("Nama, nomor HP, dan hubungan keluarga.", 13f, muted)
                    .apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
    }
    val (nl, name) = field("Nama",
        prefs.getString("contact_name_$i", def) ?: def,
        R.drawable.ic_user, contactColors[i])
    val (numl, number) = field("Nomor HP",
        prefs.getString("contact_number_$i", "") ?: "",
        R.drawable.ic_phone, contactColors[i], true)
    val (rell, relation) = field("Hubungan (contoh: Istri, Anak)",
        prefs.getString("contact_relation_$i", "") ?: "",
        R.drawable.ic_heart, contactColors[i])
    card.addView(nl); card.addView(numl); card.addView(rell)
    p.addView(card)
    Triple(name, number, relation)
}
p.addView(settingAction("Simpan kontak keluarga",
    "Tiga kontak keluarga disimpan di HP ini.",
    R.drawable.ic_check, teal, teal, Color.WHITE) {
    val e = prefs.edit()
    contactFields.forEachIndexed { i, (name, number, relation) ->
        e.putString("contact_name_$i", name.text.toString())
        e.putString("contact_number_$i", number.text.toString())
        e.putString("contact_relation_$i", relation.text.toString())
    }
    e.apply(); toast("Sudah disimpan."); showHome()
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })

}

internal fun MainActivity.settingsKeluarga2(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_heart, settingColor("#C2487A"),
        "Ulang tahun dan tanggal penting",
        "Tanggal ulang tahun keluarga dan tanggal penting " +
        "tampil di Beranda mulai 7 hari sebelumnya, dan " +
        "diingatkan lewat notifikasi jam 09.00 pada hari H " +
        "dan sehari sebelumnya. Tersimpan di HP ini saja."))
    val birthdaysNow = Logic.parseBirthdays(
        prefs.getString("birthdays", "") ?: "")
    val calNow = Calendar.getInstance()
    birthdaysNow.forEach { b ->
        p.addView(row(iconBadge(R.drawable.ic_heart,
                settingColor("#C2487A"), 44),
            col(text(b.name, 17f, ink, true),
                text("${b.day} ${Logic.monthNames[(b.month - 1).coerceIn(0, 11)]} - " +
                    Logic.birthdayLabel(
                        Logic.daysToBirthday(calNow, b.day, b.month)),
                    13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, dp(8), 0)
                    layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_trash, settingColor("#B91C1C"), 40).apply {
                isClickable = true
                contentDescription = "Hapus tanggal ${b.name}"
                setOnClickListener {
                    prefs.edit().putString("birthdays",
                        Logic.serializeBirthdays(birthdaysNow - b)).apply()
                    toast("Tanggal ${b.name} dihapus.")
                    showSettingsGroup(group)
                }
            }).apply {
            background = rounded(card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
        })
    }
    val (bNameBox, bName) = field("Nama (contoh: Ibu, Hari pernikahan)",
        "", R.drawable.ic_user, settingColor("#C2487A"))
    val (bDayBox, bDay) = field("Tanggal (1-31)", "",
        R.drawable.ic_calendar, settingColor("#C2487A"), true)
    val (bMonthBox, bMonth) = field("Bulan (1-12)", "",
        R.drawable.ic_calendar, settingColor("#C2487A"), true)
    p.addView(bNameBox); p.addView(bDayBox); p.addView(bMonthBox)
    p.addView(settingAction("Tambah tanggal penting",
        "Nama, tanggal, dan bulan disimpan di HP ini.",
        R.drawable.ic_plus, settingColor("#C2487A"),
        teal, Color.WHITE) {
        val name = bName.text.toString().trim()
        val day = bDay.text.toString().trim().toIntOrNull()
        val month = bMonth.text.toString().trim().toIntOrNull()
        if (name.isBlank() || day == null || month == null ||
            day !in 1..31 || month !in 1..12) {
            toast("Isi nama, tanggal 1-31, dan bulan 1-12 dulu.")
        } else {
            prefs.edit().putString("birthdays",
                Logic.serializeBirthdays(birthdaysNow +
                    Logic.Birthday(name, day, month))).apply()
            BirthdayReminderReceiver.scheduleBirthdayReminder(this)
            toast("Tanggal $name disimpan.")
            showSettingsGroup(group)
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    p.addView(settingToggle("Pengingat ulang tahun",
        "Notifikasi jam 09.00 pada hari H dan sehari sebelumnya.",
        "birthday_reminder", true, group,
        R.drawable.ic_bell, settingColor("#C2487A")))
    p.addView(settingAction("Izin notifikasi pengingat",
        "Supaya pengingat ulang tahun bisa tampil di HP ini.",
        R.drawable.ic_bell, settingColor("#C2487A")) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
            showDialog("Izin notifikasi",
                "HP akan meminta izin menampilkan notifikasi. " +
                "Izin ini hanya untuk pengingat ulang tahun dan " +
                "tanggal penting keluarga di HP ini.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(
                        android.Manifest.permission.POST_NOTIFICATIONS), 71)
                    true
                })
        } else toast("Izin notifikasi sudah diberikan.")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
}

internal fun MainActivity.settingsKeluarga3(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_phone, teal,
        "Telepon, pesan, dan SOS",
        "Layar telepon dan pesan besar di dalam NestHome."))
    p.addView(gridRow(listOf(
        settingChoice("Telepon besar", R.drawable.ic_phone, teal, false) { showPhone() },
        settingChoice("Pesan besar", R.drawable.ic_chat,
            settingColor("#1FA855"), false) { showMessages() }
    )).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(settingToggle("Tombol SOS di Beranda",
        "Tombol merah minta tolong keluarga, pesan dan lokasi disiapkan " +
        "sebelum terkirim. Mati bawaan; nyalakan hanya bila keluarga mau.",
        "sos_aktif", false, group,
        R.drawable.ic_alert, settingColor("#B91C1C")))
}

internal fun MainActivity.settingsKeluarga4(p: LinearLayout, group: String) {
    val self = this
    // Pengingat obat opsional per profil, mati bawaan. Profil
    // pensiunan pengguna sehat, jadi tidak dipaksa menyala.
    p.addView(sectionHeader(R.drawable.ic_heart,
        settingColor("#C2487A"), "Pengingat obat dan kesehatan",
        "Opsional untuk profil ${prof.name}, mati bawaan. " +
        "Nyalakan hanya bila keluarga memang membutuhkannya. " +
        "Pengingat tampil sebagai notifikasi dan widget " +
        "Pengingat obat di Beranda."))
    p.addView(settingToggle("Pengingat obat profil ini",
        "Notifikasi pada jam obat yang ditulis keluarga di bawah.",
        "obat_on_${prof.id}", false, group,
        R.drawable.ic_heart, settingColor("#C2487A"),
        refresh = true))
    val medsNow = Logic.parseMedicines(
        prefs.getString("obat_list_${prof.id}", "") ?: "")
    medsNow.forEach { med ->
        p.addView(row(iconBadge(R.drawable.ic_heart,
                settingColor("#C2487A"), 44),
            col(text(med.name, 17f, ink, true),
                text("Jam " + med.times.joinToString(", ") +
                    if (med.note.isNotBlank()) " — ${med.note}" else "",
                    13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, dp(8), 0)
                    layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_trash,
                settingColor("#B91C1C"), 40).apply {
                isClickable = true
                contentDescription = "Hapus obat ${med.name}"
                setOnClickListener {
                    prefs.edit().putString("obat_list_${prof.id}",
                        Logic.serializeMedicines(medsNow - med)).apply()
                    MedicineReminderReceiver.scheduleNext(self)
                    toast("Obat ${med.name} dihapus.")
                    showSettingsGroup(group)
                }
            }).apply {
            background = rounded(card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
        })
    }
    val (medNameBox, medName) = field("Nama obat (contoh: Vitamin)",
        "", R.drawable.ic_heart, settingColor("#C2487A"))
    val (medTimeBox, medTime) = field(
        "Jam minum (contoh: 07.00, 19.00)", "",
        R.drawable.ic_clock, settingColor("#C2487A"))
    val (medNoteBox, medNote) = field(
        "Catatan (contoh: sesudah makan)", "",
        R.drawable.ic_note, settingColor("#C2487A"))
    p.addView(medNameBox); p.addView(medTimeBox); p.addView(medNoteBox)
    p.addView(settingAction("Tambah jadwal obat",
        "Nama dan jam disimpan untuk profil ${prof.name} saja.",
        R.drawable.ic_plus, settingColor("#C2487A"),
        teal, Color.WHITE) {
        val med = Logic.parseMedicines(
            "${medName.text}|${medTime.text}|${medNote.text}")
            .firstOrNull()
        if (med == null) {
            toast("Isi nama obat dan jam seperti 07.00 dulu.")
        } else {
            prefs.edit().putString("obat_list_${prof.id}",
                Logic.serializeMedicines(medsNow + med)).apply()
            MedicineReminderReceiver.scheduleNext(this)
            toast("Jadwal ${med.name} disimpan.")
            showSettingsGroup(group)
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    p.addView(settingAction("Izin notifikasi pengingat obat",
        "Supaya pengingat obat bisa tampil di HP ini.",
        R.drawable.ic_bell, settingColor("#C2487A")) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
            showDialog("Izin notifikasi",
                "HP akan meminta izin menampilkan notifikasi. " +
                "Izin ini hanya untuk pengingat obat, ulang " +
                "tahun, dan tanggal penting keluarga di HP ini.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(
                        android.Manifest.permission.POST_NOTIFICATIONS), 71)
                    true
                })
        } else toast("Izin notifikasi sudah diberikan.")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })

    // Kalender acara keluarga dan jadwal sekolah anak.
    p.addView(sectionHeader(R.drawable.ic_calendar,
        settingColor("#2563A8"), "Acara keluarga dan jadwal sekolah",
        "Acara terdekat dan jadwal sekolah hari ini tampil di " +
        "widget Acara dan jadwal sekolah di Beranda."))
    val eventsNow = Logic.parseFamilyEvents(
        prefs.getString("family_events", "") ?: "")
    eventsNow.forEach { event ->
        p.addView(row(iconBadge(R.drawable.ic_calendar,
                settingColor("#2563A8"), 44),
            col(text(event.title, 17f, ink, true),
                text("${event.date} ${event.time}" +
                    if (event.place.isNotBlank())
                        " — ${event.place}" else "",
                    13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, dp(8), 0)
                    layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_trash,
                settingColor("#B91C1C"), 40).apply {
                isClickable = true
                contentDescription = "Hapus acara ${event.title}"
                setOnClickListener {
                    prefs.edit().putString("family_events",
                        Logic.serializeFamilyEvents(
                            eventsNow - event)).apply()
                    toast("Acara ${event.title} dihapus.")
                    showSettingsGroup(group)
                }
            }).apply {
            background = rounded(card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
        })
    }
    val (evNameBox, evName) = field(
        "Nama acara (contoh: Arisan keluarga)", "",
        R.drawable.ic_calendar, settingColor("#2563A8"))
    val (evDateBox, evDate) = field(
        "Tanggal (tahun-bulan-tanggal, contoh 2027-01-05)", "",
        R.drawable.ic_calendar, settingColor("#2563A8"))
    val (evTimeBox, evTime) = field("Jam (contoh: 09.00)", "",
        R.drawable.ic_clock, settingColor("#2563A8"))
    val (evPlaceBox, evPlace) = field("Tempat (boleh kosong)", "",
        R.drawable.ic_globe, settingColor("#2563A8"))
    p.addView(evNameBox); p.addView(evDateBox)
    p.addView(evTimeBox); p.addView(evPlaceBox)
    p.addView(settingAction("Tambah acara keluarga",
        "Acara tampil di widget Beranda mulai mendekati harinya.",
        R.drawable.ic_plus, settingColor("#2563A8"),
        teal, Color.WHITE) {
        val event = Logic.parseFamilyEvents(
            "${evName.text}|${evDate.text}|${evTime.text}|${evPlace.text}")
            .firstOrNull()
        if (event == null) {
            toast("Isi nama acara dan tanggal seperti 2027-01-05.")
        } else {
            prefs.edit().putString("family_events",
                Logic.serializeFamilyEvents(eventsNow + event)).apply()
            toast("Acara ${event.title} disimpan.")
            showSettingsGroup(group)
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    val lessonsNow = Logic.parseSchoolLessons(
        prefs.getString("school_lessons", "") ?: "")
    lessonsNow.forEach { lesson ->
        p.addView(row(iconBadge(R.drawable.ic_book,
                settingColor("#1E88C7"), 44),
            col(text(lesson.title, 17f, ink, true),
                text("${Logic.schoolDayNames[lesson.day - 1]} " +
                    "jam ${lesson.time}" +
                    if (lesson.place.isNotBlank())
                        " — ${lesson.place}" else "",
                    13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, dp(8), 0)
                    layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_trash,
                settingColor("#B91C1C"), 40).apply {
                isClickable = true
                contentDescription = "Hapus jadwal ${lesson.title}"
                setOnClickListener {
                    prefs.edit().putString("school_lessons",
                        Logic.serializeSchoolLessons(
                            lessonsNow - lesson)).apply()
                    toast("Jadwal ${lesson.title} dihapus.")
                    showSettingsGroup(group)
                }
            }).apply {
            background = rounded(card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
        })
    }
    val (lesNameBox, lesName) = field(
        "Mata pelajaran (contoh: Matematika)", "",
        R.drawable.ic_book, settingColor("#1E88C7"))
    val (lesDayBox, lesDay) = field(
        "Hari: 1 Senin sampai 7 Minggu", "",
        R.drawable.ic_calendar, settingColor("#1E88C7"), true)
    val (lesTimeBox, lesTime) = field("Jam mulai (contoh: 07.00)", "",
        R.drawable.ic_clock, settingColor("#1E88C7"))
    val (lesPlaceBox, lesPlace) = field("Ruang (boleh kosong)", "",
        R.drawable.ic_globe, settingColor("#1E88C7"))
    p.addView(lesNameBox); p.addView(lesDayBox)
    p.addView(lesTimeBox); p.addView(lesPlaceBox)
    p.addView(settingAction("Tambah jadwal sekolah",
        "Jadwal hari ini tampil di widget Beranda.",
        R.drawable.ic_plus, settingColor("#1E88C7"),
        teal, Color.WHITE) {
        val lesson = Logic.parseSchoolLessons(
            "${lesName.text}|${lesDay.text}|${lesTime.text}|${lesPlace.text}")
            .firstOrNull()
        if (lesson == null) {
            toast("Isi mata pelajaran, hari 1-7, dan jam mulai.")
        } else {
            prefs.edit().putString("school_lessons",
                Logic.serializeSchoolLessons(lessonsNow + lesson)).apply()
            toast("Jadwal ${lesson.title} disimpan.")
            showSettingsGroup(group)
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
}
