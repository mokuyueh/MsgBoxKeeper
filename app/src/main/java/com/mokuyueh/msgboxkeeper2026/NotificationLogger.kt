package com.mokuyueh.msgboxkeeper2026

import android.app.Notification
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.FrameLayout
import android.app.Person
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.Instagram
import com.mokuyueh.msgboxkeeper2026.data.NotiLogEntity
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 開發者模式「通知記錄」：把所有 APP 的通知記下來，並保留完整原始資料供偵錯。
 * 和一般聊天記錄分開，不影響首頁與訊息頁。
 */
object NotificationLogger {
    private const val ICON_DIR = "notilog"
    private val lock = Mutex()
    private var lastCleanup = 0L

    /** 還在通知欄上的通知的「點擊動作」：點通知記錄裡的一則時，用它打開那則通知 */
    private val openIntents = java.util.concurrent.ConcurrentHashMap<String, android.app.PendingIntent>()

    /** 通知從通知欄消失：之後點記錄改成開啟該 APP；IG 的另外記下消失的原因（N1 偵錯用） */
    fun onRemoved(context: Context, sbn: StatusBarNotification, reason: Int, scope: CoroutineScope) {
        openIntents.remove(sbn.key)
        if (sbn.packageName != Instagram.PKG) return
        val at = System.currentTimeMillis()
        scope.launch {
            runCatching {
                if (!SettingsRepository(context).settings.first().notiLogTab) return@launch
                val why = when (reason) {
                    1 -> "點開通知"
                    2 -> "手動滑掉"
                    3 -> "全部清除"
                    8, 9 -> "Instagram 自己收掉"
                    10, 11 -> "本 APP 隱藏原本的通知"
                    else -> "其他"
                }
                lock.withLock { appendFollowUp(context, sbn.key, "[${time(at)}] 通知消失：$why（reason=$reason）") }
            }
        }
    }

    private const val FOLLOW_UP_HEADER = "== 通知後續更新 =="
    private const val MAX_FOLLOW_UPS = 20

    /** N1：在這則通知最近一筆記錄的偵錯內容最後面補一行；太多行就不再加 */
    private suspend fun appendFollowUp(context: Context, key: String, line: String) {
        val dao = AppDatabase.get(context).notiLogDao()
        val last = dao.latestByKey(key) ?: return
        val count = last.dump.substringAfter(FOLLOW_UP_HEADER, "").lines().count { it.startsWith("[") }
        if (count >= MAX_FOLLOW_UPS) return
        val base = if (FOLLOW_UP_HEADER in last.dump) last.dump else last.dump.trimEnd('\n') + "\n\n" + FOLLOW_UP_HEADER + "\n"
        dao.updateDump(last.id, base + line + "\n")
    }

    /** N1：這次更新有沒有附圖（全部幾張、最新一則訊息有沒有、讀不讀得到） */
    private fun imageSummary(context: Context, extras: Bundle): String {
        val messages = messageBundles(extras)
        val images = messages.filter { it.getString("type")?.startsWith("image/") == true }
        if (images.isEmpty()) return "沒有附圖"
        val lastTime = messages.maxOf { it.getLong("time") }
        val newest = images.lastOrNull { it.getLong("time") == lastTime } ?: return "附圖 ${images.size} 張，最新一則沒有"
        @Suppress("DEPRECATION")
        val uri = runCatching { newest.getParcelable<Parcelable>("uri") as? android.net.Uri }.getOrNull()
        val size = uri?.let { u -> runCatching { context.contentResolver.openInputStream(u)?.use { it.readBytes().size } }.getOrNull() }
        return "附圖 ${images.size} 張，最新一則有（" + (size?.let { "可讀取 $it bytes" } ?: "無法讀取") + "）"
    }

