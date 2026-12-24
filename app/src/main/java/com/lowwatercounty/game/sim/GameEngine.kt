package com.lowwatercounty.game.sim

object GameEngine {

    fun listenToRadio(state: GameState): ActionOutcome {
        val ev = GameRules.activeEvent(state)
        val valleyEv = GameRules.activeValleyEvent(state)
        val coastEv = if (GameRules.isTrestleOpen(state)) GameRules.activeCoastEvent(state) else null
        val weatherNote = L10n.t(
            "Weather: ${L10n.weatherName(state.weather)}.",
            "Cuaca: ${L10n.weatherName(state.weather)}."
        )
        val valleyNote = if (valleyEv != null) " ${valleyEv.title} (${L10n.shortLocName(valleyEv.location)}): ${valleyEv.announcement}" else ""
        val trestleNote = if (GameRules.isTrestleUnlocked(state) && !GameRules.isTrestleOpen(state)) {
            L10n.t(
                " South Rail Trestle repairs are open at Lowwater Rail Yard to reach Tidewater Coast!",
                " Perbaikan Jembatan Rel Selatan dibuka di Lowwater Rail Yard menuju Pesisir Tidewater!"
            )
        } else ""
        val coastNote = if (GameRules.isTrestleOpen(state)) {
            val tideNow = L10n.tideName(GameRules.currentTide(state))
            val evPart = if (coastEv != null) " ${coastEv.title} (${L10n.shortLocName(coastEv.location)}): ${coastEv.announcement}" else ""
            L10n.t(
                " Tidewater Coast ($tideNow): ${GameRules.tideScheduleSummary(state).replace('\n', ' ')}.$evPart",
                " Pesisir Tidewater ($tideNow): ${GameRules.tideScheduleSummary(state).replace('\n', ' ')}.$evPart"
            )
        } else ""
        val forecastNote = if (GameRules.hasRadioTower(state)) {
            val tmr = GameRules.weatherForDay(state.worldSeed, state.day + 1)
            L10n.t(" Tomorrow's Forecast: ${L10n.weatherName(tmr)}.", " Ramalan Besok: ${L10n.weatherName(tmr)}.")
        } else ""
        val radioMsg = when (ev) {
            EventId.LOW_WATER -> "Radio report: ${ev.announcement} Head to Lowwater Rail Yard before noon. $weatherNote$forecastNote$valleyNote$trestleNote$coastNote"
            EventId.QUARRY_CALL -> "Radio report: ${ev.announcement} $weatherNote$forecastNote$valleyNote$trestleNote$coastNote"
            EventId.MARKET_RUN -> "Radio report: ${ev.announcement} $weatherNote$forecastNote$valleyNote$trestleNote$coastNote"
            else -> {
                val nextEvent = nextScheduledEventSummary(state)
                "Radio static clears: All county roads are passable. $weatherNote$forecastNote $nextEvent$valleyNote$trestleNote$coastNote"
            }
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            flags = state.flags + "tutorial.radio_heard",
            journalEntries = prependJournal(state, radioMsg)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = radioMsg,
            sfxCue = SfxCue.RADIO_ALERT,
            subtitleCue = "The radio crackles."
        )
    }

