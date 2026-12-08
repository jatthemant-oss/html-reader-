package com.hemant.htmlreader

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : Activity() {

    private lateinit var store: HistoryStore
    private lateinit var container: LinearLayout
    private lateinit var countView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        store = HistoryStore(this)
        container = findViewById(R.id.list)
        countView = findViewById(R.id.count)

        findViewById<View>(R.id.backBtn).setOnClickListener { finish() }
        render()
    }

    private fun render() {
        container.removeAllViews()
        val items = store.all()
        countView.text = if (items.isEmpty()) "" else items.size.toString()

        if (items.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Abhi koi page nahi.\nCode paste karke Preview dabao."
                setTextColor(0xFF5A5F68.toInt())
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(56), dp(24), dp(24))
            }
            container.addView(empty)
            return
        }

        for (entry in items) container.addView(buildRow(entry))
    }

    private fun buildRow(entry: HistoryStore.Entry): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
            isClickable = true
        }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val name = TextView(this).apply {
            text = entry.title
            setTextColor(0xFFE6E8EB.toInt())
            textSize = 14f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        val sub = TextView(this).apply {
            text = whenText(entry.at) + " · " + sizeText(entry.size)
            setTextColor(0xFF5A5F68.toInt())
            textSize = 11f
            setPadding(0, dp(3), 0, 0)
        }

        texts.addView(name)
        texts.addView(sub)

        val chevron = TextView(this).apply {
            text = "›"
            setTextColor(0xFF3F444B.toInt())
            textSize = 18f
        }

        head.addView(texts)
        head.addView(chevron)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setBackgroundColor(0xFF0A0B0D.toInt())
        }

        val play = action("Play", 0xFFE9EAEC.toInt())
        val export = action("Export", 0xFFB9BEC6.toInt())
        val delete = action("Delete", 0xFFB9BEC6.toInt())

        actions.addView(play)
        actions.addView(export)
        actions.addView(delete)

        head.setOnClickListener {
            val open = actions.visibility != View.VISIBLE
            actions.visibility = if (open) View.VISIBLE else View.GONE
            chevron.animate().rotation(if (open) 90f else 0f).setDuration(170).start()
        }

        play.setOnClickListener { playEntry(entry) }
        export.setOnClickListener { shareEntry(entry) }
        delete.setOnClickListener {
            store.delete(entry.id)
            row.animate().alpha(0f).setDuration(140).withEndAction { render() }.start()
        }

        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            )
            setBackgroundColor(0xFF1B1D21.toInt())
        }

        row.addView(head)
        row.addView(actions)
        row.addView(divider)
        return row
    }

    private fun action(label: String, color: Int): TextView = TextView(this).apply {
        text = label
        setTextColor(color)
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(0, dp(12), 0, dp(12))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun playEntry(entry: HistoryStore.Entry) {
        val intent = Intent(this, MainActivity::class.java)
        intent.putExtra(MainActivity.EXTRA_CODE, entry.code)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(intent)
        finish()
    }

    private fun shareEntry(entry: HistoryStore.Entry) {
        val send = Intent(Intent.ACTION_SEND)
        send.type = "text/html"
        send.putExtra(Intent.EXTRA_TEXT, entry.code)
        startActivity(Intent.createChooser(send, "Export"))
    }

    private fun whenText(at: Long): String {
        if (at <= 0L) return "—"
        return SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(at))
    }

    private fun sizeText(size: Int): String {
        if (size <= 0) return "—"
        return if (size < 1024) "$size B"
        else String.format(Locale.US, "%.1f KB", size / 1024.0)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