    /** 打開這則通知（和在通知欄點它一樣）；通知已經不在就回傳 false */
    fun openNotification(key: String): Boolean {
        val pi = openIntents[key] ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                val opts = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                pi.send(null, 0, null, null, null, null, opts.toBundle())
            } else {
                pi.send()
            }
            true
        }.getOrDefault(false)
    }

    fun onPosted(context: Context, sbn: StatusBarNotification, scope: CoroutineScope) {
        if (sbn.packageName == context.packageName) return
        val n = sbn.notification ?: return
        // 「N 則新訊息」這類摘要通知只是外框，不記
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        n.contentIntent?.let { openIntents[sbn.key] = it }
        scope.launch {
            val settings = SettingsRepository(context).settings.first()
            if (!settings.notiLogTab) return@launch
            if (sbn.packageName in settings.notiLogExcluded) return@launch
            val ongoing = n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0
            if (ongoing && !settings.notiLogOngoing) return@launch
            runCatching { save(context, sbn, n, ongoing) }
            cleanup(context, settings.notiLogDays)
        }
    }

    private suspend fun save(context: Context, sbn: StatusBarNotification, n: Notification, ongoing: Boolean) {
        val extras = n.extras ?: Bundle()
        val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString()?.trim().orEmpty()
        val text = displayText(extras)
        if (title.isEmpty() && text.isEmpty()) return
        val label = appLabel(context, sbn.packageName, extras)
        val dump = dump(context, sbn, label)
        val msgTime = contentTime(n, extras)
        val dao = AppDatabase.get(context).notiLogDao()
        lock.withLock {
            val last = dao.latestByKey(sbn.key)
            // 同一則通知重新顯示（例如只是重新排序）：內容與內容時間都一樣就不重複記；
            // 內容一樣但時間不同（例如每次都是「已申請付款。」）是新的一則，照常記錄。
            // 例外：原本沒抓到大圖、更新後才帶大圖（例如 X 先發純文字、稍後補預覽圖）→ 要補上
            val sameContent = last != null && last.title == title && last.text == text && last.msgTime == msgTime
            val imageAppeared = last != null && last.bigPictureFile == null && hasBigImage(extras)
            if (sameContent && !imageAppeared) {
                // N1：IG 同一則通知又更新一次（例如晚一點才補縮圖）：補記在偵錯內容裡
                if (sbn.packageName == Instagram.PKG) {
                    appendFollowUp(context, sbn.key, "[${time(System.currentTimeMillis())}] 通知更新：" + imageSummary(context, extras))
                }
                return
            }
            val icon = saveIcon(context, n)
            val bigPic = saveBigPicture(context, n)
            if (last != null && (ongoing || (sameContent && imageAppeared))) {
                // 常駐通知只留最新狀態；或同一則後來補了大圖 → 原地更新該筆
                last.iconFile?.let { File(iconDir(context), it).delete() }
                last.bigPictureFile?.let { File(iconDir(context), it).delete() }
                val keepTime = if (ongoing) sbn.postTime else last.postTime
                dao.replace(last.id, keepTime, title, text, dump, icon, bigPic, msgTime)
            } else {
                dao.insert(
                    NotiLogEntity(
                        pkg = sbn.packageName,
                        appLabel = label,
                        postTime = sbn.postTime,
                        sbnKey = sbn.key,
                        title = title,
                        text = text,
                        channelId = if (Build.VERSION.SDK_INT >= 26) n.channelId else null,
                        ongoing = ongoing,
                        dump = dump,
                        iconFile = icon,
                        bigPictureFile = bigPic,
                        msgTime = msgTime
                    )
                )
            }
        }
    }

    /** 這則內容本身的時間：對話格式取最後一則訊息的時間，否則用通知的 when */
    private fun contentTime(n: Notification, extras: Bundle): Long {
        val t = messageBundles(extras).lastOrNull()?.getLong("time") ?: 0L
        return if (t > 0) t else n.`when`
    }

    /** 清單上顯示的內容：對話格式取最後一則「發話人：內容」，否則用長文字或一般文字 */
    private fun displayText(extras: Bundle): String {
        val messages = messageBundles(extras)
        if (messages.isNotEmpty()) {
            val last = messages.last()
            val sender = (last.getCharSequence("sender")
                ?: personName(last))?.toString()?.trim()
            val body = last.getCharSequence("text")?.toString()?.trim().orEmpty()
            val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
            if (body.isNotEmpty()) return if (isGroup && !sender.isNullOrEmpty()) "$sender：$body" else body
        }
        return (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
    }

    @Suppress("DEPRECATION")
    private fun messageBundles(extras: Bundle): List<Bundle> =
        runCatching { extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.mapNotNull { it as? Bundle } }
            .getOrNull().orEmpty()

    /** 自訂版面通知（DecoratedCustomViewStyle 等）：把展開版面裡最長的一段文字抽出來當完整內文 */
    private fun customViewText(context: Context, n: Notification): String = runCatching {
        val rv = n.bigContentView ?: n.contentView ?: return ""
        val root = rv.apply(context, FrameLayout(context))
        val texts = mutableListOf<String>()
        collectTexts(root, texts)
        texts.maxByOrNull { it.length }.orEmpty()
    }.getOrNull().orEmpty()

    private fun collectTexts(v: View, out: MutableList<String>) {
        if (v is TextView) {
            val s = v.text?.toString()?.trim()
            if (!s.isNullOrEmpty()) out.add(s)
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), out)
        }
    }

    @Suppress("DEPRECATION")
    private fun personName(b: Bundle): CharSequence? =
        if (Build.VERSION.SDK_INT >= 28) (b.getParcelable<Parcelable>("sender_person") as? Person)?.name else null

    /** APP 名稱：通知裡帶的 APP 資訊，沒有就問系統，再不行就用套件名稱 */
    @Suppress("DEPRECATION")
    fun appLabel(context: Context, pkg: String, extras: Bundle? = null): String {
        val pm = context.packageManager
        val fromExtras = runCatching { extras?.getParcelable<ApplicationInfo>("android.appInfo") }.getOrNull()
        return runCatching { pm.getApplicationLabel(fromExtras ?: pm.getApplicationInfo(pkg, 0)).toString() }
            .getOrDefault(pkg)
    }

    fun iconDir(context: Context) = File(context.filesDir, ICON_DIR).apply { if (!exists()) mkdirs() }

    /** 通知右側的大圖（多半是頭貼）縮成小圖存起來 */
    private fun saveIcon(context: Context, n: Notification): String? = runCatching {
        val icon: Icon = n.getLargeIcon() ?: return null
        val d = icon.loadDrawable(context) ?: return null
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(bmp))
        val name = UUID.randomUUID().toString() + ".png"
        File(iconDir(context), name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        name
    }.getOrNull()

    /** 這則通知目前是否帶有大圖欄位 */
    @Suppress("DEPRECATION")
    private fun hasBigImage(extras: Bundle): Boolean =
        extras.get(Notification.EXTRA_PICTURE) != null || extras.get("android.pictureIcon") != null

    /** 展開時顯示的大圖（BigPictureStyle）：android.picture（Bitmap）或 android.pictureIcon（Icon），縮到合理大小存起來 */
    @Suppress("DEPRECATION")
    private fun saveBigPicture(context: Context, n: Notification): String? = runCatching {
        val extras = n.extras ?: return null
        var bmp: Bitmap? = extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
        if (bmp == null) {
            val d = (extras.getParcelable("android.pictureIcon") as? Icon)?.loadDrawable(context)
            if (d != null && d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                val b = Bitmap.createBitmap(d.intrinsicWidth, d.intrinsicHeight, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, d.intrinsicWidth, d.intrinsicHeight)
                d.draw(Canvas(b))
                bmp = b
            }
        }
        val src = bmp ?: return null
        val out = if (src.width > 1080) Bitmap.createScaledBitmap(src, 1080, src.height * 1080 / src.width, true) else src
        val name = "bp_" + UUID.randomUUID().toString() + ".png"
        File(iconDir(context), name).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 90, it) }
        name
    }.getOrNull()

    /** 超過保留天數的記錄自動刪除（最多每小時檢查一次） */
    suspend fun cleanup(context: Context, days: Int, force: Boolean = false) = withContext(Dispatchers.IO) {
        if (days <= 0) return@withContext  // 永不：不自動清除
        val now = System.currentTimeMillis()
        if (!force && now - lastCleanup < 60 * 60 * 1000L) return@withContext
        lastCleanup = now
        val before = now - days.coerceAtLeast(1) * 24L * 60 * 60 * 1000
        val dao = AppDatabase.get(context).notiLogDao()
        dao.iconsOlderThan(before).forEach { File(iconDir(context), it).delete() }
        dao.bigPicsOlderThan(before).forEach { File(iconDir(context), it).delete() }
        dao.deleteOlderThan(before)
    }

    suspend fun delete(context: Context, item: NotiLogEntity) = withContext(Dispatchers.IO) {
        item.iconFile?.let { File(iconDir(context), it).delete() }
        item.bigPictureFile?.let { File(iconDir(context), it).delete() }
        AppDatabase.get(context).notiLogDao().deleteById(item.id)
    }

    /** 清除某個 APP 的所有通知記錄 */
    suspend fun clearApp(context: Context, pkg: String) = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(context).notiLogDao()
        dao.iconsOfApp(pkg).forEach { File(iconDir(context), it).delete() }
        dao.bigPicsOfApp(pkg).forEach { File(iconDir(context), it).delete() }
        dao.deleteApp(pkg)
    }

    /** 清除所有通知記錄（首頁與訊息頁的記錄不受影響） */
    suspend fun clearAll(context: Context) = withContext(Dispatchers.IO) {
        AppDatabase.get(context).notiLogDao().deleteAll()
        iconDir(context).listFiles()?.forEach { it.delete() }
    }

    // ── 偵錯資訊：把通知的原始資料整理成文字 ──

    private fun time(ms: Long) = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.US).format(Date(ms))

    @Suppress("DEPRECATION")
    fun dump(context: Context, sbn: StatusBarNotification, label: String): String {
        val n = sbn.notification
        val e = n.extras ?: Bundle()
        val sb = StringBuilder()
        fun line(k: String, v: Any?) { sb.append(k).append(": ").append(v ?: "（無）").append('\n') }
        sb.append("== 基本資料 ==\n")
        line("APP", "$label (${sbn.packageName})")
        line("時間 postTime", time(sbn.postTime))
        line("通知時間 when", if (n.`when` > 0) time(n.`when`) else null)
        line("key", sbn.key)
        line("id", sbn.id)
        line("tag", sbn.tag)
        if (Build.VERSION.SDK_INT >= 26) {
            line("通知類別 channel", n.channelId)
            line("shortcutId", n.shortcutId)
        }
        line("category", n.category)
        line("group", n.group)
        line("sortKey", n.sortKey)
        val flags = buildList {
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) add("常駐 ONGOING")
            if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) add("前景服務 FOREGROUND_SERVICE")
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) add("群組摘要 GROUP_SUMMARY")
            if (n.flags and Notification.FLAG_AUTO_CANCEL != 0) add("點了就消失 AUTO_CANCEL")
            if (n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0) add("只響一次 ONLY_ALERT_ONCE")
            if (Build.VERSION.SDK_INT >= 29 && n.flags and Notification.FLAG_BUBBLE != 0) add("泡泡 BUBBLE")
        }
        line("flags", "0x" + Integer.toHexString(n.flags) + if (flags.isEmpty()) "" else "（" + flags.joinToString("、") + "）")
        line("樣式 template", e.getString(Notification.EXTRA_TEMPLATE))
        line("有點擊動作 contentIntent", n.contentIntent != null)
        line("有大圖 largeIcon", n.getLargeIcon() != null)

        val messages = messageBundles(e)
        if (messages.isNotEmpty()) {
            sb.append("\n== 對話內容 MessagingStyle ==\n")
            line("對話標題 conversationTitle", e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE))
            line("是群組 isGroupConversation", e.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION))
            messages.forEach { m ->
                val t = m.getLong("time")
                val sender = m.getCharSequence("sender") ?: personName(m) ?: "（自己）"
                sb.append("[").append(if (t > 0) time(t) else "?").append("] ")
                    .append(sender).append("：").append(m.getCharSequence("text") ?: "")
                m.getString("type")?.let { sb.append("  (附件 ").append(it).append(")") }
                // G11：附件縮圖本 APP 讀不讀得到
                val thumbUri = runCatching {
                    if (Build.VERSION.SDK_INT >= 33) m.getParcelable("uri", android.net.Uri::class.java)
                    else m.getParcelable<android.net.Uri>("uri")
                }.getOrNull()
                thumbUri?.let { u ->
                    val r = runCatching {
                        context.contentResolver.openInputStream(u)?.use { it.readBytes().size }
                    }
                    sb.append("  [縮圖 ").append(
                        r.getOrNull()?.let { "可讀取 $it bytes" } ?: ("無法讀取：" + (r.exceptionOrNull()?.javaClass?.simpleName ?: "null"))
                    ).append("]")
                }
                sb.append('\n')
            }
        }

        val actions = n.actions.orEmpty()
        if (actions.isNotEmpty()) {
            sb.append("\n== 按鈕 Actions ==\n")
            actions.forEachIndexed { i, a ->
                sb.append(i + 1).append(". ").append(a.title ?: "（無標題）")
                val inputs = a.remoteInputs.orEmpty()
                if (inputs.isNotEmpty()) sb.append("（有輸入框：").append(inputs.joinToString { it.resultKey }).append("）")
                if (Build.VERSION.SDK_INT >= 28 && a.semanticAction != 0) sb.append("  semanticAction=").append(a.semanticAction)
                sb.append('\n')
            }
        }

        sb.append("\n== 全部原始欄位 extras（").append(e.keySet().size).append("） ==\n")
        e.keySet().sorted().forEach { k ->
            val v = runCatching { e.get(k) }.getOrElse { "（讀不到：${it.javaClass.simpleName}）" }
            sb.append(k).append(" = ").append(describe(v, 0)).append('\n')
        }
        return sb.toString()
    }

    @Suppress("DEPRECATION")
    private fun describe(v: Any?, depth: Int): String = when {
        v == null -> "null"
        depth > 3 -> v.javaClass.simpleName
        v is CharSequence -> v.toString()
        v is Bitmap -> "［圖片 ${v.width}×${v.height}］"
        v is Icon -> "［圖示］"
        Build.VERSION.SDK_INT >= 28 && v is Person -> "Person(name=${v.name}, key=${v.key}, uri=${v.uri})"
        v is Bundle -> v.keySet().sorted().joinToString(", ", "{", "}") { k ->
            k + "=" + describe(runCatching { v.get(k) }.getOrNull(), depth + 1)
        }
        v is Array<*> -> v.joinToString(", ", "[", "]") { describe(it, depth + 1) }
        v is IntArray -> v.joinToString(", ", "[", "]")
        v is LongArray -> v.joinToString(", ", "[", "]")
        v is BooleanArray -> v.joinToString(", ", "[", "]")
        v is List<*> -> v.joinToString(", ", "[", "]") { describe(it, depth + 1) }
        v is ApplicationInfo -> "ApplicationInfo(${v.packageName})"
        else -> v.toString()
    }
}
