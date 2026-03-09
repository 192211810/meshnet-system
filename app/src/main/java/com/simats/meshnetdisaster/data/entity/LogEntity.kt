package com.simats.meshnetdisaster.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["level"]),
        Index(value = ["tag"])
    ]
)
data class LogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // "DEBUG" | "INFO" | "WARN" | "ERROR"
    val level: String,

    // Which part of system wrote it (e.g., "MESH", "ROUTER", "DB")
    val tag: String,

    val message: String,

    val timestamp: Long = System.currentTimeMillis()
)