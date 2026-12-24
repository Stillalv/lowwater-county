package com.lowwatercounty.game.sim

object CountyGraph {
    val allEdges: List<RouteEdge> = listOf(
        // Chapter 1 routes (preserved exact timings)
        RouteEdge("garage_market", LocationId.GARAGE, LocationId.MARKET, 15, requiresBridge = false),
        RouteEdge("market_quarry", LocationId.MARKET, LocationId.QUARRY, 25, requiresBridge = false),
        RouteEdge("garage_rail_yard", LocationId.GARAGE, LocationId.RAIL_YARD, 40, requiresBridge = false),
        RouteEdge("quarry_rail_yard", LocationId.QUARRY, LocationId.RAIL_YARD, 30, requiresBridge = false),
        RouteEdge("footbridge", LocationId.MARKET, LocationId.RAIL_YARD, 15, requiresBridge = true),
        // Chapter 2 Valley Expansion routes (matching data/map_v2.json)
        RouteEdge("garage_woods", LocationId.GARAGE, LocationId.WOODS, 20, requiresBridge = false),
        RouteEdge("market_woods", LocationId.MARKET, LocationId.WOODS, 20, requiresBridge = false),
        RouteEdge("market_dam", LocationId.MARKET, LocationId.DAM, 25, requiresBridge = false),
        RouteEdge("quarry_dam", LocationId.QUARRY, LocationId.DAM, 20, requiresBridge = false),
        // Cross-region South Rail Trestle link (Lowwater Valley <-> Tidewater Coast)
        RouteEdge("rail_yard_south_portal", LocationId.RAIL_YARD, LocationId.TOWN_HALL, 25, requiresTrestle = true),
        // Map 2 Tidewater Coast routes (matching data/map_coast.json)
        RouteEdge("town_hall_harbor_lounge", LocationId.TOWN_HALL, LocationId.HARBOR_LOUNGE, 15),
        RouteEdge("town_hall_tidewater_wharf", LocationId.TOWN_HALL, LocationId.TIDEWATER_WHARF, 15),
        RouteEdge("harbor_lounge_tidewater_wharf", LocationId.HARBOR_LOUNGE, LocationId.TIDEWATER_WHARF, 15),
        RouteEdge("harbor_lounge_saltmarsh_flats", LocationId.HARBOR_LOUNGE, LocationId.SALTMARSH_FLATS, 20),
        RouteEdge("tidewater_wharf_barnacle_cove", LocationId.TIDEWATER_WHARF, LocationId.BARNACLE_COVE, 20),
        RouteEdge("saltmarsh_flats_cape_beacon", LocationId.SALTMARSH_FLATS, LocationId.CAPE_BEACON, 25),
        RouteEdge("barnacle_cove_cape_beacon", LocationId.BARNACLE_COVE, LocationId.CAPE_BEACON, 20),
        RouteEdge("harbor_ferry", LocationId.TIDEWATER_WHARF, LocationId.CAPE_BEACON, 10, requiresFerry = true)
    )

    fun availableEdges(
        bridgeOpen: Boolean,
        trestleOpen: Boolean = false,
        ferryOpen: Boolean = false
    ): List<RouteEdge> =
        allEdges.filter {
            (!it.requiresBridge || bridgeOpen) &&
                (!it.requiresTrestle || trestleOpen) &&
                (!it.requiresFerry || ferryOpen)
        }

