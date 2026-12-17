> **IMPORTANT NOTE:** `scanplayAndroidApp/app/src/main/assets/frame.html` (Android App) and `makerPage/frame.html` (Web Maker) are **NOT fully identical** — there are small, intentional differences between them (explained in [How `frame.html` Differs Between Android & Maker](#how-framehtml-differs-between-android--maker) below). Do **not** blindly overwrite one with the other!

# SCANPLAY

**Scan a QR code. A whole playable game is inside.**

SCANPLAY is a self-contained micro-game ecosystem where an entire JavaScript game is minified, Brotli-compressed, packed into **raw QR bytes** (not a URL, not Base64), and played completely offline inside a sandboxed native Android app.

> **SCANPLAY Maker's studio:** Check out the **[SCANPLAY Maker](https://a-s-l-a-h.github.io/scanplay/)** to build QR games in your browser, or visit the **[22-Game QR Showcase](https://a-s-l-a-h.github.io/scanplay/showcasedemo.html)** to start scanning right away!

---


<div align="center">
  <video src="https://github.com/user-attachments/assets/d6d1bf93-44b2-482f-bdc3-e72b9cbb3301" width="600" autoplay loop muted playsinline controls></video>
</div>


## Table of Contents

- [How `frame.html` Differs Between Android & Maker](#how-framehtml-differs-between-android--maker)
- [How SCANPLAY Works](#how-scanplay-works)
- [Project Structure](#project-structure)
- [Binary Payload Format (`SP` v1)](#binary-payload-format-sp-v1)
- [Security & Offline Sandbox](#security--offline-sandbox)
- [Getting Started](#getting-started)
- [Building Games](#building-games)
- [License & Third-Party Notices](#license--third-party-notices)

---

## How `frame.html` Differs Between Android & Maker

Although both files share the same virtual gamepad, layout engine, and `pad`/`S`/`Q` runtime, **you must keep these differences intact** when editing either file:

| Area | `makerPage/frame.html` (Web Preview) | `scanplayAndroidApp/app/src/main/assets/frame.html` (Android App) |
| :--- | :--- | :--- |
| **Control settings storage** | Saves per-game control tweaks in browser `localStorage` under a source-hash key (`sp2:<fnv1a>:<len>`). | Loads saved controls from `CFG.controls` (injected by `GamePage.kt`) and persists changes back to Android `SharedPreferences` via `window.ScanPlayHost.save(...)`. |
| **Engine script loading** | Uses `<template id="lib-c">` / `<template id="lib-l">` whose `lib/*.js` paths are rewritten to **unpkg CDN** URLs by `makerPage/index.html`. | Uses the same template paths (`lib/sounds-some-sounds.js`, `lib/bundle.js`, `lib/littlejs.js`), intercepted offline by `WebViewAssetLoader` from `assets/lib/` at `https://appassets.androidplatform.net/assets/lib/`. |
| **`localStorage` fallback** | Includes `hash()` and `KEY` for `localStorage` persistence alongside the in-memory fallback. | `domStorageEnabled` is `false` in `WebViewPool.kt`; `hash()` and `KEY` are omitted because `ControlStore` handles per-card persistence natively. |
| **Theme injection** | Reads `CFG.dark` and `{{THEME}}` from `makerPage/index.html`'s preview selector. | `GamePage.kt` also appends `;if(typeof options==='object'&&options)options.theme='...'` to force the app's light/dark theme (`frame.html` strips that line before checking `E="l"`). |

| **Ready signal** | Not used. | Calls `window.ScanPlayHost.ready()` once the game (or its error message) is on screen. |
| **Background colour** | Uses the CSS `--bg` values. | The app passes its theme background as `CFG.bg`, which overrides `--bg`. |

---

## How SCANPLAY Works

1. **Write** a tiny arcade game in JavaScript using [Maker](makerPage/index.html) (powered by `crisp-game-lib` or `LittleJS`, with zero boilerplate).
2. **Pack** it in the browser: **Terser** minifies the code → **Brotli** (quality 11) compresses it → a 4-byte `"SP"` header is prepended.
3. **Encode** the raw bytes directly into a QR code in **Byte mode** (plus optional dot-art or watermark background verified with `jsQR`).
4. **Scan & Play** in the **SCANPLAY Android App**:
   - **CameraX + `zxing-cpp`** reads raw QR bytes from the camera or gallery photos.
   - **`Payload.kt`** validates the `"SP"` header and decompresses Brotli offline (`org.brotli:dec`).
   - **`GameRepository.kt`** saves each scanned card locally as `games/<hash>-<timestamp>.qr` with favorites support.
   -    - **`GameActivity.kt`** opens a pre-warmed `WebView` (`WebViewPool.kt`), injects the game into `assets/frame.html` with a per-load CSP nonce, and plays completely offline.
   - **`PlayReveal.kt`** shows the QR scan animation while the game loads underneath. When the page reports it is ready (`ScanPlayHost.ready()`), the game slides in from the right. `WebView` (`WebViewPool.kt`), injects the game into `assets/frame.html` with a per-load CSP nonce, and plays completely offline.
   - **`ShareSheet.kt`** lets you re-export any saved card as a custom styled QR PNG (with Dots/Watermark photo backgrounds and self-scan verification).

---

## Project Structure

```text
scanplay/
├── LICENSE                         # MIT License
├── THIRD_PARTY_LICENSES.md         # Licenses & links for all third-party dependencies
├── README.md                       # You are here
│
├── makerPage/                      # Web Studio & QR Showcase
│   ├── README.md                   # Complete game-making guide, rules & API reference
│   ├── index.html                  # Browser IDE, live sandbox preview, Terser+Brotli packer & QR studio
│   ├── showcasedemo.html           # Swipeable 22-game QR showcase with programmatic pixel-art QRs
│   └── frame.html                  # Web preview wrapper (CDN-rewritten engines, localStorage controls)
│
└── scanplayAndroidApp/             # Native Android App (Kotlin + Jetpack Compose)
    └── app/src/main/
        ├── AndroidManifest.xml     # CAMERA permission only; INTERNET explicitly removed
        ├── assets/
        │   ├── frame.html          # Offline WebView wrapper (ScanPlayHost bridge)
        │   └── lib/                # Bundled offline engines (bundle.js, littlejs.js, sounds-some-sounds.js)
        └── java/app/scanplay/
            ├── App.kt              # Initializes GameRepository, Settings, and preloads frame.html
            ├── MainActivity.kt     # Compose root, gallery picker, ScanScreen, PlayReveal & ShareSheet
            ├── core/Payload.kt     # "SP" v1 header check + Brotli decompression + title extraction
            ├── data/               # GameRepository, ControlStore (SharedPreferences), Settings
            ├── game/               # GameActivity, GamePage (CSP + nonce builder), WebViewPool
            ├── qr/                 # QrMatrix (ZXing), QrArt (Dots/Watermark renderer), ShareHelper
            ├── scan/               # CameraGate, QrDecoder (zxing-cpp), ScanScreen
            └── ui/                 # HomeScreen, PlayReveal, RevealBackground, ShareSheet, AboutDialog, Motion, ThemeMotion, Theme
```

---

## Binary Payload Format (`SP` v1)

Every SCANPLAY QR code stores raw binary bytes in **QR Byte Mode**:

| Offset | Size | Value | Meaning |
| :--- | :--- | :--- | :--- |
| `0..1` | 2 bytes | `0x53 0x50` (`"SP"`) | Magic header identifying a SCANPLAY code |
| `2` | 1 byte | `1` | Format version `1` |
| `3` | 1 byte | `0` | Reserved |
| `4..N` | variable | Brotli stream | Brotli-compressed UTF-8 JavaScript source |

---

## Security & Offline Sandbox

The Android app is designed to run untrusted scanned JavaScript safely:

- **Zero network access:** `<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />` removes the internet permission entirely.
- **Strict CSP:** `default-src 'none'`, `connect-src 'none'`, `frame-src 'none'`, `object-src 'none'`, and a fresh cryptographic `nonce` on every load.
- **URL & DOM lockdown:** `shouldInterceptRequest` blocks every request except `/assets/play.html` and `/assets/lib/*.js`. `document.write` is frozen, `alert`/`confirm`/`prompt` are cancelled, and `dialog`/`iframe`/`object`/`embed` are hidden by CSS.
- **Freeze watchdog:** `GameActivity` pings the WebView renderer every second and terminates hung scripts after 5 seconds.

---

## Getting Started

### 1. Visit or Run the Maker Web App
You can use the hosted version directly on GitHub Pages:
- **Maker Studio:** [SCANPLAY Maker](https://a-s-l-a-h.github.io/scanplay/)
- **22-Game QR Showcase:** [SCANPLAY Showcase](https://a-s-l-a-h.github.io/scanplay/showcasedemo.html)

Or run it locally — `makerPage/index.html` fetches `frame.html` via `fetch()`, so open it through any local static web server (not `file://`):

```bash
cd makerPage
python3 -m http.server 8080
```
Then visit:
- **Maker Studio:** `http://localhost:8080/index.html`
- **22-Game QR Showcase:** `http://localhost:8080/showcasedemo.html`

### 2. Build the Android App
1. Open `scanplayAndroidApp/` in Android Studio (or build via Gradle).
2. Ensure `scanplayAndroidApp/app/src/main/assets/lib/` contains `bundle.js`, `sounds-some-sounds.js`, and `littlejs.js`.
3. Build & install on an Android device, then point the scanner at `showcasedemo.html` or your own QR codes from Maker.

---

## Building Games

See **[`makerPage/README.md`](makerPage/README.md)** for the full game development manual, available engines (`crisp-game-lib`, `LittleJS`, `sounds-some-sounds`), control configuration globals (`C`, `T`, `CJ`–`CV`), the `pad` API, sound/shake helpers (`S`, `Q`), and QR byte budgets.

---

## License & Third-Party Notices

- SCANPLAY is released under the **[MIT License](LICENSE)**.
- Third-party libraries and their licenses are listed in **[`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md)**.
