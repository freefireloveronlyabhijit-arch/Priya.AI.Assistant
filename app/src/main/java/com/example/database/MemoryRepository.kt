package com.example.database

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class MemoryRepository(private val dao: MemoryDao) {
    private val TAG = "MemoryRepository"

    val allFactsFlow: Flow<List<MemoryFact>> = dao.getAllFactsFlow()
    val recentTurnsFlow: Flow<List<ConversationTurn>> = dao.getRecentTurnsFlow()

    fun searchFactsFlow(query: String): Flow<List<MemoryFact>> {
        return dao.searchFactsFlow("%$query%")
    }

    suspend fun getAllFacts(): List<MemoryFact> {
        return dao.getAllFacts()
    }

    suspend fun getRecentTurns(limit: Int = 100): List<ConversationTurn> {
        return dao.getRecentTurns(limit)
    }

    suspend fun insertFact(
        category: String,
        tag: String,
        text: String,
        importance: Int = 3
    ) {
        val existing = dao.getFactByTag(tag)
        val now = System.currentTimeMillis()
        
        if (existing != null) {
            // Update existing fact but keep some original values
            val updated = existing.copy(
                category = category,
                text = text,
                importance = importance,
                updatedTime = now,
                usageFrequency = existing.usageFrequency + 1,
                lastAccessedTime = now
            )
            dao.updateFact(updated)
            Log.d(TAG, "Updated existing memory fact: tag=$tag, text=$text")
        } else {
            // Create new fact
            val newFact = MemoryFact(
                category = category,
                tag = tag,
                text = text,
                importance = importance,
                createdTime = now,
                updatedTime = now,
                lastAccessedTime = now
            )
            dao.insertFact(newFact)
            Log.d(TAG, "Created new memory fact: tag=$tag, text=$text")
        }
    }

    suspend fun insertManualFact(fact: MemoryFact) {
        dao.insertFact(fact)
    }

    suspend fun deleteFactById(id: Int) {
        dao.deleteFactById(id)
    }

    suspend fun deleteFactByTag(tag: String) {
        dao.deleteFactByTag(tag)
    }

    suspend fun deleteFactsByCategory(category: String) {
        dao.deleteFactsByCategory(category)
    }

    suspend fun clearAllFacts() {
        dao.clearAllFacts()
    }

    suspend fun insertTurn(sender: String, text: String) {
        val turn = ConversationTurn(
            sender = sender,
            text = text
        )
        dao.insertTurn(turn)
    }

    suspend fun clearAllTurns() {
        dao.clearAllTurns()
    }

    /**
     * Formats all active memory facts into a structured system instruction block.
     */
    suspend fun getFormattedMemorySystemInstructions(): String {
        val facts = dao.getAllFacts()
        if (facts.isEmpty()) {
            return "\n\n[Long-Term Memory]: You have no recorded memories about the user yet. Ask friendly questions to learn about their nickname, favorite things, hobbies, birthday, relationships, and goals!"
        }

        val sb = java.lang.StringBuilder()
        sb.append("\n\n=== PRIYA'S LONG-TERM PERSISTENT MEMORIES ===\n")
        sb.append("You remember the following facts about the user from previous chats. Use them naturally and subtly to make the user feel heard, valued, and special. Never dump these as a raw list; integrate them gracefully in context.\n\n")

        val grouped = facts.groupBy { it.category.lowercase() }
        for ((category, list) in grouped) {
            sb.append("Category: ${category.replaceFirstChar { it.uppercase() }}\n")
            for (fact in list) {
                sb.append("  * [${fact.tag}]: ${fact.text} (Importance: ${fact.importance}/5)\n")
                // Mark as accessed
                dao.updateFact(fact.copy(lastAccessedTime = System.currentTimeMillis(), usageFrequency = fact.usageFrequency + 1))
            }
            sb.append("\n")
        }
        sb.append("============================================\n")
        return sb.toString()
    }

    /**
     * Exports all memory facts to a beautifully formatted JSON string.
     */
    suspend fun exportMemoriesToJsonString(): String {
        val facts = dao.getAllFacts()
        val jsonArray = JSONArray()
        for (fact in facts) {
            val jobj = JSONObject().apply {
                put("category", fact.category)
                put("tag", fact.tag)
                put("text", fact.text)
                put("importance", fact.importance)
                put("confidence", fact.confidence.toDouble())
                put("usageFrequency", fact.usageFrequency)
                put("createdTime", fact.createdTime)
                put("updatedTime", fact.updatedTime)
            }
            jsonArray.put(jobj)
        }
        return jsonArray.toString(2)
    }

    /**
     * Imports memory facts from a JSON string.
     */
    suspend fun importMemoriesFromJsonString(jsonString: String): Boolean {
        return try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val jobj = jsonArray.getJSONObject(i)
                val category = jobj.optString("category", "knowledge")
                val tag = jobj.optString("tag", "imported_${System.currentTimeMillis()}_$i")
                val text = jobj.optString("text", "")
                val importance = jobj.optInt("importance", 3)
                val confidence = jobj.optDouble("confidence", 1.0).toFloat()
                val usageFrequency = jobj.optInt("usageFrequency", 0)
                val createdTime = jobj.optLong("createdTime", System.currentTimeMillis())
                val updatedTime = jobj.optLong("updatedTime", System.currentTimeMillis())

                val existing = dao.getFactByTag(tag)
                val factToInsert = if (existing != null) {
                    existing.copy(
                        category = category,
                        text = text,
                        importance = importance,
                        confidence = confidence,
                        usageFrequency = usageFrequency,
                        updatedTime = updatedTime
                    )
                } else {
                    MemoryFact(
                        category = category,
                        tag = tag,
                        text = text,
                        importance = importance,
                        confidence = confidence,
                        usageFrequency = usageFrequency,
                        createdTime = createdTime,
                        updatedTime = updatedTime
                    )
                }
                dao.insertFact(factToInsert)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error importing memories: ${e.message}", e)
            false
        }
    }
}
