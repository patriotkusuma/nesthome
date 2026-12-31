package id.sapabapak.app.logic

import id.sapabapak.app.Logic
import id.sapabapak.app.Logic.RecentUsage
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

/** Logika keamanan: PIN, auto close, blokir iklan, penipuan, mode anak. */
internal fun Logic.pinHash(pin: String): String =
    MessageDigest.getInstance("SHA-256").digest("sapa-bapak:$pin".toByteArray())
        .joinToString("") { "%02x".format(it) }
internal fun Logic.autoCloseDelayLabel(minutes: Int): String = when (minutes) {
    0 -> "Manual saja"
    15 -> "15 menit"
    30 -> "30 menit"
    60 -> "1 jam"
    180 -> "3 jam"
    else -> "$minutes menit"
}
/** Pemeriksaan berkala cukup jarang supaya tidak menguras baterai. */
internal fun Logic.autoCloseCheckIntervalMinutes(delayMinutes: Int): Int = when {
    delayMinutes <= 0 -> 0
    delayMinutes <= 30 -> 15
    delayMinutes <= 60 -> 30
    else -> 60
}
internal fun Logic.shouldAutoClose(nowMillis: Long, usage: RecentUsage,
                    delayMinutes: Int): Boolean {
    if (delayMinutes <= 0 || usage.lastBackgroundAt <= 0L) return false
    if (usage.lastForegroundAt > usage.lastBackgroundAt) return false
    return nowMillis - usage.lastBackgroundAt >= delayMinutes * 60_000L
}
internal fun Logic.autoCloseProtectionReason(
    pkg: String, label: String = "",
    familyExcluded: Collection<String> = emptyList(),
    activePackages: Collection<String> = emptyList(),
    systemApp: Boolean = false
): String {
    val p = pkg.lowercase()
    val name = label.lowercase()
    return when {
        pkg in familyExcluded -> "dikecualikan keluarga"
        pkg in activePackages -> "sedang aktif"
        isFinancePackage(pkg) -> "aplikasi keuangan"
        pkg in communicationPackages ||
            listOf("whatsapp", "telegram", "signal", "messenger",
                "telepon", "pesan", "gmail", "outlook")
                .any { it in name } -> "komunikasi penting"
        pkg in navigationPackages ||
            listOf("maps", "peta", "waze", "navigasi")
                .any { it in name } -> "navigasi"
        pkg in musicPackages ||
            listOf("spotify", "joox", "musik", "music")
                .any { it in name } -> "musik"
        pkg in downloadPackages || "download" in p ||
            "unduhan" in name -> "unduhan"
        systemApp -> "aplikasi sistem HP"
        else -> ""
    }
}
/**
 * Tanda aplikasi besar yang lama tidak dibuka. Ukuran dari berkas
 * aplikasi terpasang; ini tanda bantu, bukan janji RAM bebas.
 */
internal fun Logic.heavyRecentLabel(sizeBytes: Long, nowMillis: Long,
                     lastUsedAt: Long, delayMinutes: Int): String {
    val idleNeeded = maxOf(delayMinutes, 60) * 60_000L
    return if (sizeBytes >= 300L * 1024 * 1024 &&
        lastUsedAt > 0L && nowMillis - lastUsedAt >= idleNeeded)
        "Besar, lama tidak dibuka"
    else ""
}

// ---------- v0.4.0 perlindungan, ad block, pengaturan berkelompok ----------
/** Target volume dering dari persen keluarga (50..100), dibulatkan ke atas. */
internal fun Logic.ringTarget(maxVolume: Int, percent: Int): Int {
    if (maxVolume <= 0) return 0
    val pct = percent.coerceIn(10, 100)
    return ((maxVolume * pct + 99) / 100).coerceIn(1, maxVolume)
}
/** Domain iklan/pelacak yang dikenal; cocok domain itu sendiri dan subdomain. */
internal fun Logic.isAdHost(host: String?): Boolean {
    val h = host?.lowercase()?.trim()?.trimEnd('.') ?: return false
    if (h.isBlank()) return false
    return adHosts.any { entry ->
        val domain = entry.substringBefore('/')
        h == domain || h.endsWith(".$domain")
    }
}
/** Paket keuangan Indonesia: membuka ini memicu peringatan penipuan. */
internal fun Logic.isFinancePackage(pkg: String?): Boolean = pkg != null && pkg in financePackages
/** Tautan mencurigakan sederhana: bukan https, IP mentah, atau kata umpan. */
internal fun Logic.suspiciousLink(url: String?): Boolean {
    val u = url?.lowercase()?.trim() ?: return false
    if (u.isBlank()) return false
    if (!u.startsWith("https://")) return true
    val host = u.removePrefix("https://").substringBefore('/').substringBefore(':')
    if (host.matches(Regex("""\d+\.\d+\.\d+\.\d+"""))) return true
    val bait = listOf("hadiah","gratis","menang","undian","klik-disini","verifikasi-akun","blokir")
    return bait.any { it in u }
}
/** Urutan blok Beranda sah: tersimpan yang dikenal dulu, sisanya bawaan. */
internal fun Logic.isBedtime(hour: Int, start: Int, end: Int): Boolean {
    if (start == end) return false
    val h = ((hour % 24) + 24) % 24
    return if (start < end) h in start until end else h >= start || h < end
}
internal fun Logic.screenTimeExceeded(usedSeconds: Long, limitMinutes: Int): Boolean =
    limitMinutes > 0 && usedSeconds >= limitMinutes * 60L
/** Aplikasi yang boleh dibuka mode anak: daftar keluarga, atau kosong=semua folder belajar. */
internal fun Logic.kidAllowed(pkg: String, allowed: List<String>): Boolean =
    allowed.isEmpty() || pkg in allowed
internal fun Logic.isLockedApp(pkg: String, locked: List<String>, lockFinance: Boolean): Boolean =
    pkg in locked || (lockFinance && isFinancePackage(pkg))

// ---------- NestHome v0.7.0: badge, pencarian, avatar, pengingat ----------
/** Angka badge notifikasi: 0 disembunyikan, lebih dari 99 tampil 99+. */
internal fun Logic.badgeLabel(count: Int): String = when {
    count <= 0 -> ""
    count > 99 -> "99+"
    else -> count.toString()
}
/** Cocok pencarian satu tempat: semua kata harus ada, tidak peka huruf. */
internal fun Logic.visibleApps(pkgs: List<String>, hidden: List<String>): List<String> =
    pkgs.filter { it !in hidden }
/** Label aplikasi ganda/profil kerja supaya tidak tertukar. */
internal fun Logic.duplicateLabel(label: String, profileLabel: String): String =
    if (profileLabel.isBlank()) label else "$label ($profileLabel)"
