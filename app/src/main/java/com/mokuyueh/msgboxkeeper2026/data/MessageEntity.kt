package com.mokuyueh.msgboxkeeper2026.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一則被記錄下來的訊息。
 * conversationKey：聊天室的識別（同一個人、或同一個群組會相同），用來分類。
 * messageId：LINE 給每則訊息的編號（有的話用它判斷是否重複）。
 * stickerUrl：貼圖圖片網址（是貼圖訊息才有）。
 * hiddenFromHome：已從首頁移除（訊息頁仍保留）。
 */
@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["conversationKey", "sender", "text", "timestamp"], unique = true),
        Index(value = ["sourceApp", "messageId"], unique = true),
        Index(value = ["timestamp"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceApp: String,
    val conversationKey: String,
    val conversationTitle: String,
    val isGroup: Boolean,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val savedAt: Long = System.currentTimeMillis(),
    val messageId: String? = null,
    val stickerUrl: String? = null,
    @ColumnInfo(defaultValue = "0") val hiddenFromHome: Boolean = false,
    /** 設為公告的時間；null 代表不是公告 */
    val announcedAt: Long? = null,
    /** 自己從通知欄回覆的訊息（顯示在右側） */
    @ColumnInfo(defaultValue = "0") val fromMe: Boolean = false,
    /** 附件（照片、影片、檔案），格式見 Attachments；null＝沒有 */
    val attachments: String? = null,
    /** 收藏：從哪個聊天室存過來的（顯示「來自 ○○」）；null＝自己存的 */
    val sourceLabel: String? = null
)

/** 每個聊天室的個別設定：釘選、關閉提醒、隱藏、上次讀到的時間 */
@Entity(tableName = "conversation_settings")
data class ConversationSettings(
    @PrimaryKey val conversationKey: String,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val muted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
    @ColumnInfo(defaultValue = "0") val lastReadAt: Long = 0,
    /** 「標示為未讀」：右側顯示 N 紅點，點進聊天室或標示為已讀時清掉 */
    @ColumnInfo(defaultValue = "0") val markedUnread: Boolean = false,
    /** 聊天室輸入框尚未送出的文字；訊息分頁用來顯示鉛筆提示 */
    @ColumnInfo(defaultValue = "") val inputDraft: String = "",
    /** 1.4.6 原通知（LINE／IG 自己的通知）：0 還沒設定（照「新聊天室的預設」）、1 保留、2 移除 */
    @ColumnInfo(defaultValue = "0") val sourceNotif: Int = 0
)

/** 「訊息」頁每一列：一個聊天室的摘要 */
data class ConversationSummary(
    val conversationKey: String,
    val conversationTitle: String,
    val isGroup: Boolean,
    val lastSender: String,
    val lastText: String,
    val lastTime: Long,
    val messageCount: Int,
    val unreadCount: Int,
    val pinned: Boolean,
    val muted: Boolean,
    val markedUnread: Boolean = false,
    val inputDraft: String = "",
    /** H7：最後一則訊息附的檔案（從本 APP 分享圖片時只有圖、沒有文字） */
    val lastAttachments: String? = null,
    /** 原通知：0 照預設、1 保留、2 移除 */
    val sourceNotif: Int = 0
)

/** 有未讀：未讀數字，或被標示為未讀 */
fun ConversationSummary.hasUnread(): Boolean = unreadCount > 0 || markedUnread

/** 聊天室的基本資料（匯入時選擇聊天室用） */
data class ConversationRef(
    val conversationKey: String,
    val conversationTitle: String,
    val isGroup: Boolean
)
