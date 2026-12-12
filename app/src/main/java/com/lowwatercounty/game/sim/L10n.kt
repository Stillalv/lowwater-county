package com.lowwatercounty.game.sim

enum class AppLang(val code: String, val label: String) {
    ID("id", "Bahasa Indonesia"),
    EN("en", "English (US)");

    companion object {
        fun fromCode(code: String?): AppLang =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ID
    }
}

object L10n {
    @Volatile
    var lang: AppLang = AppLang.EN

    fun isId(): Boolean = lang == AppLang.ID

    fun t(en: String, id: String): String = if (lang == AppLang.ID) id else en

    fun locationName(loc: LocationId): String = when (loc) {
        LocationId.GARAGE -> "Mercer Garage"
        LocationId.MARKET -> "Bell's Market"
        LocationId.QUARRY -> "Slate Run Quarry"
        LocationId.RAIL_YARD -> "Lowwater Rail Yard"
        LocationId.WOODS -> t("Pine Ridge Woods", "Hutan Pine Ridge")
        LocationId.DAM -> t("Old Hydro Dam", "Bendungan Tua")
    }

    fun shortLocName(loc: LocationId): String = when (loc) {
        LocationId.GARAGE -> "Garage"
        LocationId.MARKET -> "Market"
        LocationId.QUARRY -> "Quarry"
        LocationId.RAIL_YARD -> "Rail Yard"
        LocationId.WOODS -> t("Woods", "Hutan")
        LocationId.DAM -> t("Old Dam", "Bendungan")
    }

    fun itemName(item: ItemId): String = if (lang == AppLang.EN) item.displayName else when (item) {
        ItemId.LUMBER -> "Papan Pinus"
        ItemId.SCRAP -> "Besi Rongsok"
        ItemId.STONE -> "Batu Slate"
        ItemId.PUMP_BEARING -> "Bearing Baja"
        ItemId.SEED_PACKET -> "Bibit Tomat"
        ItemId.RATION -> "Ransum Kaleng"
        ItemId.PRODUCE -> "Tomat Lembah"
        ItemId.BERRIES -> "Beri Merah"
        ItemId.HERBS -> "Daun Yarrow"
        ItemId.FISH -> "Lele Sungai"
        ItemId.SMOKED_FISH -> "Lele Asap"
        ItemId.CAMP_STEW -> "Sup Lele Tomat"
        ItemId.BANDAGE -> "Perban Kasa"
        ItemId.COPPER_WIRE -> "Gulungan Tembaga"
        ItemId.BATTERY_CELL -> "Baterai 6V"
        ItemId.TURBINE_FUSE -> "Sekring Keramik"
        ItemId.FISHING_ROD -> "Joran Pancing"
        ItemId.IRON_AXE -> "Kapak Tempa"
        ItemId.RAINCOAT -> "Jas Hujan Kuning"
        ItemId.SNARE_TRAP -> "Jerat Kawat"
        ItemId.LANTERN -> "Lentera Minyak"
        ItemId.BP_FISHING_ROD -> "Blueprint: Joran Pancing"
        ItemId.BP_SNARE_TRAP -> "Blueprint: Jerat Kawat"
        ItemId.BP_RAINCOAT -> "Blueprint: Jas Hujan"
        ItemId.BP_IRON_AXE -> "Blueprint: Kapak Tempa"
        ItemId.BP_LANTERN -> "Blueprint: Lentera Minyak"
        ItemId.BLUEGILL -> "Ikan Bluegill"
        ItemId.YELLOW_PERCH -> "Ikan Perch Kuning"
        ItemId.CHANTERELLE -> "Jamur Chanterelle"
        ItemId.SHEET_METAL -> "Pelat Baja"
        ItemId.RIVER_SAND -> "Pasir Sungai"
    }

    fun rarityLabel(rarity: ItemRarity): String = t(rarity.labelEn, rarity.labelId)

