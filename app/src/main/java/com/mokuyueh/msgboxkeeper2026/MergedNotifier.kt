package com.mokuyueh.msgboxkeeper2026

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.LocusIdCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.LinkPreviewStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import kotlinx.coroutines.flow.first
import com.mokuyueh.msgboxkeeper2026.data.StickerStore

/**
 * 本 APP 在狀態欄顯示的「同一人合併」通知。
 * 每個聊天室都登記成 Android 的「對話」（聯絡人捷徑），三星／Android 才會把通知排在最上方的「對話」區。
 */
object MergedNotifier {
    /** 0.6.1 起改用會響聲、震動的頻道（舊的靜音頻道會移除） */
    private const val CHANNEL_ID = "merged_messages_v2"
    private const val OLD_CHANNEL_ID = "merged_messages"
    private const val TEST_NOTIFICATION_ID = 0x7E57
    private const val TEST_KEY = "msgbox|test"
    private const val MAX_LINES = 6

    private data class Line(
        val sender: String,
        val text: String,
        val time: Long,
        val fromMe: Boolean = false,
        val avatarKey: String? = null,
        val stickerUrl: String? = null,
        /** 1.3.3.1 M3：IG 分享附的縮圖（存在 APP 裡的檔案） */
        val image: com.mokuyueh.msgboxkeeper2026.data.Attachment? = null
    )

