package com.mokuyueh.msgboxkeeper2026.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 延遲發送（開發者選項的測試功能）：排定的訊息與測試結果。
 * status：0 等待中、1 已送出、2 失敗（已提醒改用分享）、3 已取消
 */
@Entity(tableName = "scheduled_msg", indices = [Index("conversationKey"), Index("status")])
data class ScheduledMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationKey: String,
    val conversationTitle: String,
    val text: String,
    val createdAt: Long,
    val sendAt: Long,
    val status: Int = 0,
    /** 實際嘗試送出的時間 */
    val doneAt: Long? = null,
    /** 失敗原因 */
    val reason: String? = null
) {
    val delayMs get() = sendAt - createdAt

    companion object {
        const val PENDING = 0
        const val SENT = 1
        const val FAILED = 2
        const val CANCELLED = 3
        /** 草稿：存在本機、沒有預定時間，由使用者手動送出 */
        const val DRAFT = 4
    }
}

@Dao
interface ScheduledDao {
    @Insert
    suspend fun insert(item: ScheduledMessage): Long

    @Query("SELECT * FROM scheduled_msg WHERE id = :id")
    suspend fun get(id: Long): ScheduledMessage?

    @Query("SELECT * FROM scheduled_msg WHERE conversationKey = :key AND status = 0 ORDER BY sendAt ASC")
    fun observePending(key: String): Flow<List<ScheduledMessage>>

    @Query("SELECT * FROM scheduled_msg WHERE status = 0")
    suspend fun allPending(): List<ScheduledMessage>

    @Query("SELECT * FROM scheduled_msg ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ScheduledMessage>>

    @Query("UPDATE scheduled_msg SET status = :status, doneAt = :doneAt, reason = :reason WHERE id = :id")
    suspend fun finish(id: Long, status: Int, doneAt: Long?, reason: String?)

    /** 清除測試記錄（等待中的保留） */
    @Query("DELETE FROM scheduled_msg WHERE status != 0")
    suspend fun clearLog()

    /** 草稿：某聊天室未送出的草稿 */
    @Query("SELECT * FROM scheduled_msg WHERE conversationKey = :key AND status = 4 ORDER BY createdAt ASC")
    fun observeDrafts(key: String): Flow<List<ScheduledMessage>>

    @Query("DELETE FROM scheduled_msg WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 更新草稿內文（原地編輯） */
    @Query("UPDATE scheduled_msg SET text = :text WHERE id = :id")
    suspend fun updateText(id: Long, text: String)

    /** 所有聊天室的草稿（訊息分頁顯示用） */
    @Query("SELECT * FROM scheduled_msg WHERE status = 4 ORDER BY createdAt ASC")
    fun observeAllDrafts(): Flow<List<ScheduledMessage>>
}
