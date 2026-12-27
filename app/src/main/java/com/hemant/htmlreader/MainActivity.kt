package com.hemant.htmlreader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var editor: EditText
    private lateinit var gutter: TextView
    private lateinit var web: WebView
    private lateinit var editorWrap: LinearLayout
    private lateinit var tabCode: TextView
    private lateinit var tabPreview: TextView
    private lateinit var tabCodeLine: View
    private lateinit var tabPreviewLine: View
    private lateinit var hint: TextView
    private lateinit var store: HistoryStore

    private var showingPreview = false
    private var fixing = false
    private var pendingFallback: String? = null
    private var goodDoc: String? = null
    private var goodDocFor: String? = null
    private var reflowedEditor: String? = null
    private var reflowSource: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val highlightTask = Runnable { Highlighter.apply(editor) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = HistoryStore(this)

        editor = findViewById(R.id.editor)
        gutter = findViewById(R.id.gutter)
        web = findViewById(R.id.web)
        editorWrap = findViewById(R.id.editorWrap)
        tabCode = findViewById(R.id.tabCode)
        tabPreview = findViewById(R.id.tabPreview)
        tabCodeLine = findViewById(R.id.tabCodeLine)
        tabPreviewLine = findViewById(R.id.tabPreviewLine)
        hint = findViewById(R.id.hint)

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.settings.allowFileAccess = false
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val fb = pendingFallback ?: return
                pendingFallback = null
                view?.evaluateJavascript(
                    "(function(){return document.querySelector('[data-hre-error]')?'ERR':'OK'})()"
                ) { res ->
                    if (res != null && res.contains("ERR")) {
                        goodDoc = fb
                        web.loadDataWithBaseURL(BASE_URL, fb, "text/html", "utf-8", null)
                        toast("Reflow hataya, original code chalaya")
                    }
                }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                Log.d("HTMLReader", msg.message() + " (" + msg.sourceId() + ":" + msg.lineNumber() + ")")
                return true
            }
        }
        web.setBackgroundColor(0xFFFFFFFF.toInt())

        // Smooth, momentum-driven scrolling in the code block.
        editor.isVerticalScrollBarEnabled = true
        editor.isHorizontalScrollBarEnabled = false
        editor.overScrollMode = View.OVER_SCROLL_ALWAYS
        editor.isVerticalFadingEdgeEnabled = true

        editor.setText(prefs().getString(KEY_LAST, ""))
        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = updateGutter()
            override fun afterTextChanged(s: Editable?) {
                autoFix(s)
                handler.removeCallbacks(highlightTask)
                handler.postDelayed(highlightTask, 180)
            }
        })

        editor.setOnScrollChangeListener { _, _, scrollY, _, _ -> gutter.scrollTo(0, scrollY) }

        findViewById<View>(R.id.tabCodeWrap).setOnClickListener { showCode() }
        findViewById<View>(R.id.tabPreviewWrap).setOnClickListener { showPreview() }
        findViewById<View>(R.id.clearBtn).setOnClickListener { clearEditor() }
        findViewById<View>(R.id.menuBtn).setOnClickListener { showMenu(it) }

        if (FileSaver.needsLegacyPermission(this)) {
            requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
        }

        handleIntent(intent)
        updateGutter()
        handler.postDelayed(highlightTask, 200)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        prefs().edit().putString(KEY_LAST, editor.text?.toString().orEmpty()).apply()
    }

    override fun onBackPressed() {
        if (showingPreview) showCode() else super.onBackPressed()
    }

    // ---------------------------------------------------------------- tabs

    private fun showCode() {
        showingPreview = false
        web.visibility = View.GONE
        editorWrap.visibility = View.VISIBLE
        tabPreviewLine.visibility = View.INVISIBLE
        tabCodeLine.visibility = View.VISIBLE
        tabPreview.setTextColor(getColor(R.color.dim))
        tabCode.setTextColor(getColor(R.color.text))
        hint.text = getString(R.string.hint)
    }

    private fun showPreview() {
        val code = editor.text?.toString().orEmpty()
        if (code.isBlank()) {
            toast("Paste some code first")
            return
        }
        val docA = buildDoc(code, true)
        val fallbackSource = if (reflowedEditor == code) reflowSource else code
        val docB = buildDoc(fallbackSource ?: code, false)
        pendingFallback = if (docA != docB) docB else null
        goodDoc = docA
        goodDocFor = code
        web.loadDataWithBaseURL(BASE_URL, docA, "text/html", "utf-8", null)
        editorWrap.visibility = View.GONE
        web.visibility = View.VISIBLE
        showingPreview = true
        tabCodeLine.visibility = View.INVISIBLE
        tabPreviewLine.visibility = View.VISIBLE
        tabCode.setTextColor(getColor(R.color.dim))
        tabPreview.setTextColor(getColor(R.color.text))
        hint.text = getString(R.string.saved_to_history)
        store.add(code)
        prefs().edit().putString(KEY_LAST, code).apply()
    }

    private fun clearEditor() {
        editor.setText("")
        showCode()
        toast("Cleared")
    }

    // ---------------------------------------------------------------- menu

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_HISTORY, 0, "History")
        popup.menu.add(0, MENU_EXPORT, 1, "Export .html")
        popup.menu.add(0, MENU_CHROME, 2, "Open in Chrome")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_HISTORY -> {
                    startActivity(Intent(this, HistoryActivity::class.java))
                    true
                }
                MENU_EXPORT -> {
                    exportCurrent()
                    true
                }
                MENU_CHROME -> {
                    openInChrome()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun openInChrome() {
        val code = editor.text?.toString().orEmpty()
        if (code.isBlank()) {
            toast("Editor is empty")
            return
        }
        val port = try {
            val code2 = editor.text?.toString().orEmpty()
            val doc = if (goodDoc != null && goodDocFor == code2) goodDoc!! else buildDoc(code, true)
            LocalServer.serve(doc)
        } catch (e: Exception) {
            toast("Could not start local server")
            return
        }
        val url = "http://127.0.0.1:" + port + "/"
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        view.setPackage("com.android.chrome")
        try {
            startActivity(view)
        } catch (e: Exception) {
            val chooser = Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Open in")
            try {
                startActivity(chooser)
            } catch (e2: Exception) {
                toast("No browser found")
            }
        }
    }

    private fun exportCurrent() {
        val code = editor.text?.toString().orEmpty()
        if (code.isBlank()) {
            toast("Editor is empty")
            return
        }
        FileSaver.askAndSave(this, buildDoc(code)) { name ->
            toast("Saved: Download/" + name)
        }
    }

    // ---------------------------------------------------------------- intent

    private fun handleIntent(incoming: Intent?) {
        val intent = incoming ?: return
        if (intent.action == Intent.ACTION_SEND) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                editor.setText(shared)
                showPreview()
            }
            return
        }
        val code = intent.getStringExtra(EXTRA_CODE)
        if (!code.isNullOrBlank()) {
            editor.setText(code)
            showPreview()
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun hasCopyProblems(s: String): Boolean {
        for (c in s) {
            if (c == '\u00A0' || c == '\u200B' || c == '\u200E' || c == '\u200F' ||
                c == '\uFEFF' || c == '\u2060' || c in '\u202A'..'\u202E' ||
                c in '\u2066'..'\u2069' || c == '\u2018' || c == '\u2019' ||
                c == '\u201C' || c == '\u201D' || c == '\u2028' || c == '\u2029') return true
        }
        return s.trimStart().startsWith("```")
    }

    private fun autoFix(s: Editable?) {
        if (fixing || s == null) return
        val raw = s.toString()
        if (!hasCopyProblems(raw)) return
        val cleaned = cleanChars(raw)
        val fixed = if (shouldReflow(cleaned)) reflow(cleaned) else cleaned
        if (fixed == raw) return
        fixing = true
        val cursor = editor.selectionStart.coerceAtLeast(0)
        editor.setText(fixed)
        editor.setSelection(cursor.coerceIn(0, fixed.length))
        fixing = false
        if (fixed != cleaned) {
            reflowedEditor = fixed
            reflowSource = cleaned
        } else {
            reflowedEditor = null
            reflowSource = null
        }
        toast("Code auto-fixed")
    }

    private fun buildDoc(code: String, allowReflow: Boolean = true): String {
        var clean = cleanChars(code)
        if (allowReflow && shouldReflow(clean)) clean = reflow(clean)
        val lower = clean.lowercase()
        if (lower.contains("<html") || lower.contains("<!doctype")) return injectErrorBanner(clean)
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
            ERROR_SCRIPT +
            "</head><body>" + clean + "</body></html>"
    }

    private fun shouldReflow(s: String): Boolean =
        s.count { it == '\n' } <= 2 && s.length > 300 && s.contains('<')

    /**
     * Copy from a chat page can carry invisible characters, non-breaking spaces,
     * curly quotes and markdown fences. They look identical but break the script.
     */
    private fun sanitize(raw: String): String {
        val out = cleanChars(raw)
        return if (shouldReflow(out)) reflow(out) else out
    }

    private fun cleanChars(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            when {
                c == '\u00A0' -> sb.append(' ')
                c == '\u200B' || c == '\u200E' || c == '\u200F' ||
                    c == '\uFEFF' || c == '\u2060' -> { /* drop */ }
                c in '\u202A'..'\u202E' || c in '\u2066'..'\u2069' -> { /* drop */ }
                c == '\u2018' || c == '\u2019' -> sb.append('\'')
                c == '\u201C' || c == '\u201D' -> sb.append('"')
                c == '\u2028' || c == '\u2029' -> sb.append('\n')
                else -> sb.append(c)
            }
        }
        var out = sb.toString()
        out = out.trim()
        if (out.startsWith("```")) {
            out = out.substringAfter('\n')
            if (out.endsWith("```")) out = out.substring(0, out.length - 3)
            out = out.trim()
        }
        return out
    }

    private val CODE_STRONG = Regex(
        "(?<=[\\s;})\\]])" +
            "(?:(?:const|let|var|function|return|if|for|while|switch|try|class|throw|new|do|document|window|addEventListener|setTimeout|setInterval|requestAnimationFrame|async|await)\\b" +
            "|[A-Za-z_$][\\w$]*\\.[A-Za-z_$][\\w$]*" +
            "|[A-Za-z_$][\\w$]*\\s*=[^=]" +
            "|\\[)"
    )

    private val CODE_WEAK = Regex("(?<=[\\s;})\\]])[A-Za-z_$][\\w$]*\\(")

    private fun findCodeStart(js: String, from: Int): Int {
        val strong = CODE_STRONG.find(js, from)
        if (strong != null) return strong.range.first
        val weak = CODE_WEAK.find(js, from)
        return weak?.range?.first ?: js.length
    }

    /**
     * Chat copy can lose its line breaks. One-line code breaks on `//` comments
     * ("Unexpected end of input"), so put the breaks back.
     */
    private fun reflow(html: String): String {
        var out = html.replace("><", ">\n<")
        out = Regex("(?is)(<script[^>]*>)(.*?)(</script>)").replace(out) { m ->
            m.groupValues[1] + reflowJs(m.groupValues[2]) + m.groupValues[3]
        }
        out = Regex("(?is)(<style[^>]*>)(.*?)(</style>)").replace(out) { m ->
            m.groupValues[1] + reflowCss(m.groupValues[2]) + m.groupValues[3]
        }
        return out
    }

    private fun reflowCss(css: String): String {
        val sb = StringBuilder(css.length + 64)
        for (c in css) {
            sb.append(c)
            if (c == '}' || c == ';') sb.append('\n')
        }
        return sb.toString()
    }

    private fun reflowJs(js: String): String {
        val sb = StringBuilder(js.length + 128)
        var i = 0
        var quote = '\u0000'
        val n = js.length
        while (i < n) {
            val c = js[i]
            if (quote != '\u0000') {
                sb.append(c)
                if (c == '\\' && i + 1 < n) {
                    sb.append(js[i + 1])
                    i += 2
                    continue
                }
                if (c == quote) quote = '\u0000'
                i++
                continue
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c
                sb.append(c)
                i++
                continue
            }
            if (c == '/' && i + 1 < n && js[i + 1] == '/') {
                val j = findCodeStart(js, i + 2)
                sb.append(js, i, j)
                sb.append('\n')
                i = j
                continue
            }
            if (c == '/' && i + 1 < n && js[i + 1] == '*') {
                val e = js.indexOf("*/", i + 2)
                val j = if (e < 0) n else e + 2
                sb.append(js, i, j)
                i = j
                continue
            }
            sb.append(c)
            if (c == ';' || c == '{' || c == '}') sb.append('\n')
            i++
        }
        return sb.toString()
    }

    private fun injectErrorBanner(doc: String): String {
        val head = Regex("(?i)<head[^>]*>").find(doc)
        if (head != null) {
            val at = head.range.last + 1
            return doc.substring(0, at) + ERROR_SCRIPT + doc.substring(at)
        }
        val body = Regex("(?i)<body[^>]*>").find(doc)
        if (body != null) {
            val at = body.range.last + 1
            return doc.substring(0, at) + ERROR_SCRIPT + doc.substring(at)
        }
        return ERROR_SCRIPT + doc
    }

    private fun updateGutter() {
        val text = editor.text?.toString().orEmpty()
        var lines = 1
        for (ch in text) if (ch == '\n') lines++
        val sb = StringBuilder()
        for (i in 1..lines) {
            if (i > 1) sb.append('\n')
            sb.append(i)
        }
        gutter.text = sb.toString()
    }

    private fun prefs() = getSharedPreferences("htmlreader", Context.MODE_PRIVATE)

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_CODE = "extra_code"
        private const val BASE_URL = "https://htmlreader.local/"
        private const val ERROR_SCRIPT = "<script>window.addEventListener('error',function(e){" +
            "var d=document.createElement('div');" +
            "d.style.cssText='position:fixed;left:0;right:0;top:0;z-index:2147483647;background:#c00;" +
            "color:#fff;font:13px monospace;padding:8px;white-space:pre-wrap';" +
            "d.textContent='JS error: '+e.message+' (line '+e.lineno+')';" +
            "d.setAttribute('data-hre-error','1');" +
            "d.onclick=function(){d.remove()};" +
            "(document.body||document.documentElement).appendChild(d);" +
            "},true);</script>"
        private const val KEY_LAST = "last_code"
        private const val MENU_HISTORY = 1
        private const val MENU_EXPORT = 2
        private const val MENU_CHROME = 3
        private const val REQ_STORAGE = 100
    }
}
