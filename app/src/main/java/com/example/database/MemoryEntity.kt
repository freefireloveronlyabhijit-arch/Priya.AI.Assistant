package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_facts")
data class MemoryFact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String, // "identity", "preference", "personality", "relationship", "project", "knowledge", "note", "reminder"
    val tag: String,      // e.g., "nickname", "birthday", "favorite_color"
    val text: String,     // e.g., "The user's favorite color is Indigo."
    val importance: Int = 3, // 1 to 5
    val confidence: Float = 1.0f,
    val usageFrequency: Int = 0,
    val createdTime: Long = System.currentTimeMillis(),
    val updatedTime: Long = System.currentTimeMillis(),
    val lastAccessedTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversation_turns")
data class ConversationTurn(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val sender: String, // "user" or "priya"
    val text: String
)
