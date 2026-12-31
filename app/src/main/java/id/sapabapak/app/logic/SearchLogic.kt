package id.sapabapak.app.logic

import id.sapabapak.app.Logic
import id.sapabapak.app.Logic.SettingsGroup
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

/** Logika pencarian, bahasa antarmuka, dan kalkulator widget. */
internal fun Logic.mergeRecent(sources: List<Map<String, Long>>, limit: Int = 12): List<Pair<String, Long>> {
    val merged = mutableMapOf<String, Long>()
    sources.forEach { source -> source.forEach { (pkg, time) ->
        if (time > (merged[pkg] ?: 0L)) merged[pkg] = time
    } }
    return merged.entries.map { it.key to it.value }
        .sortedByDescending { it.second }.take(limit)
}
/** Kalkulator besar: hitung berurutan tambah, kurang, kali, bagi. */
internal fun Logic.calculate(expression: String): String {
    val tokens = expression.replace(" ", "")
        .replace("×", "*").replace("÷", "/").replace("−", "-")
    if (tokens.isBlank()) return "0"
    val parts = mutableListOf<String>()
    var current = ""
    tokens.forEachIndexed { index, ch ->
        if (ch in "+-*/" && index > 0 && current.isNotEmpty() &&
            current.last() !in "+-*/") {
            parts.add(current); parts.add(ch.toString()); current = ""
        } else current += ch
    }
    if (current.isNotEmpty()) parts.add(current)
    var result = parts.firstOrNull()?.toDoubleOrNull() ?: return "Tidak bisa"
    var i = 1
    while (i + 1 < parts.size) {
        val value = parts[i + 1].toDoubleOrNull() ?: return "Tidak bisa"
        result = when (parts[i]) {
            "+" -> result + value
            "-" -> result - value
            "*" -> result * value
            "/" -> if (value == 0.0) return "Tidak bisa" else result / value
            else -> return "Tidak bisa"
        }
        i += 2
    }
    return if (result == result.toLong().toDouble() &&
        kotlin.math.abs(result) < 1e15) result.toLong().toString()
    else "%.6f".format(java.util.Locale.US, result).trimEnd('0').trimEnd('.')
}
/** Sisa timer sebagai menit:detik. */
internal fun Logic.searchSettingsGroups(query: String): List<SettingsGroup> {
    val q = query.lowercase().trim()
    if (q.isBlank()) return settingsGroups
    return settingsGroups.filter {
        q in it.name.lowercase() || q in it.desc.lowercase() || q in it.keywords
    }
}

// ---------- NestHome v0.6.0: bahasa, anak, kunci, istirahat ----------
/** Lima bahasa internasional; urutan id, en, ja, es, ar. Arab RTL. */
internal fun Logic.langIndex(code: String): Int =
    languages.indexOfFirst { it.first == code }.coerceAtLeast(0)
internal fun Logic.tr(key: String, code: String): String =
    uiStrings[key]?.getOrNull(langIndex(code)) ?: uiStrings[key]?.firstOrNull() ?: key
internal fun Logic.greetingLang(hour: Int, code: String): String = tr(when (hour) {
    in 4..10 -> "morning"; in 11..14 -> "midday"
    in 15..17 -> "afternoon"; else -> "night" }, code)
/** Jam istirahat anak; rentang bisa melewati tengah malam. start==end mati. */
internal fun Logic.searchMatches(query: String, vararg fields: String): Boolean {
    val q = query.lowercase().trim()
    if (q.isBlank()) return true
    var hay = fields.joinToString(" ").lowercase()
    // Singkatan yang lazim dipakai keluarga.
    if ("whatsapp" in hay) hay += " wa"
    if ("instagram" in hay) hay += " ig"
    if ("facebook" in hay) hay += " fb"
    if ("youtube" in hay) hay += " yt"
    val words = hay.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
    fun subsequence(token: String, word: String): Boolean {
        var i = 0
        for (c in word) if (i < token.length && c == token[i]) i++
        return i == token.length
    }
    return q.split(Regex("\\s+")).all { token ->
        token in hay || words.any { subsequence(token, it) }
    }
}
/** Urutan hasil pencarian: awalan persis dulu, lalu mengandung, lalu abjad. */
internal fun Logic.searchRank(query: String, label: String): Int {
    val q = query.lowercase().trim(); val l = label.lowercase()
    val alias = (q == "wa" && l.startsWith("whatsapp")) ||
        (q == "ig" && l.startsWith("instagram")) ||
        (q == "fb" && l.startsWith("facebook")) ||
        (q == "yt" && l.startsWith("youtube"))
    return when {
        q.isBlank() -> 2
        l == q -> 0
        l.startsWith(q) || alias -> 1
        q in l -> 2
        else -> 3
    }
}
/** Bentuk ikon aplikasi: bulat, squircle, kotak. Radius persen ukuran. */
internal fun Logic.voiceBestMatch(spoken: String, labels: List<String>): Int {
    val q = spoken.lowercase().trim()
        .removePrefix("buka ").removePrefix("tolong buka ").trim()
    if (q.isBlank()) return -1
    var best = -1; var bestRank = 99
    labels.forEachIndexed { i, label ->
        if (searchMatches(q, label)) {
            val rank = searchRank(q, label)
            if (rank < bestRank) { bestRank = rank; best = i }
        }
    }
    return if (bestRank <= 2) best else -1
}
// Pengingat obat opsional per profil. Format simpan:
// nama|07.00,19.00|catatan;nama lain|08.00|
