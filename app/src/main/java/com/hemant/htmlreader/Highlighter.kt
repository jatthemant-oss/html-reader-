package com.hemant.htmlreader

import android.text.Editable
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.widget.EditText

/**
 * Very light syntax colouring for the editor.
 * Only spans are added, never text, so the cursor and IME stay untouched.
 */
object Highlighter {

    private val RULES: List<Pair<Regex, Int>> = listOf(
        Regex("<\\/?[a-zA-Z][\\w-]*|\\/?>") to 0xFF8FB8D8.toInt(),
        Regex("\"[^\"]*\"|'[^']*'") to 0xFFA8C9A8.toInt(),
        Regex("//[^\\n]*") to 0xFF41454C.toInt(),
        Regex("\\b(let|const|var|function|return|if|else|for|while|new|true|false)\\b") to 0xFFC9A8C9.toInt(),
        Regex("\\b\\d+\\b") to 0xFFC9B99A.toInt()
    )

    fun apply(edit: EditText) {
        val text: Editable = edit.text ?: return
        if (text.length == 0 || text.length > 20000) return

        for (span in text.getSpans(0, text.length, ForegroundColorSpan::class.java)) {
            text.removeSpan(span)
        }

        val plain = text.toString()
        for ((regex, color) in RULES) {
            for (match in regex.findAll(plain)) {
                val start = match.range.first
                val end = match.range.last + 1
                if (start >= 0 && end <= text.length) {
                    text.setSpan(
                        ForegroundColorSpan(color),
                        start,
                        end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }
    }
}
