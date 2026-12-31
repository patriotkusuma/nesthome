package id.sapabapak.app.logic

import id.sapabapak.app.Logic
import id.sapabapak.app.Logic.Medicine
import id.sapabapak.app.Logic.FamilyEvent
import id.sapabapak.app.Logic.SchoolLesson
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

/** Logika keluarga: obat, acara, jadwal sekolah, cuaca BMKG. */
internal fun Logic.parseMedicines(raw: String): List<Medicine> = raw.split(";")
    .mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size < 2 || parts[0].isBlank()) null else {
            val times = parts[1].split(",").map { it.trim() }
                .filter { it.matches(Regex("""\d{1,2}[.:]\d{2}""")) }
                .map { it.replace('.', ':').padStart(5, '0') }
                .distinct().sorted()
            if (times.isEmpty()) null
            else Medicine(parts[0].trim(), times,
                parts.getOrNull(2)?.trim() ?: "")
        }
    }
internal fun Logic.serializeMedicines(list: List<Medicine>): String =
    list.joinToString(";") {
        "${it.name.replace(";", " ").replace("|", " ")}|" +
        it.times.joinToString(",") + "|" +
        it.note.replace(";", " ").replace("|", " ") }
/** Dosis berikutnya hari ini sesudah jam sekarang; null bila sudah lewat semua. */
internal fun Logic.nextMedicineToday(list: List<Medicine>, nowMinutes: Int):
        Pair<Medicine, String>? =
    list.flatMap { med -> med.times.map { med to it } }
        .map { it to (it.second.substringBefore(':').toInt() * 60 +
            it.second.substringAfter(':').toInt()) }
        .filter { it.second >= nowMinutes }
        .minByOrNull { it.second }?.first
// Acara keluarga: judul|2026-12-31|09.00|tempat
internal fun Logic.parseFamilyEvents(raw: String): List<FamilyEvent> = raw.split(";")
    .mapNotNull { entry ->
        val p = entry.split("|")
        if (p.size < 2 || p[0].isBlank() ||
            !p[1].trim().matches(Regex("""\d{4}-\d{2}-\d{2}"""))) null
        else FamilyEvent(p[0].trim(), p[1].trim(),
            p.getOrNull(2)?.trim()?.replace('.', ':') ?: "",
            p.getOrNull(3)?.trim() ?: "")
    }.sortedWith(compareBy({ it.date }, { it.time }))
internal fun Logic.serializeFamilyEvents(list: List<FamilyEvent>): String =
    list.joinToString(";") {
        "${it.title.replace(";", " ").replace("|", " ")}|${it.date}|" +
        "${it.time}|${it.place.replace(";", " ").replace("|", " ")}" }
internal fun Logic.upcomingEvents(list: List<FamilyEvent>, today: String,
                   limit: Int = 3): List<FamilyEvent> =
    list.filter { it.date >= today }.take(limit)
// Jadwal sekolah mingguan: mata pelajaran|hari 1=Senin..7=Minggu|07.00|ruang
internal fun Logic.parseSchoolLessons(raw: String): List<SchoolLesson> = raw.split(";")
    .mapNotNull { entry ->
        val p = entry.split("|")
        val day = p.getOrNull(1)?.trim()?.toIntOrNull()
        if (p.size < 3 || p[0].isBlank() || day == null || day !in 1..7) null
        else SchoolLesson(p[0].trim(), day,
            p[2].trim().replace('.', ':'), p.getOrNull(3)?.trim() ?: "")
    }.sortedWith(compareBy({ it.day }, { it.time }))
internal fun Logic.serializeSchoolLessons(list: List<SchoolLesson>): String =
    list.joinToString(";") {
        "${it.title.replace(";", " ").replace("|", " ")}|${it.day}|" +
        "${it.time}|${it.place.replace(";", " ").replace("|", " ")}" }
/** Calendar.DAY_OF_WEEK (1=Minggu) ke hari sekolah (1=Senin..7=Minggu). */
internal fun Logic.schoolDayOfWeek(calendarDayOfWeek: Int): Int =
    if (calendarDayOfWeek == 1) 7 else calendarDayOfWeek - 1
internal fun Logic.schoolToday(list: List<SchoolLesson>, calendarDayOfWeek: Int):
        List<SchoolLesson> =
    list.filter { it.day == schoolDayOfWeek(calendarDayOfWeek) }
internal fun Logic.validAdm4(code: String): Boolean =
    code.trim().matches(Regex("""\d{2}\.\d{2}\.\d{2}\.\d{4}"""))
/**
 * Pilih slot prakiraan BMKG terdekat yang belum lewat dari daftar
 * local_datetime ("2026-12-30 16:00:00"). Bila semua lewat, slot
 * terakhir; kosong bila tidak ada data. Tidak mengarang cuaca.
 */
internal fun Logic.bmkgSlotIndex(localDatetimes: List<String>, nowLocal: String): Int {
    if (localDatetimes.isEmpty()) return -1
    val idx = localDatetimes.indexOfFirst { it >= nowLocal }
    return if (idx >= 0) idx else localDatetimes.size - 1
}