    fun itemShortTag(item: ItemId): String = if (lang == AppLang.EN) when (item) {
        ItemId.LUMBER -> "Planks"
        ItemId.SCRAP -> "Scrap"
        ItemId.STONE -> "Slate"
        ItemId.PUMP_BEARING -> "Bearing"
        ItemId.SEED_PACKET -> "Seeds"
        ItemId.RATION -> "Ration"
        ItemId.PRODUCE -> "Tomato"
        ItemId.BERRIES -> "Berries"
        ItemId.HERBS -> "Yarrow"
        ItemId.FISH -> "Catfish"
        ItemId.SMOKED_FISH -> "Smoked"
        ItemId.CAMP_STEW -> "Stew"
        ItemId.BANDAGE -> "Gauze"
        ItemId.COPPER_WIRE -> "Copper"
        ItemId.BATTERY_CELL -> "Battery"
        ItemId.TURBINE_FUSE -> "Fuse"
        ItemId.FISHING_ROD -> "Rod"
        ItemId.IRON_AXE -> "Hatchet"
        ItemId.RAINCOAT -> "Raincoat"
        ItemId.SNARE_TRAP -> "Snare"
        ItemId.LANTERN -> "Lantern"
        ItemId.BP_FISHING_ROD -> "BP Rod"
        ItemId.BP_SNARE_TRAP -> "BP Snare"
        ItemId.BP_RAINCOAT -> "BP Coat"
        ItemId.BP_IRON_AXE -> "BP Hatchet"
        ItemId.BP_LANTERN -> "BP Lantern"
        ItemId.BLUEGILL -> "Bluegill"
        ItemId.YELLOW_PERCH -> "Perch"
        ItemId.CHANTERELLE -> "Chanterelle"
        ItemId.SHEET_METAL -> "Sheet"
        ItemId.RIVER_SAND -> "Sand"
    } else when (item) {
        ItemId.LUMBER -> "Papan"
        ItemId.SCRAP -> "Rongsok"
        ItemId.STONE -> "Slate"
        ItemId.PUMP_BEARING -> "Bearing"
        ItemId.SEED_PACKET -> "Bibit"
        ItemId.RATION -> "Kaleng"
        ItemId.PRODUCE -> "Tomat"
        ItemId.BERRIES -> "Beri"
        ItemId.HERBS -> "Yarrow"
        ItemId.FISH -> "Lele"
        ItemId.SMOKED_FISH -> "Lele Asap"
        ItemId.CAMP_STEW -> "Sup"
        ItemId.BANDAGE -> "Perban"
        ItemId.COPPER_WIRE -> "Tembaga"
        ItemId.BATTERY_CELL -> "Baterai"
        ItemId.TURBINE_FUSE -> "Sekring"
        ItemId.FISHING_ROD -> "Joran"
        ItemId.IRON_AXE -> "Kapak"
        ItemId.RAINCOAT -> "Jas Hujan"
        ItemId.SNARE_TRAP -> "Jerat"
        ItemId.LANTERN -> "Lentera"
        ItemId.BP_FISHING_ROD -> "BP Joran"
        ItemId.BP_SNARE_TRAP -> "BP Jerat"
        ItemId.BP_RAINCOAT -> "BP Jas"
        ItemId.BP_IRON_AXE -> "BP Kapak"
        ItemId.BP_LANTERN -> "BP Lentera"
        ItemId.BLUEGILL -> "Bluegill"
        ItemId.YELLOW_PERCH -> "Perch"
        ItemId.CHANTERELLE -> "Jamur"
        ItemId.SHEET_METAL -> "Pelat"
        ItemId.RIVER_SAND -> "Pasir"
    }

