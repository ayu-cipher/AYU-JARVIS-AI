package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.ActionStatus
import com.example.core.ChatMessage
import com.example.core.MessageSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sender: String,
    val text: String,
    val actionName: String? = null,
    val actionStatus: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_messages ORDER BY timestampMillis ASC")
    fun observeMessages(): Flow<List<ConversationMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_messages")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM conversation_messages")
    suspend fun count(): Int
}

@Database(
    entities = [ConversationMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_ai_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class ConversationRepository(private val dao: ConversationDao) {
    val messages: Flow<List<ChatMessage>> = dao.observeMessages().map { list ->
        list.map { entity ->
            ChatMessage(
                id = entity.id,
                sender = runCatching { MessageSender.valueOf(entity.sender) }
                    .getOrDefault(MessageSender.ASSISTANT),
                text = entity.text,
                actionName = entity.actionName,
                actionStatus = entity.actionStatus?.let {
                    runCatching { ActionStatus.valueOf(it) }.getOrNull()
                },
                timestampMillis = entity.timestampMillis
            )
        }
    }

    suspend fun addMessage(message: ChatMessage): Long {
        return dao.insertMessage(
            ConversationMessageEntity(
                sender = message.sender.name,
                text = message.text,
                actionName = message.actionName,
                actionStatus = message.actionStatus?.name,
                timestampMillis = message.timestampMillis
            )
        )
    }

    suspend fun clearHistory() = dao.clearAll()

    suspend fun getMessageCount(): Int = dao.count()
}
