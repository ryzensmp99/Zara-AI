package com.zaraai.assistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ZaraDao {

    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC")
    fun observeAllThreads(): Flow<List<ChatThreadEntity>>

    @Query(
        """
        SELECT DISTINCT t.* FROM chat_threads t
        LEFT JOIN chat_messages m ON t.id = m.threadId
        WHERE t.title LIKE '%' || :query || '%'
           OR m.content LIKE '%' || :query || '%'
        ORDER BY t.updatedAt DESC
        """
    )
    fun searchThreads(query: String): Flow<List<ChatThreadEntity>>

    @Insert
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET title = :title, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun updateThreadMeta(threadId: Long, title: String, updatedAt: Long)

    @Query("UPDATE chat_threads SET updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAt: Long)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Query("DELETE FROM chat_threads")
    suspend fun deleteAllThreads()

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY timestamp ASC")
    fun observeMessagesForThread(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(threadId: Long, limit: Int): List<ChatMessageEntity>

    @Insert
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("SELECT * FROM memory_notes ORDER BY updatedAt DESC")
    fun observeMemoryNotes(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes ORDER BY updatedAt DESC")
    suspend fun getMemoryNotes(): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryNote(note: MemoryNoteEntity)

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteMemoryNote(id: Long)
}
