package com.mokuyueh.msgboxkeeper2026

import android.content.Context
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 回覆訊息：交給 LINE 原本的回覆功能送出，成功的話記在聊天室右側。
 * 通知欄的「回覆」與對話泡泡裡的打字框都用這裡。
 */
object ReplySender {

    suspend fun send(context: Context, conversationKey: String, text: String): Boolean {
        val app = context.applicationContext
        if (text.isBlank()) return false
        val sentAt = System.currentTimeMillis()
        val ok = withContext(Dispatchers.Main) { LineLauncher.reply(app, conversationKey, text) }
        if (!ok) return false
        ReplyReceiver.rememberSent(conversationKey, text)
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.get(app).messageDao()
            val last = dao.latestInConversation(conversationKey, 1).firstOrNull() ?: return@withContext
            dao.insertMyReply(
                    MessageEntity(
                        sourceApp = last.sourceApp,
                        conversationKey = conversationKey,
                        conversationTitle = last.conversationTitle,
                        isGroup = last.isGroup,
                        sender = app.getString(R.string.notif_me),
                        text = text,
                        timestamp = System.currentTimeMillis(),
                        fromMe = true
                    ),
                    since = sentAt
            )
            dao.markRead(conversationKey)
        }
        // 泡泡或通知還在的話，更新內容（不響聲）；要讀頭貼等檔案，放到背景做。
        // 從泡泡回覆：泡泡留著、通知欄那則藏起來（已經回過了）
        withContext(Dispatchers.IO) {
            if (MergedNotifier.isMergedMode(app) && MergedNotifier.isShowing(app, conversationKey)) {
                MergedNotifier.showConversation(
                    app, conversationKey, silent = true,
                    bubbleOnly = MergedNotifier.isBubbled(app, conversationKey)
                )
            }
        }
        return true
    }
}