    fun itemDescription(item: ItemId): String = if (lang == AppLang.EN) item.description else when (item) {
        ItemId.LUMBER -> "Ikat papan pinus untuk bangun fasilitas garasi, jembatan, dan bahan bakar asap lele."
        ItemId.SCRAP -> "Pelat besi berkarat & baut bekas untuk perbaikan garasi dan crafting alat."
        ItemId.STONE -> "Lempengan batu slate berat dari Quarry untuk fondasi rak, kompor, kapak, dan jembatan."
        ItemId.PUMP_BEARING -> "Ball bearing baja presisi untuk memperbaiki Pompa Irigasi di garasi."
        ItemId.SEED_PACKET -> "Bibit tomat lembah. Tumbuh jadi 3 Tomat Lembah setelah 2 kali fajar disiram."
        ItemId.RATION -> "Makanan kaleng label merah praktis. Isi +35 Lapar, +15 Stamina & buff Well Fed."
        ItemId.PRODUCE -> "Tomat merah segar panen dari kebun garasi. Bisa dimakan langsung, dimasak jadi Sup Lele Tomat, atau dijual $4."
        ItemId.BERRIES -> "Beri merah liar dari Hutan Pine Ridge. Cemilan cepat (+18 Lapar, +8 Stamina) atau bahan Sup."
        ItemId.HERBS -> "Ikat daun yarrow berbunga putih untuk membuat Perban Kasa atau Jas Hujan Kuning."
        ItemId.FISH -> "Lele sungai berkumis — paling aktif saat Hujan, Senja/Malam, dan di Bendungan Tua. Masak atau jual $6."
        ItemId.SMOKED_FISH -> "Lele asap utuh yang awet untuk ekspedisi jauh (+45 Lapar, +22 Stamina & Well Fed). Jual $8."
        ItemId.CAMP_STEW -> "Semangkuk Sup Lele Tomat hangat terbaik (+75 Lapar, +35 Stamina, +15 HP & Well Fed 3 jam). Jual $14."
        ItemId.BANDAGE -> "Gulungan perban kasa yarrow. Pakai kapan saja untuk +30 HP & sembuhkan Bruised."
        ItemId.COPPER_WIRE -> "Gulungan kabel tembaga dari Bendungan Tua untuk menyalakan listrik lembah."
        ItemId.BATTERY_CELL -> "Baterai 6V industri dua kutub untuk proyek Bendungan Tua, Lentera, dan Lampu Garasi."
        ItemId.TURBINE_FUSE -> "Sekring keramik berat untuk menghidupkan kembali pembangkit listrik Bendungan Tua."
        ItemId.FISHING_ROD -> "Joran pancing kayu (1.5 lb). Bawa di Tas untuk memancing Lele Sungai di Rail Yard & Bendungan Tua."
        ItemId.IRON_AXE -> "Kapak besi tempa (2.5 lb). Bawa di Tas agar hemat -2 stamina & tambah +1 Papan saat menebang/tambang."
        ItemId.RAINCOAT -> "Jas hujan kuning tahan air (1.0 lb). Bawa di Tas agar kebal status Basah (Soaked) saat hujan."
        ItemId.SNARE_TRAP -> "Jerat kawat pasak (1.0 lb). Bawa ke Hutan untuk dipasang; kembali ke Tas saat dipanen besok pagi."
        ItemId.LANTERN -> "Lentera minyak kuningan (1.5 lb). Bawa di Tas untuk +1 salvage & panel voltase lebih tenang di Bendungan."
        ItemId.BP_FISHING_ROD -> "Gulungan skema Joran Pancing. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_SNARE_TRAP -> "Gulungan skema Jerat Kawat. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_RAINCOAT -> "Pola jahit Jas Hujan Kuning. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_IRON_AXE -> "Skema tempa Kapak Tempa. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_LANTERN -> "Skema rangkaian Lentera Minyak. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BLUEGILL -> "Ikan air dangkal bergaris biru-hijau yang ringan & mudah ditumpuk. Jual $3 atau untuk kontrak harian Market ($14)."
        ItemId.YELLOW_PERCH -> "Ikan emas langka bersirip oranye bernilai tinggi ($11) — paling sering kena di Bendungan Tua & tarikan PERFECT."
        ItemId.CHANTERELLE -> "Jamur emas langka yang tumbuh di akar pinus lembap! Jual $10, kontrak Market ($28), atau makan manual (+18 Lapar, +14⚡, +6 HP)."
        ItemId.SHEET_METAL -> "Pelat baja bersih kelas industri. Jual $10, kontrak Market ($28), atau setor ke Jembatan/Bendungan (setara 2× Besi Rongsok!)."
        ItemId.RIVER_SAND -> "Pasir sungai halus dari tambang Slate & dasar sungai. Jual $3, kontrak Market ($14), atau adukan pondasi Jembatan (setara Batu!)."
    }

