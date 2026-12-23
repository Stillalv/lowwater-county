# Lowwater County — Official Pixel-Art & Visual Continuity Standard (v2.0 Master Visual Bible)

This document defines the **mandatory artistic, atmospheric, and quantitative technical standard** for **ALL** visual assets in **Lowwater County** across every region (Map 1: Lowwater Valley, Map 2: Tidewater Coast, and all future county expansions). Every threshold below is measured directly from the flagship v1 production assets in `app/src/main/assets/runtime/`.

> **Core Continuity Rule (One County, One Climate, One Daylight)**
> Every region in Lowwater County shares the **exact same Pacific Northwest rural climate, sunlight temperature, foliage greens, shadow softness, and pixel-art language**.
> Never drift into tropical cyan, glossy Vegas gold, neon purple, overcast murky olive-brown, or oversharpened high-contrast "HD crunch" — even when depicting a new coast, town, or highland biome.

> **Golden Sprite Rule**
> Lowwater County uses **natural, lineless painterly 16-bit pixel art** for inventory items (`32×32`) and facility/world props (`64×48`), **clean low-tone retro 16-bit pixel art** for minigame panels/tools/overlays, and **flat outlineless 1–4 color glyphs** for `24×24` HUD/UI icons.
> **NEVER** stamp a uniform solid dark/black 360° outer stroke around items, facility props, wildlife, or `24×24` HUD icons!

---

## 1. Shared World Color & Lighting Anchors (v1 Ground Truth)

All scenes and props MUST stay anchored to the exact color relationships measured from `scene_garage_320x240.png`, `scene_market_320x240.png`, `scene_quarry_320x240.png`, and `scene_rail_yard_320x240.png`:

| World Element | v1 Anchor Palette / Target | What to Avoid |
| :--- | :--- | :--- |
| **Sunlight Direction** | Consistent **soft top-left natural daylight** | Harsh dramatic spotlighting or neon rim glare |
| **Grass & Foliage** | **Fresh sunlit PNW leaf-green**: Hue **`96°–106°`**, Saturation **`35%–45%`**, Luminance **`98–118`** (e.g. `#4E7D38`, `#6E9C42`, `#365E2B`) | Dead murky olive-brown/yellow (`H < 90°`, `L < 85`) OR toxic neon lime |
| **Daylight Sky** | **Clear soft coastal-valley sky blue**: **`#88BDE0`–`#AAC7DD`**, Sky Saturation **`48%–75%`**, soft white clouds | Washed-out gloomy grey sky (`S < 35%`) OR electric tropical cyan |
| **Wood, Stone & Metal** | **Muted earthy weathered neutrals** (`S = 10%–24%`): aged cedar/driftwood (`#6D594A`, `#8B7462`), dusty gravel, slate-grey (`#283844`–`#5A6B78`), faded rust (`#8C4B42`) | Glossy cobalt paint, brand-new bright timber, or shiny Vegas gold |
| **Shadow Floor** | **Soft forest/slate shadows** (`#1A2522`–`#243238`): pixels with Rec.709 `lum < 32` MUST be **`<= 11.5%`** | Crushed pitch-black crevices (`dark < 32` > 14%) or heavy black ink outlines between every board/leaf |
| **UI Slate Palette** | `#17232F` (river ink), `#283844` (panel pine), `#F1F5F6` (paper), `#FFCA58` (signal amber), `#AC6555` (rust), `#789884` (moss), `#FF807D` (alert), `#94DEAC` (recovery sage) | Off-palette neon pinks/purples or pure `#000000` UI backgrounds |

> **CRITICAL GRADING WARNING:** Do **NOT** fix an overly saturated scene by blindly applying uniform global desaturation! Global desaturation kills fresh leaf-green grass into dead olive-brown and turns daylight sky into gloomy grey. Instead, keep **structures/wood/stone earthy & muted** while preserving **fresh PNW grass (`H 96°–106°`, `L 98–118`)** and **clean daylight sky blue (`#88BDE0`–`#AAC7DD`)**.

---

## 2. Asset Categories & Mandatory Quantitative Standards

