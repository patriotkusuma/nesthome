package id.sapabapak.app

import id.sapabapak.app.logic.*

import android.app.Notification
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

/**
 * Notifikasi besar sederhana: hanya membaca judul dan isi notifikasi yang
 * masuk supaya bisa ditampilkan besar di dalam NestHome. Data disimpan
 * lokal di HP ini saja (maksimal 30 terakhir), tidak dikirim ke mana pun.
 * Izinnya diberikan keluarga lewat pengaturan sistem HP; tanpa izin itu
 * layanan ini tidak pernah jalan.
 */
class BigNotificationListener : NotificationListenerService() {
    /**
     * Angka badge per aplikasi dari notifikasi aktif yang belum dibaca.
     * WhatsApp, email, pesan, telepon, dan aplikasi lain dihitung sama;
     * angka hilang sendiri saat notifikasinya dibaca/dihapus. Hanya
     * jumlah per paket yang disimpan lokal, untuk ikon di NestHome.
     */
    private fun refreshBadgeCounts() {
        runCatching {
            val counts = mutableMapOf<String, Int>()
            val ongoing = mutableSetOf<String>()
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName == packageName) return@forEach
                if (sbn.isOngoing) { ongoing += sbn.packageName; return@forEach }
                val n = sbn.notification.number
                counts[sbn.packageName] = maxOf(counts[sbn.packageName] ?: 0,
                    if (n > 0) n else (counts[sbn.packageName] ?: 0) + 1)
            }
            val json = JSONObject()
            counts.forEach { (pkg, count) -> json.put(pkg, count) }
            getSharedPreferences("sapa", MODE_PRIVATE).edit()
                .putString("notif_counts", json.toString())
                // Hanya nama paket notifikasi berjalan, untuk melindungi
                // musik/navigasi/telepon/unduhan dari auto close.
                .putString("notif_ongoing", ongoing.joinToString(","))
                .apply()
        }
    }
    override fun onListenerConnected() { refreshBadgeCounts() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshBadgeCounts()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshBadgeCounts()
        runCatching {
            if (sbn == null || sbn.packageName == packageName) return
            val extras = sbn.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
            if (title.isBlank() && text.isBlank()) return
            val appLabel = runCatching {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            }.getOrDefault(sbn.packageName)
            val prefs = getSharedPreferences("sapa", MODE_PRIVATE)
            val old = runCatching { JSONArray(prefs.getString("notif_list", "[]")) }
                .getOrDefault(JSONArray())
            val item = JSONObject()
                .put("app", appLabel).put("pkg", sbn.packageName)
                .put("title", title).put("text", text)
                .put("time", sbn.postTime)
            val out = JSONArray().put(item)
            var i = 0
            while (i < old.length() && out.length() < 30) { out.put(old.get(i)); i++ }
            prefs.edit().putString("notif_list", out.toString()).apply()
        }
    }
}

/**
 * Blokir iklan lewat VPN lokal (opsional, mati bawaan).
 *
 * Jujur batasnya: tanpa VPN lokal Android tidak mengizinkan aplikasi
 * memblokir iklan di aplikasi lain. VPN ini hanya menangani pertanyaan
 * DNS (alamat situs) di HP ini sendiri: domain iklan yang dikenal dijawab
 * "tidak ada", pertanyaan lain diteruskan ke DNS umum. Isi lalu lintas
 * aplikasi tidak dibaca, tidak disimpan, dan tidak dikirim ke server kami
 * (kami tidak punya server). VPN lain tidak bisa jalan bersamaan.
 */
