package com.lowwatercounty.game.sim

object ObjectiveTracker {

    fun tutorialPages(): List<TutorialPage> = listOf(
        TutorialPage(
            stepNumber = 1,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_objective_24.png",
            title = L10n.t("Open-World Valley Sandbox", "Bebas Jelajah Lembah Lowwater"),
            body = L10n.t(
                "All 6 locations in Lowwater County are open from Day 1 — play in any order! Farm at Mercer Garage, chop & forage in Pine Ridge Woods, fish, cook, trade with residents, reopen the Footbridge, or restore Old Hydro Dam.",
                "Semua 6 lokasi di Lowwater County terbuka sejak Hari 1 — mainkan dengan urutan bebas! Bertani di Garasi, tebang & cari bahan di Hutan Pine Ridge, memancing, masak, berdagang dengan warga, buka Jembatan, atau hidupkan Listrik Bendungan."
            ),
            tip = L10n.t(
                "Tap Pin on any valley project in the Goals tab to track what YOU want on the top bar!",
                "Ketuk tombol Pin pada proyek mana pun di tab Misi untuk memantau target pilihanmu sendiri di bar atas!"
            )
        ),
        TutorialPage(
            stepNumber = 2,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_hunger_24.png",
            title = L10n.t("Hunger, Stamina & Quick Eat", "Lapar, Stamina & Tombol Makan Cepat"),
            body = L10n.t(
                "Working and walking drain Stamina and Hunger. When hungry, a glowing Eat button appears right on the top bar — tap it once to eat without opening menus!",
                "Bekerja & berjalan mengurangi Stamina dan Lapar. Saat lapar, tombol cepat Makan langsung muncul di bar atas — cukup 1 ketuk tanpa perlu scroll!"
            ),
            tip = L10n.t(
                "Build a Camp Stove at Garage to cook Catfish Tomato Stew (+75 Hunger) and Smoked Catfish.",
                "Bangun Kompor Kayu di garasi untuk masak Sup Lele Tomat (+75 Lapar) & Lele Asap."
            )
        ),
        TutorialPage(
            stepNumber = 3,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_pack_24.png",
            title = L10n.t("Grid Backpack, Stash & Gear", "Tas Kotak-Kotak, Gudang & Alat"),
            body = L10n.t(
                "Your Pack holds stackable item boxes with both Weight (lb) and Slot caps. Crafted tools (Willow Rod, Hatchet, Oilskin Coat, Snare, Lantern) are real Pack items — carry them to use their bonuses, or store them in Stash!",
                "Tas berisi kotak item stackable dengan batas Berat (lb) & Slot. Alat craft (Joran, Kapak, Jas Hujan, Jerat, Lentera) adalah item fisik Tas — bawa di Tas agar aktif dipakai, atau simpan di Gudang!"
            ),
            tip = L10n.t(
                "Unload materials at Mercer Garage for free — Garage builds pull from your Stash.",
                "Simpan bahan di Gudang Garasi gratis — proyek bangun memakai stok Gudang."
            )
        ),
        TutorialPage(
            stepNumber = 4,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_quest_new_24.png",
            title = L10n.t("NPC Mission Markers (! / ?)", "Penanda Misi NPC (! / ?)"),
            body = L10n.t(
                "Watch the mission icons on residents: [!] = New mission available, [?] amber = In progress, [?] green = Ready to turn in!",
                "Perhatikan ikon misi di dekat wajah warga: [!] = Misi baru, [?] kuning = Sedang berjalan, [?] hijau = Siap diserahkan!"
            ),
            tip = L10n.t(
                "First moves: 1) Listen to Radio, 2) Build Garden Bed, 3) Visit Rail Yard before noon for the Pump Bearing!",
                "Langkah awal: 1) Dengar Radio, 2) Bangun Kebun Sayur, 3) Pergi ke Rail Yard sebelum jam 12 siang ambil Bearing Pompa!"
            )
        )
    )

    val tutorialPages: List<TutorialPage>
        get() = tutorialPages()

