# Third-Party Licenses

SCANPLAY is licensed under the [MIT License](LICENSE), and incorporates or loads the following open-source third-party libraries across the Web Maker, Game Runtime, and Android App.


> **Verification & Upstream Notice:**  
> License summaries and version numbers listed below reflect the packages referenced at the time of writing. Because upstream maintainers may update versions, copyright notices, or licensing terms over time, **please visit each project's official repository or website linked below to review the full license text and confirm whether anything has changed** (especially if you bump dependency versions in `makerPage/` or `scanplayAndroidApp/gradle/libs.versions.toml`).

---

## Game Engines & Audio Libraries

### crisp-game-lib (`1.5.0`)
- **Author:** Kenta Cho (ABA Games)
- **Website / Repository:** https://github.com/abagames/crisp-game-lib
- **License:** MIT License (`LICENSE.txt`)
- **Usage in SCANPLAY:** Default arcade mini-game engine bundled in `scanplayAndroidApp/app/src/main/assets/lib/bundle.js` and loaded from CDN in `makerPage/`.

### sounds-some-sounds (`3.1.1`)
- **Author:** Kenta Cho (ABA Games)
- **Website / Repository:** https://github.com/abagames/sounds-some-sounds
- **License:** MIT License (`LICENSE.txt`)
- **Usage in SCANPLAY:** Procedural retro sound effect and MML music synthesizer used alongside `crisp-game-lib` (`assets/lib/sounds-some-sounds.js` and CDN in `makerPage/`).

### LittleJS (`1.31.0`)
- **Author:** Frank Force (KilledByAPixel)
- **Website / Repository:** https://github.com/KilledByAPixel/LittleJS (Docs: https://killedbyapixel.github.io/LittleJS/)
- **License:** MIT License
- **Usage in SCANPLAY:** Optional 2D/3D HTML5 game engine (`E="l"`), bundled in `scanplayAndroidApp/app/src/main/assets/lib/littlejs.js` and loaded from CDN in `makerPage/`.

---

## Web Maker & Showcase Tools (`makerPage/`)

### Terser (`5.31.6`)
- **Website:** https://terser.org
- **Repository:** https://github.com/terser/terser
- **License:** BSD-2-Clause License
- **Usage in SCANPLAY:** Minifies and mangles game JavaScript in the browser before compression.

### brotli-wasm (`3.0.0`)
- **Author:** Tim Perry (HTTP Toolkit)
- **Repository:** https://github.com/httptoolkit/brotli-wasm
- **License:** Apache License 2.0
- **Usage in SCANPLAY:** Compresses minified JavaScript into Brotli format (quality 11) in the browser to pack games into QR bytes.

### qrcode-generator (`1.4.4`)
- **Author:** Kazuhiko Arase
- **Website / Repository:** https://github.com/kazuhikoarase/qrcode-generator
- **License:** MIT License
- **Trademark Notice:** The word "QR Code" is a registered trademark of DENSO WAVE INCORPORATED (http://www.denso-wave.com/qrcode/faqpatent-e.html).
- **Usage in SCANPLAY:** Encodes the raw binary `"SP"` payload into QR byte-mode matrices in `makerPage/index.html` and `makerPage/showcasedemo.html`.

### jsQR (`1.4.0`)
- **Author:** Cozmo Wolfe & contributors
- **Repository:** https://github.com/cozmo/jsQR
- **License:** Apache License 2.0
- **Usage in SCANPLAY:** Verifies generated QR codes (including styled/background-dot QRs) in real time inside `makerPage/`.

---

## Android App Libraries (`scanplayAndroidApp/`)

### Brotli Java Decoder (`org.brotli:dec`)
- **Author:** Google / Brotli Authors
- **Website / Repository:** https://github.com/google/brotli
- **License:** MIT License
- **Usage in SCANPLAY:** Decompresses Brotli payloads from scanned QR codes offline inside `Payload.kt`.

### ZXing (`com.google.zxing:core`)
- **Website / Repository:** https://github.com/zxing/zxing
- **License:** Apache License 2.0
- **Usage in SCANPLAY:** Generates QR code matrices (`QrMatrix.kt`) for the animated `PlayReveal` transition and `ShareSheet` QR art exporter.

### zxing-cpp (Android bindings)
- **Repository:** https://github.com/zxing-cpp/zxing-cpp
- **License:** Apache License 2.0
- **Usage in SCANPLAY:** High-speed binary QR decoding from CameraX frames and gallery images (`QrDecoder.kt`).

### AndroidX, Jetpack Compose, CameraX, WebKit & Kotlin
- **Vendors:** Google LLC / JetBrains s.r.o.
- **Websites:** https://developer.android.com/jetpack/androidx · https://kotlinlang.org
- **License:** Apache License 2.0
- **Usage in SCANPLAY:** Android UI (Compose / Material 3), camera pipeline (CameraX), `WebViewAssetLoader` (`androidx.webkit`), and Kotlin runtime.

---

> **Note:** Check `scanplayAndroidApp/app/build.gradle.kts` and `scanplayAndroidApp/gradle/libs.versions.toml` if additional Gradle plugins or testing libraries are referenced in your local build setup.