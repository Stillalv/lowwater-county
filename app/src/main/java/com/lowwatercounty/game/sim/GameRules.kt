package com.lowwatercounty.game.sim

object GameRules {
    fun nowAbsMin(state: GameState): Int = GameClock.absoluteMinutes(state.day, state.minuteOfDay)

    fun isWellFed(state: GameState): Boolean = nowAbsMin(state) < state.wellFedUntilAbsMin

    fun wellFedRemainingMin(state: GameState): Int =
        (state.wellFedUntilAbsMin - nowAbsMin(state)).coerceAtLeast(0)

    fun isHydrated(state: GameState): Boolean = nowAbsMin(state) < state.hydratedUntilAbsMin

    fun hydratedRemainingMin(state: GameState): Int =
        (state.hydratedUntilAbsMin - nowAbsMin(state)).coerceAtLeast(0)

    fun isSoaked(state: GameState): Boolean = nowAbsMin(state) < state.soakedUntilAbsMin

    fun soakedRemainingMin(state: GameState): Int =
        (state.soakedUntilAbsMin - nowAbsMin(state)).coerceAtLeast(0)

    fun isRested(state: GameState): Boolean = state.restedCharges > 0

    fun isHungry(state: GameState): Boolean = state.hunger <= 30

    fun isStarving(state: GameState): Boolean = state.hunger <= 0

    fun isThirsty(state: GameState): Boolean = state.water <= 25

    fun isDehydrated(state: GameState): Boolean = state.water <= 0

    fun facilityLevel(state: GameState, facility: FacilityId): Int =
        if (facility !in state.facilities) 0 else (state.facilityLevels[facility] ?: 1).coerceIn(1, facility.maxLevel)

    fun gardenTicksRequired(state: GameState): Int =
        if (facilityLevel(state, FacilityId.GARDEN_BED) >= 3) 1 else 2

    fun gardenHarvestQty(state: GameState): Int =
        if (facilityLevel(state, FacilityId.GARDEN_BED) >= 2) 4 else 3

    fun nextUpgradeSpec(state: GameState, facility: FacilityId): FacilityUpgradeSpec? {
        val cur = facilityLevel(state, facility)
        if (cur >= facility.maxLevel) return null
        if (cur == 0) {
            return FacilityUpgradeSpec(
                targetLevel = 1,
                materials = facility.materials,
                cashCost = facility.cashCost,
                minutes = facility.baseMinutes,
                summaryEn = facility.effectSummary,
                summaryId = L10n.facilityEffect(facility)
            )
        }
        return when (facility) {
            FacilityId.CAMP_STOVE -> if (cur == 1) {
                FacilityUpgradeSpec(
                    targetLevel = 2,
                    materials = mapOf(ItemId.IRON_BAR to 2, ItemId.STONE to 2, ItemId.LUMBER to 2),
                    cashCost = 16,
                    minutes = 35,
                    summaryEn = "Cast-Iron Stove: unlocks Golden Perch Fillet, Boar Stew, Berry Tonic & +20% bonus dish chance.",
                    summaryId = "Kompor Besi: buka Fillet Perch, Sup Babi, Tonik Beri & +20% peluang porsi bonus."
                )
            } else {
                FacilityUpgradeSpec(
                    targetLevel = 3,
                    materials = mapOf(ItemId.IRON_BAR to 3, ItemId.CLEAR_GLASS to 2, ItemId.COPPER_WIRE to 2),
                    cashCost = 26,
                    minutes = 45,
                    summaryEn = "Homestead Kitchen: unlocks Chanterelle Venison Skillet & +50% Well Fed / Hydrated buff duration.",
                    summaryId = "Dapur Lengkap: buka Wajan Rusa Jamur & durasi buff Well Fed / Hydrated +50%."
                )
            }
            FacilityId.SMELTER -> if (cur == 1) {
                FacilityUpgradeSpec(
                    targetLevel = 2,
                    materials = mapOf(ItemId.IRON_BAR to 2, ItemId.STONE to 3, ItemId.LUMBER to 2),
                    cashCost = 16,
                    minutes = 35,
                    summaryEn = "Brick Furnace: -30% smelt time & 25% chance for +1 bonus Iron Bar or Clear Glass.",
                    summaryId = "Tungku Bata: waktu lebur -30% & 25% peluang +1 Besi Bar / Kaca ekstra."
                )
            } else {
                FacilityUpgradeSpec(
                    targetLevel = 3,
                    materials = mapOf(ItemId.IRON_BAR to 3, ItemId.COPPER_WIRE to 2, ItemId.CLEAR_GLASS to 2),
                    cashCost = 28,
                    minutes = 45,
                    summaryEn = "Blast Smelter: unlocks Rusty Scrap → Iron Bar recycling & 40% bonus yield chance!",
                    summaryId = "Tungku Blast: buka daur ulang Besi Rongsok → Besi Bar & 40% peluang bonus!"
                )
            }
            FacilityId.WORKBENCH -> if (cur == 1) {
                FacilityUpgradeSpec(
                    targetLevel = 2,
                    materials = mapOf(ItemId.IRON_BAR to 2, ItemId.RAW_LEATHER to 2, ItemId.LUMBER to 3),
                    cashCost = 16,
                    minutes = 35,
                    summaryEn = "Reinforced Bench: unlocks Leather Field Pack, Wooden Hand Cart & First Aid Kit crafting.",
                    summaryId = "Meja Kerja Besi: buka craft Ransel Kulit, Gerobak Kayu & Kotak P3K."
                )
            } else {
                FacilityUpgradeSpec(
                    targetLevel = 3,
                    materials = mapOf(ItemId.IRON_BAR to 3, ItemId.CLEAR_GLASS to 2, ItemId.COPPER_WIRE to 2),
                    cashCost = 26,
                    minutes = 45,
                    summaryEn = "Master Workshop: unlocks Expedition Pack, Iron Cargo Cart, Leather Hunter Vest & -30% craft time.",
                    summaryId = "Bengkel Master: buka Tas Ekspedisi, Gerobak Besi, Rompi Kulit & waktu craft -30%."
                )
            }
            FacilityId.STASH_SHELVES -> if (cur == 1) {
                FacilityUpgradeSpec(
                    targetLevel = 2,
                    materials = mapOf(ItemId.IRON_BAR to 2, ItemId.LUMBER to 4),
                    cashCost = 15,
                    minutes = 30,
                    summaryEn = "Iron-Braced Shelves: expands Garage Stash to 120 units.",
                    summaryId = "Rak Rangka Besi: perluas Gudang Garasi jadi 120 kapasitas."
                )
            } else {
                FacilityUpgradeSpec(
                    targetLevel = 3,
                    materials = mapOf(ItemId.IRON_BAR to 3, ItemId.LUMBER to 4, ItemId.STONE to 2),
                    cashCost = 24,
                    minutes = 35,
                    summaryEn = "Warehouse Racks: expands Garage Stash to 180 units!",
                    summaryId = "Rak Gudang Besar: perluas Gudang Garasi jadi 180 kapasitas!"
                )
            }
            FacilityId.GARDEN_BED -> if (cur == 1) {
                FacilityUpgradeSpec(
                    targetLevel = 2,
                    materials = mapOf(ItemId.CLEAR_GLASS to 2, ItemId.LUMBER to 3, ItemId.IRON_BAR to 1),
                    cashCost = 14,
                    minutes = 30,
                    summaryEn = "Glass Cold-Frame Greenhouse: harvests ×4 Valley Tomatoes per crop!",
                    summaryId = "Rumah Kaca Mini: panen meningkat jadi ×4 Tomat Lembah!"
                )
            } else {
                FacilityUpgradeSpec(
                    targetLevel = 3,
                    materials = mapOf(ItemId.CLEAR_GLASS to 3, ItemId.IRON_BAR to 2, ItemId.COPPER_WIRE to 1),
                    cashCost = 22,
                    minutes = 35,
                    summaryEn = "Heated Greenhouse: Valley Tomatoes ripen in just 1 watered dawn!",
                    summaryId = "Greenhouse Hangat: Tomat Lembah matang hanya dalam 1× fajar!"
                )
            }
            else -> null
        }
    }

    fun equippedIn(state: GameState, slot: EquipSlot): ItemId? = when (slot) {
        EquipSlot.RIDE -> state.equippedRide
        EquipSlot.BACKPACK -> state.equippedBackpack
        EquipSlot.HAND -> state.equippedHand
        EquipSlot.BODY -> state.equippedBody
    }

    fun hasHunterVest(state: GameState): Boolean =
        state.equippedBody == ItemId.LEATHER_HUNTER_VEST

    fun isBridgeOpen(state: GameState): Boolean =
        FacilityId.COUNTY_FOOTBRIDGE in state.facilities || "footbridge_complete" in state.flags

    fun isPumpRepaired(state: GameState): Boolean =
        FacilityId.IRRIGATION_PUMP in state.facilities

    fun isDamPowered(state: GameState): Boolean =
        FacilityId.HYDRO_DAM in state.facilities || "hydro_dam_powered" in state.flags