    fun itemSource(item: ItemId): String = if (lang == AppLang.EN) item.sourceHint else when (item) {
        ItemId.LUMBER -> "Tambang di Slate Run Quarry atau tebang pinus di Hutan Pine Ridge."
        ItemId.SCRAP -> "Quarry, peti Rail Yard, atau Bendungan Tua."
        ItemId.STONE -> "Tambang di Slate Run Quarry (3 lb/unit)."
        ItemId.PUMP_BEARING -> "Gerbong biru Rail Yard saat Low Water (7–12), atau beli di Market ($12)."
        ItemId.SEED_PACKET -> "Beli di Bell's Market ($2) atau temukan saat Forage hutan."
        ItemId.RATION -> "Beli di Market ($3), tukar 1 Tomat Lembah, atau peti Rail Yard."
        ItemId.PRODUCE -> "Panen dari Kebun Sayur di Mercer Garage (3 Tomat tiap panen)."
        ItemId.BERRIES -> "Forage di Hutan Pine Ridge atau beli di Bell's Market ($2)."
        ItemId.HERBS -> "Forage di Hutan Pine Ridge (lebih banyak saat Kabut/Hujan)."
        ItemId.FISH -> "Bawa Joran Pancing di Tas, lalu memancing di Rail Yard atau Bendungan Tua."
        ItemId.SMOKED_FISH -> "Masak di Kompor Kayu Mercer Garage (1 Lele + 1 Papan → 2 Lele Asap)."
        ItemId.CAMP_STEW -> "Masak di Kompor Kayu Mercer Garage (1 Tomat + 1 Lele + 1 Beri)."
        ItemId.BANDAGE -> "Craft di Kompor/Workbench (2 Yarrow + 1 Rongsok) atau beli di Market ($6)."
        ItemId.COPPER_WIRE -> "Salvage ruang turbin Bendungan Tua atau tukar dengan Silas."
        ItemId.BATTERY_CELL -> "Salvage Bendungan Tua atau beli dari Silas."
        ItemId.TURBINE_FUSE -> "Salvage Bendungan Tua saat Dam Surge / salvage pertama, atau beli dari Silas ($18)."
        ItemId.FISHING_ROD -> "Pelajari Blueprint, lalu craft di Meja Kerja (2 Papan, 2 Rongsok, $5)."
        ItemId.IRON_AXE -> "Pelajari Blueprint, lalu craft di Meja Kerja (2 Papan, 4 Rongsok, 2 Slate, $10)."
        ItemId.RAINCOAT -> "Pelajari Blueprint, lalu craft di Meja Kerja (3 Rongsok, 2 Yarrow, $10)."
        ItemId.SNARE_TRAP -> "Pelajari Blueprint, lalu craft di Meja Kerja (2 Rongsok, 1 Papan, $4)."
        ItemId.LANTERN -> "Pelajari Blueprint, lalu craft di Meja Kerja (2 Rongsok, 1 Tembaga, 1 Baterai, $8)."
        ItemId.BP_FISHING_ROD -> "Terima misi awal Silas, selesai 2 Kontrak Harian Market, atau drop langka di peti Rail Yard / Forage Hutan."
        ItemId.BP_SNARE_TRAP -> "Selesaikan Misi Lele Silas (Tahap 1), atau drop langka saat Forage Hutan (lebih tinggi saat Badai)."
        ItemId.BP_RAINCOAT -> "Bantu Mae di Quarry Call, beli dari Silas ($18), atau drop langka di Rail Yard saat Hujan."
        ItemId.BP_IRON_AXE -> "Kembalikan gerobak Eli, selesaikan Market Run, atau drop langka saat Tambang Quarry / Tebang Hutan."
        ItemId.BP_LANTERN -> "Tepati janji June, selesai Misi Yarrow Silas (Tahap 2), atau drop langka saat Salvage Bendungan Tua."
        ItemId.BLUEGILL -> "Memancing di Rail Yard (55% siang cerah) atau Bendungan Tua (30% cerah/kabut)."
        ItemId.YELLOW_PERCH -> "Memancing di Bendungan Tua (30% biasa / 45% PERFECT) atau Rail Yard (15% biasa / 35% PERFECT)."
        ItemId.CHANTERELLE -> "KHUSUS Forage Hutan Pine Ridge: 10% Cerah (15% PERFECT), melonjak 35% saat Hujan/Kabut (55% PERFECT)."
        ItemId.SHEET_METAL -> "Drop langka Quarry (8–22%), peti/gerbong Rail Yard (12–50%), & Salvage Bendungan (18–40%)."
        ItemId.RIVER_SAND -> "Tambang Batu Quarry (35% / 50% PERFECT), kerukan mancing (12–28%), atau peti Low Water (20%)."
    }

