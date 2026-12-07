package com.tiagohenriques.project.timermasterlab.data.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(tableName = "trial_session", indices = [Index(value = ["sharedCode"], unique = true)])
data class Session(
    @PrimaryKey(autoGenerate = true) val sessionId: Long = 0,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "sharedCode") val sharedCode: String? = null,
)