### A. Location Scenes (`runtime/scenes/scene_<id>_320x240.png`)
- **Canvas**: `320×240 px`, PNG (`tones <= 256`), natural 4:3 aspect ratio.
- **Reference Scenes**: `scene_garage_320x240.png`, `scene_market_320x240.png`, `scene_quarry_320x240.png`, `scene_rail_yard_320x240.png`.
- **Soft Painterly Detail Rule (ANTI-CRUNCH — CRITICAL)**:
  - Map 1 flagship scenes have gentle, cohesive painterly brushwork (`avgDiff = 45–64`, `sharpEdge = 24%–36%`) — **NOT** oversharpened pixel-noise with black ink cracks between every plank, shingle, and leaf!
  - **Mandatory Metrics**:
    - Whole-scene `avgSat`: **`22% – 35%`** (up to **`38%`** for High Water / High Tide variants).
    - Whole-scene `avgLum`: **`92 – 116`**.
    - Neighbor pixel contrast (`avgDiff`, mean Manhattan RGB diff across adjacent horizontal/vertical pixel pairs): **`45.0 – 65.0`**.
    - Sharp high-contrast edges (`sharpEdge`, % adjacent pairs with Manhattan RGB diff > 60): **`22% – 37%`**.
    - Crushed dark shadow cap (`dark<32`, % pixels with Rec.709 lum < 32): **`<= 11.5%`**.
    - Foliage/grass pixels (`H 65°–155°`, `S > 15%`, `L > 35`): mean Hue **`94° – 108°`**, mean Saturation **`34% – 46%`**, mean Luminance **`95 – 122`** (coastal saltmarsh reeds may sit slightly earthier at `H >= 90°`, `L >= 90`, never murky dark `< 80`).
    - Daylight sky (top 25% bright cool pixels): natural sky blue **`S = 46% – 76%`**.
- **Composition Rule**: Always leave visual **breathing room** (open gravel yard, boardwalk foreground, water expanse, or calm sky) around 1 primary focal landmark — avoid cramming tiny high-contrast props into every corner of `320×240`.
- **State Variants** (e.g. Low/High Tide, Unlit/Lit, Unpowered/Powered): Must keep the unchanged static regions **pixel-identical** to the base scene.

---

### B. World Maps (`320×320`), Route Overlays, Map Pins (`24×24`) & Event Markers (`32×32`)
- **Terrain Map (`runtime/map/<region>_terrain_320.png`)**:
  - `320×320 px`, north-up topographic style matching `county_terrain_v2_320.png` (sage-green terrain `#94B38E`/`#A7C29E`, dashed/solid contour lines, crisp mini pine clusters, slate-blue water with subtle white wave flecks, USGS-style edge tick marks along all 4 borders).
  - Measured detail density MUST stay aligned with v1: `avgDiff = 28 – 38`, `sharpEdge = 15% – 24%`, `flatCluster >= 74%`.
  - Connected regions MUST align rivers, roads, and rail crossings cleanly across the shared `320`-px border seam (`y=319 -> y=0` or `x=319 -> x=0`), including `_closed`, `_open`, and `_selected` border-route overlays on both sides.
- **Route Overlays (`runtime/map/route_<edge>_<open|selected|closed>.png`)**:
  - `320×320 px` transparent RGBA (`alpha 0/255`), drawn at exact `(0, 0)`, following the exact `points` polylines in `data/map_<region>.json`.
- **Map Location Pins (`runtime/map/pin_<id>_24.png`)**:
  - `24×24 px` RGBA, binary alpha (`0/255`), anchor tip at pixel **`(12, 22)`**.
  - **Mandatory v1 Silhouette & Rim**: Match `pin_garage_24.png` / `pin_market_24.png` — dark `#17232F` rounded-square pin body with bottom pointer tip and **bright sage-green outer rim `#94DEAC`** for every location pin.
  - **Player & Region Portal Pins (`pin_player_24.png`, `pin_portal_24.png`)**: Same rounded-square-with-tip silhouette, using **signal amber outer rim `#FFCA58`**.
- **Event Markers (`runtime/events/marker_<id>_32.png`)**:
  - `32×32 px` RGBA, binary alpha (`0/255`).
  - **Mandatory v1 Silhouette**: Match `marker_low_water_32.png` — crisp square badge with pointed bottom tail and dark `#17232F` interior; vary the outer border accent per event theme (`#FFCA58` amber, `#6EB5FF` water blue, `#94DEAC` sage mint, `#FF807D` alert coral).

---