    fun weatherName(w: WeatherType): String = when (w) {
        WeatherType.CLEAR -> t("Clear", "Cerah")
        WeatherType.RAIN -> t("Rain", "Hujan")
        WeatherType.FOG -> t("Fog", "Berkabut")
    }

    fun facilityName(fac: FacilityId): String = if (lang == AppLang.EN) fac.displayName else when (fac) {
        FacilityId.GARDEN_BED -> "Kebun Sayur"
        FacilityId.WORKBENCH -> "Meja Kerja"
        FacilityId.IRRIGATION_PUMP -> "Pompa Irigasi"
        FacilityId.STASH_SHELVES -> "Rak Gudang"
        FacilityId.FIELD_CART -> "Gerobak Dorong"
        FacilityId.CAMP_STOVE -> "Kompor Kayu"
        FacilityId.RAIN_BARREL -> "Tong Air Hujan"
        FacilityId.SOLAR_LAMP -> "Lampu Listrik"
        FacilityId.COUNTY_FOOTBRIDGE -> "Jembatan Lembah"
        FacilityId.HYDRO_DAM -> "Listrik Bendungan"
    }

    fun facilityEffect(fac: FacilityId): String = if (lang == AppLang.EN) fac.effectSummary else when (fac) {
        FacilityId.GARDEN_BED -> "Buka 1 petak kebun sayur di garasi."
        FacilityId.WORKBENCH -> "Buka perbaikan Pompa, Gerobak & crafting alat."
        FacilityId.IRRIGATION_PUMP -> "Menyiram kebun otomatis setiap fajar."
        FacilityId.STASH_SHELVES -> "Tambah +40 kapasitas gudang garasi."
        FacilityId.FIELD_CART -> "Tambah +6 lb beban & +4 slot kotak tas permanen."
        FacilityId.CAMP_STOVE -> "Buka menu Masak (Sup Hangat, Ikan Asap, Perban)."
        FacilityId.RAIN_BARREL -> "Tampung air hujan: siram otomatis & minum gratis (+15 Lapar, +10⚡)."
        FacilityId.SOLAR_LAMP -> "Terangi garasi: tidur beri +3 charge Rested & +30 HP."
        FacilityId.COUNTY_FOOTBRIDGE -> "Buka jalan pintas permanen Market ↔ Rail Yard (15 mnt)."
        FacilityId.HYDRO_DAM -> "Nyalakan listrik seluruh lembah! Lampu bendungan hidup & waktu bangun garasi lebih cepat 5 menit."
    }

    fun npcRole(npc: NpcId): String = if (lang == AppLang.EN) npc.role else when (npc) {
        NpcId.JUNE -> "Mekanik rel pensiunan"
        NpcId.ELI -> "Mandor tambang"
        NpcId.MAE -> "Penjaga kios & medis"
        NpcId.SILAS -> "Pedagang keliling sungai"
    }

    fun questBadgeLabel(ind: NpcQuestIndicator): String = when (ind) {
        NpcQuestIndicator.NEW -> t("New mission!", "Misi baru!")
        NpcQuestIndicator.TURN_IN -> t("Turn in!", "Serahkan!")
        NpcQuestIndicator.ACTIVE -> t("In progress", "Berjalan")
        NpcQuestIndicator.NONE -> t("Chat", "Ngobrol")
    }
}
