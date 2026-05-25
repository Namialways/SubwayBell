package com.subwaybell.core.domain.model

data class TimetableSegment(
    val segmentId: String,
    val lineId: String,
    val profileId: String,
    val fromStationId: String,
    val toStationId: String,
    val direction: TravelDirection,
    val durationSeconds: Int,
)

enum class TravelDirection {
    Forward,
    Backward,
}
