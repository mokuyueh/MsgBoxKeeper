package com.mokuyueh.msgboxkeeper2026

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 延遲發送（開發者選項的測試功能）：時間到用 LINE 通知的回覆功能送出。
 * 送不出去（例如重新開機、APP 被系統關掉，回覆功能就失效了）時跳通知，點了改用分享到 LINE。
 * 每次的結果都記下來，用來測試回覆功能能維持多久。
 */
object DelaySender {
    private const val CHANNEL_ID = "delay_send"
    // 送出後的「已送出，請確認」通知：低重要性＝無聲、不跳出
    private const val CHANNEL_SENT_ID = "delay_sent"
    const val EXTRA_ID = "scheduled_id"
    private val lock = Mutex()

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_delay),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SENT_ID,
                context.getString(R.string.channel_delay_sent),
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    suspend fun schedule(context: Context, conversationKey: String, title: String, text: String, sendAt: Long): Long =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val id = AppDatabase.get(context).scheduledDao().insert(
                ScheduledMessage(
                    conversationKey = conversationKey,
                    conversationTitle = title,
                    text = text,
                    createdAt = now,
                    sendAt = sendAt
                )
            )
            setAlarm(context, id, sendAt)
            id
        }

    private fun alarmIntent(context: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, DelaySendReceiver::class.java).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** 不需要「鬧鐘與提醒」權限的方式：省電模式下也會叫醒，但可能晚幾分鐘 */
    private fun setAlarm(context: Context, id: Long, at: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, id))
    }

    suspend fun cancel(context: Context, id: Long) = withContext(Dispatchers.IO) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, id))
        AppDatabase.get(context).scheduledDao().finish(id, ScheduledMessage.CANCELLED, System.currentTimeMillis(), null)
    }

    suspend fun sendNow(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, id))
        fire(context, id)
    }

    /** 時間到：送出，失敗就提醒 */
    suspend fun fire(context: Context, id: Long) = lock.withLock {
        val app = context.applicationContext
        val dao = AppDatabase.get(app).scheduledDao()
        val item = withContext(Dispatchers.IO) { dao.get(id) } ?: return@withLock
        if (item.status != ScheduledMessage.PENDING) return@withLock
        val now = System.currentTimeMillis()
        val canReply = LineLauncher.canReply(item.conversationKey)
        val ok = canReply && runCatching { ReplySender.send(app, item.conversationKey, item.text) }.getOrDefault(false)
        if (ok) {
            withContext(Dispatchers.IO) { dao.finish(id, ScheduledMessage.SENT, now, null) }
            notifySent(app, item)
        } else {
            val reason = app.getString(if (canReply) R.string.delay_fail_send else R.string.delay_fail_expired)
            withContext(Dispatchers.IO) { dao.finish(id, ScheduledMessage.FAILED, now, reason) }
            notifyFailed(app, item)
        }
    }

    /** 打開 APP 時：錯過時間的（例如重新開機期間）立刻處理，還沒到的重新排定 */
    fun recover(context: Context) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val now = System.currentTimeMillis()
            AppDatabase.get(context).scheduledDao().allPending().forEach {
                if (it.sendAt <= now) fire(context, it.id) else setAlarm(context, it.id, it.sendAt)
            }
        }
    }

    /** 定時訊息已送出：跳一則無聲通知提醒去 LINE 確認（點了打開 LINE 主畫面，不進特定聊天室） */
    @SuppressLint("MissingPermission")
    private fun notifySent(context: Context, item: ScheduledMessage) {
        // 點通知本體 → 回到本 App 的該聊天室
        val openApp = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_CONVERSATION, item.conversationKey)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val appPi = PendingIntent.getActivity(
            context, 100000 + item.id.toInt(), openApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val body = context.getString(R.string.delay_sent_body, item.conversationTitle, item.text)
        val b = NotificationCompat.Builder(context, CHANNEL_SENT_ID)
            .setSmallIcon(R.drawable.ic_stat_msg)
            .setContentTitle(context.getString(R.string.delay_sent_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(appPi)
        // 按鈕「打開 LINE 確認」→ 開啟 LINE
        val openLine = context.packageManager.getLaunchIntentForPackage(LineNotificationListener.LINE_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (openLine != null) {
            val linePi = PendingIntent.getActivity(
                context, 200000 + item.id.toInt(), openLine,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            b.addAction(0, context.getString(R.string.delay_sent_open_line), linePi)
        }
        runCatching { NotificationManagerCompat.from(context).notify("delay_sent", item.id.toInt(), b.build()) }
    }

    /** 延遲訊息未送出：點通知直接打開 LINE 的分享畫面並帶入文字 */
    @SuppressLint("MissingPermission")
    private fun notifyFailed(context: Context, item: ScheduledMessage) {
        val share = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, item.text)
            .setClassName(LineNotificationListener.LINE_PACKAGE, "com.linecorp.line.share.common.view.FullPickerLaunchActivity")
        val target = if (share.resolveActivity(context.packageManager) != null) share
        else Intent(Intent.ACTION_VIEW, Uri.parse("https://line.me/R/share?text=" + Uri.encode(item.text)))
        val pi = PendingIntent.getActivity(
            context,
            item.id.toInt(),
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_msg)
            .setContentTitle(context.getString(R.string.delay_failed_title, item.conversationTitle))
            .setContentText(item.text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(item.text + "\n" + context.getString(R.string.delay_failed_hint))
            )
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify("delay", item.id.toInt(), n) }
    }
}

/** 延遲發送的鬧鐘：時間到被叫醒 */
class DelaySendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(DelaySender.EXTRA_ID, -1L)
        if (id < 0) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                DelaySender.fire(context.applicationContext, id)
            } finally {
                pending.finish()
            }
        }
    }
}
