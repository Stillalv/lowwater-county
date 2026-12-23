# Map 2 Expansion — Tidewater Coast (Asset-Only Handoff Specification)

> **Purpose**: This document is the single-source-of-truth **Asset Producer Handoff** for **Codex** to generate the isolated pixel-art, map, mini-casino, portrait, audio, and coordinate JSON asset pack for **Lowwater County — Map 2 ("Tidewater Coast")**.
> All Kotlin game mechanics, `app/src/main/content/*.json` catalog entries, `L10n`, UI builders, and tests will be implemented separately **after visual & technical review of this staged asset pack**.

---

## 1. Strict Isolation & Scope Rules (CRITICAL — DO NOT VIOLATE)

1. **ASSETS ONLY — ZERO CODE EDITS**:
   - **DO NOT** modify, create, or delete **ANY** file inside `app/`, `buildSrc/`, `gradle/`, `.github/`, or any `.kt`, `.gradle.kts`, `.xml`, or `app/src/main/content/*.json` file.
2. **ISOLATED OUTPUT DIRECTORY**:
   - Write **ALL** outputs **ONLY** inside:
     `handoff/map2_tidewater/`
   - Commit ONLY files under `handoff/map2_tidewater/` on a **separate branch** named `assets/map2-tidewater` (never commit directly onto `main`!).
3. **MANDATORY REFERENCE FILES IN THIS REPO (READ FIRST)**:
   - `ART_STYLE_STANDARD.md` — mandatory pixel-art, binary alpha, and outline audit rules.
   - `app/src/main/assets/runtime/map/county_terrain_v2_320.png` — Map 1 terrain style, palette, contour lines, and river/rail exit along the **SOUTH edge (`y = 320`)**.
   - `app/src/main/assets/data/map_v2.json` — exact map node, pin anchor, and route JSON schema.
   - `app/src/main/assets/data/world_props_layout.json` — exact world prop placement JSON schema.
   - Reference scenes (`320x240`):
     - `app/src/main/assets/runtime/scenes/scene_rail_yard_320x240.png`
     - `app/src/main/assets/runtime/scenes/scene_market_320x240.png`
     - `app/src/main/assets/runtime/scenes/scene_old_dam_320x240.png`
   - Reference items (`32x32` lineless painterly):
     - `app/src/main/assets/runtime/items/item_pine_planks_32.png`
     - `app/src/main/assets/runtime/items/item_river_catfish_32.png`
     - `app/src/main/assets/runtime/items/item_chanterelle_32.png`
     - `app/src/main/assets/runtime/items/item_herbal_gauze_32.png`
   - Reference portraits (`96x112`):
     - `app/src/main/assets/runtime/portraits/portrait_silas_neutral_96x112.png`
     - `app/src/main/assets/runtime/portraits/portrait_mae_neutral_96x112.png`
   - Reference flat micro-icons (`24x24`, 0% dark outline):
     - `app/src/main/assets/runtime/ui/ic_health_24.png`
     - `app/src/main/assets/runtime/ui/ic_cash_24.png`
     - `app/src/main/assets/runtime/ui/ic_map_24.png`
   - UI Palette (`app/src/main/res/values/colors.xml`):
     - `#17232F` (river ink), `#283844` (panel pine), `#F1F5F6` (paper), `#FFCA58` (signal amber), `#AC6555` (rust), `#789884` (moss), `#FF807D` (alert), `#94DEAC` (recovery).

---

## 2. World Concept — Map 2: Tidewater Coast (Connected South of Lowwater Rail Yard)

Map 2 continues the river and southern rail line exiting the bottom edge of Map 1 (`county_terrain_v2_320.png`) into a Pacific Northwest coastal port town and shoreline with **6 locations**:

