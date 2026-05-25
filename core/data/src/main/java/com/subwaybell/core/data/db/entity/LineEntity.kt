package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lines")
data class LineEntity(
    @PrimaryKey val lineId: String,
    val name: String,
    val color: String,
    val isLoop: Boolean,
    val branchType: String,
    val layoutMode: String,
)
