package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val category: String = "General",
    val timerDurationSec: Int = 1500, // 25 mins
    val timerRemainingSec: Int = 1500,
    val isTimerActive: Boolean = false,
    val alarmTimestamp: Long? = null, // Epoch millis
    val isAlarmSet: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String = "",
    val streak: Int = 0,
    val note: String = "", // note place to save ideas inside habit tracker
    val lastCompletedTimestamp: Long = 0L,
    val isCompletedToday: Boolean = false,
    val category: String = "Routine",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "idea_notes")
data class IdeaNote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val tag: String = "Idea",
    val createdAt: Long = System.currentTimeMillis()
)
