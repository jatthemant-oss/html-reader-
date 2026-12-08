package com.hemant.htmlreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Tiny JSON file store. HTML snippets are small, so no database is needed.
 */
class HistoryStore(context: Context) {

    data class Entry(
        val id: Long,
        val title: String,
        val code: String,
        val at: Long,
        val size: Int
    )

    private val file = File(context.filesDir, "history.json")

    fun all(): MutableList<Entry> {
        val out = ArrayList<Entry>()
        if (!file.exists()) return out
        try {
            val array = JSONArray(file.readText())
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                out.add(
                    Entry(
                        o.optLong("id"),
                        o.optString("title", "Untitled"),
                        o.optString("code", ""),
                        o.optLong("at"),
                        o.optInt("size")
                    )
                )
            }
        } catch (e: Exception) {
            // A corrupt file should never crash the app; start clean.
        }
        return out
    }

    fun add(code: String) {
        if (code.isBlank()) return
        val list = all()
        list.removeAll { it.code == code }
        val now = System.currentTimeMillis()
        list.add(0, Entry(now, titleOf(code), code, now, code.toByteArray().size))
        while (list.size > 40) list.removeAt(list.size - 1)
        write(list)
    }

    fun delete(id: Long) {
        write(all().filter { it.id != id })
    }

    private fun write(list: List<Entry>) {
        val array = JSONArray()
        for (e in list) {
            val o = JSONObject()
            o.put("id", e.id)
            o.put("title", e.title)
            o.put("code", e.code)
            o.put("at", e.at)
            o.put("size", e.size)
            array.put(o)
        }
        try {
            file.writeText(array.toString())
        } catch (e: Exception) {
            // Ignore: history is a convenience, never a hard failure.
        }
    }

    private fun titleOf(code: String): String {
        val line = code.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return "Untitled"
        val clean = line.replace(Regex("<[^>]*>"), "").trim()
        val base = if (clean.isEmpty()) line else clean
        return if (base.length > 46) base.take(46) + "…" else base
    }
}