    /** IG 好友傳來的訊息附了縮圖：通知裡直接顯示那張圖 */
    private fun imageOf(m: MessageEntity): com.mokuyueh.msgboxkeeper2026.data.Attachment? =
        if (m.fromMe || m.attachments == null || !com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(m.conversationKey)) null
        else com.mokuyueh.msgboxkeeper2026.data.Attachments.decode(m.attachments).firstOrNull { it.isVisual && it.copied }

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_merged),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { enableVibration(true) }
        nm.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** silent = true：只更新內容不響聲（例如回覆之後） */
    suspend fun showConversation(
        context: Context,
        conversationKey: String,
        silent: Boolean = false,
        /** true＝只留對話泡泡，通知欄不顯示（已讀但泡泡還開著） */
        bubbleOnly: Boolean = false
    ) {
        if (!canPost(context)) return
        val recent = AppDatabase.get(context).messageDao()
            .latestInConversation(conversationKey, MAX_LINES)
            .reversed()
        val last = recent.lastOrNull() ?: return
        post(
            context = context,
            id = notificationId(conversationKey),
            conversationKey = conversationKey,
            sourceApp = last.sourceApp,
            title = last.conversationTitle,
            isGroup = last.isGroup,
            lines = recent.map {
                Line(
                    sender = it.sender, text = it.text, time = it.timestamp, fromMe = it.fromMe,
                    avatarKey = AvatarStore.personKey(it.sourceApp, it.sender), stickerUrl = it.stickerUrl,
                    image = imageOf(it)
                )
            },
            silent = silent,
            suppressNotification = bubbleOnly
        )
    }

    /** 這個聊天室的通知目前是否正以對話泡泡顯示（Android 10 以上才有泡泡） */
    fun isBubbled(context: Context, conversationKey: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT < 29) return false
        val id = notificationId(conversationKey)
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .any { ((it.tag == null && it.id == id) || it.tag == conversationKey) && it.notification.flags and Notification.FLAG_BUBBLE != 0 }
    }.getOrDefault(false)

    /**
     * 這個聊天室已讀了（LINE 收掉通知、或你剛回覆）：
     * 正以泡泡顯示的話，泡泡留著、只把通知欄那則藏起來；沒有泡泡就整個收掉。
     */
    suspend fun dismissAsRead(context: Context, conversationKey: String) {
        if (!isBubbled(context, conversationKey)) {
            cancel(context, conversationKey)
            return
        }
        if (isMergedMode(context)) {
            showConversation(context, conversationKey, silent = true, bubbleOnly = true)
            return
        }
        // 單則通知：留下最新那則（帶泡泡）並藏起來，其他的收掉
        val nm = NotificationManagerCompat.from(context)
        val dao = AppDatabase.get(context).messageDao()
        val ids = singlesOf(context, conversationKey)
        val newest = ids.maxOrNull()
        ids.filter { it != newest }.forEach { nm.cancel(conversationKey, it) }
        newest?.let { id ->
            dao.getById(id.toLong())?.let { postSingle(context, it, silent = true, withBubble = true, bubbleOnly = true) }
        }
    }

    /**
     * 測試通知：只顯示，不存進記錄。沒有通知權限時回傳 false。
     * 跟著「合併通知」開關：開啟 → 一則裡有 3 則訊息；關閉 → 3 則各自獨立（只有最後一則響聲）
     */
    fun showTest(context: Context, merged: Boolean): Boolean {
        if (!canPost(context)) return false
        val sender = context.getString(R.string.test_sender)
        val now = System.currentTimeMillis()
        val nm = NotificationManagerCompat.from(context)
        // 先收掉另一種樣式的測試通知
        nm.cancel(TEST_NOTIFICATION_ID)
        (1..3).forEach { nm.cancel(TEST_KEY, TEST_NOTIFICATION_ID + it) }
        if (!merged) {
            // F5：關閉合併通知時，第三則改說「會個別顯示」
            val texts = listOf(R.string.test_msg1, R.string.test_msg2, R.string.test_msg3_single)
            texts.forEachIndexed { i, res ->
                post(
                    context = context,
                    id = TEST_NOTIFICATION_ID + i + 1,
                    conversationKey = TEST_KEY,
                    sourceApp = LineNotificationListener.LINE_PACKAGE,
                    title = sender,
                    isGroup = false,
                    lines = listOf(Line(sender, context.getString(res), now - (2 - i) * 60_000L)),
                    silent = i < texts.lastIndex,
                    openInApp = false,
                    tag = TEST_KEY,
                    withBubble = false
                )
            }
            return true
        }
        post(
            context = context,
            id = TEST_NOTIFICATION_ID,
            conversationKey = TEST_KEY,
            sourceApp = LineNotificationListener.LINE_PACKAGE,
            title = sender,
            isGroup = false,
            lines = listOf(
                Line(sender, context.getString(R.string.test_msg1), now - 120_000),
                Line(sender, context.getString(R.string.test_msg2), now - 60_000),
                Line(sender, context.getString(R.string.test_msg3), now)
            ),
            silent = false,
            openInApp = false
        )
        return true
    }

    /** 收掉這個聊天室的通知：合併的那則，以及「單則通知」模式下的每一則 */
    fun cancel(context: Context, conversationKey: String) {
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(notificationId(conversationKey))
        singlesOf(context, conversationKey).forEach { nm.cancel(conversationKey, it) }
    }

    /** 這個聊天室的通知（或對話泡泡）目前是否還在 */
    fun isShowing(context: Context, conversationKey: String): Boolean = runCatching {
        val id = notificationId(conversationKey)
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .any { (it.tag == null && it.id == id) || it.tag == conversationKey }
    }.getOrDefault(false)

    /** 設定裡的「合併通知」是否開啟 */
    suspend fun isMergedMode(context: Context): Boolean =
        SettingsRepository(context).settings.first().mergedNotifications

    /** 收到新訊息：依設定合併成一則，或每則訊息各自一則 */
    suspend fun showNew(context: Context, conversationKey: String, newMessages: List<MessageEntity>) {
        val nm = NotificationManagerCompat.from(context)
        if (isMergedMode(context)) {
            // 剛從「單則」切回「合併」：先收掉留著的單則通知，避免同一人同時有兩種
            singlesOf(context, conversationKey).forEach { nm.cancel(conversationKey, it) }
            showConversation(context, conversationKey)
            return
        }
        // 剛從「合併」切成「單則」：收掉留著的合併通知
        nm.cancel(notificationId(conversationKey))
        val dao = AppDatabase.get(context).messageDao()
        // 重新從資料庫讀一次：剛存好的附圖（例如 IG 縮圖）才會帶進通知
        val items = newMessages.filter { !it.fromMe && it.id > 0 }
            .map { dao.getById(it.id) ?: it }
            .sortedBy { it.timestamp }
        if (items.isEmpty()) return
        // 先前那則單則通知拿掉泡泡（同一個人只留最新一則有泡泡），不響聲
        singlesOf(context, conversationKey).forEach { oldId ->
            dao.getById(oldId.toLong())?.let { postSingle(context, it, silent = true, withBubble = false) }
        }
        items.forEachIndexed { i, m ->
            postSingle(context, m, silent = false, withBubble = i == items.lastIndex)
        }
    }

    /** 網頁標題抓到後等情況：通知內容更新一次（不響聲） */
    suspend fun refreshSilently(context: Context, conversationKey: String) {
        // 測試通知不在記錄裡：單則測試的編號可能剛好等於某則真實訊息的編號，不能拿去重貼
        if (conversationKey == TEST_KEY) return
        if (isMergedMode(context)) {
            if (isShowing(context, conversationKey)) showConversation(context, conversationKey, silent = true)
            return
        }
        val dao = AppDatabase.get(context).messageDao()
        val ids = singlesOf(context, conversationKey)
        val newest = ids.maxOrNull()
        ids.forEach { id ->
            dao.getById(id.toLong())?.let { postSingle(context, it, silent = true, withBubble = id == newest) }
        }
    }

    /** 「單則通知」模式下，這個聊天室目前顯示中的通知（編號＝訊息編號） */
    private fun singlesOf(context: Context, conversationKey: String): List<Int> = runCatching {
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.tag == conversationKey }
            .map { it.id }
    }.getOrDefault(emptyList())

    private fun postSingle(context: Context, m: MessageEntity, silent: Boolean, withBubble: Boolean, bubbleOnly: Boolean = false) {
        post(
            context = context,
            id = (m.id and 0x7FFFFFFF).toInt(),
            conversationKey = m.conversationKey,
            sourceApp = m.sourceApp,
            title = m.conversationTitle,
            isGroup = m.isGroup,
            lines = listOf(
                Line(
                    sender = m.sender, text = m.text, time = m.timestamp, fromMe = m.fromMe,
                    avatarKey = AvatarStore.personKey(m.sourceApp, m.sender), stickerUrl = m.stickerUrl,
                    image = imageOf(m)
                )
            ),
            silent = silent,
            tag = m.conversationKey,
            withBubble = withBubble,
            suppressNotification = bubbleOnly
        )
    }

    private const val MAX_URL_CHARS = 40
    private const val MAX_TITLE_CHARS = 40

    /**
     * 通知裡顯示的文字：太長的網址只顯示前段加「…」；
     * 已抓到網頁標題的話，下一行附上「（標題）」。記錄裡的原文不受影響。
     */
    private fun displayText(context: Context, text: String): String {
        val links = LinkFinder.findAll(text)
        if (links.isEmpty()) return text
        val sb = StringBuilder()
        var pos = 0
        links.forEach { link ->
            sb.append(text, pos, link.start)
            sb.append(ellipsize(link.text, MAX_URL_CHARS))
            pos = link.end
        }
        sb.append(text, pos, text.length)
        val title = LinkPreviewStore.cached(context, links.first().url)
            ?.takeUnless { LinkPreviewStore.isWeak(it) }?.title?.trim()
        if (!title.isNullOrEmpty()) sb.append("\n(").append(ellipsize(title, MAX_TITLE_CHARS)).append(")")
        return sb.toString()
    }

    /** 通知裡這則訊息的文字；貼圖沒有附文字時補上「傳送了貼圖」 */
    private fun lineText(context: Context, line: Line): String =
        if (line.stickerUrl != null && (line.text.isBlank() || line.text == NotificationParser.STICKER_TEXT)) {
            context.getString(R.string.ig_type_sticker)
        } else displayText(context, line.text)

    /** 這則訊息要顯示的圖（格式、位址）：存好的貼圖，或 IG 分享的縮圖；沒有就是 null */
    private fun pictureOf(context: Context, line: Line): Pair<String, Uri>? {
        line.stickerUrl
            ?.let { StickerStore.existingFile(context, it) }
            ?.let { StickerStore.shareableUri(context, it) }
            ?.let { return "image/png" to it }
        val a = line.image ?: return null
        val uri = com.mokuyueh.msgboxkeeper2026.data.KeepStore.fileOf(context, a)
            ?.let { StickerStore.shareableUri(context, it) } ?: return null
        return (a.mime?.takeIf { m -> m.startsWith("image/") && !m.contains('*') } ?: "image/png") to uri
    }

    private fun ellipsize(s: String, max: Int): String =
        if (s.codePointCount(0, s.length) <= max) s
        else s.substring(0, s.offsetByCodePoints(0, max - 1)) + "…"

    private fun notificationId(conversationKey: String): Int {
        val id = conversationKey.hashCode() and 0x7FFFFFFF
        return if (id == TEST_NOTIFICATION_ID) id + 1 else id
    }

    private fun shortcutId(conversationKey: String): String =
        "conv_" + Integer.toHexString(conversationKey.hashCode())

    @SuppressLint("MissingPermission")
    private fun post(
        context: Context,
        id: Int,
        conversationKey: String,
        sourceApp: String,
        title: String,
        isGroup: Boolean,
        lines: List<Line>,
        silent: Boolean,
        openInApp: Boolean = true,
        /** 單則通知用：以聊天室當標籤，每則訊息各自一個編號 */
        tag: String? = null,
        withBubble: Boolean = true,
        /** 只留泡泡、通知欄不顯示（官方：BubbleMetadata 的 setSuppressNotification） */
        suppressNotification: Boolean = false
    ) {
        if (lines.isEmpty() || !canPost(context)) return

        val me = Person.Builder().setName(context.getString(R.string.notif_me)).build()
        val style = NotificationCompat.MessagingStyle(me)
        if (isGroup) {
            style.setConversationTitle(title)
            style.setGroupConversation(true)
        }
        // 每則訊息附的圖：貼圖，或 IG 分享的縮圖（M3）
        val pictures = lines.map { pictureOf(context, it) }
        // 1.4.4.1 N27：通知收合時，系統會把「同一個人連續訊息裡最後一張圖」放在右側，即使那張圖不是最新一則。
        // 最新一則不是圖時，把最後一張圖以前的訊息標成另一組（key 不同，名字一樣），右側就不會出現舊的圖
        val lastPicture = pictures.indexOfLast { it != null }
        val splitAt = lastPicture.takeIf { i ->
            i in 0 until lines.lastIndex && lines.subList(i, lines.size).all { !it.fromMe && it.sender == lines.last().sender }
        } ?: -1
        lines.forEachIndexed { index, line ->
            // 自己的回覆：發話人留空，系統會顯示成「我」
            val person = if (line.fromMe) null else Person.Builder().setName(line.sender.ifEmpty { "?" }).apply {
                val avatar = line.avatarKey?.let { AvatarStore.load(context, it) } ?: AvatarStore.letterAvatar(line.sender)
                setIcon(IconCompat.createWithBitmap(avatar))
                if (index <= splitAt) setKey("earlier|" + line.sender)
            }.build()
            // N12、N27：附了圖的訊息，系統只顯示圖、不顯示文字；拆成「圖」和「文字」兩則，兩個都看得到
            pictures[index]?.let { (mime, uri) ->
                style.addMessage(NotificationCompat.MessagingStyle.Message("", line.time, person).setData(mime, uri))
            }
            style.addMessage(NotificationCompat.MessagingStyle.Message(lineText(context, line), line.time, person))
        }

        // 登記成「對話」：這樣才會排在通知列最上方，也能長按設成「優先對話」
        val chatAvatar = AvatarStore.load(context, conversationKey)
        // 通知左邊的大頭貼（APP 圖示會由系統縮小放在右下角）：
        // 個人：聊天室頭貼 → 對方的頭貼 → 名字第一個字
        // 群組（N29）：LINE 沒有提供群組頭貼，一律用群組名稱首字，才不會和同一個好友的個人聊天室看起來一樣
        val lastOther = lines.lastOrNull { !it.fromMe }
        val iconAvatar = if (isGroup) AvatarStore.groupIcon(title) else chatAvatar
            ?: lastOther?.avatarKey?.let { AvatarStore.load(context, it) }
            ?: AvatarStore.letterAvatar(title)
        val conversationIcon = IconCompat.createWithAdaptiveBitmap(
            if (isGroup) iconAvatar else AvatarStore.forConversationIcon(iconAvatar)
        )
        val shortcut = shortcutId(conversationKey)
        val openApp = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openInApp) putExtra(MainActivity.EXTRA_CONVERSATION, conversationKey)
        }
        runCatching {
            val info = ShortcutInfoCompat.Builder(context, shortcut)
                .setShortLabel(title.ifEmpty { "?" })
                .setLongLived(true)
                .setCategories(setOf(ShortcutInfo.SHORTCUT_CATEGORY_CONVERSATION))
                .setPerson(Person.Builder().setName(title.ifEmpty { "?" }).setIcon(conversationIcon).build())
                .setLocusId(LocusIdCompat(shortcut))
                .setIcon(conversationIcon)
                .setIntent(openApp)
                .build()
            ShortcutManagerCompat.pushDynamicShortcut(context, info)
        }

        // 點通知本身：打開本 APP 裡這個聊天室
        val contentIntent = PendingIntent.getActivity(
            context, id, openApp,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 「回覆」按鈕：在通知欄打字，交給 LINE 送出
        val replyIntent = Intent(context, ReplyReceiver::class.java)
            .setPackage(context.packageName)
            .putExtra(ReplyReceiver.EXTRA_CONVERSATION, conversationKey)
            .apply { if (tag != null) putExtra(ReplyReceiver.EXTRA_SINGLE_ID, id) }
        val replyPending = PendingIntent.getBroadcast(
            context, id, replyIntent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val replyAction = NotificationCompat.Action.Builder(0, context.getString(R.string.notif_reply), replyPending)
            .addRemoteInput(
                RemoteInput.Builder(ReplyReceiver.KEY_TEXT)
                    .setLabel(context.getString(R.string.notif_reply_hint))
                    .build()
            )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()

        // 「打開LINE」按鈕：直接用 LINE 通知本身的開啟動作；沒有的話就開 LINE
        val openLine: PendingIntent? = LineLauncher.chatIntent(conversationKey)
            ?: LineLauncher.launchIntent(context, sourceApp)?.let {
                PendingIntent.getActivity(
                    context, id xor 0x20000000, it,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }

        // 對話泡泡（Bubbles）：使用者在系統設定允許後，訊息會變成浮在螢幕上的頭貼，點開是聊天室小視窗
        val bubble = if (openInApp && withBubble) {
            val bubbleIntent = Intent(context, BubbleActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(BubbleActivity.uriFor(conversationKey))
            val bubblePending = PendingIntent.getActivity(
                context, id xor 0x10000000, bubbleIntent,
                // 系統規定泡泡用的開啟動作必須是可變動的（MUTABLE）
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            NotificationCompat.BubbleMetadata.Builder(bubblePending, conversationIcon)
                .setDesiredHeight(640)
                .setSuppressNotification(suppressNotification)
                .build()
        } else null

        val last = lines.last()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_msg)
            .setStyle(style)
            .setContentTitle(title)
            .setContentText(lineText(context, last))
            .setWhen(last.time)
            .setShowWhen(true)
            .setNumber(lines.size)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setShortcutId(shortcut)
            .setLocusId(LocusIdCompat(shortcut))
            .setContentIntent(contentIntent)
            .setBubbleMetadata(bubble)
            .apply {
                // G6：Instagram 聊天室多一個「讚」（借用 IG 通知的按鈕）
                if (com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(conversationKey) && LineLauncher.canLike(conversationKey)) {
                    val likeIntent = Intent(context, LikeReceiver::class.java)
                        .setPackage(context.packageName)
                        .putExtra(LikeReceiver.EXTRA_CONVERSATION, conversationKey)
                    val likePending = PendingIntent.getBroadcast(
                        context, id xor 0x08000000, likeIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    addAction(0, context.getString(R.string.ig_like), likePending)
                }
            }
            .addAction(replyAction)
            .apply {
                val isIg = com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(conversationKey)
                setLargeIcon(iconAvatar)
                if (openLine != null) addAction(
                    0,
                    context.getString(if (isIg) R.string.open_ig_button else R.string.open_line_button),
                    openLine
                )
                // 最新一則訊息有網址：加上「開啟連結」按鈕（用預設瀏覽器或對應的 APP 開啟）
                LinkFinder.firstUrl(last.text)?.let { url ->
                    val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val linkIntent = PendingIntent.getActivity(
                        context, id xor 0x40000000, view,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    addAction(0, context.getString(R.string.notif_open_link), linkIntent)
                }
            }
            .setSilent(silent)
            .setAutoCancel(true)
            .build()

        if (tag != null) {
            NotificationManagerCompat.from(context).notify(tag, id, notification)
        } else {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}