    fun exploreFreely(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            flags = state.flags + "tutorial.radio_heard" + "tutorial.done"
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "You leave the radio humming and step out to explore Lowwater County.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun markTutorialGuideSeen(state: GameState): GameState =
        state.copy(flags = state.flags + "tutorial.guide_seen")

    fun dismissHint(state: GameState, hint: HintId): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            dismissedHints = state.dismissedHints + hint
        )
        return ActionOutcome(state = next, success = true, message = "Hint dismissed.")
    }

    fun travelTo(state: GameState, destination: LocationId): ActionOutcome {
        if (state.health <= 0) {
            return fail(state, L10n.t("You are at 0 HP. Use Rescue to recover at Mercer Garage. No time passed.", "HP kamu 0. Gunakan Rescue untuk pulang ke Mercer Garage."))
        }
        if (state.pendingConflict != null) {
            return fail(state, L10n.t("Resolve or withdraw from the contested crate before traveling. No time passed.", "Selesaikan atau mundur dari perebutan peti dulu sebelum jalan."))
        }
        if (state.pendingShareDecision) {
            return fail(state, L10n.t("Decide whether to share the find with June before leaving. No time passed.", "Tentukan dulu apakah ingin berbagi hasil dengan June sebelum pergi."))
        }
        if (state.location == destination) {
            return fail(state, L10n.t("You are already at ${destination.displayName}. No time passed.", "Kamu sudah berada di ${L10n.locationName(destination)}."))
        }

        val plan = GameRules.walkPlan(state, destination)
        if (plan.unreachable) {
            return fail(state, plan.alternateNote ?: L10n.t("Route locked.", "Rute terkunci."))
        }
        if (state.stamina < plan.totalStamina) {
            val recovery = if (state.location == LocationId.GARAGE) {
                L10n.t("Rest, sleep, or eat a ration first.", "Istirahat, tidur, atau makan dulu.")
            } else if (GameRules.totalRationsAccessible(state) > 0) {
                L10n.t("Eat a ration to recover stamina, or choose Rescue.", "Makan ransum untuk isi stamina, atau pilih Rescue.")
            } else {
                L10n.t("Not enough stamina to travel. Choose Rescue to return to Mercer Garage tomorrow.", "Stamina tidak cukup. Pilih Rescue untuk kembali ke Mercer Garage besok.")
            }
            return fail(
                state,
                L10n.t(
                    "Needs ${plan.totalStamina} stamina (you have ${state.stamina}). $recovery No time passed.",
                    "Butuh ${plan.totalStamina}⚡ (punya ${state.stamina}⚡). $recovery"
                )
            )
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = destination,
            stamina = (state.stamina - plan.totalStamina).coerceAtLeast(0),
            visitedLocations = state.visitedLocations + destination
        )
        next = advanceTime(next, plan.totalMinutes)

        var xpGained = 0
        var leveledUp = false
        if (destination != LocationId.GARAGE && destination !in state.visitedLocations) {
            val res = awardXpOnce(next, "discover_${destination.id}", 15)
            next = res.first
            xpGained += res.second
            leveledUp = leveledUp || res.third
        }

        val residents = GameRules.residentsAt(next, destination)
        val residentText = if (residents.isEmpty()) {
            L10n.t("Nobody is here right now.", "Tidak ada warga di sini sekarang.")
        } else {
            L10n.t(
                "Present: ${residents.joinToString(", ") { it.displayName }}.",
                "Ada warga: ${residents.joinToString(", ") { it.displayName }}."
            )
        }
        val arrivalMsg = L10n.t(
            "Arrived at ${destination.displayName} (${plan.totalMinutes} min, ${plan.totalStamina} stamina). $residentText",
            "Tiba di ${L10n.locationName(destination)} (${plan.totalMinutes} mnt, ${plan.totalStamina}⚡). $residentText"
        )
        next = next.copy(journalEntries = prependJournal(next, arrivalMsg))

        val hint = if (HintId.FIRST_ROUTE !in next.dismissedHints) HintId.FIRST_ROUTE else null
        return ActionOutcome(
            state = next,
            success = true,
            message = arrivalMsg,
            sfxCue = SfxCue.TRAVEL_STEP,
            xpGained = xpGained,
            leveledUp = leveledUp,
            hint = hint
        )
    }

    fun restAtHome(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("You can only rest in the cot at Mercer Garage. Travel home first. No time passed.", "Istirahat hanya bisa dilakukan di Mercer Garage. Pulang dulu."))
        }
        val hydrated = GameRules.isHydrated(state)
        val gain = if (hydrated) 25 else 20
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina + gain).coerceAtMost(GameState.MAX_STAMINA),
            soakedUntilAbsMin = 0
        )
        next = advanceTime(next, 30)
        val dryNote = if (GameRules.isSoaked(state)) L10n.t(" You dried off.", " Pakaianmu sudah kering.") else ""
        val hydroNote = if (hydrated) L10n.t(" (Hydrated +5⚡!)", " (Bonus Segar +5⚡!)") else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Rested 30 min. Restored stamina to ${next.stamina}/${GameState.MAX_STAMINA}.$hydroNote$dryNote",
                "Istirahat 30 mnt. Stamina pulih ke ${next.stamina}/${GameState.MAX_STAMINA}⚡.$hydroNote$dryNote"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun sleepAtHome(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You can only sleep at Mercer Garage. Travel home first. No time passed.")
        }
        val minutesToNextDawn = if (state.minuteOfDay < GameClock.DAWN_MINUTE) {
            GameClock.DAWN_MINUTE - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + GameClock.DAWN_MINUTE
        }

        val hasSolar = FacilityId.SOLAR_LAMP in state.facilities
        val hasClinic = GameRules.hasClinicAnnex(state)
        val hpGain = when {
            hasClinic -> 45
            hasSolar -> 30
            else -> 20
        }
        val restedCnt = (if (hasSolar) 3 else 2) + (if (hasClinic) 1 else 0)
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            health = (state.health + hpGain).coerceAtMost(GameState.MAX_HEALTH),
            stamina = GameState.MAX_STAMINA,
            hunger = (state.hunger - 10).coerceAtLeast(0),
            water = (state.water - 12).coerceAtLeast(0),
            restedCharges = restedCnt,
            soakedUntilAbsMin = 0,
            bruised = false
        )
        next = advanceTime(next, minutesToNextDawn, drainHunger = false)
        val msg = L10n.t(
            "Slept until ${GameClock.formatDayTime(next.day, next.minuteOfDay)}. Full stamina, ${next.health} HP, Water ${next.water}%, Rested ($restedCnt uses).",
            "Tidur sampai ${GameClock.formatDayTime(next.day, next.minuteOfDay)}. Stamina penuh, ${next.health} HP, Air ${next.water}%, Rested ($restedCnt×)."
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun eatRation(state: GameState): ActionOutcome = eatItem(state, ItemId.RATION)

    fun eatItem(state: GameState, item: ItemId): ActionOutcome {
        if (item.isDrinkable) {
            return drinkItem(state, item)
        }
        if (!item.isEdible) {
            return fail(state, L10n.t("${item.displayName} is not edible. No time passed.", "${L10n.itemName(item)} tidak bisa dimakan."))
        }
        val packQty = state.pack[item] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
        if (packQty <= 0 && stashQty <= 0) {
            return fail(
                state,
                L10n.t(
                    "No ${item.displayName} available. Buy food at Bell's Market or cook/forage first. No time passed.",
                    "Tidak punya ${L10n.itemName(item)}. Beli di Bell's Market, masak, atau cari beri di hutan."
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (packQty > 0) removeFromMap(newPack, item, 1) else removeFromMap(newStash, item, 1)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            hunger = (state.hunger + item.hungerRestore).coerceAtMost(GameState.MAX_HUNGER),
            water = (state.water + item.waterRestore).coerceAtMost(GameState.MAX_WATER),
            stamina = (state.stamina + item.staminaRestore).coerceAtMost(GameState.MAX_STAMINA),
            health = (state.health + item.healthRestore).coerceAtMost(GameState.MAX_HEALTH)
        )
        next = advanceTime(next, 5, drainHunger = false)
        val buffBoost = GameRules.facilityLevel(next, FacilityId.CAMP_STOVE) >= 3
        val effWellFed = if (buffBoost) (item.wellFedMinutes * 3) / 2 else item.wellFedMinutes
        val effHydrated = if (buffBoost) (item.hydratedMinutes * 3) / 2 else item.hydratedMinutes
        if (effWellFed > 0) {
            val wellFedUntil = GameRules.nowAbsMin(next) + effWellFed
            next = next.copy(wellFedUntilAbsMin = maxOf(next.wellFedUntilAbsMin, wellFedUntil))
        }
        if (effHydrated > 0) {
            val hydratedUntil = GameRules.nowAbsMin(next) + effHydrated
            next = next.copy(hydratedUntilAbsMin = maxOf(next.hydratedUntilAbsMin, hydratedUntil))
        }
        val buffText = if (effWellFed > 0) " Well Fed (${effWellFed}m)." else ""
        val hpText = if (item.healthRestore > 0) " +${item.healthRestore} HP." else ""
        val waterText = if (item.waterRestore > 0) " +${item.waterRestore}% Water." else ""
        val msg = L10n.t(
            "Ate 1 ${item.displayName} (5 min). Hunger ${next.hunger}%, Stamina ${next.stamina}/${GameState.MAX_STAMINA}.$waterText$hpText$buffText",
            "Makan 1 ${L10n.itemName(item)} (5 mnt). Lapar ${next.hunger}%, Stamina ${next.stamina}/${GameState.MAX_STAMINA}.$waterText$hpText$buffText"
        )
        return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.EAT)
    }

    fun drinkItem(state: GameState, item: ItemId): ActionOutcome {
        if (!item.isDrinkable) {
            return fail(state, L10n.t("${item.displayName} is not a drink.", "${L10n.itemName(item)} bukan minuman."))
        }
        val packQty = state.pack[item] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
        if (packQty <= 0 && stashQty <= 0) {
            return fail(
                state,
                L10n.t(
                    "No ${item.displayName} available. Buy water at Bell's Market, brew at Camp Stove, or refill at Rain Barrel.",
                    "Tidak punya ${L10n.itemName(item)}. Beli di Bell's Market, buat di Kompor, atau isi di Tong Air Hujan."
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (packQty > 0) removeFromMap(newPack, item, 1) else removeFromMap(newStash, item, 1)

        var returnedBottleNote = ""
        if (item.returnsEmptyBottle) {
            val temp = state.copy(pack = newPack, stash = newStash)
            if (GameRules.canFitInPack(temp, ItemId.EMPTY_GLASS_BOTTLE, 1)) {
                addToMap(newPack, ItemId.EMPTY_GLASS_BOTTLE, 1)
                returnedBottleNote = L10n.t(" Kept Empty Bottle.", " Botol Kaca Kosong disimpan.")
            } else if (state.location == LocationId.GARAGE && GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= 1) {
                addToMap(newStash, ItemId.EMPTY_GLASS_BOTTLE, 1)
                returnedBottleNote = L10n.t(" Empty Bottle → Stash.", " Botol Kosong → Gudang.")
            }
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            water = (state.water + item.waterRestore).coerceAtMost(GameState.MAX_WATER),
            hunger = (state.hunger + item.hungerRestore).coerceAtMost(GameState.MAX_HUNGER),
            stamina = (state.stamina + item.staminaRestore).coerceAtMost(GameState.MAX_STAMINA),
            health = (state.health + item.healthRestore).coerceAtMost(GameState.MAX_HEALTH),
            soakedUntilAbsMin = if (item.curesSoaked) 0 else state.soakedUntilAbsMin,
            bruised = if (item.curesBruised) false else state.bruised
        )
        next = advanceTime(next, 3, drainHunger = false)
        val buffBoost = GameRules.facilityLevel(next, FacilityId.CAMP_STOVE) >= 3
        val effHydrated = if (buffBoost) (item.hydratedMinutes * 3) / 2 else item.hydratedMinutes
        if (effHydrated > 0) {
            next = next.copy(hydratedUntilAbsMin = maxOf(next.hydratedUntilAbsMin, GameRules.nowAbsMin(next) + effHydrated))
        }
        if (item == ItemId.SPICED_GINGER_ALE) {
            next = next.copy(goodSpiritsUntilAbsMin = maxOf(next.goodSpiritsUntilAbsMin, GameRules.nowAbsMin(next) + 180))
        }
        val extras = buildList {
            if (item.staminaRestore > 0) add("+${item.staminaRestore}⚡")
            if (item.healthRestore > 0) add("+${item.healthRestore} HP")
            if (effHydrated > 0) add("Hydrated ${effHydrated}m")
            if (item == ItemId.SPICED_GINGER_ALE) add(L10n.t("Good Spirits 180m", "Semangat 180m"))
            if (item.curesSoaked && GameRules.isSoaked(state)) add(L10n.t("Dried off", "Kering"))
        }.joinToString(", ")
        val extraSuffix = if (extras.isNotEmpty()) " ($extras)." else "."
        val msg = L10n.t(
            "Drank 1 ${item.displayName}. Water ${next.water}%$extraSuffix$returnedBottleNote",
            "Minum 1 ${L10n.itemName(item)}. Air ${next.water}%$extraSuffix$returnedBottleNote"
        )
        return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.EAT)
    }

    fun useMedicalItem(state: GameState, item: ItemId): ActionOutcome {
        if (!item.isMedical) {
            return fail(state, L10n.t("${item.displayName} is not a medical supply.", "${L10n.itemName(item)} bukan alat medis."))
        }
        val packQty = state.pack[item] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[item] ?: 0) else 0
        if (packQty <= 0 && stashQty <= 0) {
            return fail(
                state,
                L10n.t(
                    "No ${item.displayName} available. ${item.sourceHint}",
                    "Tidak punya ${L10n.itemName(item)}. ${L10n.itemSource(item)}"
                )
            )
        }
        val needsHeal = state.health < GameState.MAX_HEALTH ||
            (item.curesBruised && state.bruised) ||
            (item.curesSoaked && GameRules.isSoaked(state)) ||
            (item.staminaRestore > 0 && state.stamina < GameState.MAX_STAMINA)
        if (!needsHeal) {
            return fail(state, L10n.t("You are already at full health. No time passed.", "Kondisimu sudah sehat penuh."))
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (packQty > 0) removeFromMap(newPack, item, 1) else removeFromMap(newStash, item, 1)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            health = (state.health + item.healthRestore).coerceAtMost(GameState.MAX_HEALTH),
            stamina = (state.stamina + item.staminaRestore).coerceAtMost(GameState.MAX_STAMINA),
            bruised = if (item.curesBruised) false else state.bruised,
            soakedUntilAbsMin = if (item.curesSoaked) 0 else state.soakedUntilAbsMin
        )
        val stamNote = if (item.staminaRestore > 0) ", +${item.staminaRestore}⚡" else ""
        val statusNote = if (item.curesSoaked) L10n.t(", Bruised & Soaked cleared", ", memar & basah sembuh") else L10n.t(", Bruised cleared", ", memar sembuh")
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Used ${item.displayName} (+${item.healthRestore} HP$stamNote$statusNote). Health ${next.health}/100.",
                "Memakai ${L10n.itemName(item)} (+${item.healthRestore} HP$stamNote$statusNote). HP ${next.health}/100."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun useBandage(state: GameState): ActionOutcome = useMedicalItem(state, ItemId.BANDAGE)

    fun drinkRainBarrel(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Use the Rain Barrel at Mercer Garage.", "Gunakan Tong Air Hujan di Mercer Garage."))
        }
        if (FacilityId.RAIN_BARREL !in state.facilities) {
            return fail(state, L10n.t("Build the Rain Barrel at Mercer Garage first.", "Bangun Tong Air Hujan dulu di garasi."))
        }
        if (!state.rainBarrelFilled || state.rainBarrelUsedDay == state.day) {
            return fail(state, L10n.t("Rain Barrel is empty until the next Rain day.", "Tong air kosong sampai hari hujan berikutnya."))
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        var refilled = 0
        for (i in 0 until 2) {
            val fromPack = (newPack[ItemId.EMPTY_GLASS_BOTTLE] ?: 0) > 0
            val fromStash = (newStash[ItemId.EMPTY_GLASS_BOTTLE] ?: 0) > 0
            if (!fromPack && !fromStash) break
            if (fromPack) removeFromMap(newPack, ItemId.EMPTY_GLASS_BOTTLE, 1) else removeFromMap(newStash, ItemId.EMPTY_GLASS_BOTTLE, 1)
            val temp = state.copy(pack = newPack, stash = newStash)
            if (GameRules.canFitInPack(temp, ItemId.CLEAN_WATER_BOTTLE, 1)) {
                addToMap(newPack, ItemId.CLEAN_WATER_BOTTLE, 1)
            } else {
                addToMap(newStash, ItemId.CLEAN_WATER_BOTTLE, 1)
            }
            refilled++
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            water = (state.water + 50).coerceAtMost(GameState.MAX_WATER),
            stamina = (state.stamina + 10).coerceAtMost(GameState.MAX_STAMINA),
            rainBarrelUsedDay = state.day
        )
        next = advanceTime(next, 5, drainHunger = false)
        next = next.copy(hydratedUntilAbsMin = maxOf(next.hydratedUntilAbsMin, GameRules.nowAbsMin(next) + 60))
        val refillNote = if (refilled > 0) {
            L10n.t(" Refilled $refilled× Clean Water Bottle for free!", " Mengisi ulang $refilled× Botol Air Bersih gratis!")
        } else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Drank cool rainwater (5 min). +50% Water (${next.water}%), +10⚡, Hydrated 60m.$refillNote",
                "Minum air hujan segar (5 mnt). +50% Air (${next.water}%), +10⚡, Segar 60m.$refillNote"
            ),
            sfxCue = SfxCue.EAT
        )
    }

    fun equipItem(state: GameState, item: ItemId, fromStash: Boolean = false): ActionOutcome {
        val slot = item.equipSlot
            ?: return fail(state, L10n.t("${item.displayName} cannot be equipped.", "${L10n.itemName(item)} tidak bisa dipasang di slot perlengkapan."))
        if (fromStash && state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Equip items from Stash while at Mercer Garage.", "Pasang barang dari Gudang saat berada di Mercer Garage."))
        }
        val sourceQty = if (fromStash) (state.stash[item] ?: 0) else (state.pack[item] ?: 0)
        if (sourceQty <= 0) {
            return fail(state, L10n.t("No ${item.displayName} found to equip.", "${L10n.itemName(item)} tidak ditemukan untuk dipasang."))
        }
        val currentEquipped = GameRules.equippedIn(state, slot)
        if (currentEquipped == item) {
            return fail(state, L10n.t("${item.displayName} is already equipped.", "${L10n.itemName(item)} sudah terpasang."))
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (fromStash) removeFromMap(newStash, item, 1) else removeFromMap(newPack, item, 1)

        var candidate = when (slot) {
            EquipSlot.RIDE -> state.copy(pack = newPack, stash = newStash, equippedRide = item, cartLoanActiveDay = null)
            EquipSlot.BACKPACK -> state.copy(pack = newPack, stash = newStash, equippedBackpack = item)
            EquipSlot.HAND -> state.copy(pack = newPack, stash = newStash, equippedHand = item)
            EquipSlot.BODY -> state.copy(pack = newPack, stash = newStash, equippedBody = item)
        }
        if (GameRules.isPackOverCapacity(candidate)) {
            return fail(
                state,
                L10n.t(
                    "Cannot switch to ${item.displayName} — your Pack would exceed its weight or slot limit! Unload items first.",
                    "Tidak bisa ganti ke ${L10n.itemName(item)} — isi Tas akan melebihi batas berat/slot! Simpan barang dulu."
                )
            )
        }
        var swapDestNote = ""
        if (currentEquipped != null) {
            if (fromStash) {
                addToMap(newStash, currentEquipped, 1)
                swapDestNote = L10n.t(" Previous ${currentEquipped.displayName} stored in Stash.", " ${L10n.itemName(currentEquipped)} sebelumnya disimpan ke Gudang.")
            } else if (GameRules.canFitInPack(candidate, currentEquipped, 1)) {
                addToMap(newPack, currentEquipped, 1)
                swapDestNote = L10n.t(" Previous ${currentEquipped.displayName} moved to Pack.", " ${L10n.itemName(currentEquipped)} sebelumnya pindah ke Tas.")
            } else if (state.location == LocationId.GARAGE && GameRules.stashLimit(candidate) - GameRules.stashOrdinaryCount(candidate) >= 1) {
                addToMap(newStash, currentEquipped, 1)
                swapDestNote = L10n.t(" Previous ${currentEquipped.displayName} stored in Garage Stash.", " ${L10n.itemName(currentEquipped)} sebelumnya disimpan ke Gudang Garasi.")
            } else {
                return fail(
                    state,
                    L10n.t(
                        "Pack too full to store swapped ${currentEquipped.displayName}. Free space or swap at Mercer Garage.",
                        "Tas terlalu penuh untuk menyimpan ${L10n.itemName(currentEquipped)}. Kosongkan ruang atau tukar di Mercer Garage."
                    )
                )
            }
            candidate = candidate.copy(pack = newPack, stash = newStash)
        }
        val next = candidate.copy(lastActionId = state.lastActionId + 1)
        val slotLabel = L10n.equipSlotLabel(slot)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Equipped ${item.displayName} in $slotLabel slot!$swapDestNote",
                "Memasang ${L10n.itemName(item)} di slot $slotLabel!$swapDestNote"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun unequipSlot(state: GameState, slot: EquipSlot): ActionOutcome {
        if (slot == EquipSlot.BACKPACK) {
            return fail(
                state,
                L10n.t(
                    "Backpack slot must stay equipped. Craft and equip another backpack to swap.",
                    "Slot Tas harus selalu terpasang. Buat dan pasang tas lain untuk menukarnya."
                )
            )
        }
        val current = GameRules.equippedIn(state, slot)
            ?: return fail(state, L10n.t("Nothing equipped in ${L10n.equipSlotLabel(slot)} slot.", "Slot ${L10n.equipSlotLabel(slot)} sudah kosong."))

        val cleared = when (slot) {
            EquipSlot.RIDE -> state.copy(equippedRide = null)
            EquipSlot.BACKPACK -> state
            EquipSlot.HAND -> state.copy(equippedHand = null)
            EquipSlot.BODY -> state.copy(equippedBody = null)
        }
        if (GameRules.isPackOverCapacity(cleared)) {
            return fail(
                state,
                L10n.t(
                    "Cannot unequip ${current.displayName} — your Pack exceeds weight/slot limits without it! Unload items first.",
                    "Tidak bisa melepas ${L10n.itemName(current)} — isi Tas melebihi kapasitas tanpanya! Simpan barang dulu."
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val storedInPack: Boolean
        if (GameRules.canFitInPack(cleared, current, 1)) {
            addToMap(newPack, current, 1)
            storedInPack = true
        } else if (state.location == LocationId.GARAGE && GameRules.stashLimit(cleared) - GameRules.stashOrdinaryCount(cleared) >= 1) {
            addToMap(newStash, current, 1)
            storedInPack = false
        } else {
            return fail(
                state,
                L10n.t(
                    "Not enough room in Pack to store ${current.displayName}. Free space or unequip at Mercer Garage.",
                    "Ruang Tas tidak cukup untuk menyimpan ${L10n.itemName(current)}. Kosongkan ruang atau lepas di Mercer Garage."
                )
            )
        }
        val next = cleared.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash
        )
        val destText = if (storedInPack) L10n.t("Pack", "Tas") else L10n.t("Garage Stash", "Gudang Garasi")
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Unequipped ${current.displayName} → moved to $destText.",
                "Melepas ${L10n.itemName(current)} → pindah ke $destText."
            ),
            sfxCue = SfxCue.UI_BACK
        )
    }

    private fun autoEquipHandIfInPack(state: GameState, tool: ItemId): GameState {
        if (tool.equipSlot != EquipSlot.HAND || state.equippedHand == tool) return state
        if ((state.pack[tool] ?: 0) <= 0) return state
        val res = equipItem(state, tool, fromStash = false)
        return if (res.success) res.state else state
    }

    fun unloadToStash(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("You must be at Mercer Garage to unload into your stash. No time passed.", "Harus di Mercer Garage untuk menyimpan barang ke Gudang."))
        }
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, L10n.t("You do not have $qty ${item.displayName} in your pack. No time passed.", "Kamu tidak punya $qty ${L10n.itemName(item)} di Tas."))
        }

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()

        var remainingToStore = qty
        if (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state) && ItemId.PUMP_BEARING !in newQuestStash) {
            removeFromMap(newPack, item, 1)
            newQuestStash.add(ItemId.PUMP_BEARING)
            remainingToStore -= 1
        } else if (item == ItemId.TURBINE_FUSE && !GameRules.isDamPowered(state) && ItemId.TURBINE_FUSE !in newQuestStash) {
            removeFromMap(newPack, item, 1)
            newQuestStash.add(ItemId.TURBINE_FUSE)
            remainingToStore -= 1
        } else if (item == ItemId.LIGHTHOUSE_LENS && !GameRules.isCapeBeaconLit(state) && ItemId.LIGHTHOUSE_LENS !in newQuestStash) {
            removeFromMap(newPack, item, 1)
            newQuestStash.add(ItemId.LIGHTHOUSE_LENS)
            remainingToStore -= 1
        }

        if (remainingToStore > 0) {
            val freeSlots = GameRules.stashLimit(state) - GameRules.stashOrdinaryCount(state)
            if (freeSlots < remainingToStore) {
                return fail(
                    state,
                    L10n.t(
                        "Stash is full (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)} units). Build Stash Shelves or sell surplus at Bell's Market. No time passed.",
                        "Gudang penuh (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)} unit). Bangun Rak Gudang atau jual barang di Bell's Market."
                    )
                )
            }
            removeFromMap(newPack, item, remainingToStore)
            addToMap(newStash, item, remainingToStore)
        }

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Unloaded $qty ${item.displayName} to stash.",
                "Menyimpan $qty ${L10n.itemName(item)} ke Gudang."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun unloadAllToStash(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("You must be at Mercer Garage to unload. No time passed.", "Harus di Mercer Garage untuk menyimpan ke Gudang."))
        }
        if (state.pack.isEmpty()) {
            return fail(state, L10n.t("Your pack is already empty. No time passed.", "Tasmu sudah kosong."))
        }
        val lootEntries = state.pack.toList().filter { (item, qty) -> qty > 0 && !item.isEquipTool }
        if (lootEntries.isEmpty()) {
            return fail(
                state,
                L10n.t(
                    "Only Gear is in your pack (kept ready to use). Tap a tool in Pack to store it in Stash.",
                    "Hanya Alat di tasmu (tetap dibawa). Ketuk alat di Tas jika ingin menyimpannya di Gudang."
                )
            )
        }
        var current = state
        var movedCount = 0
        for ((item, qty) in lootEntries) {
            var remaining = qty
            if ((item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(current) && ItemId.PUMP_BEARING !in current.questStash) ||
                (item == ItemId.TURBINE_FUSE && !GameRules.isDamPowered(current) && ItemId.TURBINE_FUSE !in current.questStash) ||
                (item == ItemId.LIGHTHOUSE_LENS && !GameRules.isCapeBeaconLit(current) && ItemId.LIGHTHOUSE_LENS !in current.questStash)
            ) {
                val res = unloadToStash(current, item, 1)
                if (res.success) {
                    current = res.state
                    movedCount += 1
                    remaining -= 1
                }
            }
            if (remaining > 0) {
                val freeSlots = GameRules.stashLimit(current) - GameRules.stashOrdinaryCount(current)
                val toMove = minOf(remaining, freeSlots)
                if (toMove > 0) {
                    val res = unloadToStash(current, item, toMove)
                    if (res.success) {
                        current = res.state
                        movedCount += toMove
                    }
                }
            }
        }
        if (movedCount == 0) {
            return fail(
                state,
                L10n.t(
                    "Stash is full (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)}). Build Stash Shelves or sell items at Bell's Market. No time passed.",
                    "Gudang penuh (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)}). Bangun Rak Gudang atau jual barang di Bell's Market."
                )
            )
        }
        val leftoverLoot = current.pack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
        val keptGear = current.pack.entries.filter { it.key.isEquipTool }.sumOf { it.value }
        val gearNote = if (keptGear > 0) L10n.t(" ($keptGear gear kept in pack)", " ($keptGear alat tetap di Tas)") else ""
        val msg = if (leftoverLoot > 0) {
            L10n.t(
                "Unloaded $movedCount items. Stash is full ($leftoverLoot units remain in pack).",
                "Menyimpan $movedCount item. Gudang penuh (sisa $leftoverLoot item di Tas)."
            )
        } else {
            L10n.t(
                "Unloaded $movedCount items to Mercer Garage stash.$gearNote",
                "Menyimpan $movedCount item ke Gudang Mercer Garage.$gearNote"
            )
        }
        return ActionOutcome(state = current, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
    }

    fun loadFromStash(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("You must be at Mercer Garage to load from your stash. No time passed.", "Harus di Mercer Garage untuk mengambil barang dari Gudang."))
        }
        val ordinaryInStash = state.stash[item] ?: 0
        val inQuestStash = item in state.questStash
        val totalAvailable = ordinaryInStash + if (inQuestStash) 1 else 0
        if (qty <= 0 || totalAvailable < qty) {
            return fail(state, L10n.t("Not enough ${item.displayName} in stash. No time passed.", "${L10n.itemName(item)} di Gudang tidak cukup."))
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: L10n.t("Pack limit reached.", "Batas Tas tercapai.")
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = L10n.t("$reason Unload items or raise Strength. No time passed.", "$reason Simpan barang lain atau naikkan Strength."),
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()

        var take = qty
        if (ordinaryInStash > 0) {
            val fromOrd = minOf(ordinaryInStash, take)
            removeFromMap(newStash, item, fromOrd)
            take -= fromOrd
        }
        if (take > 0 && inQuestStash) {
            newQuestStash.remove(item)
            take -= 1
        }
        addToMap(newPack, item, qty)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Packed $qty ${item.displayName}.", "Membawa $qty ${L10n.itemName(item)} ke Tas."),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun dropFromPack(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, L10n.t("No ${item.displayName} in pack to leave behind. No time passed.", "Tidak ada ${L10n.itemName(item)} di Tas untuk dibuang."))
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, item, qty)
        val next = state.copy(lastActionId = state.lastActionId + 1, pack = newPack)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Left $qty ${item.displayName} behind.", "Membuang $qty ${L10n.itemName(item)}."),
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun unloadAndBuildFacility(state: GameState, facility: FacilityId, useJuneService: Boolean = false): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Build garage facilities while at Mercer Garage. No time passed.")
        }
        var current = state
        for ((item, needed) in facility.materials) {
            val inStash = GameRules.stashStockOf(current, item)
            if (inStash < needed) {
                val deficit = needed - inStash
                val inPack = current.pack[item] ?: 0
                val toMove = minOf(deficit, inPack)
                if (toMove > 0) {
                    val unloadRes = unloadToStash(current, item, toMove)
                    if (!unloadRes.success) {
                        return fail(state, unloadRes.message)
                    }
                    current = unloadRes.state
                }
            }
        }
        val buildRes = buildFacility(current, facility, useJuneService)
        return if (buildRes.success) buildRes else fail(state, buildRes.message)
    }

    fun buildFacility(state: GameState, facility: FacilityId, useJuneService: Boolean = false): ActionOutcome {
        if (facility == FacilityId.COUNTY_FOOTBRIDGE) {
            return completeFootbridge(state)
        }
        if (facility == FacilityId.HYDRO_DAM) {
            return completeHydroDam(state)
        }
        if (facility == FacilityId.SOUTH_RAIL_TRESTLE) {
            return completeSouthRailTrestle(state)
        }
        if (facility == FacilityId.CAPE_BEACON) {
            return completeCapeBeacon(state)
        }
        if (facility.isCoastFacility) {
            return buildCoastFacility(state, facility)
        }
        if (facility.isEndgameProject) {
            return completeEndgameProject(state, facility)
        }
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Build garage facilities while at Mercer Garage. No time passed.")
        }
        if (facility in state.facilities) {
            return fail(state, "${facility.displayName} is already built. No time passed.")
        }

        // Prerequisites
        if ((facility == FacilityId.IRRIGATION_PUMP || facility == FacilityId.FIELD_CART || facility == FacilityId.SOLAR_LAMP) &&
            FacilityId.WORKBENCH !in state.facilities
        ) {
            return fail(state, "Requires Workbench. Build Workbench at Mercer Garage first. No time passed.")
        }
        if (facility == FacilityId.FIELD_CART) {
            val mechRank = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJuneService && mechRank < 2) {
                return fail(
                    state,
                    "Requires Mechanics rank 2, or earn June's trust (+1) to pay $5 extra for her assembly help. No time passed."
                )
            }
            if (useJuneService && !GameRules.canUseJuneCartService(state)) {
                return fail(
                    state,
                    "June's assembly service requires Trust +1 with June Mercer. Share a find during Low Water. No time passed."
                )
            }
        }

        // Check cash (Mechanics Rank 5 grants -15% build cash discount!)
        val baseCashCost = if (facility == FacilityId.FIELD_CART) {
            GameRules.fieldCartCashCost(state, useJuneService)
        } else {
            facility.cashCost
        }
        val cashCost = GameRules.effectiveBuildCashCost(state, baseCashCost)
        if (state.cash < cashCost) {
            return fail(
                state,
                "Needs $$cashCost (you have $${state.cash}). Sell surplus lumber, scrap, stone, or crops at Bell's Market. No time passed."
            )
        }

        // Check materials in stash (including questStash for Pump Bearing)
        for ((item, needed) in facility.materials) {
            val inStash = GameRules.stashStockOf(state, item)
            if (inStash < needed) {
                val inPack = state.pack[item] ?: 0
                val packHint = if (inPack > 0) " You have $inPack in your pack — unload to stash first." else ""
                val sourceHint = when (item) {
                    ItemId.PUMP_BEARING -> " Find one in the Lowwater Rail Yard boxcar during Low Water, or buy a spare at Bell's Market ($12)."
                    ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE -> " Gather at Slate Run Quarry."
                    else -> ""
                }
                return fail(
                    state,
                    "Needs $needed ${item.displayName} in stash (have $inStash).$packHint$sourceHint No time passed."
                )
            }
        }

        // Deduct full materials and cash in one transaction
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()
        for ((item, needed) in facility.materials) {
            var rem = needed
            if (item == ItemId.PUMP_BEARING && ItemId.PUMP_BEARING in newQuestStash) {
                newQuestStash.remove(ItemId.PUMP_BEARING)
                rem -= 1
            }
            if (rem > 0) {
                removeFromMap(newStash, item, rem)
            }
        }

        val duration = GameRules.buildDurationMinutes(state, facility)
        var newFlags = state.flags + "tutorial.done"
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - cashCost,
            stash = newStash,
            questStash = newQuestStash,
            facilities = state.facilities + facility,
            facilityLevels = state.facilityLevels + (facility to 1),
            flags = newFlags,
            // Personal cart replaces any active loaned cart cleanly
            cartLoanActiveDay = if (facility == FacilityId.FIELD_CART) null else state.cartLoanActiveDay
        )
        next = advanceTime(next, duration)

        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "build_${facility.id}", 25)
        next = afterXp

        val completionMessage = if (facility == FacilityId.IRRIGATION_PUMP) {
            "Pump restored. Your garden will be watered at dawn."
        } else {
            "Built ${facility.displayName} ($duration min, $$cashCost). ${facility.effectSummary}"
        }
        next = next.copy(journalEntries = prependJournal(next, completionMessage))

        val hint = if (HintId.FIRST_BUILD !in next.dismissedHints) HintId.FIRST_BUILD else null
        return ActionOutcome(
            state = next,
            success = true,
            message = completionMessage,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Construction complete.",
            xpGained = xpGained,
            leveledUp = leveledUp,
            hint = hint
        )
    }

    fun upgradeFacility(state: GameState, facility: FacilityId): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Upgrade facilities while at Mercer Garage.", "Upgrade fasilitas saat berada di Mercer Garage."))
        }
        if (facility !in state.facilities) {
            return unloadAndBuildFacility(state, facility)
        }
        val spec = GameRules.nextUpgradeSpec(state, facility)
            ?: return fail(state, L10n.t("${facility.displayName} is already at MAX Lv.${facility.maxLevel}.", "${L10n.facilityName(facility)} sudah mencapai MAX Lv.${facility.maxLevel}."))
        val cashCost = GameRules.effectiveBuildCashCost(state, spec.cashCost)
        if (state.cash < cashCost) {
            return fail(state, L10n.t("Needs $$cashCost (you have $${state.cash}).", "Butuh $$cashCost (uangmu $${state.cash})."))
        }
        for ((mat, req) in spec.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} (have $owned). ${mat.sourceHint}",
                        "Butuh $req ${L10n.itemName(mat)} (punya $owned). ${L10n.itemSource(mat)}"
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        for ((mat, req) in spec.materials) {
            var rem = req
            val fromStash = minOf(newStash[mat] ?: 0, rem)
            if (fromStash > 0) {
                removeFromMap(newStash, mat, fromStash)
                rem -= fromStash
            }
            if (rem > 0) removeFromMap(newPack, mat, rem)
        }
        val duration = GameRules.upgradeDurationMinutes(state, spec.minutes)
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - cashCost,
            stash = newStash,
            pack = newPack,
            facilityLevels = state.facilityLevels + (facility to spec.targetLevel)
        )
        next = advanceTime(next, duration)
        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "upgrade_${facility.id}_lv${spec.targetLevel}", 30)
        next = afterXp
        val msg = L10n.t(
            "Upgraded ${facility.displayName} to Lv.${spec.targetLevel} ($duration min, $$cashCost)! ${spec.summaryEn}",
            "Upgrade ${L10n.facilityName(facility)} ke Lv.${spec.targetLevel} ($duration mnt, $$cashCost)! ${spec.summaryId}"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Upgrade complete!",
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun plantCrop(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Tend the garden at Mercer Garage. No time passed.")
        }
        if (FacilityId.GARDEN_BED !in state.facilities) {
            return fail(state, "Build the Garden Bed first (2 Lumber, 1 Scrap, $5). No time passed.")
        }
        if (state.garden.hasCrop) {
            return fail(state, "A crop is already planted in the Garden Bed. No time passed.")
        }
        if (state.stamina < 2) {
            return fail(state, "Needs 2 stamina. Rest or eat a ration first. No time passed.")
        }
        val stashSeeds = state.stash[ItemId.SEED_PACKET] ?: 0
        val packSeeds = state.pack[ItemId.SEED_PACKET] ?: 0
        if (stashSeeds <= 0 && packSeeds <= 0) {
            return fail(state, "Needs 1 Seed Packet. Buy seeds at Bell's Market for $2. No time passed.")
        }

        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        if (stashSeeds > 0) removeFromMap(newStash, ItemId.SEED_PACKET, 1)
        else removeFromMap(newPack, ItemId.SEED_PACKET, 1)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            stash = newStash,
            pack = newPack,
            garden = GardenPlotState(
                hasCrop = true,
                growthTicks = 0,
                wateredToday = false,
                lastGrowthDay = state.day,
                plantedDay = state.day
            )
        )
        next = advanceTime(next, 10)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Planted 1 ${ItemId.SEED_PACKET.displayName} (10 min, 2 stamina). Water it to start growing.",
                "Menanam 1 ${L10n.itemName(ItemId.SEED_PACKET)} (10 mnt, 2⚡). Siram agar mulai tumbuh."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun waterPlot(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Tend the garden at Mercer Garage. No time passed.", "Rawat kebun di Mercer Garage."))
        }
        if (FacilityId.GARDEN_BED !in state.facilities || !state.garden.hasCrop) {
            return fail(state, L10n.t("Plant Tomato Seeds in the Garden Bed first. No time passed.", "Tanam Bibit Tomat di Kebun dulu."))
        }
        val reqTicks = GameRules.gardenTicksRequired(state)
        if (state.garden.growthTicks >= reqTicks) {
            return fail(state, L10n.t("The crop is already ripe and ready to harvest. No time passed.", "Tomat sudah matang dan siap dipanen."))
        }
        if (state.garden.wateredToday) {
            return fail(state, L10n.t("The plot is already watered today. It will grow at dawn. No time passed.", "Kebun sudah disiram hari ini. Akan tumbuh saat fajar."))
        }
        if (state.stamina < 2) {
            return fail(state, L10n.t("Needs 2 stamina. Rest or eat a ration first. No time passed.", "Butuh 2⚡. Istirahat atau makan dulu."))
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            garden = state.garden.copy(wateredToday = true)
        )
        next = advanceTime(next, 10)
        val remaining = (reqTicks - next.garden.growthTicks).coerceAtLeast(1)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Watered the Garden Bed (10 min, 2 stamina). Expected harvest: Day ${next.day + remaining}.",
                "Menyiram Kebun (10 mnt, 2⚡). Perkiraan panen: Hari ${next.day + remaining}."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun harvestPlot(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Harvest at Mercer Garage. No time passed.", "Panen di Mercer Garage."))
        }
        val reqTicks = GameRules.gardenTicksRequired(state)
        if (FacilityId.GARDEN_BED !in state.facilities || !state.garden.hasCrop || state.garden.growthTicks < reqTicks) {
            return fail(state, L10n.t("Crop is not ripe yet. Wait for $reqTicks watered dawn cycle(s). No time passed.", "Tomat belum matang. Tunggu ${reqTicks}× fajar setelah disiram."))
        }
        if (state.stamina < 2) {
            return fail(state, L10n.t("Needs 2 stamina. Rest or eat a ration first. No time passed.", "Butuh 2⚡. Istirahat atau makan dulu."))
        }

        val harvestQty = GameRules.gardenHarvestQty(state)
        val freeStash = GameRules.stashLimit(state) - GameRules.stashOrdinaryCount(state)
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        val toStash = minOf(harvestQty, freeStash)
        val toPack = harvestQty - toStash
        if (toPack > 0 && !GameRules.canFitInPack(state, ItemId.PRODUCE, toPack)) {
            return fail(
                state,
                L10n.t(
                    "Needs space in stash or pack for $harvestQty ${ItemId.PRODUCE.displayName}. Sell or unload items first. No time passed.",
                    "Butuh ruang di Gudang/Tas untuk $harvestQty ${L10n.itemName(ItemId.PRODUCE)}."
                )
            )
        }
        if (toStash > 0) addToMap(newStash, ItemId.PRODUCE, toStash)
        if (toPack > 0) addToMap(newPack, ItemId.PRODUCE, toPack)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            stash = newStash,
            pack = newPack,
            garden = GardenPlotState(),
            harvestCount = state.harvestCount + 1
        )
        next = advanceTime(next, 10)
        val unlockNote = if (next.harvestCount == 1 && GameRules.isPumpRepaired(next) && !GameRules.isBridgeOpen(next)) {
            L10n.t(" County Footbridge contributions are now open at Bell's Market!", " Setoran Jembatan Lembah kini terbuka di Bell's Market!")
        } else ""
        val msg = L10n.t(
            "Harvested $harvestQty ${ItemId.PRODUCE.displayName} (10 min, 2 stamina).$unlockNote",
            "Memanen $harvestQty ${L10n.itemName(ItemId.PRODUCE)} (10 mnt, 2⚡).$unlockNote"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun mineAtQuarry(state: GameState, material: ItemId, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.QUARRY) {
            return fail(state, "Mining and gathering offcuts happen at Slate Run Quarry. No time passed.")
        }
        if (material !in setOf(ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE, ItemId.IRON_ORE)) {
            return fail(state, "Choose Lumber, Scrap, Stone, or Iron Ore at the quarry. No time passed.")
        }
        val staminaCost = GameRules.mineStaminaCost(state)
        if (state.stamina < staminaCost) {
            return fail(
                state,
                "Needs $staminaCost stamina (have ${state.stamina}). Eat a ration or return to Mercer Garage to rest. No time passed."
            )
        }
        val baseYield = if (material == ItemId.LUMBER && GameRules.hasTool(state, ItemId.IRON_AXE)) 3 else 2
        val targetYield = baseYield + mg.bonusYield.coerceAtLeast(0)
        val actualYield = GameRules.maxQuantityFitInPack(state, material, targetYield)
        if (actualYield < 2) {
            val reason = GameRules.packFitFailureReason(state, material, 2)
                ?: "Pack limit reached."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Cannot carry 2 ${material.displayName}: $reason Unload at Mercer Garage or borrow Eli's cart. No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }

        val equippedState = if (material == ItemId.LUMBER) autoEquipHandIfInPack(state, ItemId.IRON_AXE) else state
        val newPack = equippedState.pack.toMutableMap()
        addToMap(newPack, material, actualYield)
        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        val effectiveCost = (staminaCost - mg.staminaRefund).coerceAtLeast(0)
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack
        )

        // Bonus geological/industrial side-drops strictly matching each Quarry node ("sesuai tempatnya")!
        val sideRoll = GameRules.deterministicRollPercent(
            state.worldSeed,
            state.day * 719L + next.lastActionId * 41L + material.rngOrdinal * 7L
        )
        val towerBonus = if (GameRules.hasRadioTower(state)) 15 else 0
        var sideDrop: Pair<ItemId, Int>? = null
        when (material) {
            ItemId.SCRAP -> {
                val sheetOdds = 15 + (if (mg.grade == MinigameGrade.PERFECT) 10 else 0) + towerBonus
                val bottleOdds = sheetOdds + 12
                if (sideRoll < sheetOdds && GameRules.canFitInPack(next, ItemId.SHEET_METAL, 1)) {
                    sideDrop = ItemId.SHEET_METAL to 1
                } else if (sideRoll < bottleOdds && GameRules.canFitInPack(next, ItemId.EMPTY_GLASS_BOTTLE, 1)) {
                    sideDrop = ItemId.EMPTY_GLASS_BOTTLE to 1
                }
            }
            ItemId.STONE -> {
                val oreOdds = 18 + if (mg.grade == MinigameGrade.PERFECT) 10 else 0
                val sandOdds = oreOdds + 15
                if (sideRoll < oreOdds && GameRules.canFitInPack(next, ItemId.IRON_ORE, 1)) {
                    sideDrop = ItemId.IRON_ORE to 1
                } else if (sideRoll < sandOdds && GameRules.canFitInPack(next, ItemId.RIVER_SAND, 1)) {
                    sideDrop = ItemId.RIVER_SAND to 1
                }
            }
            ItemId.IRON_ORE -> {
                val stoneOdds = 20 + if (mg.grade == MinigameGrade.PERFECT) 10 else 0
                val sandOdds = stoneOdds + 12
                if (sideRoll < stoneOdds && GameRules.canFitInPack(next, ItemId.STONE, 1)) {
                    sideDrop = ItemId.STONE to 1
                } else if (sideRoll < sandOdds && GameRules.canFitInPack(next, ItemId.RIVER_SAND, 1)) {
                    sideDrop = ItemId.RIVER_SAND to 1
                }
            }
            else -> Unit
        }
        var sideNote = ""
        if (sideDrop != null) {
            val (dropItem, dropQty) = sideDrop
            val updatedPack = next.pack.toMutableMap()
            addToMap(updatedPack, dropItem, dropQty)
            next = next.copy(pack = updatedPack)
            val rareTag = if (dropItem.rarity == ItemRarity.RARE) " ★" else ""
            sideNote = L10n.t(
                " +$dropQty ${dropItem.displayName}$rareTag!",
                " +$dropQty ${L10n.itemName(dropItem)}$rareTag!"
            )
        }

        next = advanceTime(next, 30)
        val (afterBp, bpNote) = tryRollBlueprintDrop(
            next,
            ItemId.BP_IRON_AXE,
            baseChancePct = (10 + mg.bonusBpChancePct).coerceAtMost(95),
            salt = next.day * 709L + next.lastActionId * 37L + material.rngOrdinal
        )
        next = afterBp
        val rareHit = sideDrop?.first?.rarity == ItemRarity.RARE
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Gathered $actualYield ${material.displayName} (30 min, $effectiveCost⚡).$sideNote$gradeTag$bpNote",
                "Mengumpulkan $actualYield ${L10n.itemName(material)} (30 mnt, $effectiveCost⚡).$sideNote$gradeTag$bpNote"
            ),
            sfxCue = if (bpNote.isNotEmpty() || rareHit || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else if (material == ItemId.LUMBER && GameRules.hasTool(state, ItemId.IRON_AXE)) SfxCue.CHOP else SfxCue.LOOT_PICKUP,
            subtitleCue = when {
                bpNote.isNotEmpty() -> L10n.t("Rare Blueprint found!", "Blueprint Langka ditemukan!")
                rareHit -> L10n.t("Rare Sheet Metal found!", "Pelat Baja Langka ditemukan!")
                mg.grade == MinigameGrade.PERFECT -> "PERFECT!"
                else -> "Item collected."
            }
        )
    }

    fun useInsightRevealBestSpot(state: GameState): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Use Insight at Lowwater Rail Yard to spot the best crate. No time passed.")
        }
        if ((state.skills[SkillId.INSIGHT] ?: 1) < 3) {
            return fail(state, "Requires Insight rank 3. Spend Character Points in Character sheet. No time passed.")
        }
        if (state.bestSpotRevealedDay == state.day) {
            return fail(state, "Already revealed the best search spot here today. No time passed.")
        }
        val s0 = GameRules.spotValueScore(state.worldSeed, state.day, 0)
        val s1 = GameRules.spotValueScore(state.worldSeed, state.day, 1)
        val bestIdx = if (s0 >= s1) 0 else 1
        val clue = GameRules.spotClueLabel(state.worldSeed, state.day, bestIdx)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            bestSpotRevealedDay = state.day,
            bestSpotIndex = bestIdx
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Insight Rank 3: Crate #${bestIdx + 1} has the best haul today. $clue",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun searchYardSpot(state: GameState, spotIndex: Int, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Search crates at Lowwater Rail Yard. No time passed.")
        }
        if (spotIndex !in 0..1) {
            return fail(state, "Invalid search spot. No time passed.")
        }
        if (state.pendingConflict != null) {
            return fail(state, "Resolve the current contested crate encounter first. No time passed.")
        }
        val existing = state.yardSpots[spotIndex] ?: SearchSpotState(spotIndex)
        if (existing.searchedDay == state.day) {
            return fail(state, "This spot has been searched today. Ordinary spots refresh tomorrow. No time passed.")
        }
        val cost = GameRules.searchStaminaCost(state)
        if (state.stamina < cost) {
            return fail(
                state,
                "Needs $cost stamina (have ${state.stamina}). Eat a ration or head home to rest. No time passed."
            )
        }

        // After tutorial, first ordinary yard search each day has 20% chance for Contested Crate before loot roll
        // Clean stealth lockpick (avoidConflict = true) bypasses the scavenger ambush cleanly!
        val tutorialOver = "tutorial.done" in state.flags || state.day > 1 || "pump_bearing_obtained" in state.flags
        if (!mg.avoidConflict && tutorialOver && state.contestedCheckedDay != state.day) {
            val hazardRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 313L + 19L)
            if (hazardRoll < 20) {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    contestedCheckedDay = state.day,
                    pendingConflict = ContestedCrateState(spotIndex = spotIndex)
                )
                return ActionOutcome(
                    state = next,
                    success = true,
                    message = "Someone has claimed this crate. How will you approach?",
                    sfxCue = SfxCue.WARNING
                )
            }
        }

        return completeYardSpotRoll(
            state.copy(contestedCheckedDay = state.day),
            spotIndex,
            consumeSearchCost = true,
            mg = mg
        )
    }

    fun resolveContestedTalk(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        if (insight >= 2) {
            val cleared = state.copy(
                lastActionId = state.lastActionId + 1,
                pendingConflict = null
            )
            val afterTime = advanceTime(cleared, 5)
            val res = completeYardSpotRoll(afterTime, conflict.spotIndex, consumeSearchCost = true)
            return res.copy(
                message = "Insight $insight calmed the scavenger peacefully (5 min). ${res.message}"
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = conflict.copy(talkTried = true, rationOfferAvailable = true)
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "They hesitate: \"Give me 1 Ration and the crate is yours.\" (5 min passed.)",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun resolveContestedTradeRation(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        if (!conflict.rationOfferAvailable) {
            return fail(state, "Talk to the scavenger first to negotiate a ration trade. No time passed.")
        }
        val rations = state.pack[ItemId.RATION] ?: 0
        if (rations <= 0) {
            return fail(state, "No Ration in your pack to trade. Withdraw or Stand Ground. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.RATION, 1)
        val afterTrade = advanceTime(
            state.copy(lastActionId = state.lastActionId + 1, pack = newPack, pendingConflict = null),
            5
        )
        val res = completeYardSpotRoll(afterTrade, conflict.spotIndex, consumeSearchCost = true)
        return res.copy(message = "Traded 1 Ration for the crate (5 min). ${res.message}")
    }

    fun resolveContestedWithdraw(state: GameState): ActionOutcome {
        if (state.pendingConflict == null) {
            return fail(state, "No contested crate encounter active. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = null
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "You backed off and left the crate alone (5 min).",
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun resolveContestedBrace(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        if (conflict.braced) {
            return fail(state, "Already braced. Brace does not stack — Push Back or Withdraw. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = conflict.copy(braced = true, exchanges = conflict.exchanges + 1)
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "You brace your footing (5 min). Next hit reduced from 10 HP to 5 HP.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun resolveContestedPushBack(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        val chance = GameRules.pushBackSuccessPercent(state)
        val roll = GameRules.deterministicRollPercent(
            state.worldSeed,
            state.day * 701L + conflict.spotIndex * 29L + conflict.exchanges * 17L + state.lastActionId * 3L
        )
        if (roll < chance) {
            val afterWin = advanceTime(
                state.copy(lastActionId = state.lastActionId + 1, pendingConflict = null),
                5
            )
            val res = completeYardSpotRoll(afterWin, conflict.spotIndex, consumeSearchCost = true)
            return res.copy(message = "Push Back succeeded ($chance% odds, 5 min)! ${res.message}")
        } else {
            val baseDmg = if (conflict.braced) 5 else 10
            val vestProtected = GameRules.hasHunterVest(state)
            val dmg = if (vestProtected) (baseDmg + 1) / 2 else baseDmg
            val newHp = (state.health - dmg).coerceAtLeast(0)
            var next = state.copy(
                lastActionId = state.lastActionId + 1,
                health = newHp,
                bruised = true,
                pendingConflict = if (newHp == 0) null else conflict.copy(
                    braced = false,
                    exchanges = conflict.exchanges + 1
                )
            )
            next = advanceTime(next, 5)
            val vestNote = if (vestProtected) L10n.t(" (Hunter Vest -50%!)", " (Rompi Kulit -50%!)") else ""
            val rescueNote = if (newHp == 0) " Health reached 0 HP — choose Rescue." else " You are Bruised (-2 lb carry cap)."
            return ActionOutcome(
                state = next,
                success = true,
                message = "Push Back failed ($chance% odds, 5 min). Took $dmg HP damage$vestNote (HP $newHp/100).$rescueNote",
                sfxCue = SfxCue.WARNING
            )
        }
    }

    fun searchBlueBoxcar(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "The exposed blue boxcar is at Lowwater Rail Yard. No time passed.")
        }
        if (!GameRules.isLowWaterOpen(state)) {
            return fail(
                state,
                "High water covers the railcar siding. Return during Low Water (Day 1 and every 3 days, 7:00 AM–12:00 PM). No time passed."
            )
        }
        if (state.boxcarSearchedDay == state.day && state.boxcarRemainingItems.isEmpty()) {
            return fail(state, "You already cleared the blue boxcar during today's low water. No time passed.")
        }
        val cost = GameRules.searchStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, "Needs $cost stamina (have ${state.stamina}). Eat a ration or return home. No time passed.")
        }

        val finishMinute = state.minuteOfDay + 15
        val newRested = if (state.restedCharges > 0) state.restedCharges - 1 else 0

        // Crossing noon deadline while searching -> Soaked (unless wearing Raincoat!) and no boxcar loot!
        if (finishMinute > EventId.LOW_WATER.closeMinute) {
            var next = state.copy(
                lastActionId = state.lastActionId + 1,
                stamina = (state.stamina - cost).coerceAtLeast(0),
                restedCharges = newRested,
                boxcarSearchedDay = state.day
            )
            next = advanceTime(next, 15)
            val shielded = GameRules.hasRainProtection(next)
            val soakedUntil = if (shielded) next.soakedUntilAbsMin else GameRules.nowAbsMin(next) + 90
            next = next.copy(
                soakedUntilAbsMin = soakedUntil,
                journalEntries = prependJournal(
                    next,
                    if (shielded) "Water surged into the blue boxcar past noon, but your Raincoat kept you dry. No boxcar loot."
                    else "Water surged into the blue boxcar past noon. Got Soaked (90 min) with no boxcar loot."
                )
            )
            return ActionOutcome(
                state = next,
                success = true,
                message = if (shielded) {
                    "Water rose past noon before you could finish! Your Raincoat kept you dry, but no boxcar loot."
                } else {
                    "Water rose past noon before you could finish! You escaped safely, Soaked for 90 min, with no boxcar loot."
                },
                sfxCue = SfxCue.WATER_RISE,
                subtitleCue = "Water is rising."
            )
        }

        val found = linkedMapOf<ItemId, Int>()
        val alreadyOwnsBearing = (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            ItemId.PUMP_BEARING in state.questStash
        val needsBearing = !alreadyOwnsBearing && !GameRules.isPumpRepaired(state)
        if (needsBearing) {
            found[ItemId.PUMP_BEARING] = 1
        }
        // Bonus salvage in boxcar
        val sharedWithJune = "june.share.accept" in state.flags && "june.share.kept" !in state.flags && "june.share.broken" !in state.flags
        val juneClueBonus = "june.share.kept" in state.flags
        if (sharedWithJune) {
            found[ItemId.SCRAP] = 2 // 1 for player + 1 promised share decision
        } else if (juneClueBonus) {
            found[ItemId.SCRAP] = (found[ItemId.SCRAP] ?: 0) + 2
            found[ItemId.LUMBER] = 1
        } else if (!needsBearing) {
            found[ItemId.SCRAP] = 2
        }

        // Rare Sheet Metal bonus salvage inside exposed Blue Boxcar (30% normal / 50% PERFECT)
        val boxSheetRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 1171L + 29L)
        if (boxSheetRoll < (30 + if (mg.grade == MinigameGrade.PERFECT) 20 else 0)) {
            found[ItemId.SHEET_METAL] = (found[ItemId.SHEET_METAL] ?: 0) + 1
        }

        // Low-chance Blueprint: Oilskin Raincoat roll inside dry Blue Boxcar (boosted in Rain & Perfect Lockpick!)
        var bpPityNext = state.blueprintPity
        if (GameRules.needsBlueprintDrop(state, ItemId.BP_RAINCOAT)) {
            val baseChance = (if (state.weather == WeatherType.RAIN) 22 else 10) + mg.bonusBpChancePct
            val pity = bpPityNext[ItemId.BP_RAINCOAT] ?: 0
            val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 1153L + 41L)
            if (roll < (baseChance + pity * 6).coerceAtMost(100)) {
                found[ItemId.BP_RAINCOAT] = 1
                bpPityNext = bpPityNext - ItemId.BP_RAINCOAT
            } else {
                bpPityNext = bpPityNext + (ItemId.BP_RAINCOAT to (pity + 1))
            }
        }
        val bonusCash = mg.bonusCash.coerceAtLeast(0)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            cash = state.cash + bonusCash,
            restedCharges = newRested,
            boxcarSearchedDay = state.day,
            boxcarRemainingItems = found,
            blueprintPity = bpPityNext,
            completedEventKeys = state.completedEventKeys + "${EventId.LOW_WATER.id}_${state.day}",
            flags = state.flags + "tutorial.done",
            pendingShareDecision = sharedWithJune,
            pendingShareItem = if (sharedWithJune) ItemId.SCRAP else null
        )
        next = advanceTime(next, 15)

        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "event_low_water_day_${state.day}", 25)
        next = afterXp

        val itemDesc = found.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
        val shareNote = if (sharedWithJune) " June waits by the door for her promised share." else ""
        val cashNote = if (bonusCash > 0) " ★ Stealth Bonus +$$bonusCash!" else ""
        val msg = "Searched the dry blue boxcar (15 min, $cost⚡). Found: $itemDesc.$cashNote$shareNote"
        next = next.copy(journalEntries = prependJournal(next, msg))

        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = if (mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.LOOT_PICKUP,
            subtitleCue = if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else "Item collected.",
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun resolveJuneShare(state: GameState, honorPromise: Boolean): ActionOutcome {
        if (!state.pendingShareDecision) {
            return fail(state, "No pending share decision with June. No time passed.")
        }
        val shareItem = state.pendingShareItem ?: ItemId.SCRAP
        val remaining = state.boxcarRemainingItems.toMutableMap()
        val pack = state.pack.toMutableMap()

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingShareDecision = false,
            pendingShareItem = null
        )

        if (honorPromise) {
            if ((remaining[shareItem] ?: 0) > 0) {
                removeFromMap(remaining, shareItem, 1)
            } else if ((pack[shareItem] ?: 0) > 0) {
                removeFromMap(pack, shareItem, 1)
            }
            next = next.copy(
                boxcarRemainingItems = remaining,
                pack = pack,
                flags = (next.flags - "june.share.accept" - "june.share.broken") + "june.share.kept"
            )
            next = resolvePromiseTrustOnce(next, "june_share_promise", NpcId.JUNE, kept = true)
            val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_LANTERN)) {
                grantBlueprintItem(next, ItemId.BP_LANTERN)
            } else {
                next to ""
            }
            next = afterBp
            val msg = "You handed June 1 ${shareItem.displayName} as promised. June's Trust increased (+1). She'll help with dry clues and cart assembly.$bpNote"
            next = next.copy(journalEntries = prependJournal(next, msg))
            return ActionOutcome(state = next, success = true, message = msg, sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.UI_CONFIRM)
        } else {
            next = next.copy(
                flags = (next.flags - "june.share.accept" - "june.share.kept") + "june.share.broken"
            )
            next = resolvePromiseTrustOnce(next, "june_share_promise", NpcId.JUNE, kept = false)
            val msg = "You kept the whole haul. June remembers the broken word (Trust -1)."
            next = next.copy(journalEntries = prependJournal(next, msg))
            return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.WARNING)
        }
    }

    fun takeLootItem(state: GameState, fromBoxcar: Boolean, spotIndex: Int, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Return to Lowwater Rail Yard to pick up items there. No time passed.")
        }
        val sourceMap = if (fromBoxcar) {
            state.boxcarRemainingItems
        } else {
            state.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        val available = sourceMap[item] ?: 0
        if (qty <= 0 || available < qty) {
            return fail(state, "Item is no longer at this spot. No time passed.")
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: "Pack is full."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Cannot take $qty ${item.displayName}: $reason Leave an ordinary item or unload at home — unclaimed loot stays until tomorrow. No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }

        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, qty)
        val updatedSource = sourceMap.toMutableMap()
        removeFromMap(updatedSource, item, qty)

        val nextFlags = if (item == ItemId.PUMP_BEARING) state.flags + "pump_bearing_obtained" else state.flags
        val next = if (fromBoxcar) {
            state.copy(
                lastActionId = state.lastActionId + 1,
                pack = newPack,
                boxcarRemainingItems = updatedSource,
                flags = nextFlags
            )
        } else {
            val spots = state.yardSpots.toMutableMap()
            val prev = spots[spotIndex] ?: SearchSpotState(spotIndex)
            spots[spotIndex] = prev.copy(remainingItems = updatedSource)
            state.copy(
                lastActionId = state.lastActionId + 1,
                pack = newPack,
                yardSpots = spots,
                flags = nextFlags
            )
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "Took $qty ${item.displayName}.",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun takeAllLootFromSpot(state: GameState, fromBoxcar: Boolean, spotIndex: Int): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Return to Lowwater Rail Yard to pick up items there. No time passed.")
        }
        val initialSource = if (fromBoxcar) {
            state.boxcarRemainingItems
        } else {
            state.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        if (initialSource.isEmpty()) {
            return fail(state, "No items left at this spot. No time passed.")
        }
        // Prioritize Pump Bearing (quest item), then lighter/higher-value items
        val prioritized = initialSource.entries.sortedWith(
            compareBy<Map.Entry<ItemId, Int>> { if (it.key == ItemId.PUMP_BEARING) 0 else 1 }
                .thenBy { it.key.weightHalfLb }
                .thenBy { it.key.id }
        )
        var current = state
        val taken = linkedMapOf<ItemId, Int>()
        for ((item, qty) in prioritized) {
            val fitQty = GameRules.maxQuantityFitInPack(current, item, qty)
            if (fitQty > 0) {
                val res = takeLootItem(current, fromBoxcar, spotIndex, item, fitQty)
                if (res.success) {
                    current = res.state
                    taken[item] = (taken[item] ?: 0) + fitQty
                }
            }
        }
        if (taken.isEmpty()) {
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Pack is full (${GameClock.formatWeightPack(GameRules.packWeightHalfLb(state), GameRules.packLimitHalfLb(state))}, ${GameRules.packSlotsUsed(state)}/${GameRules.packSlotLimit(state)} slots). Unload at Mercer Garage — unclaimed items stay until tomorrow.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val remainingMap = if (fromBoxcar) {
            current.boxcarRemainingItems
        } else {
            current.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        val takenDesc = taken.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
        val leftNote = if (remainingMap.isNotEmpty()) {
            val leftDesc = remainingMap.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
            " Left behind (stays until tomorrow): $leftDesc."
        } else ""
        return ActionOutcome(
            state = current,
            success = true,
            message = "Took $takenDesc.$leftNote",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun leaveSpotLoot(state: GameState, fromBoxcar: Boolean, spotIndex: Int): ActionOutcome {
        val next = if (fromBoxcar) {
            state.copy(lastActionId = state.lastActionId + 1, boxcarRemainingItems = emptyMap())
        } else {
            val spots = state.yardSpots.toMutableMap()
            val prev = spots[spotIndex] ?: SearchSpotState(spotIndex)
            spots[spotIndex] = prev.copy(remainingItems = emptyMap())
            state.copy(lastActionId = state.lastActionId + 1, yardSpots = spots)
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "Left remaining items behind.",
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun sellToMarket(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, L10n.t("Sell goods at Bell's Market. No time passed.", "Jual barang di Bell's Market."))
        }
        val price = item.sellPrice
            ?: return fail(state, L10n.t("${item.displayName} cannot be sold at Bell's Market. No time passed.", "${L10n.itemName(item)} tidak bisa dijual di Bell's Market."))
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, L10n.t("You only have $carried ${item.displayName} in your pack. Bring goods from Mercer Garage. No time passed.", "Kamu hanya punya $carried ${L10n.itemName(item)} di Tas."))
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, item, qty)
        val staffed = GameRules.isMarketStaffed(state)
        val total = GameRules.effectiveMarketSellTotal(state, item, qty)
        val channel = if (staffed) L10n.t("sold at counter", "kasir buka 100%") else L10n.t("drop box 85%", "kotak drop 85%")
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + total
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Sold $qty ${item.displayName} for $$total ($channel).",
                "Menjual $qty ${L10n.itemName(item)} seharga $$total ($channel)."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun buyFromMarket(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, L10n.t("Buy supplies at Bell's Market. No time passed.", "Beli persediaan di Bell's Market."))
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} ${L10n.t("Purchases wait for a staffed shift. No time passed.", "Pembelian menunggu kasir buka.")}")
        }
        if (item.buyPrice == null) {
            return fail(state, L10n.t("${item.displayName} is not sold here. No time passed.", "${L10n.itemName(item)} tidak dijual di sini."))
        }
        val price = GameRules.effectiveMarketBuyPrice(state, item)
        val total = price * qty
        if (state.cash < total) {
            return fail(state, L10n.t("Needs $$total (you have $${state.cash}). Sell goods first. No time passed.", "Butuh $$total (uangmu $${state.cash}). Jual barang dulu."))
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: L10n.t("Pack limit reached.", "Batas Tas tercapai.")
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = L10n.t("Cannot carry $qty ${item.displayName}: $reason No time passed.", "Tidak muat $qty ${L10n.itemName(item)}: $reason"),
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, qty)
        val newFlags = if (item == ItemId.PUMP_BEARING) state.flags + "pump_bearing_obtained" else state.flags
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - total,
            flags = newFlags
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Bought $qty ${item.displayName} for $$total.", "Membeli $qty ${L10n.itemName(item)} seharga $$total."),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun exchangeProduceForRation(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, L10n.t("Exchange crops for rations at Bell's Market. No time passed.", "Tukar Tomat Lembah dengan Ransum di Bell's Market."))
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} No time passed.")
        }
        val exchangeErr = GameRules.exchangeProduceFailureReason(state)
        if (exchangeErr != null) {
            return fail(state, "$exchangeErr No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.PRODUCE, 1)
        addToMap(newPack, ItemId.RATION, 1)
        val next = state.copy(lastActionId = state.lastActionId + 1, pack = newPack)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Exchanged 1 ${ItemId.PRODUCE.displayName} for 1 ${ItemId.RATION.displayName}.",
                "Menukar 1 ${L10n.itemName(ItemId.PRODUCE)} → 1 ${L10n.itemName(ItemId.RATION)}."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun receiveFirstAid(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, L10n.t("Buy First Aid Kits at Bell's Market.", "Beli Kotak P3K di Bell's Market."))
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} ${L10n.t("First Aid Kits wait for a staffed shift.", "Pembelian Kotak P3K menunggu kasir buka.")}")
        }
        val freeAvailable = "mae.free_aid_available" in state.flags
        val cost = if (freeAvailable) 0 else GameRules.effectiveMarketBuyPrice(state, ItemId.FIRST_AID_KIT)
        if (state.cash < cost) {
            return fail(
                state,
                L10n.t(
                    "First Aid Kit costs $$cost (you have $${state.cash}). Sell goods first.",
                    "Kotak P3K berharga $$cost (uangmu $${state.cash}). Jual barang dulu."
                )
            )
        }
        if (!GameRules.canFitInPack(state, ItemId.FIRST_AID_KIT, 1)) {
            val reason = GameRules.packFitFailureReason(state, ItemId.FIRST_AID_KIT, 1)
                ?: L10n.t("Pack limit reached.", "Batas Tas tercapai.")
            return fail(state, L10n.t("Cannot carry First Aid Kit: $reason", "Tidak muat membawa Kotak P3K: $reason"))
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, ItemId.FIRST_AID_KIT, 1)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - cost,
            flags = if (freeAvailable) state.flags - "mae.free_aid_available" else state.flags
        )
        val priceNote = if (freeAvailable) L10n.t("FREE from Mae!", "GRATIS dari Mae!") else "$$cost"
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Received 1 First Aid Kit ($priceNote) — packed! Use anytime for +70 HP, +15⚡ & full status cure.",
                "Dapat 1 Kotak P3K ($priceNote) — masuk Tas! Gunakan kapan saja untuk +70 HP, +15⚡ & sembuh total."
            ),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun contributeToFootbridge(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Contribute to the County Footbridge at Bell's Market board. No time passed.")
        }
        if (!GameRules.isPumpRepaired(state) || state.harvestCount < 1) {
            return fail(
                state,
                "County Footbridge unlocks after repairing the Irrigation Pump and harvesting your first crop. No time passed."
            )
        }
        if (GameRules.isBridgeOpen(state)) {
            return fail(state, "The County Footbridge is already open. No time passed.")
        }

        val remL = (16 - state.footbridgeLumber).coerceAtLeast(0)
        val remSt = (10 - state.footbridgeStone).coerceAtLeast(0)
        val remSc = (8 - state.footbridgeScrap).coerceAtLeast(0)
        val remCash = (45 - state.footbridgeCash).coerceAtLeast(0)

        val addL = minOf(remL, state.pack[ItemId.LUMBER] ?: 0)
        val addSt = minOf(remSt, state.pack[ItemId.STONE] ?: 0)
        val remStAfterSlate = (remSt - addSt).coerceAtLeast(0)
        val addSand = minOf(remStAfterSlate, state.pack[ItemId.RIVER_SAND] ?: 0)
        val addSc = minOf(remSc, state.pack[ItemId.SCRAP] ?: 0)
        val remScAfterScrap = (remSc - addSc).coerceAtLeast(0)
        val availSheet = state.pack[ItemId.SHEET_METAL] ?: 0
        val addSheet = if (remScAfterScrap > 0 && availSheet > 0) minOf(availSheet, (remScAfterScrap + 1) / 2) else 0
        val sheetScrapCredit = minOf(remScAfterScrap, addSheet * 2)
        val addCash = minOf(remCash, state.cash)

        if (addL == 0 && addSt == 0 && addSand == 0 && addSc == 0 && addSheet == 0 && addCash == 0) {
            return fail(
                state,
                L10n.t(
                    "Nothing needed in pack or wallet to contribute (remaining: $remL Planks, $remSt Slate/Sand, $remSc Scrap/Sheet, $$remCash). No time passed.",
                    "Tidak ada material dibutuhkan di Tas/dompet (sisa: $remL Papan, $remSt Batu/Pasir, $remSc Besi/Pelat, $$remCash)."
                )
            )
        }

        val newPack = state.pack.toMutableMap()
        if (addL > 0) removeFromMap(newPack, ItemId.LUMBER, addL)
        if (addSt > 0) removeFromMap(newPack, ItemId.STONE, addSt)
        if (addSand > 0) removeFromMap(newPack, ItemId.RIVER_SAND, addSand)
        if (addSc > 0) removeFromMap(newPack, ItemId.SCRAP, addSc)
        if (addSheet > 0) removeFromMap(newPack, ItemId.SHEET_METAL, addSheet)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - addCash,
            footbridgeLumber = state.footbridgeLumber + addL,
            footbridgeStone = state.footbridgeStone + addSt + addSand,
            footbridgeScrap = state.footbridgeScrap + addSc + sheetScrapCredit,
            footbridgeCash = state.footbridgeCash + addCash
        )

        val parts = buildList {
            if (addL > 0) add("$addL ${L10n.itemName(ItemId.LUMBER)}")
            if (addSt > 0) add("$addSt ${L10n.itemName(ItemId.STONE)}")
            if (addSand > 0) add("$addSand ${L10n.itemName(ItemId.RIVER_SAND)}")
            if (addSc > 0) add("$addSc ${L10n.itemName(ItemId.SCRAP)}")
            if (addSheet > 0) add("$addSheet ${L10n.itemName(ItemId.SHEET_METAL)} (+$sheetScrapCredit)")
            if (addCash > 0) add("$$addCash")
        }
        val readyNote = if (GameRules.isFootbridgeReadyToBuild(next)) {
            " All materials gathered — tap Complete Footbridge (120 min)!"
        } else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = "Contributed ${parts.joinToString(", ")} to the County Footbridge.$readyNote",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun completeFootbridge(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Complete the County Footbridge at Bell's Market board. No time passed.")
        }
        if (!GameRules.isFootbridgeReadyToBuild(state)) {
            val rem = GameRules.footbridgeRemaining(state)
            return fail(
                state,
                "Still needs ${rem["lumber"]} Lumber, ${rem["stone"]} Stone, ${rem["scrap"]} Scrap, and $${rem["cash"]} (plus repaired pump and first harvest). No time passed."
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.COUNTY_FOOTBRIDGE,
            flags = state.flags + "footbridge_complete" + "chapter1_complete"
        )
        next = advanceTime(next, FacilityId.COUNTY_FOOTBRIDGE.baseMinutes)
        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "build_county_footbridge", 25)
        next = afterXp
        val msg = L10n.t(
            "County Footbridge reopened (120 min)! Market ↔ Rail Yard is now a permanent 15-minute shortcut.",
            "Jembatan Lembah dibuka kembali (120 mnt)! Jalan pintas Market ↔ Rail Yard 15 menit kini aktif permanen."
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Construction complete.",
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun completeSupplyOrder(state: GameState, choice: SupplyRewardChoice): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Turn in supply orders at Bell's Market board. No time passed.")
        }
        if (!GameRules.isBridgeOpen(state)) {
            return fail(state, "Supply orders open after the County Footbridge is rebuilt. No time passed.")
        }
        val reqItem = GameRules.supplyOrderMaterial(state.day)
        val carried = state.pack[reqItem] ?: 0
        if (carried < 6) {
            return fail(
                state,
                "Current supply order needs 6 ${reqItem.displayName} in your pack (have $carried). No time passed."
            )
        }
        val uniqueRemaining = !state.supplyOrder.claimedGarageSign || !state.supplyOrder.claimedResidentStory
        if (choice == SupplyRewardChoice.CASH_PAYOUT && uniqueRemaining) {
            return fail(state, "Claim the unique Garage Sign and Resident Story rewards before choosing the $18 payout. No time passed.")
        }
        if (choice == SupplyRewardChoice.GARAGE_SIGN && state.supplyOrder.claimedGarageSign) {
            return fail(state, "You already claimed the Garage Sign. Choose Resident Story or $18 payout. No time passed.")
        }
        if (choice == SupplyRewardChoice.RESIDENT_STORY && state.supplyOrder.claimedResidentStory) {
            return fail(state, "You already claimed the Resident Story. Choose Garage Sign or $18 payout. No time passed.")
        }

        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, reqItem, 6)

        var newCash = state.cash
        var newFlags = state.flags
        var newOrder = state.supplyOrder.copy(completedCount = state.supplyOrder.completedCount + 1)
        val rewardText = when (choice) {
            SupplyRewardChoice.GARAGE_SIGN -> {
                newFlags = newFlags + "cosmetic.garage_sign"
                newOrder = newOrder.copy(claimedGarageSign = true)
                "Mounted a hand-painted \"MERCER GARAGE\" sign above your bay."
            }
            SupplyRewardChoice.RESIDENT_STORY -> {
                newFlags = newFlags + "story.resident_unlocked"
                newOrder = newOrder.copy(claimedResidentStory = true)
                "Story unlocked — June, Eli, and Mae recount the night the reservoir trestle washed out six years ago."
            }
            SupplyRewardChoice.CASH_PAYOUT -> {
                newCash += 18
                "Received $18 supply order payout."
            }
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = newCash,
            flags = newFlags,
            supplyOrder = newOrder
        )
        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "order_day_${state.day}", 15)
        next = afterXp
        next = next.copy(journalEntries = prependJournal(next, "Supply order filled (6 ${reqItem.displayName}): $rewardText"))
        return ActionOutcome(
            state = next,
            success = true,
            message = "Supply order complete! $rewardText",
            sfxCue = SfxCue.BUILD_COMPLETE,
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun acceptMarketRun(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Accept Market Run at Bell's Market board. No time passed.")
        }
        if (!GameRules.isMarketRunActive(state) || GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            return fail(state, "No active Market Run order right now. No time passed.")
        }
        if (state.marketRunAcceptedDay == state.day) {
            return fail(state, "You already accepted today's Market Run. Deliver 3 Lumber before 4:00 PM. No time passed.")
        }
        val promise = ActivePromise(
            id = "eli_market_run_day_${state.day}",
            npcId = NpcId.ELI,
            title = "Market Run",
            terms = "Deliver 3 Lumber to Bell's Market by 4:00 PM for $12.",
            deadlineDay = state.day,
            deadlineMinute = EventId.MARKET_RUN.closeMinute,
            destination = LocationId.MARKET
        )
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            marketRunAcceptedDay = state.day,
            activePromises = upsertPromise(state.activePromises, promise),
            journalEntries = prependJournal(state, "Accepted Market Run: deliver 3 Lumber to Bell's Market by 4:00 PM for $12.")
        )
        val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
        return ActionOutcome(
            state = next,
            success = true,
            message = "Accepted Market Run. Deliver 3 Lumber here before 4:00 PM for $12.",
            sfxCue = SfxCue.UI_CONFIRM,
            hint = hint
        )
    }

    fun deliverMarketRun(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Deliver Market Run lumber at Bell's Market. No time passed.")
        }
        if (!GameRules.isMarketRunActive(state) || GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            return fail(state, "Market Run is not open right now. No time passed.")
        }
        val carried = state.pack[ItemId.LUMBER] ?: 0
        if (carried < 3) {
            return fail(state, "Needs 3 Lumber in your pack (have $carried). Gather Lumber at Slate Run Quarry. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.LUMBER, 3)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + 12,
            marketRunAcceptedDay = null,
            completedEventKeys = state.completedEventKeys + "${EventId.MARKET_RUN.id}_${state.day}"
        )
        // Improve Eli's trust on first successful Market Run promise
        next = resolvePromiseTrustOnce(next, "eli_market_run_first", NpcId.ELI, kept = true)
        next = markPromiseStatus(next, "eli_market_run_day_${state.day}", PromiseStatus.KEPT)

        val (afterEventXp, xp1, lvl1) = awardXpOnce(next, "event_market_run_day_${state.day}", 25)
        val (afterOrderXp, xp2, lvl2) = awardXpOnce(afterEventXp, "order_day_${state.day}", 15)
        next = afterOrderXp

        val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_IRON_AXE)) {
            grantBlueprintItem(next, ItemId.BP_IRON_AXE)
        } else {
            next to ""
        }
        next = afterBp
        val msg = "Delivered 3 Lumber for Market Run! Paid $12.$bpNote"
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
            xpGained = xp1 + xp2,
            leveledUp = lvl1 || lvl2
        )
    }

    fun returnBorrowedCart(state: GameState): ActionOutcome {
        if (state.location != LocationId.QUARRY) {
            return fail(state, "Return Eli's cart at Slate Run Quarry. No time passed.")
        }
        if (state.cartLoanActiveDay != state.day) {
            return fail(state, "You do not have an active borrowed cart to return. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cartLoanActiveDay = null,
            flags = (state.flags - "eli.loan.overdue") + "eli.loan.kept"
        )
        next = resolvePromiseTrustOnce(next, "eli_cart_first", NpcId.ELI, kept = true)
        next = markPromiseStatus(next, "eli_cart_day_${state.day}", PromiseStatus.KEPT)
        val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_IRON_AXE)) {
            grantBlueprintItem(next, ItemId.BP_IRON_AXE)
        } else {
            next to ""
        }
        next = afterBp
        val msg = "Returned Eli's cart on time! You can borrow it once per day (+6 lb until 6:00 PM).$bpNote"
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(state = next, success = true, message = msg, sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.UI_CONFIRM)
    }

    fun handleDialogueOutcome(state: GameState, outcomeKey: String): ActionOutcome {
        return when (outcomeKey) {
            "dialogue.close" -> ActionOutcome(state = state, success = true, message = "", sfxCue = SfxCue.UI_BACK)

            "june.share.accept" -> {
                val promise = ActivePromise(
                    id = "june_share_promise",
                    npcId = NpcId.JUNE,
                    title = "Split the boxcar haul",
                    terms = "Search the dry blue boxcar before noon and give June 1 salvage unit if found.",
                    deadlineDay = state.day,
                    deadlineMinute = EventId.LOW_WATER.closeMinute,
                    destination = LocationId.RAIL_YARD
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = state.flags + "june.share.accept",
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Agreed to split the Low Water boxcar haul with June.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Agreed to split the haul with June. Search the blue boxcar before noon.",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "june.share.decline" -> {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = (state.flags - "june.share.accept") + "june.share.declined_day_${state.day}"
                )
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "You chose to search the blue boxcar alone. No promise made.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "yard.reveal_clue" -> {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    journalEntries = prependJournal(
                        state,
                        "June's clue: Enter the blue boxcar from the north door during Low Water for extra dry salvage."
                    )
                )
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "June showed you the dry entry on the blue door. Future Low Water searches yield extra salvage.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "journal.pump_hint" -> {
                val msg = "Repair hint: Build Workbench (4 Lumber, 4 Scrap, $10), then repair Irrigation Pump (1 Pump Bearing, 2 Scrap, $8)."
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    journalEntries = prependJournal(state, msg)
                )
                ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "eli.loan.accept", "eli.loan.check" -> {
                if (GameRules.hasPersonalCart(state)) {
                    return fail(state, "You already built your own Field Cart (+6 lb). Personal and loaned carts do not stack. No time passed.")
                }
                if ("eli.loan.overdue" in state.flags) {
                    return fail(state, "Cart borrowing is suspended until you repay Eli with 2 Lumber. No time passed.")
                }
                if (state.cartLoanActiveDay == state.day) {
                    return fail(state, "You already have Eli's cart today. Return it to the quarry by 6:00 PM. No time passed.")
                }
                if (state.cartLoanUsedDay == state.day) {
                    return fail(state, "Eli lends his cart once per day. Come back tomorrow. No time passed.")
                }
                if (state.minuteOfDay >= 18 * 60) {
                    return fail(state, "Too late to borrow the cart today (due by 6:00 PM). Ask tomorrow. No time passed.")
                }
                val promise = ActivePromise(
                    id = "eli_cart_day_${state.day}",
                    npcId = NpcId.ELI,
                    title = "Return Eli's cart",
                    terms = "Return the borrowed cart to Slate Run Quarry by 6:00 PM today.",
                    deadlineDay = state.day,
                    deadlineMinute = 18 * 60,
                    destination = LocationId.QUARRY
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    cartLoanActiveDay = state.day,
                    cartLoanUsedDay = state.day,
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Borrowed Eli's cart (+6 lb). Return to Slate Run Quarry by 6:00 PM.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Borrowed Eli's cart (+6 lb carry cap until 6:00 PM). Return it at the quarry on time!",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "eli.loan.repair" -> {
                val carried = state.pack[ItemId.LUMBER] ?: 0
                if (carried < 2) {
                    return fail(state, "Bring 2 Lumber in your pack to make Eli square (have $carried). No time passed.")
                }
                val newPack = state.pack.toMutableMap()
                removeFromMap(newPack, ItemId.LUMBER, 2)
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    flags = state.flags - "eli.loan.overdue"
                )
                ActionOutcome(
                    state = next.copy(journalEntries = prependJournal(next, "Repaid Eli with 2 Lumber. Cart borrowing restored.")),
                    success = true,
                    message = "Gave Eli 2 Lumber. Borrowing his cart is open again.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "quarry.inspect" -> ActionOutcome(
                state = state,
                success = true,
                message = "Work face holds guaranteed Stone (3 lb), Scrap (1 lb), and Lumber offcuts (2 lb) — 2 units per 30-min gather.",
                sfxCue = SfxCue.UI_CONFIRM
            )

            "mae.delivery.complete" -> {
                val rations = state.pack[ItemId.RATION] ?: 0
                if (rations <= 0) {
                    return fail(state, "You have no Ration in your pack. Buy one at Bell's Market or grab one from Mercer Garage. No time passed.")
                }
                val newPack = state.pack.toMutableMap()
                removeFromMap(newPack, ItemId.RATION, 1)
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    quarryCallPromisedDay = null,
                    completedEventKeys = state.completedEventKeys + "${EventId.QUARRY_CALL.id}_${state.day}",
                    flags = (state.flags - "mae.delivery.broken") + "mae.delivery.kept" + "mae.free_aid_available"
                )
                next = resolvePromiseTrustOnce(next, "mae_delivery_first", NpcId.MAE, kept = true)
                next = markPromiseStatus(next, "mae_quarry_day_${state.day}", PromiseStatus.KEPT)
                val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "event_quarry_call_day_${state.day}", 25)
                next = afterXp
                val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_RAINCOAT)) {
                    grantBlueprintItem(next, ItemId.BP_RAINCOAT)
                } else {
                    next to ""
                }
                next = afterBp
                val msg = "Delivered 1 Ration to Mae at the quarry! Mae unlocked one free first-aid treatment at Bell's Market.$bpNote"
                next = next.copy(journalEntries = prependJournal(next, msg))
                ActionOutcome(
                    state = next,
                    success = true,
                    message = msg,
                    sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
                    xpGained = xpGained,
                    leveledUp = leveledUp
                )
            }

            "mae.delivery.promise" -> {
                val promise = ActivePromise(
                    id = "mae_quarry_day_${state.day}",
                    npcId = NpcId.MAE,
                    title = "Deliver 1 Ration to Quarry",
                    terms = "Bring 1 Ration to Mae at Slate Run Quarry before 3:00 PM.",
                    deadlineDay = state.day,
                    deadlineMinute = EventId.QUARRY_CALL.closeMinute,
                    destination = LocationId.QUARRY
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    quarryCallPromisedDay = state.day,
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Promised Mae 1 Ration at Slate Run Quarry before 3:00 PM.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Promised to bring Mae 1 Ration at the quarry before 3:00 PM.",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "mae.aid.check" -> receiveFirstAid(state)

            "market.trade" -> ActionOutcome(
                state = state,
                success = true,
                message = "Trade counter is open below.",
                sfxCue = SfxCue.UI_CONFIRM
            )

            // --- Silas Boone (Wandering River Trader) Questline & Trades ---
            "silas.quest1.accept" -> {
                val promise = ActivePromise(
                    id = "silas_fish_quest",
                    npcId = NpcId.SILAS,
                    title = L10n.t("Silas: Catch 2 River Catfish", "Silas: Tangkap 2 Lele Sungai"),
                    terms = L10n.t(
                        "Learn & craft a Willow Fishing Rod, carry it in Pack, catch 2 River Catfish, and deliver to Silas for 2 Copper Coils + $10.",
                        "Pelajari & craft Joran Pancing, bawa di Tas, tangkap 2 Lele Sungai, serahkan ke Silas untuk 2 Gulungan Tembaga + $10."
                    ),
                    deadlineDay = state.day + 10,
                    deadlineMinute = 18 * 60,
                    destination = GameRules.npcLocation(state, NpcId.SILAS)
                )
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    silasQuestStage = 1,
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Accepted Silas Boone's trade: deliver 2 River Catfish for 2 Copper Coils + $10.")
                )
                val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_FISHING_ROD)) {
                    grantBlueprintItem(next, ItemId.BP_FISHING_ROD)
                } else {
                    next to ""
                }
                next = afterBp
                ActionOutcome(
                    state = next,
                    success = true,
                    message = L10n.t(
                        "Silas's Mission started! Bring 2 River Catfish for 2 Copper Coils + $10.$bpNote",
                        "Misi Silas dimulai! Bawakan 2 Lele Sungai untuk 2 Gulungan Tembaga + $10.$bpNote"
                    ),
                    sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.UI_CONFIRM
                )
            }

            "silas.quest1.deliver" -> {
                val fish = state.pack[ItemId.FISH] ?: 0
                if (fish < 2) {
                    return fail(state, L10n.t("Carry 2 River Catfish in your pack first.", "Bawa 2 Lele Sungai di tasmu dulu."))
                }
                val newPack = state.pack.toMutableMap()
                val newStash = state.stash.toMutableMap()
                removeFromMap(newPack, ItemId.FISH, 2)
                val temp = state.copy(pack = newPack)
                val fitCopper = GameRules.maxQuantityFitInPack(temp, ItemId.COPPER_WIRE, 2)
                if (fitCopper > 0) addToMap(newPack, ItemId.COPPER_WIRE, fitCopper)
                if (fitCopper < 2) addToMap(newStash, ItemId.COPPER_WIRE, 2 - fitCopper)

                val nextPromise = ActivePromise(
                    id = "silas_herb_quest",
                    npcId = NpcId.SILAS,
                    title = L10n.t("Silas: Gather 2 Wild Yarrow", "Silas: Cari 2 Daun Yarrow"),
                    terms = L10n.t(
                        "Forage 2 Wild Yarrow in Pine Ridge Woods and deliver to Silas for 2 Dry-Cell Batteries + 1 Catfish Tomato Stew.",
                        "Cari 2 Daun Yarrow di Hutan Pine Ridge, serahkan ke Silas untuk 2 Baterai 6V + 1 Sup Lele Tomat."
                    ),
                    deadlineDay = state.day + 12,
                    deadlineMinute = 18 * 60,
                    destination = GameRules.npcLocation(state, NpcId.SILAS)
                )
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    stash = newStash,
                    cash = state.cash + 10,
                    silasQuestStage = 2,
                    activePromises = upsertPromise(state.activePromises, nextPromise)
                )
                next = resolvePromiseTrustOnce(next, "silas_fish_quest", NpcId.SILAS, kept = true)
                val (afterXp, xp, lvl) = awardXpOnce(next, "silas_quest_1", 25)
                next = afterXp
                val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_SNARE_TRAP)) {
                    grantBlueprintItem(next, ItemId.BP_SNARE_TRAP)
                } else {
                    next to ""
                }
                next = afterBp.copy(journalEntries = prependJournal(afterBp, "Delivered 2 River Catfish to Silas! Received 2 Copper Coils & $10.$bpNote"))
                ActionOutcome(
                    state = next,
                    success = true,
                    message = L10n.t(
                        "Delivered 2 River Catfish to Silas! Received 2 Copper Coils, $10 & Silas Trust +1.$bpNote",
                        "2 Lele Sungai diserahkan ke Silas! Dapat 2 Gulungan Tembaga, $10 & Trust Silas +1.$bpNote"
                    ),
                    sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
                    xpGained = xp,
                    leveledUp = lvl
                )
            }

            "silas.quest2.deliver" -> {
                val herbs = state.pack[ItemId.HERBS] ?: 0
                if (herbs < 2) {
                    return fail(state, L10n.t("Carry 2 Wild Yarrow in your pack first.", "Bawa 2 Daun Yarrow di tasmu dulu."))
                }
                val newPack = state.pack.toMutableMap()
                val newStash = state.stash.toMutableMap()
                removeFromMap(newPack, ItemId.HERBS, 2)
                var temp = state.copy(pack = newPack)
                val fitBat = GameRules.maxQuantityFitInPack(temp, ItemId.BATTERY_CELL, 2)
                if (fitBat > 0) addToMap(newPack, ItemId.BATTERY_CELL, fitBat)
                if (fitBat < 2) addToMap(newStash, ItemId.BATTERY_CELL, 2 - fitBat)
                temp = temp.copy(pack = newPack)
                if (GameRules.canFitInPack(temp, ItemId.CAMP_STEW, 1)) {
                    addToMap(newPack, ItemId.CAMP_STEW, 1)
                } else {
                    addToMap(newStash, ItemId.CAMP_STEW, 1)
                }
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    stash = newStash,
                    silasQuestStage = 3
                )
                next = resolvePromiseTrustOnce(next, "silas_herb_quest", NpcId.SILAS, kept = true)
                val (afterXp, xp, lvl) = awardXpOnce(next, "silas_quest_2", 30)
                next = afterXp
                val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_LANTERN)) {
                    grantBlueprintItem(next, ItemId.BP_LANTERN)
                } else {
                    next to ""
                }
                next = afterBp.copy(journalEntries = prependJournal(afterBp, "Delivered 2 Wild Yarrow to Silas! Received 2 Dry-Cell Batteries & 1 Catfish Tomato Stew.$bpNote"))
                val stashNote = if (fitBat < 2 || (newPack[ItemId.CAMP_STEW] ?: 0) == 0) {
                    L10n.t(" Extra rewards sent to Garage Stash.", " Sisa hadiah dikirim ke Gudang Garasi.")
                } else ""
                ActionOutcome(
                    state = next,
                    success = true,
                    message = L10n.t(
                        "Delivered 2 Wild Yarrow to Silas! Received 2 Dry-Cell Batteries, 1 Catfish Tomato Stew & Trust +1.$stashNote$bpNote",
                        "2 Daun Yarrow diserahkan! Dapat 2 Baterai 6V, 1 Sup Lele Tomat & Trust Silas +1.$stashNote$bpNote"
                    ),
                    sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
                    xpGained = xp,
                    leveledUp = lvl
                )
            }

            "silas.trade.fish_copper" -> {
                val fish = state.pack[ItemId.FISH] ?: 0
                if (fish < 2) return fail(state, L10n.t("Needs 2 River Catfish in pack.", "Butuh 2 Lele Sungai di tas."))
                val newPack = state.pack.toMutableMap()
                removeFromMap(newPack, ItemId.FISH, 2)
                addToMap(newPack, ItemId.COPPER_WIRE, 2)
                val next = state.copy(lastActionId = state.lastActionId + 1, pack = newPack)
                ActionOutcome(
                    state = next,
                    success = true,
                    message = L10n.t("Traded 2 River Catfish for 2 Copper Coils.", "Menukar 2 Lele Sungai → 2 Gulungan Tembaga."),
                    sfxCue = SfxCue.LOOT_PICKUP
                )
            }

            "silas.buy.copper" -> buyFromSilas(state, ItemId.COPPER_WIRE, 9)
            "silas.buy.battery" -> buyFromSilas(state, ItemId.BATTERY_CELL, 12)
            "silas.buy.fuse" -> buyFromSilas(state, ItemId.TURBINE_FUSE, 25)
            "silas.buy.bp_raincoat" -> buyFromSilas(state, ItemId.BP_RAINCOAT, 20)

            // --- Map 2 Coastal NPCs: Arthur Vance, Nora Sato, Sal Kowalski ---
            "arthur.greet" -> {
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = state.flags + "arthur.intro_done"
                )
                next = resolvePromiseTrustOnce(next, "arthur_intro_trust", NpcId.ARTHUR, kept = true)
                val msg = L10n.t(
                    "Mayor Arthur welcomed you to Tidewater Coast (Trust +1). Complete daily cross-region contracts at Town Hall to reach Civic Rank 2 & earn your Harbor Charter!",
                    "Wali Kota Arthur menyambutmu di Pesisir Tidewater (Trust +1). Selesaikan kontrak sipil harian di Balai Kota hingga Peringkat Sipil Lv.2 untuk meraih Piagam Pelabuhan!"
                )
                next = next.copy(journalEntries = prependJournal(next, msg))
                ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "arthur.deliver_contract" -> completeCivicContract(state)

            "arthur.civic_info" -> {
                val nextXp = GameRules.nextCivicRankXp(state.civicRank)
                val progressStr = if (nextXp != null) "${state.civicXp}/$nextXp XP" else "MAX"
                val msg = L10n.t(
                    "Civic Rank Lv.${state.civicRank} ($progressStr) — Lv.2: Harbor Charter (High-Roller $50/$100 bets & $4 Barge) · Lv.3: Seafarer Pack & Harbor Ferry · Lv.4: Motor Skiff · Lv.5: Free Barge & +10% Civic pay.",
                    "Peringkat Sipil Lv.${state.civicRank} ($progressStr) — Lv.2: Piagam Pelabuhan (High-Roller $50/$100 & Tongkang $4) · Lv.3: Tas Pelaut & Feri · Lv.4: Perahu Motor · Lv.5: Tongkang Gratis & +10% bayaran kontrak."
                )
                ActionOutcome(state = state, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "nora.greet" -> {
                val firstTime = "nora.intro_done" !in state.flags
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = state.flags + "nora.intro_done"
                )
                next = resolvePromiseTrustOnce(next, "nora_intro_trust", NpcId.NORA, kept = true)
                var giftNote = ""
                if (firstTime) {
                    val newPack = next.pack.toMutableMap()
                    val newStash = next.stash.toMutableMap()
                    if (GameRules.canFitInPack(next, ItemId.SEA_SALT, 2)) {
                        addToMap(newPack, ItemId.SEA_SALT, 2)
                        next = next.copy(pack = newPack)
                        giftNote = L10n.t(" Nora gifted you 2× Sea Salt for the road!", " Nora menghadiahkan 2× Garam Laut untuk bekal awal!")
                    } else if (GameRules.stashLimit(next) - GameRules.stashOrdinaryCount(next) >= 2) {
                        addToMap(newStash, ItemId.SEA_SALT, 2)
                        next = next.copy(stash = newStash)
                        giftNote = L10n.t(" Nora sent 2× Sea Salt to your Garage Stash!", " Nora mengirim 2× Garam Laut ke Gudang Garasimu!")
                    }
                }
                val msg = L10n.t(
                    "Harbormaster Nora showed you the wharf ropes (Trust +1). Salvage Barnacle Cove at Low Tide for the Lighthouse Lens!$giftNote",
                    "Syahbandar Nora menjelaskan aturan dermaga (Trust +1). Salvage Teluk Teritip saat Air Surut untuk Lensa Mercusuar!$giftNote"
                )
                next = next.copy(journalEntries = prependJournal(next, msg))
                ActionOutcome(state = next, success = true, message = msg, sfxCue = if (giftNote.isNotEmpty()) SfxCue.LOOT_PICKUP else SfxCue.UI_CONFIRM)
            }

            "nora.beacon_tip" -> {
                val tideText = GameRules.tideScheduleSummary(state).replace('\n', ' ')
                val rem = GameRules.capeBeaconRemaining(state)
                val status = if (GameRules.isCapeBeaconLit(state)) {
                    L10n.t("Cape Beacon is already lit (+15% seafood & Ferry open)!", "Mercusuar Cape Beacon sudah menyala (+15% hasil laut & Feri buka)!")
                } else {
                    L10n.t(
                        "Cape Beacon needs: ${rem["lens"]} Lens, ${rem["brass"]} Brass, ${rem["glass"]} Glass, ${rem["battery"]} Battery, ${rem["sailcloth"]} Sailcloth, $${rem["cash"]}.",
                        "Mercusuar butuh: ${rem["lens"]} Lensa, ${rem["brass"]} Kuningan, ${rem["glass"]} Kaca, ${rem["battery"]} Baterai, ${rem["sailcloth"]} Kain Layar, $${rem["cash"]}."
                    )
                }
                ActionOutcome(state = state, success = true, message = "$status $tideText", sfxCue = SfxCue.UI_CONFIRM)
            }

            "nora.barge_tip" -> {
                val fee = GameRules.bargeCourierFee(state)
                val feeStr = if (fee == 0) L10n.t("FREE", "GRATIS") else "$$fee"
                val msg = L10n.t(
                    "Wharf Outpost cabin lets you sleep safely on the Coast (+20 HP, full stamina, 2 Rested). River Barge ships your Pack loot straight to Mercer Garage Stash (current fee: $feeStr).",
                    "Kabin Dermaga bisa untuk tidur aman di Pesisir (+20 HP, stamina penuh, 2 Rested). Tongkang Sungai mengirim isi Tas ke Gudang Garasi (biaya saat ini: $feeStr)."
                )
                ActionOutcome(state = state, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "sal.greet" -> {
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = state.flags + "sal.intro_done"
                )
                next = resolvePromiseTrustOnce(next, "sal_intro_trust", NpcId.SAL, kept = true)
                val msg = L10n.t(
                    "Sal welcomed you to Driftwood Lounge (Trust +1)! Every round grants Good Spirits (3h: -1⚡ work & +10% XP). Redeem 8 Lucky Tokens for the Brass Compass!",
                    "Sal menyambutmu di Driftwood Lounge (Trust +1)! Tiap ronde memberi buff Semangat (3 jam: -1⚡ kerja & +10% XP). Tukar 8 Koin Keberuntungan dengan Kompas Kuningan!"
                )
                next = next.copy(journalEntries = prependJournal(next, msg))
                ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "sal.buy.coffee" -> buyWharfItem(state, ItemId.HARBOR_COFFEE, 1)
            "sal.buy.ginger_ale" -> buyWharfItem(state, ItemId.SPICED_GINGER_ALE, 1)

            else -> ActionOutcome(state = state, success = true, message = "", sfxCue = SfxCue.UI_CONFIRM)
        }
    }

    private fun buyFromSilas(state: GameState, item: ItemId, price: Int): ActionOutcome {
        if (state.cash < price) {
            return fail(state, L10n.t("Needs $$price (you have $${state.cash}). No time passed.", "Butuh $$price (uangmu $${state.cash})."))
        }
        if (!GameRules.canFitInPack(state, item, 1)) {
            val reason = GameRules.packFitFailureReason(state, item, 1) ?: "Pack is full."
            return fail(state, "$reason No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, 1)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - price,
            pack = newPack
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Bought 1 ${item.displayName} from Silas for $$price.", "Beli 1 ${L10n.itemName(item)} dari Silas seharga $$price."),
            sfxCue = SfxCue.LOOT_PICKUP
        )
    }

    // --- Chapter 2: Cooking, Crafting, Woods, Fishing, Old Hydro Dam & Daily Jobs ---

    fun cookRecipe(state: GameState, recipe: CookRecipeId, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Cook and craft supplies at Mercer Garage.", "Masak dan buat perlengkapan di Mercer Garage."))
        }
        val stoveLv = GameRules.facilityLevel(state, FacilityId.CAMP_STOVE)
        if (recipe.requiresStove && stoveLv < recipe.requiredStoveLevel) {
            return if (stoveLv == 0) {
                fail(state, L10n.t("Requires Camp Stove. Build Camp Stove (2 Stone, 3 Scrap, $10) first.", "Butuh Kompor Kayu. Bangun Kompor Kayu dulu di tab Bangun."))
            } else {
                fail(
                    state,
                    L10n.t(
                        "Requires Camp Stove Lv.${recipe.requiredStoveLevel} (currently Lv.$stoveLv). Upgrade in Build tab!",
                        "Butuh Kompor Kayu Lv.${recipe.requiredStoveLevel} (sekarang Lv.$stoveLv). Upgrade di tab Bangun!"
                    )
                )
            }
        }
        if (!recipe.requiresStove && stoveLv == 0 && FacilityId.WORKBENCH !in state.facilities) {
            return fail(state, L10n.t("Requires Workbench or Camp Stove at Mercer Garage.", "Butuh Meja Kerja atau Kompor Kayu di garasi."))
        }
        // Check ingredients across Stash + Pack
        for ((ing, req) in recipe.ingredients) {
            val owned = GameRules.totalOwnedStock(state, ing)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${ing.displayName} (have $owned). ${ing.sourceHint}",
                        "Butuh $req ${L10n.itemName(ing)} (punya $owned). ${L10n.itemSource(ing)}"
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        for ((ing, req) in recipe.ingredients) {
            var rem = req
            val fromStash = minOf(newStash[ing] ?: 0, rem)
            if (fromStash > 0) {
                removeFromMap(newStash, ing, fromStash)
                rem -= fromStash
            }
            if (rem > 0) removeFromMap(newPack, ing, rem)
        }

        // Camp Stove Lv.2+: 20% deterministic chance for +1 extra serving!
        val stoveBonus = if (recipe.requiresStove && stoveLv >= 2) {
            val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 557L + state.lastActionId * 31L + recipe.rngOrdinal)
            if (roll < 20) 1 else 0
        } else 0
        val totalOutput = recipe.outputQty + mg.bonusYield.coerceAtLeast(0) + stoveBonus
        // Put output in Pack if it fits, else Stash
        val tempState = state.copy(pack = newPack, stash = newStash)
        val actualOutput: Int
        if (GameRules.canFitInPack(tempState, recipe.outputItem, totalOutput)) {
            addToMap(newPack, recipe.outputItem, totalOutput)
            actualOutput = totalOutput
        } else if (GameRules.stashLimit(tempState) - GameRules.stashOrdinaryCount(tempState) >= totalOutput) {
            addToMap(newStash, recipe.outputItem, totalOutput)
            actualOutput = totalOutput
        } else if (GameRules.canFitInPack(tempState, recipe.outputItem, recipe.outputQty)) {
            addToMap(newPack, recipe.outputItem, recipe.outputQty)
            actualOutput = recipe.outputQty
        } else if (GameRules.stashLimit(tempState) - GameRules.stashOrdinaryCount(tempState) >= recipe.outputQty) {
            addToMap(newStash, recipe.outputItem, recipe.outputQty)
            actualOutput = recipe.outputQty
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Make room first.", "Tas dan Gudang penuh. Kosongkan sedikit ruang dulu."))
        }

        // Stew poured from Clean Water Bottle returns the Empty Glass Bottle!
        if (recipe == CookRecipeId.BOAR_HUNTER_STEW) {
            val afterOut = state.copy(pack = newPack, stash = newStash)
            if (GameRules.canFitInPack(afterOut, ItemId.EMPTY_GLASS_BOTTLE, 1)) {
                addToMap(newPack, ItemId.EMPTY_GLASS_BOTTLE, 1)
            } else if (GameRules.stashLimit(afterOut) - GameRules.stashOrdinaryCount(afterOut) >= 1) {
                addToMap(newStash, ItemId.EMPTY_GLASS_BOTTLE, 1)
            }
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash
        )
        next = advanceTime(next, recipe.minutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "first_${recipe.id}", 15)
        next = afterXp
        val bonusTag = buildString {
            if (mg.grade == MinigameGrade.PERFECT) append(" ★ PERFECT!")
            if (stoveBonus > 0 && actualOutput > recipe.outputQty + mg.bonusYield.coerceAtLeast(0)) {
                append(L10n.t(" (+1 Stove Lv.$stoveLv bonus!)", " (+1 bonus Kompor Lv.$stoveLv!)"))
            }
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Prepared $actualOutput× ${recipe.outputItem.displayName} (${recipe.minutes} min)!$bonusTag",
                "Berhasil membuat $actualOutput× ${L10n.itemName(recipe.outputItem)} (${recipe.minutes} mnt)!$bonusTag"
            ),
            sfxCue = if (mg.grade == MinigameGrade.PERFECT || stoveBonus > 0) SfxCue.PERFECT else SfxCue.COOK,
            subtitleCue = if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else null,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun smeltRecipe(state: GameState, recipe: SmeltRecipeId): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Smelt ore and glass at Mercer Garage.", "Lebur bijih besi & kaca di Mercer Garage."))
        }
        val smelterLv = GameRules.facilityLevel(state, FacilityId.SMELTER)
        if (smelterLv < recipe.requiredSmelterLevel) {
            return if (smelterLv == 0) {
                fail(state, L10n.t("Requires Smelter Kiln. Build Smelter Kiln (3 Slate, 2 River Sand, 2 Planks, $12) in Build tab.", "Butuh Tungku Smelter. Bangun dulu di tab Bangun."))
            } else {
                fail(
                    state,
                    L10n.t(
                        "Requires Smelter Kiln Lv.${recipe.requiredSmelterLevel} (currently Lv.$smelterLv). Upgrade in Build tab!",
                        "Butuh Tungku Smelter Lv.${recipe.requiredSmelterLevel} (sekarang Lv.$smelterLv). Upgrade di tab Bangun!"
                    )
                )
            }
        }
        for ((ing, req) in recipe.ingredients) {
            val owned = GameRules.totalOwnedStock(state, ing)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${ing.displayName} (have $owned). ${ing.sourceHint}",
                        "Butuh $req ${L10n.itemName(ing)} (punya $owned). ${L10n.itemSource(ing)}"
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        for ((ing, req) in recipe.ingredients) {
            var rem = req
            val fromStash = minOf(newStash[ing] ?: 0, rem)
            if (fromStash > 0) {
                removeFromMap(newStash, ing, fromStash)
                rem -= fromStash
            }
            if (rem > 0) removeFromMap(newPack, ing, rem)
        }
        val mechRank = state.skills[SkillId.MECHANICS] ?: 1
        val baseBonusOdds = when (smelterLv) {
            2 -> 15
            3 -> 25
            else -> 0
        }
        val bonusOdds = baseBonusOdds + if (mechRank >= 4) 10 else 0
        val bonusQty = if (bonusOdds > 0) {
            val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 617L + state.lastActionId * 43L + recipe.rngOrdinal)
            if (roll < bonusOdds) 1 else 0
        } else 0
        val totalOut = recipe.outputQty + bonusQty
        val temp = state.copy(pack = newPack, stash = newStash)
        val actualOut: Int
        if (GameRules.canFitInPack(temp, recipe.outputItem, totalOut)) {
            addToMap(newPack, recipe.outputItem, totalOut)
            actualOut = totalOut
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= totalOut) {
            addToMap(newStash, recipe.outputItem, totalOut)
            actualOut = totalOut
        } else if (GameRules.canFitInPack(temp, recipe.outputItem, recipe.outputQty)) {
            addToMap(newPack, recipe.outputItem, recipe.outputQty)
            actualOut = recipe.outputQty
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= recipe.outputQty) {
            addToMap(newStash, recipe.outputItem, recipe.outputQty)
            actualOut = recipe.outputQty
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Make room first.", "Tas dan Gudang penuh. Kosongkan ruang dulu."))
        }
        var mins = when (smelterLv) {
            2 -> ((recipe.minutes * 8) / 10).coerceAtLeast(6)
            3 -> ((recipe.minutes * 7) / 10).coerceAtLeast(6)
            else -> recipe.minutes
        }
        if (GameRules.isDamPowered(state)) {
            mins = ((mins * 75) / 100).coerceAtLeast(5)
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash
        )
        next = advanceTime(next, mins)
        val (afterXp, xp, lvl) = awardXpOnce(next, "first_${recipe.id}", 15)
        next = afterXp
        val bonusNote = if (actualOut > recipe.outputQty) L10n.t(" ★ +1 Smelter Lv.$smelterLv Bonus!", " ★ +1 Bonus Tungku Lv.$smelterLv!") else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Smelted $actualOut× ${recipe.outputItem.displayName} ($mins min)!$bonusNote",
                "Berhasil melebur $actualOut× ${L10n.itemName(recipe.outputItem)} ($mins mnt)!$bonusNote"
            ),
            sfxCue = if (actualOut > recipe.outputQty) SfxCue.PERFECT else SfxCue.COOK,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun craftWorkbenchGear(state: GameState, recipe: WorkbenchGearRecipe): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Craft gear at Mercer Garage Workbench.", "Craft perlengkapan di Meja Kerja Mercer Garage."))
        }
        val benchLv = GameRules.facilityLevel(state, FacilityId.WORKBENCH)
        if (benchLv < recipe.requiredBenchLevel) {
            return if (benchLv == 0) {
                fail(state, L10n.t("Requires Workbench at Mercer Garage first.", "Bangun Meja Kerja dulu di Mercer Garage."))
            } else {
                fail(
                    state,
                    L10n.t(
                        "Requires Workbench Lv.${recipe.requiredBenchLevel} (currently Lv.$benchLv). Upgrade in Build tab!",
                        "Butuh Meja Kerja Lv.${recipe.requiredBenchLevel} (sekarang Lv.$benchLv). Upgrade di tab Bangun!"
                    )
                )
            }
        }
        if (recipe.isCoastal && state.civicRank < GameRules.coastGearRankRequirement(recipe)) {
            val reqRank = GameRules.coastGearRankRequirement(recipe)
            return fail(
                state,
                L10n.t(
                    "Requires Civic Rank Lv.$reqRank at Tidewater Town Hall (currently Lv.${state.civicRank}).",
                    "Butuh Peringkat Sipil Lv.$reqRank di Balai Kota Tidewater (sekarang Lv.${state.civicRank})."
                )
            )
        }
        if (state.cash < recipe.cashCost) {
            return fail(state, L10n.t("Needs $${recipe.cashCost} (have $${state.cash}).", "Butuh $${recipe.cashCost} (uangmu $${state.cash})."))
        }
        for ((mat, req) in recipe.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} (have $owned). ${mat.sourceHint}",
                        "Butuh $req ${L10n.itemName(mat)} (punya $owned). ${L10n.itemSource(mat)}"
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        for ((mat, req) in recipe.materials) {
            var rem = req
            val fromStash = minOf(newStash[mat] ?: 0, rem)
            if (fromStash > 0) {
                removeFromMap(newStash, mat, fromStash)
                rem -= fromStash
            }
            if (rem > 0) removeFromMap(newPack, mat, rem)
        }
        val temp = state.copy(pack = newPack, stash = newStash)
        val placedInPack: Boolean
        if (GameRules.canFitInPack(temp, recipe.outputItem, 1)) {
            addToMap(newPack, recipe.outputItem, 1)
            placedInPack = true
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= 1) {
            addToMap(newStash, recipe.outputItem, 1)
            placedInPack = false
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Free space first.", "Tas dan Gudang penuh. Kosongkan ruang dulu."))
        }
        val mechRank = state.skills[SkillId.MECHANICS] ?: 1
        var mins = if (benchLv >= 3) ((recipe.minutes * 7) / 10).coerceAtLeast(10) else recipe.minutes
        if (mechRank >= 4) {
            mins = ((mins * 8) / 10).coerceAtLeast(8)
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - recipe.cashCost,
            pack = newPack,
            stash = newStash
        )
        next = advanceTime(next, mins)
        val (afterXp, xp, lvl) = awardXpOnce(next, "craft_${recipe.outputItem.id}", 20)
        next = afterXp
        val equipHint = recipe.outputItem.equipSlot?.let { slot ->
            L10n.t(" Equip in ${L10n.equipSlotLabel(slot)} slot (Pack tab)!", " Pasang di slot ${L10n.equipSlotLabel(slot)} (tab Tas)!")
        } ?: ""
        val destText = if (placedInPack) L10n.t("Pack", "Tas") else L10n.t("Garage Stash", "Gudang Garasi")
        val msg = L10n.t(
            "Crafted ${recipe.outputItem.displayName} ($mins min, $${recipe.cashCost}) → $destText.$equipHint",
            "Berhasil craft ${L10n.itemName(recipe.outputItem)} ($mins mnt, $${recipe.cashCost}) → $destText.$equipHint"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun learnBlueprint(state: GameState, bpItem: ItemId): ActionOutcome {
        val targetTool = bpItem.blueprintForTool
            ?: return fail(state, L10n.t("${bpItem.displayName} is not a blueprint.", "${L10n.itemName(bpItem)} bukan blueprint."))
        val packQty = state.pack[bpItem] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[bpItem] ?: 0) else 0
        if (packQty <= 0 && stashQty <= 0) {
            return fail(
                state,
                L10n.t(
                    "Carry ${bpItem.displayName} in your Pack (or open Stash at Mercer Garage) to learn it.",
                    "Bawa ${L10n.itemName(bpItem)} di Tas (atau buka Gudang di garasi) untuk mempelajarinya."
                )
            )
        }
        if (GameRules.hasBlueprintLearned(state, targetTool)) {
            val dupPrice = bpItem.sellPrice ?: 15
            return fail(
                state,
                L10n.t(
                    "Blueprint already learned! ${targetTool.displayName} is already unlocked at your Workbench — you can sell the extra scroll at Bell's Market ($$dupPrice).",
                    "Blueprint sudah dipelajari sebelumnya! ${L10n.itemName(targetTool)} sudah terbuka di Meja Kerja — kamu bisa jual duplikatnya di Bell's Market ($$dupPrice)."
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (packQty > 0) removeFromMap(newPack, bpItem, 1) else removeFromMap(newStash, bpItem, 1)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            unlockedBlueprints = state.unlockedBlueprints + targetTool,
            blueprintPity = state.blueprintPity - bpItem
        )
        val (afterXp, xp, lvl) = awardXpOnce(next, "learn_${bpItem.id}", 10)
        next = afterXp
        val msg = L10n.t(
            "Blueprint learned! You can now craft ${targetTool.displayName} at the Mercer Garage Workbench.",
            "Blueprint dipelajari! ${L10n.itemName(targetTool)} sekarang terbuka untuk di-craft di Meja Kerja Mercer Garage."
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = L10n.t("Blueprint learned!", "Blueprint dipelajari!"),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun craftTool(state: GameState, recipe: CraftToolRecipe): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, L10n.t("Craft tools at Mercer Garage Workbench.", "Craft alat di Meja Kerja Mercer Garage."))
        }
        if (FacilityId.WORKBENCH !in state.facilities) {
            return fail(state, L10n.t("Requires Workbench at Mercer Garage first.", "Bangun Meja Kerja dulu di Mercer Garage."))
        }
        if (!GameRules.hasBlueprintLearned(state, recipe.tool)) {
            return if (GameRules.ownsBlueprintItem(state, recipe.blueprintItem)) {
                fail(
                    state,
                    L10n.t(
                        "You already hold ${recipe.blueprintItem.displayName}! Open Pack and tap 'Learn Blueprint' first.",
                        "Kamu sudah punya ${L10n.itemName(recipe.blueprintItem)}! Buka Tas lalu ketuk 'Pelajari Blueprint' dulu."
                    )
                )
            } else {
                fail(
                    state,
                    L10n.t(
                        "Locked: Requires ${recipe.blueprintItem.displayName}. ${recipe.blueprintItem.sourceHint}",
                        "Terkunci: Butuh ${L10n.itemName(recipe.blueprintItem)}. ${L10n.itemSource(recipe.blueprintItem)}"
                    )
                )
            }
        }
        if (state.cash < recipe.cashCost) {
            return fail(state, L10n.t("Needs $${recipe.cashCost} (have $${state.cash}).", "Butuh $${recipe.cashCost} (uangmu $${state.cash})."))
        }
        for ((mat, req) in recipe.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} (have $owned). ${mat.sourceHint}",
                        "Butuh $req ${L10n.itemName(mat)} (punya $owned). ${L10n.itemSource(mat)}"
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        for ((mat, req) in recipe.materials) {
            var rem = req
            val fromStash = minOf(newStash[mat] ?: 0, rem)
            if (fromStash > 0) {
                removeFromMap(newStash, mat, fromStash)
                rem -= fromStash
            }
            if (rem > 0) removeFromMap(newPack, mat, rem)
        }
        val tempState = state.copy(pack = newPack, stash = newStash)
        val placedInPack: Boolean
        if (GameRules.canFitInPack(tempState, recipe.tool, 1)) {
            addToMap(newPack, recipe.tool, 1)
            placedInPack = true
        } else if (GameRules.stashLimit(tempState) - GameRules.stashOrdinaryCount(tempState) >= 1) {
            addToMap(newStash, recipe.tool, 1)
            placedInPack = false
        } else {
            return fail(
                state,
                L10n.t(
                    "Both Pack and Stash are full. Free space before crafting ${recipe.tool.displayName}.",
                    "Tas dan Gudang penuh. Kosongkan ruang dulu sebelum craft ${L10n.itemName(recipe.tool)}."
                )
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - recipe.cashCost,
            pack = newPack,
            stash = newStash,
            craftedTools = state.craftedTools - recipe.tool,
            unlockedBlueprints = state.unlockedBlueprints + recipe.tool
        )
        next = advanceTime(next, recipe.minutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "craft_${recipe.tool.id}", 20)
        next = afterXp
        val wtStr = GameClock.formatWeightHalfLb(recipe.tool.weightHalfLb)
        val msg = if (placedInPack) {
            L10n.t(
                "Crafted ${recipe.tool.displayName} (${recipe.minutes} min, $${recipe.cashCost}) — placed in Pack ($wtStr lb)!",
                "Berhasil craft ${L10n.itemName(recipe.tool)} (${recipe.minutes} mnt, $${recipe.cashCost}) — masuk Tas ($wtStr lb)!"
            )
        } else {
            L10n.t(
                "Crafted ${recipe.tool.displayName} (${recipe.minutes} min, $${recipe.cashCost}) — Pack full, stored in Garage Stash!",
                "Berhasil craft ${L10n.itemName(recipe.tool)} (${recipe.minutes} mnt, $${recipe.cashCost}) — Tas penuh, disimpan di Gudang Garasi!"
            )
        }
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun chopWoodsTimber(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.WOODS) {
            return fail(state, L10n.t("Chop timber in Pine Ridge Woods.", "Tebang kayu di Hutan Pine Ridge."))
        }
        val cost = GameRules.chopStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}). Eat food or rest.", "Butuh $cost stamina (punya ${state.stamina}). Makan atau istirahat dulu."))
        }
        var yieldQty = 3 + mg.bonusYield.coerceAtLeast(0)
        if (GameRules.hasTool(state, ItemId.IRON_AXE)) yieldQty += 1
        if (GameRules.isStormSurgeActive(state)) yieldQty += 1
        val fitQty = GameRules.maxQuantityFitInPack(state, ItemId.LUMBER, yieldQty)
        if (fitQty <= 0) {
            val reason = GameRules.packFitFailureReason(state, ItemId.LUMBER, 1) ?: "Pack is full."
            return fail(state, "$reason No time passed.")
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.IRON_AXE)
        val newPack = equippedState.pack.toMutableMap()
        addToMap(newPack, ItemId.LUMBER, fitQty)
        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        val effectiveCost = (cost - mg.staminaRefund).coerceAtLeast(0)
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack
        )
        next = advanceTime(next, 30)
        if (state.weather == WeatherType.RAIN && !GameRules.hasRainProtection(next)) {
            next = next.copy(soakedUntilAbsMin = maxOf(next.soakedUntilAbsMin, GameRules.nowAbsMin(next) + 60))
        }
        val rainNote = if (state.weather == WeatherType.RAIN && !GameRules.hasRainProtection(next)) {
            L10n.t(" Rain made you Soaked (carry Yellow Oilskin Coat!).", " Hujan membuatmu Basah (bawa Jas Hujan Kuning!).")
        } else ""
        val axeBase = (if (GameRules.isStormSurgeActive(state)) 20 else 10) + mg.bonusBpChancePct
        val (afterBp, bpNote) = tryRollBlueprintDrop(
            next,
            ItemId.BP_IRON_AXE,
            baseChancePct = axeBase.coerceAtMost(95),
            salt = next.day * 887L + next.lastActionId * 53L
        )
        next = afterBp
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Chopped $fitQty ${ItemId.LUMBER.displayName} in Pine Ridge Woods (30 min, $effectiveCost⚡).$gradeTag$rainNote$bpNote",
                "Menebang $fitQty ${L10n.itemName(ItemId.LUMBER)} di Hutan Pine Ridge (30 mnt, $effectiveCost⚡).$gradeTag$rainNote$bpNote"
            ),
            sfxCue = if (bpNote.isNotEmpty() || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.CHOP,
            subtitleCue = if (bpNote.isNotEmpty()) L10n.t("Rare Blueprint found!", "Blueprint Langka ditemukan!") else if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else "Item collected."
        )
    }

    fun forageWoods(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.WOODS) {
            return fail(state, L10n.t("Forage in Pine Ridge Woods.", "Cari bahan di Hutan Pine Ridge."))
        }
        val countToday = if (state.woodsForagedDay == state.day) state.woodsForageCount else 0
        if (countToday >= 3) {
            return fail(state, L10n.t("Woods trails already foraged 3 times today. Refreshes tomorrow.", "Hutan sudah dijelajahi 3× hari ini. Segar lagi besok."))
        }
        val cost = GameRules.forageStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}). Eat food or rest.", "Butuh $cost stamina (punya ${state.stamina})."))
        }

        val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 613L + countToday * 29L + 5L)
        val bonusFog = (if (state.weather == WeatherType.FOG || GameRules.isStormSurgeActive(state)) 1 else 0) + mg.bonusYield.coerceAtLeast(0)
        val found = linkedMapOf<ItemId, Int>()
        when {
            roll < 45 -> found[ItemId.BERRIES] = 2 + bonusFog
            roll < 82 -> {
                found[ItemId.HERBS] = 1 + bonusFog
                found[ItemId.BERRIES] = 1
            }
            else -> {
                found[ItemId.HERBS] = 1 + bonusFog
                found[ItemId.SEED_PACKET] = 1
            }
        }
        // Rare Golden Chanterelle drop — ONLY grows in damp Pine Ridge Woods forage!
        // Clear: 10% (15% PERFECT) · Rain/Fog/Storm: 35% (55% PERFECT) + Insight 4 (+10%) + Radio Tower (+15%)
        val wetForest = state.weather == WeatherType.RAIN || state.weather == WeatherType.FOG || GameRules.isStormSurgeActive(state)
        val baseChant = if (wetForest) {
            if (mg.grade == MinigameGrade.PERFECT) 55 else 35
        } else {
            if (mg.grade == MinigameGrade.PERFECT) 15 else 10
        }
        val chantOdds = (baseChant +
            (if ((state.skills[SkillId.INSIGHT] ?: 1) >= 4) 10 else 0) +
            (if (GameRules.hasRadioTower(state)) 15 else 0)).coerceAtMost(95)
        val chantRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 641L + countToday * 37L + 17L)
        if (chantRoll < chantOdds) {
            found[ItemId.CHANTERELLE] = 1
        }

        val newPack = state.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = state
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free weight or slots before foraging. No time passed.", "Tas penuh — kosongkan slot atau beban dulu."))
        }

        val newRested = if (state.restedCharges > 0) state.restedCharges - 1 else 0
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            woodsForagedDay = state.day,
            woodsForageCount = countToday + 1
        )
        next = advanceTime(next, 15)
        if (GameRules.isStormSurgeActive(state)) {
            next = next.copy(completedEventKeys = next.completedEventKeys + "${EventId.STORM_SURGE.id}_${state.day}")
        }
        // Pine Ridge Woods forage exclusively drops forest-themed BP_SNARE_TRAP (Fishing Rod BP belongs at Rail Yard / Silas / Market!)
        val (afterBp, bpNote) = if (GameRules.needsBlueprintDrop(next, ItemId.BP_SNARE_TRAP)) {
            val baseChance = (if (GameRules.isStormSurgeActive(state)) 25 else 12) + mg.bonusBpChancePct
            tryRollBlueprintDrop(next, ItemId.BP_SNARE_TRAP, baseChance.coerceAtMost(95), next.day * 673L + countToday * 41L + 9L)
        } else {
            next to ""
        }
        next = afterBp
        val rareChanterelle = (added[ItemId.CHANTERELLE] ?: 0) > 0
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Foraged $desc (15 min, $cost⚡).$gradeTag$bpNote", "Menemukan $desc di hutan (15 mnt, $cost⚡).$gradeTag$bpNote"),
            sfxCue = if (bpNote.isNotEmpty() || rareChanterelle || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.LOOT_PICKUP,
            subtitleCue = when {
                bpNote.isNotEmpty() -> L10n.t("Rare Blueprint found!", "Blueprint Langka ditemukan!")
                rareChanterelle -> L10n.t("Rare Chanterelle found!", "Jamur Chanterelle Langka ditemukan!")
                mg.grade == MinigameGrade.PERFECT -> "PERFECT!"
                else -> "Item collected."
            }
        )
    }

    fun setWoodsSnare(state: GameState): ActionOutcome {
        if (state.location != LocationId.WOODS) {
            return fail(state, L10n.t("Set Wire Snare Trap in Pine Ridge Woods.", "Pasang Jerat Kawat di Hutan Pine Ridge."))
        }
        if (state.snareSetDay > 0) {
            return fail(state, L10n.t("Your snare is already set! Check it tomorrow morning.", "Jerat sudah terpasang! Periksa besok pagi."))
        }
        if (!GameRules.hasTool(state, ItemId.SNARE_TRAP)) {
            return fail(state, GameRules.missingGearReason(state, ItemId.SNARE_TRAP))
        }
        if (state.stamina < 3) return fail(state, L10n.t("Needs 3 stamina.", "Butuh 3⚡."))

        val newPack = state.pack.toMutableMap()
        val hadInPack = (newPack[ItemId.SNARE_TRAP] ?: 0) > 0
        if (hadInPack) {
            removeFromMap(newPack, ItemId.SNARE_TRAP, 1)
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 3).coerceAtLeast(0),
            pack = newPack,
            craftedTools = if (hadInPack) state.craftedTools else state.craftedTools - ItemId.SNARE_TRAP,
            snareSetDay = state.day,
            snareReady = false
        )
        next = advanceTime(next, 10)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Deployed Wire Snare Trap along the pine trail (10 min). Check tomorrow morning to recover trap & catch!",
                "Jerat Kawat dipasang di jalur pinus (10 mnt). Cek besok pagi untuk ambil hasil & jeratmu kembali!"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun checkWoodsSnare(state: GameState): ActionOutcome {
        if (state.location != LocationId.WOODS) {
            return fail(state, L10n.t("Check your snare in Pine Ridge Woods.", "Periksa jerat di Hutan Pine Ridge."))
        }
        if (!state.snareReady) {
            return fail(state, L10n.t("No snare catch ready yet. Wait until the next dawn.", "Belum ada tangkapan jerat. Tunggu sampai fajar besok."))
        }
        // Authentic Pine Ridge Woods wildlife snare catch (70% Deer -> Venison+Leather, 30% Young Boar -> Boar+Leather; NEVER Canned Ration!)
        val snareRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 743L + state.snareSetDay * 29L + 7L)
        val meatCatch = if (snareRoll < 70) ItemId.RAW_VENISON else ItemId.RAW_BOAR_MEAT
        val loot = linkedMapOf(meatCatch to 1, ItemId.RAW_LEATHER to 1)
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = state
        for ((item, qty) in loot) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free a slot to collect your snare catch.", "Tas penuh — kosongkan slot untuk mengambil hasil jerat."))
        }
        // Recover the deployed Wire Snare Trap cleanly into Pack (or Garage Stash if Pack is full)
        val snareReturnedToPack: Boolean
        if (GameRules.canFitInPack(temp, ItemId.SNARE_TRAP, 1)) {
            addToMap(newPack, ItemId.SNARE_TRAP, 1)
            snareReturnedToPack = true
        } else {
            addToMap(newStash, ItemId.SNARE_TRAP, 1)
            snareReturnedToPack = false
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            snareSetDay = 0,
            snareReady = false
        )
        next = advanceTime(next, 10)
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val trapNote = if (snareReturnedToPack) {
            L10n.t(" Recovered Wire Snare Trap.", " Jerat Kawat kembali ke Tas.")
        } else {
            L10n.t(" Wire Snare Trap sent to Garage Stash (Pack full).", " Jerat Kawat dikirim ke Gudang Garasi (Tas penuh).")
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Checked snare (10 min): collected $desc!$trapNote", "Hasil jerat (10 mnt): dapat $desc!$trapNote"),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun huntWoods(state: GameState, prey: HuntPrey? = null, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.WOODS) {
            return fail(state, L10n.t("Hunt wildlife in Pine Ridge Woods.", "Berburu satwa liar di Hutan Pine Ridge."))
        }
        if (!GameRules.hasTool(state, ItemId.HUNTING_BOW)) {
            return fail(state, GameRules.missingGearReason(state, ItemId.HUNTING_BOW))
        }
        val countToday = if (state.huntedDay == state.day) state.huntsToday else 0
        if (countToday >= 4) {
            return fail(state, L10n.t("Wildlife has fled deep into the pines (4 hunts today). Return tomorrow.", "Satwa liar sudah menyingkir (4× berburu hari ini). Coba lagi besok."))
        }
        val cost = GameRules.huntStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}). Eat or rest first.", "Butuh $cost⚡ (punya ${state.stamina}⚡). Makan atau istirahat dulu."))
        }
        val equippedState = autoEquipHandIfInPack(state, ItemId.HUNTING_BOW)
        val targetPrey = prey ?: GameRules.rollHuntPrey(equippedState)
        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        val effectiveCost = (cost - mg.staminaRefund).coerceAtLeast(0)

        if (mg.grade == MinigameGrade.HAZARD) {
            val vestProtected = GameRules.hasHunterVest(equippedState)
            val boarDmg = if (targetPrey.isDangerous) (if (vestProtected) 6 else 12) else 0
            val newHp = (equippedState.health - boarDmg).coerceAtLeast(0)
            var missed = equippedState.copy(
                lastActionId = equippedState.lastActionId + 1,
                health = newHp,
                stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
                restedCharges = newRested,
                bruised = if (targetPrey.isDangerous) true else equippedState.bruised,
                huntedDay = equippedState.day,
                huntsToday = countToday + 1
            )
            missed = advanceTime(missed, 25)
            val msg = if (targetPrey.isDangerous) {
                val vestNote = if (vestProtected) L10n.t(" (Hunter Vest -50%!)", " (Rompi Kulit -50%!)") else ""
                L10n.t(
                    "Shot missed! The Wild Boar charged (-$boarDmg HP$vestNote, Bruised · HP $newHp/100)!",
                    "Tembakan meleset! Babi Hutan menyeruduk (-$boarDmg HP$vestNote, Memar · HP $newHp/100)!"
                )
            } else {
                L10n.t(
                    "Shot missed! The Valley Deer bounded safely into the pines (25 min, $effectiveCost⚡).",
                    "Tembakan meleset! Rusa Lembah kabur ke dalam hutan pinus (25 mnt, $effectiveCost⚡)."
                )
            }
            return ActionOutcome(
                state = missed,
                success = true,
                message = msg,
                sfxCue = if (targetPrey.isDangerous) SfxCue.WARNING else SfxCue.MG_MISS,
                subtitleCue = if (targetPrey.isDangerous) L10n.t("Boar charged!", "Babi Hutan menyerang!") else L10n.t("Prey escaped!", "Buruan kabur!")
            )
        }

        val meatQty = (if (mg.grade == MinigameGrade.PERFECT) 2 else 1) + mg.bonusYield.coerceAtLeast(0)
        val leatherQty = targetPrey.leatherQty + if (mg.grade == MinigameGrade.PERFECT && targetPrey == HuntPrey.DEER) 1 else 0
        val loot = linkedMapOf(
            targetPrey.meatItem to meatQty,
            ItemId.RAW_LEATHER to leatherQty
        )
        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in loot) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free weight or slots before hunting.", "Tas penuh — kosongkan slot atau beban dulu sebelum berburu."))
        }
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            huntedDay = equippedState.day,
            huntsToday = countToday + 1
        )
        next = advanceTime(next, 25)
        if (state.weather == WeatherType.RAIN && !GameRules.hasRainProtection(next)) {
            next = next.copy(soakedUntilAbsMin = maxOf(next.soakedUntilAbsMin, GameRules.nowAbsMin(next) + 60))
        }
        val (afterXp, xp, lvl) = awardXpOnce(next, "first_hunt_${targetPrey.id}", 15)
        next = afterXp
        val preyLabel = if (targetPrey == HuntPrey.BOAR) L10n.t("Wild Boar", "Babi Hutan") else L10n.t("Valley Deer", "Rusa Lembah")
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ BULLSEYE!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Hunted $preyLabel (25 min, $effectiveCost⚡): $desc!$gradeTag",
                "Berhasil memburu $preyLabel (25 mnt, $effectiveCost⚡): dapat $desc!$gradeTag"
            ),
            sfxCue = if (mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.LOOT_PICKUP,
            subtitleCue = if (mg.grade == MinigameGrade.PERFECT) "BULLSEYE!" else "Item collected.",
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun fishAtWater(state: GameState, mg: MinigameResult = MinigameResult(), preRolledSpecies: ItemId? = null): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD && state.location != LocationId.DAM) {
            return fail(state, L10n.t("Fish at Lowwater Rail Yard or Old Hydro Dam.", "Memancing di Lowwater Rail Yard atau Bendungan Tua."))
        }
        if (!GameRules.hasTool(state, ItemId.FISHING_ROD)) {
            return fail(state, GameRules.missingGearReason(state, ItemId.FISHING_ROD))
        }
        val countToday = if (state.fishedDay == state.day) state.fishCountToday else 0
        if (countToday >= 6) {
            return fail(state, L10n.t("The water has gone quiet (6 casts today). Fish again tomorrow.", "Air sudah tenang (6× mancing hari ini). Coba lagi besok."))
        }
        val cost = GameRules.fishStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost⚡ (punya ${state.stamina}⚡)."))
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.FISHING_ROD)
        val isPerfect = mg.grade == MinigameGrade.PERFECT
        val caughtFish = preRolledSpecies ?: GameRules.rollFishingSpecies(equippedState, isPerfect)

        // Rare & Uncommon fish escape if player loses reel tension (HAZARD grade)!
        if (mg.grade == MinigameGrade.HAZARD && caughtFish != ItemId.BLUEGILL) {
            val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
            var escaped = equippedState.copy(
                lastActionId = equippedState.lastActionId + 1,
                stamina = (equippedState.stamina - cost).coerceAtLeast(0),
                restedCharges = newRested,
                fishedDay = equippedState.day,
                fishCountToday = countToday + 1
            )
            escaped = advanceTime(escaped, 20)
            return ActionOutcome(
                state = escaped,
                success = true,
                message = L10n.t(
                    "Line slackened! The ${caughtFish.displayName} thrashed free and escaped (20 min, $cost⚡).",
                    "Tali kendor! ${L10n.itemName(caughtFish)} berontak lepas ke air dalam (20 mnt, $cost⚡)."
                ),
                sfxCue = SfxCue.MG_MISS,
                subtitleCue = L10n.t("Fish escaped!", "Ikan terlepas!")
            )
        }

        // Realistic Single-Hook Fishing: 1 cast = ALWAYS exactly 1 fish!
        val dredgeRoll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 881L + countToday * 61L + equippedState.location.rngOrdinal * 13L)
        val primeTime = GameRules.isCatfishPrimeTime(equippedState)
        val found = linkedMapOf<ItemId, Int>()
        found[caughtFish] = 1

        // Modest riverbed dredge side-chance (at most 1 extra salvage item, never floods pack!)
        val towerBonus = if (GameRules.hasRadioTower(equippedState)) 15 else 0
        if (equippedState.location == LocationId.DAM) {
            val damSheetOdds = (if (isPerfect) 12 else 6) + towerBonus
            val copperOdds = if (GameRules.isDamSurgeActive(equippedState) || isPerfect) 18 else 12
            val sandOdds = 10
            when {
                dredgeRoll < damSheetOdds -> found[ItemId.SHEET_METAL] = 1
                dredgeRoll < damSheetOdds + copperOdds -> found[ItemId.COPPER_WIRE] = 1
                dredgeRoll < damSheetOdds + copperOdds + sandOdds -> found[ItemId.RIVER_SAND] = 1
            }
        } else {
            val sandOdds = if (GameRules.isLowWaterOpen(equippedState)) 35 else 25
            val scrapOdds = if (GameRules.isLowWaterOpen(equippedState) || isPerfect) 14 else 10
            when {
                dredgeRoll < sandOdds -> found[ItemId.RIVER_SAND] = 1
                dredgeRoll < sandOdds + scrapOdds -> found[ItemId.SCRAP] = 1
            }
        }

        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free space before casting.", "Tas penuh — kosongkan ruang sebelum memancing."))
        }

        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            stamina = (equippedState.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            fishedDay = equippedState.day,
            fishCountToday = countToday + 1
        )
        next = advanceTime(next, 20)
        val rareCatch = (added[ItemId.YELLOW_PERCH] ?: 0) > 0 || (added[ItemId.SHEET_METAL] ?: 0) > 0
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val primeTag = if (primeTime) L10n.t(" · Prime Bite!", " · Jam Aktif!") else ""
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Reeled in $desc (20 min, $cost⚡)$primeTag!$gradeTag", "Dapat $desc dari memancing (20 mnt, $cost⚡)$primeTag!$gradeTag"),
            sfxCue = if (rareCatch || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.FISH,
            subtitleCue = when {
                (added[ItemId.YELLOW_PERCH] ?: 0) > 0 -> L10n.t("Rare Yellow Perch caught!", "Ikan Perch Kuning Langka didapat!")
                (added[ItemId.SHEET_METAL] ?: 0) > 0 -> L10n.t("Rare Sheet Metal dredged!", "Pelat Baja Langka terangkat!")
                mg.grade == MinigameGrade.PERFECT -> "PERFECT!"
                else -> "Item collected."
            }
        )
    }

    fun salvageOldDam(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.DAM) {
            return fail(state, L10n.t("Salvage electronics inside Old Hydro Dam.", "Cari komponen listrik di Bendungan Tua."))
        }
        val countToday = if (state.damSalvagedDay == state.day) state.damSalvageCount else 0
        if (countToday >= 3) {
            return fail(state, L10n.t("Turbine bays searched 3 times today. Come back tomorrow.", "Ruang turbin sudah diperiksa 3× hari ini. Kembali besok."))
        }
        val cost = GameRules.salvageDamStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost stamina (punya ${state.stamina})."))
        }

        val hasFuse = state.damFuse >= 1 ||
            (state.pack[ItemId.TURBINE_FUSE] ?: 0) > 0 ||
            (state.stash[ItemId.TURBINE_FUSE] ?: 0) > 0 ||
            ItemId.TURBINE_FUSE in state.questStash ||
            GameRules.isDamPowered(state)

        val found = linkedMapOf<ItemId, Int>()
        if (!hasFuse && (countToday == 0 || GameRules.isDamSurgeActive(state))) {
            found[ItemId.TURBINE_FUSE] = 1
        }
        val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 947L + countToday * 31L)
        val lanternBonus = (if (GameRules.hasTool(state, ItemId.LANTERN)) 1 else 0) + mg.bonusYield.coerceAtLeast(0)
        when {
            roll < 50 -> found[ItemId.COPPER_WIRE] = 2 + lanternBonus
            roll < 85 -> {
                found[ItemId.BATTERY_CELL] = 1 + lanternBonus
                found[ItemId.COPPER_WIRE] = 1
            }
            else -> {
                found[ItemId.BATTERY_CELL] = 2
                found[ItemId.SCRAP] = 2 + lanternBonus
            }
        }
        // Rare Sheet Metal salvage inside Old Hydro Dam turbine bays (18% base + 10% Lantern + 12% PERFECT + 15% Radio Tower)
        val damSheetRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 967L + countToday * 47L + 3L)
        val damSheetOdds = (18 +
            (if (GameRules.hasTool(state, ItemId.LANTERN)) 10 else 0) +
            (if (mg.grade == MinigameGrade.PERFECT) 12 else 0) +
            (if (GameRules.hasRadioTower(state)) 15 else 0)).coerceAtMost(95)
        if (damSheetRoll < damSheetOdds) {
            found[ItemId.SHEET_METAL] = 1
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.LANTERN)
        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — unload at Mercer Garage or contribute parts here first.", "Tas penuh — simpan di garasi atau setor material ke bendungan dulu."))
        }

        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        val newHp = if (mg.hpPenalty > 0) (equippedState.health - mg.hpPenalty).coerceAtLeast(1) else equippedState.health
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            health = newHp,
            stamina = (equippedState.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            damSalvagedDay = equippedState.day,
            damSalvageCount = countToday + 1
        )
        next = advanceTime(next, 20)
        var xp = 0
        var lvl = false
        if (GameRules.isDamSurgeActive(state)) {
            next = next.copy(completedEventKeys = next.completedEventKeys + "${EventId.DAM_SURGE.id}_${state.day}")
            val res = awardXpOnce(next, "event_dam_surge_day_${state.day}", 25)
            next = res.first
            xp = res.second
            lvl = res.third
        }
        val damBpBase = (if (GameRules.isDamSurgeActive(state)) 30 else 12) + mg.bonusBpChancePct
        val (afterBp, bpNote) = tryRollBlueprintDrop(
            next,
            ItemId.BP_LANTERN,
            baseChancePct = damBpBase.coerceAtMost(95),
            salt = next.day * 997L + countToday * 59L + 13L
        )
        next = afterBp
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val shockNote = if (mg.hpPenalty > 0) L10n.t(" ⚡ Short-circuit (-${mg.hpPenalty} HP)!", " ⚡ Konslet (-${mg.hpPenalty} HP)!") else ""
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Salvaged Old Dam (20 min, $cost⚡): $desc!$gradeTag$shockNote$bpNote", "Salvage Bendungan Tua (20 mnt, $cost⚡): $desc!$gradeTag$shockNote$bpNote"),
            sfxCue = if (mg.hpPenalty > 0) SfxCue.SPARK_ZAP else if (bpNote.isNotEmpty() || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.LOOT_PICKUP,
            subtitleCue = if (bpNote.isNotEmpty()) L10n.t("Rare Blueprint found!", "Blueprint Langka ditemukan!") else if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else "Item collected.",
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun contributeToHydroDam(state: GameState): ActionOutcome {
        if (state.location != LocationId.DAM) {
            return fail(state, L10n.t("Contribute Hydro Dam parts while at Old Hydro Dam.", "Setor material di Bendungan Tua."))
        }
        if (GameRules.isDamPowered(state)) {
            return fail(state, L10n.t("Old Hydro Dam is already powered!", "Listrik Bendungan Tua sudah menyala!"))
        }
        val remFuse = (1 - state.damFuse).coerceAtLeast(0)
        val remCopper = (10 - state.damCopper).coerceAtLeast(0)
        val remBattery = (6 - state.damBattery).coerceAtLeast(0)
        val remIron = (6 - state.damIronBar).coerceAtLeast(0)
        val remScrap = (12 - state.damScrap).coerceAtLeast(0)
        val remCash = (85 - state.damCash).coerceAtLeast(0)

        val addFuse = minOf(remFuse, state.pack[ItemId.TURBINE_FUSE] ?: 0)
        val addCopper = minOf(remCopper, state.pack[ItemId.COPPER_WIRE] ?: 0)
        val addBattery = minOf(remBattery, state.pack[ItemId.BATTERY_CELL] ?: 0)
        val addIron = minOf(remIron, state.pack[ItemId.IRON_BAR] ?: 0)
        val addScrap = minOf(remScrap, state.pack[ItemId.SCRAP] ?: 0)
        val remScrapAfter = (remScrap - addScrap).coerceAtLeast(0)
        val availSheet = state.pack[ItemId.SHEET_METAL] ?: 0
        val addSheet = if (remScrapAfter > 0 && availSheet > 0) minOf(availSheet, (remScrapAfter + 1) / 2) else 0
        val sheetScrapCredit = minOf(remScrapAfter, addSheet * 2)
        val addCash = minOf(remCash, state.cash)

        if (addFuse == 0 && addCopper == 0 && addBattery == 0 && addIron == 0 && addScrap == 0 && addSheet == 0 && addCash == 0) {
            return fail(
                state,
                L10n.t(
                    "Bring needed parts in pack/wallet (remaining: $remFuse Fuse, $remCopper Copper, $remBattery Battery, $remIron Iron Bar, $remScrap Scrap/Sheet, $$remCash).",
                    "Bawa material yang dibutuhkan (sisa: $remFuse Sekring, $remCopper Kabel, $remBattery Baterai, $remIron Besi Bar, $remScrap Besi/Pelat, $$remCash)."
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        if (addFuse > 0) removeFromMap(newPack, ItemId.TURBINE_FUSE, addFuse)
        if (addCopper > 0) removeFromMap(newPack, ItemId.COPPER_WIRE, addCopper)
        if (addBattery > 0) removeFromMap(newPack, ItemId.BATTERY_CELL, addBattery)
        if (addIron > 0) removeFromMap(newPack, ItemId.IRON_BAR, addIron)
        if (addScrap > 0) removeFromMap(newPack, ItemId.SCRAP, addScrap)
        if (addSheet > 0) removeFromMap(newPack, ItemId.SHEET_METAL, addSheet)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - addCash,
            damFuse = state.damFuse + addFuse,
            damCopper = state.damCopper + addCopper,
            damBattery = state.damBattery + addBattery,
            damIronBar = state.damIronBar + addIron,
            damScrap = state.damScrap + addScrap + sheetScrapCredit,
            damCash = state.damCash + addCash
        )
        val parts = buildList {
            if (addFuse > 0) add("$addFuse ${L10n.itemName(ItemId.TURBINE_FUSE)}")
            if (addCopper > 0) add("$addCopper ${L10n.itemName(ItemId.COPPER_WIRE)}")
            if (addBattery > 0) add("$addBattery ${L10n.itemName(ItemId.BATTERY_CELL)}")
            if (addIron > 0) add("$addIron ${L10n.itemName(ItemId.IRON_BAR)}")
            if (addScrap > 0) add("$addScrap ${L10n.itemName(ItemId.SCRAP)}")
            if (addSheet > 0) add("$addSheet ${L10n.itemName(ItemId.SHEET_METAL)} (+$sheetScrapCredit)")
            if (addCash > 0) add("$$addCash")
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Contributed ${parts.joinToString(", ")} to Old Hydro Dam!",
                "Menyetor ${parts.joinToString(", ")} ke Bendungan Tua!"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun completeHydroDam(state: GameState): ActionOutcome {
        if (state.location != LocationId.DAM) {
            return fail(state, L10n.t("Flip the turbine breaker at Old Hydro Dam.", "Nyalakan turbin di Bendungan Tua."))
        }
        if (!GameRules.isDamReadyToRestore(state)) {
            val rem = GameRules.damRemaining(state)
            return fail(
                state,
                L10n.t(
                    "Still needs ${rem["fuse"]} Fuse, ${rem["copper"]} Copper, ${rem["battery"]} Battery, ${rem["iron"]} Iron Bar, ${rem["scrap"]} Scrap, $${rem["cash"]}.",
                    "Masih butuh ${rem["fuse"]} Sekring, ${rem["copper"]} Kabel, ${rem["battery"]} Baterai, ${rem["iron"]} Besi Bar, ${rem["scrap"]} Besi, $${rem["cash"]}."
                )
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.HYDRO_DAM,
            flags = state.flags + "hydro_dam_powered" + "chapter2_complete"
        )
        next = advanceTime(next, FacilityId.HYDRO_DAM.baseMinutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "build_hydro_dam", 60)
        next = afterXp
        val msg = L10n.t(
            "Hydro Power Restored! Smelter runs 25% faster, builds save 5m, and 3 County Restoration Endgame Projects are now open!",
            "Listrik Bendungan Menyala! Smelter lebih cepat 25%, bangun garasi hemat 5m, & 3 Proyek Restorasi Endgame kini terbuka!"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Construction complete.",
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun completeEndgameProject(state: GameState, project: FacilityId): ActionOutcome {
        if (!project.isEndgameProject) {
            return fail(state, L10n.t("${project.displayName} is not a post-Dam restoration project.", "${L10n.facilityName(project)} bukan proyek restorasi akhir."))
        }
        if (!GameRules.isDamPowered(state)) {
            return fail(state, L10n.t("Restore Old Hydro Dam Power first to unlock County Restoration Projects.", "Nyalakan Listrik Bendungan Tua dulu untuk membuka Proyek Restorasi Lembah."))
        }
        if (project in state.facilities) {
            return fail(state, L10n.t("${project.displayName} is already restored!", "${L10n.facilityName(project)} sudah selesai direstorasi!"))
        }
        val cashCost = GameRules.effectiveBuildCashCost(state, project.cashCost)
        if (state.cash < cashCost) {
            return fail(state, L10n.t("Needs $$cashCost (you have $${state.cash}).", "Butuh $$cashCost (uangmu $${state.cash})."))
        }
        for ((mat, req) in project.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} across Stash & Pack (have $owned).",
                        "Butuh $req ${L10n.itemName(mat)} di Gudang/Tas (punya $owned)."
                    )
                )
            }
        }
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()
        for ((mat, req) in project.materials) {
            var rem = req
            if (mat == ItemId.PUMP_BEARING && ItemId.PUMP_BEARING in newQuestStash) {
                newQuestStash.remove(ItemId.PUMP_BEARING)
                rem -= 1
            }
            if (rem > 0) {
                val fromStash = minOf(newStash[mat] ?: 0, rem)
                if (fromStash > 0) {
                    removeFromMap(newStash, mat, fromStash)
                    rem -= fromStash
                }
            }
            if (rem > 0) removeFromMap(newPack, mat, rem)
        }
        val duration = GameRules.upgradeDurationMinutes(state, project.baseMinutes)
        val updatedFacilities = state.facilities + project
        val allEndgameDone = FacilityId.entries.filter { it.isEndgameProject }.all { it in updatedFacilities }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - cashCost,
            stash = newStash,
            pack = newPack,
            questStash = newQuestStash,
            facilities = updatedFacilities,
            facilityLevels = state.facilityLevels + (project to 1),
            flags = if (allEndgameDone) state.flags + "valley_restoration_complete" else state.flags
        )
        next = advanceTime(next, duration)
        val (afterXp, xp, lvl) = awardXpOnce(next, "endgame_${project.id}", 75)
        next = afterXp
        val msg = L10n.t(
            "Restored ${project.displayName} ($duration min, $$cashCost)! ${project.effectSummary}",
            "Merestorasi ${L10n.facilityName(project)} ($duration mnt, $$cashCost)! ${L10n.facilityEffect(project)}"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = L10n.t("County Project Complete!", "Proyek Lembah Selesai!"),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun completeDailyJob(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, L10n.t("Turn in daily jobs at Bell's Market board.", "Serahkan kontrak harian di papan Bell's Market."))
        }
        if (state.dailyJobCompletedDay == state.day) {
            return fail(state, L10n.t("Today's daily contract is already completed! Check tomorrow.", "Kontrak harian hari ini sudah selesai! Cek lagi besok."))
        }
        val job = GameRules.dailyJobForDay(state.worldSeed, state.day)
        val carried = state.pack[job.item] ?: 0
        if (carried < job.qty) {
            return fail(
                state,
                L10n.t(
                    "Needs ${job.qty}× ${job.item.displayName} in pack (have $carried).",
                    "Butuh ${job.qty}× ${L10n.itemName(job.item)} di tas (punya $carried)."
                )
            )
        }
        val rewardCash = GameRules.effectiveDailyJobReward(state, job)
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, job.item, job.qty)
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + rewardCash,
            dailyJobCompletedDay = state.day,
            dailyJobsCompletedCount = state.dailyJobsCompletedCount + 1
        )
        val (afterXp, xp, lvl) = awardXpOnce(next, "daily_job_day_${state.day}", 20)
        next = afterXp
        val (afterBp, bpNote) = if (next.dailyJobsCompletedCount >= 2 && GameRules.needsBlueprintDrop(next, ItemId.BP_FISHING_ROD)) {
            grantBlueprintItem(next, ItemId.BP_FISHING_ROD)
        } else {
            next to ""
        }
        next = afterBp
        val msg = L10n.t(
            "Completed Daily Job (${job.qty}× ${job.item.displayName})! Paid $$rewardCash.$bpNote",
            "Kontrak Harian selesai (${job.qty}× ${L10n.itemName(job.item)})! Dapat $$rewardCash.$bpNote"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = if (bpNote.isNotEmpty()) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    // --- Map 2: Tidewater Coast Restoration, Outpost, Activities, Civic Rank & Driftwood Lounge ---

    fun contributeSouthRailTrestle(state: GameState): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, L10n.t("Contribute to the South Rail Trestle at Lowwater Rail Yard.", "Setor bahan Jembatan Rel Selatan di Lowwater Rail Yard."))
        }
        if (!GameRules.isTrestleUnlocked(state)) {
            return fail(
                state,
                L10n.t(
                    "South Rail Trestle unlocks after reopening the County Footbridge or powering Old Hydro Dam.",
                    "Jembatan Rel Selatan terbuka setelah Jembatan Lembah atau Listrik Bendungan Tua selesai."
                )
            )
        }
        if (GameRules.isTrestleOpen(state)) {
            return fail(state, L10n.t("South Rail Trestle is already open to Tidewater Coast!", "Jembatan Rel Selatan sudah terbuka ke Pesisir Tidewater!"))
        }

        val remL = (10 - state.trestleLumber).coerceAtLeast(0)
        val remIron = (6 - state.trestleIronBar).coerceAtLeast(0)
        val remSc = (6 - state.trestleScrap).coerceAtLeast(0)
        val remCash = (60 - state.trestleCash).coerceAtLeast(0)

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val addL = consumeFromPackAndStash(newPack, newStash, ItemId.LUMBER, remL)
        val addIron = consumeFromPackAndStash(newPack, newStash, ItemId.IRON_BAR, remIron)
        val addSc = consumeFromPackAndStash(newPack, newStash, ItemId.SCRAP, remSc)
        val addCash = minOf(remCash, state.cash)

        if (addL == 0 && addIron == 0 && addSc == 0 && addCash == 0) {
            return fail(
                state,
                L10n.t(
                    "No needed materials in Pack/Stash or Cash (remaining: $remL Planks, $remIron Iron Bars, $remSc Scrap, $$remCash).",
                    "Tidak ada bahan dibutuhkan di Tas/Gudang atau Uang (sisa: $remL Papan, $remIron Besi Bar, $remSc Rongsok, $$remCash)."
                )
            )
        }

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            cash = state.cash - addCash,
            trestleLumber = state.trestleLumber + addL,
            trestleIronBar = state.trestleIronBar + addIron,
            trestleScrap = state.trestleScrap + addSc,
            trestleCash = state.trestleCash + addCash
        )
        val parts = buildList {
            if (addL > 0) add("$addL ${L10n.itemName(ItemId.LUMBER)}")
            if (addIron > 0) add("$addIron ${L10n.itemName(ItemId.IRON_BAR)}")
            if (addSc > 0) add("$addSc ${L10n.itemName(ItemId.SCRAP)}")
            if (addCash > 0) add("$$addCash")
        }
        val readyNote = if (GameRules.isTrestleReadyToComplete(next)) {
            L10n.t(" All parts staged — complete the South Rail Trestle (90 min)!", " Semua bahan lengkap — selesaikan Jembatan Rel Selatan (90 mnt)!")
        } else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Contributed ${parts.joinToString(", ")} to South Rail Trestle.$readyNote",
                "Menyetor ${parts.joinToString(", ")} ke Jembatan Rel Selatan.$readyNote"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun completeSouthRailTrestle(state: GameState): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, L10n.t("Complete the South Rail Trestle at Lowwater Rail Yard.", "Selesaikan Jembatan Rel Selatan di Lowwater Rail Yard."))
        }
        if (GameRules.isTrestleOpen(state)) {
            return fail(state, L10n.t("South Rail Trestle is already open!", "Jembatan Rel Selatan sudah terbuka!"))
        }
        if (!GameRules.isTrestleReadyToComplete(state)) {
            val rem = GameRules.trestleRemaining(state)
            return fail(
                state,
                L10n.t(
                    "Still needs ${rem["lumber"]} Planks, ${rem["iron"]} Iron Bars, ${rem["scrap"]} Scrap & $${rem["cash"]}.",
                    "Masih butuh ${rem["lumber"]} Papan, ${rem["iron"]} Besi Bar, ${rem["scrap"]} Rongsok & $${rem["cash"]}."
                )
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.SOUTH_RAIL_TRESTLE,
            facilityLevels = state.facilityLevels + (FacilityId.SOUTH_RAIL_TRESTLE to 1),
            flags = state.flags + "south_rail_trestle_open"
        )
        next = advanceTime(next, FacilityId.SOUTH_RAIL_TRESTLE.baseMinutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "build_south_rail_trestle", 50)
        next = afterXp
        val msg = L10n.t(
            "South Rail Trestle reopened (90 min)! The road south to Tidewater Coast is now open!",
            "Jembatan Rel Selatan dibuka (90 mnt)! Jalur selatan menuju Pesisir Tidewater kini terbuka!"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = L10n.t("Tidewater Coast Unlocked!", "Pesisir Tidewater Terbuka!"),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun contributeCapeBeacon(state: GameState): ActionOutcome {
        if (state.location != LocationId.CAPE_BEACON) {
            return fail(state, L10n.t("Contribute Lighthouse materials at Cape Beacon.", "Setor bahan Mercusuar di Cape Beacon."))
        }
        if (GameRules.isCapeBeaconLit(state)) {
            return fail(state, L10n.t("Cape Beacon Lighthouse is already restored and lit!", "Mercusuar Cape Beacon sudah menyala!"))
        }

        val remLens = (1 - state.beaconLens).coerceAtLeast(0)
        val remBrass = (8 - state.beaconBrass).coerceAtLeast(0)
        val remGlass = (8 - state.beaconGlass).coerceAtLeast(0)
        val remBat = (6 - state.beaconBattery).coerceAtLeast(0)
        val remSail = (6 - state.beaconSailcloth).coerceAtLeast(0)
        val remCash = (180 - state.beaconCash).coerceAtLeast(0)

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()

        var addLens = 0
        if (remLens > 0) {
            when {
                (newPack[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 -> {
                    removeFromMap(newPack, ItemId.LIGHTHOUSE_LENS, 1)
                    addLens = 1
                }
                ItemId.LIGHTHOUSE_LENS in newQuestStash -> {
                    newQuestStash.remove(ItemId.LIGHTHOUSE_LENS)
                    addLens = 1
                }
                (newStash[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 -> {
                    removeFromMap(newStash, ItemId.LIGHTHOUSE_LENS, 1)
                    addLens = 1
                }
            }
        }
        val addBrass = consumeFromPackAndStash(newPack, newStash, ItemId.MARINE_BRASS, remBrass)
        val addGlass = consumeFromPackAndStash(newPack, newStash, ItemId.CLEAR_GLASS, remGlass)
        val addBat = consumeFromPackAndStash(newPack, newStash, ItemId.BATTERY_CELL, remBat)
        val addSail = consumeFromPackAndStash(newPack, newStash, ItemId.SAILCLOTH, remSail)
        val addCash = minOf(remCash, state.cash)

        if (addLens == 0 && addBrass == 0 && addGlass == 0 && addBat == 0 && addSail == 0 && addCash == 0) {
            return fail(
                state,
                L10n.t(
                    "No needed Lighthouse parts in Pack/Stash or Cash (remaining: $remLens Lens, $remBrass Brass, $remGlass Glass, $remBat Battery, $remSail Sailcloth, $$remCash).",
                    "Tidak ada bahan Mercusuar di Tas/Gudang atau Uang (sisa: $remLens Lensa, $remBrass Kuningan, $remGlass Kaca, $remBat Baterai, $remSail Kain Layar, $$remCash)."
                )
            )
        }

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash,
            cash = state.cash - addCash,
            beaconLens = state.beaconLens + addLens,
            beaconBrass = state.beaconBrass + addBrass,
            beaconGlass = state.beaconGlass + addGlass,
            beaconBattery = state.beaconBattery + addBat,
            beaconSailcloth = state.beaconSailcloth + addSail,
            beaconCash = state.beaconCash + addCash
        )
        val parts = buildList {
            if (addLens > 0) add("$addLens ${L10n.itemName(ItemId.LIGHTHOUSE_LENS)}")
            if (addBrass > 0) add("$addBrass ${L10n.itemName(ItemId.MARINE_BRASS)}")
            if (addGlass > 0) add("$addGlass ${L10n.itemName(ItemId.CLEAR_GLASS)}")
            if (addBat > 0) add("$addBat ${L10n.itemName(ItemId.BATTERY_CELL)}")
            if (addSail > 0) add("$addSail ${L10n.itemName(ItemId.SAILCLOTH)}")
            if (addCash > 0) add("$$addCash")
        }
        val readyNote = if (GameRules.isCapeBeaconReadyToRestore(next)) {
            L10n.t(" All parts staged — light Cape Beacon (120 min)!", " Semua bahan lengkap — nyalakan Mercusuar Cape Beacon (120 mnt)!")
        } else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Contributed ${parts.joinToString(", ")} to Cape Beacon Lighthouse.$readyNote",
                "Menyetor ${parts.joinToString(", ")} ke Mercusuar Cape Beacon.$readyNote"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun completeCapeBeacon(state: GameState): ActionOutcome {
        if (state.location != LocationId.CAPE_BEACON) {
            return fail(state, L10n.t("Light the Fresnel lens at Cape Beacon.", "Nyalakan lampu Mercusuar di Cape Beacon."))
        }
        if (GameRules.isCapeBeaconLit(state)) {
            return fail(state, L10n.t("Cape Beacon Lighthouse is already lit!", "Mercusuar Cape Beacon sudah menyala!"))
        }
        if (!GameRules.isCapeBeaconReadyToRestore(state)) {
            val rem = GameRules.capeBeaconRemaining(state)
            return fail(
                state,
                L10n.t(
                    "Still needs ${rem["lens"]} Lens, ${rem["brass"]} Brass, ${rem["glass"]} Glass, ${rem["battery"]} Battery, ${rem["sailcloth"]} Sailcloth & $${rem["cash"]}.",
                    "Masih butuh ${rem["lens"]} Lensa, ${rem["brass"]} Kuningan, ${rem["glass"]} Kaca, ${rem["battery"]} Baterai, ${rem["sailcloth"]} Kain Layar & $${rem["cash"]}."
                )
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.CAPE_BEACON + FacilityId.HARBOR_FERRY,
            facilityLevels = state.facilityLevels + (FacilityId.CAPE_BEACON to 1) + (FacilityId.HARBOR_FERRY to 1),
            flags = state.flags + "cape_beacon_lit" + "harbor_ferry_open"
        )
        next = advanceTime(next, FacilityId.CAPE_BEACON.baseMinutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "build_cape_beacon", 100)
        val (afterCivic, civicNote) = addCivicXp(afterXp, 150)
        next = afterCivic
        val msg = L10n.t(
            "Cape Beacon Lighthouse is lit (120 min)! Harbor Ferry (Wharf ↔ Beacon 10m) is open, seafood sells +15%, +150 Civic XP!$civicNote",
            "Mercusuar Cape Beacon menyala (120 mnt)! Feri Pelabuhan (Dermaga ↔ Mercusuar 10 mnt) terbuka, harga hasil laut +15%, +150 XP Sipil!$civicNote"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = L10n.t("Cape Beacon Lit!", "Mercusuar Menyala!"),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun buildCoastFacility(state: GameState, facility: FacilityId): ActionOutcome {
        val home = GameRules.coastFacilityHome(facility)
            ?: return fail(state, L10n.t("${facility.displayName} is not a buildable coastal facility.", "${L10n.facilityName(facility)} bukan fasilitas pesisir."))
        if (state.location != home) {
            return fail(
                state,
                L10n.t(
                    "Build ${facility.displayName} at ${L10n.locationName(home)}.",
                    "Bangun ${L10n.facilityName(facility)} di ${L10n.locationName(home)}."
                )
            )
        }
        if (facility in state.facilities) {
            return fail(state, L10n.t("${facility.displayName} is already built.", "${L10n.facilityName(facility)} sudah terbangun."))
        }
        if (facility == FacilityId.HARBOR_FERRY && state.civicRank < 3) {
            return fail(
                state,
                L10n.t(
                    "Harbor Ferry Line requires Civic Rank Lv.3 (currently Lv.${state.civicRank}).",
                    "Jalur Feri Pelabuhan butuh Peringkat Sipil Lv.3 (sekarang Lv.${state.civicRank})."
                )
            )
        }
        val cashCost = GameRules.effectiveBuildCashCost(state, facility.cashCost)
        if (state.cash < cashCost) {
            return fail(state, L10n.t("Needs $$cashCost (have $${state.cash}).", "Butuh $$cashCost (uangmu $${state.cash})."))
        }
        for ((mat, req) in facility.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} across Pack & Stash (have $owned). ${mat.sourceHint}",
                        "Butuh $req ${L10n.itemName(mat)} di Tas/Gudang (punya $owned). ${L10n.itemSource(mat)}"
                    )
                )
            }
        }

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        for ((mat, req) in facility.materials) {
            consumeFromPackAndStash(newPack, newStash, mat, req)
        }
        val duration = GameRules.buildDurationMinutes(state, facility)
        val extraFlags = if (facility == FacilityId.HARBOR_FERRY) setOf("harbor_ferry_open") else emptySet()
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - cashCost,
            pack = newPack,
            stash = newStash,
            facilities = state.facilities + facility,
            facilityLevels = state.facilityLevels + (facility to 1),
            flags = state.flags + extraFlags
        )
        next = advanceTime(next, duration)
        val (afterXp, xp, lvl) = awardXpOnce(next, "build_${facility.id}", 30)
        val civicReward = if (facility == FacilityId.HARBOR_FERRY) 80 else 50
        val (afterCivic, civicNote) = addCivicXp(afterXp, civicReward)
        next = afterCivic
        val msg = L10n.t(
            "Built ${facility.displayName} ($duration min, $$cashCost)! +$civicReward Civic XP.$civicNote ${facility.effectSummary}",
            "Membangun ${L10n.facilityName(facility)} ($duration mnt, $$cashCost)! +$civicReward XP Sipil.$civicNote ${L10n.facilityEffect(facility)}"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = L10n.t("Construction complete.", "Pembangunan selesai."),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun sleepAtWharfOutpost(state: GameState): ActionOutcome {
        if (state.location != LocationId.TIDEWATER_WHARF) {
            return fail(state, L10n.t("Sleep in the Wharf Outpost cabin at Tidewater Wharf.", "Tidur di kabin Dermaga Tidewater."))
        }
        val minutesToNextDawn = if (state.minuteOfDay < GameClock.DAWN_MINUTE) {
            GameClock.DAWN_MINUTE - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + GameClock.DAWN_MINUTE
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            health = (state.health + 20).coerceAtMost(GameState.MAX_HEALTH),
            stamina = GameState.MAX_STAMINA,
            hunger = (state.hunger - 10).coerceAtLeast(0),
            water = (state.water - 12).coerceAtLeast(0),
            restedCharges = maxOf(state.restedCharges, 2),
            soakedUntilAbsMin = 0,
            bruised = false
        )
        next = advanceTime(next, minutesToNextDawn, drainHunger = false)
        val msg = L10n.t(
            "Slept at Wharf Outpost until ${GameClock.formatDayTime(next.day, next.minuteOfDay)}. Full stamina, ${next.health} HP, Water ${next.water}%, Rested (${next.restedCharges}×).",
            "Tidur di Kabin Dermaga hingga ${GameClock.formatDayTime(next.day, next.minuteOfDay)}. Stamina penuh, ${next.health} HP, Air ${next.water}%, Rested (${next.restedCharges}×)."
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun sendBargeToGarage(state: GameState): ActionOutcome {
        if (state.location != LocationId.TIDEWATER_WHARF) {
            return fail(state, L10n.t("Ship Pack loot via River Barge from Tidewater Wharf.", "Kirim isi Tas lewat Tongkang Sungai di Dermaga Tidewater."))
        }
        val lootEntries = state.pack.toList().filter { (item, qty) -> qty > 0 && !item.isEquipTool }
        if (lootEntries.isEmpty()) {
            return fail(
                state,
                L10n.t(
                    "Only Gear is in your Pack — nothing to ship via River Barge.",
                    "Hanya Alat di tasmu — tidak ada barang untuk dikirim lewat Tongkang."
                )
            )
        }
        val fee = GameRules.bargeCourierFee(state)
        if (state.cash < fee) {
            return fail(state, L10n.t("River Barge fee is $$fee (you have $${state.cash}).", "Biaya Tongkang Sungai $$fee (uangmu $${state.cash})."))
        }

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()
        val stashCap = GameRules.stashLimit(state)
        var ordCount = GameRules.stashOrdinaryCount(state)
        var movedCount = 0

        for ((item, qty) in lootEntries) {
            var remaining = qty
            val questEligible = (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state) && ItemId.PUMP_BEARING !in newQuestStash) ||
                (item == ItemId.TURBINE_FUSE && !GameRules.isDamPowered(state) && ItemId.TURBINE_FUSE !in newQuestStash) ||
                (item == ItemId.LIGHTHOUSE_LENS && !GameRules.isCapeBeaconLit(state) && ItemId.LIGHTHOUSE_LENS !in newQuestStash)
            if (questEligible) {
                removeFromMap(newPack, item, 1)
                newQuestStash.add(item)
                movedCount += 1
                remaining -= 1
            }
            if (remaining > 0) {
                val freeSlots = (stashCap - ordCount).coerceAtLeast(0)
                val toMove = minOf(remaining, freeSlots)
                if (toMove > 0) {
                    removeFromMap(newPack, item, toMove)
                    addToMap(newStash, item, toMove)
                    ordCount += toMove
                    movedCount += toMove
                }
            }
        }
        if (movedCount == 0) {
            return fail(
                state,
                L10n.t(
                    "Mercer Garage Stash is full ($ordCount/$stashCap). Upgrade Stash Shelves or sell items first.",
                    "Gudang Mercer Garage penuh ($ordCount/$stashCap). Upgrade Rak Gudang atau jual barang dulu."
                )
            )
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - fee,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash
        )
        val feeLabel = if (fee == 0) L10n.t("FREE", "GRATIS") else "$$fee"
        val leftover = newPack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
        val leftNote = if (leftover > 0) L10n.t(" ($leftover units remain — Garage Stash full)", " ($leftover unit tersisa — Gudang Garasi penuh)") else ""
        val msg = L10n.t(
            "Shipped $movedCount items to Mercer Garage Stash via River Barge ($feeLabel)!$leftNote",
            "Mengirim $movedCount item ke Gudang Mercer Garage lewat Tongkang ($feeLabel)!$leftNote"
        )
        return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
    }

    fun cookCoastRecipe(state: GameState, recipe: CookRecipeId, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location == LocationId.GARAGE) {
            return cookRecipe(state, recipe, mg)
        }
        if (state.location != LocationId.TIDEWATER_WHARF) {
            return fail(state, L10n.t("Cook coastal seafood at Tidewater Wharf Smokehouse or Mercer Garage Camp Stove.", "Masak hasil laut di Rumah Asap Dermaga Tidewater atau Kompor Garasi."))
        }
        if (FacilityId.HARBOR_SMOKEHOUSE !in state.facilities) {
            return fail(state, L10n.t("Build the Harbor Smokehouse at Tidewater Wharf first.", "Bangun Rumah Asap Pelabuhan di Dermaga Tidewater dulu."))
        }
        if (!recipe.isCoastal) {
            return fail(state, L10n.t("Harbor Smokehouse prepares coastal seafood recipes. Cook Valley dishes at Mercer Garage.", "Rumah Asap khusus resep hasil laut pesisir. Masak resep Lembah di Garasi."))
        }
        for ((ing, req) in recipe.ingredients) {
            val owned = GameRules.totalOwnedStock(state, ing)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${ing.displayName} (have $owned). ${ing.sourceHint}",
                        "Butuh $req ${L10n.itemName(ing)} (punya $owned). ${L10n.itemSource(ing)}"
                    )
                )
            }
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        for ((ing, req) in recipe.ingredients) {
            consumeFromPackAndStash(newPack, newStash, ing, req)
        }
        val totalOutput = recipe.outputQty + mg.bonusYield.coerceAtLeast(0)
        val temp = state.copy(pack = newPack, stash = newStash)
        val actualOutput: Int
        if (GameRules.canFitInPack(temp, recipe.outputItem, totalOutput)) {
            addToMap(newPack, recipe.outputItem, totalOutput)
            actualOutput = totalOutput
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= totalOutput) {
            addToMap(newStash, recipe.outputItem, totalOutput)
            actualOutput = totalOutput
        } else if (GameRules.canFitInPack(temp, recipe.outputItem, recipe.outputQty)) {
            addToMap(newPack, recipe.outputItem, recipe.outputQty)
            actualOutput = recipe.outputQty
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= recipe.outputQty) {
            addToMap(newStash, recipe.outputItem, recipe.outputQty)
            actualOutput = recipe.outputQty
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Make room first.", "Tas dan Gudang penuh. Kosongkan ruang dulu."))
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash
        )
        next = advanceTime(next, recipe.minutes)
        val (afterXp, xp, lvl) = awardXpOnce(next, "first_${recipe.id}", 15)
        next = afterXp
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Smoked & cooked $actualOutput× ${recipe.outputItem.displayName} (${recipe.minutes} min)!$gradeTag",
                "Berhasil memasak $actualOutput× ${L10n.itemName(recipe.outputItem)} (${recipe.minutes} mnt)!$gradeTag"
            ),
            sfxCue = if (mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.COOK,
            subtitleCue = if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else null,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun craftCoastGear(state: GameState, recipe: WorkbenchGearRecipe): ActionOutcome {
        if (state.location != LocationId.TIDEWATER_WHARF) {
            return fail(state, L10n.t("Craft coastal gear at the Skiff Repair Dock (Tidewater Wharf).", "Craft perlengkapan laut di Galangan Perahu (Dermaga Tidewater)."))
        }
        if (FacilityId.SKIFF_REPAIR_DOCK !in state.facilities) {
            return fail(state, L10n.t("Build the Skiff Repair Dock at Tidewater Wharf first.", "Bangun Galangan Perahu Skiff di Dermaga Tidewater dulu."))
        }
        if (!recipe.isCoastal) {
            return fail(state, L10n.t("Craft Valley gear at Mercer Garage Workbench.", "Craft perlengkapan Lembah di Meja Kerja Mercer Garage."))
        }
        val reqRank = GameRules.coastGearRankRequirement(recipe)
        if (state.civicRank < reqRank) {
            return fail(
                state,
                L10n.t(
                    "Requires Civic Rank Lv.$reqRank (currently Lv.${state.civicRank}). Complete Town Hall contracts!",
                    "Butuh Peringkat Sipil Lv.$reqRank (sekarang Lv.${state.civicRank}). Selesaikan kontrak Balai Kota!"
                )
            )
        }
        if (state.cash < recipe.cashCost) {
            return fail(state, L10n.t("Needs $${recipe.cashCost} (have $${state.cash}).", "Butuh $${recipe.cashCost} (uangmu $${state.cash})."))
        }
        for ((mat, req) in recipe.materials) {
            val owned = GameRules.totalOwnedStock(state, mat)
            if (owned < req) {
                return fail(
                    state,
                    L10n.t(
                        "Needs $req ${mat.displayName} (have $owned). ${mat.sourceHint}",
                        "Butuh $req ${L10n.itemName(mat)} (punya $owned). ${L10n.itemSource(mat)}"
                    )
                )
            }
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        for ((mat, req) in recipe.materials) {
            consumeFromPackAndStash(newPack, newStash, mat, req)
        }
        val temp = state.copy(pack = newPack, stash = newStash)
        val placedInPack: Boolean
        if (GameRules.canFitInPack(temp, recipe.outputItem, 1)) {
            addToMap(newPack, recipe.outputItem, 1)
            placedInPack = true
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= 1) {
            addToMap(newStash, recipe.outputItem, 1)
            placedInPack = false
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Free space first.", "Tas dan Gudang penuh. Kosongkan ruang dulu."))
        }
        val mechRank = state.skills[SkillId.MECHANICS] ?: 1
        val mins = if (mechRank >= 4) ((recipe.minutes * 8) / 10).coerceAtLeast(10) else recipe.minutes
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - recipe.cashCost,
            pack = newPack,
            stash = newStash
        )
        next = advanceTime(next, mins)
        val (afterXp, xp, lvl) = awardXpOnce(next, "craft_${recipe.outputItem.id}", 25)
        next = afterXp
        val destText = if (placedInPack) L10n.t("Pack", "Tas") else L10n.t("Garage Stash", "Gudang Garasi")
        val equipHint = recipe.outputItem.equipSlot?.let { slot ->
            L10n.t(" Equip in ${L10n.equipSlotLabel(slot)} slot!", " Pasang di slot ${L10n.equipSlotLabel(slot)}!")
        } ?: ""
        val msg = L10n.t(
            "Crafted ${recipe.outputItem.displayName} ($mins min, $${recipe.cashCost}) → $destText.$equipHint",
            "Berhasil craft ${L10n.itemName(recipe.outputItem)} ($mins mnt, $${recipe.cashCost}) → $destText.$equipHint"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun buyWharfItem(state: GameState, item: ItemId, qty: Int = 1): ActionOutcome {
        if (qty <= 0) return fail(state, L10n.t("Choose at least 1 item.", "Pilih minimal 1 item."))
        val allowedAtLocation = when (state.location) {
            LocationId.TIDEWATER_WHARF -> setOf(ItemId.SEA_SALT, ItemId.TAR_PITCH, ItemId.SAILCLOTH, ItemId.HARBOR_COFFEE)
            LocationId.HARBOR_LOUNGE -> setOf(ItemId.HARBOR_COFFEE, ItemId.SPICED_GINGER_ALE)
            else -> emptySet()
        }
        if (item !in allowedAtLocation) {
            val where = if (item == ItemId.SPICED_GINGER_ALE || item == ItemId.HARBOR_COFFEE) {
                L10n.locationName(LocationId.HARBOR_LOUNGE)
            } else {
                L10n.locationName(LocationId.TIDEWATER_WHARF)
            }
            return fail(
                state,
                L10n.t(
                    "${item.displayName} is sold at $where.",
                    "${L10n.itemName(item)} dijual di $where."
                )
            )
        }
        val price = item.buyPrice
            ?: return fail(state, L10n.t("${item.displayName} is not for sale.", "${L10n.itemName(item)} tidak dijual."))
        val total = price * qty
        if (state.cash < total) {
            return fail(state, L10n.t("Needs $$total (you have $${state.cash}).", "Butuh $$total (uangmu $${state.cash})."))
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty) ?: L10n.t("Pack limit reached.", "Batas Tas tercapai.")
            return fail(state, L10n.t("Cannot carry $qty ${item.displayName}: $reason", "Tidak muat $qty ${L10n.itemName(item)}: $reason"))
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, qty)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - total,
            pack = newPack
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Bought $qty× ${item.displayName} for $$total.", "Membeli $qty× ${L10n.itemName(item)} seharga $$total."),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun sellWharfItem(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.TIDEWATER_WHARF) {
            return fail(state, L10n.t("Sell seafood & coastal goods at Tidewater Wharf.", "Jual hasil laut & barang pesisir di Dermaga Tidewater."))
        }
        if (item.sellPrice == null) {
            return fail(state, L10n.t("${item.displayName} cannot be sold.", "${L10n.itemName(item)} tidak bisa dijual."))
        }
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, L10n.t("You only have $carried ${item.displayName} in Pack.", "Kamu hanya punya $carried ${L10n.itemName(item)} di Tas."))
        }
        val total = GameRules.effectiveWharfSellTotal(state, item, qty)
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, item, qty)
        val bonusParts = buildList {
            if (GameRules.isCoastalSeafood(item) && GameRules.isCapeBeaconLit(state)) add("Beacon +15%")
            if (GameRules.isCoastalSeafood(item) && GameRules.isHarborFairActive(state)) add("Fair +20%")
        }
        val bonusStr = if (bonusParts.isNotEmpty()) " (${bonusParts.joinToString(", ")})" else ""
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + total
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Sold $qty× ${item.displayName} at Wharf for $$total$bonusStr.",
                "Menjual $qty× ${L10n.itemName(item)} di Dermaga seharga $$total$bonusStr."
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun harvestSaltmarshSalt(state: GameState): ActionOutcome {
        if (state.location != LocationId.SALTMARSH_FLATS) {
            return fail(state, L10n.t("Harvest sea salt at Saltmarsh Flats.", "Panen garam laut di Rawa Garam."))
        }
        val countToday = if (state.saltHarvestDay == state.day) state.saltHarvestsToday else 0
        if (countToday >= 4) {
            return fail(state, L10n.t("Salt pans scraped 4 times today. Fresh crust forms tomorrow.", "Tambak garam sudah dipanen 4× hari ini. Lanjutkan besok."))
        }
        val cost = GameRules.saltHarvestStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost⚡ (punya ${state.stamina}⚡)."))
        }
        val saltQty = 2 + if (state.weather == WeatherType.CLEAR) 1 else 0
        val driftRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 761L + countToday * 37L + 5L)
        val found = linkedMapOf(ItemId.SEA_SALT to saltQty)
        if (driftRoll < 30) {
            found[ItemId.DRIFTWOOD_BEAM] = 1
        }
        val newPack = state.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = state
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — ship loot via Wharf Barge or unload first.", "Tas penuh — kirim barang lewat Tongkang Dermaga dulu."))
        }
        val newRested = if (state.restedCharges > 0) state.restedCharges - 1 else 0
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            saltHarvestDay = state.day,
            saltHarvestsToday = countToday + 1
        )
        next = advanceTime(next, 15)
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Harvested $desc (15 min, $cost⚡).", "Memanen $desc (15 mnt, $cost⚡)."),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun collectSaltRack(state: GameState): ActionOutcome {
        if (state.location != LocationId.SALTMARSH_FLATS) {
            return fail(state, L10n.t("Collect the Salt Drying Rack at Saltmarsh Flats.", "Ambil hasil Rak Pengering Garam di Rawa Garam."))
        }
        if (FacilityId.SALT_DRYING_RACK !in state.facilities) {
            return fail(state, L10n.t("Build the Salt Drying Rack at Saltmarsh Flats first.", "Bangun Rak Pengering Garam dulu di Rawa Garam."))
        }
        if (state.weather != WeatherType.CLEAR) {
            return fail(state, L10n.t("Salt Drying Rack only dries on Clear days (today: ${L10n.weatherName(state.weather)}).", "Rak Garam hanya kering pada hari Cerah (hari ini: ${L10n.weatherName(state.weather)})."))
        }
        if (state.saltRackCollectedDay == state.day) {
            return fail(state, L10n.t("Already collected today's Salt Drying Rack batch.", "Hasil Rak Garam hari ini sudah diambil."))
        }
        val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 787L + 19L)
        val qty = if (roll < 50) 3 else 2
        val fit = GameRules.maxQuantityFitInPack(state, ItemId.SEA_SALT, qty)
        if (fit <= 0) {
            return fail(state, L10n.t("Pack is full — free space to collect Sea Salt.", "Tas penuh — kosongkan ruang untuk mengambil Garam Laut."))
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, ItemId.SEA_SALT, fit)
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            saltRackCollectedDay = state.day
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t("Collected $fit× Sea Salt from Salt Drying Rack (5 min)!", "Mengambil $fit× Garam Laut dari Rak Pengering (5 mnt)!"),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun setCrabPot(state: GameState): ActionOutcome {
        if (state.location != LocationId.SALTMARSH_FLATS) {
            return fail(state, L10n.t("Set your Crab Pot in the tidal channels at Saltmarsh Flats.", "Pasang Bubu Kepiting di Rawa Garam."))
        }
        if (state.crabPotSetDay > 0 || state.crabPotReady) {
            return fail(state, L10n.t("Your Crab Pot is already deployed! Check it after dawn.", "Bubu Kepiting sudah terpasang! Cek lagi besok pagi."))
        }
        if (!GameRules.hasTool(state, ItemId.CRAB_POT)) {
            return fail(state, GameRules.missingGearReason(state, ItemId.CRAB_POT))
        }
        if (state.stamina < 3) {
            return fail(state, L10n.t("Needs 3 stamina.", "Butuh 3⚡."))
        }
        val newPack = state.pack.toMutableMap()
        val hadInPack = (newPack[ItemId.CRAB_POT] ?: 0) > 0
        if (hadInPack) {
            removeFromMap(newPack, ItemId.CRAB_POT, 1)
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 3).coerceAtLeast(0),
            pack = newPack,
            craftedTools = if (hadInPack) state.craftedTools else state.craftedTools - ItemId.CRAB_POT,
            crabPotSetDay = state.day,
            crabPotReady = false
        )
        next = advanceTime(next, 10)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Deployed Crab Pot at Saltmarsh Flats (10 min, 3⚡). Check tomorrow morning to collect trap & catch!",
                "Bubu Kepiting dipasang di Rawa Garam (10 mnt, 3⚡). Cek besok pagi untuk ambil tangkapan & bubunya!"
            ),
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun checkCrabPot(state: GameState): ActionOutcome {
        if (state.location != LocationId.SALTMARSH_FLATS) {
            return fail(state, L10n.t("Check your Crab Pot at Saltmarsh Flats.", "Periksa Bubu Kepiting di Rawa Garam."))
        }
        if (!state.crabPotReady) {
            return fail(state, L10n.t("No Crab Pot catch ready yet. Wait until next dawn.", "Belum ada tangkapan Bubu Kepiting. Tunggu fajar besok."))
        }
        val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 809L + state.crabPotSetDay * 31L + 11L)
        val (catchItem, catchQty) = when {
            roll < 70 -> ItemId.ROCK_CRAB to 1
            roll < 90 -> ItemId.RAZOR_CLAM to 2
            else -> ItemId.SEA_URCHIN to 1
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val fit = GameRules.maxQuantityFitInPack(state, catchItem, catchQty)
        if (fit <= 0) {
            return fail(state, L10n.t("Pack is full — free space to collect your Crab Pot catch.", "Tas penuh — kosongkan ruang untuk mengambil hasil Bubu Kepiting."))
        }
        addToMap(newPack, catchItem, fit)
        val temp = state.copy(pack = newPack)
        val potInPack: Boolean
        if (GameRules.canFitInPack(temp, ItemId.CRAB_POT, 1)) {
            addToMap(newPack, ItemId.CRAB_POT, 1)
            potInPack = true
        } else {
            addToMap(newStash, ItemId.CRAB_POT, 1)
            potInPack = false
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            crabPotSetDay = 0,
            crabPotReady = false
        )
        next = advanceTime(next, 10)
        val potNote = if (potInPack) L10n.t(" Recovered Crab Pot.", " Bubu Kepiting kembali ke Tas.") else L10n.t(" Crab Pot sent to Garage Stash.", " Bubu Kepiting dikirim ke Gudang Garasi.")
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Hauled Crab Pot (10 min): caught $fit× ${catchItem.displayName}!$potNote",
                "Mengangkat Bubu Kepiting (10 mnt): dapat $fit× ${L10n.itemName(catchItem)}!$potNote"
            ),
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun digSaltmarshClams(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.SALTMARSH_FLATS) {
            return fail(state, L10n.t("Dig clams & oysters at Saltmarsh Flats.", "Gali kerang & tiram di Rawa Garam."))
        }
        val countToday = if (state.clamDigDay == state.day) state.clamDigsToday else 0
        if (countToday >= 5) {
            return fail(state, L10n.t("Sandbars already dug 5 times today. Fresh beds return tomorrow.", "Pasir sudah digali 5× hari ini. Coba lagi besok."))
        }
        val cost = GameRules.clamDigStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost⚡ (punya ${state.stamina}⚡)."))
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.CLAM_RAKE)
        val hasRake = GameRules.hasTool(equippedState, ItemId.CLAM_RAKE)
        val lowTide = GameRules.isLowTide(equippedState)
        val bonusShellfish = (if (hasRake) 1 else 0) + (if (lowTide) 1 else 0) + mg.bonusYield.coerceAtLeast(0)
        val roll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 853L + countToday * 41L + 7L)
        val found = linkedMapOf<ItemId, Int>()
        when {
            roll < 55 -> found[ItemId.RAZOR_CLAM] = 1 + bonusShellfish
            roll < 85 -> found[ItemId.COASTAL_OYSTER] = 1 + bonusShellfish
            else -> {
                found[ItemId.KELP_BUNDLE] = 1 + (if (lowTide) 1 else 0)
                found[ItemId.RAZOR_CLAM] = 1 + (if (hasRake) 1 else 0) + mg.bonusYield.coerceAtLeast(0)
            }
        }
        val pearlOdds = (5 +
            (if (lowTide) 10 else 0) +
            (if (hasRake) 8 else 0) +
            (if (GameRules.hasBrassCompass(equippedState)) 8 else 0) +
            (if (mg.grade == MinigameGrade.PERFECT) 12 else 0) +
            (if (GameRules.isLowTideEventActive(equippedState)) 10 else 0) +
            mg.bonusBpChancePct.coerceAtLeast(0)).coerceAtMost(95)
        val pearlRoll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 863L + countToday * 53L + 13L)
        if (pearlRoll < pearlOdds) {
            found[ItemId.SEA_PEARL] = 1
        }

        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free weight or slots before digging.", "Tas penuh — kosongkan ruang sebelum menggali kerang."))
        }

        val rawDmg = mg.hpPenalty.coerceAtLeast(0)
        val parkaShield = rawDmg > 0 && GameRules.hasStormParka(equippedState)
        val dmg = if (parkaShield) (rawDmg + 1) / 2 else rawDmg
        val newHp = if (dmg > 0) (equippedState.health - dmg).coerceAtLeast(if (equippedState.health > 0) 1 else 0) else equippedState.health
        val effectiveCost = (cost - mg.staminaRefund).coerceAtLeast(0)
        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0

        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            health = newHp,
            stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            clamDigDay = equippedState.day,
            clamDigsToday = countToday + 1
        )
        next = advanceTime(next, 20)
        val gotPearl = (added[ItemId.SEA_PEARL] ?: 0) > 0
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val pinchNote = if (dmg > 0) {
            val parkaTag = if (parkaShield) L10n.t(" (Storm Parka -50%!)", " (Parka Badai -50%!)") else ""
            L10n.t(" Crab pinch (-$dmg HP$parkaTag)!", " Capit kepiting (-$dmg HP$parkaTag)!")
        } else ""
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Dug Saltmarsh sandbars (20 min, $effectiveCost⚡): $desc!$gradeTag$pinchNote",
                "Menggali pasir Rawa Garam (20 mnt, $effectiveCost⚡): dapat $desc!$gradeTag$pinchNote"
            ),
            sfxCue = if (gotPearl || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else if (dmg > 0) SfxCue.WARNING else SfxCue.LOOT_PICKUP,
            subtitleCue = when {
                gotPearl -> L10n.t("Rare Sea Pearl found!", "Mutiara Laut Langka ditemukan!")
                mg.grade == MinigameGrade.PERFECT -> "PERFECT!"
                else -> "Item collected."
            }
        )
    }

    fun salvageBarnacleCove(state: GameState, mg: MinigameResult = MinigameResult()): ActionOutcome {
        if (state.location != LocationId.BARNACLE_COVE) {
            return fail(state, L10n.t("Salvage the shipwreck at Barnacle Cove.", "Salvage bangkai kapal di Teluk Teritip."))
        }
        if (!GameRules.isLowTide(state)) {
            return fail(
                state,
                L10n.t(
                    "High Tide covers the shipwreck! Return at Low Tide. ${GameRules.tideScheduleSummary(state).replace('\n', ' ')}",
                    "Air Pasang menutupi bangkai kapal! Kembali saat Air Surut. ${GameRules.tideScheduleSummary(state).replace('\n', ' ')}"
                )
            )
        }
        val winKey = GameRules.tideWindowKey(state)
        val countInWindow = if (state.wreckSalvageWindowKey == winKey) state.wreckSalvagesInWindow else 0
        if (countInWindow >= 3) {
            return fail(state, L10n.t("Wreck hull cleared 3 times this Low Tide window. Wait for the next tide.", "Bangkai kapal sudah disalvage 3× di sesi Surut ini. Tunggu surut berikutnya."))
        }
        val cost = GameRules.wreckSalvageStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost⚡ (punya ${state.stamina}⚡)."))
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.SALVAGE_WRENCH)
        val ownsLens = equippedState.beaconLens >= 1 ||
            (equippedState.pack[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 ||
            (equippedState.stash[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0 ||
            ItemId.LIGHTHOUSE_LENS in equippedState.questStash ||
            GameRules.isCapeBeaconLit(equippedState)

        val found = linkedMapOf<ItemId, Int>()
        if (!ownsLens) {
            found[ItemId.LIGHTHOUSE_LENS] = 1
        }
        val bonus = (if (GameRules.hasTool(equippedState, ItemId.SALVAGE_WRENCH)) 1 else 0) +
            (if (GameRules.isLowTideEventActive(equippedState)) 1 else 0) +
            mg.bonusYield.coerceAtLeast(0)
        val roll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 907L + countInWindow * 47L + 9L)
        when {
            roll < 45 -> {
                found[ItemId.MARINE_BRASS] = 1 + bonus
                found[ItemId.DRIFTWOOD_BEAM] = 1
            }
            roll < 75 -> {
                found[ItemId.SAILCLOTH] = 1 + bonus
                found[ItemId.MARINE_BRASS] = 1
            }
            else -> {
                found[ItemId.TAR_PITCH] = 1 + bonus
                found[ItemId.MARINE_BRASS] = 1
            }
        }
        val pearlOdds = (if (GameRules.isLowTideEventActive(equippedState)) 15 else 0) +
            (if (GameRules.hasBrassCompass(equippedState)) 10 else 0) +
            (if (mg.grade == MinigameGrade.PERFECT) 10 else 0)
        if (pearlOdds > 0) {
            val pRoll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 919L + countInWindow * 61L + 3L)
            if (pRoll < pearlOdds.coerceAtMost(95)) {
                found[ItemId.SEA_PEARL] = 1
            }
        }

        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free space or ship loot via Wharf Barge first.", "Tas penuh — kosongkan ruang atau kirim barang lewat Tongkang dulu."))
        }

        val rawDmg = mg.hpPenalty.coerceAtLeast(0)
        val parkaShield = rawDmg > 0 && GameRules.hasStormParka(equippedState)
        val dmg = if (parkaShield) (rawDmg + 1) / 2 else rawDmg
        val newHp = if (dmg > 0) (equippedState.health - dmg).coerceAtLeast(if (equippedState.health > 0) 1 else 0) else equippedState.health
        val effectiveCost = (cost - mg.staminaRefund).coerceAtLeast(0)
        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        val foundLens = (added[ItemId.LIGHTHOUSE_LENS] ?: 0) > 0

        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            health = newHp,
            stamina = (equippedState.stamina - effectiveCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            wreckSalvageWindowKey = winKey,
            wreckSalvagesInWindow = countInWindow + 1,
            flags = if (foundLens) equippedState.flags + "lighthouse_lens_found" else equippedState.flags
        )
        next = advanceTime(next, 25)
        var xp = 0
        var lvl = false
        if (GameRules.isLowTideEventActive(state)) {
            next = next.copy(completedEventKeys = next.completedEventKeys + "${EventId.LOW_TIDE.id}_${state.day}")
            val res = awardXpOnce(next, "event_low_tide_day_${state.day}", 25)
            next = res.first
            xp = res.second
            lvl = res.third
        }
        if (foundLens) {
            val res = awardXpOnce(next, "found_lighthouse_lens", 35)
            next = res.first
            xp += res.second
            lvl = lvl || res.third
        }
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val waveNote = if (dmg > 0) {
            val parkaTag = if (parkaShield) L10n.t(" (Storm Parka -50%!)", " (Parka Badai -50%!)") else ""
            L10n.t(" Wave splash (-$dmg HP$parkaTag)!", " Terjangan ombak (-$dmg HP$parkaTag)!")
        } else ""
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ PERFECT!" else ""
        val msg = L10n.t(
            "Salvaged Barnacle Cove wreck (25 min, $effectiveCost⚡): $desc!$gradeTag$waveNote",
            "Salvage bangkai kapal Teluk Teritip (25 mnt, $effectiveCost⚡): dapat $desc!$gradeTag$waveNote"
        )
        if (foundLens) {
            next = next.copy(journalEntries = prependJournal(next, msg))
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = if (foundLens || (added[ItemId.SEA_PEARL] ?: 0) > 0 || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else if (dmg > 0) SfxCue.WATER_RISE else SfxCue.LOOT_PICKUP,
            subtitleCue = when {
                foundLens -> L10n.t("Lighthouse Lens Recovered!", "Lensa Mercusuar Ditemukan!")
                mg.grade == MinigameGrade.PERFECT -> "PERFECT!"
                else -> "Item collected."
            },
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun fishDeepSea(
        state: GameState,
        mg: MinigameResult = MinigameResult(),
        preRolledSpecies: ItemId? = null
    ): ActionOutcome {
        if (state.location !in setOf(LocationId.TIDEWATER_WHARF, LocationId.CAPE_BEACON, LocationId.BARNACLE_COVE)) {
            return fail(state, L10n.t("Deep-sea fish at Tidewater Wharf, Barnacle Cove, or Cape Beacon.", "Mancing laut dalam di Dermaga Tidewater, Teluk Teritip, atau Cape Beacon."))
        }
        if (!GameRules.hasTool(state, ItemId.FISHING_ROD)) {
            return fail(state, GameRules.missingGearReason(state, ItemId.FISHING_ROD))
        }
        val countToday = if (state.fishedDay == state.day) state.fishCountToday else 0
        if (countToday >= 6) {
            return fail(state, L10n.t("The coastal swells have quieted (6 casts today). Fish again tomorrow.", "Arus laut sudah tenang (6× mancing hari ini). Coba lagi besok."))
        }
        val cost = GameRules.deepSeaFishStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, L10n.t("Needs $cost stamina (have ${state.stamina}).", "Butuh $cost⚡ (punya ${state.stamina}⚡)."))
        }

        val equippedState = autoEquipHandIfInPack(state, ItemId.FISHING_ROD)
        val isPerfect = mg.grade == MinigameGrade.PERFECT
        val caught = preRolledSpecies ?: GameRules.rollDeepSeaSpecies(equippedState, isPerfect)

        if (mg.grade == MinigameGrade.HAZARD && (caught == ItemId.PACIFIC_HALIBUT || caught == ItemId.PACIFIC_SALMON)) {
            val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
            var escaped = equippedState.copy(
                lastActionId = equippedState.lastActionId + 1,
                stamina = (equippedState.stamina - cost).coerceAtLeast(0),
                restedCharges = newRested,
                fishedDay = equippedState.day,
                fishCountToday = countToday + 1
            )
            escaped = advanceTime(escaped, 20)
            return ActionOutcome(
                state = escaped,
                success = true,
                message = L10n.t(
                    "Ocean line snapped slack! The ${caught.displayName} dove free (20 min, $cost⚡).",
                    "Tali pancing kendor! ${L10n.itemName(caught)} lolos ke laut dalam (20 mnt, $cost⚡)."
                ),
                sfxCue = SfxCue.MG_MISS,
                subtitleCue = L10n.t("Fish escaped!", "Ikan terlepas!")
            )
        }

        val found = linkedMapOf(caught to 1)
        val sideRoll = GameRules.deterministicRollPercent(equippedState.worldSeed, equippedState.day * 937L + countToday * 53L + equippedState.location.rngOrdinal * 17L)
        if (caught != ItemId.KELP_BUNDLE && sideRoll < 15) {
            found[ItemId.KELP_BUNDLE] = 1
        }
        val newPack = equippedState.pack.toMutableMap()
        val added = linkedMapOf<ItemId, Int>()
        var temp = equippedState
        for ((item, qty) in found) {
            val fit = GameRules.maxQuantityFitInPack(temp, item, qty)
            if (fit > 0) {
                addToMap(newPack, item, fit)
                added[item] = fit
                temp = temp.copy(pack = newPack)
            }
        }
        if (added.isEmpty()) {
            return fail(state, L10n.t("Pack is full — free space before casting.", "Tas penuh — kosongkan ruang sebelum memancing."))
        }

        val newRested = if (equippedState.restedCharges > 0) equippedState.restedCharges - 1 else 0
        var next = equippedState.copy(
            lastActionId = equippedState.lastActionId + 1,
            stamina = (equippedState.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack,
            fishedDay = equippedState.day,
            fishCountToday = countToday + 1
        )
        next = advanceTime(next, 20)
        val rareHit = (added[ItemId.PACIFIC_HALIBUT] ?: 0) > 0 || (added[ItemId.PACIFIC_SALMON] ?: 0) > 0
        val desc = added.entries.joinToString(", ") { "${it.value}× ${L10n.itemName(it.key)}" }
        val gradeTag = if (isPerfect) " ★ PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Reeled in $desc from deep water (20 min, $cost⚡)!$gradeTag",
                "Menarik $desc dari laut dalam (20 mnt, $cost⚡)!$gradeTag"
            ),
            sfxCue = if (rareHit || isPerfect) SfxCue.PERFECT else SfxCue.FISH,
            subtitleCue = when {
                (added[ItemId.PACIFIC_HALIBUT] ?: 0) > 0 -> L10n.t("Pacific Halibut landed!", "Halibut Pasifik didapat!")
                (added[ItemId.PACIFIC_SALMON] ?: 0) > 0 -> L10n.t("Pacific Salmon landed!", "Salmon Pasifik didapat!")
                isPerfect -> "PERFECT!"
                else -> "Item collected."
            }
        )
    }

    fun completeCivicContract(state: GameState): ActionOutcome {
        if (state.location != LocationId.TOWN_HALL) {
            return fail(state, L10n.t("Deliver Civic Contracts at Tidewater Town Hall.", "Serahkan Kontrak Sipil di Balai Kota Tidewater."))
        }
        if (state.civicContractDoneDay == state.day) {
            return fail(state, L10n.t("Today's Civic Contract is already completed! Return tomorrow.", "Kontrak Sipil hari ini sudah selesai! Kembali besok."))
        }
        val contract = GameRules.civicContractForDay(state.worldSeed, state.day)
        val carried = state.pack[contract.item] ?: 0
        if (carried < contract.qty) {
            return fail(
                state,
                L10n.t(
                    "Needs ${contract.qty}× ${contract.item.displayName} in Pack (have $carried).",
                    "Butuh ${contract.qty}× ${L10n.itemName(contract.item)} di Tas (punya $carried)."
                )
            )
        }
        val cashReward = GameRules.effectiveCivicContractCash(state, contract)
        val civicXpGain = contract.civicXpReward +
            (if (FacilityId.CIVIC_BOARD in state.facilities) 15 else 0) +
            (if (GameRules.isHarborFairActive(state)) 15 else 0)
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, contract.item, contract.qty)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + cashReward,
            civicContractDoneDay = state.day,
            civicContractsCompletedCount = state.civicContractsCompletedCount + 1
        )
        val prevRank = state.civicRank
        val (afterCivic, civicNote) = addCivicXp(next, civicXpGain)
        next = afterCivic
        val (afterXp, xp, lvl) = awardXpOnce(next, "civic_contract_day_${state.day}", 25)
        next = afterXp
        val msg = L10n.t(
            "Civic Contract completed (${contract.qty}× ${contract.item.displayName})! Paid $$cashReward & +$civicXpGain Civic XP.$civicNote",
            "Kontrak Sipil selesai (${contract.qty}× ${L10n.itemName(contract.item)})! Dapat $$cashReward & +$civicXpGain XP Sipil.$civicNote"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = if (next.civicRank > prevRank) SfxCue.BUILD_COMPLETE else SfxCue.LOOT_PICKUP,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun redeemLuckyTokenPrize(state: GameState, prizeItem: ItemId, tokenCost: Int): ActionOutcome {
        if (state.location != LocationId.HARBOR_LOUNGE) {
            return fail(state, L10n.t("Redeem Lucky Tokens at Driftwood Lounge Prize Counter.", "Tukar Koin Keberuntungan di Konter Hadiah Driftwood Lounge."))
        }
        if (tokenCost <= 0) {
            return fail(state, L10n.t("Invalid token cost.", "Jumlah koin tidak valid."))
        }
        if (prizeItem == ItemId.HARBOR_CHARTER && GameRules.hasHarborCharter(state)) {
            return fail(state, L10n.t("You already hold the Harbor Charter!", "Kamu sudah memiliki Piagam Pelabuhan!"))
        }
        val ownedTokens = GameRules.totalOwnedStock(state, ItemId.LUCKY_TOKEN)
        if (ownedTokens < tokenCost) {
            return fail(
                state,
                L10n.t(
                    "Needs $tokenCost Lucky Tokens (you have $ownedTokens). Win hands at the Lounge tables!",
                    "Butuh $tokenCost Koin Keberuntungan (punya $ownedTokens). Menangkan ronde di meja Lounge!"
                )
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        consumeFromPackAndStash(newPack, newStash, ItemId.LUCKY_TOKEN, tokenCost)

        val temp = state.copy(pack = newPack, stash = newStash)
        val placedInPack: Boolean
        if (GameRules.canFitInPack(temp, prizeItem, 1)) {
            addToMap(newPack, prizeItem, 1)
            placedInPack = true
        } else if (GameRules.stashLimit(temp) - GameRules.stashOrdinaryCount(temp) >= 1) {
            addToMap(newStash, prizeItem, 1)
            placedInPack = false
        } else {
            return fail(state, L10n.t("Both Pack and Stash are full. Free space before redeeming.", "Tas dan Gudang penuh. Kosongkan ruang dulu."))
        }

        val extraFlags = if (prizeItem == ItemId.HARBOR_CHARTER) setOf("harbor_charter_earned") else emptySet()
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            flags = state.flags + extraFlags
        )
        val (afterXp, xp, lvl) = awardXpOnce(next, "prize_${prizeItem.id}", 20)
        next = afterXp
        val destText = if (placedInPack) L10n.t("Pack", "Tas") else L10n.t("Garage Stash", "Gudang Garasi")
        val msg = L10n.t(
            "Redeemed $tokenCost Lucky Tokens for ${prizeItem.displayName} → $destText!",
            "Menukar $tokenCost Koin Keberuntungan → ${L10n.itemName(prizeItem)} ($destText)!"
        )
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.JACKPOT,
            subtitleCue = L10n.t("Prize Claimed!", "Hadiah Diambil!"),
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun startCasinoWager(state: GameState, game: CasinoGameId, bet: Int): ActionOutcome {
        if (state.location != LocationId.HARBOR_LOUNGE) {
            return fail(state, L10n.t("Play coastal games inside Driftwood Lounge.", "Main permainan pesisir di dalam Driftwood Lounge."))
        }
        val remaining = GameRules.casinoRoundsRemaining(state)
        if (remaining <= 0) {
            val limit = GameRules.casinoDailyLimit(state)
            return fail(
                state,
                L10n.t(
                    "Daily lounge limit reached ($limit/$limit rounds). Come back tomorrow or on Poker Night!",
                    "Batas ronde harian tercapai ($limit/$limit). Kembali besok atau saat Poker Night!"
                )
            )
        }
        val allowed = GameRules.allowedCasinoBets(state)
        if (bet !in allowed) {
            return fail(
                state,
                L10n.t(
                    "Bet $$bet not allowed here (allowed: ${allowed.joinToString("/") { "$$it" }}).",
                    "Taruhan $$bet tidak tersedia (pilihan: ${allowed.joinToString("/") { "$$it" }})."
                )
            )
        }
        if (state.cash < bet) {
            return fail(state, L10n.t("Needs $$bet cash to wager (you have $${state.cash}).", "Butuh uang $$bet untuk taruhan (uangmu $${state.cash})."))
        }
        val newUsed = GameRules.casinoRoundsUsedToday(state) + 1
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - bet,
            casinoRoundsDay = state.day,
            casinoRoundsToday = newUsed
        )
        next = advanceTime(next, 10)
        next = next.copy(
            goodSpiritsUntilAbsMin = maxOf(next.goodSpiritsUntilAbsMin, GameRules.nowAbsMin(next) + 180)
        )
        val gameTitle = L10n.t(game.titleEn, game.titleId)
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Wagered $$bet at $gameTitle (Good Spirits 180m!).",
                "Bertaruh $$bet di $gameTitle (Semangat 180 mnt!)."
            ),
            sfxCue = SfxCue.CHIP_CLINK
        )
    }

    fun settleCasinoPayout(
        state: GameState,
        game: CasinoGameId,
        payoutCash: Int,
        luckyTokensWon: Int,
        summary: String
    ): ActionOutcome {
        val safeCash = payoutCash.coerceAtLeast(0)
        val safeTokens = luckyTokensWon.coerceAtLeast(0)
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (safeTokens > 0) {
            if (GameRules.canFitInPack(state, ItemId.LUCKY_TOKEN, safeTokens)) {
                addToMap(newPack, ItemId.LUCKY_TOKEN, safeTokens)
            } else {
                addToMap(newStash, ItemId.LUCKY_TOKEN, safeTokens)
            }
        }
        val extraEvents = if (GameRules.isPokerNightActive(state)) {
            setOf("${EventId.POKER_NIGHT.id}_${state.day}")
        } else {
            emptySet()
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash + safeCash,
            pack = newPack,
            stash = newStash,
            completedEventKeys = state.completedEventKeys + extraEvents
        )
        val (afterXp, xp, lvl) = awardXpOnce(next, "casino_daily_${state.day}", 10)
        next = afterXp
        if (safeTokens > 0 || safeCash >= 50) {
            next = next.copy(journalEntries = prependJournal(next, "${L10n.t(game.titleEn, game.titleId)}: $summary"))
        }
        val cue = when {
            safeTokens > 0 || safeCash >= 50 -> SfxCue.JACKPOT
            safeCash > 0 -> SfxCue.CHIP_CLINK
            else -> SfxCue.UI_BACK
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = summary,
            sfxCue = cue,
            xpGained = xp,
            leveledUp = lvl
        )
    }

    fun resolveCasinoInstantRound(
        state: GameState,
        game: CasinoGameId,
        bet: Int,
        payoutCash: Int,
        luckyTokensWon: Int,
        summary: String
    ): ActionOutcome {
        val wager = startCasinoWager(state, game, bet)
        if (!wager.success) return wager
        return settleCasinoPayout(wager.state, game, payoutCash, luckyTokensWon, summary)
    }

    fun spendCharacterPoint(state: GameState, skill: SkillId): ActionOutcome {
        if (state.cp <= 0) {
            return fail(state, "No Character Points available. Earn 1 CP every 100 XP (up to Level 5). No time passed.")
        }
        val currentRank = state.skills[skill] ?: 1
        if (currentRank >= GameState.MAX_SKILL_RANK) {
            return fail(state, "${skill.displayName} is already at maximum rank ${GameState.MAX_SKILL_RANK}. No time passed.")
        }
        val newRank = currentRank + 1
        val newSkills = state.skills.toMutableMap().apply { put(skill, newRank) }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cp = state.cp - 1,
            skills = newSkills,
            journalEntries = prependJournal(state, "Raised ${skill.displayName} to rank $newRank.")
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Raised ${skill.displayName} to rank $newRank.",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun executeRescue(state: GameState): ActionOutcome {
        val preview = GameRules.previewRescueLoss(state)
        val newPack = state.pack.toMutableMap()
        for ((item, lostQty) in preview.itemsLost) {
            removeFromMap(newPack, item, lostQty)
        }

        val minutesToNextDawn = if (state.minuteOfDay < GameClock.DAWN_MINUTE) {
            GameClock.DAWN_MINUTE - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + GameClock.DAWN_MINUTE
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = LocationId.GARAGE,
            health = 40,
            stamina = GameState.MAX_STAMINA,
            water = maxOf(state.water, 60),
            pack = newPack,
            soakedUntilAbsMin = 0,
            bruised = false,
            pendingConflict = null,
            pendingShareDecision = false,
            pendingShareItem = null
        )
        next = advanceTime(next, minutesToNextDawn, drainHunger = false)

        val lostText = if (preview.itemsLost.isEmpty()) {
            "Nothing lost."
        } else {
            "Lost: ${preview.itemsLost.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }}."
        }
        val msg = "Rescued back to Mercer Garage at ${GameClock.formatDayTime(next.day, next.minuteOfDay)} (40 HP, full stamina). $lostText Wallet and stash are safe."
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.WARNING
        )
    }

    fun markAppVersionSeen(state: GameState, versionCode: Int): GameState =
        state.copy(lastSeenAppVersionCode = versionCode)

    /**
     * Passive real-time clock tick (1 in-game day = 30 real minutes => 1,250 ms per in-game minute).
     * Advances 1 in-game minute, runs all scheduled deadlines & new-day dawn rollovers cleanly,
     * and applies gentle passive metabolism (-1 Hunger every 30 passive minutes, never dropping HP).
     */
    fun advancePassiveMinute(state: GameState, passiveTickIndex: Int): GameState {
        if (state.health <= 0 || state.pendingConflict != null || state.pendingShareDecision) {
            return state
        }
        var next = advanceTime(state, 1, drainHunger = false)
        if (passiveTickIndex > 0 && passiveTickIndex % 30 == 0 && next.hunger > 0) {
            next = next.copy(hunger = (next.hunger - 1).coerceAtLeast(0))
        }
        if (passiveTickIndex > 0 && passiveTickIndex % 25 == 0 && next.water > 0) {
            next = next.copy(water = (next.water - 1).coerceAtLeast(0))
        }
        return next
    }

    // --- Secret Admin Compendium Helpers (never exposed in normal player UI) ---

    fun adminGrantItem(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (item.isEquipTool) {
            return adminToggleTool(state, item)
        }
        val safeQty = qty.coerceIn(1, 50)
        val packFit = GameRules.maxQuantityFitInPack(state, item, safeQty)
        val toPack = packFit.coerceAtMost(safeQty)
        val toStash = safeQty - toPack

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (toPack > 0) addToMap(newPack, item, toPack)
        if (toStash > 0) addToMap(newStash, item, toStash)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            flags = if (item == ItemId.PUMP_BEARING) state.flags + "pump_bearing_obtained" else state.flags
        )
        val destNote = when {
            toPack > 0 && toStash > 0 -> L10n.t("+$toPack Pack, +$toStash Stash", "+$toPack Tas, +$toStash Gudang")
            toPack > 0 -> L10n.t("+$toPack Pack", "+$toPack Tas")
            else -> L10n.t("+$toStash Stash (Pack full)", "+$toStash Gudang (Tas penuh)")
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.itemName(item)}: $destNote.",
            sfxCue = SfxCue.LOOT_PICKUP
        )
    }

    fun adminToggleTool(state: GameState, tool: ItemId): ActionOutcome {
        if (!tool.isEquipTool) {
            return fail(state, "${tool.displayName} is not an equippable tool.")
        }
        val owned = GameRules.hasToolAnywhere(state, tool)
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val statusText: String
        if (owned) {
            newPack.remove(tool)
            newStash.remove(tool)
            statusText = L10n.t("Removed", "Dihapus")
        } else {
            if (GameRules.canFitInPack(state, tool, 1)) {
                addToMap(newPack, tool, 1)
                statusText = L10n.t("+1 Pack (BP Unlocked)", "+1 Tas (BP Terbuka)")
            } else {
                addToMap(newStash, tool, 1)
                statusText = L10n.t("+1 Stash (Pack full)", "+1 Gudang (Tas penuh)")
            }
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            craftedTools = state.craftedTools - tool,
            unlockedBlueprints = if (!owned) state.unlockedBlueprints + tool else state.unlockedBlueprints
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.itemName(tool)}: $statusText.",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminAddCash(state: GameState, amount: Int): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = (state.cash + amount).coerceAtLeast(0)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] Cash ${if (amount >= 0) "+$$amount" else "-$${-amount}"} (Total: $${next.cash}).",
            sfxCue = SfxCue.LOOT_PICKUP
        )
    }

    fun adminRestoreVitals(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            health = GameState.MAX_HEALTH,
            stamina = GameState.MAX_STAMINA,
            hunger = GameState.MAX_HUNGER,
            water = GameState.MAX_WATER,
            bruised = false,
            soakedUntilAbsMin = 0,
            restedCharges = maxOf(state.restedCharges, 3)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] HP 100, 60⚡, Hunger 100%, Water 100%, Rested×${next.restedCharges}.",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminAddCp(state: GameState, delta: Int = 1): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cp = (state.cp + delta).coerceAtLeast(0)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] Character Points: ${next.cp} CP.",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminClearPack(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = emptyMap()
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Cleared backpack.", "Tas dikosongkan.")}",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminTeleport(state: GameState, destination: LocationId): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = destination,
            visitedLocations = state.visitedLocations + destination,
            pendingConflict = null,
            pendingShareDecision = false,
            pendingShareItem = null
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Teleported to", "Teleport ke")} ${L10n.locationName(destination)}.",
            sfxCue = SfxCue.TRAVEL_STEP
        )
    }

    fun adminSetWeather(state: GameState, weather: WeatherType): ActionOutcome {
        val barrelFilled = state.rainBarrelFilled || (weather == WeatherType.RAIN && FacilityId.RAIN_BARREL in state.facilities)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            weather = weather,
            rainBarrelFilled = barrelFilled
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Weather set to", "Cuaca diubah ke")} ${L10n.weatherName(weather)}.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminSetTimeOfDay(state: GameState, targetMinuteOfDay: Int): ActionOutcome {
        val clamped = targetMinuteOfDay.coerceIn(0, GameClock.MINUTES_PER_DAY - 1)
        val delta = if (clamped >= state.minuteOfDay) {
            clamped - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + clamped
        }
        val next = if (delta == 0) state else advanceTime(state.copy(lastActionId = state.lastActionId + 1), delta, drainHunger = false)
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Clock set to", "Waktu diatur ke")} ${GameClock.formatDayTime(next.day, next.minuteOfDay)}.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminAdvanceMinutes(state: GameState, minutes: Int): ActionOutcome {
        val next = advanceTime(state.copy(lastActionId = state.lastActionId + 1), minutes.coerceAtLeast(1), drainHunger = false)
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${GameClock.formatDayTime(next.day, next.minuteOfDay)}.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminAdjustNpcTrust(state: GameState, npc: NpcId, delta: Int): ActionOutcome {
        val cur = state.npcTrust[npc] ?: 0
        val nextVal = (cur + delta).coerceIn(GameState.MIN_TRUST, GameState.MAX_TRUST)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            npcTrust = state.npcTrust + (npc to nextVal)
        )
        val sign = if (nextVal > 0) "+$nextVal" else "$nextVal"
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${npc.displayName} Trust: $sign.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminUnlockFacility(state: GameState, facility: FacilityId): ActionOutcome {
        val curLv = GameRules.facilityLevel(state, facility)
        val nextLv = (curLv + 1).coerceAtMost(facility.maxLevel)
        var flags = state.flags
        var facilities = state.facilities + facility
        var facilityLevels = state.facilityLevels + (facility to nextLv)
        if (facility == FacilityId.COUNTY_FOOTBRIDGE) flags = flags + "footbridge_complete"
        if (facility == FacilityId.HYDRO_DAM) flags = flags + "hydro_dam_powered"
        if (facility == FacilityId.SOUTH_RAIL_TRESTLE) flags = flags + "south_rail_trestle_open"
        if (facility == FacilityId.CAPE_BEACON) {
            flags = flags + "cape_beacon_lit" + "harbor_ferry_open"
            facilities = facilities + FacilityId.HARBOR_FERRY
            facilityLevels = facilityLevels + (FacilityId.HARBOR_FERRY to 1)
        }
        if (facility == FacilityId.HARBOR_FERRY) flags = flags + "harbor_ferry_open"
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = facilities,
            facilityLevels = facilityLevels,
            flags = flags,
            rainBarrelFilled = state.rainBarrelFilled || (facility == FacilityId.RAIN_BARREL && state.weather == WeatherType.RAIN)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = if (curLv >= facility.maxLevel) {
                "[Admin] ${L10n.facilityName(facility)} MAX Lv.${facility.maxLevel}."
            } else {
                "[Admin] ${L10n.facilityName(facility)} → Lv.$nextLv!"
            },
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminUnlockCoastRegion(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.SOUTH_RAIL_TRESTLE,
            facilityLevels = state.facilityLevels + (FacilityId.SOUTH_RAIL_TRESTLE to 1),
            flags = state.flags + "south_rail_trestle_open",
            trestleLumber = 10,
            trestleIronBar = 6,
            trestleScrap = 6,
            trestleCash = 60
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("South Rail Trestle opened — Tidewater Coast unlocked!", "Jembatan Rel Selatan dibuka — Pesisir Tidewater terbuka!")}",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminUnlockCapeBeaconAndFerry(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.SOUTH_RAIL_TRESTLE + FacilityId.CAPE_BEACON + FacilityId.HARBOR_FERRY,
            facilityLevels = state.facilityLevels +
                (FacilityId.SOUTH_RAIL_TRESTLE to 1) +
                (FacilityId.CAPE_BEACON to 1) +
                (FacilityId.HARBOR_FERRY to 1),
            flags = state.flags + "south_rail_trestle_open" + "cape_beacon_lit" + "harbor_ferry_open",
            beaconLens = 1,
            beaconBrass = 8,
            beaconGlass = 8,
            beaconBattery = 6,
            beaconSailcloth = 6,
            beaconCash = 180
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Cape Beacon lit & Harbor Ferry opened!", "Mercusuar Cape Beacon menyala & Feri Pelabuhan terbuka!")}",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminAdjustCivicRank(state: GameState, delta: Int): ActionOutcome {
        val targetRank = (state.civicRank + delta).coerceIn(1, GameRules.CIVIC_RANK_THRESHOLDS.size)
        val targetXp = GameRules.CIVIC_RANK_THRESHOLDS[targetRank - 1]
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            civicRank = targetRank,
            civicXp = targetXp
        )
        var charterNote = ""
        if (targetRank >= 2 && "harbor_charter_earned" !in next.flags) {
            val (withCharter, note) = grantHarborCharterIfNeeded(next)
            next = withCharter
            charterNote = note
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Civic Rank Lv.$targetRank ($targetXp XP).", "Peringkat Sipil Lv.$targetRank ($targetXp XP).")}$charterNote",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun adminSetTideOverride(state: GameState, override: TideState?): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            tideOverride = override
        )
        val label = override?.let { L10n.tideName(it) } ?: L10n.t("Auto", "Otomatis")
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Tide override set to $label.", "Override pasang diatur ke $label.")}",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminGrantLuckyTokens(state: GameState, qty: Int = 10): ActionOutcome {
        val safeQty = qty.coerceIn(1, 99)
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val inPack = GameRules.canFitInPack(state, ItemId.LUCKY_TOKEN, safeQty)
        if (inPack) {
            addToMap(newPack, ItemId.LUCKY_TOKEN, safeQty)
        } else {
            addToMap(newStash, ItemId.LUCKY_TOKEN, safeQty)
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash
        )
        val dest = if (inPack) L10n.t("Pack", "Tas") else L10n.t("Stash", "Gudang")
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] +$safeQty ${L10n.itemName(ItemId.LUCKY_TOKEN)} → $dest.",
            sfxCue = SfxCue.JACKPOT
        )
    }

    fun adminResetCasinoCap(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            casinoRoundsDay = 0,
            casinoRoundsToday = 0
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("Driftwood Lounge daily rounds reset (0/${GameRules.casinoDailyLimit(next)}).", "Batas ronde Driftwood Lounge direset (0/${GameRules.casinoDailyLimit(next)}).")}",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun adminJumpToEvent(state: GameState, event: EventId): ActionOutcome {
        var targetDay = state.day
        while (!event.isScheduledDay(targetDay)) {
            targetDay++
        }
        val targetMin = event.openMinute
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = event.location,
            visitedLocations = state.visitedLocations + event.location,
            pendingConflict = null,
            pendingShareDecision = false,
            pendingShareItem = null
        )
        if (targetDay > state.day) {
            val minsToTarget = (targetDay - state.day) * GameClock.MINUTES_PER_DAY - state.minuteOfDay + targetMin
            next = advanceTime(next, minsToTarget.coerceAtLeast(1), drainHunger = false)
        } else {
            next = next.copy(minuteOfDay = targetMin)
        }
        if (event == EventId.STORM_SURGE) {
            next = next.copy(weather = WeatherType.RAIN)
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${event.title} @ ${L10n.locationName(event.location)} (${GameClock.formatDayTime(next.day, next.minuteOfDay)}).",
            sfxCue = SfxCue.RADIO_ALERT
        )
    }

    fun adminUnlockAllBlueprints(state: GameState): ActionOutcome {
        val allTools = CraftToolRecipe.entries.map { it.tool }.toSet()
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            unlockedBlueprints = state.unlockedBlueprints + allTools,
            blueprintPity = emptyMap()
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "[Admin] ${L10n.t("All 5 equipment blueprints unlocked!", "Semua 5 blueprint alat telah dipelajari!")}",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun validateMinigameStart(state: GameState, action: MinigameAction): ActionOutcome? {
        val dryRun = when (action) {
            is MinigameAction.QuarryMine -> mineAtQuarry(state, action.material)
            is MinigameAction.Fishing -> fishAtWater(state, preRolledSpecies = action.targetSpecies)
            is MinigameAction.WoodsChop -> chopWoodsTimber(state)
            is MinigameAction.WoodsForage -> forageWoods(state)
            is MinigameAction.WoodsHunt -> huntWoods(state, prey = action.prey)
            is MinigameAction.RailLockpick -> if (action.fromBoxcar) {
                if (state.location != LocationId.RAIL_YARD || !GameRules.isLowWaterOpen(state) ||
                    (state.boxcarSearchedDay == state.day && state.boxcarRemainingItems.isEmpty()) ||
                    state.stamina < GameRules.searchStaminaCost(state)
                ) searchBlueBoxcar(state) else return null
            } else {
                val existing = state.yardSpots[action.spotIndex] ?: SearchSpotState(action.spotIndex)
                if (state.location != LocationId.RAIL_YARD || state.pendingConflict != null ||
                    existing.searchedDay == state.day || state.stamina < GameRules.searchStaminaCost(state)
                ) searchYardSpot(state, action.spotIndex) else return null
            }
            is MinigameAction.DamVoltage -> salvageOldDam(state)
            is MinigameAction.GarageCook -> if (state.location == LocationId.TIDEWATER_WHARF) {
                cookCoastRecipe(state, action.recipe)
            } else {
                cookRecipe(state, action.recipe)
            }
            is MinigameAction.CoastalClamDig -> digSaltmarshClams(state)
            is MinigameAction.ShipwreckSalvage -> salvageBarnacleCove(state)
            is MinigameAction.DeepSeaFishing -> fishDeepSea(state, preRolledSpecies = action.targetSpecies)
        }
        return if (dryRun.success) null else dryRun
    }

    fun executeMinigameAction(state: GameState, action: MinigameAction, result: MinigameResult): ActionOutcome =
        when (action) {
            is MinigameAction.QuarryMine -> mineAtQuarry(state, action.material, result)
            is MinigameAction.Fishing -> fishAtWater(state, result, preRolledSpecies = action.targetSpecies)
            is MinigameAction.WoodsChop -> chopWoodsTimber(state, result)
            is MinigameAction.WoodsForage -> forageWoods(state, result)
            is MinigameAction.WoodsHunt -> huntWoods(state, prey = action.prey, mg = result)
            is MinigameAction.RailLockpick -> if (action.fromBoxcar) searchBlueBoxcar(state, result) else searchYardSpot(state, action.spotIndex, result)
            is MinigameAction.DamVoltage -> salvageOldDam(state, result)
            is MinigameAction.GarageCook -> if (state.location == LocationId.TIDEWATER_WHARF) {
                cookCoastRecipe(state, action.recipe, result)
            } else {
                cookRecipe(state, action.recipe, result)
            }
            is MinigameAction.CoastalClamDig -> digSaltmarshClams(state, result)
            is MinigameAction.ShipwreckSalvage -> salvageBarnacleCove(state, result)
            is MinigameAction.DeepSeaFishing -> fishDeepSea(state, result, preRolledSpecies = action.targetSpecies)
        }

    // --- Internal Helpers ---

    private fun grantBlueprintItem(state: GameState, bpItem: ItemId): Pair<GameState, String> {
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val inPack = GameRules.canFitInPack(state, bpItem, 1)
        if (inPack) {
            addToMap(newPack, bpItem, 1)
        } else {
            addToMap(newStash, bpItem, 1)
        }
        val next = state.copy(
            pack = newPack,
            stash = newStash,
            blueprintPity = state.blueprintPity - bpItem
        )
        val note = if (inPack) {
            L10n.t(
                " ★ Found ${bpItem.displayName}! Open Pack to learn it.",
                " ★ Dapat ${L10n.itemName(bpItem)}! Buka Tas untuk mempelajarinya."
            )
        } else {
            L10n.t(
                " ★ Found ${bpItem.displayName} (sent to Garage Stash — learn at Garage!).",
                " ★ Dapat ${L10n.itemName(bpItem)} (masuk Gudang Garasi — pelajari di Garasi!)."
            )
        }
        return next to note
    }

    private fun tryRollBlueprintDrop(
        state: GameState,
        bpItem: ItemId,
        baseChancePct: Int,
        salt: Long
    ): Pair<GameState, String> {
        if (!GameRules.needsBlueprintDrop(state, bpItem)) return state to ""
        val pity = state.blueprintPity[bpItem] ?: 0
        val effectiveChance = (baseChancePct + pity * 6).coerceAtMost(100)
        val roll = GameRules.deterministicRollPercent(state.worldSeed, salt)
        return if (roll < effectiveChance) {
            grantBlueprintItem(state, bpItem)
        } else {
            state.copy(blueprintPity = state.blueprintPity + (bpItem to (pity + 1))) to ""
        }
    }

    private fun completeYardSpotRoll(
        state: GameState,
        spotIndex: Int,
        consumeSearchCost: Boolean,
        mg: MinigameResult = MinigameResult()
    ): ActionOutcome {
        val cost = if (consumeSearchCost) GameRules.searchStaminaCost(state) else 0
        val newRested = if (consumeSearchCost && state.restedCharges > 0) state.restedCharges - 1 else state.restedCharges
        val (baseItems, baseCash) = GameRules.rollOrdinarySpotLoot(state.worldSeed, state.day, spotIndex)
        val rolledItems = baseItems.toMutableMap()
        val rolledCash = baseCash + mg.bonusCash.coerceAtLeast(0)

        // Bonus Sheet Metal (8% / 18% PERFECT + 15% Radio Tower) or Low-Water River Sand (20%) inside Rail Yard crates
        val crateBonusRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 1049L + spotIndex * 73L + 5L)
        val crateSheetOdds = 8 + (if (mg.grade == MinigameGrade.PERFECT) 10 else 0) + (if (GameRules.hasRadioTower(state)) 15 else 0)
        if (crateBonusRoll < crateSheetOdds) {
            rolledItems[ItemId.SHEET_METAL] = (rolledItems[ItemId.SHEET_METAL] ?: 0) + 1
        } else if (GameRules.isLowWaterOpen(state) && crateBonusRoll < crateSheetOdds + 20) {
            rolledItems[ItemId.RIVER_SAND] = (rolledItems[ItemId.RIVER_SAND] ?: 0) + 1
        }

        // Low-chance physical Blueprint roll inside Rail Yard crates (with pity + lockpick bonus!)
        var nextPity = state.blueprintPity
        val bpCandidate = when {
            state.weather == WeatherType.RAIN && GameRules.needsBlueprintDrop(state, ItemId.BP_RAINCOAT) -> ItemId.BP_RAINCOAT to (22 + mg.bonusBpChancePct)
            GameRules.needsBlueprintDrop(state, ItemId.BP_FISHING_ROD) -> ItemId.BP_FISHING_ROD to (15 + mg.bonusBpChancePct)
            GameRules.needsBlueprintDrop(state, ItemId.BP_RAINCOAT) -> ItemId.BP_RAINCOAT to (10 + mg.bonusBpChancePct)
            else -> null
        }
        var foundBp: ItemId? = null
        if (bpCandidate != null) {
            val (bpItem, baseChance) = bpCandidate
            val pity = nextPity[bpItem] ?: 0
            val roll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 1031L + spotIndex * 67L + bpItem.rngOrdinal)
            if (roll < (baseChance + pity * 6).coerceAtMost(100)) {
                rolledItems[bpItem] = 1
                nextPity = nextPity - bpItem
                foundBp = bpItem
            } else {
                nextPity = nextPity + (bpItem to (pity + 1))
            }
        }

        val spots = state.yardSpots.toMutableMap()
        spots[spotIndex] = SearchSpotState(
            spotIndex = spotIndex,
            searchedDay = state.day,
            remainingItems = rolledItems,
            cashFound = rolledCash,
            clueRevealed = true
        )

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            cash = state.cash + rolledCash,
            yardSpots = spots,
            blueprintPity = nextPity
        )
        next = advanceTime(next, 15)

        val foundDesc = when {
            rolledCash > 0 && rolledItems.isNotEmpty() ->
                "$$rolledCash + ${rolledItems.entries.joinToString(", ") { "${it.value} ${L10n.itemName(it.key)}" }}"
            rolledCash > 0 -> L10n.t("$$rolledCash Loose Change (added straight to your wallet)", "$$rolledCash uang receh (langsung masuk dompet)")
            rolledItems.isNotEmpty() -> rolledItems.entries.joinToString(", ") { "${it.value} ${L10n.itemName(it.key)}" }
            else -> L10n.t("nothing useful", "tidak ada barang berguna")
        }
        val gradeTag = if (mg.grade == MinigameGrade.PERFECT) " ★ STEALTH PERFECT!" else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = L10n.t(
                "Searched Crate #${spotIndex + 1} (15 min, $cost⚡). Found $foundDesc.$gradeTag",
                "Memeriksa Peti #${spotIndex + 1} (15 mnt, $cost⚡). Dapat $foundDesc.$gradeTag"
            ),
            sfxCue = if (foundBp != null || mg.grade == MinigameGrade.PERFECT) SfxCue.PERFECT else SfxCue.LOOT_PICKUP,
            subtitleCue = if (foundBp != null) L10n.t("Rare Blueprint found!", "Blueprint Langka ditemukan!") else if (mg.grade == MinigameGrade.PERFECT) "PERFECT!" else "Item collected."
        )
    }

    internal fun advanceTime(state: GameState, deltaMinutes: Int, drainHunger: Boolean = true): GameState {
        if (deltaMinutes <= 0) return state
        val startDay = state.day
        val startMin = state.minuteOfDay
        val totalMin = startMin + deltaMinutes
        val daysAdded = totalMin / GameClock.MINUTES_PER_DAY
        val newDay = startDay + daysAdded
        val newMin = totalMin % GameClock.MINUTES_PER_DAY

        // Exact accumulated-remainder metabolism (fixes short-action integer truncation exploit!)
        // 1% Hunger per 18 active minutes; 1% Water per 14 active minutes (20 min during Rain).
        var hungerLoss = 0
        var newHungerRem = state.hungerRemainderMin
        var waterLoss = 0
        var newWaterRem = state.waterRemainderMin
        if (drainHunger) {
            val totalH = state.hungerRemainderMin + deltaMinutes
            val rawH = totalH / 18
            hungerLoss = rawH.coerceAtMost(25)
            newHungerRem = if (rawH >= 25) 0 else totalH % 18

            val waterDivisor = if (state.weather == WeatherType.RAIN) 20 else 14
            val totalW = state.waterRemainderMin + deltaMinutes
            val rawW = totalW / waterDivisor
            waterLoss = rawW.coerceAtMost(25)
            newWaterRem = if (rawW >= 25) 0 else totalW % waterDivisor
        }
        val newWater = (state.water - waterLoss).coerceAtLeast(0)
        val dehydrateDmg = if (drainHunger && deltaMinutes >= 15 && newWater == 0 && state.health > 5) 2 else 0
        var cur = state.copy(
            day = newDay,
            minuteOfDay = newMin,
            hunger = (state.hunger - hungerLoss).coerceAtLeast(0),
            water = newWater,
            hungerRemainderMin = newHungerRem,
            waterRemainderMin = newWaterRem,
            health = (state.health - dehydrateDmg).coerceAtLeast(if (state.health > 0) 1 else 0)
        )

        // Check deadlines on every day from startDay through newDay
        for (d in startDay..newDay) {
            val endMinOnD = if (d < newDay) GameClock.MINUTES_PER_DAY else newMin

            // Cart loan 6:00 PM deadline
            if (cur.cartLoanActiveDay == d && endMinOnD >= 18 * 60) {
                cur = cur.copy(
                    cartLoanActiveDay = null,
                    flags = (cur.flags - "eli.loan.kept") + "eli.loan.overdue"
                )
                cur = resolvePromiseTrustOnce(cur, "eli_cart_overdue_$d", NpcId.ELI, kept = false)
                cur = markPromiseStatus(cur, "eli_cart_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed 6:00 PM deadline for Eli's cart. Borrowing suspended until repaid with 2 Lumber."
                    )
                )
            }

            // Quarry Call 3:00 PM promise timeout
            if (cur.quarryCallPromisedDay == d &&
                "${EventId.QUARRY_CALL.id}_$d" !in cur.completedEventKeys &&
                endMinOnD >= EventId.QUARRY_CALL.closeMinute
            ) {
                cur = cur.copy(
                    quarryCallPromisedDay = null,
                    flags = (cur.flags - "mae.delivery.kept") + "mae.delivery.broken"
                )
                cur = resolvePromiseTrustOnce(cur, "mae_quarry_broken_$d", NpcId.MAE, kept = false)
                cur = markPromiseStatus(cur, "mae_quarry_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed Mae's 3:00 PM Quarry Call ration delivery. Mae returned to Bell's Market."
                    )
                )
            }

            // Market Run 4:00 PM promise timeout
            if (cur.marketRunAcceptedDay == d &&
                "${EventId.MARKET_RUN.id}_$d" !in cur.completedEventKeys &&
                endMinOnD >= EventId.MARKET_RUN.closeMinute
            ) {
                cur = cur.copy(marketRunAcceptedDay = null)
                cur = resolvePromiseTrustOnce(cur, "eli_market_run_broken_$d", NpcId.ELI, kept = false)
                cur = markPromiseStatus(cur, "eli_market_run_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed the 4:00 PM Market Run delivery deadline. Eli's trust dropped."
                    )
                )
            }

            // Dawn rollover when stepping into day d > startDay
            if (d > startDay) {
                cur = applyNewDayRollover(cur, d)
            }
        }
        return cur
    }

    private fun applyNewDayRollover(state: GameState, newDay: Int): GameState {
        val pumpReady = GameRules.isPumpRepaired(state)
        var garden = state.garden

        val reqTicks = GameRules.gardenTicksRequired(state)
        if (garden.hasCrop && newDay > garden.lastGrowthDay) {
            if (garden.growthTicks < reqTicks) {
                if (garden.wateredToday) {
                    // Earned 1 growth tick from previous day's watering; NEVER apply 2 ticks on one day.
                    // If pump is repaired, pump waters at dawn for the next interval.
                    val newTicks = (garden.growthTicks + 1).coerceAtMost(reqTicks)
                    garden = garden.copy(
                        growthTicks = newTicks,
                        lastGrowthDay = newDay,
                        wateredToday = pumpReady && newTicks < reqTicks
                    )
                } else if (pumpReady) {
                    // Was dry yesterday; pump waters at dawn for today's growth interval.
                    garden = garden.copy(
                        lastGrowthDay = newDay,
                        wateredToday = true
                    )
                } else {
                    // Dry plot waits without dying.
                    garden = garden.copy(
                        lastGrowthDay = newDay,
                        wateredToday = false
                    )
                }
            } else {
                garden = garden.copy(lastGrowthDay = newDay, wateredToday = false)
            }
        }

        val newWeather = GameRules.weatherForDay(state.worldSeed, newDay)
        val rainWater = newWeather == WeatherType.RAIN
        if (rainWater && garden.hasCrop && garden.growthTicks < reqTicks && !garden.wateredToday) {
            garden = garden.copy(wateredToday = true)
        }

        // Refresh ordinary yard spots and clear yesterday's unclaimed loot
        val freshSpots = mapOf(
            0 to SearchSpotState(0),
            1 to SearchSpotState(1)
        )

        val cleanedPromises = state.activePromises.filterNot { p ->
            p.id == "june_share_promise" && p.status == PromiseStatus.ACTIVE && p.deadlineDay < newDay
        }

        val snareTriggered = state.snareSetDay in 1 until newDay
        val crabPotTriggered = state.crabPotSetDay in 1 until newDay
        val barrelFilled = state.rainBarrelFilled || (rainWater && FacilityId.RAIN_BARREL in state.facilities)

        var next = state.copy(
            weather = newWeather,
            garden = garden,
            yardSpots = freshSpots,
            boxcarRemainingItems = emptyMap(),
            bestSpotIndex = null,
            activePromises = cleanedPromises,
            snareReady = state.snareReady || snareTriggered,
            crabPotReady = state.crabPotReady || crabPotTriggered,
            rainBarrelFilled = barrelFilled,
            // Clear stale unaccepted day-specific Low Water share flag
            flags = state.flags - "june.share.accept"
        )

        // Log scheduled local event for the new day
        val todaysEvent = EventId.entries.firstOrNull { !it.isCoastEvent && it.isScheduledDay(newDay) }
        if (todaysEvent != null) {
            next = next.copy(
                journalEntries = prependJournal(
                    next,
                    "Day $newDay notice — ${todaysEvent.title}: ${todaysEvent.announcement}"
                )
            )
        }
        if (GameRules.isTrestleOpen(next)) {
            val coastEv = EventId.entries.firstOrNull { it.isCoastEvent && it.isScheduledDay(newDay) }
            if (coastEv != null) {
                next = next.copy(
                    journalEntries = prependJournal(
                        next,
                        "Day $newDay Coast notice — ${coastEv.title}: ${coastEv.announcement}"
                    )
                )
            }
        }
        return next
    }

    private fun consumeFromPackAndStash(
        pack: MutableMap<ItemId, Int>,
        stash: MutableMap<ItemId, Int>,
        item: ItemId,
        maxNeeded: Int
    ): Int {
        if (maxNeeded <= 0) return 0
        var rem = maxNeeded
        val fromPack = minOf(pack[item] ?: 0, rem)
        if (fromPack > 0) {
            removeFromMap(pack, item, fromPack)
            rem -= fromPack
        }
        val fromStash = minOf(stash[item] ?: 0, rem)
        if (fromStash > 0) {
            removeFromMap(stash, item, fromStash)
            rem -= fromStash
        }
        return maxNeeded - rem
    }

    private fun grantHarborCharterIfNeeded(state: GameState): Pair<GameState, String> {
        if ("harbor_charter_earned" in state.flags || GameRules.hasToolAnywhere(state, ItemId.HARBOR_CHARTER)) {
            return state.copy(flags = state.flags + "harbor_charter_earned") to ""
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val placedInPack = if (GameRules.canFitInPack(state, ItemId.HARBOR_CHARTER, 1)) {
            addToMap(newPack, ItemId.HARBOR_CHARTER, 1)
            true
        } else {
            addToMap(newStash, ItemId.HARBOR_CHARTER, 1)
            false
        }
        val next = state.copy(
            pack = newPack,
            stash = newStash,
            flags = state.flags + "harbor_charter_earned"
        )
        val note = if (placedInPack) {
            L10n.t(" ★ Earned Harbor Charter (High-Roller & $4 Barge unlocked)!", " ★ Mendapat Piagam Pelabuhan (High-Roller & Tongkang $4 terbuka)!")
        } else {
            L10n.t(" ★ Earned Harbor Charter (sent to Garage Stash)!", " ★ Mendapat Piagam Pelabuhan (dikirim ke Gudang Garasi)!")
        }
        return next to note
    }

    private fun addCivicXp(state: GameState, deltaXp: Int): Pair<GameState, String> {
        if (deltaXp <= 0) return state to ""
        val newCivicXp = state.civicXp + deltaXp
        val newRank = maxOf(state.civicRank, GameRules.civicRankForXp(newCivicXp))
        var next = state.copy(civicXp = newCivicXp, civicRank = newRank)
        var note = ""
        if (newRank > state.civicRank) {
            note += L10n.t(" Civic Rank Lv.$newRank!", " Peringkat Sipil Lv.$newRank!")
        }
        if (newRank >= 2 && "harbor_charter_earned" !in next.flags) {
            val (withCharter, charterNote) = grantHarborCharterIfNeeded(next)
            next = withCharter
            note += charterNote
        }
        return next to note
    }

    private fun awardXpOnce(state: GameState, awardId: String, amount: Int): Triple<GameState, Int, Boolean> {
        if (awardId in state.awardedXpIds || amount <= 0) {
            return Triple(state, 0, false)
        }
        val effectiveAmount = if (GameRules.isGoodSpirits(state)) {
            (amount * 110 + 50) / 100
        } else {
            amount
        }
        val newXp = state.xp + effectiveAmount
        val targetLevel = GameRules.levelForXp(newXp)
        val gainedLevels = (targetLevel - state.level).coerceAtLeast(0)
        val next = state.copy(
            xp = newXp,
            level = targetLevel,
            cp = state.cp + gainedLevels,
            awardedXpIds = state.awardedXpIds + awardId
        )
        return Triple(next, effectiveAmount, gainedLevels > 0)
    }

    private fun resolvePromiseTrustOnce(state: GameState, promiseId: String, npc: NpcId, kept: Boolean): GameState {
        var cur = markPromiseStatus(state, promiseId, if (kept) PromiseStatus.KEPT else PromiseStatus.BROKEN)
        if (promiseId in cur.resolvedPromiseIds) return cur
        val oldTrust = cur.npcTrust[npc] ?: 0
        val delta = if (kept) 1 else -1
        val newTrust = (oldTrust + delta).coerceIn(GameState.MIN_TRUST, GameState.MAX_TRUST)
        val trustMap = cur.npcTrust.toMutableMap().apply { put(npc, newTrust) }
        return cur.copy(
            npcTrust = trustMap,
            resolvedPromiseIds = cur.resolvedPromiseIds + promiseId
        )
    }

    private fun upsertPromise(list: List<ActivePromise>, promise: ActivePromise): List<ActivePromise> {
        val filtered = list.filterNot { it.id == promise.id }
        return listOf(promise) + filtered
    }

    private fun markPromiseStatus(state: GameState, promiseId: String, status: PromiseStatus): GameState {
        val updated = state.activePromises.map { p ->
            if (p.id == promiseId && p.status == PromiseStatus.ACTIVE) p.copy(status = status) else p
        }
        return state.copy(activePromises = updated)
    }

    private fun prependJournal(state: GameState, text: String): List<String> {
        val entry = "${GameClock.formatDayTime(state.day, state.minuteOfDay)} — $text"
        return (listOf(entry) + state.journalEntries).take(60)
    }

    private fun nextScheduledEventSummary(state: GameState): String {
        val coastOpen = GameRules.isTrestleOpen(state)
        val todayEv = EventId.entries.firstOrNull { (!it.isCoastEvent || coastOpen) && it.isScheduledDay(state.day) }
        return if (todayEv != null && state.minuteOfDay < todayEv.openMinute) {
            "${todayEv.title} starts at ${GameClock.formatTime12h(todayEv.openMinute)}."
        } else {
            val tomorrowEv = EventId.entries.firstOrNull { (!it.isCoastEvent || coastOpen) && it.isScheduledDay(state.day + 1) }
            if (tomorrowEv != null) "Tomorrow: ${tomorrowEv.title} at ${tomorrowEv.location.displayName}."
            else "Check Bell's Market board for local orders."
        }
    }

    private fun addToMap(map: MutableMap<ItemId, Int>, item: ItemId, qty: Int) {
        if (qty <= 0) return
        map[item] = (map[item] ?: 0) + qty
    }

    private fun removeFromMap(map: MutableMap<ItemId, Int>, item: ItemId, qty: Int) {
        val current = map[item] ?: 0
        val left = current - qty
        if (left <= 0) map.remove(item) else map[item] = left
    }

    private fun fail(state: GameState, reason: String): ActionOutcome =
        ActionOutcome(state = state, success = false, message = reason, sfxCue = SfxCue.WARNING)
}
