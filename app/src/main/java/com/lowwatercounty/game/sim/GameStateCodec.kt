package com.lowwatercounty.game.sim

import org.json.JSONArray
import org.json.JSONObject

object GameStateCodec {
    fun encode(state: GameState): String {
        val obj = JSONObject()
        obj.put("schemaVersion", state.schemaVersion)
        obj.put("lastActionId", state.lastActionId)
        obj.put("day", state.day)
        obj.put("minuteOfDay", state.minuteOfDay)
        obj.put("location", state.location.id)
        obj.put("visitedLocations", JSONArray(state.visitedLocations.map { it.id }))
        obj.put("health", state.health)
        obj.put("stamina", state.stamina)
        obj.put("hunger", state.hunger)
        obj.put("water", state.water)
        obj.put("hungerRemainderMin", state.hungerRemainderMin)
        obj.put("waterRemainderMin", state.waterRemainderMin)
        obj.put("weather", state.weather.id)
        obj.put("cash", state.cash)
        obj.put("xp", state.xp)
        obj.put("level", state.level)
        obj.put("cp", state.cp)

        obj.put("skills", JSONObject().apply {
            state.skills.forEach { (k, v) -> put(k.id, v) }
        })
        obj.put("pack", encodeItemMap(state.pack))
        obj.put("stash", encodeItemMap(state.stash))
        obj.put("questStash", JSONArray(state.questStash.map { it.id }))
        obj.put("craftedTools", JSONArray(state.craftedTools.map { it.id }))
        obj.put("unlockedBlueprints", JSONArray(state.unlockedBlueprints.map { it.id }))
        obj.put("blueprintPity", encodeItemMap(state.blueprintPity))
        obj.put("facilities", JSONArray(state.facilities.map { it.id }))
        obj.put("facilityLevels", JSONObject().apply {
            state.facilityLevels.forEach { (k, v) -> if (v > 0) put(k.id, v) }
        })
        obj.put("equippedBackpack", state.equippedBackpack.id)
        state.equippedRide?.let { obj.put("equippedRide", it.id) }
        state.equippedHand?.let { obj.put("equippedHand", it.id) }
        state.equippedBody?.let { obj.put("equippedBody", it.id) }

        obj.put("garden", JSONObject().apply {
            put("hasCrop", state.garden.hasCrop)
            put("growthTicks", state.garden.growthTicks)
            put("wateredToday", state.garden.wateredToday)
            put("lastGrowthDay", state.garden.lastGrowthDay)
            put("plantedDay", state.garden.plantedDay)
        })
        obj.put("harvestCount", state.harvestCount)
        obj.put("footbridgeLumber", state.footbridgeLumber)
        obj.put("footbridgeStone", state.footbridgeStone)
        obj.put("footbridgeScrap", state.footbridgeScrap)
        obj.put("footbridgeCash", state.footbridgeCash)

        // Chapter 2 persistence
        obj.put("damFuse", state.damFuse)
        obj.put("damCopper", state.damCopper)
        obj.put("damBattery", state.damBattery)
        obj.put("damIronBar", state.damIronBar)
        obj.put("damScrap", state.damScrap)
        obj.put("damCash", state.damCash)
        obj.put("snareSetDay", state.snareSetDay)
        obj.put("snareReady", state.snareReady)
        obj.put("rainBarrelFilled", state.rainBarrelFilled)
        obj.put("rainBarrelUsedDay", state.rainBarrelUsedDay)
        obj.put("woodsForagedDay", state.woodsForagedDay)
        obj.put("woodsForageCount", state.woodsForageCount)
        obj.put("damSalvagedDay", state.damSalvagedDay)
        obj.put("damSalvageCount", state.damSalvageCount)
        obj.put("fishedDay", state.fishedDay)
        obj.put("fishCountToday", state.fishCountToday)
        obj.put("huntedDay", state.huntedDay)
        obj.put("huntsToday", state.huntsToday)
        obj.put("dailyJobCompletedDay", state.dailyJobCompletedDay)
        obj.put("dailyJobsCompletedCount", state.dailyJobsCompletedCount)
        obj.put("silasQuestStage", state.silasQuestStage)

        obj.put("restedCharges", state.restedCharges)
        obj.put("wellFedUntilAbsMin", state.wellFedUntilAbsMin)
        obj.put("hydratedUntilAbsMin", state.hydratedUntilAbsMin)
        obj.put("soakedUntilAbsMin", state.soakedUntilAbsMin)
        obj.put("bruised", state.bruised)

        obj.put("npcTrust", JSONObject().apply {
            state.npcTrust.forEach { (k, v) -> put(k.id, v) }
        })
        obj.put("flags", JSONArray(state.flags.sorted()))
        if (state.cartLoanActiveDay != null) obj.put("cartLoanActiveDay", state.cartLoanActiveDay)
        if (state.cartLoanUsedDay != null) obj.put("cartLoanUsedDay", state.cartLoanUsedDay)

        obj.put("activePromises", JSONArray().apply {
            state.activePromises.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("npcId", p.npcId.id)
                    put("title", p.title)
                    put("terms", p.terms)
                    put("deadlineDay", p.deadlineDay)
                    put("deadlineMinute", p.deadlineMinute)
                    put("destination", p.destination.id)
                    put("status", p.status.name)
                })
            }
        })
        obj.put("resolvedPromiseIds", JSONArray(state.resolvedPromiseIds.sorted()))
        obj.put("awardedXpIds", JSONArray(state.awardedXpIds.sorted()))
        obj.put("dismissedHints", JSONArray(state.dismissedHints.map { it.id }.sorted()))
        obj.put("worldSeed", state.worldSeed)

        obj.put("yardSpots", JSONObject().apply {
            state.yardSpots.forEach { (idx, spot) ->
                put(idx.toString(), JSONObject().apply {
                    put("spotIndex", spot.spotIndex)
                    put("searchedDay", spot.searchedDay)
                    put("remainingItems", encodeItemMap(spot.remainingItems))
                    put("cashFound", spot.cashFound)
                    put("clueRevealed", spot.clueRevealed)
                })
            }
        })
        obj.put("boxcarSearchedDay", state.boxcarSearchedDay)
        obj.put("boxcarRemainingItems", encodeItemMap(state.boxcarRemainingItems))
        obj.put("contestedCheckedDay", state.contestedCheckedDay)
        obj.put("bestSpotRevealedDay", state.bestSpotRevealedDay)
        if (state.bestSpotIndex != null) obj.put("bestSpotIndex", state.bestSpotIndex)

        state.pendingConflict?.let { c ->
            obj.put("pendingConflict", JSONObject().apply {
                put("spotIndex", c.spotIndex)
                put("braced", c.braced)
                put("talkTried", c.talkTried)
                put("rationOfferAvailable", c.rationOfferAvailable)
                put("exchanges", c.exchanges)
            })
        }
        obj.put("pendingShareDecision", state.pendingShareDecision)
        state.pendingShareItem?.let { obj.put("pendingShareItem", it.id) }

        obj.put("journalEntries", JSONArray(state.journalEntries))
        obj.put("supplyOrder", JSONObject().apply {
            put("claimedGarageSign", state.supplyOrder.claimedGarageSign)
            put("claimedResidentStory", state.supplyOrder.claimedResidentStory)
            put("completedCount", state.supplyOrder.completedCount)
        })
        obj.put("completedEventKeys", JSONArray(state.completedEventKeys.sorted()))
        if (state.marketRunAcceptedDay != null) obj.put("marketRunAcceptedDay", state.marketRunAcceptedDay)
        if (state.quarryCallPromisedDay != null) obj.put("quarryCallPromisedDay", state.quarryCallPromisedDay)
        obj.put("lastSeenAppVersionCode", state.lastSeenAppVersionCode)

        // Map 2: Tidewater Coast persistence
        obj.put("trestleLumber", state.trestleLumber)
        obj.put("trestleIronBar", state.trestleIronBar)
        obj.put("trestleScrap", state.trestleScrap)
        obj.put("trestleCash", state.trestleCash)
        obj.put("beaconLens", state.beaconLens)
        obj.put("beaconBrass", state.beaconBrass)
        obj.put("beaconGlass", state.beaconGlass)
        obj.put("beaconBattery", state.beaconBattery)
        obj.put("beaconSailcloth", state.beaconSailcloth)
        obj.put("beaconCash", state.beaconCash)
        obj.put("civicXp", state.civicXp)
        obj.put("civicRank", state.civicRank)
        obj.put("civicContractDoneDay", state.civicContractDoneDay)
        obj.put("civicContractsCompletedCount", state.civicContractsCompletedCount)
        obj.put("crabPotSetDay", state.crabPotSetDay)
        obj.put("crabPotReady", state.crabPotReady)
        obj.put("saltRackCollectedDay", state.saltRackCollectedDay)
        obj.put("clamDigDay", state.clamDigDay)
        obj.put("clamDigsToday", state.clamDigsToday)
        obj.put("saltHarvestDay", state.saltHarvestDay)
        obj.put("saltHarvestsToday", state.saltHarvestsToday)
        obj.put("wreckSalvageWindowKey", state.wreckSalvageWindowKey)
        obj.put("wreckSalvagesInWindow", state.wreckSalvagesInWindow)
        obj.put("casinoRoundsDay", state.casinoRoundsDay)
        obj.put("casinoRoundsToday", state.casinoRoundsToday)
        obj.put("goodSpiritsUntilAbsMin", state.goodSpiritsUntilAbsMin)
        state.tideOverride?.let { obj.put("tideOverride", it.id) }

        return obj.toString()
    }

    fun decode(json: String): GameState {
        val obj = JSONObject(json)
        val skillsObj = obj.getJSONObject("skills")
        val skills = SkillId.entries.associateWith { skillsObj.optInt(it.id, 1) }

        val trustObj = obj.getJSONObject("npcTrust")
        val npcTrust = NpcId.entries.associateWith { trustObj.optInt(it.id, 0) }

        val gardenObj = obj.getJSONObject("garden")
        val garden = GardenPlotState(
            hasCrop = gardenObj.optBoolean("hasCrop", false),
            growthTicks = gardenObj.optInt("growthTicks", 0),
            wateredToday = gardenObj.optBoolean("wateredToday", false),
            lastGrowthDay = gardenObj.optInt("lastGrowthDay", 0),
            plantedDay = gardenObj.optInt("plantedDay", 0)
        )

        val promisesArr = obj.optJSONArray("activePromises") ?: JSONArray()
        val promises = buildList {
            for (i in 0 until promisesArr.length()) {
                val p = promisesArr.getJSONObject(i)
                add(
                    ActivePromise(
                        id = p.getString("id"),
                        npcId = NpcId.fromId(p.getString("npcId")),
                        title = p.getString("title"),
                        terms = p.getString("terms"),
                        deadlineDay = p.getInt("deadlineDay"),
                        deadlineMinute = p.getInt("deadlineMinute"),
                        destination = LocationId.fromId(p.getString("destination")),
                        status = PromiseStatus.valueOf(p.optString("status", PromiseStatus.ACTIVE.name))
                    )
                )
            }
        }

        val yardSpotsObj = obj.optJSONObject("yardSpots")
        val yardSpots = mutableMapOf<Int, SearchSpotState>()
        if (yardSpotsObj != null) {
            val keys = yardSpotsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val s = yardSpotsObj.getJSONObject(k)
                val idx = s.optInt("spotIndex", k.toInt())
                yardSpots[idx] = SearchSpotState(
                    spotIndex = idx,
                    searchedDay = s.optInt("searchedDay", 0),
                    remainingItems = decodeItemMap(s.optJSONObject("remainingItems"), "yardSpots[$idx].remainingItems"),
                    cashFound = s.optInt("cashFound", 0),
                    clueRevealed = s.optBoolean("clueRevealed", false)
                )
            }
        }
        if (0 !in yardSpots) yardSpots[0] = SearchSpotState(0)
        if (1 !in yardSpots) yardSpots[1] = SearchSpotState(1)

        val conflictObj = obj.optJSONObject("pendingConflict")
        val pendingConflict = conflictObj?.let {
            ContestedCrateState(
                spotIndex = it.getInt("spotIndex"),
                braced = it.optBoolean("braced", false),
                talkTried = it.optBoolean("talkTried", false),
                rationOfferAvailable = it.optBoolean("rationOfferAvailable", false),
                exchanges = it.optInt("exchanges", 0)
            )
        }

        val supplyObj = obj.optJSONObject("supplyOrder")
        val supplyOrder = SupplyOrderState(
            claimedGarageSign = supplyObj?.optBoolean("claimedGarageSign", false) ?: false,
            claimedResidentStory = supplyObj?.optBoolean("claimedResidentStory", false) ?: false,
            completedCount = supplyObj?.optInt("completedCount", 0) ?: 0
        )

        return GameState(
            schemaVersion = obj.optInt("schemaVersion", GameState.CURRENT_SCHEMA_VERSION),
            lastActionId = obj.optLong("lastActionId", 0L),
            day = obj.getInt("day"),
            minuteOfDay = obj.getInt("minuteOfDay"),
            location = LocationId.fromId(obj.getString("location")),
            visitedLocations = decodeStringSet(obj.optJSONArray("visitedLocations")).map { LocationId.fromId(it) }.toSet(),
            health = obj.getInt("health"),
            stamina = obj.getInt("stamina"),
            hunger = obj.optInt("hunger", GameState.MAX_HUNGER).coerceIn(0, GameState.MAX_HUNGER),
            water = obj.optInt("water", GameState.MAX_WATER).coerceIn(0, GameState.MAX_WATER),
            hungerRemainderMin = obj.optInt("hungerRemainderMin", 0).coerceAtLeast(0),
            waterRemainderMin = obj.optInt("waterRemainderMin", 0).coerceAtLeast(0),
            weather = WeatherType.fromId(obj.optString("weather", WeatherType.CLEAR.id)),
            cash = obj.getInt("cash"),
            xp = obj.getInt("xp"),
            level = obj.getInt("level"),
            cp = obj.getInt("cp"),
            skills = skills,
            pack = decodeItemMap(obj.optJSONObject("pack"), "pack"),
            stash = decodeItemMap(obj.optJSONObject("stash"), "stash"),
            questStash = decodeItemSet(obj.optJSONArray("questStash"), "questStash"),
            craftedTools = decodeItemSet(obj.optJSONArray("craftedTools"), "craftedTools"),
            unlockedBlueprints = (
                decodeItemSet(obj.optJSONArray("unlockedBlueprints"), "unlockedBlueprints") +
                    decodeItemSet(obj.optJSONArray("craftedTools"), "craftedTools")
                ).toSet(),
            blueprintPity = decodeItemMap(obj.optJSONObject("blueprintPity"), "blueprintPity"),
            facilities = decodeStringSet(obj.optJSONArray("facilities")).map { FacilityId.fromId(it) }.toSet(),
            facilityLevels = decodeFacilityLevels(obj.optJSONObject("facilityLevels")),
            equippedBackpack = decodeOptionalItemField(obj, "equippedBackpack") ?: ItemId.CANVAS_DAYPACK,
            equippedRide = decodeOptionalItemField(obj, "equippedRide"),
            equippedHand = decodeOptionalItemField(obj, "equippedHand"),
            equippedBody = decodeOptionalItemField(obj, "equippedBody"),
            garden = garden,
            harvestCount = obj.optInt("harvestCount", 0),
            footbridgeLumber = obj.optInt("footbridgeLumber", 0),
            footbridgeStone = obj.optInt("footbridgeStone", 0),
            footbridgeScrap = obj.optInt("footbridgeScrap", 0),
            footbridgeCash = obj.optInt("footbridgeCash", 0),
            damFuse = obj.optInt("damFuse", 0),
            damCopper = obj.optInt("damCopper", 0),
            damBattery = obj.optInt("damBattery", 0),
            damIronBar = obj.optInt("damIronBar", 0),
            damScrap = obj.optInt("damScrap", 0),
            damCash = obj.optInt("damCash", 0),
            snareSetDay = obj.optInt("snareSetDay", 0),
            snareReady = obj.optBoolean("snareReady", false),
            rainBarrelFilled = obj.optBoolean("rainBarrelFilled", false),
            rainBarrelUsedDay = obj.optInt("rainBarrelUsedDay", 0),
            woodsForagedDay = obj.optInt("woodsForagedDay", 0),
            woodsForageCount = obj.optInt("woodsForageCount", 0),
            damSalvagedDay = obj.optInt("damSalvagedDay", 0),
            damSalvageCount = obj.optInt("damSalvageCount", 0),
            fishedDay = obj.optInt("fishedDay", 0),
            fishCountToday = obj.optInt("fishCountToday", 0),
            huntedDay = obj.optInt("huntedDay", 0),
            huntsToday = obj.optInt("huntsToday", 0),
            dailyJobCompletedDay = obj.optInt("dailyJobCompletedDay", 0),
            dailyJobsCompletedCount = obj.optInt("dailyJobsCompletedCount", 0),
            silasQuestStage = obj.optInt("silasQuestStage", 0),
            restedCharges = obj.optInt("restedCharges", 0),
            wellFedUntilAbsMin = obj.optInt("wellFedUntilAbsMin", 0),
            hydratedUntilAbsMin = obj.optInt("hydratedUntilAbsMin", 0),
            soakedUntilAbsMin = obj.optInt("soakedUntilAbsMin", 0),
            bruised = obj.optBoolean("bruised", false),
            npcTrust = npcTrust,
            flags = decodeStringSet(obj.optJSONArray("flags")),
            cartLoanActiveDay = if (obj.has("cartLoanActiveDay") && !obj.isNull("cartLoanActiveDay")) obj.getInt("cartLoanActiveDay") else null,
            cartLoanUsedDay = if (obj.has("cartLoanUsedDay") && !obj.isNull("cartLoanUsedDay")) obj.getInt("cartLoanUsedDay") else null,
            activePromises = promises,
            resolvedPromiseIds = decodeStringSet(obj.optJSONArray("resolvedPromiseIds")),
            awardedXpIds = decodeStringSet(obj.optJSONArray("awardedXpIds")),
            dismissedHints = decodeStringSet(obj.optJSONArray("dismissedHints")).map { HintId.fromId(it) }.toSet(),
            worldSeed = obj.optLong("worldSeed", 20261210L),
            yardSpots = yardSpots,
            boxcarSearchedDay = obj.optInt("boxcarSearchedDay", 0),
            boxcarRemainingItems = decodeItemMap(obj.optJSONObject("boxcarRemainingItems"), "boxcarRemainingItems"),
            contestedCheckedDay = obj.optInt("contestedCheckedDay", 0),
            bestSpotRevealedDay = obj.optInt("bestSpotRevealedDay", 0),
            bestSpotIndex = if (obj.has("bestSpotIndex") && !obj.isNull("bestSpotIndex")) obj.getInt("bestSpotIndex") else null,
            pendingConflict = pendingConflict,
            pendingShareDecision = obj.optBoolean("pendingShareDecision", false),
            pendingShareItem = decodeOptionalItemField(obj, "pendingShareItem"),
            journalEntries = decodeStringList(obj.optJSONArray("journalEntries")),
            supplyOrder = supplyOrder,
            completedEventKeys = decodeStringSet(obj.optJSONArray("completedEventKeys")),
            marketRunAcceptedDay = if (obj.has("marketRunAcceptedDay") && !obj.isNull("marketRunAcceptedDay")) obj.getInt("marketRunAcceptedDay") else null,
            quarryCallPromisedDay = if (obj.has("quarryCallPromisedDay") && !obj.isNull("quarryCallPromisedDay")) obj.getInt("quarryCallPromisedDay") else null,
            lastSeenAppVersionCode = obj.optInt("lastSeenAppVersionCode", 0),
            trestleLumber = obj.optInt("trestleLumber", 0),
            trestleIronBar = obj.optInt("trestleIronBar", 0),
            trestleScrap = obj.optInt("trestleScrap", 0),
            trestleCash = obj.optInt("trestleCash", 0),
            beaconLens = obj.optInt("beaconLens", 0),
            beaconBrass = obj.optInt("beaconBrass", 0),
            beaconGlass = obj.optInt("beaconGlass", 0),
            beaconBattery = obj.optInt("beaconBattery", 0),
            beaconSailcloth = obj.optInt("beaconSailcloth", 0),
            beaconCash = obj.optInt("beaconCash", 0),
            civicXp = obj.optInt("civicXp", 0),
            civicRank = obj.optInt("civicRank", 1),
            civicContractDoneDay = obj.optInt("civicContractDoneDay", 0),
            civicContractsCompletedCount = obj.optInt("civicContractsCompletedCount", 0),
            crabPotSetDay = obj.optInt("crabPotSetDay", 0),
            crabPotReady = obj.optBoolean("crabPotReady", false),
            saltRackCollectedDay = obj.optInt("saltRackCollectedDay", 0),
            clamDigDay = obj.optInt("clamDigDay", 0),
            clamDigsToday = obj.optInt("clamDigsToday", 0),
            saltHarvestDay = obj.optInt("saltHarvestDay", 0),
            saltHarvestsToday = obj.optInt("saltHarvestsToday", 0),
            wreckSalvageWindowKey = obj.optString("wreckSalvageWindowKey", ""),
            wreckSalvagesInWindow = obj.optInt("wreckSalvagesInWindow", 0),
            casinoRoundsDay = obj.optInt("casinoRoundsDay", 0),
            casinoRoundsToday = obj.optInt("casinoRoundsToday", 0),
            goodSpiritsUntilAbsMin = obj.optInt("goodSpiritsUntilAbsMin", 0),
            tideOverride = if (obj.has("tideOverride") && !obj.isNull("tideOverride")) {
                TideState.fromId(obj.optString("tideOverride", ""))
            } else {
                null
            }
        )
    }

    private fun encodeItemMap(map: Map<ItemId, Int>): JSONObject = JSONObject().apply {
        map.forEach { (item, qty) -> if (qty > 0) put(item.id, qty) }
    }

    private fun decodeOptionalItemField(obj: JSONObject, fieldName: String): ItemId? {
        if (!obj.has(fieldName) || obj.isNull(fieldName)) return null
        val rawId = obj.getString(fieldName)
        if (rawId.isBlank()) {
            throw IllegalArgumentException("Blank item ID in save field '$fieldName'")
        }
        return try {
            ItemId.fromId(rawId)
        } catch (e: Exception) {
            throw IllegalArgumentException("Unknown item ID '$rawId' in save field '$fieldName'", e)
        }
    }

    private fun decodeItemSet(arr: JSONArray?, fieldName: String): Set<ItemId> {
        if (arr == null) return emptySet()
        val set = linkedSetOf<ItemId>()
        for (i in 0 until arr.length()) {
            val rawId = arr.getString(i)
            try {
                set.add(ItemId.fromId(rawId))
            } catch (e: Exception) {
                throw IllegalArgumentException("Unknown item ID '$rawId' in save field '$fieldName[$i]'", e)
            }
        }
        return set
    }

    private fun decodeFacilityLevels(obj: JSONObject?): Map<FacilityId, Int> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<FacilityId, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lv = obj.optInt(key, 0)
            if (lv > 0) {
                val fac = try {
                    FacilityId.fromId(key)
                } catch (e: Exception) {
                    throw IllegalArgumentException("Unknown facility ID '$key' in save field 'facilityLevels'", e)
                }
                result[fac] = lv
            }
        }
        return result
    }

    private fun decodeItemMap(obj: JSONObject?, fieldName: String): Map<ItemId, Int> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<ItemId, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val qty = obj.optInt(key, 0)
            if (qty > 0) {
                val item = try {
                    ItemId.fromId(key)
                } catch (e: Exception) {
                    throw IllegalArgumentException("Unknown item ID '$key' in save field '$fieldName'", e)
                }
                result[item] = qty
            }
        }
        return result
    }

    private fun decodeStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = linkedSetOf<String>()
        for (i in 0 until arr.length()) {
            set.add(arr.getString(i))
        }
        return set
    }

    private fun decodeStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.getString(i))
        }
        return list
    }
}
