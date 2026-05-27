package com.subwaybell.core.data.repository

import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.TransferRelation

class RoutePresetConnectionValidator {
    fun validate(
        draft: RoutePresetDraft,
        lines: List<Line>,
        transferRelations: List<TransferRelation>,
    ): List<String> = buildList {
        val name = draft.name.trim()
        if (name.isBlank()) {
            add("路线名称不能为空")
        }

        val start = draft.startStationId
        val end = draft.endStationId
        if (start.isNullOrBlank()) {
            add("起点站不能为空")
        }
        if (end.isNullOrBlank()) {
            add("终点站不能为空")
        }
        if (start.isNullOrBlank() || end.isNullOrBlank()) {
            return@buildList
        }

        val graph = StationGraph.from(lines, transferRelations)
        val waypoints = listOf(start) + draft.transferStationIds + end
        waypoints.forEach { stationId ->
            if (!graph.contains(stationId)) {
                add("站点 $stationId 不存在")
            }
        }
        if (isNotEmpty()) {
            return@buildList
        }

        waypoints.zipWithNext().forEach { (from, to) ->
            if (!graph.canReach(from, to)) {
                add("路线无法连接 $from 到 $to")
            }
        }
    }

    private class StationGraph(
        private val adjacency: Map<String, Set<String>>,
    ) {
        fun contains(stationId: String): Boolean = adjacency.containsKey(stationId)

        fun canReach(fromStationId: String, toStationId: String): Boolean {
            if (fromStationId == toStationId) return true

            val visited = mutableSetOf<String>()
            val queue = ArrayDeque<String>()
            queue.add(fromStationId)
            visited.add(fromStationId)

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                adjacency[current].orEmpty().forEach { next ->
                    if (next == toStationId) return true
                    if (visited.add(next)) {
                        queue.add(next)
                    }
                }
            }

            return false
        }

        companion object {
            fun from(lines: List<Line>, transferRelations: List<TransferRelation>): StationGraph {
                val adjacency = mutableMapOf<String, MutableSet<String>>()
                lines.flatMap { it.stations }.forEach { station ->
                    adjacency.getOrPut(station.stationId) { mutableSetOf() }
                }

                lines.forEach { line ->
                    line.stations.sortedBy { it.order }.zipWithNext().forEach { (from, to) ->
                        adjacency.connect(from.stationId, to.stationId)
                    }
                }

                transferRelations.forEach { transfer ->
                    adjacency.connect(transfer.fromStationId, transfer.toStationId)
                }

                return StationGraph(adjacency)
            }

            private fun MutableMap<String, MutableSet<String>>.connect(from: String, to: String) {
                getOrPut(from) { mutableSetOf() }.add(to)
                getOrPut(to) { mutableSetOf() }.add(from)
            }
        }
    }
}
