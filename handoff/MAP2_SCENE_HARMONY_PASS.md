# Map 2 Tidewater Coast — Final 8-Scene Harmony Pass (`ART_STYLE_STANDARD.md` v2.0)

> **Scope**: **ONLY the 8 coastal/town scenes** inside `handoff/map2_tidewater/runtime/scenes/` (in-place overwrite, **ZERO backup files**).
> **DO NOT touch** any of the other 133 runtime assets (items, minigames, portraits, facilities, map terrain, routes, pins, event markers, HUD icons, audio — all are ALREADY approved!).
> **DO NOT touch** `app/`, `buildSrc/`, `gradle/`, or `.github/`.

---

## 1. Exact Diagnosed Gap vs Map 1 Flagship Scenes (`ART_STYLE_STANDARD.md` v2.0)

Direct pixel comparison between Map 1 flagship scenes (`scene_garage_320x240.png`, `scene_market_320x240.png`, `scene_quarry_320x240.png`, `scene_rail_yard_320x240.png`) and the current 8 Map 2 scenes (`d9aa2e9`) revealed **3 exact causes** of remaining visual mismatch:

| Metric | Map 1 Flagship (v1) | Map 2 Current (`d9aa2e9`) | Required Target (`ART_STYLE_STANDARD.md` v2.0) |
| :--- | :---: | :---: | :---: |
| **Micro-Contrast (`avgDiff`)** | `55.6 – 63.7` (soft painterly) | `71.9 – 106.3` (too crunchy/oversharpened!) | **`48.0 – 64.0`** |
| **Sharp Edges (`sharpEdge`, diff > 60)** | `32.0% – 36.0%` | `35.1% – 51.2%` | **`24.0% – 36.5%`** |
| **Crushed Dark Shadows (`dark<32`)** | `2.8% – 11.0%` | `14.5% – 17.0%` (6 of 8 scenes too dark!) | **`<= 11.0%`** (lift deep blacks gently toward soft `#1C2724`) |
| **Grass & Foliage (`H / S / L`)** | `H=97–103°`, `S=36–44%`, `L=100–116` (fresh PNW green) | `Saltmarsh H=79° L=71`, `Cape H=92° L=84`, `Lounge H=90°` (murky olive-brown!) | **`H=94–106°`**, **`S=34–45%`**, **`L=95–120`** (marsh reeds `H>=90°`, `L>=90`) |
| **Daylight Sky (top 25% cool bright)** | `#88BDE0–#AAC7DD`, **`S=51–77%`** | `#9DB1C3–#B2CAE0`, `S=25–48%` (turned grey!) | **Restore clear daylight sky blue `S=48–72%`** (`#88BDE0–#AAC7DD`) |
| **Whole-Scene `avgSat` & `avgLum`** | `avgSat 21.5–30.2%` (`37.6%` High Water), `avgLum 93–113` | `avgSat 25.7–29.4%` (`36.4%` High Tide) | Keep structures/wood/rock muted so whole-scene stays **`avgSat 24%–35%`** (`<= 38%` High Tide), **`avgLum 95–116`**, **`tones <= 256`** |

---

## 2. How to Apply the Fix Cleanly (All 8 `runtime/scenes/scene_*_320x240.png`)

1. **Eliminate Pixel Crunch / Oversharpening (Soft Painterly Match)**:
   - Apply gentle painterly softening / bilateral or mild low-pass blend BEFORE 256-color quantization so wood plank seams, roof shingles, foliage clusters, and surf read with the **exact soft painterly stroke feel** of `scene_market_320x240.png` and `scene_garage_320x240.png` (`avgDiff 48.0–64.0`, `sharpEdge 24%–36.5%`) — without looking blurry!
2. **Lift Crushed Black Shadows**:
   - Raise pitch-black shadows (`lum < 32`) smoothly into soft natural dark forest/slate tones (`#1C2724`–`#263236`) so `dark<32 <= 11.0%` on every single scene.
3. **Selective Living-Nature Color Recovery (DO NOT globally desaturate!)**:
   - **Grass & Pine Foliage**: Shift yellowish/murky olive-brown grass (`Saltmarsh Flats`, `Cape Beacon`, `Harbor Lounge`, `Town Hall`) gently toward Map 1's fresh Pacific Northwest leaf-green (`H=95–106°`, `S=35–45%`, `L=95–120`; `Saltmarsh Flats` coastal reeds `H>=90°`, `L>=90`).
   - **Daylight Sky**: Keep the sky clean, soft Pacific Northwest daylight blue (`#88BDE0`–`#AAC7DD`, `S=48–72%`), while keeping wooden buildings, docks, stones, rusted shipwreck iron, and flags earthy & muted so overall scene `avgSat` stays strictly `24%–35%` (`<= 38%` for `barnacle_cove_high_tide`).
4. **Preserve Exact Multi-State Alignment**:
   - `scene_barnacle_cove_320x240.png` & `scene_barnacle_cove_high_tide_320x240.png`: static top `(0, 0, 320, 108)` MUST remain **pixel-identical**.
   - `scene_cape_beacon_320x240.png` & `scene_cape_beacon_lit_320x240.png`: static region `(0, 80, 256, 240)` MUST remain **pixel-identical**.
   - `scene_harbor_lounge_320x240.png`: keep all 8 lantern/window positions aligned with `runtime/lighting/overlay_lounge_lights_320x240.png`.

---

## 3. Verification & Delivery
1. Overwrite ONLY the 8 scene PNGs in `handoff/map2_tidewater/runtime/scenes/` (confirm the other 133 runtime files are **byte-identical** and **0 backup files** exist).
2. Regenerate `handoff/map2_tidewater/previews/preview_scenes_grid.png`, `HANDOFF_MANIFEST.json`, and `AUDIT_REPORT.txt` with explicit PASS lines verifying `avgDiff`, `sharpEdge`, `dark<32`, `grass(H,S,L)`, `sky(S)`, `avgSat`, `avgLum`, and `tones <= 256` per `ART_STYLE_STANDARD.md` v2.0.
3. Push to `origin assets/map2-tidewater`.
