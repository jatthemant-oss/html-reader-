# HTML Reader

Paste it, tap Preview. That's it.

A small Android app that runs an HTML snippet instantly — no save dialog, no file names, no console.

## What it does

- **Paste → Preview** — paste HTML in the editor, tap the `Preview` tab, the page renders immediately
- **Automatic history** — every page you run is saved to history with its size and time
- **History** — tap any row to reveal `Play`, `Export`, `Delete`
- **Export** — asks only for a name, adds `.html` itself, and saves straight into your phone's `Download/` folder
- **Clear** — one tap empties the editor
- **Share to open** — share HTML text from any app and it opens here
- **Offline** — everything stays on the device, no account, no network calls

## Design

Monochrome, hairlines, one accent (off-white). No gradients, no glow, no console.

## Export behaviour

- Asks for a file name only. The `.html` extension is added automatically.
- Saved to the phone's public `Download/` folder, the same place browser downloads appear.
- Existing names are never overwritten: `page.html`, `page-2.html`, `page-3.html`.
- Android 10+ needs no permission. Android 7–9 asks once for storage permission.

## Build

```bash
gradle assembleDebug
```

The APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions also builds it on every push: **Actions → Build APK**, then download the `html-reader-debug` artifact.

## Structure

```
app/src/main/java/com/hemant/htmlreader/
  MainActivity.kt     editor, preview, clear, menu
  HistoryActivity.kt  history list and its actions
  HistoryStore.kt     small JSON store (filesDir/history.json)
  FileSaver.kt        name dialog + save into Download/
  Highlighter.kt      light syntax colouring for the editor
```

## Requirements

- Android 7.0+ (API 24)
- Build: JDK 17, Gradle 8.7, AGP 8.5.2
- No third-party dependencies