    fun quickReferenceGuides(): List<Pair<String, String>> = listOf(
        L10n.t("Events, Weather & Tides", "Event, Cuaca & Pasang") to L10n.t(
            "• Valley: Day 1/4/7 Low Water (7–12) & Dam Surge (12–5); Day 2/5/8 Quarry Call (9–3) & Silas (1–6); Day 3/6/9 Market Run (8–4) & Storm Driftwood.\n" +
                "• Tidewater Coast: Day 1/4/7 Low Tide Surge (7–12 Cove); Day 2/5/8 Poker Night (6–11:30 PM Lounge, 12 rounds + bonus tokens); Day 3/6/9 Harbor Fair (9–5 Wharf, +20% seafood).\n" +
                "• Tide Cycle: Two 4-hour Low Tide windows daily (+1h shift/day). Barnacle Cove wreck opens ONLY at Low Tide; Brass Compass forecasts tomorrow's tides!",
            "• Lembah: Hari 1/4/7 Low Water (7–12) & Dam Surge (12–5); Hari 2/5/8 Quarry Call (9–3) & Silas (1–6); Hari 3/6/9 Market Run (8–4) & Badai Kayu.\n" +
                "• Pesisir Tidewater: Hari 1/4/7 Surut Besar (7–12 Teluk); Hari 2/5/8 Poker Night (18:00–23:30 Lounge, 12 ronde + koin bonus); Hari 3/6/9 Harbor Fair (9–5 Dermaga, +20% hasil laut).\n" +
                "• Siklus Pasang: Dua jendela Air Surut 4 jam per hari (geser +1 jam/hari). Bangkai kapal Teluk Teritip hanya buka saat Air Surut; Kompas Kuningan meramal pasang besok!"
        ),
        L10n.t("Residents & Civic Rank", "Warga & Peringkat Sipil") to L10n.t(
            "• Valley: June (Garage/Rail Yard), Eli (Quarry 7–5, Market 5–7), Mae (Market 8–6 / Quarry Call), Silas (Woods 7–12, Dam 12–5, Wharf 5–7 once Trestle opens, Market).\n" +
                "• Coast: Mayor Arthur Vance (Town Hall 8–6, Lounge evening — daily Civic Contracts raise Civic Rank Lv.1–5; Lv.2 awards Harbor Charter!), Harbormaster Nora Sato (Wharf 7–7, Lounge evening), Sal Kowalski (Driftwood Lounge).\n" +
                "• Civic Perks: Lv.2 Harbor Charter ($50/$100 High-Roller bets & $4 Barge), Lv.3 Seafarer Pack & Ferry, Lv.4 Motor Skiff, Lv.5 FREE Barge & +10% Civic pay.",
            "• Lembah: June (Garasi/Rail Yard), Eli (Quarry 7–5, Market 5–7), Mae (Market 8–6 / Quarry Call), Silas (Hutan 7–12, Bendungan 12–5, Dermaga 5–7 setelah Rel Selatan buka, Market).\n" +
                "• Pesisir: Wali Kota Arthur Vance (Balai Kota 8–6, Lounge malam — Kontrak Sipil menaikkan Peringkat Sipil Lv.1–5; Lv.2 dapat Piagam Pelabuhan!), Syahbandar Nora Sato (Dermaga 7–7, Lounge malam), Sal Kowalski (Driftwood Lounge).\n" +
                "• Bonus Sipil: Lv.2 Piagam Pelabuhan (High-Roller $50/$100 & Tongkang $4), Lv.3 Tas Pelaut & Feri, Lv.4 Perahu Motor, Lv.5 Tongkang GRATIS & +10% kontrak."
        ),
        L10n.t("Pack, Gear & Lounge", "Tas, Alat & Lounge") to L10n.t(
            "• Equipment Slots: Ride (Carts / Motor Skiff -35% Coast travel), Backpack (up to Seafarer Pack 44 lb / 20 slots), Hand (Rod/Hatchet/Bow/Lantern/Clam Rake/Salvage Wrench), Body (Raincoat / Hunter Vest / Storm Parka).\n" +
                "• Driftwood Lounge: Play 5 friendly tables (8 rounds/day, 12 on Poker Night) for 3h Good Spirits (-1⚡ work & +10% XP) & Lucky Tokens → redeem Brass Compass (8 Tkn)!\n" +
                "• Rescue: Safe return if 0 HP/stranded. Quest items (Bearing, Fuse, Lens, Charter), Lucky Tokens, Gear, Blueprints & Cash stay safe.",
            "• Slot Perlengkapan: Angkut (Gerobak / Perahu Motor -35% waktu Pesisir), Ransel (hingga Tas Pelaut 44 lb / 20 kotak), Tangan (Joran/Kapak/Busur/Lentera/Garukan/Kunci Laut), Badan (Jas Hujan / Rompi Kulit / Parka Badai).\n" +
                "• Driftwood Lounge: Main 5 meja permainan (8 ronde/hari, 12 saat Poker Night) demi Semangat 3 jam (-1⚡ kerja & +10% XP) & Koin Keberuntungan → tukar Kompas Kuningan (8 Koin)!\n" +
                "• Rescue: Pulang aman jika 0 HP/terjebak. Item quest (Bearing, Sekring, Lensa, Piagam), Koin Keberuntungan, Alat, Blueprint & Uang tetap aman."
        ),
        L10n.t("Survival, Smelt & Coast", "Survival, Tungku & Pesisir") to L10n.t(
            "• Valley: Smelter Kiln turns Iron Ore → Iron Bar & River Sand → Clear Glass; Hunting Bow hunts Deer & Boar in Woods.\n" +
                "• Tidewater Coast: Rebuild South Rail Trestle at Rail Yard to open 6 coastal maps! Sleep at Tidewater Wharf Outpost, ship loot home via River Barge, cook seafood at Harbor Smokehouse, and relight Cape Beacon (+15% seafood & Harbor Ferry!).",
            "• Lembah: Tungku Smelter lebur Bijih Besi → Besi Bar & Pasir → Kaca Bening; Busur untuk berburu Rusa & Babi di Hutan.\n" +
                "• Pesisir Tidewater: Bangun Jembatan Rel Selatan di Rail Yard untuk buka 6 lokasi pesisir! Tidur di Kabin Dermaga, kirim loot lewat Tongkang, masak hasil laut di Rumah Asap, dan nyalakan Mercusuar Cape Beacon (+15% hasil laut & Feri Pelabuhan!)."
        )
    )

    val quickReferenceGuides: List<Pair<String, String>>
        get() = quickReferenceGuides()

