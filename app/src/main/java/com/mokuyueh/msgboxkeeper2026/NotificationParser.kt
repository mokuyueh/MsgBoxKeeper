package com.mokuyueh.msgboxkeeper2026

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import com.mokuyueh.msgboxkeeper2026.data.labelFor
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity

/**
 * 把一則通知拆解成訊息記錄。
 *
 * LINE 的訊息通知裡，除了畫面上看得到的標題與內文，還附有幾個隱藏欄位：
 * - line.chat.id：聊天室編號（同一個人 / 群組永遠相同，改名也不變）
 * - line.message.id：這則訊息的編號（用來判斷重複）
 * - line.sticker.url：貼圖的圖片網址（貼圖訊息才有）
 * 群組訊息：副標題（或對話標題）是群組名稱，標題是「群組名稱：發話人」。
 */
object NotificationParser {

    private const val LINE_CHAT_ID = "line.chat.id"
    private const val LINE_MESSAGE_ID = "line.message.id"
    private const val LINE_STICKER_URL = "line.sticker.url"
    private const val AVATAR_SIZE = 192

    /** LINE 沒有附文字的貼圖，記錄裡用這個代替 */
    const val STICKER_TEXT = "[Sticker]"

    fun parse(sbn: StatusBarNotification): List<MessageEntity> {
        val n = sbn.notification ?: return emptyList()
        val extras = n.extras
        // G2：Instagram 私訊（開發者選項開啟測試時才會傳進來）
        if (sbn.packageName == com.mokuyueh.msgboxkeeper2026.data.Instagram.PKG) return parseInstagram(sbn, n)
        val chatId = extras.stringOrNull(LINE_CHAT_ID)
        // LINE 的聊天訊息一定帶著聊天室編號；沒有編號的是 LINE 自己的系統通知
        // （例如 LINE Pay「已申請付款。」），不收進首頁與訊息頁（通知記錄另外照常記錄）
        if (chatId == null && sbn.packageName == LineNotificationListener.LINE_PACKAGE) return emptyList()
        return if (chatId != null) parseLine(sbn, n, extras, chatId) else parseGeneric(sbn, n, extras)
    }

    /** LINE 聊天訊息 */
    private fun parseLine(sbn: StatusBarNotification, n: Notification, extras: Bundle, chatId: String): List<MessageEntity> {
        val pkg = sbn.packageName
        val title = extras.textOrEmpty(Notification.EXTRA_TITLE)
        var text = extras.textOrEmpty(Notification.EXTRA_BIG_TEXT).ifEmpty { extras.textOrEmpty(Notification.EXTRA_TEXT) }
        if (text.isEmpty()) {
            // 少數情況內文只放在對話樣式裡
            text = runCatching {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
                    ?.messages?.lastOrNull()?.text?.toString()?.trim()
            }.getOrNull().orEmpty()
        }
        val stickerUrl = extras.stringOrNull(LINE_STICKER_URL)
        if (title.isEmpty() || (text.isEmpty() && stickerUrl == null)) return emptyList()

        val groupName = extras.textOrEmpty(Notification.EXTRA_SUB_TEXT)
            .ifEmpty { extras.textOrEmpty(Notification.EXTRA_CONVERSATION_TITLE) }
        val isGroup = groupName.isNotEmpty()
        val sender = if (isGroup) groupSender(title, groupName, n.tickerText?.toString().orEmpty(), text) else title

        return listOf(
            MessageEntity(
                sourceApp = pkg,
                conversationKey = "$pkg|chat|$chatId",
                conversationTitle = if (isGroup) groupName else title,
                isGroup = isGroup,
                sender = sender,
                text = text.ifEmpty { STICKER_TEXT },
                timestamp = if (n.`when` > 0) n.`when` else sbn.postTime,
                messageId = extras.stringOrNull(LINE_MESSAGE_ID),
                stickerUrl = stickerUrl
            )
        )
    }