class AdBlockVpnService : VpnService() {
    @Volatile private var running = false
    private var tun: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopVpn(); return START_NOT_STICKY }
        if (running) return START_STICKY
        val established = runCatching {
            Builder()
                .setSession("NestHome — blokir iklan")
                .addAddress("10.8.0.2", 32)
                .addDnsServer("10.8.0.1")
                .addRoute("10.8.0.1", 32)
                .setBlocking(true)
                .establish()
        }.getOrNull()
        if (established == null) {
            setState(false); stopSelf(); return START_NOT_STICKY
        }
        tun = established; running = true; setState(true)
        thread(name = "sapa-adblock-dns", isDaemon = true) { loop(established) }
        return START_STICKY
    }

    private fun setState(on: Boolean) = runCatching {
        getSharedPreferences("sapa", MODE_PRIVATE).edit()
            .putBoolean("adblock_vpn_running", on).apply()
    }

    private fun stopVpn() {
        running = false; setState(false)
        runCatching { tun?.close() }; tun = null; stopSelf()
    }

    override fun onRevoke() { stopVpn(); super.onRevoke() }
    override fun onDestroy() {
        running = false; setState(false)
        runCatching { tun?.close() }; tun = null
        super.onDestroy()
    }

    private fun loop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buffer = ByteArray(32767)
        while (running) {
            val length = runCatching { input.read(buffer) }.getOrDefault(-1)
            if (length <= 0) {
                if (!running) break
                runCatching { Thread.sleep(50) }; continue
            }
            val packet = buffer.copyOf(length)
            thread(isDaemon = true) {
                runCatching {
                    val response = handleDns(packet) ?: return@runCatching
                    synchronized(output) { output.write(response) }
                }
            }
        }
    }

    /** Balas paket IPv4/UDP DNS; null bila bukan DNS yang bisa ditangani. */
    private fun handleDns(packet: ByteArray): ByteArray? {
        if (packet.size < 28) return null
        val version = (packet[0].toInt() shr 4) and 0xF
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0xF) * 4
        if (ihl < 20 || packet.size < ihl + 8) return null
        if (packet[9].toInt() != 17) return null // bukan UDP
        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val srcPort = u16(packet, ihl); val dstPort = u16(packet, ihl + 2)
        if (dstPort != 53) return null
        val dns = packet.copyOfRange(ihl + 8, packet.size)
        if (dns.size < 12) return null
        val domain = dnsQuestionDomain(dns) ?: return null
        val answerDns: ByteArray = if (Logic.isAdHost(domain)) {
            nxDomain(dns)
        } else {
            forwardDns(dns) ?: return null
        }
        return buildUdpPacket(dstIp, srcIp, 53, srcPort, answerDns)
    }

    private fun u16(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun dnsQuestionDomain(dns: ByteArray): String? {
        if (u16(dns, 4) < 1) return null
        var pos = 12; val labels = mutableListOf<String>()
        while (pos < dns.size) {
            val len = dns[pos].toInt() and 0xFF
            if (len == 0) break
            if (len > 63 || pos + 1 + len > dns.size) return null
            labels.add(String(dns, pos + 1, len, Charsets.US_ASCII))
            pos += 1 + len
        }
        return labels.joinToString(".").ifBlank { null }
    }

    private fun nxDomain(dns: ByteArray): ByteArray {
        // Salin pertanyaan, tandai jawaban NXDOMAIN (tidak ada).
        var end = 12
        while (end < dns.size && dns[end].toInt() != 0) end += 1 + (dns[end].toInt() and 0xFF)
        end = minOf(dns.size, end + 5) // nol penutup + tipe + kelas
        val out = dns.copyOf(end)
        out[2] = 0x81.toByte(); out[3] = 0x83.toByte() // QR, RD, RA, NXDOMAIN
        out[6] = 0; out[7] = 0; out[8] = 0; out[9] = 0; out[10] = 0; out[11] = 0
        return out
    }

    private fun forwardDns(dns: ByteArray): ByteArray? = runCatching {
        DatagramSocket().use { socket ->
            protect(socket)
            socket.soTimeout = 3000
            val server = InetAddress.getByName("8.8.8.8")
            socket.send(DatagramPacket(dns, dns.size, server, 53))
            val buf = ByteArray(4096)
            val reply = DatagramPacket(buf, buf.size)
            socket.receive(reply)
            buf.copyOf(reply.length)
        }
    }.getOrNull()

    private fun buildUdpPacket(srcIp: ByteArray, dstIp: ByteArray,
                               srcPort: Int, dstPort: Int,
                               payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val out = ByteArray(total)
        out[0] = 0x45; out[1] = 0
        out[2] = (total shr 8).toByte(); out[3] = total.toByte()
        out[8] = 64; out[9] = 17
        System.arraycopy(srcIp, 0, out, 12, 4)
        System.arraycopy(dstIp, 0, out, 16, 4)
        val checksum = ipChecksum(out, 20)
        out[10] = (checksum shr 8).toByte(); out[11] = checksum.toByte()
        out[20] = (srcPort shr 8).toByte(); out[21] = srcPort.toByte()
        out[22] = (dstPort shr 8).toByte(); out[23] = dstPort.toByte()
        val udpLen = 8 + payload.size
        out[24] = (udpLen shr 8).toByte(); out[25] = udpLen.toByte()
        out[26] = 0; out[27] = 0 // checksum UDP 0 sah untuk IPv4
        System.arraycopy(payload, 0, out, 28, payload.size)
        return out
    }

    private fun ipChecksum(header: ByteArray, length: Int): Int {
        var sum = 0L; var i = 0
        while (i < length) {
            sum += ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            i += 2
        }
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }

    companion object { const val ACTION_STOP = "id.sapabapak.app.STOP_ADBLOCK" }
}