| ID | Display Name (EN / ID) | Map `(x, y)` | Role |
| :--- | :--- | :---: | :--- |
| `town_hall` | **Tidewater Town Hall** / *Balai Desa Tidewater* | `(160, 56)` | Gateway from Map 1 Rail Yard; civic board, public contracts, permits, town projects |
| `harbor_lounge` | **Driftwood Lounge** / *Klub Hiburan Dermaga* | `(76, 118)` | Coastal parlor & mini-casino (**Blackjack 21**, **Mini Poker**, **Roulette**, **Harbor Dice**), Harbor Coffee & Lucky Token prizes |
| `tidewater_wharf` | **Tidewater Wharf** / *Dermaga & Pasar Pesisir* | `(242, 124)` | Harbor seafood market, Silas Boone berth, coastal Outpost Cabin (sleep + cargo courier to Mercer Garage) |
| `saltmarsh_flats` | **Saltmarsh Flats** / *Pantai & Rawa Garam* | `(68, 224)` | Tidal shoreline: harvest Sea Salt, Razor Clams, Kelp, fish Pacific Salmon, deploy Crab Pot overnight |
| `barnacle_cove` | **Barnacle Cove** / *Teluk Bangkai Kapal* | `(246, 226)` | Rocky shipwreck cove: Low Tide salvage for Marine Brass, Sailcloth & Lighthouse Lens |
| `cape_beacon` | **Cape Beacon** / *Mercusuar Tanjung* | `(158, 282)` | Iconic headland lighthouse restoration project; unlocks Harbor Ferry shortcut (`tidewater_wharf` ↔ `cape_beacon`) |

---

## 3. Mandatory Visual & Technical Standards (From `ART_STYLE_STANDARD.md`)

- **Item Sprites (`32x32` PNG, 32-bit RGBA)**:
  - **Hard binary alpha ONLY** (`alpha` strictly `0` or `255` — zero anti-aliased semi-transparent edge fringe).
  - Centered with `2–3 px` margin inside `32x32`.
  - **LINELESS PAINTERLY 16-BIT STYLE** — **NEVER** draw a uniform dark/black 360° outer outline!
  - Required automated audit thresholds: `edgeDarkPct < 60%` AND `avgEdgeLum > 50`.
  - Exact filename convention: `item_<lowercase_snake_display_name>_32.png` (must match display names listed in Section 4E 1:1).
- **24x24 HUD/UI Micro-Icons (`ic_*_24.png`)**:
  - Hard binary alpha (`0` or `255`), flat minimalist 1–4 color pixel glyph.
  - **ZERO DARK OUTLINE (`edgeDarkPct == 0%`)**.
- **16x16 Card Suit Icons (`ic_suit_*_16.png`)**:
  - Crisp flat 1–2 color pixel glyphs, binary alpha (`0` or `255`).
- **Scenes (`320x240` PNG)**:
  - Natural Pacific Northwest coastal daylight painterly 16-bit pixel art harmonized with Map 1 scenes.
- **Map Terrain (`320x320` PNG) & Route Overlays (`320x320` transparent PNG)**:
  - North-up topographic style matching `county_terrain_v2_320.png`.
  - Every route overlay PNG must align at `(0, 0)` over `coast_terrain_320.png` and strictly follow the `points` polyline in `map_coast.json`.
- **Total Size Budget**: Entire `handoff/map2_tidewater/runtime/` directory MUST stay **<= 6 MB**.

---

## 4. Exact Deliverables & File Tree (`handoff/map2_tidewater/`)

### A. Map Terrain, Pins & Route Overlays (`handoff/map2_tidewater/runtime/map/`)
1. `coast_terrain_320.png` — `320x320` PNG (north-up topographic coastal map; river & rail line enter from top edge around `x=160..210`, opening into coastal bay/estuary at the bottom, marshland SW, rocky cove SE, lighthouse peninsula far south).
2. **7 Map Pins (`24x24` PNG, binary alpha, anchor point at pixel `(12, 22)`)**:
   - `pin_town_hall_24.png`
   - `pin_harbor_lounge_24.png`
   - `pin_tidewater_wharf_24.png`
   - `pin_saltmarsh_flats_24.png`
   - `pin_barnacle_cove_24.png`
   - `pin_cape_beacon_24.png`
   - `pin_portal_24.png` (border crossing / region switch sign)