    /**
     * G2：Instagram 私訊。只收「ig_direct」類別的對話式通知；用 thread_id 分聊天室；
     * 自己回的（發話人編號和「自己」相同）記在右側；每則訊息用「聊天室＋時間＋發話人」當編號，避免重複存。
     */
    private fun parseInstagram(sbn: StatusBarNotification, n: Notification): List<MessageEntity> {
        val ig = com.mokuyueh.msgboxkeeper2026.data.Instagram
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && n.channelId != ig.CHANNEL_DIRECT) return emptyList()
        val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
            ?: return emptyList()
        if (style.messages.isEmpty()) return emptyList()
        val shortcut = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) n.shortcutId else null
        val thread = ig.threadIdOf(sbn.tag, shortcut) ?: return emptyList()
        val key = ig.keyOf(thread)
        val me = style.user
        val meKey = me.key
        val meName = me.name?.toString()?.trim().orEmpty()
        val isGroup = style.isGroupConversation
        val title = n.extras.textOrEmpty(Notification.EXTRA_TITLE)
        val conversationName = style.conversationTitle?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: style.messages.lastOrNull { !isMine(it.person, meKey, meName) }?.person?.name?.toString()?.trim()
            ?: title
        if (conversationName.isEmpty()) return emptyList()
        // G9：GIF、Reel、相片等沒有文字時，依通知類別顯示「傳送了 GIF」這類文字
        val category = n.extras.getString("push_category")
        // G11：附件縮圖（例如 Reel 縮圖）以「時間」對到同一則文字訊息
        val imageTimes = style.messages
            .filter { it.dataUri != null && it.dataMimeType?.startsWith("image/") == true }
            .map { if (it.timestamp > 0) it.timestamp else sbn.postTime }
            .toSet()
        val textTimes = style.messages
            .filter { !it.text?.toString()?.trim().isNullOrEmpty() }
            .map { if (it.timestamp > 0) it.timestamp else sbn.postTime }
            .toSet()
        return style.messages.mapNotNull { m ->
            val time = if (m.timestamp > 0) m.timestamp else sbn.postTime
            var text = m.text?.toString()?.trim().orEmpty()
            if (text.isEmpty()) {
                // 只有圖、同一時間也沒有文字訊息：用類別文字代替，避免整則漏掉
                val isImage = m.dataUri != null && m.dataMimeType?.startsWith("image/") == true
                val isLastWithCategory = category != null && m === style.messages.last()
                if (time in textTimes || (!isImage && !isLastWithCategory)) return@mapNotNull null
                text = ig.labelFor(category, image = isImage)
            }
            val mine = isMine(m.person, meKey, meName)
            val sender = if (mine) meName.ifEmpty { "me" } else m.person?.name?.toString()?.trim().orEmpty().ifEmpty { conversationName }
            MessageEntity(
                sourceApp = ig.PKG,
                conversationKey = key,
                conversationTitle = conversationName,
                isGroup = isGroup,
                sender = sender,
                text = text,
                timestamp = time,
                messageId = "ig:$thread:$time:" + (if (mine) "me" else (m.person?.key ?: sender)),
                fromMe = mine
            )
        }
    }

    /** G11：IG 通知裡附的縮圖：訊息編號 → 圖片位址（收到當下要立刻複製，之後就讀不到了） */
    fun instagramThumbnails(sbn: StatusBarNotification): Map<Long, android.net.Uri> {
        val n = sbn.notification ?: return emptyMap()
        val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
            ?: return emptyMap()
        return style.messages
            .filter { it.dataUri != null && it.dataMimeType?.startsWith("image/") == true }
            .associate { (if (it.timestamp > 0) it.timestamp else sbn.postTime) to it.dataUri!! }
    }

    private fun isMine(p: androidx.core.app.Person?, meKey: String?, meName: String): Boolean = when {
        p == null -> true
        meKey != null && p.key == meKey -> true
        p.key == null && meName.isNotEmpty() && p.name?.toString()?.trim() == meName -> true
        else -> false
    }

    /** 群組裡的發話人：標題是「群組名稱：發話人」，把群組名稱去掉；不行的話改看跑馬燈文字「發話人: 內容」 */
    private fun groupSender(title: String, groupName: String, ticker: String, text: String): String {
        val separators = charArrayOf(' ', ':', '：', '-', '－', '|')
        if (title.startsWith(groupName)) {
            val rest = title.removePrefix(groupName).trimStart(*separators).trim()
            if (rest.isNotEmpty()) return rest
        }
        if (text.isNotEmpty() && ticker.endsWith(text)) {
            val rest = ticker.removeSuffix(text).trimEnd(*separators).trim()
            if (rest.isNotEmpty()) return rest
        }
        return title
    }

    /** 其他格式的通知（之後支援其他通訊軟體時也會用到） */
    private fun parseGeneric(sbn: StatusBarNotification, n: Notification, extras: Bundle): List<MessageEntity> {
        val pkg = sbn.packageName
        val title = extras.textOrEmpty(Notification.EXTRA_TITLE)

        val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
        if (style != null && style.messages.isNotEmpty()) {
            val isGroup = style.isGroupConversation
            val groupName = style.conversationTitle?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: title
            val anyHasPerson = style.messages.any { it.person != null }

            return style.messages.mapNotNull { m ->
                val text = m.text?.toString()?.trim().orEmpty()
                if (text.isEmpty()) return@mapNotNull null
                if (m.person == null && anyHasPerson) return@mapNotNull null
                val sender = m.person?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: title
                if (sender.isEmpty()) return@mapNotNull null
                val conversationName = if (isGroup) groupName.ifEmpty { sender } else sender
                MessageEntity(
                    sourceApp = pkg,
                    conversationKey = keyOf(pkg, isGroup, conversationName),
                    conversationTitle = conversationName,
                    isGroup = isGroup,
                    sender = sender,
                    text = text,
                    timestamp = if (m.timestamp > 0) m.timestamp else sbn.postTime
                )
            }
        }

        val text = extras.textOrEmpty(Notification.EXTRA_BIG_TEXT).ifEmpty { extras.textOrEmpty(Notification.EXTRA_TEXT) }
        if (title.isEmpty() || text.isEmpty()) return emptyList()
        val groupName = extras.textOrEmpty(Notification.EXTRA_CONVERSATION_TITLE)
            .ifEmpty { extras.textOrEmpty(Notification.EXTRA_SUB_TEXT) }
        val isGroup = groupName.isNotEmpty()
        val sender = if (isGroup) groupSender(title, groupName, n.tickerText?.toString().orEmpty(), text) else title
        val conversationName = if (isGroup) groupName else title
        return listOf(
            MessageEntity(
                sourceApp = pkg,
                conversationKey = keyOf(pkg, isGroup, conversationName),
                conversationTitle = conversationName,
                isGroup = isGroup,
                sender = sender,
                text = text,
                timestamp = if (n.`when` > 0) n.`when` else sbn.postTime
            )
        )
    }

    data class AvatarImage(val key: String, val bitmap: Bitmap)

    /**
     * 從通知取出頭貼：通知右側的大圖是「發話人」的頭貼（群組裡也是發話人本人）。
     * 個人聊天時同時當作聊天室的頭貼。
     */
    fun extractAvatars(context: Context, sbn: StatusBarNotification, messages: List<MessageEntity>): List<AvatarImage> {
        val n = sbn.notification ?: return emptyList()
        val last = messages.lastOrNull() ?: return emptyList()
        val result = mutableListOf<AvatarImage>()

        // 對話樣式裡每位發話者的頭貼（其他 APP 可能會用到）
        val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
        style?.messages?.forEach { m ->
            val name = m.person?.name?.toString()?.trim().orEmpty()
            val icon = m.person?.icon
            if (name.isNotEmpty() && icon != null) {
                runCatching { icon.loadDrawable(context)?.let { toBitmap(it) } }.getOrNull()?.let {
                    result.add(AvatarImage(AvatarStore.personKey(sbn.packageName, name), it))
                }
            }
        }

        val large = runCatching { n.getLargeIcon()?.loadDrawable(context)?.let { toBitmap(it) } }.getOrNull()
        if (large != null && com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(last.conversationKey)) {
            // IG：大頭貼是對方（聊天室）的頭貼，就算最後一則是自己回的也一樣
            val other = messages.lastOrNull { !it.fromMe }
            if (other != null) result.add(AvatarImage(AvatarStore.personKey(other.sourceApp, other.sender), large))
            if (!last.isGroup) result.add(AvatarImage(last.conversationKey, large))
            return result.distinctBy { it.key }
        }
        if (large != null) {
            result.add(AvatarImage(AvatarStore.personKey(last.sourceApp, last.sender), large))
            if (!last.isGroup) result.add(AvatarImage(last.conversationKey, large))
        }
        return result.distinctBy { it.key }
    }

    private fun toBitmap(drawable: Drawable): Bitmap =
        drawable.toBitmap(AVATAR_SIZE, AVATAR_SIZE, Bitmap.Config.ARGB_8888)

    private fun keyOf(pkg: String, isGroup: Boolean, name: String): String =
        pkg + "|" + (if (isGroup) "g" else "u") + "|" + name

    private fun Bundle.textOrEmpty(key: String): String =
        getCharSequence(key)?.toString()?.trim().orEmpty()

    private fun Bundle.stringOrNull(key: String): String? =
        runCatching { get(key)?.toString()?.trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
}
