package id.sapabapak.app.backup

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import java.io.File
import org.json.JSONObject
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.ui.*

/** Cadangan pengaturan keluarga: ekspor, impor, dan cadangan otomatis. */
internal fun MainActivity.writeAutoBackup() {
    runCatching { File(filesDir, "nesthome-auto-backup.json")
        .writeText(backupJson(), Charsets.UTF_8) }
}


// ---------- Cadangan pengaturan keluarga (berkas) ----------
internal fun MainActivity.exportBackup() {
    runCatching {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "nesthome-cadangan.json")
        }, 31)
    }.onFailure { toast("Penyimpanan berkas tidak bisa dibuka.") }
}

internal fun MainActivity.importBackup() {
    runCatching {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }, 32)
    }.onFailure { toast("Pemilih berkas tidak bisa dibuka.") }
}

internal fun MainActivity.backupJson(): String {
    val root = JSONObject().put("app", "nesthome").put("version", 1)
    val values = JSONObject()
    prefs.all.forEach { (key, value) ->
        if (key == "pin" || key == "notif_list" || key == "notif_counts") return@forEach
        values.put(key, when (value) {
            is Boolean, is Int, is Long, is Float, is String -> value
            else -> value.toString()
        })
    }
    root.put("prefs", values)
    return root.toString(2)
}

internal fun MainActivity.restoreBackup(text: String): Boolean = runCatching {
    val root = JSONObject(text)
    if (root.optString("app") !in listOf("nesthome", "sapa-bapak")) return false
    val values = root.optJSONObject("prefs") ?: return false
    val editor = prefs.edit()
    val keys = values.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        if (key == "pin" || key == "notif_list" || key == "notif_counts") continue
        when (val v = values.get(key)) {
            is Boolean -> editor.putBoolean(key, v)
            is Int -> editor.putInt(key, v)
            is Long -> editor.putLong(key, v)
            is Double -> editor.putFloat(key, v.toFloat())
            is String -> editor.putString(key, v)
        }
    }
    editor.apply()
    dark = prefs.getString("theme", "terang") == "gelap"
    true
}.getOrDefault(false)

