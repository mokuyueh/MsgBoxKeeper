package com.mokuyueh.msgboxkeeper2026

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.LinkPreviewStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.data.StickerStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 在背景接收系統通知；只處理支援的通訊軟體（目前是 LINE） */
class LineNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // 開發者模式的「通知記錄」：所有 APP 都記（和聊天記錄分開存）
        runCatching { NotificationLogger.onPosted(applicationContext, sbn, scope) }
        val isIg = sbn.packageName == com.mokuyueh.msgboxkeeper2026.data.Instagram.PKG
        // G1：Instagram 私訊只在開發者選項開啟測試時收錄
        if (sbn.packageName !in SUPPORTED_APPS && !(isIg && com.mokuyueh.msgboxkeeper2026.data.Instagram.enabled(applicationContext))) return
        val n = sbn.notification ?: return
        // 略過「N 則新訊息」摘要與常駐通知（例如通話中）
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        // 來電／通話中：交給來電提醒處理，不當成訊息
        val callKind = CallMonitor.classify(n)
        if (callKind != CallMonitor.Kind.NONE) {
            CallMonitor.onPosted(applicationContext, sbn, callKind, scope)
            return
        }
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        val parsed = runCatching { NotificationParser.parse(sbn) }.getOrDefault(emptyList())
        if (parsed.isEmpty()) return

        // 記住 LINE 通知的「開啟聊天室」與「回覆」功能，打開LINE 與通知欄回覆會用到
        parsed.map { it.conversationKey }.distinct().forEach {
            LineLauncher.rememberChat(it, n.contentIntent)
            LineLauncher.rememberReply(it, n)
            if (isIg) {
                LineLauncher.rememberLike(it, n)
            }
        }

        // 剛從本 APP 回覆的內容，LINE 可能再發一次通知；不要把它當成對方傳的訊息
        // IG 分得出是誰傳的（自己回的由 insertNew 對到原本那則），不用這個方式，
        // 免得好友剛好傳一樣的話被漏掉
        val items = if (isIg) parsed else parsed.filterNot {
            ReplyReceiver.isEchoOfMyReply(it.conversationKey, it.text)
        }
        if (items.isEmpty()) return

        val app = applicationContext
        scope.launch {
            // 頭貼
            runCatching { NotificationParser.extractAvatars(app, sbn, items) }
                .getOrDefault(emptyList())
                .forEach { AvatarStore.save(app, it.key, it.bitmap) }

            // 一次只處理一則通知，避免 LINE 同時發兩次時被各存一份
            val added = saveLock.withLock {
                AppDatabase.get(app).messageDao().insertNew(items)
            }
            // G11：IG 通知附的縮圖（例如 Reel），收到當下複製一份，聊天室裡才看得到
            // N1：IG 晚一點才更新通知補上縮圖時（沒有新訊息），也補進原本那則訊息
            if (isIg) {
                val thumbs = runCatching { NotificationParser.instagramThumbnails(sbn) }.getOrDefault(emptyMap())
                if (thumbs.isNotEmpty()) {
                    val late = saveIgThumbnails(app, items, thumbs, added.map { it.id }.toSet())
                    if (added.isEmpty()) late.forEach { MergedNotifier.refreshSilently(app, it) }
                }
                fetchReelImageLater(app, n, parsed, added)
            }
            // 貼圖：先下載好，合併通知與 APP 內才能直接顯示
            added.mapNotNull { it.stickerUrl }.distinct().forEach { StickerStore.ensure(app, it) }

            val changedKeys = added.map { it.conversationKey }.distinct()
            // 1.1.13.4 預存原圖：收到「傳送了照片」時，等 LINE 下載好圖片再補存這個聊天室
            added.filter { !it.fromMe && com.mokuyueh.msgboxkeeper2026.data.LineAlbum.isPhotoMessage(it.text) }
                .mapNotNull { com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.chatIdOf(it.conversationKey) }
                .distinct()
                .forEach { com.mokuyueh.msgboxkeeper2026.data.LineAlbum.requestPrefetch(app, it, delayMs = 20_000) }
            if (changedKeys.isEmpty()) {
                // LINE 重發同一則通知（沒有新訊息）：本 APP 的通知還在的話，一樣移除 LINE 的
                hideLineNotificationIfShown(app, sbn, items.map { it.conversationKey }.distinct())
                return@launch
            }

            val dao = AppDatabase.get(app).messageDao()
            // 被隱藏的聊天室有新訊息時重新出現（跟 LINE 一樣）
            changedKeys.forEach { dao.unhideOnNewMessage(it) }

            // 「關閉提醒」的聊天室不跳本 APP 的通知（記錄照存）
            // 合併通知開啟：同一人合成一則；關閉：每則訊息各自一則
            // IG 通知裡也包含自己回的訊息：只有對方傳來的新訊息才跳通知
            changedKeys.filterNot { dao.isMuted(it) }.forEach { key ->
                val incoming = added.filter { it.conversationKey == key && !it.fromMe }
                if (incoming.isNotEmpty()) MergedNotifier.showNew(app, key, incoming)
            }

            hideLineNotificationIfShown(app, sbn, items.map { it.conversationKey }.distinct())

            // 連結預覽：先抓好，聊天室打開就看得到；通知還在的話安靜補上網頁標題
            changedKeys.forEach { key ->
                val urls = added.filter { it.conversationKey == key }
                    .mapNotNull { LinkFinder.firstUrl(it.text) }
                    .distinct()
                    .filter { u -> LinkPreviewStore.cached(app, u)?.let { LinkPreviewStore.isWeak(it) } != false }
                if (urls.isEmpty()) return@forEach
                launch {
                    val gotAny = urls.map { LinkPreviewStore.get(app, it) }.any { it != null }
                    if (gotAny && MergedNotifier.isShowing(app, key)) {
                        MergedNotifier.refreshSilently(app, key)
                    }
                }
            }
        }
    }

    /** 把 IG 通知附的縮圖存進對應的訊息（已經有圖的不動）；回傳補到圖的「舊訊息」所在聊天室 */
    private suspend fun saveIgThumbnails(
        app: android.content.Context,
        items: List<com.mokuyueh.msgboxkeeper2026.data.MessageEntity>,
        thumbs: Map<Long, android.net.Uri>,
        newIds: Set<Long>
    ): Set<String> = saveLock.withLock {
        val dao = AppDatabase.get(app).messageDao()
        val late = mutableSetOf<String>()
        items.filter { !it.fromMe }.forEach { item ->
            val uri = thumbs[item.timestamp] ?: return@forEach
            val saved = item.messageId?.let { dao.getByMessageId(item.sourceApp, it) } ?: return@forEach
            if (saved.attachments != null) return@forEach
            val a = com.mokuyueh.msgboxkeeper2026.data.KeepStore.copyPrivate(app, uri, "image/*") ?: return@forEach
            dao.updateAttachments(saved.id, com.mokuyueh.msgboxkeeper2026.data.Attachments.encode(listOf(a)))
            if (saved.id !in newIds) late.add(saved.conversationKey)
        }
        late
    }

    /**
     * N2（實驗室）：最新一則是好友傳的 Reel、通知又沒附圖時，等 8 秒（IG 可能晚一點才補圖），
     * 還是沒有就從 IG 網頁抓預覽圖。
     */
    private fun fetchReelImageLater(
        app: android.content.Context,
        n: Notification,
        parsed: List<com.mokuyueh.msgboxkeeper2026.data.MessageEntity>,
        added: List<com.mokuyueh.msgboxkeeper2026.data.MessageEntity>
    ) {
        val ig = com.mokuyueh.msgboxkeeper2026.data.Instagram
        if (!ig.webThumb(app)) return
        // 通知裡的 Reel 編號只屬於最新那一則訊息
        val newest = parsed.maxByOrNull { it.timestamp } ?: return
        val target = added.firstOrNull { !it.fromMe && it.messageId == newest.messageId } ?: return
        val url = ig.reelUrl(n.extras?.getString("com.instagram.android.igns.logging.ig_action")) ?: return
        scope.launch {
            kotlinx.coroutines.delay(8_000)
            val dao = AppDatabase.get(app).messageDao()
            if ((dao.getById(target.id) ?: return@launch).attachments != null) {
                ig.setWebResult(app, ig.WEB_HAD_IMAGE)
                return@launch
            }
            when (val r = LinkPreviewStore.instagramImage(app, url)) {
                is LinkPreviewStore.IgImage.Ok -> {
                    val filled = saveLock.withLock {
                        val now = dao.getById(target.id) ?: return@withLock false
                        if (now.attachments != null) return@withLock false
                        val a = com.mokuyueh.msgboxkeeper2026.data.KeepStore.savePrivate(app, r.bitmap) ?: return@withLock false
                        dao.updateAttachments(target.id, com.mokuyueh.msgboxkeeper2026.data.Attachments.encode(listOf(a)))
                        true
                    }
                    ig.setWebResult(app, if (filled) ig.WEB_OK else ig.WEB_HAD_IMAGE)
                    if (filled) MergedNotifier.refreshSilently(app, target.conversationKey)
                }
                LinkPreviewStore.IgImage.NoImage -> ig.setWebResult(app, ig.WEB_NO_IMAGE)
                LinkPreviewStore.IgImage.NoNetwork -> ig.setWebResult(app, ig.WEB_NO_NETWORK)
            }
        }
    }

    /**
     * 把 LINE 原本的這則通知移除，當這則通知裡的每個聊天室都符合以下其中一項：
     * 1.4.6 起每個聊天室各自設定「原通知」要不要保留。原通知關閉時：
     * 1. 本 APP 的通知也關閉：記錄照存，整個聊天室不出現通知
     * 2. 本 APP 的通知開啟：等本 APP 顯示了自己的通知，才移除 LINE 的那則
     */
    private suspend fun hideLineNotificationIfShown(app: android.content.Context, sbn: StatusBarNotification, keys: List<String>) {
        if (keys.isEmpty()) return
        val hideByDefault = SettingsRepository(app).settings.first().hideLineNotifications
        val dao = AppDatabase.get(app).messageDao()
        val allHandled = keys.all { key ->
            val hide = when (dao.sourceNotif(key)) { 1 -> false; 2 -> true; else -> hideByDefault }
            hide && (dao.isMuted(key) || MergedNotifier.isShowing(app, key))
        }
        if (!allHandled) return
        selfCancelled.add(sbn.key)
        runCatching { cancelNotification(sbn.key) }.onFailure { selfCancelled.remove(sbn.key) }
        // LINE 的「N 則新訊息」摘要通知：底下已經沒有其他 LINE 通知時一起移除，避免留下空的摘要
        runCatching {
            val group = sbn.notification?.group ?: return
            val sameGroup = activeNotifications.filter { it.packageName == sbn.packageName && it.notification?.group == group && it.key != sbn.key }
            val children = sameGroup.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            if (children.isEmpty()) sameGroup.forEach { summary ->
                selfCancelled.add(summary.key)
                cancelNotification(summary.key)
            }
        }
    }

    /** 本 APP 自己移除的 LINE 通知：移除時不要連帶收掉本 APP 的通知 */
    private val selfCancelled = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: NotificationListenerService.RankingMap?, reason: Int) {
        NotificationLogger.onRemoved(applicationContext, sbn, reason, scope)
        if (selfCancelled.remove(sbn.key)) return
        onNotificationRemoved(sbn)
    }

    /** LINE 的通知被清掉（例如你已在 LINE 讀過）時，本 APP 的對應通知也一起收掉 */
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName !in SUPPORTED_APPS) return
        // 來電通知消失：接起、掛斷或未接
        CallMonitor.onRemoved(applicationContext, sbn, scope)
        if (sbn.notification?.let { CallMonitor.classify(it) } != CallMonitor.Kind.NONE) return
        val keys = runCatching { NotificationParser.parse(sbn) }.getOrDefault(emptyList())
            .map { it.conversationKey }
            .distinct()
        // 正以對話泡泡顯示的聊天室：泡泡留著，只收通知欄那則
        scope.launch { keys.forEach { MergedNotifier.dismissAsRead(applicationContext, it) } }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val LINE_PACKAGE = "jp.naver.line.android"

        val SUPPORTED_APPS = setOf(LINE_PACKAGE)
        private val saveLock = Mutex()
    }
}
