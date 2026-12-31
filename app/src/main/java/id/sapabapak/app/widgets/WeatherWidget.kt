package id.sapabapak.app.widgets

import id.sapabapak.app.logic.*

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.location.Geocoder
import android.location.LocationManager
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import org.json.JSONObject
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.i18n.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Widget cuaca asli BMKG per kelurahan/desa. */
internal fun MainActivity.weatherAdm4(): String =
    prefs.getString("cuaca_adm4", "") ?: ""

internal fun MainActivity.weatherWidget(): View {
    val box = cardBox()
    box.addView(row(iconBadge(R.drawable.ic_cloud,
            settingColor("#1E88C7"), 28),
        text("Cuaca BMKG", 14f, ink, true).oneLine().apply {
            setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
        text("›", 18f, gold, true)))
    val body = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL }
    box.addView(body)
    fun render() {
        body.removeAllViews()
        val adm4 = weatherAdm4()
        if (!Logic.validAdm4(adm4)) {
            body.addView(text(
                "Lokasi cuaca belum dipilih. Keluarga memilih kota " +
                "atau menulis kode kelurahan/desa di Pengaturan, " +
                "Widget Beranda, Cuaca BMKG.", 15f, ink, true).apply {
                setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
            body.addView(text("Sumber data prakiraan: BMKG.",
                12f, muted).apply { setPadding(0, dp(4), 0, 0) })
            return
        }
        val parsed = parseWeatherCache()
        if (parsed == null) {
            body.addView(text(
                if (weatherFetching) "Mengambil prakiraan dari BMKG..."
                else "Prakiraan BMKG belum tersedia. Periksa internet, " +
                    "lalu ketuk widget ini untuk mencoba lagi.",
                15f, ink, true).apply {
                setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
            body.addView(text("Sumber data prakiraan: BMKG.",
                12f, muted).apply { setPadding(0, dp(4), 0, 0) })
            return
        }
        val (location, slots, fetchedAt) = parsed
        val nowLocal = "%04d-%02d-%02d %02d:%02d:00".format(
            Calendar.getInstance().get(Calendar.YEAR),
            Calendar.getInstance().get(Calendar.MONTH) + 1,
            Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
            Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            Calendar.getInstance().get(Calendar.MINUTE))
        val idx = Logic.bmkgSlotIndex(slots.map { it.first }, nowLocal)
        val slot = slots.getOrNull(idx)
        if (slot == null) {
            body.addView(text("Prakiraan BMKG belum tersedia untuk " +
                "lokasi ini.", 15f, ink, true).apply {
                setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
            return
        }
        body.addView(text(slot.second, 19f, ink, true).apply {
            setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.15f) })
        body.addView(text(location, 13f, muted).apply {
            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f) })
        val stale = System.currentTimeMillis() - fetchedAt > 3_600_000L
        body.addView(text(
            (if (weatherFetching) "Memperbarui dari BMKG. " else "") +
            "Sumber: BMKG, diambil " +
            Logic.recentLabel(System.currentTimeMillis(), fetchedAt)
                .lowercase() +
            if (stale) ". Data terakhir, ketuk untuk memperbarui." else ".",
            12f, muted).apply {
            setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.2f) })
    }
    render()
    box.isClickable = true
    box.contentDescription = "Cuaca BMKG"
    box.setOnClickListener { showWeatherDetail { render() } }
    maybeFetchWeather { if (screen == "home") render() }
    return box
}

/** Cache BMKG: lokasi, slot (local_datetime, ringkasan), waktu ambil. */
internal fun MainActivity.parseWeatherCache():
        Triple<String, List<Pair<String, String>>, Long>? {
    val adm4 = weatherAdm4()
    if (prefs.getString("cuaca_cache_adm4", "") != adm4) return null
    val raw = prefs.getString("cuaca_cache", "") ?: ""
    if (raw.isBlank()) return null
    return runCatching {
        val root = JSONObject(raw)
        val loc = root.optJSONObject("lokasi")
        val location = listOf(
            loc?.optString("desa") ?: "",
            loc?.optString("kecamatan") ?: "",
            loc?.optString("kotkab") ?: "",
            loc?.optString("provinsi") ?: "")
            .filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { "Lokasi pilihan keluarga" }
        val days = root.optJSONArray("data")
            ?.optJSONObject(0)?.optJSONArray("cuaca")
        val slots = mutableListOf<Pair<String, String>>()
        if (days != null) for (d in 0 until days.length()) {
            val day = days.optJSONArray(d) ?: continue
            for (i in 0 until day.length()) {
                val slot = day.optJSONObject(i) ?: continue
                val local = slot.optString("local_datetime")
                if (local.isBlank()) continue
                val desc = slot.optString("weather_desc")
                    .ifBlank { "Prakiraan BMKG" }
                val temp = slot.opt("t")?.toString()?.toDoubleOrNull()
                val humidity = slot.opt("hu")?.toString()
                val wind = slot.opt("ws")?.toString()
                val summary = desc +
                    (if (temp != null) ", ${temp.toInt()}°C" else "") +
                    (if (!humidity.isNullOrBlank() && humidity != "null")
                        ", lembap $humidity%" else "") +
                    (if (!wind.isNullOrBlank() && wind != "null")
                        ", angin $wind km/jam" else "") +
                    " (jam " + local.substring(11, 16).replace(':', '.') + ")"
                slots.add(local to summary)
            }
        }
        if (slots.isEmpty()) null
        else Triple(location, slots.sortedBy { it.first },
            prefs.getLong("cuaca_cache_at", 0L))
    }.getOrNull()
}

internal fun MainActivity.maybeFetchWeather(onDone: () -> Unit) {
    val adm4 = weatherAdm4()
    if (!Logic.validAdm4(adm4) || weatherFetching) return
    val fresh = prefs.getString("cuaca_cache_adm4", "") == adm4 &&
        System.currentTimeMillis() -
            prefs.getLong("cuaca_cache_at", 0L) < 3_600_000L
    if (fresh) return
    weatherFetching = true
    Thread {
        val body = fetchBmkg(adm4)
        mainHandler.post {
            weatherFetching = false
            if (body != null) {
                prefs.edit().putString("cuaca_cache", body)
                    .putString("cuaca_cache_adm4", adm4)
                    .putLong("cuaca_cache_at",
                        System.currentTimeMillis()).apply()
            }
            onDone()
        }
    }.start()
}

internal fun MainActivity.fetchBmkg(adm4: String): String? {
    // Alamat baru BMKG lebih dulu, alamat lama sebagai cadangan.
    val urls = listOf(
        "https://www.bmkg.go.id/publik/cuaca/$adm4",
        "https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4=$adm4")
    for (url in urls) {
        val text = runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", "NestHome/0.8.4")
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
                .takeIf { it.contains("\"cuaca\"") }
        }.getOrNull()
        if (text != null) return text
    }
    return null
}

internal fun MainActivity.showWeatherDetail(onDone: () -> Unit) {
    val adm4 = weatherAdm4()
    val parsed = parseWeatherCache()
    val message = when {
        !Logic.validAdm4(adm4) ->
            "Lokasi cuaca belum dipilih. Keluarga memilih kota atau " +
            "menulis kode kelurahan/desa (adm4) di Pengaturan, " +
            "Widget Beranda, Cuaca BMKG. Sumber data: BMKG."
        parsed == null ->
            "Prakiraan BMKG belum tersedia. Periksa internet HP, " +
            "lalu coba Perbarui. NestHome tidak mengarang cuaca. " +
            "Sumber data: BMKG."
        else -> {
            val (location, slots, fetchedAt) = parsed
            val nowLocal = "%04d-%02d-%02d %02d:%02d:00".format(
                Calendar.getInstance().get(Calendar.YEAR),
                Calendar.getInstance().get(Calendar.MONTH) + 1,
                Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                Calendar.getInstance().get(Calendar.MINUTE))
            val idx = Logic.bmkgSlotIndex(slots.map { it.first }, nowLocal)
            "Lokasi dari BMKG: $location.\n\n" +
            slots.drop(idx.coerceAtLeast(0)).take(6)
                .joinToString("\n") { it.second } +
            "\n\nSumber data prakiraan cuaca: BMKG, diambil " +
            Logic.recentLabel(System.currentTimeMillis(), fetchedAt)
                .lowercase() + ". Ini prakiraan, bukan pengamatan " +
            "cuaca saat ini."
        }
    }
    showDialog("Cuaca BMKG", message, null, "Perbarui", {
        prefs.edit().remove("cuaca_cache_at").apply()
        maybeFetchWeather {
            onDone()
            toast(if (parseWeatherCache() != null)
                "Cuaca BMKG diperbarui."
            else "BMKG belum bisa dihubungi. Data terakhir tetap tampil.")
        }
        true
    }, "Tutup")
}



/** Nama daerah dari lokasi HP, membantu memilih lokasi cuaca BMKG. */
internal fun MainActivity.showGpsAreaName() {
    if (checkSelfPermission(
            android.Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) {
        showDialog("Izin lokasi",
            "NestHome memakai lokasi kasar HP hanya untuk " +
            "menampilkan nama daerah di sini, supaya keluarga " +
            "mudah memilih kota cuaca BMKG yang dekat. Lokasi " +
            "tidak dikirim ke mana pun. Layar izin berikutnya " +
            "dari sistem HP.",
            null, "Lanjut", {
                requestPermissions(arrayOf(
                    android.Manifest.permission.ACCESS_COARSE_LOCATION), 45)
                true
            })
        return
    }
    toast("Mencari nama daerah dari lokasi HP...")
    Thread {
        val name = runCatching {
            val manager = getSystemService(Context.LOCATION_SERVICE)
                as LocationManager
            val location = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER)
                .firstNotNullOfOrNull { provider ->
                    runCatching {
                        manager.getLastKnownLocation(provider)
                    }.getOrNull()
                } ?: return@runCatching ""
            @Suppress("DEPRECATION")
            val addresses = Geocoder(this, Locale("id", "ID"))
                .getFromLocation(location.latitude,
                    location.longitude, 1)
            val address = addresses?.firstOrNull()
                ?: return@runCatching ""
            listOf(address.subLocality ?: "", address.locality ?: "",
                address.subAdminArea ?: "", address.adminArea ?: "")
                .filter { it.isNotBlank() }.distinct()
                .joinToString(", ")
        }.getOrDefault("")
        mainHandler.post {
            if (name.isBlank()) {
                showDialog("Lokasi HP",
                    "Nama daerah belum bisa dibaca dari HP ini. " +
                    "Pilih kota contoh yang paling dekat, atau " +
                    "tulis kode kelurahan/desa sendiri.",
                    null, "Saya mengerti", { true })
            } else {
                prefs.edit().putString("cuaca_gps_nama", name).apply()
                showDialog("Lokasi HP sekarang",
                    "HP ini berada di sekitar: $name.\n\n" +
                    "BMKG memakai kode kelurahan/desa, jadi pilih " +
                    "kota contoh terdekat di atas atau tulis kode " +
                    "kelurahan/desa daerah ini. Nama lokasi cuaca " +
                    "yang tampil tetap dari jawaban BMKG.",
                    null, "Saya mengerti", { true })
            }
        }
    }.start()
}

// ---------- Pencarian satu tempat ----------
/**
 * Cari aplikasi, kontak keluarga, folder, widget, pengaturan, dan
 * internet dalam satu tempat. Hasil langsung tampil saat mengetik,
 * dari cache aplikasi yang sudah dimuat di latar. Aplikasi
 * tersembunyi tidak ikut tampil.
 */
