# HTML Reader

Paste karo, Preview tap karo. Bas.

Ek chhoti Android app jo HTML snippet ko turant chala deti hai — na save dialog, na file name, na console.

## Kya karta hai

- **Paste → Preview** — editor me HTML paste karo, upar `Preview` tab dabao, page turant render ho jata hai
- **Auto history** — jo bhi page chala, apne aap history me chala jata hai (size, time ke saath)
- **History** — kisi bhi row pe tap karo → `Play`, `Export`, `Delete`
- **Clear** — ek tap me editor khali
- **Share se open** — kisi bhi app se HTML text share karo, seedha is app me khulta hai
- **Offline** — sab kuch device pe, koi account nahi

## Design

Monochrome, hairlines, ek accent (off-white). Koi gradient, koi glow, koi console.

## Build

APK khud banane ke liye:

```bash
gradle assembleDebug
```

APK yahan milega: `app/build/outputs/apk/debug/app-debug.apk`

Ya GitHub Actions: har push pe **Actions → Build APK** chal jata hai, wahan se `html-reader-debug` artifact download kar lo.

## Structure

```
app/src/main/java/com/hemant/htmlreader/
  MainActivity.kt     editor, preview, clear, menu
  HistoryActivity.kt  history list + actions
  HistoryStore.kt     chhota JSON store (filesDir/history.json)
  Highlighter.kt      editor ke liye halka syntax colouring
```

## Requirements

- Android 7.0+ (API 24)
- Build: JDK 17, Gradle 8.7, AGP 8.5.2
- Koi third-party dependency nahi
