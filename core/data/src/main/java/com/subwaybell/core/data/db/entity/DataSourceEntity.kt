package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "data_sources")
data class DataSourceEntity(
    @PrimaryKey val sourceId: String,
    val operator: String,
    val url: String,
    val fetchedAt: String,
    val contentHash: String,
    val notes: String?,
)
