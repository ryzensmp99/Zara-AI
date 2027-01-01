package com.zaraai.assistant.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val personality: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val threadId: Long,
    val role: String,
    val content: String,
    val codeLanguage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "memory_notes",
    indices = [Index(value = ["noteKey"], unique = true)]
)
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val noteKey: String,
    val noteValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)
