package id.sapabapak.app.logic

import id.sapabapak.app.Logic
import id.sapabapak.app.Logic.Prayer
import id.sapabapak.app.Logic.Birthday
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

/** Logika waktu: sapaan, tanggal, jadwal sholat, pensiun Taspen, ulang tahun. */
internal fun Logic.greeting(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}
internal fun Logic.zoneLabel(rawOffsetMillis: Int): String = when (rawOffsetMillis / 3600000) {
    7 -> "WIB"; 8 -> "WITA"; 9 -> "WIT"
    else -> {
        val h = rawOffsetMillis / 3600000
        if (h >= 0) "GMT+$h" else "GMT$h"
    }
}
internal fun Logic.dateText(cal: Calendar): String =
    "${dayNames[cal.get(Calendar.DAY_OF_WEEK)-1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${monthNames[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}"

/** Hari sampai tanggal 1 bulan depan (pensiun cair). 0 bila hari ini tanggal 1. */
internal fun Logic.daysToTaspen(cal: Calendar): Int {
    val d = cal.get(Calendar.DAY_OF_MONTH)
    if (d == 1) return 0
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH) - d + 1
}

/** Chip hitung mundur kartu Pensiun Taspen. */
internal fun Logic.taspenCountdown(cal: Calendar): String = when (val d = daysToTaspen(cal)) {
    0 -> "Cair hari ini"
    1 -> "Besok cair"
    else -> "$d hari lagi"
}

/**
 * Pengingat autentikasi Andal by Taspen. Menurut PT Taspen, peserta
 * pensiun diimbau autentikasi rutin tiap awal bulan sebelum tanggal 15
 * (taspen.co.id, berita 7 Mei 2026). Tanpa jumlah uang karangan.
 */
internal fun Logic.taspenAuthNote(cal: Calendar): String =
    if (cal.get(Calendar.DAY_OF_MONTH) < 15)
        "Bulan ini sebelum tanggal 15."
    else
        "Awal bulan depan, sebelum tanggal 15."

/** Milidetik sampai awal menit berikutnya (+50ms supaya menit sudah berganti). */
internal fun Logic.millisToNextMinute(nowMillis: Long): Long =
    60_000L - (nowMillis % 60_000L) + 50L
internal fun Logic.prayers(cal: Calendar, lat: Double = -7.8, lon: Double = 110.4, tz: Double = 7.0): List<Prayer> {
    val doy = cal.get(Calendar.DAY_OF_YEAR).toDouble()
    val decl = -23.44 * cos(Math.toRadians(360.0 / 365.0 * (doy + 10)))
    val b = Math.toRadians(360.0 / 365.0 * (doy - 81))
    val eot = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b) // menit
    val noon = 12 * 60 - eot + (tz * 15 - lon) * 4
    fun hourAngle(altDeg: Double): Double {
        val c = (sin(Math.toRadians(altDeg)) - sin(Math.toRadians(lat)) * sin(Math.toRadians(decl))) /
                (cos(Math.toRadians(lat)) * cos(Math.toRadians(decl)))
        return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0))) * 4 // menit
    }
    val sunrise = noon - hourAngle(-0.833)
    val sunset = noon + hourAngle(-0.833)
    // Ashar Syafi'i: bayangan = tinggi benda + bayangan tengah hari
    val asrAlt = Math.toDegrees(atan(1.0 / (1.0 + tan(Math.toRadians(abs(lat - decl))))))
    return listOf(
        Prayer("Subuh", (noon - hourAngle(-20.0) + 2).roundToInt()),
        Prayer("Terbit", (sunrise - 2).roundToInt()),
        Prayer("Dzuhur", (noon + 2).roundToInt()),
        Prayer("Ashar", (noon + hourAngle(asrAlt) + 2).roundToInt()),
        Prayer("Maghrib", (sunset + 2).roundToInt()),
        Prayer("Isya", (noon + hourAngle(-18.0) + 2).roundToInt())
    )
}
internal fun Logic.nextPrayer(cal: Calendar): Prayer {
    val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val list = prayers(cal).filter { it.name != "Terbit" }
    return list.firstOrNull { it.minutes > now } ?: list.first()
}

// ---------- profil ----------
internal fun Logic.dailyQuote(dayOfYear: Int): Pair<String, String> =
    dailyQuotes[((dayOfYear % dailyQuotes.size) + dailyQuotes.size) % dailyQuotes.size]

// ---------- urutan folder ----------
/** mode: nama | sering | custom. ids stabil, counts hitungan ketuk lokal. */
internal fun Logic.recentLabel(nowMillis: Long, thenMillis: Long): String {
    val diff = (nowMillis - thenMillis).coerceAtLeast(0)
    val minutes = diff / 60_000
    return when {
        minutes < 1 -> "Baru saja"
        minutes < 60 -> "$minutes menit lalu"
        minutes < 24 * 60 -> "${minutes / 60} jam lalu"
        minutes < 48 * 60 -> "Kemarin"
        else -> "${minutes / (24 * 60)} hari lalu"
    }
}
/** Gabungkan waktu terakhir dipakai dari beberapa sumber, terbaru dulu. */
internal fun Logic.timerLabel(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
/** Widget bawaan per profil: non-Muslim tidak dipaksa jadwal sholat. */
internal fun Logic.parseBirthdays(raw: String): List<Birthday> = raw.split(";")
    .mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size != 3) null else {
            val d = parts[1].toIntOrNull(); val m = parts[2].toIntOrNull()
            if (parts[0].isBlank() || d == null || m == null ||
                d !in 1..31 || m !in 1..12) null
            else Birthday(parts[0].trim(), d, m)
        }
    }
internal fun Logic.serializeBirthdays(list: List<Birthday>): String =
    list.joinToString(";") { "${it.name}|${it.day}|${it.month}" }
/** Hari sampai ulang tahun/tanggal penting berikutnya. 0 = hari ini. */
internal fun Logic.daysToBirthday(cal: Calendar, day: Int, month: Int): Int {
    val today = cal.clone() as Calendar
    today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0)
    today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0)
    val target = today.clone() as Calendar
    target.set(Calendar.MONTH, month - 1)
    target.set(Calendar.DAY_OF_MONTH,
        minOf(day, target.getActualMaximum(Calendar.DAY_OF_MONTH)))
    if (target.before(today)) target.add(Calendar.YEAR, 1)
    return ((target.timeInMillis - today.timeInMillis) / 86400000L).toInt()
}
internal fun Logic.birthdayLabel(days: Int): String = when (days) {
    0 -> "Hari ini"
    1 -> "Besok"
    else -> "$days hari lagi"
}
/** Peringatan penyimpanan penuh bahasa awam; kosong bila masih lega. */
internal fun Logic.storageWarning(freeBytes: Long, totalBytes: Long): String {
    if (totalBytes <= 0) return ""
    val freeMb = freeBytes / (1024 * 1024)
    val percent = freeBytes * 100 / totalBytes
    return when {
        freeMb < 300 -> "Penyimpanan HP hampir penuh. Sisa sekitar $freeMb MB. " +
            "Minta keluarga membantu menghapus berkas besar atau aplikasi yang tidak dipakai."
        percent < 5 -> "Penyimpanan HP mulai penuh. Sisa sekitar $freeMb MB. " +
            "Sebaiknya keluarga memeriksa foto, video, dan aplikasi besar."
        else -> ""
    }
}
/**
 * Katalog 50 avatar hasil generate, multi gender dan umur.
 * Kelompok: keluarga, lansia, dewasa, remaja, anak, pekerjaan.
 * Urutan sama dengan berkas avatar_1..avatar_50.
 */
