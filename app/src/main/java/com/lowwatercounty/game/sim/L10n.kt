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
        ItemId.LUMBER -> "Kayu"
        ItemId.SCRAP -> "Besi Tua"
        ItemId.STONE -> "Batu"
        ItemId.PUMP_BEARING -> "Bearing Pompa"
        ItemId.SEED_PACKET -> "Bibit Sayur"
        ItemId.RATION -> "Ransum"
        ItemId.PRODUCE -> "Hasil Panen"
        ItemId.BERRIES -> "Beri Hutan"
        ItemId.HERBS -> "Herbal Obat"
        ItemId.FISH -> "Ikan Sungai"
        ItemId.SMOKED_FISH -> "Ikan Asap"
        ItemId.CAMP_STEW -> "Sup Hangat"
        ItemId.BANDAGE -> "Perban Lapangan"
        ItemId.COPPER_WIRE -> "Kabel Tembaga"
        ItemId.BATTERY_CELL -> "Sel Baterai"
        ItemId.TURBINE_FUSE -> "Sekring Turbin"
        ItemId.FISHING_ROD -> "Alat Pancing"
        ItemId.IRON_AXE -> "Kapak Besi"
        ItemId.RAINCOAT -> "Jas Hujan"
        ItemId.SNARE_TRAP -> "Jerat Kawat"
        ItemId.LANTERN -> "Lentera Kuningan"
        ItemId.BP_FISHING_ROD -> "Blueprint: Alat Pancing"
        ItemId.BP_SNARE_TRAP -> "Blueprint: Jerat Kawat"
        ItemId.BP_RAINCOAT -> "Blueprint: Jas Hujan"
        ItemId.BP_IRON_AXE -> "Blueprint: Kapak Besi"
        ItemId.BP_LANTERN -> "Blueprint: Lentera"
    }

    fun itemShortTag(item: ItemId): String = if (lang == AppLang.EN) when (item) {
        ItemId.LUMBER -> "Lumber"
        ItemId.SCRAP -> "Scrap"
        ItemId.STONE -> "Stone"
        ItemId.PUMP_BEARING -> "Bearing"
        ItemId.SEED_PACKET -> "Seeds"
        ItemId.RATION -> "Ration"
        ItemId.PRODUCE -> "Produce"
        ItemId.BERRIES -> "Berries"
        ItemId.HERBS -> "Herbs"
        ItemId.FISH -> "Fish"
        ItemId.SMOKED_FISH -> "Smoked"
        ItemId.CAMP_STEW -> "Stew"
        ItemId.BANDAGE -> "Bandage"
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
    } else when (item) {
        ItemId.LUMBER -> "Kayu"
        ItemId.SCRAP -> "Besi"
        ItemId.STONE -> "Batu"
        ItemId.PUMP_BEARING -> "Bearing"
        ItemId.SEED_PACKET -> "Bibit"
        ItemId.RATION -> "Ransum"
        ItemId.PRODUCE -> "Panen"
        ItemId.BERRIES -> "Beri"
        ItemId.HERBS -> "Herbal"
        ItemId.FISH -> "Ikan"
        ItemId.SMOKED_FISH -> "Ikan Asap"
        ItemId.CAMP_STEW -> "Sup"
        ItemId.BANDAGE -> "Perban"
        ItemId.COPPER_WIRE -> "Kabel"
        ItemId.BATTERY_CELL -> "Baterai"
        ItemId.TURBINE_FUSE -> "Sekring"
        ItemId.FISHING_ROD -> "Pancing"
        ItemId.IRON_AXE -> "Kapak"
        ItemId.RAINCOAT -> "Jas Hujan"
        ItemId.SNARE_TRAP -> "Jerat"
        ItemId.LANTERN -> "Lentera"
        ItemId.BP_FISHING_ROD -> "BP Pancing"
        ItemId.BP_SNARE_TRAP -> "BP Jerat"
        ItemId.BP_RAINCOAT -> "BP Jas"
        ItemId.BP_IRON_AXE -> "BP Kapak"
        ItemId.BP_LANTERN -> "BP Lentera"
    }

    fun itemDescription(item: ItemId): String = if (lang == AppLang.EN) item.description else when (item) {
        ItemId.LUMBER -> "Papan kayu untuk bangun fasilitas garasi, jembatan, dan bahan bakar masak."
        ItemId.SCRAP -> "Baut, pelat besi, dan onderdil bekas untuk perbaikan dan crafting alat."
        ItemId.STONE -> "Blok batu tambang berat untuk fondasi rak, kompor, dan jembatan."
        ItemId.PUMP_BEARING -> "Bearing baja presisi untuk memperbaiki Pompa Irigasi di garasi."
        ItemId.SEED_PACKET -> "Bibit sayur lembah. Tumbuh jadi 3 Hasil Panen setelah 2 kali fajar disiram."
        ItemId.RATION -> "Makanan kaleng praktis. Isi +35 Lapar, +15 Stamina & buff Well Fed."
        ItemId.PRODUCE -> "Panen segar dari kebun garasi. Bisa dimakan, dimasak jadi Sup, atau dijual $4."
        ItemId.BERRIES -> "Beri liar dari Hutan Pine Ridge. Cemilan cepat (+18 Lapar, +8 Stamina) atau bahan Sup."
        ItemId.HERBS -> "Daun herbal hutan untuk membuat Perban Lapangan atau Jas Hujan."
        ItemId.FISH -> "Ikan lele sungai hasil memancing. Masak jadi Ikan Asap / Sup Hangat atau jual $5."
        ItemId.SMOKED_FISH -> "Ikan asap awet untuk ekspedisi jauh (+45 Lapar, +22 Stamina & Well Fed)."
        ItemId.CAMP_STEW -> "Sup hangat terbaik (+75 Lapar, +35 Stamina, +15 HP & Well Fed 3 jam)."
        ItemId.BANDAGE -> "Perban herbal portable. Pakai kapan saja untuk +30 HP & sembuhkan Bruised."
        ItemId.COPPER_WIRE -> "Gulungan kabel tembaga dari Bendungan Tua untuk menyalakan listrik lembah."
        ItemId.BATTERY_CELL -> "Sel baterai industri untuk proyek Bendungan Tua, Lentera, dan Lampu Garasi."
        ItemId.TURBINE_FUSE -> "Sekring turbin berat untuk menghidupkan kembali pembangkit listrik Bendungan Tua."
        ItemId.FISHING_ROD -> "Membuka aksi Memancing di Rail Yard dan Bendungan Tua."
        ItemId.IRON_AXE -> "Menghemat -2 stamina & tambah +1 Kayu saat menebang hutan / menambang."
        ItemId.RAINCOAT -> "Kebal status Soaked (basah) saat hujan deras atau air pasang."
        ItemId.SNARE_TRAP -> "Memasang jerat pasif di Hutan Pine Ridge — panen besok paginya!"
        ItemId.LANTERN -> "Penerangan aman sore/malam & bonus barang saat salvage di Bendungan Tua."
        ItemId.BP_FISHING_ROD -> "Gulungan skema Alat Pancing. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_SNARE_TRAP -> "Gulungan skema Jerat Kawat. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_RAINCOAT -> "Pola jahit Jas Hujan anti-badai. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_IRON_AXE -> "Skema tempa Kapak Besi. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
        ItemId.BP_LANTERN -> "Skema rangkaian Lentera Kuningan. Buka Tas lalu ketuk 'Pelajari Blueprint' untuk membuka craft di Meja Kerja."
    }

    fun itemSource(item: ItemId): String = if (lang == AppLang.EN) item.sourceHint else when (item) {
        ItemId.LUMBER -> "Tambang di Slate Run Quarry atau tebang di Hutan Pine Ridge."
        ItemId.SCRAP -> "Quarry, peti Rail Yard, atau Bendungan Tua."
        ItemId.STONE -> "Tambang di Slate Run Quarry (3 lb/unit)."
        ItemId.PUMP_BEARING -> "Gerbong biru Rail Yard saat Low Water (7–12), atau beli di Market ($12)."
        ItemId.SEED_PACKET -> "Beli di Bell's Market ($2) atau temukan saat Forage hutan."
        ItemId.RATION -> "Beli di Market ($3), tukar 1 Panen, atau peti Rail Yard."
        ItemId.PRODUCE -> "Panen dari Garden Bed di Mercer Garage (3 unit tiap panen)."
        ItemId.BERRIES -> "Forage di Hutan Pine Ridge atau beli di Bell's Market ($2)."
        ItemId.HERBS -> "Forage di Hutan Pine Ridge atau tukar dengan Silas."
        ItemId.FISH -> "Memancing di Rail Yard atau Bendungan Tua (butuh Alat Pancing)."
        ItemId.SMOKED_FISH -> "Masak di Kompor Kayu Mercer Garage (1 Ikan + 1 Kayu → 2 Ikan Asap)."
        ItemId.CAMP_STEW -> "Masak di Kompor Kayu Mercer Garage (1 Panen + 1 Ikan + 1 Beri)."
        ItemId.BANDAGE -> "Craft di Kompor/Workbench (2 Herbal + 1 Besi) atau beli di Market ($6)."
        ItemId.COPPER_WIRE -> "Salvage ruang turbin Bendungan Tua atau tukar dengan Silas."
        ItemId.BATTERY_CELL -> "Salvage Bendungan Tua atau beli dari Silas."
        ItemId.TURBINE_FUSE -> "Salvage Bendungan Tua saat Dam Surge / salvage pertama, atau beli dari Silas ($18)."
        ItemId.FISHING_ROD -> "Craft di Workbench Mercer Garage."
        ItemId.IRON_AXE -> "Craft di Workbench Mercer Garage."
        ItemId.RAINCOAT -> "Craft di Workbench Mercer Garage."
        ItemId.SNARE_TRAP -> "Craft di Workbench Mercer Garage (butuh Blueprint)."
        ItemId.LANTERN -> "Craft di Workbench Mercer Garage (butuh Blueprint)."
        ItemId.BP_FISHING_ROD -> "Terima misi awal Silas, selesai 2 Kontrak Harian Market, atau drop langka di peti Rail Yard / Forage Hutan."
        ItemId.BP_SNARE_TRAP -> "Selesaikan Misi Ikan Silas (Tahap 1), atau drop langka saat Forage Hutan (lebih tinggi saat Badai)."
        ItemId.BP_RAINCOAT -> "Bantu Mae di Quarry Call, beli dari Silas ($18), atau drop langka di Rail Yard saat Hujan."
        ItemId.BP_IRON_AXE -> "Kembalikan gerobak Eli, selesaikan Market Run, atau drop langka saat Tambang Quarry / Tebang Hutan."
        ItemId.BP_LANTERN -> "Tepati janji June, selesai Misi Herbal Silas (Tahap 2), atau drop langka saat Salvage Bendungan Tua."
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
