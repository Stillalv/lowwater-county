# Map 2 Tidewater Coast — Strict v1 Style-Parity Fix (In-Place Replacement)

> **Goal**: Bring Map 2's **Location Scenes**, **Minigame Assets**, **4 outlier Items**, and **Map Pins / Event Markers** into **strict visual parity with Map 1 (v1)** using measured pixel statistics from `app/src/main/assets/runtime/`.
> **CRITICAL**: **OVERWRITE the existing files IN PLACE** inside `handoff/map2_tidewater/runtime/`. **DO NOT keep old copies, backups, or `_old`/`_v1` files!**

---

## 1. Hard Isolation & In-Place Rules
1. **Modify ONLY files inside `handoff/map2_tidewater/`** on branch `assets/map2-tidewater`.
2. **NEVER touch `app/`, `buildSrc/`, `gradle/`, `.github/`, or any Kotlin/Gradle/content-catalog file.**
3. **Overwrite target assets in place** with the exact same filenames, dimensions, and layout coordinates (`data/map_coast.json`, `data/wave2_asset_layout.json`, `data/world_props_layout_coast.json`). Do NOT keep old/backup files.
4. Keep ALL untouched assets that already match v1 (`coast_terrain_320.png`, all 20 route overlays, all 9 NPC portraits, all 4 `64x48` facility props, `crab_pot_*`, the other 26 items, 8 `ic_*_24.png` HUD icons, `mg_card_*`, `ic_suit_*`, `mg_dice_*`, `mg_roulette_pointer_16`, `mg_roulette_ball_12`, and all 13 `.ogg` audio files).

---

## 2. Measured v1 Visual Ground Truth (Why Map 2 Looked Different)

Direct pixel analysis of Map 1 (`app/src/main/assets/runtime/`) vs Map 2 (`handoff/map2_tidewater/runtime/`):

| Asset Group | Map 1 (v1) Measured Baseline | Map 2 Current (Mismatch) | Target Parity Fix |
| :--- | :--- | :--- | :--- |
| **Scenes (`320x240`)** | `avgSat = 21.5%–30.2%` (High Water `37.6%`), `avgLum = 93–113`, earthy overcast PNW daylight | `avgSat = 42.1%–59.7%` (nearly 2x too saturated/glossy!) | Grade/rework all 8 scenes into **`avgSat = 24%–35%`** (max `38%` on `high_tide`), `avgLum = 92–116`, `tones <= 256` |
| **Water Fishing BG (`64x160`)** | `mg_fish_water_bg`: **63 tones**, `avgSat 47.6%`, `avgLum 91.1` (clean layered teal-blue bands) | `mg_ocean_water_bg`: **256 tones**, `avgSat 68.9%` (glossy realistic sunbeams) | Rework to clean layered retro 16-bit coastal depth bands: **`tones <= 64`**, **`avgSat = 32%–48%`**, `avgLum = 78–98` |
| **Fishing Bobber & Fish (`24x24`)** | `mg_fish_bobber`: **4 tones**; `mg_fish_sprite`: **6 tones** (`avgSat 19.5%`) | `mg_ocean_bobber`: **89 tones**; `mg_ocean_fish`: **96 tones** | Crisp retro pixel sprites: `bobber` **`tones <= 12`**, `fish` **`tones <= 16`**, `avgSat <= 42%` |
| **Mechanical / Parlor Panels** | `mg_dam_panel_160x80` & `mg_lock_body_96x64`: **10 tones**, `avgSat 18.5%–23.3%`, clean matte slate/metal | `mg_wreck_panel`: **196 tones**; `mg_slot_frame`: **229 tones**, `avgSat 65.6%` (shiny Vegas gold) | Crisp matte 16-bit panels: `mg_wreck_panel` **`tones <= 36`**, `avgSat 18%–30%`; `mg_slot_frame` **`tones <= 48`**, `avgSat <= 38%` |
| **Minigame Tools (`32x32`)** | `mg_quarry_pickaxe` (6 tones), `mg_woods_axe` (8 tones), `avgSat 22%–24%` | `mg_clam_rake` (133 tones + grey mesh blob), `mg_salvage_wrench` (106 tones) | Crisp retro pixel tools: **`tones <= 16`**, `avgSat <= 32%`; **remove grey basket from Clam Rake completely** |
| **Tile Minigames (`48x48`)** | `mg_bush_idle_48`: `avgLum 75.8`, `avgSat 39.7%` | `mg_sand_tile_48`: `avgLum 134.4`, `116` tones (way too bright!) | Damp earthy coastal sand: **`tones <= 40`**, `avgSat <= 35%`, **`avgLum = 88–112`**; crisp overlays **`tones <= 18`** |
| **Slot Symbols (`24x24`)** | Flat clean retro 16-bit icons | `mg_slot_*_24`: up to **82 tones**, **`avgSat 81.1%`**! | Crisp retro 16-bit symbols: **`tones <= 18`** each, **`avgSat <= 52%`** |
| **Map Pins (`24x24`)** | All 6 Valley pins have bright **sage-green `#94DEAC` outer rim**; `pin_player` has `#FFCA58` rim | Map 2 pins have dim slate rim; `pin_portal` is a wide flat box | Match exact `#94DEAC` sage outer rim on all 6 coast pins; match `pin_player` rounded-pin silhouette on `pin_portal_24` |

