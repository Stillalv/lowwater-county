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
        RouteEdge("quarry_dam", LocationId.QUARRY, LocationId.DAM, 20, requiresBridge = false)
    )

    fun availableEdges(bridgeOpen: Boolean): List<RouteEdge> =
        allEdges.filter { !it.requiresBridge || bridgeOpen }

    fun findShortestRoute(
        from: LocationId,
        to: LocationId,
        bridgeOpen: Boolean,
        wellFed: Boolean,
        pickupRestored: Boolean = false
    ): RoutePlan {
        if (from == to) {
            return RoutePlan(listOf(from), emptyList(), 0, 0, false, null)
        }
        val edges = availableEdges(bridgeOpen)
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
        val rawMinutes = pathEdges.sumOf { it.minutes }
        val totalMinutes = if (pickupRestored) ((rawMinutes * 60 + 50) / 100).coerceAtLeast(5) else rawMinutes
        val totalStamina = pathEdges.size * staminaPerEdge
        val usesBridge = pathEdges.any { it.requiresBridge }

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
            alternateNote = alternateNote
        )
    }
}