3. **17 Route Overlay PNGs (`320x320` transparent PNG, drawn at `(0, 0)`)**:
   - `route_town_hall_harbor_lounge_open.png` & `route_town_hall_harbor_lounge_selected.png`
   - `route_town_hall_tidewater_wharf_open.png` & `route_town_hall_tidewater_wharf_selected.png`
   - `route_harbor_lounge_tidewater_wharf_open.png` & `route_harbor_lounge_tidewater_wharf_selected.png`
   - `route_harbor_lounge_saltmarsh_flats_open.png` & `route_harbor_lounge_saltmarsh_flats_selected.png`
   - `route_tidewater_wharf_barnacle_cove_open.png` & `route_tidewater_wharf_barnacle_cove_selected.png`
   - `route_saltmarsh_flats_cape_beacon_open.png` & `route_saltmarsh_flats_cape_beacon_selected.png`
   - `route_barnacle_cove_cape_beacon_open.png` & `route_barnacle_cove_cape_beacon_selected.png`
   - `route_harbor_ferry_closed.png`, `route_harbor_ferry_open.png`, `route_harbor_ferry_selected.png`

### B. Coordinate & Prop JSON Contracts (`handoff/map2_tidewater/data/`)
1. `map_coast.json` — MUST use these exact node & portal coordinates and populate intermediate route polyline `points` matching the drawn route PNGs:
   ```json
   {
     "regionId": "coast",
     "terrainAsset": "runtime/map/coast_terrain_320.png",
     "canvas": [320, 320],
     "origin": "top-left",
     "pin_anchor": [12, 22],
     "portal": {
       "targetRegion": "valley",
       "fromLocation": "town_hall",
       "toLocation": "rail_yard",
       "pos": [160, 14],
       "edgeId": "rail_yard_town_hall"
     },
     "nodes": {
       "town_hall": [160, 56],
       "harbor_lounge": [76, 118],
       "tidewater_wharf": [242, 124],
       "saltmarsh_flats": [68, 224],
       "barnacle_cove": [246, 226],
       "cape_beacon": [158, 282]
     },
     "routes": {
       "town_hall_harbor_lounge": {
         "from": "town_hall",
         "to": "harbor_lounge",
         "points": [[160, 56], [76, 118]],
         "open": "route_town_hall_harbor_lounge_open.png",
         "selected": "route_town_hall_harbor_lounge_selected.png"
       },
       "town_hall_tidewater_wharf": {
         "from": "town_hall",
         "to": "tidewater_wharf",
         "points": [[160, 56], [242, 124]],
         "open": "route_town_hall_tidewater_wharf_open.png",
         "selected": "route_town_hall_tidewater_wharf_selected.png"
       },
       "harbor_lounge_tidewater_wharf": {
         "from": "harbor_lounge",
         "to": "tidewater_wharf",
         "points": [[76, 118], [242, 124]],
         "open": "route_harbor_lounge_tidewater_wharf_open.png",
         "selected": "route_harbor_lounge_tidewater_wharf_selected.png"
       },
       "harbor_lounge_saltmarsh_flats": {
         "from": "harbor_lounge",
         "to": "saltmarsh_flats",
         "points": [[76, 118], [68, 224]],
         "open": "route_harbor_lounge_saltmarsh_flats_open.png",
         "selected": "route_harbor_lounge_saltmarsh_flats_selected.png"
       },
       "tidewater_wharf_barnacle_cove": {
         "from": "tidewater_wharf",
         "to": "barnacle_cove",
         "points": [[242, 124], [246, 226]],
         "open": "route_tidewater_wharf_barnacle_cove_open.png",
         "selected": "route_tidewater_wharf_barnacle_cove_selected.png"
       },
       "saltmarsh_flats_cape_beacon": {
         "from": "saltmarsh_flats",
         "to": "cape_beacon",
         "points": [[68, 224], [158, 282]],
         "open": "route_saltmarsh_flats_cape_beacon_open.png",
         "selected": "route_saltmarsh_flats_cape_beacon_selected.png"
       },
       "barnacle_cove_cape_beacon": {
         "from": "barnacle_cove",
         "to": "cape_beacon",
         "points": [[246, 226], [158, 282]],
         "open": "route_barnacle_cove_cape_beacon_open.png",
         "selected": "route_barnacle_cove_cape_beacon_selected.png"
       },
       "harbor_ferry": {
         "from": "tidewater_wharf",
         "to": "cape_beacon",
         "requiresFerry": true,
         "points": [[242, 124], [158, 282]],
         "closed": "route_harbor_ferry_closed.png",
         "open": "route_harbor_ferry_open.png",
         "selected": "route_harbor_ferry_selected.png"
       }
     }
   }
   ```
   *(Replace the 2-point stubs above with smooth intermediate coordinates matching your drawn route overlays!)*