---

## 3. Exact In-Place Replacements Required

### A. All 8 Coastal / Town Scenes (`handoff/map2_tidewater/runtime/scenes/` — `320x240` PNG)
Compare directly against `app/src/main/assets/runtime/scenes/scene_garage_320x240.png`, `scene_market_320x240.png`, `scene_quarry_320x240.png`, and `scene_rail_yard_320x240.png`:
1. **`scene_town_hall_320x240.png`**:
   - Tone down into weathered Pacific Northwest timber & overcast daylight matching `scene_market_320x240.png`.
   - Replace bright royal-blue flag & saturated purple flowers with muted faded slate-navy flag and natural coastal grass/moss.
   - Target: `avgSat 24%–34%`, `avgLum 92–112`, `tones <= 256`.
2. **`scene_harbor_lounge_320x240.png`** (+ verify alignment of `runtime/lighting/overlay_lounge_lights_320x240.png`):
   - Shift bright cobalt-blue wood siding to weathered dark slate-blue timber (`#283844` / `#3B4D5C` tones) matching Lowwater County's rustic palette.
   - Restraint on daytime lantern glow (warm muted amber matching `scene_market_320x240.png`, saving strong glow for `overlay_lounge_lights_320x240.png`).
   - Target: `avgSat 24%–34%`, `avgLum 88–106`, `tones <= 256`.
3. **`scene_tidewater_wharf_320x240.png`**:
   - Mute bright turquoise water, vivid red-white awnings, and neon skies to match `scene_market` awning red (`#8C4B42` faded rust-red) & `scene_rail_yard` water tones.
   - Target: `avgSat 25%–35%`, `avgLum 94–112`, `tones <= 256`.
4. **`scene_saltmarsh_flats_320x240.png`**:
   - Shift bright yellow-green grass & cyan reflection to earthy olive marsh grass & muted misty PNW sky matching `scene_rail_yard_320x240.png`.
   - Target: `avgSat 25%–35%`, `avgLum 98–116`, `tones <= 256`.
5. **`scene_barnacle_cove_320x240.png` & `scene_barnacle_cove_high_tide_320x240.png`**:
   - Desaturate ocean surf and sky to match `scene_rail_yard_320x240.png` (`avgSat 26%–35%`) and `scene_rail_yard_high_water_320x240.png` (`avgSat <= 38%`).
   - **Preserve pixel-identical static top region `(0, 0, 320, 108)`** between Low Tide and High Tide!
6. **`scene_cape_beacon_320x240.png` & `scene_cape_beacon_lit_320x240.png`**:
   - Tone down electric-blue ocean & vivid magenta wildflowers to muted weathered coastal pines, slate-blue sea, and earthy lupines/grass (`avgSat 26%–35%`, `avgLum 96–115`).
   - **Preserve pixel-identical static region `(0, 80, 256, 240)`** between Unlit and Lit!

