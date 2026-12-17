


# SCANPLAY Maker & Game Development Guide

Welcome to **SCANPLAY Maker** (`index.html`) and **SCANPLAY Showcase** (`showcasedemo.html`) — the browser studio for writing, previewing, compressing, and packing mini-games into raw-byte QR codes.

> **Important:** `makerPage/frame.html` is the web preview runtime (using CDN engine scripts and `localStorage`). The Android app uses its own `scanplayAndroidApp/app/src/main/assets/frame.html` (offline `assets/lib/` + native `ScanPlayHost` storage). Keep any runtime/API changes in sync carefully without overwriting the platform-specific differences.

---

## Quick Start

1. Serve `makerPage/` with a local HTTP server (required for `fetch('frame.html')` and ES modules):
   ```bash
   python3 -m http.server 8080
   ```
2. Open **`http://localhost:8080/index.html`**.
3. Write or edit JavaScript in **1 · Your game code** (use **Copy full code (for LLM)** if you want to give an AI assistant the exact `frame.html` wrapper context).
4. Test both **Portrait** and **Landscape** orientations and **Dark / Light** themes in the **SCANPLAY Preview**.
5. Check the byte meter in **3 · Packed payload** and click **Generate QR** in **4 · QR code** (PNG or SVG export, with optional background image in **Dots** or **Soft** style).

---

## Available Engines & Libraries

SCANPLAY bundles two game engines and two audio systems inside `frame.html`. **No external imports or network fetches are allowed inside your game code.**

### 1. Default Engine: `crisp-game-lib` (`1.5.0`) + `sounds-some-sounds` (`3.1.1`)
Used automatically whenever `E` is not set to LittleJS.

- **Important SCANPLAY rule:** **Do NOT call `init({...})`!** Just define global `title`, `description`, `options`, and `update = () => { ... }`. `frame.html` automatically calls `onLoad()` and wraps `window.update` to sample `pad` on every frame.
- **Common globals available:**
  - Drawing: `box`, `rect`, `arc`, `line`, `bar`, `text`, `char`, `color`, `particle`
  - Colors: `"black"`, `"red"`, `"green"`, `"yellow"`, `"blue"`, `"purple"`, `"cyan"`, `"light_black"`, `"light_red"`, `"light_green"`, `"light_yellow"`, `"light_blue"`, `"light_purple"`, `"light_cyan"`, `"white"`, `"transparent"`
  - Math & Arrays: `vec`, `rnd`, `rndi`, `rnds`, `clamp`, `wrap`, `abs`, `sin`, `cos`, `atan2`, `floor`, `ceil`, `PI`, `times`, `remove`
  - Game state: `ticks`, `score`, `difficulty`, `addScore(pts, x, y)`, `end(msg)`
  - Audio (`sounds-some-sounds`): `play("coin" | "laser" | "explosion" | "powerUp" | "hit" | "jump" | "select" | "random")` and `sss` (`sss.playMml(...)`, `sss.generateMml()`)

**Minimal `crisp-game-lib` example:**
```js
C="jp";T="n"
title="DODGE"
description="Slide to dodge"
options={seed:3}
update=()=>{
  if(!ticks){x=50;e=[]}
  x=clamp(x+pad.x*2,4,96)
  if(pad.drag)x=clamp(pad.drag.x,4,96)
  if(ticks%30==0)e.push(vec(rnd(5,95),0))
  color("black");box(x,90,7)
  color("red")
  remove(e,p=>{
    p.y+=1+difficulty*.5
    if(box(p,5).isColliding.rect.black){play("explosion");Q(5);end()}
    return p.y>105
  })
  if(ticks%60==59)score++
}
var x,e
```

> **Tip:** Set `title="..."` at the top level! The Android app extracts your card's title using `title\s*[:=]\s*(["'\`])(.{1,40}?)\1` (defaults to `"Untitled game"` if omitted).

---

### 2. Optional Engine: `LittleJS` (`1.31.0`)
Activate LittleJS by setting `E="l"`, `E="little"`, or `E="littlejs"` in your code:

```js
E="l"; C="ja"; T="y"
title="TINY DEMO"
function gameInit() { /* ... */ }
function gameUpdate() { /* read pad.x, pad.y, pad.ap, or keyIsDown() */ }
function gameRender() { /* draw with LittleJS */ }
```

