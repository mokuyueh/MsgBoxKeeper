package com.mokuyueh.msgboxkeeper2026

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * LINE 來電：偵測 LINE 的「來電中」通知，由本 APP 跳出浮動通知（Heads-up notification）提醒，
 * 接起、掛斷或沒接時收掉，並在聊天室記一筆「📞 語音來電」或「📞 未接來電」。
 *
 * 判斷方式（Android 通用規則）：通知分類是「通話」（CATEGORY_CALL）。
 * - 標明「來電」、或帶有全螢幕來電畫面、或有兩個以上按鈕（接聽／拒絕）→ 來電中
 * - 標明「通話中」、或顯示通話計時 → 已接起
 */
object CallMonitor {

    enum class Kind { NONE, INCOMING, ONGOING }

    const val MODE_OFF = 0
    const val MODE_ONCE = 1
    const val MODE_REPEAT = 2
    const val MODE_INSISTENT = 3

    private const val CHANNEL_ID = "incoming_calls"
    private const val REPEAT_MS = 3_000L
    /** 最多提醒這麼久（萬一沒偵測到掛斷，也不會一直響） */
    private const val MAX_RING_MS = 90_000L
    /** LINE 來電通知消失後，等一下看看是不是變成「通話中」（代表接起來了） */
    private const val ANSWER_GRACE_MS = 2_000L

    // Android 12 起通話通知會標明種類：1 來電、2 通話中、3 過濾來電
    private const val EXTRA_CALL_TYPE = "android.callType"

    private class Ringing(
        val sbnKey: String,
        val sourceApp: String,
        val caller: String,
        val video: Boolean,
        val startedAt: Long
    ) {
        @Volatile var conversationKey: String? = null
        @Volatile var conversationTitle: String = caller
        @Volatile var isGroup: Boolean = false
        @Volatile var answered = false
        /** 最後一次看到 LINE 的來電通知（LINE 會重發） */
        @Volatile var lastSeenAt = startedAt
        @Volatile var finished = false
        var job: Job? = null
    }