2. `world_props_layout_coast.json` — matching `app/src/main/assets/data/world_props_layout.json` schema, defining exact `(x, y, z)` coordinates for:
   - `scene_saltmarsh_flats_320x240`: `crab_pot_armed.png` (`state: "armed"`) and `crab_pot_caught.png` (`state: "caught"`).
   - `scene_tidewater_wharf_320x240`: `silas_boat.png` (`group: "trader"`, `state: "present"`, referencing the existing boat sprite dimensions).

### C. 8 Location Scenes (`handoff/map2_tidewater/runtime/scenes/` — `320x240` PNG)
1. `scene_town_hall_320x240.png` — Rustic Pacific Northwest timber Town Hall (*Balai Desa*), front porch, wooden civic notice board, flagpole, town clock, coastal pines & rail-crossing marker.
2. `scene_harbor_lounge_320x240.png` — Cozy weathered wooden coastal parlor & mini-casino (*Driftwood Lounge*), glowing hanging brass lanterns, painted signboard with cards/wheel motif, wooden harbor boardwalk deck.
3. `scene_tidewater_wharf_320x240.png` — Wooden harbor wharf & fish market stalls, stacked fish crates, mooring pilings, moored skiffs, cozy outpost cabin on the left.
4. `scene_saltmarsh_flats_320x240.png` — Wide tidal saltmarsh flats, reflective shallow tide pools, coastal reeds, wooden salt-drying trays, misty bay horizon.
5. `scene_barnacle_cove_320x240.png` — Rocky coastal cove at **Low Tide**: exposed rusted timber shipwreck barge resting on wet sand & tide pools.
6. `scene_barnacle_cove_high_tide_320x240.png` — Exact same framing as above, at **High Tide**: choppy seawater submerging the lower shipwreck hull & tide pools.
7. `scene_cape_beacon_320x240.png` — Dramatic coastal cliff with weathered white-and-red lighthouse (unlit/dark lantern room), keeper cottage, ocean surf below.
8. `scene_cape_beacon_lit_320x240.png` — Exact same framing as above, **Restored & Lit**: glowing warm golden beacon light beam shining out over the sea.

### D. Night Lighting & World Props
- `handoff/map2_tidewater/runtime/lighting/overlay_lounge_lights_320x240.png` (`320x240` transparent PNG with warm evening lantern/window glow for Driftwood Lounge, matching `overlay_market_lights_320x240.png`).
- `handoff/map2_tidewater/runtime/world_props/crab_pot_armed.png` (`32x32` or `40x32` lineless PNG, binary alpha).
- `handoff/map2_tidewater/runtime/world_props/crab_pot_caught.png` (`32x32` or `40x32` lineless PNG, binary alpha, showing trap buoy bobbing with crab inside).