- `frame.html` mounts LittleJS into `#stage` with `setCanvasFixedSize(vec2(720, 720))`.
- You can use `pad` directly **or** standard LittleJS `keyIsDown()` / `keyDirection()` — `frame.html` automatically translates `pad.x`, `pad.y`, `pad.a`, `pad.b` into `ArrowLeft`, `ArrowRight`, `ArrowUp`, `ArrowDown`, `Space`, and `KeyX` keyboard events!

---

### 3. Built-in Helpers (Always Available in Both Engines)

| Helper | Description |
| :--- | :--- |
| **`Q(n)`** | Shakes the game screen horizontally by `n` pixels for `140 ms` (great for hits & explosions). |
| **`S(a, b, d, t, v)`** | Built-in Web Audio micro-synth. **Tone mode** (pass 5th arg `v` = volume): `S(freqStart, freqEnd, durationSec, oscType='sine', volume)`. **Noise mode** (omit `v`): `S(durationSec, filterHz, volume)`. Respects the player's Sound mute toggle! |

---

## Controls & Layout API

`frame.html` gives every game a responsive virtual controller in both Portrait and Landscape, plus an in-game gear menu (`⚙`) where players can customize size, side, position, touch, and sound per game.

### Control Set (`C`) and Screen Touch (`T`)
- **`C`** — String containing any combination of:
  - `j` — Analog Joystick
  - `d` — 4-way D-Pad
  - `a` — Button `A`
  - `b` — Button `B`
  - `p` — Touch Pad (horizontal/2D trackpad strip)
  - Any string without `j/d/a/b/p` (e.g. `C="x"`) hides all on-screen controls.
  - Default when `C` is empty: Joystick + Touch Pad (`j` + `p`).
- **`T`** — Direct touch on the game canvas:
  - `T="y"` *(default)* — Enabled
  - `T="n"` (or `0` / `false`) — Disabled (touches on `#play` are ignored)

### Per-Control Hints (`CJ`, `CD`, `CA`, `CB`, `CP`)
Fine-tune default size, landscape column, and 3×3 anchor position using space- or comma-separated tokens:

| Token | Meaning |
| :--- | :--- |
| `s` / `m` / `l` | Control size: Small (`0.8×`), Medium (`1.0×`), Large (`1.2×`). For `CP` (Touch Pad): `s` = `1/3`, `m` = `2/3`, `l` = `Full`. |
| `@l` / `@r` / `@b` | Landscape column: Left (`@l`), Right (`@r`), or Both (`@b`, valid for `CA` and `CB` only). |
| `lt`, `ct`, `rt`, `lm`, `cm`, `rm`, `lb`, `cb`, `rb` | Custom 3×3 anchor position inside the control area (`l`/`c`/`r` + `t`/`m`/`b`). |

**Example:**
```js
C="da"; T="n"; CD="@l"; CA="l @r"   // D-pad left, large A button right in landscape
```

### Game View Hints (`CV`)
Control the game screen size and vertical lift (e.g. `CV="m2"`):
- Size letter `s` / `m` / `l`: grows the play area (`+0%`, `+4%`, `+8%`) and slims landscape sidebars (`25%`, `22.5%`, `20%`).
- Lift digit `0`–`3`: lifts the canvas upward inside `#play`.

---

## Unified `pad` Input Object

Read `window.pad` (or just `pad`) inside `update()` / `gameUpdate()`:

| Property | Type | Meaning |
| :--- | :--- | :--- |
| `pad.x`, `pad.y` | `number` (`-1`..`1`) | Stick / D-Pad / Keyboard (`WASD` + Arrows) axis |
| `pad.a`, `pad.b` | `0` or `1` | Held state of A / B (`Space`/`Z` and `X` on desktop) |
| `pad.ap`, `pad.bp` | `0` or `1` | Edge-triggered (`1` only on the press frame; Touch Pad single tap = `ap`, double tap = `bp`) |
| `pad.tap` | `{x, y}` or `0` | Single tap release in game canvas coordinates |
| `pad.dbl` | `{x, y}` or `0` | Double tap (`< 300 ms`) in game coordinates |
| `pad.hold` | `{x, y}` or `0` | Long press (`450 ms`) in game coordinates |
| `pad.two` | `0` or `1` | Two fingers touching simultaneously |
| `pad.swipe` | `[dx, dy]` or `0` | Cardinal swipe (`[-1,0]`, `[1,0]`, `[0,-1]`, `[0,1]`) after >24 px drag |
| `pad.drag` | `{x, y}` or `0` | Current primary active touch position in game coordinates |
| `pad.fingers` | `Array<{x, y}>` | All active touch positions in game coordinates |

