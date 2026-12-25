package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import com.mokuyueh.msgboxkeeper2026.R

/**
 * 「訊息收納盒 小幫手」聊天室（像 LINE 官方帳號的歡迎訊息）。
 * 在資料庫裡只存一則代表用的訊息，讓它跟一般聊天室一樣出現在訊息頁、可以隱藏／釘選／刪除；
 * 聊天室裡實際顯示的說明內容由畫面依目前語言產生（切換語言會跟著換）。
 * 不是 LINE 的資料：不出現在首頁、搜尋、備份、匯入選單，也不會發通知。
 */
object HelperChat {
    const val KEY = "msgbox:helper"
    const val SOURCE = "msgbox"

    fun isHelper(key: String?) = key == KEY

    /** 確保小幫手存在（被刪掉就重新建立）；unhide＝順便取消隱藏 */
    suspend fun ensure(context: Context, unhide: Boolean = true) {
        val dao = AppDatabase.get(context).messageDao()
        if (dao.latestInConversation(KEY, 1).isEmpty()) {
            val now = System.currentTimeMillis()
            dao.insertAll(
                listOf(
                    MessageEntity(
                        sourceApp = SOURCE,
                        conversationKey = KEY,
                        conversationTitle = context.getString(R.string.helper_name),
                        isGroup = false,
                        sender = context.getString(R.string.helper_name),
                        text = context.getString(R.string.helper_preview),
                        timestamp = now,
                        savedAt = now,
                        messageId = "msgbox-helper-$now",
                        hiddenFromHome = true
                    )
                )
            )
        }
        if (unhide) dao.setHidden(KEY, false)
    }
}
