package com.homing.messenger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.homing.messenger.model.ChatRoute
import kotlinx.coroutines.flow.Flow

/** Room access for the unified SMS + Homing Online message cache. */
@Dao
interface HomingDao {

    /** All messages, oldest first. Drives the local-first thread and inbox lists. */
    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<MessageEntity>>

    /** One thread, oldest first, loaded from local storage with no network wait. */
    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY createdAt ASC")
    fun observeThread(threadId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY createdAt ASC")
    suspend fun thread(threadId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<MessageEntity>)

    /** Outgoing messages waiting for online delivery or SMS load. */
    @Query("SELECT * FROM messages WHERE status = 'QUEUED' AND fromMe = 1 ORDER BY createdAt ASC")
    suspend fun queued(): List<MessageEntity>

    @Query("UPDATE messages SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: MessageStatus, updatedAt: Long)

    @Query("UPDATE messages SET route = :route, status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateRouteAndStatus(
        id: String,
        route: ChatRoute,
        status: MessageStatus,
        updatedAt: Long,
    )
}