/**
 * Kunci layar ketuk dua kali: hanya kebijakan force-lock. Keluarga harus
 * menyalakannya sendiri di pengaturan sistem HP; tanpa izin itu NestHome
 * tidak bisa mengunci layar dan mengatakannya jujur di Pengaturan.
 */
class NestDeviceAdmin : android.app.admin.DeviceAdminReceiver()

/**
 * Pengingat ulang tahun dan tanggal penting keluarga. Alarm harian jam
 * 09.00 memeriksa tanggal yang disimpan keluarga di HP ini; bila hari ini
 * atau besok, notifikasi sederhana tampil. Tidak ada data yang dikirim.
 */
class BirthdayReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent?) {
        runCatching {
            val prefs = context.getSharedPreferences("sapa",
                android.content.Context.MODE_PRIVATE)
            val list = Logic.parseBirthdays(
                prefs.getString("birthdays", "") ?: "")
            val cal = java.util.Calendar.getInstance()
            val due = list.filter {
                Logic.daysToBirthday(cal, it.day, it.month) <= 1 }
            if (due.isNotEmpty() &&
                prefs.getBoolean("birthday_reminder", true)) {
                val manager = context.getSystemService(
                    android.content.Context.NOTIFICATION_SERVICE)
                    as android.app.NotificationManager
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    manager.createNotificationChannel(
                        android.app.NotificationChannel("keluarga",
                            "Keluarga NestHome",
                            android.app.NotificationManager.IMPORTANCE_DEFAULT))
                }
                val text = due.joinToString(", ") {
                    val d = Logic.daysToBirthday(cal, it.day, it.month)
                    "${it.name}: ${Logic.birthdayLabel(d).lowercase()}" }
                val open = android.app.PendingIntent.getActivity(context, 7,
                    Intent(context, MainActivity::class.java),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE)
                val notif = if (android.os.Build.VERSION.SDK_INT >= 26)
                    Notification.Builder(context, "keluarga")
                else @Suppress("DEPRECATION") Notification.Builder(context)
                manager.notify(7001, notif
                    .setSmallIcon(R.drawable.ic_heart)
                    .setContentTitle("Ulang tahun dan tanggal penting")
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build())
            }
            scheduleBirthdayReminder(context)
        }
    }
    companion object {
        fun scheduleBirthdayReminder(context: android.content.Context) {
            runCatching {
                val prefs = context.getSharedPreferences("sapa",
                    android.content.Context.MODE_PRIVATE)
                if (!prefs.getBoolean("birthday_reminder", true)) return
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 9)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    if (before(java.util.Calendar.getInstance()))
                        add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                val pending = android.app.PendingIntent.getBroadcast(
                    context, 7002,
                    Intent(context, BirthdayReminderReceiver::class.java),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE)
                val alarm = context.getSystemService(
                    android.content.Context.ALARM_SERVICE)
                    as android.app.AlarmManager
                alarm.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis, pending)
            }
        }
    }
}

