package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*


/** Kartu utama Beranda: kata hari ini, jadwal sholat, pensiun Taspen, keluarga. */
internal class HomeCards(val kataCard: View, val sholatCard: View,
    val taspenCard: View, val fam: View, val nextPrayerName: TextView,
    val nextPrayerTime: TextView, val countdownChip: TextView)

    // Kartu folder berisi aplikasi di depan + Sering dipakai otomatis
internal fun MainActivity.folderCard(key: String, iconRes: Int, color: Int,
    multiScreen: Boolean): LinearLayout {
    val self = this
        val items = folderItems(key)
        val box = cardBox()
        box.addView(row(iconBadge(iconRes, color, 30),
            text(folderTitle(key), 17f, ink, true).oneLine().apply {
                setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            text("${items.size} aplikasi  ›", 12f, muted)).apply {
            isClickable = true; setOnClickListener { showFolder(key) }
        })
        if (items.isEmpty()) {
            box.addView(text(
                "Aplikasi yang sering dibuka akan muncul sendiri di sini. " +
                "Ketuk judul folder untuk menambah aplikasi.",
                14f, muted).apply { setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.2f) })
        } else {
            val cells = items.take(4).map { item ->
                col(appIconView(item, if (multiScreen) 42 else 46)
                        .apply { layoutParams =
                            LinearLayout.LayoutParams(-2, -2).apply {
                                gravity = Gravity.CENTER_HORIZONTAL } },
                    text(item.label, 12f, ink, false, true).oneLine().apply {
                        setPadding(0, dp(4), 0, 0) }).apply {
                    gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                    setOnClickListener { launchPackage(item.packages, item.label) }
                    bounceOnTap(this)
                    contentDescription = item.label
                }
            }.toMutableList<View>()
            while (cells.size < 4) cells.add(View(this))
            val cellRow = LinearLayout(self).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            cells.forEach { cellRow.addView(it,
                LinearLayout.LayoutParams(0, -2, 1f)) }
            cellRow.gravity = Gravity.CENTER_VERTICAL
            box.addView(cellRow.apply { setPadding(0, dp(8), 0, 0) })
        }
        return box
    }

