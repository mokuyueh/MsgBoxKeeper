package com.mokuyueh.msgboxkeeper2026.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MessageDao {

    /** N24：收到的短訊息（「傳送了照片」這類都在裡面），用來對應 LINE 的照片 */
    @Query(
        """
        SELECT * FROM messages
        WHERE conversationKey = :key AND fromMe = 0 AND stickerUrl IS NULL AND attachments IS NULL
          AND length(text) <= 40
        ORDER BY timestamp DESC LIMIT 5000
        """
    )
    abstract suspend fun shortIncoming(key: String): List<MessageEntity>

    /** 回傳每筆的新編號；已存在（重複）的會回傳 -1 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(items: List<MessageEntity>): List<Long>

    @Query(
        """
        SELECT COUNT(*) FROM messages
        WHERE conversationKey = :key AND sender = :sender AND text = :text
          AND timestamp BETWEEN :from AND :to
        """
    )
    abstract suspend fun countSimilar(key: String, sender: String, text: String, from: Long, to: Long): Int

    /**
     * 存入訊息，回傳真正新增的那些。
     * - 有 LINE 訊息編號的：編號相同就是同一則，不會重複存（最準確）。
     * - 沒有編號的：同一聊天室、同一人、同樣內容、時間相差 3 分鐘內視為同一則。
     */
    @Transaction
    open suspend fun insertNew(items: List<MessageEntity>): List<MessageEntity> {
        val added = mutableListOf<MessageEntity>()

        // N11：IG 會把自己回覆的話也放進通知。從本 APP 回覆的那則已經存過：
        // 把通知的編號記到那一則上，不再另存一份（之後 IG 整串重送時，編號相同也不會重複）
        val withId = items.filter { it.messageId != null }.distinctBy { it.messageId }.filterNot { m ->
            if (!m.fromMe || !Instagram.isKey(m.conversationKey)) return@filterNot false
            if (getByMessageId(m.sourceApp, m.messageId!!) != null) return@filterNot true
            val mine = findMyUnlinkedReply(
                m.conversationKey, m.text, m.timestamp,
                m.timestamp - DUPLICATE_WINDOW_MS, m.timestamp + DUPLICATE_WINDOW_MS
            ) ?: return@filterNot false
            linkMessageId(mine, m.messageId)
            true
        }
        if (withId.isNotEmpty()) {
            val ids = insertAll(withId)
            withId.forEachIndexed { i, m ->
                val newId = ids.getOrNull(i) ?: -1L
                if (newId != -1L) added.add(m.copy(id = newId))
            }
        }

        val withoutId = items.filter { it.messageId == null }
        withoutId.groupBy { Triple(it.conversationKey, it.sender, it.text) }.forEach { (k, group) ->
            val sorted = group.sortedBy { it.timestamp }
            val alreadySaved = countSimilar(
                k.first, k.second, k.third,
                sorted.first().timestamp - DUPLICATE_WINDOW_MS,
                sorted.last().timestamp + DUPLICATE_WINDOW_MS
            )
            val fresh = sorted.drop(alreadySaved)
            if (fresh.isNotEmpty()) {
                val ids = insertAll(fresh)
                fresh.forEachIndexed { i, m ->
                    val newId = ids.getOrNull(i) ?: -1L
                    if (newId != -1L) added.add(m.copy(id = newId))
                }
            }
        }
        return added
    }

    /** N11：從本 APP 送出、還沒對到通知編號的同一句回覆（時間最接近的那則） */
    @Query(
        "SELECT id FROM messages WHERE conversationKey = :key AND fromMe = 1 AND messageId IS NULL AND text = :text " +
            "AND timestamp BETWEEN :from AND :to ORDER BY ABS(timestamp - :time) LIMIT 1"
    )
    abstract suspend fun findMyUnlinkedReply(key: String, text: String, time: Long, from: Long, to: Long): Long?

    @Query("UPDATE messages SET messageId = :messageId WHERE id = :id")
    abstract suspend fun linkMessageId(id: Long, messageId: String)

    @Query(
        "SELECT COUNT(*) FROM messages WHERE conversationKey = :key AND fromMe = 1 AND messageId IS NOT NULL " +
            "AND text = :text AND savedAt >= :since"
    )
    abstract suspend fun countMyNotified(key: String, text: String, since: Long): Int

    /**
     * N11：存下從本 APP 送出的回覆。IG 的通知偶爾比這裡更快存好（送出後 since 之後才存的同一句），
     * 那就不用再存一份。
     */
    @Transaction
    open suspend fun insertMyReply(m: MessageEntity, since: Long) {
        if (Instagram.isKey(m.conversationKey) && countMyNotified(m.conversationKey, m.text, since) > 0) return
        insertAll(listOf(m))
    }

    @Query("SELECT * FROM messages ORDER BY timestamp DESC, id DESC")
    abstract fun observeAll(): Flow<List<MessageEntity>>

    // ── 首頁 ──

    @Query("SELECT * FROM messages WHERE hiddenFromHome = 0 AND fromMe = 0 AND sourceApp != 'msgbox' ORDER BY timestamp DESC, id DESC")
    abstract fun observeHome(): Flow<List<MessageEntity>>

    /** 把某一段時間（某一天）的訊息從首頁移除，訊息頁仍保留 */
    /** K3：首頁編輯模式勾選的訊息從首頁移除（聊天室裡仍保留） */
    @Query("UPDATE messages SET hiddenFromHome = 1 WHERE id IN (:ids)")
    abstract suspend fun hideFromHomeIds(ids: List<Long>)

    @Query("UPDATE messages SET hiddenFromHome = 1 WHERE timestamp >= :from AND timestamp < :to")
    abstract suspend fun hideFromHomeBetween(from: Long, to: Long)

    @Query("UPDATE messages SET hiddenFromHome = 1")
    abstract suspend fun hideAllFromHome()

    // ── 訊息頁（聊天室列表） ──

    @Query(
        """
        SELECT m.conversationKey AS conversationKey, m.conversationTitle AS conversationTitle,
               m.isGroup AS isGroup, m.sender AS lastSender, m.text AS lastText, m.attachments AS lastAttachments,
               MAX(m.timestamp) AS lastTime, COUNT(*) AS messageCount,
               SUM(CASE WHEN m.fromMe = 0 AND m.savedAt > IFNULL(s.lastReadAt, 0) THEN 1 ELSE 0 END) AS unreadCount,
               IFNULL(s.pinned, 0) AS pinned, IFNULL(s.muted, 0) AS muted,
               IFNULL(s.markedUnread, 0) AS markedUnread,
               IFNULL(s.inputDraft, '') AS inputDraft,
               IFNULL(s.sourceNotif, 0) AS sourceNotif
        FROM messages m
        LEFT JOIN conversation_settings s ON s.conversationKey = m.conversationKey
        WHERE IFNULL(s.hidden, 0) = :hidden AND m.conversationKey != 'msgbox:keep'
        GROUP BY m.conversationKey
        ORDER BY pinned DESC, lastTime DESC
        """
    )
    abstract fun observeConversations(hidden: Int): Flow<List<ConversationSummary>>

    @Query("INSERT OR IGNORE INTO conversation_settings (conversationKey) VALUES (:key)")
    abstract suspend fun ensureSettings(key: String)

    @Query("UPDATE conversation_settings SET pinned = :value WHERE conversationKey = :key")
    abstract suspend fun updatePinned(key: String, value: Boolean)

    @Query("UPDATE conversation_settings SET muted = :value WHERE conversationKey = :key")
    abstract suspend fun updateMuted(key: String, value: Boolean)

    @Query("UPDATE conversation_settings SET hidden = :value WHERE conversationKey = :key")
    abstract suspend fun updateHidden(key: String, value: Boolean)

    @Query("UPDATE conversation_settings SET lastReadAt = :time, markedUnread = 0 WHERE conversationKey = :key")
    abstract suspend fun updateLastRead(key: String, time: Long)

    @Query("UPDATE conversation_settings SET markedUnread = :value WHERE conversationKey = :key")
    abstract suspend fun updateMarkedUnread(key: String, value: Boolean)

    @Query("SELECT inputDraft FROM conversation_settings WHERE conversationKey = :key")
    abstract suspend fun getInputDraft(key: String): String?

    @Query("UPDATE conversation_settings SET inputDraft = :value WHERE conversationKey = :key")
    abstract suspend fun updateInputDraft(key: String, value: String)

    open suspend fun setInputDraft(key: String, value: String) { ensureSettings(key); updateInputDraft(key, value) }

    /** 「標示為未讀」：顯示 N 紅點（不跳通知） */
    @Transaction
    open suspend fun markUnread(key: String) { ensureSettings(key); updateMarkedUnread(key, true) }

    @Transaction
    open suspend fun setPinned(key: String, value: Boolean) { ensureSettings(key); updatePinned(key, value) }

    /**
     * 訊息頁長按的「關閉提醒」：本 APP 與原通知一起關，整個聊天室不出現通知；
     * 再打開時，原通知回到「新聊天室的預設」。要分開設定時到「聊天室通知」。
     */
    @Transaction
    open suspend fun setMuted(key: String, value: Boolean) {
        ensureSettings(key)
        updateMuted(key, value)
        updateSourceNotif(key, if (value) 2 else 0)
    }

    /** 1.4.6「聊天室通知」頁：只改本 APP 的通知 */
    @Transaction
    open suspend fun setAppNotif(key: String, on: Boolean) { ensureSettings(key); updateMuted(key, !on) }

    /** 1.4.6「聊天室通知」頁：只改原通知（LINE／IG 自己的通知） */
    @Transaction
    open suspend fun setSourceNotif(key: String, on: Boolean) { ensureSettings(key); updateSourceNotif(key, if (on) 1 else 2) }

    @Query("UPDATE conversation_settings SET sourceNotif = :value WHERE conversationKey = :key")
    abstract suspend fun updateSourceNotif(key: String, value: Int)

    @Query("UPDATE conversation_settings SET sourceNotif = :value WHERE sourceNotif = 0")
    abstract suspend fun fixUnsetSourceNotif(value: Int)

    /** 改「新聊天室的預設」之前：現有的聊天室先記住目前的設定，不跟著變 */
    @Transaction
    open suspend fun keepCurrentSourceNotif(on: Boolean) { ensureAllSettings(); fixUnsetSourceNotif(if (on) 1 else 2) }

    @Query("SELECT IFNULL((SELECT sourceNotif FROM conversation_settings WHERE conversationKey = :key), 0)")
    abstract suspend fun sourceNotif(key: String): Int

    @Transaction
    open suspend fun setHidden(key: String, value: Boolean) { ensureSettings(key); updateHidden(key, value) }

    /** 點進聊天室：目前為止的訊息都算已讀 */
    @Transaction
    open suspend fun markRead(key: String) { ensureSettings(key); updateLastRead(key, System.currentTimeMillis()) }

    /** 有新訊息時：隱藏的聊天室重新出現（跟 LINE 一樣） */
    @Query("INSERT OR IGNORE INTO conversation_settings (conversationKey) SELECT DISTINCT conversationKey FROM messages")
    abstract suspend fun ensureAllSettings()

    @Query("UPDATE conversation_settings SET lastReadAt = :time, markedUnread = 0")
    abstract suspend fun updateAllLastRead(time: Long)

    /** 全部標記為已讀 */
    @Transaction
    open suspend fun markAllRead() { ensureAllSettings(); updateAllLastRead(System.currentTimeMillis()) }

    @Query("UPDATE conversation_settings SET hidden = 0 WHERE conversationKey = :key")
    abstract suspend fun unhideOnNewMessage(key: String)

    @Query("SELECT IFNULL((SELECT muted FROM conversation_settings WHERE conversationKey = :key), 0)")
    abstract suspend fun isMuted(key: String): Boolean

    @Query("DELETE FROM messages WHERE conversationKey = :key")
    abstract suspend fun deleteMessagesOf(key: String)

    @Query("DELETE FROM conversation_settings WHERE conversationKey = :key")
    abstract suspend fun deleteSettingsOf(key: String)

    /** 刪除聊天室：該聊天室所有記錄與設定都刪除 */
    @Transaction
    open suspend fun deleteConversation(key: String) { deleteMessagesOf(key); deleteSettingsOf(key) }

    /** 搜尋：內文、發話人、聊天室名稱含有關鍵字的訊息（pattern 由 searchPattern 產生） */
    @Query(
        """
        SELECT * FROM messages
        WHERE conversationKey != 'msgbox:helper'
          AND (text LIKE :pattern ESCAPE '\' OR attachments LIKE :pattern ESCAPE '\' OR sender LIKE :pattern ESCAPE '\'
           OR conversationTitle LIKE :pattern ESCAPE '\')
        ORDER BY timestamp DESC, id DESC
        LIMIT 300
        """
    )
    abstract fun search(pattern: String): Flow<List<MessageEntity>>

    // ── 聊天室內：公告與刪除 ──

    @Query("SELECT * FROM messages WHERE conversationKey = :key AND announcedAt IS NOT NULL ORDER BY announcedAt DESC")
    abstract fun observeAnnouncements(key: String): Flow<List<MessageEntity>>

    /** time = null 代表取消公告 */
    @Query("UPDATE messages SET announcedAt = :time WHERE id = :id")
    abstract suspend fun setAnnouncedAt(id: Long, time: Long?)

    @Query("DELETE FROM messages WHERE id IN (:ids)")
    abstract suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM messages WHERE conversationKey = :key ORDER BY timestamp ASC, id ASC")
    abstract fun observeConversation(key: String): Flow<List<MessageEntity>>

    /**
     * 只取最近的 limit 則（依訊息時間由新到舊取，再轉回由舊到新顯示）；用於分批載入大聊天室。
     * 用時間而不是收錄順序：匯入的舊聊天記錄雖然是後來才存進來，也要排在它原本的時間位置。
     */
    /** 所有 LINE 聊天室的識別（預存原圖用） */
    @Query("SELECT DISTINCT conversationKey FROM messages WHERE conversationKey LIKE '%|chat|%'")
    abstract suspend fun lineChatKeys(): List<String>

    @Query("SELECT * FROM (SELECT * FROM messages WHERE conversationKey = :key ORDER BY timestamp DESC, id DESC LIMIT :limit) ORDER BY timestamp ASC, id ASC")
    abstract fun observeConversationRecent(key: String, limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationKey = :key")
    abstract suspend fun allInConversation(key: String): List<MessageEntity>

    /** 所有聊天室（匯入聊天記錄時選擇要放進哪一個），最近有訊息的在前 */
    @Query(
        "SELECT conversationKey, conversationTitle, isGroup FROM messages WHERE sourceApp != 'msgbox' " +
            "GROUP BY conversationKey ORDER BY MAX(timestamp) DESC"
    )
    abstract suspend fun conversationRefs(): List<ConversationRef>

    @Query("SELECT * FROM messages WHERE sourceApp = :sourceApp AND messageId = :messageId LIMIT 1")
    abstract suspend fun getByMessageId(sourceApp: String, messageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE id = :id")
    abstract suspend fun getById(id: Long): MessageEntity?

    @Query("UPDATE messages SET text = :text WHERE id = :id")
    abstract suspend fun updateText(id: Long, text: String)

    @Query("UPDATE messages SET attachments = :attachments WHERE id = :id")
    abstract suspend fun updateAttachments(id: Long, attachments: String?)

    /** 來電時用名字找對應的個人聊天室（最近有訊息的那個） */
    @Query(
        "SELECT * FROM messages WHERE sourceApp = :sourceApp AND isGroup = 0 AND fromMe = 0 " +
            "AND conversationTitle = :title ORDER BY timestamp DESC LIMIT 1"
    )
    abstract suspend fun latestDirectByTitle(sourceApp: String, title: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE conversationKey = :key ORDER BY timestamp DESC, id DESC LIMIT :limit")
    abstract suspend fun latestInConversation(key: String, limit: Int): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY timestamp ASC, id ASC")
    abstract suspend fun getAll(): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages")
    abstract suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM messages WHERE conversationKey = :key")
    abstract suspend fun countIn(key: String): Int

    @Query("DELETE FROM messages")
    abstract suspend fun deleteAll()

    @Query("DELETE FROM conversation_settings")
    abstract suspend fun deleteAllSettings()

    /** 聊天室的訊息數（不含收藏與小幫手） */
    @Query("SELECT COUNT(*) FROM messages WHERE conversationKey NOT IN ('msgbox:keep', 'msgbox:helper')")
    abstract fun observeChatCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE conversationKey = :key")
    abstract fun observeCountIn(key: String): Flow<Int>

    @Query("DELETE FROM messages WHERE conversationKey != 'msgbox:keep'")
    abstract suspend fun deleteChatMessages()

    @Query("DELETE FROM conversation_settings WHERE conversationKey != 'msgbox:keep'")
    abstract suspend fun deleteChatSettings()

    /** 1.4.6「清除聊天室全部資料」：訊息與聊天室設定全部刪除，收藏不受影響 */
    @Transaction
    open suspend fun clearChats() { deleteChatMessages(); deleteChatSettings() }

    @Query("SELECT * FROM conversation_settings")
    abstract suspend fun getAllSettings(): List<ConversationSettings>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSettings(items: List<ConversationSettings>)

    /** 還原備份：聊天室設定（釘選、關閉提醒、隱藏、已讀）換成備份裡的 */
    @Transaction
    open suspend fun replaceAllSettings(items: List<ConversationSettings>) {
        deleteAllSettings()
        insertSettings(items)
    }

    /** 還原備份：整批取代，過程中失敗會全部復原，不會只還原一半 */
    @Transaction
    open suspend fun replaceAll(items: List<MessageEntity>) {
        deleteAll()
        insertAll(items)
    }

    companion object {
        const val DUPLICATE_WINDOW_MS = 3 * 60 * 1000L

        /** 把使用者輸入的關鍵字轉成搜尋用的樣式（% 與 _ 當一般文字處理） */
        fun searchPattern(keyword: String): String {
            val escaped = keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            return "%$escaped%"
        }
    }
}
