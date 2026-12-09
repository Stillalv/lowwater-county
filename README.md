# Lowwater County (Android Edition)

A home worth coming back to — solo offline survival RPG for Android 7.0+ (API 24–35), built in pure Kotlin + Android Views + Canvas + transactional SQLite with zero native libraries.

## Highlights (PRD 1.0 Complete)
- **One county, four locations**: Mercer Garage, Bell's Market, Slate Run Quarry, Lowwater Rail Yard — with nearest-neighbor 320×240 pixel art, garage upgrade overlays, north-up County Map canvas, and accessible selectable location list.
- **Three named residents with routines & memory**: June Mercer, Eli Reed, Mae Collins with daily schedules, active event relocations, authored US English dialogue (`assets/data/dialogue_en_us.json`), and remembered promises.
- **Three recurring local events**: Low Water (Day 1, every 3 days), Quarry Call (Day 2, every 3 days), Market Run (Day 3, every 3 days).
- **Five survival systems**: Expeditions, trading & drop box, base building (Garden Bed, Workbench, Irrigation Pump, Stash Shelves, Field Cart, County Footbridge), farming, mining, plus turn-based contested crate conflict and rescue with loss preview.
- **Offline transactional SQLite save**: Single profile with schema version tracking, pre-migration backup, and zero silent resets.
- **Signed GitHub Releases auto-updater**: Built-in **Check for updates** flow inside Settings (`vX.Y.Z` button in the top bar) verifying detached ECDSA-signed `update.json`, SHA-256 digest, exact byte size, package ID, strictly higher `versionCode`, and APK signing certificate before handing off to Android's `PackageInstaller`.

## Building & Publishing Releases via GitHub Actions
1. **CI (`Android CI`)**: Automatically runs JUnit tests (`GameSimulationTest` + `ManifestVerifierTest`), builds debug APK, runs Android Lint, and verifies zero `.so` libs & APK size budget on every push to `main`.
2. **Release (`Build & Publish Signed Release APK`)**:
   - Triggered automatically on pushing a version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`), **or**
   - Manually from the **Actions → Build & Publish Signed Release APK → Run workflow** button by supplying `version_name`, a strictly higher `version_code`, and `release_notes`!
   - Publishes `lowwater-universal.apk`, `update.json`, and `update.json.sig` directly to GitHub Releases so installed builds can self-update cleanly in-app.
