package com.mokuyueh.msgboxkeeper2026

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import java.util.concurrent.ConcurrentHashMap

/**
 * 借用 LINE 通知本身的功能：
 * - 「點了會開啟該聊天室」→ 跳回 LINE 的聊天室
 * - 「回覆」→ 從本 APP 的通知回訊息，實際由 LINE 送出
 * 這些只在 APP 這次開著期間記得（手機重開機或 APP 被系統關掉後會忘記，等對方再傳一則就會重新記住）。
 */
object LineLauncher {

    enum class Result { OPENED_CHAT, OPENED_APP, NOT_INSTALLED }

    private val chatIntents = ConcurrentHashMap<String, PendingIntent>()
    private val replyActions = ConcurrentHashMap<String, Notification.Action>()
    private val likeActions = ConcurrentHashMap<String, Notification.Action>()

    /** G6：Instagram 通知的「讚」按鈕（沒有輸入框的那一個） */
    fun rememberLike(conversationKey: String, notification: Notification) {
        val action = notification.actions?.firstOrNull { it.remoteInputs.isNullOrEmpty() } ?: return
        likeActions[conversationKey] = action
    }

    fun canLike(conversationKey: String): Boolean = likeActions.containsKey(conversationKey)

    /** 借用 IG 通知的「讚」：對最新一則按讚；成功回傳 true */
    fun like(context: Context, conversationKey: String): Boolean {
        val action = likeActions[conversationKey] ?: return false
        return runCatching { send(context, action.actionIntent, null) }
            .onFailure { likeActions.remove(conversationKey) }.isSuccess
    }

    /** 這個聊天室來自哪個 APP 的分享（IG 聊天室分享到 Instagram 的 Messages） */
    private fun isIg(conversationKey: String?) = com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(conversationKey)

    /** G8：分享到 Instagram 的「Messages」；找不到就開 Instagram 的一般分享選單 */
    private fun shareToIg(context: Context, intent: Intent, mime: String): Boolean {
        val ig = com.mokuyueh.msgboxkeeper2026.data.Instagram
        val target = ig.directShareTarget(context, mime)
        val direct = Intent(intent).apply { if (target != null) component = target else setPackage(ig.PKG) }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(direct) }.isSuccess
    }

    fun rememberChat(conversationKey: String, intent: PendingIntent?) {
        if (intent != null) chatIntents[conversationKey] = intent
    }

    /** 從 LINE 通知的按鈕中找出「可以打字回覆」的那一個並記住 */
    fun rememberReply(conversationKey: String, notification: Notification) {
        val action = notification.actions?.firstOrNull { !it.remoteInputs.isNullOrEmpty() } ?: return
        replyActions[conversationKey] = action
    }

    fun chatIntent(conversationKey: String): PendingIntent? = chatIntents[conversationKey]

    /** 這個聊天室最近收過可以「回覆」的通知（能直接從本 APP 送出） */
    fun canReply(conversationKey: String): Boolean = replyActions.containsKey(conversationKey)

    /**
     * 分享到 LINE：直接打開 LINE 的「選擇傳送對象」並帶入文字（不經過系統分享清單）。
     * 依序嘗試：LINE 的分享畫面 → LINE 官方公開的分享網址 → 系統分享清單。打不開回傳 false。
     */
    fun shareText(context: Context, text: String, conversationKey: String? = null): Boolean {
        if (isIg(conversationKey)) {
            return shareToIg(context, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "text/plain")
        }
        val attempts = listOf(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .setClassName(LineNotificationListener.LINE_PACKAGE, "com.linecorp.line.share.common.view.FullPickerLaunchActivity"),
            Intent(
                Intent.ACTION_VIEW,
                android.net.Uri.parse("https://line.me/R/share?text=" + android.net.Uri.encode(text))
            ).setPackage(LineNotificationListener.LINE_PACKAGE),
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                null
            )
        )
        for (i in attempts) {
            if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
        }
        return false
    }

    /** 跳回 LINE：找得到聊天室就開聊天室，找不到就直接開 LINE（不顯示失敗訊息） */
    /**
     * 把照片（可多張）交給 LINE 的「選擇傳送對象」畫面；text 有內容的話一起帶過去。
     * LINE 沒裝回傳 false。
     */
    fun shareMedia(context: Context, uris: List<android.net.Uri>, text: String, mime: String = "image/*", conversationKey: String? = null): Boolean {
        if (uris.isEmpty()) return false
        if (isIg(conversationKey)) {
            val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            i.setType(mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val clip = android.content.ClipData.newRawUri(null, uris[0])
            uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
            i.clipData = clip
            return shareToIg(context, i, mime)
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        intent.setPackage(LineNotificationListener.LINE_PACKAGE)
            .setType(mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (text.isNotBlank()) intent.putExtra(Intent.EXTRA_TEXT, text)
        // 讓 LINE 讀得到這些照片
        val clip = android.content.ClipData.newRawUri(null, uris[0])
        uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
        intent.clipData = clip
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun open(context: Context, conversationKey: String, sourceApp: String): Result {
        chatIntents[conversationKey]?.let { pi ->
            val ok = runCatching { send(context, pi, null) }.isSuccess
            if (ok) return Result.OPENED_CHAT
            chatIntents.remove(conversationKey)
        }
        // N18：沒有可用的通知時，打開 IG 的訊息頁面（實測沒有能直接到指定聊天室的連結）
        if (isIg(conversationKey) && openIgInbox(context)) return Result.OPENED_APP
        val launch = launchIntent(context, sourceApp) ?: return Result.NOT_INSTALLED
        return if (runCatching { context.startActivity(launch) }.isSuccess) Result.OPENED_APP else Result.NOT_INSTALLED
    }

    /** N18：打開 IG 的訊息頁面（收件匣） */
    private fun openIgInbox(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("instagram://direct-inbox"))
            .setPackage(com.mokuyueh.msgboxkeeper2026.data.Instagram.PKG)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun launchIntent(context: Context, sourceApp: String): Intent? =
        context.packageManager.getLaunchIntentForPackage(sourceApp)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 用 LINE 原本的回覆功能送出文字；成功回傳 true */
    fun reply(context: Context, conversationKey: String, text: CharSequence): Boolean {
        val action = replyActions[conversationKey] ?: return false
        val inputs = action.remoteInputs ?: return false
        return runCatching {
            val fill = Intent()
            val results = Bundle()
            inputs.forEach { results.putCharSequence(it.resultKey, text) }
            RemoteInput.addResultsToIntent(inputs, fill, results)
            send(context, action.actionIntent, fill)
        }.onFailure { replyActions.remove(conversationKey) }.isSuccess
    }

    private fun send(context: Context, pi: PendingIntent, fill: Intent?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            pi.send(context, 0, fill, null, null, null, options.toBundle())
        } else {
            pi.send(context, 0, fill)
        }
    }
}