### C. NPC Portraits (`runtime/portraits/portrait_<npc>_<neutral|guarded|relieved>_96x112.png`)
- **Canvas**: `96×112 px` PNG, 3 expressions per resident (`neutral`, `guarded`, `relieved`).
- **Reference**: `portrait_june_*`, `portrait_eli_*`, `portrait_mae_*`.
- **Backdrop & Lighting**: Solid dark Pacific slate-teal backdrop (`#0E3036`), soft warm left daylight key-light, painterly 16-bit portrait shading.
- **Expression Tone**: Grounded, authentic rural characters — `relieved` should feel warm and sincere (calm smile rather than exaggerated caricature).

---

### D. Inventory Item Sprites (`runtime/items/item_<display_slug>_32.png`)
- **Canvas**: `32×32 px`, PNG 32-bit RGBA, 100% transparent exterior, **hard binary alpha** (`0` or `255` — zero semi-transparent anti-aliased fringe!).
- **Margin & Proportion**: Centered cleanly with `2–3 px` breathing margin inside `32×32`. Keep visual scale proportional to v1 items (small objects like pearls, coins, and bearings should NOT inflate into giant `28×28` flat circles!).
- **Outline Rule (CRITICAL)**: **LINELESS / NO UNIFORM OUTER STROKE.**
  - Do **NOT** draw a dark ink border around the silhouette.
  - Top and left edges facing the light source MUST end in the **natural lit material color**.
  - Bottom and right underside edges darken **naturally through shading**.
  - Automated audit: **`edgeDarkPct < 60%`** AND **`avgEdgeLum > 50`**.
- **Shading & Color**: Rich, painterly micro-pixel realism (`280–480` subtle natural tones, earthy Pacific Northwest daylight — avoid neon magenta/cyan).
- **Perspective**: Consistent **3/4 tabletop / slightly angled view** (never flat head-on circles for coins or pearls!). Reference sprites: `item_pine_planks_32.png`, `item_quarry_slate_32.png`, `item_catfish_tomato_stew_32.png`, `item_herbal_gauze_32.png`, `item_chanterelle_32.png`, `item_forged_hatchet_32.png`, `item_loose_change_32.png`.
- **Filename Rule**: Strictly `item_<lowercase_snake_display_name>_32.png` (enforced by automated test `allItemSpritesDecodeAndMatchDisplayNameConvention`).

---

### E. Garage & Outpost Facility Props (`runtime/facilities/prop_<id>_64x48.png`) & World Props
- **Canvas**: `64×48 px` (or compact modular world prop e.g. `40×32 px`), PNG 32-bit RGBA, transparent background, binary hard alpha (`0/255`).
- **Outline Rule (CRITICAL)**: **LINELESS PAINTERLY — NO CARTOON OUTLINE.** (`edgeDarkPct < 60%`, `avgEdgeLum > 50`).
- **Shading & Color**: Weathered Pacific Northwest timber, mossy stone, rusted iron, warm glowing embers (`700–1500` natural tones).
- **Perspective**: **3/4 side-front architectural view** grounded flat on the bottom baseline (reference: `prop_camp_stove_64x48.png`, `prop_workbench_64x48.png`, `prop_rain_barrel_64x48.png`, `prop_smelter_64x48.png`).

---

### F. Minigame Assets (`runtime/minigames/mg_*.png`) — Clean Retro 16-Bit Parity
Unlike `320×240` painterly scenes, Lowwater County's **minigame overlays** use **clean, crisp, low-tone retro 16-bit pixel art** so interactive targets read instantaneously on mobile screens (reference: `mg_fish_water_bg_64x160.png`, `mg_fish_bobber_24.png`, `mg_dam_panel_160x80.png`, `mg_lock_body_96x64.png`, `mg_quarry_pickaxe_32.png`, `mg_woods_axe_32.png`, `mg_bush_idle_48.png`).
- **Hard Binary Alpha (`0` or `255`)** on all non-opaque sprites, tools, cards, dice, bolts, wheels, and animation strips.
- **Mandatory Low-Tone & Saturation Caps (NO glossy HD paintings in minigames!)**:
  - **Mechanical / Parlor Panels & Cabinets** (`128×72`, `144×96`, `160×80`): matte weathered slate/wood/brass (`tones <= 48`, `avgSat <= 38%`, `avgLum 65–88`).
  - **Minigame Water / Sand Backgrounds**: clean stepped retro depth bands or calm damp earth (`tones <= 64`, `avgSat <= 48%`, `avgLum 78–112` — NO lens-flare sunbeams!).
  - **Interactive Tools, Bobbers, Fish, Bolts, Chips, Symbols (`16×16`–`32×32`)**: ultra-clean silhouettes (`tones <= 18`, `avgSat <= 52%`; tools `<= 16` tones & `avgSat <= 32%`).
  - **Tile Overlays (`48×48`)**: crisp `tones <= 18` overlays (or lineless natural sprites matching `mg_bush_*` / `mg_hunt_*`).
  - **HUD Reticles / Pointers (`16×16` / `32×32`)**: clean 1–3 color signal amber (`#FFCA58`) + crisp highlight (`#FFF1C2`), zero heavy black border.