### E. 14 New Inventory Item Sprites (`handoff/map2_tidewater/runtime/items/` — `32x32` PNG, LINELESS!)
Exact filenames (MUST match `displayName` convention 1:1):
1. `item_sea_salt_32.png` (`Sea Salt`) — burlap pouch / wooden dish of coarse white crystalline sea salt
2. `item_kelp_bundle_32.png` (`Kelp Bundle`) — tied bundle of wet olive-green coastal kelp
3. `item_razor_clam_32.png` (`Razor Clam`) — elongated warm amber-tan Pacific razor clams
4. `item_rock_crab_32.png` (`Rock Crab`) — natural terracotta-red Dungeness/rock crab
5. `item_pacific_salmon_32.png` (`Pacific Salmon`) — silver-blue coastal salmon with subtle rosy flank
6. `item_marine_brass_32.png` (`Marine Brass`) — salvaged tarnished brass valve/ship fittings
7. `item_sailcloth_32.png` (`Sailcloth`) — folded roll of weathered heavy cream canvas sailcloth
8. `item_lighthouse_lens_32.png` (`Lighthouse Lens`) — gleaming Fresnel glass prism lens in brass mount
9. `item_salted_salmon_32.png` (`Salted Salmon`) — salt-cured pink salmon fillets tied with twine
10. `item_crab_chowder_32.png` (`Crab Chowder`) — steaming ceramic bowl of creamy crab chowder with herbs
11. `item_harbor_coffee_32.png` (`Harbor Coffee`) — steaming enamel camp mug of dark coffee
12. `item_crab_pot_32.png` (`Crab Pot`) — rustic wire-mesh & wood buoy crab trap
13. `item_storm_parka_32.png` (`Storm Parka`) — heavy waterproof navy/teal hooded coastal parka
14. `item_lucky_token_32.png` (`Lucky Token`) — embossed gold/brass parlor coin with star/anchor relief

### F. 9 New NPC Portraits (`handoff/map2_tidewater/runtime/portraits/` — `96x112` PNG)
3 expressions (`neutral`, `guarded`, `relieved`) per NPC, matching Map 1 painterly portrait framing:
- `portrait_arthur_neutral_96x112.png`, `portrait_arthur_guarded_96x112.png`, `portrait_arthur_relieved_96x112.png` — **Arthur Vance** (kindly older Town Hall Mayor: wool vest, spectacles, salt-and-pepper beard)
- `portrait_nora_neutral_96x112.png`, `portrait_nora_guarded_96x112.png`, `portrait_nora_relieved_96x112.png` — **Nora Sato** (dependable Harbormaster at Tidewater Wharf: knit beanie, waxed deck jacket, clipboard)
- `portrait_sal_neutral_96x112.png`, `portrait_sal_guarded_96x112.png`, `portrait_sal_relieved_96x112.png` — **Sal "Lucky" Kowalski** (charismatic Driftwood Lounge host/dealer: rolled shirtsleeves, suspenders, warm grin)

### G. 3 Regional Event Markers (`handoff/map2_tidewater/runtime/events/` — `32x32` PNG)
- `marker_low_tide_32.png`
- `marker_poker_night_32.png`
- `marker_harbor_fair_32.png`

### H. Mini-Casino Game Assets (`handoff/map2_tidewater/runtime/minigames/` — binary alpha PNGs)
1. Playing Cards (for **Blackjack 21** & **Mini Poker**):
   - `mg_card_back_32x44.png` (`32x44` — rustic slate-blue `#283844` & amber `#FFCA58` maritime pattern card back)
   - `mg_card_front_blank_32x44.png` (`32x44` — clean cream `#F1F5F6` playing card face with subtle 1px inner trim; ranks & suits are composited dynamically in Kotlin)
   - 4 Suit icons (`16x16`, flat crisp pixel glyphs, binary alpha):
     - `ic_suit_spade_16.png` (`#17232F`)
     - `ic_suit_club_16.png` (`#17232F`)
     - `ic_suit_heart_16.png` (`#D94B4B`)
     - `ic_suit_diamond_16.png` (`#D94B4B`)
2. **Roulette**:
   - `mg_roulette_wheel_128.png` (`128x128` transparent exterior, exact center `(64, 64)`, rustic dark wood outer rim, brass center turret, clean alternating red/black pockets + 1 green `0` pocket — designed for smooth Canvas rotation)
   - `mg_roulette_ball_12.png` (`12x12` crisp ivory ball)