/**
 * Engine auto close aplikasi recent.
 *
 * Jujur batas Android: aplikasi biasa hanya bisa meminta proses latar
 * aplikasi lain ditutup sejauh Android mengizinkan
 * (killBackgroundProcesses). Ini tidak membunuh paksa aplikasi yang
 * sedang di depan, layanan penting, atau menghapus kartu recent sistem.
 * Karena itu NestHome hanya menutup aplikasi yang sudah masuk latar
 * melewati jeda pilihan keluarga, dan melindungi komunikasi, keuangan,
 * musik, navigasi, telepon, unduhan, aplikasi sistem, aplikasi aktif,
 * serta pengecualian keluarga.
 */
object AutoCloseEngine {
    data class Plan(
        val candidates: List<String>,
        val protectedCount: Int,
        val recentCount: Int,
        val blockedReason: String = ""
    )

    private fun prefs(context: android.content.Context) =
        context.getSharedPreferences("sapa", android.content.Context.MODE_PRIVATE)

    fun familyExcluded(context: android.content.Context): List<String> =
        (prefs(context).getString("auto_close_excluded", "") ?: "")
            .split(",").filter { it.isNotBlank() }

    fun hasUsageAccess(context: android.content.Context): Boolean = runCatching {
        val appOps = context.getSystemService(android.content.Context.APP_OPS_SERVICE)
            as android.app.AppOpsManager
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), context.packageName) ==
            android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /**
     * Waktu aplikasi terakhir masuk depan dan masuk latar dari data
     * penggunaan Android. Tanpa izin keluarga hasilnya hanya catatan
     * lokal NestHome, dan waktu masuk latar tidak diketahui sehingga
     * auto close tidak berani menutup apa pun.
     */
    fun usage(context: android.content.Context): Map<String, Logic.RecentUsage> {
        val out = mutableMapOf<String, Logic.RecentUsage>()
        fun put(pkg: String, foreground: Long = 0L, background: Long = 0L) {
            if (pkg.isBlank() || pkg == context.packageName) return
            val old = out[pkg] ?: Logic.RecentUsage(pkg)
            out[pkg] = old.copy(
                lastForegroundAt = maxOf(old.lastForegroundAt, foreground),
                lastBackgroundAt = maxOf(old.lastBackgroundAt, background))
        }
        (prefs(context).getString("recent_local", "") ?: "")
            .split(",").forEach { entry ->
                val parts = entry.split("|")
                if (parts.size == 2) put(parts[0],
                    foreground = parts[1].toLongOrNull() ?: 0L)
            }
        if (hasUsageAccess(context)) runCatching {
            val usage = context.getSystemService(
                android.content.Context.USAGE_STATS_SERVICE)
                as android.app.usage.UsageStatsManager
            val end = System.currentTimeMillis()
            val events = usage.queryEvents(end - 7L * 24 * 60 * 60 * 1000, end)
            val event = android.app.usage.UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND ->
                        put(pkg, foreground = event.timeStamp)
                    android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND,
                    23 -> put(pkg, background = event.timeStamp) // ACTIVITY_STOPPED
                }
            }
        }
        val clearedAt = prefs(context).getLong("recent_cleared_at", 0L)
        return out.filterValues {
            maxOf(it.lastForegroundAt, it.lastBackgroundAt) > clearedAt
        }
    }

    private fun activePackages(context: android.content.Context): Set<String> {
        val active = mutableSetOf<String>()
        // Notifikasi berjalan: musik, navigasi, telepon, unduhan.
        active += (prefs(context).getString("notif_ongoing", "") ?: "")
            .split(",").filter { it.isNotBlank() }
        // Sesi media aktif, bila izin notifikasi sudah diberikan.
        runCatching {
            val manager = context.getSystemService(
                android.content.Context.MEDIA_SESSION_SERVICE)
                as android.media.session.MediaSessionManager
            manager.getActiveSessions(android.content.ComponentName(
                context, BigNotificationListener::class.java))
                .forEach { active += it.packageName }
        }
        return active
    }

    private fun isSystemApp(context: android.content.Context, pkg: String): Boolean =
        runCatching {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            val system = info.flags and
                android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
            val updated = info.flags and
                android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
            val input = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/') == pkg
            val home = runCatching {
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                context.packageManager.resolveActivity(intent, 0)
                    ?.activityInfo?.packageName == pkg
            }.getOrDefault(false)
            input || home || (system && !updated)
        }.getOrDefault(true)

    fun protectionReason(context: android.content.Context, pkg: String,
                         label: String = ""): String {
        val shownLabel = label.ifBlank {
            runCatching {
                context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
        return Logic.autoCloseProtectionReason(
            pkg, shownLabel, familyExcluded(context),
            activePackages(context), isSystemApp(context, pkg))
    }

    private fun blockedReason(context: android.content.Context): String {
        val audio = runCatching {
            context.getSystemService(android.content.Context.AUDIO_SERVICE)
                as android.media.AudioManager
        }.getOrNull()
        if (audio != null && audio.mode != android.media.AudioManager.MODE_NORMAL)
            return "telepon atau panggilan sedang berjalan"
        val downloading = runCatching {
            val manager = context.getSystemService(
                android.content.Context.DOWNLOAD_SERVICE)
                as android.app.DownloadManager
            val query = android.app.DownloadManager.Query().setFilterByStatus(
                android.app.DownloadManager.STATUS_RUNNING or
                    android.app.DownloadManager.STATUS_PAUSED or
                    android.app.DownloadManager.STATUS_PENDING)
            manager.query(query)?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
        if (downloading) return "unduhan sedang berjalan"
        return ""
    }

    /**
     * Rencana tutup. Manual boleh menutup aplikasi recent yang tidak
     * dilindungi tanpa menunggu jeda. Otomatis hanya yang sudah masuk
     * latar melewati jeda pilihan keluarga.
     */
    fun plan(context: android.content.Context, manual: Boolean): Plan {
        val now = System.currentTimeMillis()
        val delay = prefs(context).getInt("auto_close_delay_min", 30)
        val entries = usage(context).values
            .filter { entry ->
                runCatching {
                    context.packageManager
                        .getLaunchIntentForPackage(entry.pkg) != null
                }.getOrDefault(false)
            }
            .sortedByDescending { maxOf(it.lastForegroundAt, it.lastBackgroundAt) }
            .take(24)
        val blocked = blockedReason(context)
        if (blocked.isNotBlank()) return Plan(emptyList(), entries.size,
            entries.size, blocked)
        var protectedCount = 0
        val candidates = entries.filter { entry ->
            val reason = protectionReason(context, entry.pkg)
            if (reason.isNotBlank()) { protectedCount++; false }
            else manual || Logic.shouldAutoClose(now, entry, delay)
        }.map { it.pkg }
        return Plan(candidates, protectedCount, entries.size)
    }

    fun execute(context: android.content.Context, plan: Plan,
                clearRecent: Boolean = false): Int {
        val manager = context.getSystemService(
            android.content.Context.ACTIVITY_SERVICE)
            as android.app.ActivityManager
        var attempted = 0
        val now = System.currentTimeMillis()
        val closed = (prefs(context).getString("auto_closed_at", "") ?: "")
            .split(",").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size == 2) parts[0] to (parts[1].toLongOrNull() ?: 0L)
                else null
            }.toMap().toMutableMap()
        plan.candidates.forEach { pkg ->
            if (pkg == context.packageName) return@forEach
            runCatching { manager.killBackgroundProcesses(pkg) }
                .onSuccess { attempted++; closed[pkg] = now }
        }
        val editor = prefs(context).edit()
            .putLong("auto_close_last_at", now)
            .putInt("auto_close_last_count", attempted)
            .putString("auto_closed_at", closed.entries
                .sortedByDescending { it.value }.take(40)
                .joinToString(",") { "${it.key}|${it.value}" })
        if (clearRecent) {
            editor.remove("recent_local")
                .putLong("recent_cleared_at", now)
        }
        editor.apply()
        return attempted
    }

    fun runAutomatic(context: android.content.Context): Int {
        val p = prefs(context)
        if (!p.getBoolean("auto_close_enabled", false)) return 0
        if (p.getInt("auto_close_delay_min", 30) <= 0) return 0
        if (!hasUsageAccess(context)) return 0
        val plan = plan(context, manual = false)
        return if (plan.candidates.isEmpty()) 0 else execute(context, plan)
    }

    private fun pendingIntent(context: android.content.Context) =
        android.app.PendingIntent.getBroadcast(
            context, 7202,
            Intent(context, AutoCloseReceiver::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                android.app.PendingIntent.FLAG_IMMUTABLE)

    /** Jadwal pemeriksaan jarang, bukan alarm tepat yang boros baterai. */
    fun schedule(context: android.content.Context) {
        runCatching {
            val alarm = context.getSystemService(
                android.content.Context.ALARM_SERVICE)
                as android.app.AlarmManager
            val pending = pendingIntent(context)
            val p = prefs(context)
            val delay = p.getInt("auto_close_delay_min", 30)
            if (!p.getBoolean("auto_close_enabled", false) || delay <= 0) {
                alarm.cancel(pending); return
            }
            val interval = Logic.autoCloseCheckIntervalMinutes(delay)
                .coerceAtLeast(15) * 60_000L
            alarm.setAndAllowWhileIdle(
                android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                android.os.SystemClock.elapsedRealtime() + interval,
                pending)
        }
    }

    private val sizeCache = mutableMapOf<String, Long>()
    /** Ukuran berkas aplikasi terpasang untuk tanda aplikasi besar. */
    fun appSizeBytes(context: android.content.Context, pkg: String): Long =
        synchronized(sizeCache) {
            sizeCache[pkg] ?: runCatching {
                val info = context.packageManager.getApplicationInfo(pkg, 0)
                val paths = listOfNotNull(info.sourceDir) +
                    (info.splitSourceDirs?.toList() ?: emptyList())
                paths.sumOf { java.io.File(it).length() }
            }.getOrDefault(0L).also { sizeCache[pkg] = it }
        }
}

/** Pemeriksaan auto close berkala; pekerjaan berat di latar. */
class AutoCloseReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent?) {
        val pending = goAsync()
        kotlin.concurrent.thread(name = "nesthome-auto-close") {
            runCatching { AutoCloseEngine.runAutomatic(context) }
            runCatching { AutoCloseEngine.schedule(context) }
            pending.finish()
        }
    }
}