    private val ringing = ConcurrentHashMap<String, Ringing>()

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_calls),
            NotificationManager.IMPORTANCE_HIGH
        ).apply { enableVibration(true) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun classify(n: Notification): Kind {
        val isCall = n.category == Notification.CATEGORY_CALL || n.fullScreenIntent != null
        if (!isCall) return Kind.NONE
        return when (n.extras.getInt(EXTRA_CALL_TYPE, 0)) {
            1 -> Kind.INCOMING
            2, 3 -> Kind.ONGOING
            else -> when {
                n.fullScreenIntent != null -> Kind.INCOMING
                n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) -> Kind.ONGOING
                (n.actions?.size ?: 0) >= 2 -> Kind.INCOMING
                else -> Kind.ONGOING
            }
        }
    }

    fun onPosted(context: Context, sbn: StatusBarNotification, kind: Kind, scope: CoroutineScope) {
        val n = sbn.notification ?: return
        when (kind) {
            Kind.ONGOING -> {
                // 變成「通話中」：代表接起來了
                ringing.values.filter { it.sourceApp == sbn.packageName }.forEach { r ->
                    r.answered = true
                    scope.launch { finish(context, r) }
                }
            }
            Kind.INCOMING -> {
                // LINE 會重複發同一則來電通知：已經在提醒的就不再處理
                ringing[sbn.key]?.let {
                    it.lastSeenAt = System.currentTimeMillis()
                    return
                }
                val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                val caller = title.ifEmpty { text }.ifEmpty { "LINE" }
                val video = listOf("視訊", "视频", "ビデオ", "영상", "video").any {
                    title.contains(it, ignoreCase = true) || text.contains(it, ignoreCase = true)
                }
                val r = Ringing(sbn.key, sbn.packageName, caller, video, System.currentTimeMillis())
                ringing[sbn.key] = r
                r.job = scope.launch { ring(context, r, sbn) }
            }
            Kind.NONE -> Unit
        }
    }

    fun onRemoved(context: Context, sbn: StatusBarNotification, scope: CoroutineScope) {
        val r = ringing[sbn.key] ?: return
        val removedAt = System.currentTimeMillis()
        scope.launch {
            delay(ANSWER_GRACE_MS)
            // 這段時間內 LINE 又重發了來電通知：還在響，不算結束
            if (r.lastSeenAt > removedAt && !r.answered) return@launch
            finish(context, r)
        }
    }

    private suspend fun ring(context: Context, r: Ringing, sbn: StatusBarNotification) {
        val n = sbn.notification
        resolveConversation(context, r, sbn)
        val dao = AppDatabase.get(context).messageDao()
        val mode = SettingsRepository(context).settings.first().callAlertMode
        val key = r.conversationKey
        if (mode == MODE_OFF || (key != null && dao.isMuted(key)) || !MergedNotifier.canPost(context)) return

        show(context, r, n, alert = true, insistent = mode == MODE_INSISTENT)
        if (mode == MODE_REPEAT) {
            while (!r.finished && System.currentTimeMillis() - r.startedAt < MAX_RING_MS) {
                delay(REPEAT_MS)
                if (r.finished) break
                show(context, r, n, alert = true)
            }
        }
        // 太久沒有結果（沒偵測到掛斷）就自己收掉
        delay((MAX_RING_MS - (System.currentTimeMillis() - r.startedAt)).coerceAtLeast(0))
        if (!r.finished) finish(context, r, record = false)
    }

    /** 找出來電者對應的聊天室：LINE 有給聊天室編號就用，否則用名字找個人聊天室 */
    private suspend fun resolveConversation(context: Context, r: Ringing, sbn: StatusBarNotification) {
        val chatId = runCatching { sbn.notification.extras.get("line.chat.id")?.toString() }.getOrNull()
        val dao = AppDatabase.get(context).messageDao()
        if (!chatId.isNullOrBlank()) {
            val key = "${r.sourceApp}|chat|$chatId"
            r.conversationKey = key
            dao.latestInConversation(key, 1).firstOrNull()?.let {
                r.conversationTitle = it.conversationTitle
                r.isGroup = it.isGroup
            }
            return
        }
        val known = dao.latestDirectByTitle(r.sourceApp, r.caller)
        if (known != null) {
            r.conversationKey = known.conversationKey
            r.conversationTitle = known.conversationTitle
            r.isGroup = known.isGroup
        } else {
            r.conversationKey = "${r.sourceApp}|u|${r.caller}"
        }
    }

    @SuppressLint("MissingPermission")
    private fun show(context: Context, r: Ringing, lineNotification: Notification, alert: Boolean, insistent: Boolean = false) {
        if (r.finished || !MergedNotifier.canPost(context)) return
        val avatar = r.conversationKey?.let { AvatarStore.load(context, it) }
            ?: AvatarStore.load(context, AvatarStore.personKey(r.sourceApp, r.caller))
            ?: AvatarStore.letterAvatar(r.caller)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_msg)
            .setLargeIcon(avatar)
            .setContentTitle(r.caller)
            .setContentText(context.getString(if (r.video) R.string.call_incoming_video else R.string.call_incoming_voice))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setOnlyAlertOnce(!alert)
            .setTimeoutAfter(MAX_RING_MS)
        // 點通知：打開 LINE 的來電畫面
        lineNotification.contentIntent?.let { builder.setContentIntent(it) }
        // 按鈕直接用 LINE 自己的（例如「接聽」「拒絕」）
        val actions = lineNotification.actions.orEmpty().filter { it.actionIntent != null }.take(3)
        if (actions.isNotEmpty()) {
            actions.forEach { builder.addAction(0, it.title, it.actionIntent) }
        } else {
            LineLauncher.launchIntent(context, r.sourceApp)?.let {
                val pi = android.app.PendingIntent.getActivity(
                    context, notificationId(r) xor 0x20000000, it,
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                )
                builder.addAction(0, context.getString(R.string.open_line_button), pi)
            }
        }
        val notification = builder.build()
        // 持續響鈴：聲音一直重複，直到通知被收掉（官方名稱 FLAG_INSISTENT）
        if (insistent) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(notificationId(r), notification)
    }

    private suspend fun finish(context: Context, r: Ringing, record: Boolean = true) {
        synchronized(r) {
            if (r.finished) return
            r.finished = true
        }
        ringing.remove(r.sbnKey)
        NotificationManagerCompat.from(context).cancel(notificationId(r))
        r.job?.cancel()
        if (!record) return

        // 在聊天室記一筆
        if (r.conversationKey == null) resolveConversationByName(context, r)
        val key = r.conversationKey ?: return
        val text = context.getString(
            when {
                r.answered && r.video -> R.string.call_log_video
                r.answered -> R.string.call_log_voice
                r.video -> R.string.call_log_missed_video
                else -> R.string.call_log_missed
            }
        )
        val dao = AppDatabase.get(context).messageDao()
        val added = dao.insertNew(
            listOf(
                MessageEntity(
                    sourceApp = r.sourceApp,
                    conversationKey = key,
                    conversationTitle = r.conversationTitle,
                    isGroup = r.isGroup,
                    sender = r.caller,
                    text = text,
                    timestamp = r.startedAt
                )
            )
        )
        dao.unhideOnNewMessage(key)
        // 1.4.4.1 N28：未接來電也跳通知，和一般訊息一樣（「關閉提醒」的聊天室除外）；有接起來的只記錄
        if (!r.answered && added.isNotEmpty() && !dao.isMuted(key)) MergedNotifier.showNew(context, key, added)
    }

    private suspend fun resolveConversationByName(context: Context, r: Ringing) {
        val known = AppDatabase.get(context).messageDao().latestDirectByTitle(r.sourceApp, r.caller)
        r.conversationKey = known?.conversationKey ?: "${r.sourceApp}|u|${r.caller}"
        known?.let {
            r.conversationTitle = it.conversationTitle
            r.isGroup = it.isGroup
        }
    }

    private fun notificationId(r: Ringing): Int = 0x0CA1_0000 or (r.sbnKey.hashCode() and 0xFFFF)
}
