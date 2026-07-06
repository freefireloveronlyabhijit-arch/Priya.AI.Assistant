package com.example.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    // --- Memory Facts ---
    @Query("SELECT * FROM memory_facts ORDER BY category ASC, importance DESC, createdTime DESC")
    fun getAllFactsFlow(): Flow<List<MemoryFact>>

    @Query("SELECT * FROM memory_facts ORDER BY category ASC, importance DESC, createdTime DESC")
    suspend fun getAllFacts(): List<MemoryFact>

    @Query("SELECT * FROM memory_facts WHERE category = :category ORDER BY importance DESC")
    fun getFactsByCategoryFlow(category: String): Flow<List<MemoryFact>>

    @Query("SELECT * FROM memory_facts WHERE tag = :tag LIMIT 1")
    suspend fun getFactByTag(tag: String): MemoryFact?

    @Query("SELECT * FROM memory_facts WHERE category LIKE :query OR tag LIKE :query OR text LIKE :query ORDER BY importance DESC")
    fun searchFactsFlow(query: String): Flow<List<MemoryFact>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFact(fact: MemoryFact)

    @Update
    suspend fun updateFact(fact: MemoryFact)

    @Delete
    suspend fun deleteFact(fact: MemoryFact)

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteFactById(id: Int)

    @Query("DELETE FROM memory_facts WHERE tag = :tag")
    suspend fun deleteFactByTag(tag: String)

    @Query("DELETE FROM memory_facts WHERE category = :category")
    suspend fun deleteFactsByCategory(category: String)

    @Query("DELETE FROM memory_facts")
    suspend fun clearAllFacts()

    // --- Conversation Turns ---
    @Query("SELECT * FROM conversation_turns ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentTurnsFlow(limit: Int = 100): Flow<List<ConversationTurn>>

    @Query("SELECT * FROM conversation_turns ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentTurns(limit: Int = 100): List<ConversationTurn>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTurn(turn: ConversationTurn)

    @Query("DELETE FROM conversation_turns")
    suspend fun clearAllTurns()
}