    fun hasPumpBearingOwned(state: GameState): Boolean =
        GameRules.isPumpRepaired(state) ||
            (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            ItemId.PUMP_BEARING in state.questStash

    fun hasTurbineFuseOwned(state: GameState): Boolean =
        GameRules.isDamPowered(state) ||
            state.damFuse >= 1 ||
            (state.pack[ItemId.TURBINE_FUSE] ?: 0) > 0 ||
            (state.stash[ItemId.TURBINE_FUSE] ?: 0) > 0 ||
            ItemId.TURBINE_FUSE in state.questStash

    fun hasLighthouseLensOwned(state: GameState): Boolean =
        GameRules.isCapeBeaconLit(state) ||
            state.beaconLens >= 1 ||
            (state.pack[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 ||
            (state.stash[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 ||
            ItemId.LIGHTHOUSE_LENS in state.questStash

    fun milestones(state: GameState): List<ObjectiveStep> {
        val radioDone = "tutorial.radio_heard" in state.flags
        val gardenBuilt = FacilityId.GARDEN_BED in state.facilities
        val harvested = state.harvestCount >= 1
        val hasBearing = hasPumpBearingOwned(state)
        val benchBuilt = FacilityId.WORKBENCH in state.facilities
        val pumpDone = GameRules.isPumpRepaired(state)
        val bridgeOpen = GameRules.isBridgeOpen(state)
        val cartBuilt = GameRules.hasPersonalCart(state)
        val stoveBuilt = FacilityId.CAMP_STOVE in state.facilities
        val smelterBuilt = FacilityId.SMELTER in state.facilities
        val rodCrafted = GameRules.hasToolAnywhere(state, ItemId.FISHING_ROD)
        val hasFuse = hasTurbineFuseOwned(state)
        val damPowered = GameRules.isDamPowered(state)

        val lumOwned = GameRules.totalOwnedStock(state, ItemId.LUMBER)
        val scrOwned = GameRules.totalOwnedStock(state, ItemId.SCRAP)
        val stnOwned = GameRules.totalOwnedStock(state, ItemId.STONE)

        val steps = mutableListOf<ObjectiveStep>()

        // === OPEN-WORLD VALLEY PROJECTS (tackle in any order!) ===
        steps.add(
            ObjectiveStep(
                id = "radio",
                title = L10n.t("Listen to the Workbench Radio", "Dengarkan Radio Garasi"),
                summary = L10n.t("Tune in at Mercer Garage for county alerts and weather.", "Dengarkan berita lembah & cuaca di Mercer Garage."),
                progressText = if (radioDone) L10n.t("Done", "Selesai") else "Mercer Garage",
                locationHint = LocationId.GARAGE,
                status = if (radioDone) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 1
            )
        )
        steps.add(
            ObjectiveStep(
                id = "garden_bed",
                title = L10n.t("Build the Garden Bed", "Bangun Kebun Sayur"),
                summary = L10n.t("Start growing food using your opening stash stock.", "Mulai bertani dengan stok awal di Gudang Garasi."),
                progressText = if (gardenBuilt) L10n.t("Built", "Terbangun") else "${L10n.itemShortTag(ItemId.LUMBER)} ${minOf(lumOwned, 2)}/2 · ${L10n.itemShortTag(ItemId.SCRAP)} ${minOf(scrOwned, 1)}/1 · $${minOf(state.cash, 5)}/$5",
                locationHint = LocationId.GARAGE,
                status = if (gardenBuilt) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 1
            )
        )
        val cropProgress = when {
            harvested -> L10n.t("Harvested (${state.harvestCount}×)", "Sudah panen (${state.harvestCount}×)")
            !gardenBuilt -> L10n.t("Requires Garden Bed first", "Bangun Kebun Sayur dulu")
            !state.garden.hasCrop -> L10n.t("Plant 1 Tomato Seeds (have ${GameRules.totalSeedsAtGarage(state)})", "Tanam 1 Bibit Tomat (punya ${GameRules.totalSeedsAtGarage(state)})")
            state.garden.growthTicks >= 2 -> L10n.t("Ripe! Harvest 3 Valley Tomatoes", "Siap panen! Ambil 3 Tomat")
            state.garden.wateredToday -> L10n.t("Watered (${state.garden.growthTicks}/2) — sleep to dawn", "Sudah disiram (${state.garden.growthTicks}/2) — tidur ke fajar")
            else -> L10n.t("Water plot (${state.garden.growthTicks}/2)", "Siram kebun (${state.garden.growthTicks}/2)")
        }
        steps.add(
            ObjectiveStep(
                id = "first_harvest",
                title = L10n.t("Harvest Your First Crop", "Panen Sayur Pertama"),
                summary = L10n.t("Plant seeds, water across 2 dawns, harvest 3 Produce.", "Tanam bibit, siram 2 kali fajar, lalu panen 3 hasil."),
                progressText = cropProgress,
                locationHint = LocationId.GARAGE,
                status = when {
                    harvested -> ObjectiveStatus.COMPLETED
                    gardenBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 1
            )
        )
        val bearingInStash = ItemId.PUMP_BEARING in state.questStash || (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0
        val bearingProgress = when {
            pumpDone -> L10n.t("Installed in Pump", "Terpasang di Pompa")
            bearingInStash -> L10n.t("Stored in Garage Stash", "Tersimpan di Gudang Garasi")
            hasBearing -> L10n.t("In Pack — unload at Mercer Garage", "Di Tas — simpan ke Gudang Garasi")
            GameRules.isLowWaterOpen(state) -> L10n.t("Low Water OPEN! Boxcar closes at 12:00 PM", "Low Water BUKA! Gerbong tutup jam 12:00")
            else -> L10n.t("Next Low Water at Rail Yard, or buy at Market ($12)", "Tunggu Low Water di Rail Yard, atau beli di Market ($12)")
        }
        steps.add(
            ObjectiveStep(
                id = "pump_bearing",
                title = L10n.t("Obtain a Pump Bearing", "Dapatkan Bearing Pompa"),
                summary = L10n.t("Search Rail Yard Blue Boxcar during Low Water (7–12) or buy at Market ($12).", "Cari di Gerbong Biru Rail Yard saat Low Water (7–12) atau beli di Market ($12)."),
                progressText = bearingProgress,
                locationHint = if (GameRules.isLowWaterOpen(state)) LocationId.RAIL_YARD else LocationId.MARKET,
                status = if (hasBearing) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 1
            )
        )
        steps.add(
            ObjectiveStep(
                id = "workbench",
                title = L10n.t("Build the Workbench", "Meja Kerja"),
                summary = L10n.t("Unlocks Pump Repair, Field Cart, and all 5 Craftable Gear tools.", "Buka perbaikan Pompa, Gerobak & 5 Alat Crafting."),
                progressText = if (benchBuilt) L10n.t("Built", "Terbangun") else "${L10n.itemShortTag(ItemId.LUMBER)} ${minOf(lumOwned, 4)}/4 · ${L10n.itemShortTag(ItemId.SCRAP)} ${minOf(scrOwned, 4)}/4 · $${minOf(state.cash, 10)}/$10",
                locationHint = if (lumOwned >= 4 && scrOwned >= 4 && state.cash >= 10) LocationId.GARAGE else LocationId.QUARRY,
                status = if (benchBuilt) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 1
            )
        )
        steps.add(
            ObjectiveStep(
                id = "irrigation_pump",
                title = L10n.t("Repair the Irrigation Pump", "Perbaiki Pompa Irigasi"),
                summary = L10n.t("Auto-waters your Garden Bed every dawn.", "Menyiram kebun sayur otomatis setiap pagi."),
                progressText = when {
                    pumpDone -> L10n.t("Restored", "Selesai")
                    !benchBuilt -> L10n.t("Requires Workbench first", "Bangun Meja Kerja dulu")
                    else -> "Bearing ${if (hasBearing) 1 else 0}/1 · ${L10n.itemName(ItemId.SCRAP)} ${minOf(scrOwned, 2)}/2 · $${minOf(state.cash, 8)}/$8"
                },
                locationHint = LocationId.GARAGE,
                status = when {
                    pumpDone -> ObjectiveStatus.COMPLETED
                    benchBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 1
            )
        )
        val bridgeUnlocked = pumpDone && harvested
        steps.add(
            ObjectiveStep(
                id = "county_footbridge",
                title = L10n.t("Rebuild County Footbridge", "Bangun Jembatan Lembah"),
                summary = L10n.t("Contribute batches at Bell's Market to open the 15-min Market ↔ Rail Yard shortcut.", "Setor bahan bertahap di Bell's Market untuk buka jalan pintas 15 mnt."),
                progressText = when {
                    bridgeOpen -> L10n.t("Open! Shortcut active", "Terbuka! Jalan pintas aktif")
                    !bridgeUnlocked -> L10n.t("Needs Pump Repair & 1st Harvest", "Butuh Pompa & Panen Pertama")
                    GameRules.isFootbridgeReadyToBuild(state) -> L10n.t("Ready! Complete at Bell's Market", "Lengkap! Selesaikan di Bell's Market")
                    else -> "L:${state.footbridgeLumber}/16 S:${state.footbridgeStone}/10 Sc:${state.footbridgeScrap}/8 $${state.footbridgeCash}/$45"
                },
                locationHint = LocationId.MARKET,
                status = when {
                    bridgeOpen -> ObjectiveStatus.COMPLETED
                    bridgeUnlocked -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 1
            )
        )

        // === ADDITIONAL VALLEY ACTIVITIES & PROJECTS ===
        steps.add(
            ObjectiveStep(
                id = "camp_stove",
                title = L10n.t("Camp Stove", "Kompor Kayu"),
                summary = L10n.t("Cook Catfish Tomato Stew (+75 Hunger) & Smoked Catfish at Mercer Garage.", "Masak Sup Lele Tomat (+75 Lapar) & Lele Asap di Mercer Garage."),
                progressText = if (stoveBuilt) L10n.t("Built", "Terbangun") else "${L10n.itemShortTag(ItemId.STONE)} ${minOf(stnOwned, 2)}/2 · ${L10n.itemShortTag(ItemId.SCRAP)} ${minOf(scrOwned, 3)}/3 · $${minOf(state.cash, 10)}/$10",
                locationHint = LocationId.GARAGE,
                status = if (stoveBuilt) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 2
            )
        )
        steps.add(
            ObjectiveStep(
                id = "fishing_rod",
                title = L10n.t("Craft Fishing Rod", "Buat Joran Pancing"),
                summary = L10n.t("Learn Blueprint & craft Willow Fishing Rod at Workbench, carry in Pack to catch River Catfish.", "Pelajari Blueprint & buat Joran Pancing di Meja Kerja, bawa di Tas untuk memancing Lele Sungai."),
                progressText = if (rodCrafted) L10n.t("Owned (carry in Pack)", "Dimiliki (bawa di Tas)") else if (!benchBuilt) L10n.t("Needs Workbench", "Butuh Meja Kerja") else "2 Papan · 2 Rongsok · $5",
                locationHint = LocationId.GARAGE,
                status = when {
                    rodCrafted -> ObjectiveStatus.COMPLETED
                    benchBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 2
            )
        )
        steps.add(
            ObjectiveStep(
                id = "silas_quest",
                title = L10n.t("Trade with Silas Boone", "Misi Pedagang Silas"),
                summary = L10n.t("Meet Silas Boone (Woods/Dam/Market) and deliver 2 River Catfish & 2 Wild Yarrow for Dam parts.", "Temui Silas Boone (Hutan/Bendungan/Market) & antarkan 2 Lele Sungai + 2 Daun Yarrow untuk komponen Bendungan."),
                progressText = when (state.silasQuestStage) {
                    0 -> L10n.t("Find Silas at ${L10n.shortLocName(GameRules.npcLocation(state, NpcId.SILAS))}", "Temui Silas di ${L10n.shortLocName(GameRules.npcLocation(state, NpcId.SILAS))}")
                    1 -> L10n.t("Bring 2 Catfish (${state.pack[ItemId.FISH] ?: 0}/2)", "Bawa 2 Lele Sungai (${state.pack[ItemId.FISH] ?: 0}/2)")
                    2 -> L10n.t("Bring 2 Yarrow (${state.pack[ItemId.HERBS] ?: 0}/2)", "Bawa 2 Daun Yarrow (${state.pack[ItemId.HERBS] ?: 0}/2)")
                    else -> L10n.t("Trusted River Partner!", "Rekanan Terpercaya!")
                },
                locationHint = GameRules.npcLocation(state, NpcId.SILAS),
                status = if (state.silasQuestStage >= 3) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 2
            )
        )
        steps.add(
            ObjectiveStep(
                id = "turbine_fuse",
                title = L10n.t("Find the Heavy Fuse", "Cari Sekring Turbin"),
                summary = L10n.t("Salvage Old Hydro Dam turbine bay (or buy spare from Silas for $25).", "Salvage ruang turbin Bendungan Tua (atau beli dari Silas $25)."),
                progressText = if (hasFuse) L10n.t("Obtained", "Sudah didapat") else L10n.t("Salvage at Old Hydro Dam", "Salvage di Bendungan Tua"),
                locationHint = LocationId.DAM,
                status = if (hasFuse) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 2
            )
        )
        steps.add(
            ObjectiveStep(
                id = "hydro_dam",
                title = L10n.t("Restore Old Hydro Dam Power", "Nyalakan Listrik Bendungan"),
                summary = L10n.t("Contribute Heavy Fuse, Copper, Batteries, Iron Bars, Scrap & $85 at Old Hydro Dam to power the valley!", "Setor Sekring, Tembaga, Baterai, Besi Bar, Rongsok & $85 di Bendungan Tua untuk menyalakan listrik lembah!"),
                progressText = when {
                    damPowered -> L10n.t("Valley Powered!", "Listrik Lembah Menyala!")
                    GameRules.isDamReadyToRestore(state) -> L10n.t("All parts ready! Flip breaker at Old Dam!", "Siap! Nyalakan turbin di Bendungan Tua!")
                    else -> "Fuse ${state.damFuse}/1 · Cu ${state.damCopper}/10 · Bat ${state.damBattery}/6 · Bar ${state.damIronBar}/6 · Sc ${state.damScrap}/12 · $${state.damCash}/$85"
                },
                locationHint = LocationId.DAM,
                status = if (damPowered) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                chapter = 2
            )
        )
        // === POST-DAM VALLEY RESTORATION PROJECTS ===
        if (damPowered) {
            for (proj in listOf(FacilityId.VALLEY_CLINIC, FacilityId.RADIO_TOWER, FacilityId.MERCER_PICKUP)) {
                val done = proj in state.facilities
                val cashReq = GameRules.effectiveBuildCashCost(state, proj.cashCost)
                val matSummary = proj.materials.entries.joinToString(" · ") { (it, req) ->
                    "${L10n.itemShortTag(it)} ${minOf(GameRules.totalOwnedStock(state, it), req)}/$req"
                } + " · $${minOf(state.cash, cashReq)}/$$cashReq"
                steps.add(
                    ObjectiveStep(
                        id = proj.id,
                        title = L10n.facilityName(proj),
                        summary = L10n.facilityEffect(proj),
                        progressText = if (done) L10n.t("Restored!", "Selesai Direstorasi!") else matSummary,
                        locationHint = LocationId.DAM,
                        status = if (done) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE,
                        chapter = 3
                    )
                )
            }
        }
        // === TIDEWATER COAST OPEN-WORLD PROJECTS ===
        val trestleUnlocked = GameRules.isTrestleUnlocked(state)
        val trestleOpen = GameRules.isTrestleOpen(state)
        val hasCharter = GameRules.hasHarborCharter(state)
        val smokeBuilt = FacilityId.HARBOR_SMOKEHOUSE in state.facilities
        val dockBuilt = FacilityId.SKIFF_REPAIR_DOCK in state.facilities
        val outpostDone = smokeBuilt && dockBuilt
        val hasLens = hasLighthouseLensOwned(state)
        val beaconLit = GameRules.isCapeBeaconLit(state)
        val hasCompass = GameRules.hasToolAnywhere(state, ItemId.BRASS_COMPASS)

        steps.add(
            ObjectiveStep(
                id = "south_rail_trestle",
                title = L10n.t("Rebuild South Rail Trestle", "Bangun Jembatan Rel Selatan"),
                summary = L10n.t(
                    "Contribute Planks, Iron Bars, Scrap & $60 at Lowwater Rail Yard to open Tidewater Coast!",
                    "Setor Papan, Besi Bar, Rongsok & $60 di Rail Yard untuk membuka Pesisir Tidewater!"
                ),
                progressText = when {
                    trestleOpen -> L10n.t("Open! Tidewater Coast unlocked", "Terbuka! Pesisir Tidewater aktif")
                    !trestleUnlocked -> L10n.t("Unlocks after Footbridge or Hydro Dam", "Terbuka setelah Jembatan atau Bendungan")
                    GameRules.isTrestleReadyToComplete(state) -> L10n.t("Ready! Complete at Lowwater Rail Yard", "Lengkap! Selesaikan di Rail Yard")
                    else -> "P:${state.trestleLumber}/10 · Bar:${state.trestleIronBar}/6 · Sc:${state.trestleScrap}/6 · $${state.trestleCash}/$60"
                },
                locationHint = LocationId.RAIL_YARD,
                status = when {
                    trestleOpen -> ObjectiveStatus.COMPLETED
                    trestleUnlocked -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        steps.add(
            ObjectiveStep(
                id = "civic_rank_2",
                title = L10n.t("Earn Harbor Charter (Civic Rank 2)", "Raih Piagam Pelabuhan (Sipil Lv.2)"),
                summary = L10n.t(
                    "Complete cross-region Civic Contracts at Tidewater Town Hall for Civic Rank 2, High-Roller tables & $4 Barge!",
                    "Selesaikan Kontrak Sipil di Balai Kota Tidewater untuk Peringkat Sipil Lv.2, High-Roller & Tongkang $4!"
                ),
                progressText = when {
                    hasCharter -> L10n.t("Harbor Charter Earned (CR Lv.${state.civicRank})", "Piagam Pelabuhan Diraih (Sipil Lv.${state.civicRank})")
                    !trestleOpen -> L10n.t("Open South Rail Trestle first", "Buka Jembatan Rel Selatan dulu")
                    else -> "CR Lv.${state.civicRank} · ${state.civicXp}/100 XP"
                },
                locationHint = LocationId.TOWN_HALL,
                status = when {
                    hasCharter -> ObjectiveStatus.COMPLETED
                    trestleOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        steps.add(
            ObjectiveStep(
                id = "coast_outpost",
                title = L10n.t("Build Tidewater Outpost", "Bangun Pos Dermaga Tidewater"),
                summary = L10n.t(
                    "Build Harbor Smokehouse & Skiff Repair Dock at Tidewater Wharf for coastal seafood cooking & ocean gear.",
                    "Bangun Rumah Asap & Galangan Perahu di Dermaga Tidewater untuk masak hasil laut & alat pesisir."
                ),
                progressText = when {
                    outpostDone -> L10n.t("Smokehouse & Skiff Dock Built!", "Rumah Asap & Galangan Terbangun!")
                    !trestleOpen -> L10n.t("Open South Rail Trestle first", "Buka Jembatan Rel Selatan dulu")
                    else -> "${L10n.t("Smokehouse", "Rumah Asap")}: ${if (smokeBuilt) "✓" else "☐"} · ${L10n.t("Skiff Dock", "Galangan")}: ${if (dockBuilt) "✓" else "☐"}"
                },
                locationHint = LocationId.TIDEWATER_WHARF,
                status = when {
                    outpostDone -> ObjectiveStatus.COMPLETED
                    trestleOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        steps.add(
            ObjectiveStep(
                id = "lighthouse_lens",
                title = L10n.t("Salvage Lighthouse Lens", "Ambil Lensa Mercusuar"),
                summary = L10n.t(
                    "Salvage the Barnacle Cove shipwreck during Low Tide to recover the Fresnel Lighthouse Lens.",
                    "Salvage bangkai kapal Teluk Teritip saat Air Surut untuk mengambil Lensa Mercusuar."
                ),
                progressText = when {
                    beaconLit -> L10n.t("Installed in Cape Beacon", "Terpasang di Cape Beacon")
                    hasLens -> L10n.t("Recovered! Bring to Cape Beacon", "Didapat! Bawa ke Cape Beacon")
                    !trestleOpen -> L10n.t("Open South Rail Trestle first", "Buka Jembatan Rel Selatan dulu")
                    GameRules.isLowTide(state) -> L10n.t("Low Tide NOW! Salvage Barnacle Cove", "Air Surut SEKARANG! Salvage Teluk Teritip")
                    else -> L10n.t("High Tide — wait for Low Tide window", "Air Pasang — tunggu jadwal Air Surut")
                },
                locationHint = LocationId.BARNACLE_COVE,
                status = when {
                    hasLens -> ObjectiveStatus.COMPLETED
                    trestleOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        steps.add(
            ObjectiveStep(
                id = "cape_beacon",
                title = L10n.t("Restore Cape Beacon Lighthouse", "Nyalakan Mercusuar Cape Beacon"),
                summary = L10n.t(
                    "Contribute Lens, Brass, Glass, Batteries, Sailcloth & $180 at Cape Beacon to open Harbor Ferry & +15% seafood!",
                    "Setor Lensa, Kuningan, Kaca, Baterai, Kain Layar & $180 di Cape Beacon untuk buka Feri & +15% hasil laut!"
                ),
                progressText = when {
                    beaconLit -> L10n.t("Lit! Harbor Ferry & +15% seafood active", "Menyala! Feri & +15% hasil laut aktif")
                    !trestleOpen -> L10n.t("Open South Rail Trestle first", "Buka Jembatan Rel Selatan dulu")
                    GameRules.isCapeBeaconReadyToRestore(state) -> L10n.t("All parts staged! Light Cape Beacon!", "Lengkap! Nyalakan Mercusuar sekarang!")
                    else -> "Lens ${state.beaconLens}/1 · Brass ${state.beaconBrass}/8 · Glass ${state.beaconGlass}/8 · Bat ${state.beaconBattery}/6 · Sail ${state.beaconSailcloth}/6 · $${state.beaconCash}/$180"
                },
                locationHint = LocationId.CAPE_BEACON,
                status = when {
                    beaconLit -> ObjectiveStatus.COMPLETED
                    trestleOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        steps.add(
            ObjectiveStep(
                id = "brass_compass",
                title = L10n.t("Win Brass Compass at Driftwood Lounge", "Raih Kompas Kuningan di Lounge"),
                summary = L10n.t(
                    "Earn 8 Lucky Tokens at Driftwood Lounge and redeem Brass Compass for tomorrow's tide forecast & fishing luck!",
                    "Kumpulkan 8 Koin Keberuntungan di Driftwood Lounge lalu tukar Kompas Kuningan untuk ramalan pasang & hoki mancing!"
                ),
                progressText = when {
                    hasCompass -> L10n.t("Brass Compass Owned!", "Kompas Kuningan Dimiliki!")
                    !trestleOpen -> L10n.t("Open South Rail Trestle first", "Buka Jembatan Rel Selatan dulu")
                    else -> "${GameRules.totalOwnedStock(state, ItemId.LUCKY_TOKEN)}/8 ${L10n.t("Lucky Tokens", "Koin Keberuntungan")}"
                },
                locationHint = LocationId.HARBOR_LOUNGE,
                status = when {
                    hasCompass -> ObjectiveStatus.COMPLETED
                    trestleOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                },
                chapter = 3
            )
        )
        if (!smelterBuilt) {
            val sandOwned = GameRules.totalOwnedStock(state, ItemId.RIVER_SAND)
            steps.add(
                ObjectiveStep(
                    id = "smelter_kiln",
                    title = L10n.t("Build Smelter Kiln", "Bangun Tungku Smelter"),
                    summary = L10n.t("Smelt Quarry Iron Ore → Iron Bar & River Sand → Clear Glass for Lv.2–3 upgrades!", "Lebur Bijih Besi Quarry → Batangan Besi & Pasir → Kaca Bening untuk upgrade Lv.2–3!"),
                    progressText = "${L10n.itemShortTag(ItemId.STONE)} ${minOf(stnOwned, 3)}/3 · ${L10n.itemShortTag(ItemId.RIVER_SAND)} ${minOf(sandOwned, 2)}/2 · ${L10n.itemShortTag(ItemId.LUMBER)} ${minOf(lumOwned, 2)}/2 · $${minOf(state.cash, 12)}/$12",
                    locationHint = LocationId.GARAGE,
                    status = ObjectiveStatus.ACTIVE,
                    chapter = 2
                )
            )
        }
        if (!cartBuilt) {
            val ironOwned = GameRules.totalOwnedStock(state, ItemId.IRON_BAR)
            steps.add(
                ObjectiveStep(
                    id = "field_cart",
                    title = L10n.t("Craft & Equip Hand Cart", "Craft & Pasang Gerobak Kayu"),
                    summary = L10n.t("Craft Wooden Hand Cart at Workbench Lv.2 & equip in Ride slot (+12 lb & +4 slots).", "Craft Gerobak Kayu di Meja Lv.2 & pasang di slot Ride (+12 lb & +4 kotak)."),
                    progressText = "${L10n.itemShortTag(ItemId.LUMBER)} ${minOf(lumOwned, 6)}/6 · ${L10n.itemShortTag(ItemId.IRON_BAR)} ${minOf(ironOwned, 2)}/2 · ${L10n.itemShortTag(ItemId.SCRAP)} ${minOf(scrOwned, 3)}/3 · $${minOf(state.cash, 18)}/$18",
                    locationHint = LocationId.GARAGE,
                    status = if (GameRules.facilityLevel(state, FacilityId.WORKBENCH) >= 2) ObjectiveStatus.ACTIVE else ObjectiveStatus.LOCKED,
                    chapter = 1
                )
            )
        }
        return steps
    }

    fun currentObjective(state: GameState, pinnedGoalId: String? = null): ObjectiveStep {
        val list = milestones(state)
        if (!pinnedGoalId.isNullOrBlank()) {
            list.firstOrNull { it.id == pinnedGoalId && it.status == ObjectiveStatus.ACTIVE }?.let { return it }
        }
        val radioDone = "tutorial.radio_heard" in state.flags
        if (radioDone && GameRules.isLowWaterOpen(state) && !hasPumpBearingOwned(state)) {
            val plan = GameRules.walkPlan(state, LocationId.RAIL_YARD)
            val finishMin = state.minuteOfDay + plan.totalMinutes + 15
            if (finishMin <= EventId.LOW_WATER.closeMinute) {
                list.firstOrNull { it.id == "pump_bearing" && it.status == ObjectiveStatus.ACTIVE }?.let { return it }
            }
        }
        return list.firstOrNull { it.status == ObjectiveStatus.ACTIVE } ?: list.last()
    }

    fun completedCount(state: GameState): Pair<Int, Int> {
        val list = milestones(state)
        return list.count { it.status == ObjectiveStatus.COMPLETED } to list.size
    }

    fun contextualHint(state: GameState): SmartHint {
        if (GameRules.needsRescue(state)) {
            return SmartHint(
                title = L10n.t("Stranded — Use Rescue", "Terjebak — Gunakan Rescue"),
                body = L10n.t(
                    "Health is 0 HP or stamina too low to walk home. Eat food if available, or tap Rescue to wake safely at Mercer Garage tomorrow.",
                    "HP habis atau stamina tidak cukup pulang. Makan makanan bila ada, atau tekan Rescue untuk pulang aman ke garasi besok pagi."
                ),
                actionCue = L10n.t("Tap Eat on top bar or Rescue below.", "Ketuk Makan di bar atas atau tombol Rescue."),
                targetLocation = LocationId.GARAGE,
                isUrgent = true
            )
        }
        if (state.pendingShareDecision) {
            return SmartHint(
                title = L10n.t("June's Boxcar Split", "Janji Bagi Hasil June"),
                body = L10n.t(
                    "Giving June 1 Scrap keeps your promise and raises her Trust to +1.",
                    "Berikan 1 Besi Tua ke June untuk menepati janji & menaikkan Trust +1."
                ),
                actionCue = L10n.t("Choose an option in the dialog.", "Pilih keputusan di kotak dialog."),
                targetLocation = LocationId.RAIL_YARD,
                isUrgent = true
            )
        }
        if (state.pendingConflict != null) {
            val insight = state.skills[SkillId.INSIGHT] ?: 1
            return SmartHint(
                title = L10n.t("Contested Salvage Crate", "Peti Diperebutkan"),
                body = if (insight >= 2) {
                    L10n.t(
                        "Your Insight Rank $insight resolves this peacefully via Talk with zero damage!",
                        "Insight Rank $insight membuatmu bisa menyelesaikan secara damai lewat Bicara tanpa luka!"
                    )
                } else {
                    L10n.t(
                        "Talk lets you trade 1 Ration, Brace halves damage to 5 HP, or Withdraw safely.",
                        "Bicara bisa tukar 1 Ransum, Bertahan kurangi luka jadi 5 HP, atau Mundur dengan aman."
                    )
                },
                actionCue = L10n.t("Pick an action in the encounter dialog.", "Pilih aksi di kotak encounter."),
                targetLocation = LocationId.RAIL_YARD,
                isUrgent = true
            )
        }
        if (GameRules.isThirsty(state)) {
            val drink = GameRules.bestDrinkableItem(state)
            return SmartHint(
                title = L10n.t("You're Thirsty (${state.water}%)", "Kamu Haus (${state.water}%)"),
                body = if (drink != null) {
                    L10n.t(
                        "Low water raises stamina costs (0% drains HP)! Tap Quick-Drink on the top bar for ${drink.displayName}.",
                        "Haus menambah biaya stamina (0% mengurangi HP)! Ketuk tombol cepat Minum di bar atas untuk ${L10n.itemName(drink)}."
                    )
                } else {
                    L10n.t(
                        "No drinks on hand! Buy Clean Water at Bell's Market ($3), brew Berry Juice at Camp Stove, or drink from your Rain Barrel.",
                        "Tidak ada minuman! Beli Air Bersih di Bell's Market ($3), buat Jus Beri di Kompor, atau minum dari Tong Air Hujan."
                    )
                },
                actionCue = if (drink != null) L10n.t("Tap Drink on top HUD bar!", "Ketuk tombol Minum di bar atas!") else L10n.t("Visit Bell's Market or Mercer Garage.", "Pergi ke Bell's Market atau Mercer Garage."),
                targetLocation = if (drink != null) null else LocationId.MARKET,
                isUrgent = true
            )
        }
        if (GameRules.isHungry(state)) {
            val food = GameRules.bestEdibleItem(state)
            return SmartHint(
                title = L10n.t("You're Hungry (${state.hunger}%)", "Kamu Lapar (${state.hunger}%)"),
                body = if (food != null) {
                    L10n.t(
                        "Low hunger increases stamina costs! Tap the glowing Eat button on the top bar to eat ${food.displayName}.",
                        "Lapar membuat stamina boros! Ketuk tombol cepat Makan di bar atas untuk makan ${L10n.itemName(food)}."
                    )
                } else {
                    L10n.t(
                        "You have no food on hand! Forage Wild Berries in Pine Ridge Woods, fish with a Rod, or buy Rations at Bell's Market.",
                        "Tidak ada makanan! Cari Beri di Hutan Pine Ridge, memancing ikan, atau beli Ransum di Bell's Market."
                    )
                },
                actionCue = if (food != null) L10n.t("Tap Eat on top HUD bar!", "Ketuk tombol Makan di bar atas!") else L10n.t("Visit Pine Ridge Woods or Bell's Market.", "Pergi ke Hutan Pine Ridge atau Bell's Market."),
                targetLocation = if (food != null) null else LocationId.WOODS,
                isUrgent = true
            )
        }
        if (GameRules.isPackOverCapacity(state)) {
            return SmartHint(
                title = L10n.t("Pack Over Limit", "Tas Melebihi Kapasitas"),
                body = L10n.t("Unload extra stock at Mercer Garage to pick up new items.", "Simpan barang ke Gudang Mercer Garage agar bisa mengambil item baru."),
                actionCue = L10n.t("Unload in Pack tab at Garage.", "Simpan di tab Tas saat di garasi."),
                targetLocation = LocationId.GARAGE,
                isUrgent = true
            )
        }
        if ("tutorial.radio_heard" !in state.flags) {
            return SmartHint(
                title = L10n.t("Start Here: Tune the Radio", "Mulai di Sini: Dengarkan Radio"),
                body = L10n.t(
                    "Check the radio for Day 1's Low Water alert, then build your Garden Bed from starting stock!",
                    "Cek radio untuk kabar Low Water Hari 1, lalu bangun Kebun Sayur dari stok awalmu!"
                ),
                actionCue = L10n.t("Tap Radio in the Area quick bar.", "Ketuk tombol Radio di layar utama."),
                targetLocation = LocationId.GARAGE
            )
        }
        if (GameRules.isLowWaterOpen(state) && !hasPumpBearingOwned(state)) {
            val plan = GameRules.walkPlan(state, LocationId.RAIL_YARD)
            if (state.minuteOfDay + plan.totalMinutes + 15 <= EventId.LOW_WATER.closeMinute) {
                return SmartHint(
                    title = L10n.t("Low Water Open — Grab Pump Bearing!", "Low Water Buka — Ambil Bearing Pompa!"),
                    body = L10n.t(
                        "The blue boxcar at Rail Yard is dry until 12:00 PM with a free Pump Bearing.",
                        "Gerbong biru di Rail Yard kering sampai jam 12:00 berisi Bearing Pompa gratis!"
                    ),
                    actionCue = L10n.t("Travel to Rail Yard and search the Blue Boxcar!", "Pergi ke Rail Yard lalu cari di Gerbong Biru!"),
                    targetLocation = LocationId.RAIL_YARD,
                    isUrgent = true
                )
            }
        }
        if (state.snareReady) {
            return SmartHint(
                title = L10n.t("Wire Snare Catch Ready!", "Jerat Hutan Ada Hasilnya!"),
                body = L10n.t("Your Pine Ridge Woods snare caught supplies overnight!", "Jerat Kawat di Hutan Pine Ridge berhasil menangkap persediaan!"),
                actionCue = L10n.t("Visit Pine Ridge Woods → Check Snare.", "Ke Hutan Pine Ridge → Periksa Jerat."),
                targetLocation = LocationId.WOODS
            )
        }
        if (state.crabPotReady) {
            return SmartHint(
                title = L10n.t("Crab Pot Catch Ready!", "Bubu Kepiting Ada Hasilnya!"),
                body = L10n.t("Your Saltmarsh Flats crab pot caught coastal shellfish overnight!", "Bubu Kepiting di Rawa Garam menangkap hasil laut semalam!"),
                actionCue = L10n.t("Visit Saltmarsh Flats → Haul Crab Pot.", "Ke Rawa Garam → Angkat Bubu Kepiting."),
                targetLocation = LocationId.SALTMARSH_FLATS
            )
        }
        if (GameRules.isSaltRackReady(state) && state.location.region == RegionId.COAST) {
            return SmartHint(
                title = L10n.t("Salt Drying Rack Ready!", "Rak Pengering Garam Siap!"),
                body = L10n.t("Clear coastal sunshine dried 2–3 free Sea Salt at Saltmarsh Flats!", "Cuaca cerah mengeringkan 2–3 Garam Laut gratis di Rawa Garam!"),
                actionCue = L10n.t("Visit Saltmarsh Flats → Collect Salt Rack.", "Ke Rawa Garam → Ambil Hasil Rak Garam."),
                targetLocation = LocationId.SALTMARSH_FLATS
            )
        }
        if (GameRules.isTrestleOpen(state) && state.location.region == RegionId.COAST && GameRules.isLowTide(state) && !hasLighthouseLensOwned(state)) {
            return SmartHint(
                title = L10n.t("Low Tide Open — Barnacle Cove Wreck!", "Air Surut — Bangkai Kapal Teluk Teritip!"),
                body = L10n.t("Low Tide has exposed the shipwreck at Barnacle Cove with the Lighthouse Lens!", "Air Surut membuka bangkai kapal Teluk Teritip berisi Lensa Mercusuar!"),
                actionCue = L10n.t("Travel to Barnacle Cove and Salvage the wreck!", "Pergi ke Teluk Teritip dan Salvage bangkai kapal!"),
                targetLocation = LocationId.BARNACLE_COVE,
                isUrgent = true
            )
        }
        if (GameRules.isTrestleOpen(state) && state.location.region == RegionId.COAST && GameRules.isHarborFairActive(state)) {
            return SmartHint(
                title = L10n.t("Harbor Fair Active (+20% Seafood!)", "Harbor Fair Aktif (+20% Hasil Laut!)"),
                body = L10n.t("Tidewater Wharf is paying +20% for all seafood, Silas is docked, and Civic Contracts give bonus XP!", "Dermaga Tidewater membayar +20% untuk hasil laut, Silas berlabuh, dan Kontrak Sipil dapat bonus XP!"),
                actionCue = L10n.t("Sell seafood at Tidewater Wharf before 5:00 PM.", "Jual hasil laut di Dermaga Tidewater sebelum jam 17:00."),
                targetLocation = LocationId.TIDEWATER_WHARF
            )
        }
        if (GameRules.isTrestleOpen(state) && state.location.region == RegionId.COAST && GameRules.isPokerNightActive(state)) {
            return SmartHint(
                title = L10n.t("Poker Night at Driftwood Lounge!", "Poker Night di Driftwood Lounge!"),
                body = L10n.t("12 table rounds open tonight with +1 bonus Lucky Token on token-winning hands!", "12 ronde meja terbuka malam ini dengan +1 Koin Keberuntungan ekstra saat menang koin!"),
                actionCue = L10n.t("Visit Driftwood Lounge before 11:30 PM.", "Mampir ke Driftwood Lounge sebelum jam 23:30."),
                targetLocation = LocationId.HARBOR_LOUNGE
            )
        }
        if (state.cp > 0) {
            return SmartHint(
                title = L10n.t("Spend ${state.cp} Character Point!", "Pakai ${state.cp} Poin Skill (CP)!"),
                body = L10n.t(
                    "Raise Strength (+4 lb & +2 slots), Mechanics, or Insight in the Missions → Skills tab (0 min!).",
                    "Naikkan Strength (+4 lb & +2 slot), Mechanics, atau Insight di tab Misi → Skill (0 menit!)."
                ),
                actionCue = L10n.t("Open Missions → Skills to upgrade.", "Buka tab Misi → Skill."),
                targetLocation = null
            )
        }
        val goal = currentObjective(state)
        return SmartHint(
            title = L10n.t("Next Goal: ${goal.title}", "Target Berikut: ${goal.title}"),
            body = "${goal.summary}\n${L10n.t("Progress", "Progres")}: ${goal.progressText}",
            actionCue = goal.locationHint?.let { L10n.t("Head to ${L10n.locationName(it)}.", "Menuju ${L10n.locationName(it)}.") }
                ?: L10n.t("Keep exploring the valley!", "Terus jelajahi lembah!"),
            targetLocation = goal.locationHint
        )
    }
}
