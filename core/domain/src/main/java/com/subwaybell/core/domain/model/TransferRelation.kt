package com.subwaybell.core.domain.model

data class TransferRelation(
    val transferId: String,
    val fromStationId: String,
    val toStationId: String,
    val fromLineId: String,
    val toLineId: String,
    val walkingMinutes: Int,
    val samePlatform: Boolean = false,
    val notes: String? = null,
)
