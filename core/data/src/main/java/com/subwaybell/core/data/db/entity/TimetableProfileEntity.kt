package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "timetable_profiles")
data class TimetableProfileEntity(
    @PrimaryKey val profileId: String,
    val name: String,
    val ruleType: String,
    val isDefault: Boolean,
)