    // Physical gear: active when equipped in player slot OR carried in Pack (Ride/Backpack bonuses strictly require Equip Slot!)
    fun hasTool(state: GameState, tool: ItemId): Boolean =
        state.equippedHand == tool ||
            state.equippedBody == tool ||
            state.equippedRide == tool ||
            state.equippedBackpack == tool ||
            (state.pack[tool] ?: 0) > 0 ||
            tool in state.craftedTools

    fun hasToolInStash(state: GameState, tool: ItemId): Boolean =
        (state.stash[tool] ?: 0) > 0

    fun hasToolAnywhere(state: GameState, tool: ItemId): Boolean =
        hasTool(state, tool) || hasToolInStash(state, tool)

    fun ownedToolCount(state: GameState): Int =
        CraftToolRecipe.entries.count { hasToolAnywhere(state, it.tool) }

    fun hasUnlearnedBlueprintInPack(state: GameState): Boolean =
        state.pack.any { (item, qty) -> qty > 0 && isUnlearnedBlueprint(state, item) }

    fun hasBlueprintLearned(state: GameState, tool: ItemId): Boolean =
        tool in state.unlockedBlueprints || hasToolAnywhere(state, tool)

    fun missingGearReason(state: GameState, tool: ItemId): String {
        val name = L10n.itemName(tool)
        if (hasToolInStash(state, tool)) {
            return L10n.t(
                "$name is in your Garage Stash! Pack it into your Backpack first.",
                "$name ada di Gudang Garasi! Bawa dulu ke dalam Tas sebelum dipakai."
            )
        }
        val bp = ItemId.blueprintFor(tool)
        if (hasBlueprintLearned(state, tool)) {
            return L10n.t(
                "Requires $name in your Pack! Craft it at the Mercer Garage Workbench.",
                "Butuh $name di dalam Tas! Craft dulu di Meja Kerja Mercer Garage."
            )
        }
        if (bp != null && ownsBlueprintItem(state, bp)) {
            return L10n.t(
                "You have ${bp.displayName}! Open Pack → tap 'Learn Blueprint', then craft $name at Workbench.",
                "Kamu punya ${L10n.itemName(bp)}! Buka Tas → ketuk 'Pelajari Blueprint', lalu craft $name di Meja Kerja."
            )
        }
        val hint = bp?.let { L10n.itemSource(it) } ?: L10n.itemSource(tool)
        return L10n.t(
            "Requires $name in your Pack! Blueprint: $hint",
            "Butuh $name di dalam Tas! Blueprint: $hint"
        )
    }

    fun isCatfishPrimeTime(state: GameState): Boolean =
        state.location == LocationId.DAM ||
            state.weather == WeatherType.RAIN ||
            state.minuteOfDay >= 17 * 60 ||
            state.minuteOfDay < 7 * 60

    fun ownsBlueprintItem(state: GameState, bpItem: ItemId): Boolean =
        (state.pack[bpItem] ?: 0) > 0 || (state.stash[bpItem] ?: 0) > 0 || bpItem in state.questStash

    fun isUnlearnedBlueprint(state: GameState, item: ItemId): Boolean {
        val target = item.blueprintForTool ?: return false
        return !hasBlueprintLearned(state, target)
    }

    fun needsBlueprintDrop(state: GameState, bpItem: ItemId): Boolean {
        val target = bpItem.blueprintForTool ?: return false
        return !hasBlueprintLearned(state, target) && !ownsBlueprintItem(state, bpItem)
    }

    fun hasRainProtection(state: GameState): Boolean = hasTool(state, ItemId.RAINCOAT)

    fun hasPersonalCart(state: GameState): Boolean =
        state.equippedRide != null || FacilityId.FIELD_CART in state.facilities

    fun hasActiveLoanedCart(state: GameState): Boolean =
        state.cartLoanActiveDay == state.day && state.minuteOfDay < 18 * 60 && !hasPersonalCart(state)

