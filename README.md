# Lowwater County (Android Edition — v2.0.0 Valley Expansion)

A home worth coming back to — solo offline survival RPG for Android 7.0+ (API 24–35), built in pure Kotlin + Android Views + Canvas + transactional SQLite with zero native libraries.

## Highlights (v2.0.0 Valley Expansion)
- **Static Fixed-Frame 9-Slice Pixel UI & Bilingual Support**: Built with custom nearest-neighbor 9-slice pixel frames (`ui_frame_panel_48`, `ui_frame_dialog_48`, `ui_slot_*_48`), zero-scroll action docks, and an instant **Bahasa Indonesia / English (US)** toggle inside Tutorial and Settings.
- **Hunger System & 1-Tap Quick-Survival HUD**: Live Hunger %, dynamic weather badge, and 1-tap **Eat** and **Heal (Field Bandage)** buttons pinned directly on the static top HUD bar whenever you're hungry or injured.
- **Six Locations on Valley Map v2**: Mercer Garage, Bell's Market, Slate Run Quarry, Lowwater Rail Yard, **Pine Ridge Woods** (Chop Timber, Forage Wild Berries & Medicinal Herbs, Wire Snare trapping), and **Old Hydro Dam** (Turbine Salvage, Deep Fishing, and **Chapter 2 Finale: Restore Hydro Power**).
- **Cooking, Fishing & 5 Permanent 0 lb Gear Tools**: Build **Camp Stove**, **Rain Barrel**, and **Solar Lamp** at Mercer Garage; cook **Hot Camp Stew**, **Smoked Fish**, and **Field Bandages**; craft permanent 0 lb Gear (**Fishing Rod**, **Iron Hatchet**, **Oilskin Raincoat**, **Wire Snare**, **Brass Lantern**).
- **Four Residents with Quest Markers (`!` / `?`)**: June Mercer, Eli Reed, Mae Collins, and **Silas Boone** (wandering river trader with a 2-stage questline and Hydro Dam parts trades), plus a **Daily Market Contract Job Board** and 6 recurring events.
- **Grid Backpack, Stash & Gear**: 4-column stackable pixel-art slot grid with weight & slot limits, category filters, sorting, and seamless `schemaVersion 1 → 2` SQLite save migration with pre-migration backup.
- **Signed GitHub Releases Auto-Updater**: Built-in **Check for updates** inside Settings verifying detached ECDSA-signed `update.json`, SHA-256 digest, exact byte size, package ID, strictly higher `versionCode`, and APK signing certificate before handing off to Android's `PackageInstaller`.

## Building & Publishing Releases via GitHub Actions
1. **CI (`Android CI`)**: Runs all JUnit & Robolectric tests (`GameSimulationTest`, `InventoryAndObjectivesTest`, `ManifestVerifierTest`, `MainActivityUiTest`), builds debug APK, runs Android Lint, and verifies zero `.so` libs & APK size budget on every push to `main`.
2. **Release (`Build & Publish Signed Release APK`)**:
   - Triggered automatically on pushing a version tag (e.g., `git tag v2.0.0 && git push origin v2.0.0`), **or**
   - Manually from **Actions → Build & Publish Signed Release APK → Run workflow** with `version_name`, `version_code`, and `release_notes`.
   - Publishes `lowwater-universal.apk`, `update.json`, and `update.json.sig` directly to GitHub Releases so installed builds self-update cleanly in-app.