### B. Minigame Sprites (`handoff/map2_tidewater/runtime/minigames/` — Exact v1 Retro 16-Bit Parity)
Reference `app/src/main/assets/runtime/minigames/` directly (`mg_fish_*`, `mg_dam_panel_160x80`, `mg_lock_body_96x64`, `mg_bush_*`, `mg_quarry_pickaxe_32`, `mg_woods_axe_32`). Keep ALL exact dimensions, binary alpha `0/255`, and coordinates in `data/wave2_asset_layout.json`!
1. **Deep-Sea Fishing**:
   - `mg_ocean_water_bg_64x160.png`: Clean retro stepped-band deep coastal water (slate-teal gradient bands, crisp 2–3 tone pixel kelp silhouettes at bottom, small crisp pixel bubbles — NO photo-realistic light rays!). Target: `tones <= 64`, `avgSat 32%–48%`, `avgLum 78–98`.
   - `mg_ocean_bobber_24.png`: Crisp flat-shaded retro buoy bobber (`tones <= 12`, `avgSat <= 45%`, binary alpha).
   - `mg_ocean_fish_24.png`: Crisp flat-shaded retro coastal salmon/halibut sprite (`tones <= 16`, `avgSat <= 32%`, binary alpha).
2. **Shipwreck Salvage** (preserve exact `bolt_centers`: `(28,35)`, `(64,35)`, `(100,35)`):
   - `mg_wreck_panel_128x72.png`: Clean flat-shaded retro riveted slate-teal ship plate with subtle wood planks & minimal crisp barnacles (matching `mg_dam_panel_160x80.png` & `mg_lock_body_96x64.png` clarity). Target: `tones <= 36`, `avgSat 18%–30%`, `avgLum 65–85`.
   - `mg_wreck_bolt_24.png`: Crisp retro muted-brass hex bolt (`tones <= 14`, `avgSat <= 45%`, binary alpha).
   - `mg_salvage_wrench_32.png`: Clean retro pixel pipe wrench matching `mg_quarry_pickaxe_32.png` (`tones <= 16`, `avgSat <= 32%`, binary alpha, tip `(6,6)`).
   - `mg_wave_splash_4f.png` (`512x72`, 4 frames of `128x72`): Clean crisp retro 16-bit rising sea-foam wave (`tones <= 16`, `avgSat <= 42%`, binary alpha).
3. **Clam & Pearl Digging**:
   - `mg_sand_tile_48.png`: Calm earthy damp coastal sand tile matching `mg_bush_idle_48.png` value range (`tones <= 40`, `avgSat <= 35%`, `avgLum 88–112`, opaque background).
   - `mg_sand_bubble_48.png`, `mg_sand_pearl_glint_48.png`, `mg_sand_crab_pinch_48.png`: Crisp retro pixel overlays (`tones <= 18`, `avgSat <= 50%`, binary alpha).
   - `mg_clam_rake_32.png`: **Clean 4–5 prong rustic metal & wood clam rake ONLY — completely remove the grey mesh basket!** Match `mg_woods_axe_32.png` (`tones <= 16`, `avgSat <= 32%`, binary alpha, tip `(26,5)`).
4. **Driftwood Lounge Slot Machine & Casino Cohesion**:
   - `mg_slot_frame_144x96.png`: Replace shiny high-gloss Vegas gold with a **matte weathered dark timber & brushed brass Lowwater parlor cabinet** matching `ui_frame_panel_48.png` & `mg_dam_panel_160x80.png` (`#17232F`, `#283844`, weathered wood, warm muted `#FFCA58` marquee dots). Target: **`tones <= 48`**, **`avgSat <= 38%`**, `avgLum 65–88`. Preserve exact 3 transparent windows (`[26,32,26,34]`, `[59,32,26,34]`, `[92,32,26,34]`).
   - 6 Slot Symbols (`mg_slot_anchor_24`, `mg_slot_crab_24`, `mg_slot_pearl_24`, `mg_slot_bell_24`, `mg_slot_bar_24`, `mg_slot_seven_24`): crisp clean retro 16-bit symbols matching the parlor cards/dice (**`tones <= 18`** each, **`avgSat <= 52%`**, binary alpha).
   - `mg_roulette_wheel_128.png`: Keep the **EXACT 24 symmetric pockets** (`0` green north, `00` gold south, 11 red & 11 black every `15°`, center `(64,64)`), refine wood/brass into slightly cleaner, matte retro pixel bands (**`tones <= 36`**, **`avgSat <= 45%`**).
   - `mg_chip_stack_24.png`: clean crisp retro chip stack (**`tones <= 18`**, **`avgSat <= 50%`**, binary alpha).