/** Sesudah HP menyala atau NestHome diperbarui, jadwal dipasang lagi. */
class AutoCloseBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent?) {
        AutoCloseEngine.schedule(context)
        MedicineReminderReceiver.scheduleNext(context)
        BirthdayReminderReceiver.scheduleBirthdayReminder(context)
    }
}

/**
 * Pengingat obat dan kesehatan, opsional per profil dan mati bawaan
 * (profil pensiunan pengguna tidak membutuhkannya). Jadwal ditulis
 * keluarga di Pengaturan; alarm berikutnya dipasang ulang tiap dosis
 * dan sesudah HP menyala. Isi hanya di HP ini, tidak dikirim ke mana pun.
 */
class MedicineReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent?) {
        runCatching {
            val prefs = context.getSharedPreferences("sapa",
                android.content.Context.MODE_PRIVATE)
            val profile = prefs.getString("profile", "pns") ?: "pns"
            if (prefs.getBoolean("obat_on_$profile", false)) {
                val name = intent?.getStringExtra("obat_nama") ?: ""
                val time = intent?.getStringExtra("obat_jam") ?: ""
                val note = intent?.getStringExtra("obat_catatan") ?: ""
                if (name.isNotBlank()) {
                    val manager = context.getSystemService(
                        android.content.Context.NOTIFICATION_SERVICE)
                        as android.app.NotificationManager
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        manager.createNotificationChannel(
                            android.app.NotificationChannel("kesehatan",
                                "Pengingat obat NestHome",
                                android.app.NotificationManager.IMPORTANCE_HIGH))
                    }
                    val text = "Waktunya $name" +
                        (if (time.isNotBlank()) " jam $time" else "") +
                        (if (note.isNotBlank()) ". $note" else "") +
                        ". Ketuk untuk membuka NestHome."
                    val open = android.app.PendingIntent.getActivity(context, 8,
                        Intent(context, MainActivity::class.java),
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                            android.app.PendingIntent.FLAG_IMMUTABLE)
                    val notif = if (android.os.Build.VERSION.SDK_INT >= 26)
                        Notification.Builder(context, "kesehatan")
                    else @Suppress("DEPRECATION") Notification.Builder(context)
                    manager.notify(7101, notif
                        .setSmallIcon(R.drawable.ic_heart)
                        .setContentTitle("Pengingat obat")
                        .setContentText(text)
                        .setStyle(Notification.BigTextStyle().bigText(text))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build())
                }
            }
            scheduleNext(context)
        }
    }
    companion object {
        /** Pasang alarm dosis berikutnya; batalkan bila fitur mati/kosong. */
        fun scheduleNext(context: android.content.Context) {
            runCatching {
                val prefs = context.getSharedPreferences("sapa",
                    android.content.Context.MODE_PRIVATE)
                val profile = prefs.getString("profile", "pns") ?: "pns"
                val alarm = context.getSystemService(
                    android.content.Context.ALARM_SERVICE)
                    as android.app.AlarmManager
                val base = android.app.PendingIntent.getBroadcast(
                    context, 7102,
                    Intent(context, MedicineReminderReceiver::class.java),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE)
                if (!prefs.getBoolean("obat_on_$profile", false)) {
                    alarm.cancel(base); return
                }
                val meds = Logic.parseMedicines(
                    prefs.getString("obat_list_$profile", "") ?: "")
                if (meds.isEmpty()) { alarm.cancel(base); return }
                val now = java.util.Calendar.getInstance()
                var best: Pair<Logic.Medicine, String>? = null
                var bestAt = Long.MAX_VALUE
                for (dayOffset in 0..1) {
                    meds.forEach { med -> med.times.forEach { time ->
                        val at = (now.clone() as java.util.Calendar).apply {
                            add(java.util.Calendar.DAY_OF_YEAR, dayOffset)
                            set(java.util.Calendar.HOUR_OF_DAY,
                                time.substringBefore(':').toInt())
                            set(java.util.Calendar.MINUTE,
                                time.substringAfter(':').toInt())
                            set(java.util.Calendar.SECOND, 0)
                            set(java.util.Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        if (at > now.timeInMillis + 30_000 && at < bestAt) {
                            bestAt = at; best = med to time
                        }
                    } }
                }
                val (med, time) = best ?: return
                val pending = android.app.PendingIntent.getBroadcast(
                    context, 7102,
                    Intent(context, MedicineReminderReceiver::class.java)
                        .putExtra("obat_nama", med.name)
                        .putExtra("obat_jam", time)
                        .putExtra("obat_catatan", med.note),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE)
                alarm.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP, bestAt, pending)
            }
        }
    }
}
