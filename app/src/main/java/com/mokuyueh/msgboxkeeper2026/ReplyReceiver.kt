package com.mokuyueh.msgboxkeeper2026

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** 收到使用者在通知欄打的回覆，轉給 LINE 送出 */
class ReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_CONVERSATION) ?: return
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT)
            ?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return

        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                val ok = ReplySender.send(app, key, text)
                if (!ok) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(app, app.getString(R.string.reply_failed), Toast.LENGTH_LONG).show()
                    }
                }
                val singleId = intent.getIntExtra(EXTRA_SINGLE_ID, -1)
                if (singleId >= 0) {
                    // 單則通知：回覆成功就把那則收掉；失敗的話保留（重新顯示讓「傳送中」轉圈停止）
                    if (ok) androidx.core.app.NotificationManagerCompat.from(app).cancel(key, singleId)
                    else MergedNotifier.refreshSilently(app, key)
                } else {
                    // 重新顯示通知（不響聲），讓通知欄的「傳送中」轉圈停止
                    MergedNotifier.showConversation(app, key, silent = true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val KEY_TEXT = "reply_text"
        const val EXTRA_CONVERSATION = "conversation_key"
        const val EXTRA_SINGLE_ID = "single_notification_id"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** 剛回覆過的內容；LINE 可能把我們送出的回覆再發一次通知，這段時間內同樣內容不當成對方的訊息 */
        private val recentReplies = ConcurrentHashMap<String, Pair<String, Long>>()
        private const val ECHO_WINDOW_MS = 60_000L

        fun rememberSent(key: String, text: String) {
            recentReplies[key] = text to System.currentTimeMillis()
        }

        fun isEchoOfMyReply(key: String, text: String): Boolean {
            val (sent, time) = recentReplies[key] ?: return false
            return sent == text && System.currentTimeMillis() - time < ECHO_WINDOW_MS
        }
    }
}