internal fun MainActivity.buildHomeCards(cal: Calendar): HomeCards {
    val self = this
    // Kata hari ini mengisi ruang kosong di bawah jam (ayat bersumber).
    val (quote, source) = Logic.dailyQuote(cal.get(Calendar.DAY_OF_YEAR))
    val kataCard = cardBox().apply {
        addView(row(iconBadge(R.drawable.ic_mosque, gold, 30),
            col(text(t("daily_word"), 13f, gold, true),
                text("\u201C$quote\u201D", 16f, ink, true).apply {
                    setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.2f) },
                text(source, 12f, muted).apply { setPadding(0, dp(3), 0, 0) })
                .apply { setPadding(dp(10), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
    }

    // Kartu Jadwal Sholat + kartu hijau Pensiun Taspen
    val prayers = Logic.prayers(cal)
    val next = Logic.nextPrayer(cal)
    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    var diff = next.minutes - nowMin; if (diff <= 0) diff += 24 * 60
    val countdown = if (diff >= 60) "${diff / 60} jam ${diff % 60} menit lagi"
        else "$diff menit lagi"
    val nextPrayerName = text(next.name, 20f, ink, true)
    val nextPrayerTime = text(next.text.replace('.', ':'), 24f, teal, true).oneLine()
    val countdownChip = text(countdown, 11f, Color.WHITE, true).oneLine()
    val sholatCard = cardBox().apply {
        addView(row(iconBadge(R.drawable.ic_mosque, teal, 28),
            col(text("Jadwal Sholat", 14f, ink, true).oneLine(),
                text("Qiblatku", 12f, muted).oneLine())
                .apply { setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            text("›", 20f, gold, true)))
        addView(text("Berikutnya", 12f, muted).apply { setPadding(0, dp(10), 0, 0) })
        addView(nextPrayerName)
        addView(nextPrayerTime)
        addView(countdownChip.apply {
            background = rounded(teal, 10); setPadding(dp(7), dp(3), dp(7), dp(3))
            layoutParams = lp(-2, -2).apply { topMargin = dp(4) }
        })
        // Empat waktu dalam 2 baris x 2 kolom tanpa margin grid:
        // kolom cukup lebar, nama dan jam tidak patah per huruf.
        listOf(listOf("Subuh", "Dzuhur"), listOf("Ashar", "Isya")).forEach { pair ->
            val r = LinearLayout(self).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            pair.forEach { name ->
                val pr = prayers.first { it.name == name }
                r.addView(col(
                    text(name, 12f, muted, false, true).oneLine(),
                    text(pr.text.replace('.', ':'), 13f, ink, true, true).oneLine()
                ).apply {
                    if (name == next.name) background = rounded(goldSoft, 8)
                    setPadding(dp(2), dp(4), dp(2), dp(4))
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            addView(r.apply { setPadding(0, dp(6), 0, 0) })
        }
        isClickable = true
        setOnClickListener { launchPackage(listOf("id.qiblatku.app"), "Qiblatku") }
    }
    val taspenDays = Logic.daysToTaspen(cal)
    val taspenCard = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#0B4F4A")))
            .apply { cornerRadius = dp(18).toFloat() }
        setPadding(dp(14), dp(12), dp(14), dp(12))
        addView(row(iconBadge(R.drawable.ic_mosque, gold, 34),
            col(text("Pensiun", 16f, Color.WHITE, true),
                text("Taspen", 18f, Color.parseColor("#F5C451"), true))
                .apply { setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            text("›", 22f, Color.parseColor("#F5C451"), true)))
        // Isi bawah kartu mengimbangi tinggi kartu Jadwal Sholat di
        // sampingnya: hitung mundur, pengingat autentikasi resmi Taspen,
        // dan tombol Andal menempel di dasar kartu (spacer berbobot).
        addView(text("Berikutnya", 12f, Color.parseColor("#BFE3DB"))
            .apply { setPadding(0, dp(10), 0, 0) })
        addView(text(if (taspenDays == 0) "Hari ini" else "Tanggal 1",
            21f, Color.WHITE, true).oneLine())
        addView(text(Logic.taspenCountdown(cal), 11f,
            Color.parseColor("#0B4F4A"), true).oneLine().apply {
            background = rounded(Color.parseColor("#F5C451"), 10)
            setPadding(dp(7), dp(3), dp(7), dp(3))
            layoutParams = lp(-2, -2).apply { topMargin = dp(4) }
        })
        addView(View(self).apply {
            setBackgroundColor(Color.parseColor("#2A7A6E"))
            layoutParams = lp(-1, dp(1)).apply { topMargin = dp(9) }
        })
        addView(text("Autentikasi Andal", 13f, Color.parseColor("#F5C451"), true)
            .oneLine().apply { setPadding(0, dp(8), 0, 0) })
        addView(text(Logic.taspenAuthNote(cal), 12f, Color.parseColor("#D7EFE8"))
            .apply { setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f) })
        addView(View(self), LinearLayout.LayoutParams(0, 0, 1f))
        addView(text("Buka Andal  ›", 13f,
            Color.parseColor("#0B4F4A"), true, true).oneLine().apply {
            background = rounded(Color.WHITE, 14)
            setPadding(dp(8), dp(9), dp(8), dp(9))
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        })
        isClickable = true
        setOnClickListener {
            launchPackage(listOf("com.taspen.tcds", "id.co.taspen.andal", "id.co.taspen.taspen",
                "com.taspen.mobile"), "Taspen")
        }
    }

    // Keluarga
    val fam = cardBox()
    fam.addView(row(iconBadge(R.drawable.ic_people, teal, 30),
        text("Keluarga", 17f, ink, true).oneLine().apply {
            setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
        text("Kontak dekat  ›", 12f, muted)).apply {
        isClickable = true; setOnClickListener { showFolder("keluarga") }
    })
    val cells = mutableListOf<View>()
    val contactOrder = Logic.homeOrder(listOf("0", "1", "2"),
        (prefs.getString("contact_order", "") ?: "").split(",")
            .filter { it.isNotBlank() }).map { it.toInt() }
    contactOrder.filter { it.toString() !in hiddenHomeContacts() }.forEach { i ->
        val def = listOf("Anak", "Ibu", "Cucu")[i]
        val name = prefs.getString("contact_name_$i", def) ?: def
        val number = prefs.getString("contact_number_$i", "") ?: ""
        val relation = prefs.getString("contact_relation_$i", "") ?: ""
        val colors = listOf(teal, Color.parseColor("#C13584"), Color.parseColor("#D97706"))
        val avatar = FrameLayout(this).apply { background = circle(colors[i]) }
        avatar.addView(text(name.take(1).uppercase(), 22f, Color.WHITE, true, true),
            FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        avatar.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
        cells.add(deletableBlock(i.toString(), name, col(avatar,
            text(name, 14f, ink, true, true).oneLine().apply { setPadding(0, dp(5), 0, 0) },
            text(if (relation.isNotBlank()) relation
                 else if (number.isBlank()) "Belum diisi" else "Telepon",
                 11f, muted, false, true).oneLine()).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true; setOnClickListener { callContact(name, number) }
            contentDescription = "Telepon $name"
        }))
    }
    val plus = FrameLayout(this).apply { background = circle(tealSoft) }
    plus.addView(text("+", 26f, teal, true, true), FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
    plus.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
    cells.add(col(plus, text("Tambah", 12f, ink, false, true).oneLine().apply { setPadding(0, dp(4), 0, 0) })
        .apply {
            tag = "tambah"
            gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
            setOnClickListener { gatePin { showSettings() } }
        })
    // Kontak keluarga bisa diseret: tekan lama, seret, lepaskan.
    val famGrid = ReorderGrid(this, 4, dp(6),
        onOrder = { keys ->
            prefs.edit().putString("contact_order",
                keys.filter { it != "tambah" }.joinToString(",")).apply()
            toast("Posisi kontak disimpan.")
        },
        onEditChanged = { },
        onDelete = { key ->
            if (key != "tambah") {
                savePrefList("home_contacts_hidden_${prof.id}",
                    hiddenHomeContacts() + key)
                returnHomeEdit = true
                toast("Kontak dihapus dari Beranda. Kontaknya tidak dihapus dari HP.")
                showHome()
            }
        })
    cells.forEach { famGrid.addView(it) }
    fam.addView(famGrid.apply { setPadding(0, dp(8), 0, 0) })

    return HomeCards(kataCard, sholatCard, taspenCard, fam,
        nextPrayerName, nextPrayerTime, countdownChip)
}