    fun hasQuestProtectedBearingInPack(state: GameState): Boolean =
        !isPumpRepaired(state) && (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0

    fun hasQuestProtectedFuseInPack(state: GameState): Boolean =
        !isDamPowered(state) && (state.pack[ItemId.TURBINE_FUSE] ?: 0) > 0

    fun bestEdibleItem(state: GameState): ItemId? {
        // Never auto-suggest rare gourmet/high-value items unless hunger <= 40%!
        val priority = buildList {
            add(ItemId.BOAR_HUNTER_STEW)
            add(ItemId.CAMP_STEW)
            add(ItemId.ROASTED_VENISON)
            add(ItemId.SMOKED_FISH)
            add(ItemId.SMOKED_BOAR_JERKY)
            add(ItemId.GRILLED_BLUEGILL)
            add(ItemId.RATION)
            add(ItemId.BERRIES)
            add(ItemId.PRODUCE)
            if (state.hunger <= 40) {
                add(ItemId.GOLDEN_PERCH_FILLET)
                add(ItemId.CHANTERELLE_VENISON_SKILLET)
                add(ItemId.CHANTERELLE)
            }
        }
        for (item in priority) {
            val inPack = state.pack[item] ?: 0
            val inStash = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
            if (inPack > 0 || inStash > 0) return item
        }
        return null
    }

    fun bestDrinkableItem(state: GameState): ItemId? {
        val priority = buildList {
            add(ItemId.CLEAN_WATER_BOTTLE)
            add(ItemId.WILD_BERRY_JUICE)
            if (state.water <= 40 || isSoaked(state) || state.health <= 75) {
                add(ItemId.BERRY_HERBAL_TONIC)
            }
        }
        for (item in priority) {
            val inPack = state.pack[item] ?: 0
            val inStash = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
            if (inPack > 0 || inStash > 0) return item
        }
        return null
    }

    fun bestMedicalItem(state: GameState): ItemId? {
        val preferKit = state.health <= 55 || (isSoaked(state) && state.health < GameState.MAX_HEALTH)
        val order = if (preferKit) listOf(ItemId.FIRST_AID_KIT, ItemId.BANDAGE) else listOf(ItemId.BANDAGE, ItemId.FIRST_AID_KIT)
        for (item in order) {
            val inPack = state.pack[item] ?: 0
            val inStash = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
            if (inPack > 0 || inStash > 0) return item
        }
        return null
    }

    fun hasBandageAccessible(state: GameState): Boolean = bestMedicalItem(state) != null

    fun packWeightHalfLb(state: GameState): Int =
        state.pack.entries.sumOf { (item, qty) -> item.weightHalfLb * qty }

    fun packLimitHalfLb(state: GameState): Int {
        val strRank = state.skills[SkillId.STRENGTH] ?: 1
        val bpBase = state.equippedBackpack.backpackBaseWeightHalfLb.takeIf { it > 0 } ?: 32
        var halfLb = bpBase + (strRank - 1) * 8
        val rideBonus = state.equippedRide?.rideWeightHalfLbBonus ?: 0
        if (rideBonus > 0) {
            halfLb += rideBonus
        } else if (FacilityId.FIELD_CART in state.facilities || hasActiveLoanedCart(state)) {
            halfLb += 12 // +6 lb legacy/loaned cart
        }
        if (state.bruised) {
            halfLb -= 4 // -2 lb
        }
        return halfLb.coerceAtLeast(4)
    }

    fun slotsRequiredForQuantity(item: ItemId, qty: Int): Int =
        if (qty <= 0) 0 else (qty + item.maxStack - 1) / item.maxStack

    fun packSlotsUsed(state: GameState): Int =
        state.pack.entries.sumOf { (item, qty) -> slotsRequiredForQuantity(item, qty) }

    fun packSlotLimit(state: GameState): Int {
        val strRank = state.skills[SkillId.STRENGTH] ?: 1
        val bpSlots = state.equippedBackpack.backpackBaseSlots.takeIf { it > 0 } ?: 8
        var slots = bpSlots + 2 * (strRank - 1)
        val rideSlots = state.equippedRide?.rideSlotsBonus ?: 0
        if (rideSlots > 0) {
            slots += rideSlots
        } else if (FacilityId.FIELD_CART in state.facilities || hasActiveLoanedCart(state)) {
            slots += 4
        }
        return slots
    }

    fun packSlotsAfterAdding(state: GameState, item: ItemId, qty: Int): Int {
        if (qty <= 0) return packSlotsUsed(state)
        val currentQty = state.pack[item] ?: 0
        val currentItemSlots = slotsRequiredForQuantity(item, currentQty)
        val newItemSlots = slotsRequiredForQuantity(item, currentQty + qty)
        return packSlotsUsed(state) - currentItemSlots + newItemSlots
    }

    fun canFitInPack(state: GameState, item: ItemId, qty: Int): Boolean {
        if (qty <= 0) return true
        val weightOk = packWeightHalfLb(state) + item.weightHalfLb * qty <= packLimitHalfLb(state)
        val slotsOk = packSlotsAfterAdding(state, item, qty) <= packSlotLimit(state)
        return weightOk && slotsOk
    }

    fun maxQuantityFitInPack(state: GameState, item: ItemId, maxAvailable: Int): Int {
        if (maxAvailable <= 0) return 0
        val freeWeight = (packLimitHalfLb(state) - packWeightHalfLb(state)).coerceAtLeast(0)
        val maxByWeight = if (item.weightHalfLb > 0) freeWeight / item.weightHalfLb else maxAvailable
        val currentQty = state.pack[item] ?: 0
        val otherSlots = packSlotsUsed(state) - slotsRequiredForQuantity(item, currentQty)
        val allowedSlotsForItem = (packSlotLimit(state) - otherSlots).coerceAtLeast(0)
        val maxAddBySlots = (allowedSlotsForItem * item.maxStack - currentQty).coerceAtLeast(0)
        return minOf(maxAvailable, maxByWeight, maxAddBySlots)
    }

    fun packFitFailureReason(state: GameState, item: ItemId, qty: Int): String? {
        if (qty <= 0) return null
        val addWeight = item.weightHalfLb * qty
        val weightExceeds = packWeightHalfLb(state) + addWeight > packLimitHalfLb(state)
        val slotsAfter = packSlotsAfterAdding(state, item, qty)
        val slotLimit = packSlotLimit(state)
        val slotsExceed = slotsAfter > slotLimit
        return when {
            weightExceeds && slotsExceed ->
                "Exceeds weight limit (${GameClock.formatWeightHalfLb(packLimitHalfLb(state))} lb) and pack slots ($slotsAfter/$slotLimit)."
            weightExceeds ->
                "Exceeds ${GameClock.formatWeightHalfLb(packLimitHalfLb(state))} lb weight limit (needs ${GameClock.formatWeightHalfLb(addWeight)} lb free)."
            slotsExceed ->
                "No free backpack slots ($slotsAfter/$slotLimit needed; ${item.displayName} stacks up to ${item.maxStack}/slot)."
            else -> null
        }
    }

    fun isPackOverCapacity(state: GameState): Boolean =
        packWeightHalfLb(state) > packLimitHalfLb(state) || packSlotsUsed(state) > packSlotLimit(state)

    fun exchangeProduceFailureReason(state: GameState): String? {
        val produce = state.pack[ItemId.PRODUCE] ?: 0
        if (produce <= 0) {
            return "Bring at least 1 Produce in your pack to exchange for 1 Ration."
        }
        val oldSlots = packSlotsUsed(state)
        val afterPack = state.pack.toMutableMap()
        if (produce <= 1) afterPack.remove(ItemId.PRODUCE) else afterPack[ItemId.PRODUCE] = produce - 1
        afterPack[ItemId.RATION] = (afterPack[ItemId.RATION] ?: 0) + 1
        val newSlots = afterPack.entries.sumOf { (item, qty) -> slotsRequiredForQuantity(item, qty) }
        val slotLimit = packSlotLimit(state)
        if (newSlots > slotLimit && newSlots > oldSlots) {
            return "Needs 1 free backpack slot for Ration while keeping remaining Produce ($newSlots/$slotLimit slots). Free a slot first."
        }
        return null
    }

    fun canExchangeProduceForRation(state: GameState): Boolean =
        exchangeProduceFailureReason(state) == null

    fun buildPackGridSlots(
        state: GameState,
        sortByWeightDesc: Boolean = false,
        categoryFilter: ItemCategory? = null
    ): List<PackSlot> {
        val ordered = state.pack.entries
            .filter { (_, qty) -> qty > 0 }
            .filter { (item, _) -> categoryFilter == null || item.category == categoryFilter }
            .sortedWith(
                if (sortByWeightDesc) {
                    compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb * it.value }
                        .thenByDescending { it.key.weightHalfLb }
                        .thenBy { it.key.displayName }
                } else {
                    compareBy<Map.Entry<ItemId, Int>> { categorySortRank(it.key.category) }
                        .thenBy { it.key.displayName }
                }
            )

        val slots = mutableListOf<PackSlot>()
        var protectedBearingMarked = false
        var protectedFuseMarked = false
        for ((item, totalQty) in ordered) {
            var remaining = totalQty
            while (remaining > 0) {
                val stackQty = minOf(remaining, item.maxStack)
                val questProt = when {
                    item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && !protectedBearingMarked -> {
                        protectedBearingMarked = true
                        true
                    }
                    item == ItemId.TURBINE_FUSE && !isDamPowered(state) && !protectedFuseMarked -> {
                        protectedFuseMarked = true
                        true
                    }
                    isUnlearnedBlueprint(state, item) -> true
                    else -> false
                }
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = item,
                        quantity = stackQty,
                        maxStack = item.maxStack,
                        isQuestProtected = questProt
                    )
                )
                remaining -= stackQty
            }
        }

        val targetTotal = if (categoryFilter == null) {
            maxOf(packSlotLimit(state), slots.size)
        } else {
            val minGrid = ((slots.size + 3) / 4).coerceAtLeast(1) * 4
            maxOf(minGrid, 4)
        }
        while (slots.size < targetTotal) {
            slots.add(PackSlot(slotIndex = slots.size, item = null, quantity = 0, maxStack = 0))
        }
        return slots
    }

    fun buildStashGridSlots(
        state: GameState,
        sortByWeightDesc: Boolean = false,
        categoryFilter: ItemCategory? = null
    ): List<PackSlot> {
        val slots = mutableListOf<PackSlot>()
        // Quest stash items appear first with protected marker
        for (q in state.questStash.sortedBy { it.displayName }) {
            if (categoryFilter == null || q.category == categoryFilter) {
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = q,
                        quantity = 1,
                        maxStack = q.maxStack,
                        isQuestProtected = true
                    )
                )
            }
        }
        val ordered = state.stash.entries
            .filter { (_, qty) -> qty > 0 }
            .filter { (item, _) -> categoryFilter == null || item.category == categoryFilter }
            .sortedWith(
                if (sortByWeightDesc) {
                    compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb * it.value }
                        .thenBy { it.key.displayName }
                } else {
                    compareBy<Map.Entry<ItemId, Int>> { categorySortRank(it.key.category) }
                        .thenBy { it.key.displayName }
                }
            )
        for ((item, totalQty) in ordered) {
            var remaining = totalQty
            while (remaining > 0) {
                val stackQty = minOf(remaining, item.maxStack)
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = item,
                        quantity = stackQty,
                        maxStack = item.maxStack,
                        isQuestProtected = isUnlearnedBlueprint(state, item)
                    )
                )
                remaining -= stackQty
            }
        }
        val targetTotal = maxOf(8, ((slots.size + 3) / 4) * 4)
        while (slots.size < targetTotal) {
            slots.add(PackSlot(slotIndex = slots.size, item = null, quantity = 0, maxStack = 0))
        }
        return slots
    }

    private fun categorySortRank(cat: ItemCategory): Int = when (cat) {
        ItemCategory.QUEST -> 0
        ItemCategory.GEAR -> 1
        ItemCategory.SUPPLY -> 2
        ItemCategory.PRODUCE -> 3
        ItemCategory.MATERIAL -> 4
    }

    fun stashOrdinaryCount(state: GameState): Int = state.stash.values.sum()

    fun stashWeightHalfLb(state: GameState): Int =
        state.stash.entries.sumOf { (item, qty) -> item.weightHalfLb * qty } +
            state.questStash.sumOf { it.weightHalfLb }

    fun stashLimit(state: GameState): Int = when (facilityLevel(state, FacilityId.STASH_SHELVES)) {
        0 -> GameState.BASE_STASH_CAPACITY
        1 -> GameState.BASE_STASH_CAPACITY + GameState.SHELVES_BONUS_CAPACITY
        2 -> 120
        else -> 180
    }

    fun totalOwnedStock(state: GameState, item: ItemId): Int =
        stashStockOf(state, item) + (state.pack[item] ?: 0) +
            (if (state.equippedHand == item) 1 else 0) +
            (if (state.equippedBody == item) 1 else 0) +
            (if (state.equippedRide == item) 1 else 0) +
            (if (state.equippedBackpack == item) 1 else 0)

    fun canBuildOrUpgradeFacility(state: GameState, facility: FacilityId): Boolean {
        if (state.location != LocationId.GARAGE) return false
        if (facility == FacilityId.COUNTY_FOOTBRIDGE || facility == FacilityId.HYDRO_DAM) return false
        val level = facilityLevel(state, facility)
        if (level >= facility.maxLevel) return false
        if (level == 0) {
            if ((facility == FacilityId.IRRIGATION_PUMP || facility == FacilityId.FIELD_CART || facility == FacilityId.SOLAR_LAMP) &&
                FacilityId.WORKBENCH !in state.facilities
            ) return false
            if (facility == FacilityId.FIELD_CART && (state.skills[SkillId.MECHANICS] ?: 1) < 2 && !canUseJuneCartService(state)) {
                return false
            }
            if (state.cash < facility.cashCost) return false
            return facility.materials.all { (item, req) -> totalOwnedStock(state, item) >= req }
        }
        val spec = nextUpgradeSpec(state, facility) ?: return false
        if (state.cash < spec.cashCost) return false
        return spec.materials.all { (item, req) -> totalOwnedStock(state, item) >= req }
    }

    fun upgradeDurationMinutes(state: GameState, baseMinutes: Int): Int {
        val mech = state.skills[SkillId.MECHANICS] ?: 1
        var mins = if (mech >= 3) baseMinutes - 10 else baseMinutes
        if (isDamPowered(state)) mins -= 5
        return mins.coerceAtLeast(10)
    }

    fun canBuildFacilityAfterUnload(state: GameState, facility: FacilityId, useJuneService: Boolean = false): Boolean {
        if (state.location != LocationId.GARAGE || facility in state.facilities) return false
        if (facility == FacilityId.COUNTY_FOOTBRIDGE || facility == FacilityId.HYDRO_DAM) return false
        if ((facility == FacilityId.IRRIGATION_PUMP || facility == FacilityId.FIELD_CART || facility == FacilityId.SOLAR_LAMP) &&
            FacilityId.WORKBENCH !in state.facilities
        ) return false
        if (facility == FacilityId.FIELD_CART) {
            val mech = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJuneService && mech < 2) return false
            if (useJuneService && !canUseJuneCartService(state)) return false
        }
        val cashCost = if (facility == FacilityId.FIELD_CART) fieldCartCashCost(state, useJuneService) else facility.cashCost
        if (state.cash < cashCost) return false

        var needsUnload = false
        var ordinaryUnitsToUnload = 0
        for ((item, req) in facility.materials) {
            val inStash = stashStockOf(state, item)
            if (inStash < req) {
                val deficit = req - inStash
                val inPack = state.pack[item] ?: 0
                if (inPack < deficit) return false
                needsUnload = true
                val goesToQuestStash = (item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && ItemId.PUMP_BEARING !in state.questStash) ||
                    (item == ItemId.TURBINE_FUSE && !isDamPowered(state) && ItemId.TURBINE_FUSE !in state.questStash)
                ordinaryUnitsToUnload += if (goesToQuestStash) (deficit - 1).coerceAtLeast(0) else deficit
            }
        }
        if (!needsUnload) return false
        val freeStash = stashLimit(state) - stashOrdinaryCount(state)
        return freeStash >= ordinaryUnitsToUnload
    }

    fun activeEvent(state: GameState): EventId? =
        EventId.entries.firstOrNull { !it.isValleyEvent && it.isActive(state.day, state.minuteOfDay) }

    fun activeValleyEvent(state: GameState): EventId? =
        EventId.entries.firstOrNull { it.isValleyEvent && it.isActive(state.day, state.minuteOfDay) }

    fun allActiveEvents(state: GameState): List<EventId> =
        EventId.entries.filter { it.isActive(state.day, state.minuteOfDay) }

    fun weatherForDay(worldSeed: Long, day: Int): WeatherType {
        if (day <= 2) return WeatherType.CLEAR
        if (EventId.STORM_SURGE.isScheduledDay(day)) return WeatherType.RAIN
        val roll = deterministicRollPercent(worldSeed, day * 521L + 37L)
        return when {
            roll < 55 -> WeatherType.CLEAR
            roll < 80 -> WeatherType.RAIN
            else -> WeatherType.FOG
        }
    }

    fun isLowWaterOpen(state: GameState): Boolean =
        EventId.LOW_WATER.isActive(state.day, state.minuteOfDay)

    fun isQuarryCallActive(state: GameState): Boolean =
        EventId.QUARRY_CALL.isActive(state.day, state.minuteOfDay)

    fun isMarketRunActive(state: GameState): Boolean =
        EventId.MARKET_RUN.isActive(state.day, state.minuteOfDay)

    fun isDamSurgeActive(state: GameState): Boolean =
        EventId.DAM_SURGE.isActive(state.day, state.minuteOfDay)

    fun isStormSurgeActive(state: GameState): Boolean =
        EventId.STORM_SURGE.isActive(state.day, state.minuteOfDay)

    fun isTraderVisitActive(state: GameState): Boolean =
        EventId.TRADER_VISIT.isActive(state.day, state.minuteOfDay)

    fun isEventCompletedToday(state: GameState, event: EventId): Boolean =
        "${event.id}_${state.day}" in state.completedEventKeys

    fun npcLocation(state: GameState, npc: NpcId): LocationId {
        // Priority 1: Active event role
        when (npc) {
            NpcId.JUNE -> if (isLowWaterOpen(state)) return LocationId.RAIL_YARD
            NpcId.MAE -> if (isQuarryCallActive(state)) return LocationId.QUARRY
            NpcId.SILAS -> {
                if (isTraderVisitActive(state)) return LocationId.MARKET
                if (isDamSurgeActive(state)) return LocationId.DAM
                if (isStormSurgeActive(state)) return LocationId.WOODS
            }
            NpcId.ELI -> Unit
        }
        // Priority 2: Daily schedule
        val min = state.minuteOfDay
        return when (npc) {
            NpcId.JUNE -> when {
                min in (7 * 60) until (12 * 60) -> LocationId.GARAGE
                min in (12 * 60) until (18 * 60) -> LocationId.RAIL_YARD
                else -> LocationId.GARAGE
            }
            NpcId.ELI -> when {
                min in (7 * 60) until (17 * 60) -> LocationId.QUARRY
                min in (17 * 60) until (19 * 60) -> LocationId.MARKET
                else -> LocationId.GARAGE
            }
            NpcId.MAE -> when {
                min in (8 * 60) until (18 * 60) -> LocationId.MARKET
                else -> LocationId.GARAGE
            }
            NpcId.SILAS -> when {
                min in (7 * 60) until (12 * 60) -> LocationId.WOODS
                min in (12 * 60) until (17 * 60) -> LocationId.DAM
                else -> LocationId.MARKET
            }
        }
    }

    fun npcQuestIndicator(state: GameState, npc: NpcId): NpcQuestIndicator = when (npc) {
        NpcId.JUNE -> when {
            state.pendingShareDecision -> NpcQuestIndicator.TURN_IN
            "june.share.accept" in state.flags && "june.share.kept" !in state.flags && "june.share.broken" !in state.flags ->
                NpcQuestIndicator.ACTIVE
            isLowWaterOpen(state) && "june.share.kept" !in state.flags && "june.share.broken" !in state.flags && "june.share.declined_day_${state.day}" !in state.flags ->
                NpcQuestIndicator.NEW
            else -> NpcQuestIndicator.NONE
        }
        NpcId.ELI -> when {
            "eli.loan.overdue" in state.flags && (state.pack[ItemId.LUMBER] ?: 0) >= 2 -> NpcQuestIndicator.TURN_IN
            "eli.loan.overdue" in state.flags -> NpcQuestIndicator.ACTIVE
            state.cartLoanActiveDay == state.day && state.location == LocationId.QUARRY -> NpcQuestIndicator.TURN_IN
            state.cartLoanActiveDay == state.day -> NpcQuestIndicator.ACTIVE
            npcLocation(state, NpcId.ELI) == LocationId.QUARRY && !hasPersonalCart(state) && state.cartLoanUsedDay != state.day && state.minuteOfDay < 17 * 60 ->
                NpcQuestIndicator.NEW
            else -> NpcQuestIndicator.NONE
        }
        NpcId.MAE -> when {
            isQuarryCallActive(state) && !isEventCompletedToday(state, EventId.QUARRY_CALL) && (state.pack[ItemId.RATION] ?: 0) > 0 ->
                NpcQuestIndicator.TURN_IN
            state.quarryCallPromisedDay == state.day -> NpcQuestIndicator.ACTIVE
            isQuarryCallActive(state) && !isEventCompletedToday(state, EventId.QUARRY_CALL) -> NpcQuestIndicator.NEW
            "mae.free_aid_available" in state.flags && (state.health < GameState.MAX_HEALTH || state.bruised) -> NpcQuestIndicator.NEW
            else -> NpcQuestIndicator.NONE
        }
        NpcId.SILAS -> when {
            state.silasQuestStage == 1 && (state.pack[ItemId.FISH] ?: 0) >= 2 -> NpcQuestIndicator.TURN_IN
            state.silasQuestStage == 1 -> NpcQuestIndicator.ACTIVE
            state.silasQuestStage == 2 && (state.pack[ItemId.HERBS] ?: 0) >= 2 -> NpcQuestIndicator.TURN_IN
            state.silasQuestStage == 2 -> NpcQuestIndicator.ACTIVE
            state.silasQuestStage == 0 -> NpcQuestIndicator.NEW
            else -> NpcQuestIndicator.NONE
        }
    }

    fun residentsAt(state: GameState, location: LocationId): List<NpcId> =
        NpcId.entries.filter { npcLocation(state, it) == location }

    fun isMarketStaffed(state: GameState): Boolean =
        npcLocation(state, NpcId.MAE) == LocationId.MARKET &&
            state.minuteOfDay in (8 * 60) until (18 * 60)

    fun marketChalkboardText(state: GameState): String = when {
        isQuarryCallActive(state) ->
            "Mae is at the quarry. Returns at 3:00 PM. The drop box is open."
        state.minuteOfDay < 8 * 60 ->
            "Counter closed until 8:00 AM. The drop box is open."
        state.minuteOfDay >= 18 * 60 ->
            "Counter closed for the night. Opens 8:00 AM. The drop box is open."
        else ->
            "Counter is staffed by Mae until 6:00 PM."
    }

    fun searchStaminaCost(state: GameState): Int {
        var cost = 6
        if (isRested(state)) cost -= 2
        if (isSoaked(state)) cost += 2
        if (isHungry(state)) cost += 1
        if (isThirsty(state)) cost += 1
        return cost.coerceAtLeast(0)
    }

    fun mineStaminaCost(state: GameState): Int {
        var cost = 8
        if (isRested(state)) cost -= 2
        if (hasTool(state, ItemId.IRON_AXE)) cost -= 2
        if (isHungry(state)) cost += 1
        if (isThirsty(state)) cost += 1
        return cost.coerceAtLeast(1)
    }

    fun chopStaminaCost(state: GameState): Int {
        var cost = 7
        if (isRested(state)) cost -= 2
        if (hasTool(state, ItemId.IRON_AXE)) cost -= 2
        if (isHungry(state)) cost += 1
        if (isThirsty(state)) cost += 1
        return cost.coerceAtLeast(1)
    }

    fun huntStaminaCost(state: GameState): Int {
        var cost = 8
        if (isRested(state)) cost -= 2
        if (isHungry(state)) cost += 1
        if (isThirsty(state)) cost += 1
        return cost.coerceAtLeast(2)
    }

    fun rollFishingSpecies(state: GameState, isPerfect: Boolean = false): ItemId {
        val countToday = if (state.fishedDay == state.day) state.fishCountToday else 0
        val speciesRoll = deterministicRollPercent(state.worldSeed, state.day * 829L + countToday * 43L + state.location.ordinal * 7L)
        val (blueOdds, catOdds, _) = fishingSpeciesOdds(state, isPerfect)
        return when {
            speciesRoll < blueOdds -> ItemId.BLUEGILL
            speciesRoll < blueOdds + catOdds -> ItemId.FISH
            else -> ItemId.YELLOW_PERCH
        }
    }

    fun rollHuntPrey(state: GameState): HuntPrey {
        val countToday = if (state.huntedDay == state.day) state.huntsToday else 0
        val roll = deterministicRollPercent(state.worldSeed, state.day * 947L + countToday * 53L + state.lastActionId * 7L)
        val boarOdds = if (state.weather != WeatherType.CLEAR || state.minuteOfDay >= 16 * 60) 48 else 35
        return if (roll < boarOdds) HuntPrey.BOAR else HuntPrey.DEER
    }

    fun forageStaminaCost(state: GameState): Int {
        var cost = 5
        if (isRested(state)) cost -= 2
        if (isSoaked(state)) cost += 1
        if (isHungry(state)) cost += 1
        return cost.coerceAtLeast(1)
    }

    fun fishStaminaCost(state: GameState): Int {
        var cost = 5
        if (isRested(state)) cost -= 2
        if (isHungry(state)) cost += 1
        return cost.coerceAtLeast(1)
    }

    fun salvageDamStaminaCost(state: GameState): Int {
        var cost = 7
        if (isRested(state)) cost -= 2
        if (isSoaked(state)) cost += 2
        if (isHungry(state)) cost += 1
        return cost.coerceAtLeast(1)
    }

    fun walkPlan(state: GameState, destination: LocationId): RoutePlan =
        CountyGraph.findShortestRoute(
            from = state.location,
            to = destination,
            bridgeOpen = isBridgeOpen(state),
            wellFed = isWellFed(state)
        )

    fun buildDurationMinutes(state: GameState, facility: FacilityId): Int {
        if (facility == FacilityId.COUNTY_FOOTBRIDGE || facility == FacilityId.HYDRO_DAM) return facility.baseMinutes
        val mech = state.skills[SkillId.MECHANICS] ?: 1
        var mins = if (mech >= 3) facility.baseMinutes - 10 else facility.baseMinutes
        if (isDamPowered(state)) mins -= 5
        return mins.coerceAtLeast(10)
    }

    fun fieldCartCashCost(state: GameState, useJuneService: Boolean): Int =
        if (useJuneService) FacilityId.FIELD_CART.cashCost + 5 else FacilityId.FIELD_CART.cashCost

    fun canUseJuneCartService(state: GameState): Boolean =
        (state.npcTrust[NpcId.JUNE] ?: 0) >= 1

    fun pushBackSuccessPercent(state: GameState): Int = when (state.skills[SkillId.STRENGTH] ?: 1) {
        1 -> 50
        2 -> 65
        else -> 80
    }

    fun stashStockOf(state: GameState, item: ItemId): Int {
        val ordinary = state.stash[item] ?: 0
        val quest = if (item in state.questStash) 1 else 0
        return ordinary + quest
    }

    fun totalRationsAccessible(state: GameState): Int {
        val packQty = state.pack[ItemId.RATION] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[ItemId.RATION] ?: 0) else 0
        return packQty + stashQty
    }

    fun totalSeedsAtGarage(state: GameState): Int =
        (state.stash[ItemId.SEED_PACKET] ?: 0) + (state.pack[ItemId.SEED_PACKET] ?: 0)

    fun canAffordWalkHome(state: GameState): Boolean {
        if (state.location == LocationId.GARAGE) return true
        val homePlan = walkPlan(state, LocationId.GARAGE)
        return state.stamina >= homePlan.totalStamina
    }

    fun needsRescue(state: GameState): Boolean {
        if (state.health <= 0) return true
        if (state.location == LocationId.GARAGE) return false
        return !canAffordWalkHome(state)
    }

    fun previewRescueLoss(state: GameState): RescueLossPreview {
        val eligible = mutableMapOf<ItemId, Int>()
        val protectedLabels = mutableListOf("Wallet ($${state.cash})", "Basic Tools")
        var protectedBearingUsed = false
        var protectedFuseUsed = false

        for ((item, qty) in state.pack) {
            if (qty <= 0) continue
            if (item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && !protectedBearingUsed) {
                protectedBearingUsed = true
                protectedLabels.add("Pump Bearing (quest item)")
                if (qty > 1) {
                    eligible[item] = qty - 1
                }
            } else if (item == ItemId.TURBINE_FUSE && !isDamPowered(state) && !protectedFuseUsed) {
                protectedFuseUsed = true
                protectedLabels.add("Heavy Fuse (quest item)")
                if (qty > 1) {
                    eligible[item] = qty - 1
                }
            } else if (isUnlearnedBlueprint(state, item)) {
                protectedLabels.add("${item.displayName} (blueprint)")
                if (qty > 1) {
                    eligible[item] = qty - 1
                }
            } else if (item.isEquipTool) {
                protectedLabels.add("${L10n.itemName(item)} (${L10n.t("gear", "alat")})")
            } else {
                eligible[item] = qty
            }
        }

        val totalUnits = eligible.values.sum()
        var toLose = totalUnits / 2 // rounded down
        val lost = linkedMapOf<ItemId, Int>()

        val sorted = eligible.entries.sortedWith(
            compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb }
                .thenBy { it.key.id }
        )

        for ((item, qty) in sorted) {
            if (toLose <= 0) break
            val take = minOf(qty, toLose)
            if (take > 0) {
                lost[item] = take
                toLose -= take
            }
        }

        return RescueLossPreview(
            totalEligibleUnits = totalUnits,
            unitsLostCount = lost.values.sum(),
            itemsLost = lost,
            protectedItems = protectedLabels
        )
    }

    fun supplyOrderMaterial(day: Int): ItemId = when (((day - 1).coerceAtLeast(0) / 3) % 3) {
        0 -> ItemId.LUMBER
        1 -> ItemId.SCRAP
        else -> ItemId.STONE
    }

    fun gardenStatusSummary(state: GameState): String {
        if (FacilityId.GARDEN_BED !in state.facilities) return "Build a Garden Bed to start growing crops."
        val g = state.garden
        val reqTicks = gardenTicksRequired(state)
        val yieldQty = gardenHarvestQty(state)
        return when {
            !g.hasCrop -> "Empty plot. Next action: Plant 1 Seed Packet (10 min, 2 stamina)."
            g.growthTicks >= reqTicks -> "Ripe crop! Next action: Harvest $yieldQty Tomatoes (10 min, 2 stamina)."
            g.wateredToday -> {
                val remaining = (reqTicks - g.growthTicks).coerceAtLeast(1)
                "Watered today (${g.growthTicks}/$reqTicks growth). Expected harvest: Day ${state.day + remaining}."
            }
            isPumpRepaired(state) -> {
                val remaining = (reqTicks - g.growthTicks).coerceAtLeast(1)
                "Dry today (${g.growthTicks}/$reqTicks). Water now for Day ${state.day + remaining}, or pump waters at dawn (Day ${state.day + remaining + 1})."
            }
            else -> {
                val remaining = (reqTicks - g.growthTicks).coerceAtLeast(1)
                "Dry plot (${g.growthTicks}/$reqTicks). Next action: Water plot (10 min, 2 stamina). Expected harvest: Day ${state.day + remaining}."
            }
        }
    }

    fun footbridgeRemaining(state: GameState): Map<String, Int> = mapOf(
        "lumber" to (12 - state.footbridgeLumber).coerceAtLeast(0),
        "stone" to (8 - state.footbridgeStone).coerceAtLeast(0),
        "scrap" to (6 - state.footbridgeScrap).coerceAtLeast(0),
        "cash" to (35 - state.footbridgeCash).coerceAtLeast(0)
    )

    fun isFootbridgeReadyToBuild(state: GameState): Boolean =
        isPumpRepaired(state) &&
            state.harvestCount >= 1 &&
            !isBridgeOpen(state) &&
            state.footbridgeLumber >= 12 &&
            state.footbridgeStone >= 8 &&
            state.footbridgeScrap >= 6 &&
            state.footbridgeCash >= 35

    fun deterministicRollPercent(worldSeed: Long, salt: Long): Int {
        var z = worldSeed xor (salt * -7046029254386353131L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        return ((z ushr 1) % 100L).toInt()
    }

    /**
     * Predicts the deterministic ordinary yard spot loot for Insight Rank 2/3 clues
     * and actual search rolls so clues always match actual rolls.
     */
    fun rollOrdinarySpotLoot(worldSeed: Long, day: Int, spotIndex: Int): Pair<Map<ItemId, Int>, Int> {
        val roll = deterministicRollPercent(worldSeed, day * 97L + spotIndex * 13L + 7L)
        return when {
            roll < 50 -> mapOf(ItemId.SCRAP to 2) to 0       // 50% for 2 scrap ($4 value)
            roll < 80 -> mapOf(ItemId.RATION to 1) to 0      // 30% for 1 ration ($3 value, 15 stamina)
            else -> emptyMap<ItemId, Int>() to 3             // 20% for $3 loose change
        }
    }

    fun spotClueLabel(worldSeed: Long, day: Int, spotIndex: Int): String {
        val (items, cash) = rollOrdinarySpotLoot(worldSeed, day, spotIndex)
        return when {
            cash > 0 -> "Clue: Heavy coin jar rattling inside (Loose Change)."
            ItemId.RATION in items -> "Clue: Sealed tin cans stacked dry (Ration)."
            else -> "Clue: Bent metal brackets and bolts (Scrap)."
        }
    }

    fun spotValueScore(worldSeed: Long, day: Int, spotIndex: Int): Int {
        val (items, cash) = rollOrdinarySpotLoot(worldSeed, day, spotIndex)
        return when {
            ItemId.SCRAP in items -> 4 // 2 scrap = $4 value
            ItemId.RATION in items -> 3 // 1 ration = $3 value
            cash > 0 -> 3
            else -> 0
        }
    }

    fun damRemaining(state: GameState): Map<String, Int> = mapOf(
        "fuse" to (1 - state.damFuse).coerceAtLeast(0),
        "copper" to (6 - state.damCopper).coerceAtLeast(0),
        "battery" to (4 - state.damBattery).coerceAtLeast(0),
        "scrap" to (8 - state.damScrap).coerceAtLeast(0),
        "cash" to (40 - state.damCash).coerceAtLeast(0)
    )

    fun isDamReadyToRestore(state: GameState): Boolean =
        !isDamPowered(state) &&
            state.damFuse >= 1 &&
            state.damCopper >= 6 &&
            state.damBattery >= 4 &&
            state.damScrap >= 8 &&
            state.damCash >= 40

    fun dailyJobForDay(worldSeed: Long, day: Int): DailyJobData {
        val pool = listOf(
            DailyJobData(day, ItemId.FISH, 2, 17, "Fresh River Catfish", "Antar 2 Lele Sungai"),
            DailyJobData(day, ItemId.BERRIES, 3, 10, "Wild Redberry Basket", "Antar 3 Beri Merah"),
            DailyJobData(day, ItemId.HERBS, 2, 12, "Clinic Yarrow Supply", "Antar 2 Daun Yarrow"),
            DailyJobData(day, ItemId.COPPER_WIRE, 2, 15, "Spare Copper Coils", "Antar 2 Gulungan Tembaga"),
            DailyJobData(day, ItemId.SMOKED_FISH, 1, 12, "Smoked Trail Catfish", "Antar 1 Lele Asap"),
            DailyJobData(day, ItemId.BANDAGE, 1, 11, "Emergency Herbal Gauze", "Antar 1 Perban Kasa"),
            DailyJobData(day, ItemId.BLUEGILL, 3, 14, "Bluegill Fry Basket", "Antar 3 Ikan Bluegill"),
            DailyJobData(day, ItemId.YELLOW_PERCH, 2, 30, "Golden Perch Catch", "Antar 2 Ikan Perch Kuning"),
            DailyJobData(day, ItemId.CHANTERELLE, 2, 28, "Wild Chanterelle Order", "Antar 2 Jamur Chanterelle"),
            DailyJobData(day, ItemId.SHEET_METAL, 2, 28, "Sheet Metal Patching", "Antar 2 Pelat Baja"),
            DailyJobData(day, ItemId.RIVER_SAND, 3, 14, "Masonry River Sand", "Antar 3 Pasir Sungai"),
            DailyJobData(day, ItemId.IRON_BAR, 2, 28, "Forged Iron Bars", "Antar 2 Batangan Besi"),
            DailyJobData(day, ItemId.CLEAR_GLASS, 2, 20, "Clear Window Glass", "Antar 2 Kaca Bening"),
            DailyJobData(day, ItemId.ROASTED_VENISON, 2, 26, "Roasted Venison Plates", "Antar 2 Rusa Panggang")
        )
        val idx = deterministicRollPercent(worldSeed, day * 419L + 11L) % pool.size
        return pool[idx]
    }

    /**
     * Exact single-hook fishing species percentages (always sum to 100% -> 1 cast = 1 fish!).
     * Returns Triple(bluegillPct, catfishPct, perchPct).
     */
    fun fishingSpeciesOdds(state: GameState, isPerfect: Boolean): Triple<Int, Int, Int> {
        val wetOrDusk = state.weather == WeatherType.RAIN || state.minuteOfDay >= 17 * 60
        var (blue, cat, perch) = when {
            state.location == LocationId.DAM && wetOrDusk ->
                if (isPerfect) Triple(5, 50, 45) else Triple(15, 60, 25)
            state.location == LocationId.DAM ->
                if (isPerfect) Triple(15, 40, 45) else Triple(30, 40, 30)
            wetOrDusk ->
                if (isPerfect) Triple(10, 55, 35) else Triple(25, 60, 15)
            else ->
                if (isPerfect) Triple(25, 40, 35) else Triple(55, 30, 15)
        }
        // Gentle quest assist during Silas Stage 1 if player still needs River Catfish
        if (state.silasQuestStage == 1 && (state.pack[ItemId.FISH] ?: 0) < 2 && blue >= 10) {
            blue -= 10
            cat += 10
        }
        return Triple(blue, cat, perch)
    }

    /**
     * Authoritative per-map Drop Rate Guide displayed in Buku Panduan / Guide.
     * Kept 100% synced with GameEngine drop rolls and sell prices!
     */
    fun dropTableForLocation(loc: LocationId): List<MapDropEntry> = when (loc) {
        LocationId.GARAGE -> listOf(
            MapDropEntry(ItemId.PRODUCE, "Garden Bed Harvest", "Panen Kebun Sayur", "100% (3× Lv.1 · 4× Lv.2 · 1 dawn Lv.3)", "100% (3× Lv.1 · 4× Lv.2 · 1 fajar Lv.3)"),
            MapDropEntry(ItemId.IRON_BAR, "Smelter Kiln", "Tungku Smelter", "2 Iron Ore + 1 Planks (+25–40% bonus Lv.2–3)", "2 Bijih Besi + 1 Papan (+25–40% bonus Lv.2–3)"),
            MapDropEntry(ItemId.CLEAR_GLASS, "Smelter Kiln", "Tungku Smelter", "2 River Sand + 1 Planks (→ 2 Bottles)", "2 Pasir Sungai + 1 Papan (→ 2 Botol)"),
            MapDropEntry(ItemId.CLEAN_WATER_BOTTLE, "Rain Barrel / Stove", "Tong Hujan / Kompor", "Free Rain Barrel refill or boil Empty Bottle", "Isi gratis Tong Hujan atau rebus Botol Kosong"),
            MapDropEntry(ItemId.WILD_BERRY_JUICE, "Camp Stove Lv.1–2", "Kompor Lv.1–2", "2 Redberries + Clean Water (+Yarrow for Tonic)", "2 Beri + Air Bersih (+Yarrow utk Tonik)")
        )
        LocationId.MARKET -> listOf(
            MapDropEntry(ItemId.CLEAN_WATER_BOTTLE, "Bell's Market Shop", "Toko Bell's Market", "Buy $3 (+50% Water, keeps Bottle)", "Beli $3 (+50% Haus, botol kembali)"),
            MapDropEntry(ItemId.FIRST_AID_KIT, "Bell's Market Shop", "Toko Bell's Market", "Buy $14 (+70 HP, +15⚡, cures all)", "Beli $14 (+70 HP, +15⚡, sembuh total)"),
            MapDropEntry(ItemId.SEED_PACKET, "Bell's Market Shop", "Toko Bell's Market", "Buy $2 (8 AM–6 PM)", "Beli $2 (08:00–18:00)"),
            MapDropEntry(ItemId.RATION, "Bell's Market Shop", "Toko Bell's Market", "Buy $3 or Trade 1 Tomato", "Beli $3 atau Tukar 1 Tomat"),
            MapDropEntry(ItemId.BANDAGE, "Bell's Market Shop", "Toko Bell's Market", "Buy $6 (+30 HP, clears Bruised)", "Beli $6 (+30 HP, sembuh Bruised)"),
            MapDropEntry(ItemId.PUMP_BEARING, "Bell's Market Shop", "Toko Bell's Market", "Buy $12 (spare part)", "Beli $12 (suku cadang)"),
            MapDropEntry(ItemId.BP_FISHING_ROD, "Daily Market Jobs", "Kontrak Harian Market", "100% on 2nd Job completed", "100% selesai Kontrak ke-2")
        )
        LocationId.QUARRY -> listOf(
            MapDropEntry(ItemId.IRON_ORE, "Mine Iron Vein", "Tambang Bijih Besi", "100% (2×; +1 PERFECT · Smelts to Iron Bar)", "100% (2×; +1 PERFECT · Lebur jadi Besi Bar)"),
            MapDropEntry(ItemId.LUMBER, "Mine / Gather", "Tambang / Kumpul", "100% (2×, 3× Hatchet, +1 PERFECT)", "100% (2×, 3× Kapak, +1 PERFECT)"),
            MapDropEntry(ItemId.SCRAP, "Mine Scrap", "Tambang Besi", "100% (2×; +1 PERFECT)", "100% (2×; +1 PERFECT)"),
            MapDropEntry(ItemId.STONE, "Mine Slate", "Tambang Batu Slate", "100% (2×; +1 PERFECT)", "100% (2×; +1 PERFECT)"),
            MapDropEntry(ItemId.RIVER_SAND, "Side-drop (Slate/Ore)", "Sampingan (Batu/Bijih)", "35% Slate (50%★) · 18% Iron Ore", "35% Batu (50%★) · 18% Bijih Besi"),
            MapDropEntry(ItemId.SHEET_METAL, "Side-drop (Scrap/Slate)", "Sampingan (Besi/Batu)", "Scrap 12% (22%★) · Slate 8% (15%★)", "Besi 12% (22%★) · Batu 8% (15%★)"),
            MapDropEntry(ItemId.BP_IRON_AXE, "Rare Blueprint", "Blueprint Langka", "10% base + pity + PERFECT", "10% dasar + pity + PERFECT")
        )
        LocationId.RAIL_YARD -> listOf(
            MapDropEntry(ItemId.BLUEGILL, "Dock Fishing (1 fish)", "Memancing (1 ikan)", "55% Day (25%★) · 25% Rain/Dusk", "55% Siang (25%★) · 25% Hujan/Sore"),
            MapDropEntry(ItemId.FISH, "Dock Fishing (1 fish)", "Memancing (1 ikan)", "30% Day (40%★) · 60% Rain/Dusk", "30% Siang (40%★) · 60% Hujan/Sore"),
            MapDropEntry(ItemId.YELLOW_PERCH, "Dock Fishing (1 fish)", "Memancing (1 ikan)", "15% Normal · 35% PERFECT!", "15% Biasa · 35% PERFECT!"),
            MapDropEntry(ItemId.RIVER_SAND, "Dredge / Low Water", "Kerukan / Low Water", "18% Fish (28% Low) · 20% Crate", "18% Mancing (28% Low) · 20% Peti"),
            MapDropEntry(ItemId.SCRAP, "Crates & Boxcar", "Peti & Gerbong", "50% Crate (2×) · 10% Fish Dredge", "50% Peti (2×) · 10% Kerukan"),
            MapDropEntry(ItemId.RATION, "Ordinary Crates", "Peti Biasa", "30% Crate (1×)", "30% Peti (1×)"),
            MapDropEntry(ItemId.SHEET_METAL, "Crates & Boxcar", "Peti & Gerbong Biru", "Crate 12% (22%★) · Boxcar 30% (50%★)", "Peti 12% (22%★) · Gerbong 30% (50%★)"),
            MapDropEntry(ItemId.PUMP_BEARING, "Blue Boxcar", "Gerbong Biru", "100% Low Water (7–12) if needed", "100% Low Water (7–12) jika perlu"),
            MapDropEntry(ItemId.BP_RAINCOAT, "Crates & Boxcar", "Peti & Gerbong", "10% Clear · 22% Rain + pity", "10% Cerah · 22% Hujan + pity")
        )
        LocationId.WOODS -> listOf(
            MapDropEntry(ItemId.RAW_VENISON, "Hunt Deer (Bow)", "Berburu Rusa (Busur)", "52–65% Hunt (1–2× + 1 Leather)", "52–65% Berburu (1–2× + 1 Kulit)"),
            MapDropEntry(ItemId.RAW_BOAR_MEAT, "Hunt Wild Boar (Bow)", "Berburu Babi (Busur)", "35–48% Hunt (1–2× + 2 Leather · Risky!)", "35–48% Berburu (1–2× + 2 Kulit · Agresif!)"),
            MapDropEntry(ItemId.RAW_LEATHER, "Woods Hunting", "Berburu di Hutan", "100% on Hunt hit (Deer ×1 · Boar ×2)", "100% kena buruan (Rusa ×1 · Babi ×2)"),
            MapDropEntry(ItemId.LUMBER, "Chop Pine Trees", "Tebang Pinus", "100% (3×; +1 Hatchet/Storm/★)", "100% (3×; +1 Kapak/Badai/★)"),
            MapDropEntry(ItemId.BERRIES, "Forest Forage", "Forage Hutan", "82% combined (1–2× + Fog/★)", "82% gabungan (1–2× + Kabut/★)"),
            MapDropEntry(ItemId.HERBS, "Forest Forage", "Forage Hutan", "55% combined (1× + Fog/★)", "55% gabungan (1× + Kabut/★)"),
            MapDropEntry(ItemId.SEED_PACKET, "Forest Forage", "Forage Hutan", "18% (1× Tomato Seeds)", "18% (1× Bibit Tomat)"),
            MapDropEntry(ItemId.CHANTERELLE, "Forage ONLY (Damp)", "KHUSUS Forage Hutan", "10% Clear (15%★) · 35% Rain/Fog (55%★)", "10% Cerah (15%★) · 35% Hujan/Kabut (55%★)"),
            MapDropEntry(ItemId.RATION, "Wire Snare Trap", "Jerat Kawat (Besok)", "100% (1× Ration + 2× Berries)", "100% (1× Ransum + 2× Beri)"),
            MapDropEntry(ItemId.BP_SNARE_TRAP, "Rare Blueprint", "Blueprint Langka", "12% Clear · 25% Storm + pity", "12% Cerah · 25% Badai + pity")
        )
        LocationId.DAM -> listOf(
            MapDropEntry(ItemId.YELLOW_PERCH, "Dam Fishing (1 fish)", "Memancing (1 ikan)", "30% Clear/Fog · 45% PERFECT!", "30% Cerah/Kabut · 45% PERFECT!"),
            MapDropEntry(ItemId.FISH, "Dam Fishing (1 fish)", "Memancing (1 ikan)", "40% Clear · 60% Rain/Dusk (50%★)", "40% Cerah · 60% Hujan/Sore (50%★)"),
            MapDropEntry(ItemId.BLUEGILL, "Dam Fishing (1 fish)", "Memancing (1 ikan)", "30% Clear · 5–15% Rain/PERFECT", "30% Cerah · 5–15% Hujan/PERFECT"),
            MapDropEntry(ItemId.COPPER_WIRE, "Turbine Salvage", "Salvage Turbin", "85% Salvage (1–2×) · 12% Fish", "85% Salvage (1–2×) · 12% Mancing"),
            MapDropEntry(ItemId.BATTERY_CELL, "Turbine Salvage", "Salvage Turbin", "50% Salvage (1–2× + Lantern)", "50% Salvage (1–2× + Lentera)"),
            MapDropEntry(ItemId.SHEET_METAL, "Salvage / Fish Dredge", "Salvage / Kerukan", "Salvage 18% (+10% Lamp/+12%★) · Fish 6% (12%★)", "Salvage 18% (+10% Lampu/+12%★) · Mancing 6% (12%★)"),
            MapDropEntry(ItemId.RIVER_SAND, "Dam Fishing Dredge", "Kerukan Mancing", "12% side-drop (1×)", "12% sampingan (1×)"),
            MapDropEntry(ItemId.TURBINE_FUSE, "Turbine Salvage", "Salvage Turbin", "100% 1st salvage / Dam Surge", "100% salvage ke-1 / Dam Surge"),
            MapDropEntry(ItemId.BP_LANTERN, "Rare Blueprint", "Blueprint Langka", "12% Normal · 30% Dam Surge", "12% Biasa · 30% Dam Surge")
        )
    }

    fun selectDialogueNode(
        state: GameState,
        npc: NpcId,
        allNodes: List<DialogueNodeData>
    ): DialogueNodeData {
        if (npc == NpcId.SILAS) {
            return buildSilasDialogue(state)
        }
        val byNpc = allNodes.filter { it.speaker == npc }
        fun byId(id: String) = byNpc.firstOrNull { it.id == id }

        return when (npc) {
            NpcId.JUNE -> when {
                "june.share.broken" in state.flags -> byId("june_broken")
                "june.share.kept" in state.flags -> byId("june_kept")
                isLowWaterOpen(state) && "june.share.accept" !in state.flags && "june.share.declined_day_${state.day}" !in state.flags ->
                    byId("june_offer")
                else -> byId("june_default")
            }
            NpcId.ELI -> when {
                "eli.loan.overdue" in state.flags -> byId("eli_broken")
                "eli.loan.kept" in state.flags -> byId("eli_kept")
                npcLocation(state, NpcId.ELI) == LocationId.QUARRY &&
                    state.minuteOfDay < 17 * 60 &&
                    !hasPersonalCart(state) &&
                    state.cartLoanUsedDay != state.day ->
                    byId("eli_offer")
                else -> byId("eli_default")
            }
            NpcId.MAE -> when {
                isQuarryCallActive(state) && !isEventCompletedToday(state, EventId.QUARRY_CALL) ->
                    byId("mae_offer")
                "mae.delivery.broken" in state.flags -> byId("mae_broken")
                "mae.delivery.kept" in state.flags -> byId("mae_kept")
                else -> byId("mae_default")
            }
            NpcId.SILAS -> buildSilasDialogue(state)
        } ?: byNpc.first { it.condition == "always" }
    }

    private fun buildSilasDialogue(state: GameState): DialogueNodeData {
        val fishQty = state.pack[ItemId.FISH] ?: 0
        val herbQty = state.pack[ItemId.HERBS] ?: 0
        val fuseOwned = state.damFuse >= 1 || (state.pack[ItemId.TURBINE_FUSE] ?: 0) > 0 || ItemId.TURBINE_FUSE in state.questStash || isDamPowered(state)
        val offerRaincoatBp = needsBlueprintDrop(state, ItemId.BP_RAINCOAT)

        return when (state.silasQuestStage) {
            0 -> DialogueNodeData(
                id = "silas_intro",
                speaker = NpcId.SILAS,
                expression = "neutral",
                condition = "silas.stage0",
                line = L10n.t(
                    "Name's Silas. I run a skiff down from the north spillway. Take my Willow Fishing Rod blueprint, bring me 2 River Catfish, and I'll trade you 2 Copper Coils + $10 + my Wire Snare schematic!",
                    "Saya Silas, pedagang perahu dari bendungan utara. Ambil Blueprint Joran Pancing ini, bawakan 2 Lele Sungai, saya tukar 2 Gulungan Tembaga + $10 + Blueprint Jerat Kawat!"
                ),
                choices = listOf(
                    DialogueChoiceData(
                        L10n.t("Accept: Get Fishing Rod Blueprint", "Terima Misi: Dapat Blueprint Joran"),
                        "silas.quest1.accept"
                    ),
                    DialogueChoiceData(
                        L10n.t("Buy 1 Copper Coil ($6)", "Beli 1 Gulungan Tembaga ($6)"),
                        "silas.buy.copper"
                    ),
                    DialogueChoiceData(
                        L10n.t("Buy 1 Dry-Cell Battery ($8)", "Beli 1 Baterai 6V ($8)"),
                        "silas.buy.battery"
                    )
                )
            )
            1 -> DialogueNodeData(
                id = "silas_stage1",
                speaker = NpcId.SILAS,
                expression = if (fishQty >= 2) "relieved" else "neutral",
                condition = "silas.stage1",
                line = L10n.t(
                    "Got those 2 River Catfish yet? Learn the Blueprint in Pack, craft a Willow Fishing Rod, carry it in Pack, and fish at dusk or in rain for best catches!",
                    "Sudah dapat 2 Lele Sungai? Pelajari Blueprint di Tas, craft Joran Pancing, bawa di Tas, lalu memancing — lele paling aktif saat hujan, senja, atau di Bendungan Tua!"
                ),
                choices = buildList {
                    if (fishQty >= 2) {
                        add(
                            DialogueChoiceData(
                                L10n.t("Hand over 2 Catfish → 2 Copper + $10 + Snare BP", "Serahkan 2 Lele → 2 Tembaga + $10 + BP Jerat"),
                                "silas.quest1.deliver"
                            )
                        )
                    }
                    if (offerRaincoatBp) {
                        add(DialogueChoiceData(L10n.t("Buy Blueprint: Yellow Oilskin Coat ($18)", "Beli Blueprint: Jas Hujan ($18)"), "silas.buy.bp_raincoat"))
                    }
                    add(DialogueChoiceData(L10n.t("Buy 1 Copper Coil ($6)", "Beli 1 Gulungan Tembaga ($6)"), "silas.buy.copper"))
                    if (!fuseOwned) {
                        add(DialogueChoiceData(L10n.t("Buy Ceramic Fuse ($18)", "Beli Sekring Keramik ($18)"), "silas.buy.fuse"))
                    } else {
                        add(DialogueChoiceData(L10n.t("Buy 1 Dry-Cell Battery ($8)", "Beli 1 Baterai 6V ($8)"), "silas.buy.battery"))
                    }
                }
            )
            2 -> DialogueNodeData(
                id = "silas_stage2",
                speaker = NpcId.SILAS,
                expression = if (herbQty >= 2) "relieved" else "neutral",
                condition = "silas.stage2",
                line = L10n.t(
                    "Good haul! One more trade: bring 2 Wild Yarrow from Pine Ridge Woods and I'll give you 2 Dry-Cell Batteries, Catfish Tomato Stew, and a Brass Oil Lantern Blueprint.",
                    "Mantap! Satu misi lagi: bawakan 2 Daun Yarrow dari Hutan Pine Ridge, saya kasih 2 Baterai 6V, Sup Lele Tomat, dan Blueprint Lentera Minyak."
                ),
                choices = buildList {
                    if (herbQty >= 2) {
                        add(
                            DialogueChoiceData(
                                L10n.t("Hand over 2 Yarrow → 2 Batteries + Stew + Lantern BP", "Serahkan 2 Yarrow → 2 Baterai + Sup + BP Lentera"),
                                "silas.quest2.deliver"
                            )
                        )
                    }
                    if (offerRaincoatBp) {
                        add(DialogueChoiceData(L10n.t("Buy Blueprint: Yellow Oilskin Coat ($18)", "Beli Blueprint: Jas Hujan ($18)"), "silas.buy.bp_raincoat"))
                    }
                    add(DialogueChoiceData(L10n.t("Buy 1 Dry-Cell Battery ($8)", "Beli 1 Baterai 6V ($8)"), "silas.buy.battery"))
                    if (!fuseOwned) {
                        add(DialogueChoiceData(L10n.t("Buy Ceramic Fuse ($18)", "Beli Sekring Keramik ($18)"), "silas.buy.fuse"))
                    } else {
                        add(DialogueChoiceData(L10n.t("Buy 1 Copper Coil ($6)", "Beli 1 Gulungan Tembaga ($6)"), "silas.buy.copper"))
                    }
                }
            )
            else -> DialogueNodeData(
                id = "silas_trusted",
                speaker = NpcId.SILAS,
                expression = "relieved",
                condition = "always",
                line = L10n.t(
                    "Always good seeing a steady neighbor. Need dam parts or want to trade River Catfish for Copper Coils?",
                    "Senang ketemu lagi! Butuh onderdil bendungan atau mau tukar Lele Sungai dengan Gulungan Tembaga?"
                ),
                choices = buildList {
                    add(DialogueChoiceData(L10n.t("Trade 2 Catfish → 2 Copper Coils", "Tukar 2 Lele → 2 Gulungan Tembaga"), "silas.trade.fish_copper"))
                    if (offerRaincoatBp) {
                        add(DialogueChoiceData(L10n.t("Buy Blueprint: Yellow Oilskin Coat ($18)", "Beli Blueprint: Jas Hujan ($18)"), "silas.buy.bp_raincoat"))
                    }
                    add(DialogueChoiceData(L10n.t("Buy 1 Dry-Cell Battery ($8)", "Beli 1 Baterai 6V ($8)"), "silas.buy.battery"))
                    if (!fuseOwned) {
                        add(DialogueChoiceData(L10n.t("Buy Ceramic Fuse ($18)", "Beli Sekring Keramik ($18)"), "silas.buy.fuse"))
                    } else {
                        add(DialogueChoiceData(L10n.t("Buy 1 Copper Coil ($6)", "Beli 1 Gulungan Tembaga ($6)"), "silas.buy.copper"))
                    }
                }
            )
        }
    }
}