    fun findShortestRoute(
        from: LocationId,
        to: LocationId,
        bridgeOpen: Boolean,
        wellFed: Boolean,
        pickupRestored: Boolean = false,
        trestleOpen: Boolean = false,
        ferryOpen: Boolean = false,
        motorSkiffEquipped: Boolean = false
    ): RoutePlan {
        if (from == to) {
            return RoutePlan(listOf(from), emptyList(), 0, 0, false, null)
        }
        val edges = availableEdges(bridgeOpen, trestleOpen, ferryOpen)
        val dist = mutableMapOf<LocationId, Int>().withDefault { Int.MAX_VALUE }
        val prevNode = mutableMapOf<LocationId, LocationId>()
        val prevEdge = mutableMapOf<LocationId, RouteEdge>()
        val unvisited = LocationId.entries.toMutableSet()
        dist[from] = 0

        while (unvisited.isNotEmpty()) {
            val current = unvisited.minByOrNull { dist.getValue(it) } ?: break
            val curDist = dist.getValue(current)
            if (curDist == Int.MAX_VALUE) break
            unvisited.remove(current)
            if (current == to) break

            for (edge in edges) {
                val next = when {
                    edge.from == current -> edge.to
                    edge.to == current -> edge.from
                    else -> null
                } ?: continue
                if (next !in unvisited) continue
                val alt = curDist + edge.minutes
                if (alt < dist.getValue(next)) {
                    dist[next] = alt
                    prevNode[next] = current
                    prevEdge[next] = edge
                }
            }
        }

        if (dist.getValue(to) == Int.MAX_VALUE) {
            return RoutePlan(
                nodes = listOf(from, to),
                edges = emptyList(),
                totalMinutes = 0,
                totalStamina = 0,
                usesBridge = false,
                alternateNote = L10n.t(
                    "South Rail Trestle is closed. Rebuild it at Lowwater Rail Yard first.",
                    "Jembatan Rel Selatan masih tutup. Bangun dulu di Lowwater Rail Yard."
                ),
                crossesRegion = from.region != to.region,
                usesFerry = false,
                unreachable = true
            )
        }

        val pathNodes = mutableListOf<LocationId>()
        val pathEdges = mutableListOf<RouteEdge>()
        var cursor: LocationId? = to
        while (cursor != null && cursor != from) {
            pathNodes.add(cursor)
            val edge = prevEdge[cursor] ?: break
            pathEdges.add(edge)
            cursor = prevNode[cursor]
        }
        pathNodes.add(from)
        pathNodes.reverse()
        pathEdges.reverse()

        val staminaPerEdge = (4 - (if (wellFed) 1 else 0) - (if (pickupRestored) 1 else 0)).coerceAtLeast(1)
        val discountedMinutes = pathEdges.sumOf { edge ->
            val isCoastEdge = edge.from.region == RegionId.COAST && edge.to.region == RegionId.COAST
            val pct = if (isCoastEdge) {
                minOf(
                    if (motorSkiffEquipped) 65 else 100,
                    if (pickupRestored) 60 else 100
                )
            } else {
                if (pickupRestored) 60 else 100
            }
            if (pct == 100) edge.minutes else (edge.minutes * pct + 50) / 100
        }
        val totalMinutes = if (pathEdges.isEmpty()) 0 else discountedMinutes.coerceAtLeast(5)
        val totalStamina = pathEdges.size * staminaPerEdge
        val usesBridge = pathEdges.any { it.requiresBridge }
        val usesFerry = pathEdges.any { it.requiresFerry }
        val crossesRegion = from.region != to.region

        val alternateNote = if (
            !bridgeOpen &&
            ((from == LocationId.MARKET && to == LocationId.RAIL_YARD) ||
                (from == LocationId.RAIL_YARD && to == LocationId.MARKET))
        ) {
            L10n.t(
                "Footbridge closed. Alternate route: ${pathNodes.joinToString(" → ") { L10n.locationName(it) }} ($totalMinutes min).",
                "Jembatan tertutup. Rute memutar: ${pathNodes.joinToString(" → ") { L10n.locationName(it) }} ($totalMinutes mnt)."
            )
        } else {
            null
        }

        return RoutePlan(
            nodes = pathNodes,
            edges = pathEdges,
            totalMinutes = totalMinutes,
            totalStamina = totalStamina,
            usesBridge = usesBridge,
            alternateNote = alternateNote,
            crossesRegion = crossesRegion,
            usesFerry = usesFerry,
            unreachable = false
        )
    }
}