---

### G. HUD & UI Micro-Icons (`runtime/ui/ic_*_24.png`)
- **Canvas**: `24×24 px`, PNG 32-bit RGBA, transparent background, binary hard alpha (`0/255`).
- **Outline Rule (CRITICAL)**: **ZERO OUTLINE (`edgeDarkPct = 0%`)!**
- **Style**: **Flat minimalist 1–4 color crisp pixel-art glyphs** with bold silhouettes readable at `14–20 dp` on mobile (reference: `ic_health_24.png`, `ic_stamina_24.png`, `ic_hunger_24.png`, `ic_water_24.png`, `ic_cash_24.png`, `ic_map_24.png`).
- **Palette**: `#6EB5FF` water blue, `#FFCA58` amber, `#E06C62` warm red, `#F1F5F6` paper cream, `#A9D6B4` / `#94DEAC` sage green. Empty equipment slot silhouettes (`ic_slot_*_24.png`) use single-color muted steel-slate (`#5D7384`).

---

### H. 9-Slice UI Chrome & Rarity Emblems (ONLY Exception Allowed Bevel Borders)
- **9-Slice Frames/Buttons/Pills/Bars (`ui_frame_*`, `ui_btn_*`, `ui_pill_*`, `ui_subcard_*`, `ui_bar_*`, `loading_*`)** and `16×16` **Rarity Jewels (`ic_rarity_*_16.png`)** are the **ONLY** assets allowed to use crisp 1px dark structural bevel frames (`#0E1720`).

---

## 3. Mandatory Automated Quality Gate (Before Merging Any Asset Pack)

Every new region or asset batch MUST be staged separately first (e.g. under `handoff/<pack>/`) and pass **ALL** checks below with **0 FAIL** before entering `app/src/main/assets/`:

1. **Exact dimensions & binary alpha (`0/255`)** on every sprite, icon, pin, marker, and minigame piece (continuous alpha allowed ONLY on `runtime/lighting/overlay_*.png` and `runtime/effects/fx_*.png`).
2. **Scenes (`320×240`)**:
   - `tones <= 256`, `avgSat` in `22%–35%` (High Tide/Water `<= 38%`), `avgLum` in `92–116`.
   - **Softness / Anti-Crunch**: `avgDiff` in **`45.0 – 65.0`**, `sharpEdge` in **`22% – 37%`**, `dark<32` **`<= 11.5%`**.
   - **Living PNW Nature**: grass/foliage mean Hue **`94°–108°`**, mean Sat **`34%–46%`**, mean Lum **`95–122`** (marsh reeds `H >= 90°`, `L >= 90`); daylight sky `S >= 46%`.
3. **World Maps (`320×320`), Pins & Markers**:
   - Terrain `avgDiff` in `28–38`, `flatCluster >= 74%`; all location pins have `#94DEAC` sage rim (`pin_portal` `#FFCA58`), anchor `(12, 22)`; event markers match v1 square-pin-with-tail silhouette.
4. **Items (`32×32`) & Facilities (`64×48`)**:
   - Lineless audit: `edgeDarkPct < 60%`, `avgEdgeLum > 50`, 3/4 tabletop perspective, strict `item_<snake_display_name>_32.png` naming.
5. **Minigames**:
   - Panels `tones <= 48` & `avgSat <= 38%`; water/sand BGs `tones <= 64`; tools/symbols/overlays `tones <= 18`.
6. **HUD Micro-Icons (`24×24`)**:
   - `edgeDarkPct == 0%`, 1–4 flat tones.
7. **Side-by-Side Visual Comparison**:
   - Inspect scenes side-by-side next to `scene_garage_320x240.png`, `scene_market_320x240.png`, and `scene_rail_yard_320x240.png`; inspect items over `#223240` next to `item_pine_planks_32.png` and `item_herbal_gauze_32.png`; inspect minigames next to `mg_fish_water_bg_64x160.png` and `mg_dam_panel_160x80.png`.
