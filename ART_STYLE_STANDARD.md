# Lowwater County — Official Pixel-Art Style Standard

This document defines the **mandatory visual & technical standard** for all pixel-art assets in **Lowwater County**, derived directly from the existing production assets in `app/src/main/assets/runtime/`.

> **Golden Rule**: Lowwater County uses **natural, lineless painterly 16-bit pixel art** for world items, props, and minigame objects — and **flat, outlineless 1–4 color pixel glyphs** for `24×24` HUD/UI icons.
> **NEVER** stamp a uniform solid dark/black outer stroke (such as a 360° `#121B24` or `#000000` outline) around item sprites, facility props, animals, or `24×24` HUD icons!

---

## 1. Asset Categories & Exact Rules

### A. Inventory Item Sprites (`runtime/items/item_<display_slug>_32.png`)
- **Canvas**: `32×32 px`, PNG 32-bit RGBA, 100% transparent exterior, **hard binary alpha** (`0` or `255` — zero semi-transparent anti-aliased fringe!).
- **Margin**: Centered cleanly with `2–3 px` breathing margin inside `32×32`.
- **Outline Rule (CRITICAL)**: **LINELESS / NO UNIFORM OUTER STROKE.**
  - Do **NOT** draw a dark ink border around the silhouette.
  - Top and left edges facing the light source MUST end in the **natural lit material color** (e.g. off-white on gauze, warm tan on wood, bright orange on chanterelle, cool silver-grey on iron/stone).
  - Bottom and right underside edges darken **naturally through shading** (never a uniform flat `#121B24` ring).
- **Shading & Color**: Rich, painterly micro-pixel realism (`280–480` subtle natural tones, soft material texture & subtle highlights, natural earthy Pacific Northwest daylight).
- **Lighting**: Consistent **top-left natural daylight**, warm-neutral highlights, cool-earthy underside shadows.
- **Perspective**: Slight **3/4 tabletop/isometric view** (reference sprites: `item_pine_planks_32.png`, `item_quarry_slate_32.png`, `item_catfish_tomato_stew_32.png`, `item_herbal_gauze_32.png`, `item_chanterelle_32.png`, `item_forged_hatchet_32.png`).
- **Filename Rule**: Strictly `item_<lowercase_snake_display_name>_32.png` (enforced by automated test `allItemSpritesDecodeAndMatchDisplayNameConvention`).

---

### B. Garage & World Facility Props (`runtime/facilities/prop_<id>_64x48.png`)
- **Canvas**: `64×48 px`, PNG 32-bit RGBA, transparent background, binary hard alpha.
- **Outline Rule (CRITICAL)**: **LINELESS PAINTERLY — NO CARTOON OUTLINE.** Must blend seamlessly into the painterly Mercer Garage scene without looking like a sticker cutout.
- **Shading & Color**: Rich weathered Pacific Northwest timber, mossy stone, rusted iron, warm glowing embers (`700–1500` natural tones).
- **Perspective**: **3/4 side-front architectural view** grounded flat on the bottom baseline (reference sprites: `prop_camp_stove_64x48.png`, `prop_workbench_64x48.png`, `prop_rain_barrel_64x48.png`).

---

### C. Minigame Objects & Wildlife (`runtime/minigames/mg_*.png`)
- **Objects & Animals (`48×48` / `64×64` / `64×96`)**: Same **lineless painterly 16-bit natural style** as items & props — natural fur/wood/metal edge colors, **NO uniform black/navy outer outline** (reference: `mg_cook_pot_64.png`, `mg_quarry_rock_64.png`, `mg_woods_trunk_64x96.png`).
- **HUD Reticles / Arrows (`16×16` / `32×32`, e.g., `mg_hunt_crosshair_32.png`)**: Clean flat 1–2 color pixel indicator in signal amber (`#FFCA58`) + crisp highlight (`#FFF1C2`), **no heavy black stroke**.

---

### D. HUD & UI Micro-Icons (`runtime/ui/ic_*_24.png`)
- **Canvas**: `24×24 px`, PNG 32-bit RGBA, transparent background, binary hard alpha.
- **Outline Rule (CRITICAL)**: **ZERO OUTLINE (`0%` dark stroke)!**
- **Style**: **Flat minimalist 1–4 color crisp pixel-art glyphs** with bold, immediately readable silhouettes at `14–20 dp` on mobile (reference icons: `ic_health_24.png`, `ic_stamina_24.png`, `ic_hunger_24.png`, `ic_cash_24.png`, `ic_craft_24.png`, `ic_build_24.png`).
- **Palette**:
  - Active HUD glyphs: solid clean fills (`#6EB5FF` water blue, `#FFCA58` amber, `#E06C62` warm red/ember, `#F1F5F6` paper cream, `#A9D6B4` sage green).
  - Empty equipment slot silhouettes (`ic_slot_*_24.png`): flat single-color muted steel-slate (`#5D7384`), clean recognizable rustic silhouettes (e.g., 2-wheel wooden hand cart, **not** a supermarket shopping cart!).

---

### E. 9-Slice UI Chrome & Rarity Emblems (ONLY Exception Allowed Bevel Borders)
- **9-Slice Frames/Buttons/Pills/Bars (`ui_frame_*`, `ui_btn_*`, `ui_pill_*`, `ui_subcard_*`, `ui_bar_*`, `loading_*`)** and `16×16` **Rarity Jewels (`ic_rarity_*_16.png`)** are the **ONLY** assets that use crisp 1px dark structural bevel frames (`#0E1720`) so UI containers read sharply against dark slate backgrounds.

---

## 2. Automated Quality Checklist (Before Importing Any Sprite Pack)
1. **Exact pixel dimensions** (`32×32`, `24×24`, `48×48`, `64×48`) — no scaling artifacts.
2. **Binary alpha** (`0` or `255`, zero blurry semi-transparent outer halo).
3. **Outline audit**:
   - `item_*_32.png`, `prop_*_64x48.png`, `mg_hunt_*_48.png`: **NEVER** `100%` dark edge ring (`edgeDarkPct` must stay naturally mixed `< 60%`, `avgEdgeLum > 50`).
   - `ic_*_24.png`: **`edgeDarkPct = 0%`** (flat 1–4 color glyph, zero dark border).
4. **Visual side-by-side test** over `#223240` (dark slot card background) next to `item_pine_planks_32.png`, `item_herbal_gauze_32.png`, `prop_workbench_64x48.png`, and `ic_health_24.png`.
