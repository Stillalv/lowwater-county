# Lowwater County — Content Catalog Guide

Lowwater County stores static gameplay metadata (items, recipes, and Rail Yard crate loot tables) as Git-tracked JSON under `app/src/main/content/`. At build time, Gradle validates every file strictly and generates deterministic typed Kotlin (`GeneratedContentCatalog.kt`) into `app/build/generated/source/content/main/kotlin/`.

## Architecture Overview
- **Single source of truth (Git JSON)**:
  - `app/src/main/content/manifest.json` — `formatVersion` (catalog schema), `contentVersion` (balance/content revision), file references, and historical item ID aliases.
  - `app/src/main/content/items.json` — All item definitions (`id`, `enumName`, `rngOrdinal`, weights in half-lb integers, stack sizes, buy/sell prices, recovery stats, equipment slot bonuses, blueprint links, sprite asset paths).
  - `app/src/main/content/recipes.json` — All 4 recipe groups (`COOK`, `SMELT`, `WORKBENCH_GEAR`, `CRAFT_TOOL`) with ordered ingredient lists and locked `rngOrdinal`.
  - `app/src/main/content/loot_tables.json` — Weighted loot tables (`rail_yard_ordinary_spot`, weights summing to `100`, spot evaluation scores, and EN/ID clue labels).
- **Build-time validation & generation (`buildSrc/src/main/kotlin/ContentCatalogTasks.kt`)**:
  - `:app:validateContent` — Strict RFC-8259 JSON parser (rejects duplicate keys, unknown fields, type mismatches, negative prices/weights, `maxStack < 1`, non-positive ingredient/output quantities, broken item references, missing sprite files under `app/src/main/assets/`, bidirectional blueprint↔tool mismatches, and invalid loot weights).
  - `:app:generateContent` — Generates deterministic Kotlin code with zero timestamps or host paths, wired before all Kotlin compile, unit test, lint, and APK build tasks.
  - Raw JSON under `app/src/main/content/` is **never packaged** into the APK (zero runtime JSON parsing overhead).
- **Player saves (`lowwater_county.db`)**:
  - Unchanged SQLite schema (`profile_state` + `action_log`, 3 save slots).
  - Saves store permanent string IDs only (`item.id`, `facility.id`, etc.) — never enum ordinals or display names.
  - Unknown explicit IDs in `pack`, `stash`, `equipped*`, or `facilityLevels` fail safely as `SaveLoadResult.MigrationFailed` without overwriting or resetting the slot.

## Common Editing Workflows

### 1. Edit an Item Price, Weight, or Recovery Stat
1. Open `app/src/main/content/items.json` and find the item by its stable `"id"` (never rename an already-released `"id"`).
2. Update `"sellPrice"`, `"buyPrice"` (use `null` when not purchasable/sellable), `"weightHalfLb"` (`1 = 0.5 lb`, `2 = 1.0 lb`), `"maxStack"`, or recovery integers.
3. Bump `"contentVersion"` in `app/src/main/content/manifest.json`.
4. Run validation & tests:
   ```powershell
   gradle :app:validateContent :app:generateContent :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
   ```

### 2. Edit or Add a Recipe
1. Open `app/src/main/content/recipes.json`.
2. Edit `"ingredients"` (order is preserved directly in UI), `"outputQty"`, `"cashCost"`, `"minutes"`, or `"requiredFacilityLevel"`.
3. If adding a brand-new recipe constant, also add its matching enum entry in `Models.kt` (`CookRecipeId`, `SmeltRecipeId`, `WorkbenchGearRecipe`, or `CraftToolRecipe`) with its permanent `"id"`.

### 3. Edit Rail Yard Crate Loot Weights
1. Open `app/src/main/content/loot_tables.json` and locate `"id": "rail_yard_ordinary_spot"`.
2. Adjust `"weight"` values so the sum across all entries equals exactly **`100`**, and update `"items"`, `"cash"`, `"spotScore"`, `"clueKey"`, `"clueEn"`, and `"clueId"`.

## Rollback Policy
- Reverting a catalog commit restores previous JSON numbers cleanly without touching `lowwater_county.db`.
- **Never delete or recycle an item ID that has shipped in a public release APK**: if an item is retired later, keep its ID in `items.json` (or map a documented historical rename in `manifest.json -> aliases.items`) so existing player saves always load cleanly.