### C. 4 Outlier Item Sprites (`handoff/map2_tidewater/runtime/items/` — `32x32` PNG, LINELESS!)
All 4 must obey `ART_STYLE_STANDARD.md` (`edgeDarkPct < 60%`, `avgEdgeLum > 50`, binary alpha `0/255`, 3/4 tabletop view):
1. `item_clam_rake_32.png`: **Remove the grey mesh basket** — crisp lineless 4–5 prong weathered iron & wooden-handle clam rake matching `item_forged_hatchet_32.png` silhouette clarity.
2. `item_sea_pearl_32.png`: Reduce oversized smooth 3D ball into a natural 3/4-view petite luminous pearl cluster (2–3 small natural pearls or 1 pearl resting in a tiny shell edge, ~20–22px visual footprint, crisp micro-pixel shading matching `item_steel_bearing_32.png`).
3. `item_lucky_token_32.png`: Replace oversized flat front-facing circle with a **3/4 tabletop angled brass parlor token** (or angled 2-coin stack matching `item_loose_change_32.png` perspective & scale!).
4. `item_sea_urchin_32.png`: Natural Pacific Northwest dark purple-slate/umber sea urchin (`avgSat <= 42%`, muted earthy center — no neon magenta!).

### D. Map 2 Pins & Event Marker Border Colors
1. **6 Coast Location Pins (`runtime/map/pin_*_24.png`)**: Add the exact **sage-green outer rim `#94DEAC`** matching `app/src/main/assets/runtime/map/pin_market_24.png` & `pin_garage_24.png` (`24x24`, binary alpha, anchor `(12, 22)`).
2. **`runtime/map/pin_portal_24.png`**: Match the rounded-square + bottom-point pin silhouette of `app/src/main/assets/runtime/map/pin_player_24.png` with bright amber `#FFCA58` rim and crisp gateway/rail arrow inside (`24x24`, binary alpha, anchor `(12, 22)`).
3. **3 Event Markers (`runtime/events/marker_*_32.png`)**: Keep exact Map 1 square-pin-with-tail silhouette; differentiate outer border colors like Map 1:
   - `marker_low_tide_32.png`: water blue `#6EB5FF` border
   - `marker_poker_night_32.png`: signal amber `#FFCA58` border
   - `marker_harbor_fair_32.png`: recovery sage-mint `#94DEAC` border

---

## 4. Verification & Delivery Checklist (Before Pushing)
1. Confirm **ZERO** old/duplicate/backup files remain in `handoff/map2_tidewater/` (strictly the same 152 payload files replaced in place!).
2. Regenerate ALL preview sheets (`preview_scenes_grid.png`, `preview_coastal_minigames.png`, `preview_casino_sheet.png`, `preview_items_sheet.png`, `preview_map_with_pins.png`, `preview_rail_and_markers.png`), `HANDOFF_MANIFEST.json`, and `AUDIT_REPORT.txt`.
3. Add the new quantitative v1 style-parity checks (`scenes avgSat`, `minigame tones & avgSat`, `pin rim parity`, `0 backup files`) into `AUDIT_REPORT.txt` and ensure **0 FAIL**.
4. Confirm `git status` shows ONLY changes inside `handoff/map2_tidewater/` (zero edits in `app/`).
5. Push to `origin assets/map2-tidewater`.