3. **Harbor Dice** (`24x24` × 6 faces, cream/ivory dice with crisp dark pips):
   - `mg_dice_1_24.png`, `mg_dice_2_24.png`, `mg_dice_3_24.png`, `mg_dice_4_24.png`, `mg_dice_5_24.png`, `mg_dice_6_24.png`

### I. 8 New Flat HUD/UI Micro-Icons (`handoff/map2_tidewater/runtime/ui/` — `24x24` PNG, **0% DARK OUTLINE!**)
- `ic_town_hall_24.png`
- `ic_cards_24.png`
- `ic_roulette_24.png`
- `ic_dice_24.png`
- `ic_chip_24.png`
- `ic_anchor_24.png`
- `ic_tide_low_24.png`
- `ic_tide_high_24.png`

### J. Audio Assets (`handoff/map2_tidewater/runtime/audio/` — valid non-empty OGG Vorbis)
- 6 location ambients (~45–70 KB each):
  - `amb_town_hall.ogg`
  - `amb_harbor_lounge.ogg`
  - `amb_tidewater_wharf.ogg`
  - `amb_saltmarsh_flats.ogg`
  - `amb_barnacle_cove.ogg`
  - `amb_cape_beacon.ogg`
- 5 parlor/casino SFX (~3–8 KB each):
  - `sfx_card_deal.ogg`
  - `sfx_chip_clink.ogg`
  - `sfx_roulette_spin.ogg`
  - `sfx_dice_roll.ogg`
  - `sfx_jackpot.ogg`
- 1 warm cozy coastal parlor BGM (~350–600 KB):
  - `bgm_harbor_lounge.ogg`

---

## 5. Mandatory Visual Review Sheets & Automated Audit (`handoff/map2_tidewater/`)

Generate these review files so the reviewer can inspect quality before merging anything into `app/src/main/assets/`:

1. `previews/preview_map_with_pins.png` — composite of `coast_terrain_320.png` + all open routes + all 6 location pins + portal pin + node coordinate labels.
2. `previews/preview_items_sheet.png` — all 14 new `32x32` items scaled 3x over `#223240` side-by-side next to Map 1 references (`item_pine_planks_32.png`, `item_river_catfish_32.png`, `item_chanterelle_32.png`).
3. `previews/preview_casino_sheet.png` — all mini-casino assets (cards, 4 suits, roulette wheel, ball, 6 dice) + all 8 `ic_*_24.png` icons over `#223240`.
4. `previews/preview_scenes_grid.png` — 2x4 contact sheet of all 8 `320x240` scenes.
5. `previews/preview_portraits_grid.png` — 3x3 contact sheet of all 9 NPC portraits.
6. `AUDIT_REPORT.txt` — automated Python verification checking EVERY file:
   - Exact pixel dimensions
   - Strict binary alpha (`0` or `255`) on sprites, icons, pins, cards, suits, dice
   - Outline audit on every `item_*_32.png`: `edgeDarkPct < 60%` and `avgEdgeLum > 50` (PASS/FAIL per file)
   - Outline audit on every `ic_*_24.png`: `edgeDarkPct == 0%` (PASS/FAIL per file)
   - All `map_coast.json` nodes, routes, and portal within `[0..319]` and referenced PNGs present
   - Every `.ogg` file non-empty and starts with valid `OggS` magic bytes
   - Total size of `handoff/map2_tidewater/runtime/` in MB (`<= 6.0 MB`)
7. `HANDOFF_MANIFEST.json` — JSON inventory of every file (`path`, `width`, `height`, `bytes`, `sha256`).

---

## 6. Final Delivery Check (Before Concluding)
1. Confirm `AUDIT_REPORT.txt` reports **0 FAIL** across all checks.
2. Confirm `git status` shows **ZERO** changes outside `handoff/map2_tidewater/`.
3. Push branch `assets/map2-tidewater` (or deliver `handoff/map2_tidewater/`) and report the summary of `AUDIT_REPORT.txt`.
