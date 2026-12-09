package com.hemant.htmlreader

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Saves HTML straight into the phone's Download folder, with no folder picker.
 *
 * Android 10+: MediaStore, no permission at all.
 * Android 7-9: public Download dir, needs WRITE_EXTERNAL_STORAGE once.
 */
object FileSaver {

    fun needsLegacyPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
    }

    /** Asks only for a name, appends .html itself, then saves to Download/. */
    fun askAndSave(activity: Activity, code: String, onSaved: (String) -> Unit) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val suggested = suggestedName(code)
        val input = EditText(activity).apply {
            hint = suggested
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setTextColor(0xFFF1F2F4.toInt())
            setHintTextColor(0xFF5A5F68.toInt())
            textSize = 15f
        }

        val suffix = TextView(activity).apply {
            text = ".html"
            setTextColor(0xFF8A8F98.toInt())
            textSize = 15f
            setPadding(dp(6), 0, 0, 0)
        }

        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(6), dp(24), dp(6))
        }
        row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(suffix)

        AlertDialog.Builder(activity)
            .setTitle("Save as")
            .setView(row)
            .setPositiveButton("Save") { _, _ ->
                val typed = input.text.toString().trim()
                val chosen = if (typed.isEmpty()) suggested else typed
                val name = save(activity, code, chosen)
                if (name != null) onSaved(name)
                else Toast.makeText(activity, "Could not save. Check storage permission.", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun save(context: Context, code: String, rawName: String): String? {
        val base = cleanName(rawName)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveModern(context, code, base)
            else saveLegacy(code, base)
        } catch (e: Exception) {
            null
        }
    }

    /** A sensible default name from the first line of the snippet. */
    fun suggestedName(code: String): String {
        val line = code.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: ""
        val stripped = line.replace(Regex("<[^>]*>"), " ").trim()
        val base = if (stripped.isNotEmpty()) stripped else line
        val slug = base.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .trim('-')
        return slug.ifEmpty { "page" }
    }

    private fun cleanName(raw: String): String {
        var name = raw.trim()
        if (name.lowercase().endsWith(".html")) name = name.dropLast(5)
        else if (name.lowercase().endsWith(".htm")) name = name.dropLast(4)
        name = name.replace(Regex("[/\\\\:*?\"<>|]"), "-").trim()
        return name.ifEmpty { "page" }
    }

    private fun saveModern(context: Context, code: String, base: String): String? {
        val resolver = context.contentResolver
        val fileName = uniqueName(context, base)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/html")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out -> out.write(code.toByteArray(Charsets.UTF_8)) }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return fileName
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(code: String, base: String): String? {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists() && !dir.mkdirs()) return null
        var candidate = "$base.html"
        var n = 2
        while (File(dir, candidate).exists()) {
            candidate = "$base-$n.html"
            n++
        }
        File(dir, candidate).writeText(code)
        return candidate
    }

    private fun uniqueName(context: Context, base: String): String {
        val taken = HashSet<String>()
        try {
            val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, null, null, null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (index >= 0) cursor.getString(index)?.let { taken.add(it.lowercase()) }
                }
            }
        } catch (e: Exception) {
            // If the query fails we simply try the plain name.
        }
        var candidate = "$base.html"
        var n = 2
        while (taken.contains(candidate.lowercase())) {
            candidate = "$base-$n.html"
            n++
        }
        return candidate
    }
}