> **Tip for instant tap reaction:** `pad.tap` fires on finger *release*. For twitchy tap games (like Flappy Bird or Wall Bounce), trigger on `pad.ap` or rising-edge `pad.drag` instead:
> ```js
> var go = pad.ap || (!wasDown && (pad.drag || pad.tap));
> wasDown = !!pad.drag;
> ```

---

## Rules & Sandbox Constraints

Because scanned games run inside a strict offline sandbox (`Content-Security-Policy: default-src 'none'`), keep these rules in mind:

1. **Zero network access:** No `fetch`, `XMLHttpRequest`, `WebSocket`, external images, external fonts, or external audio files. Everything must be procedural JS/Canvas/Web Audio.
2. **No `localStorage` reliance for game data:** Android runs with `domStorageEnabled = false` (`frame.html` provides an in-memory fallback so reads/writes won't crash, but data clears on restart).
3. **No popups or extra DOM windows:** `alert`, `confirm`, and `prompt` are cancelled; `document.write` is frozen; `dialog`, `iframe`, `object`, `embed`, and extra elements added to `body` are hidden by CSS.
4. **No infinite loops:** The Android app runs a 1-second ping watchdog and closes the game if the JS thread freezes for more than 5 seconds.
5. **Declare your variables:** Use `var x, e` (or `let`) so Terser minification and script execution behave cleanly.
6. **Theme compatibility:** On `crisp-game-lib`, `frame.html` switches `options.theme` between `'dark'` and `'simple'` automatically. Avoid drawing important objects in `"white"` when relying on the default light theme, as they can blend into the background.

---

## QR Size Budget & Scanning Tips

After Terser + Brotli + the 4-byte `"SP"` header:

| Payload Size | Status | Notes |
| :--- | :--- | :--- |
| **≤ 1000 B** | Optimal (Green) | Fast, reliable camera scanning even at small print sizes |
| **1001 – 1450 B** | Moderate (Amber) | Fits easily, slightly denser grid |
| **> 1450 B** | Dense Warning | Harder to scan on phones; avoid background images/dots and print larger |
| **Hard ECC Max** | `L`: 2953 B · `M`: 2331 B · `Q`: 1663 B · `H`: 1273 B | Cannot generate a QR above the chosen ECC byte limit |

**Tips to shrink your game under 1000 B:**
- Keep strings, repeated color names, and variable setups concise.
- Use `var` instead of repeating long property lookups; helper shorthands compress well with Brotli.
- Avoid embedding large lookup tables or raw sprite arrays unless necessary.
- Use **ECC `L`** (default) unless you specifically need heavy artistic QR overlay damage tolerance.

---

## Adding Games to the Showcase (`showcasedemo.html`)

`showcasedemo.html` stores only raw JS strings in the `GAMES` array (currently 22 games) and packs + verifies (`jsQR`) each QR code dynamically in the browser with programmatic pixel-art backgrounds:

```js
{
  name: 'MY GAME',
  note: 'Button A or Tap · Short control hint',
  ecc: 'L',
  code: `C="a";T="y"
title="MY GAME"
...`
}
```
```

---

> **Verification & Upstream Notice:**  
> License summaries and version numbers listed below reflect the packages referenced at the time of writing. Because upstream maintainers may update versions, copyright notices, or licensing terms over time, **please visit each project's official repository or website linked below to review the full license text and confirm whether anything has changed** (especially if you bump dependency versions in `makerPage/` or `scanplayAndroidApp/gradle/libs.versions.toml`).



### Verification Notes (Third-Party Licenses & Repositories)
All third-party licenses and upstream links in `THIRD_PARTY_LICENSES.md` were verified against their official repositories/metadata:
- **crisp-game-lib** (`abagames/crisp-game-lib`): MIT License.
- **sounds-some-sounds** (`abagames/sounds-some-sounds`): MIT License.
- **LittleJS** (`KilledByAPixel/LittleJS`): MIT License.
- **Terser** (`terser/terser`, `terser.org`): BSD-2-Clause License.
- **brotli-wasm** (`httptoolkit/brotli-wasm`): Apache-2.0 License.
- **qrcode-generator** (`kazuhikoarase/qrcode-generator`): MIT License, with DENSO WAVE QR Code trademark notice.
- **jsQR** (`cozmo/jsQR`): Apache-2.0 License.
- **google/brotli** (`org.brotli.dec`): MIT License.
- **ZXing** (`zxing/zxing`) & **zxing-cpp** (`zxing-cpp/zxing-cpp`): Apache-2.0 License.