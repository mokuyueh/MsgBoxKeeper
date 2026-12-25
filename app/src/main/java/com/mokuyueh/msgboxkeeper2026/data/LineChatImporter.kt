package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.net.Uri
import com.mokuyueh.msgboxkeeper2026.LineNotificationListener
import com.mokuyueh.msgboxkeeper2026.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * 匯入 LINE 的「匯出聊天記錄」文字檔。支援 LINE 在繁中、簡中、日、韓、英、泰文介面匯出的檔案，
 * 自動辨認語言（標題、日期行、照片等標示的寫法各語言不同）。以繁中為例，格式：
 *   [LINE] 與☆張翔翔★的聊天記錄      ← 個人（有「與」）；群組是「[LINE] 群組名稱的聊天記錄」
 *   儲存日期：2026/10/22 02:53
 *   （空行）
 *   2019/10/8（週二）                 ← 每天一行日期
 *   18:32<Tab>☆張翔翔★<Tab>[照片]       ← 時:分、發話人、內容
 *   第二行起沒有時間與名字的，是同一則訊息的後續（中間可能有空白行）
 */
object LineChatImporter {

    data class Item(val time: Long, val sender: String, val text: String)

    class Parsed(
        val title: String,
        val isGroup: Boolean,
        val items: List<Item>,
        /** 發話人，依訊息數多到少 */
        val senders: List<String>
    ) {
        val firstTime: Long get() = items.firstOrNull()?.time ?: 0
        val lastTime: Long get() = items.lastOrNull()?.time ?: 0
    }

    class Result(val added: Int, val skipped: Int)

    /** 第一行標題：各語言的個人聊天／群組寫法（第 1 組＝名稱；isGroup 依寫法判斷） */
    private class Header(val regex: Regex, val isGroup: (MatchResult) -> Boolean)
    private val HEADERS = listOf(
        // 繁中：[LINE] 與X的聊天記錄／[LINE] X的聊天記錄
        Header(Regex("^\\[LINE\\]\\s*與(.+?)的聊天(記錄)?\\s*$")) { false },
        Header(Regex("^\\[LINE\\]\\s*(.+?)的聊天(記錄)?\\s*$")) { true },
        // 簡中：[LINE] 与X的对话／[LINE] X的对话
        Header(Regex("^\\[LINE\\]\\s*与(.+?)的(对话|聊天记录)\\s*$")) { false },
        Header(Regex("^\\[LINE\\]\\s*(.+?)的(对话|聊天记录)\\s*$")) { true },
        // 日文：[LINE] Xとのトーク履歴／[LINE] Xのトーク履歴
        Header(Regex("^\\[LINE\\]\\s*(.+?)とのトーク(履歴)?\\s*$")) { false },
        Header(Regex("^\\[LINE\\]\\s*(.+?)のトーク(履歴)?\\s*$")) { true },
        // 韓文：[LINE] X님과의 대화 내용／[LINE] X 그룹의 대화 내용
        Header(Regex("^\\[LINE\\]\\s*(.+?)님과의 대화( 내용)?\\s*$")) { false },
        Header(Regex("^\\[LINE\\]\\s*(.+?)\\s*그룹의 대화( 내용)?\\s*$")) { true },
        Header(Regex("^\\[LINE\\]\\s*(.+?)의 대화( 내용)?\\s*$")) { true },
        // 泰文：[LINE] ประวัติการแชทกับ X／[LINE] ประวัติการแชทของ X
        Header(Regex("^\\[LINE\\]\\s*ประวัติการแชทกับ\\s*(.+?)\\s*$")) { false },
        Header(Regex("^\\[LINE\\]\\s*ประวัติการแชทของ\\s*(.+?)\\s*$")) { true },
        Header(Regex("^\\[LINE\\]\\s*การแชทกับ\\s*(.+?)\\s*$")) { false },
        // 英文（前面沒有 [LINE]）：Chat history with X／Chat history in "X"
        Header(Regex("^(?:\\[LINE\\]\\s*)?Chat history with (.+?)\\s*$")) { false },
        Header(Regex("^(?:\\[LINE\\]\\s*)?Chat history in \"(.+)\"\\s*$")) { true }
    )

    /** 每天一行的日期：年／月／日的順序各語言不同 */
    private class DateLine(val regex: Regex, val y: Int, val m: Int, val d: Int)
    private val DATES = listOf(
        // 繁中 2019/10/8（週二）、簡中 2025/8/25周一、日文 2025/8/25(月)
        DateLine(Regex("^(\\d{4})/(\\d{1,2})/(\\d{1,2})\\s*(（[^）]+）|\\([^)]+\\)|周.|星期.)\\s*$"), 1, 2, 3),
        // 韓文 2025. 8. 25. (월)
        DateLine(Regex("^(\\d{4})\\.\\s*(\\d{1,2})\\.\\s*(\\d{1,2})\\.\\s*\\([^)]+\\)\\s*$"), 1, 2, 3),
        // 泰文 จ. 25/8/2025（日／月／年）
        DateLine(Regex("^[^\\d\\s]{1,4}\\.\\s+(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s*$"), 3, 2, 1),
        // 英文 Mon, 8/25/2025（月／日／年）
        DateLine(Regex("^[A-Za-z]{2,4},\\s*(\\d{1,2})/(\\d{1,2})/(\\d{4})\\s*$"), 3, 1, 2)
    )
    private val MESSAGE = Regex("^(\\d{1,2}):(\\d{2})\\t([^\\t]*)\\t(.*)$")
    /** 只有一個 Tab 的系統訊息（例如「某某已收回訊息」「某某加入群組」）：沒有發話人 */
    private val SYSTEM = Regex("^(\\d{1,2}):(\\d{2})\\t(.+)$")
    /** 匯出檔裡的照片、貼圖等標示：[照片]、[貼圖]、[照片]x7 */
    private val MEDIA_TAG = Regex("^\\[[^\\]]{1,16}\\](x\\d+)?$")
    /** 會合併的「檔案類」標示（同一人同一分鐘連續傳的合成一則，例如 [照片]x7），六種語言 */
    private val MERGEABLE = setOf(
        "[照片]", "[影片]", "[视频]", "[写真]", "[動画]", "[사진]", "[동영상]",
        "[รูป]", "[วิดีโอ]", "[Photo]", "[Video]"
    )
    /** 照片、貼圖、影片、禮物等標示：和 APP 從通知收到的「傳送了照片」等視為同一則（六種語言） */
    private val MEDIA_WORDS = listOf(
        "照片", "貼圖", "影片", "相片", "禮物", "贴图", "视频", "礼物",
        "写真", "スタンプ", "動画", "プレゼント",
        "사진", "스티커", "동영상", "선물",
        "รูป", "สติกเกอร์", "วิดีโอ", "ของขวัญ",
        "Sticker", "sticker", "photo", "Photo", "video", "Video", "gift", "Gift"
    )
    private const val PREFS = "line_import"

    /** 讀取並解析匯出檔；不是 LINE 匯出檔會丟出錯誤 */
    suspend fun parse(context: Context, uri: Uri): Parsed = withContext(Dispatchers.IO) {
        val raw = (context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open"))
            .use { it.readBytes().toString(Charsets.UTF_8) }
        parseText(raw)
    }

    /** 直接解析文字（從分享收到的是文字而不是檔案時用） */
    fun parseText(text: String): Parsed {
        val raw = text.removePrefix("\uFEFF")
        val lines = raw.split(Regex("\\r?\\n"))
        val first = lines.firstOrNull()?.trim().orEmpty()
        var isGroup = false
        var title: String? = null
        for (h in HEADERS) {
            val m = h.regex.find(first) ?: continue
            isGroup = h.isGroup(m)
            title = m.groupValues[1].trim()
            break
        }
        if (title.isNullOrEmpty()) throw IllegalArgumentException("Not a LINE export")

        val rawItems = mutableListOf<Triple<Long, String, StringBuilder>>()
        var day: Calendar? = null
        var pendingBlank = 0
        for (line in lines.drop(1)) {
            val date = parseDate(line)
            if (date != null) {
                day = date
                pendingBlank = 0
                continue
            }
            val currentDay = day
            val msg = MESSAGE.find(line)
            val sys = if (msg == null) SYSTEM.find(line) else null
            if ((msg != null || sys != null) && currentDay != null) {
                val g = (msg ?: sys)!!.groupValues
                val t = (currentDay.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, g[1].toInt())
                    set(Calendar.MINUTE, g[2].toInt())
                }.timeInMillis
                // 系統訊息沒有發話人（存檔時會用聊天室名稱）
                if (msg != null) rawItems.add(Triple(t, g[3].trim(), StringBuilder(g[4])))
                else rawItems.add(Triple(t, "", StringBuilder(g[3])))
                pendingBlank = 0
                continue
            }
            // 同一則訊息的後續行（空白行先記著，後面還有文字才補回去）
            val current = rawItems.lastOrNull() ?: continue
            if (line.isBlank()) {
                pendingBlank++
            } else {
                repeat(pendingBlank + 1) { current.third.append('\n') }
                current.third.append(line)
                pendingBlank = 0
            }
        }

        // 同一人、同一分鐘連續傳的照片／影片合成一則：[照片]x7
        val merged = mutableListOf<Item>()
        var i = 0
        while (i < rawItems.size) {
            val (t, sender, sb) = rawItems[i]
            val text = sb.toString().trimEnd()
            var count = 1
            if (text in MERGEABLE) {
                while (i + count < rawItems.size) {
                    val next = rawItems[i + count]
                    if (next.first == t && next.second == sender && next.third.toString().trimEnd() == text) count++ else break
                }
            }
            merged.add(Item(t, sender, if (count > 1) "${text}x$count" else unwrapCard(text)))
            i += count
        }

        // 同一分鐘內的訊息加上秒數，保持原本的先後順序
        val ordered = mutableListOf<Item>()
        var lastMinute = Long.MIN_VALUE
        var k = 0
        merged.forEach { item ->
            if (item.time == lastMinute) k++ else { k = 0; lastMinute = item.time }
            ordered.add(item.copy(time = item.time + minOf(k, 59) * 1000L))
        }

        val senders = ordered.filter { it.sender.isNotEmpty() }
            .groupingBy { it.sender }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        return Parsed(title, isGroup, ordered, senders)
    }

    /** 日期行轉成當天 0 點（一律用西元；泰文若是佛曆年份就換算回西元） */
    private fun parseDate(line: String): Calendar? {
        for (d in DATES) {
            val m = d.regex.find(line) ?: continue
            var year = m.groupValues[d.y].toInt()
            if (year > 2400) year -= 543
            val month = m.groupValues[d.m].toInt()
            val dayOfMonth = m.groupValues[d.d].toInt()
            if (month !in 1..12 || dayOfMonth !in 1..31) continue
            return java.util.GregorianCalendar().apply {
                clear()
                set(year, month - 1, dayOfMonth)
            }
        }
        return null
    }

    /** 上次選的「我」的名字 */
    fun rememberedMyName(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("my_name", null)

    /** 新聊天室用的識別（與通知裡沒有聊天室編號時的寫法一致） */
    fun newConversationKey(parsed: Parsed): String =
        LineNotificationListener.LINE_PACKAGE + "|" + (if (parsed.isGroup) "g" else "u") + "|" + parsed.title

    /**
     * 存進資料庫。同一分鐘、同一人、同樣內容的跳過（照片貼圖類也和通知收到的比對）。
     * 匯入的舊訊息：不算未讀、不出現在首頁、不跳通知。
     */
    suspend fun import(
        context: Context,
        parsed: Parsed,
        conversationKey: String,
        conversationTitle: String,
        isGroup: Boolean,
        myName: String?
    ): Result = withContext(Dispatchers.IO) {
        if (myName != null) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("my_name", myName).apply()
        }
        val me = context.getString(R.string.notif_me)
        val dao = AppDatabase.get(context).messageDao()
        val existingByMinute = dao.allInConversation(conversationKey).groupBy { it.timestamp / 60_000 }

        val toAdd = mutableListOf<MessageEntity>()
        var skipped = 0
        parsed.items.forEach { item ->
            val fromMe = myName != null && item.sender == myName
            val minute = item.time / 60_000
            val dup = existingByMinute[minute].orEmpty().any { e ->
                val samePerson = if (fromMe) e.fromMe else (!e.fromMe && e.sender == item.sender)
                samePerson && (sameText(e.text, item.text) || (isMediaTag(item.text) && (e.stickerUrl != null || isMedia(e.text))))
            }
            if (dup) {
                skipped++
                return@forEach
            }
            toAdd.add(
                MessageEntity(
                    sourceApp = LineNotificationListener.LINE_PACKAGE,
                    conversationKey = conversationKey,
                    conversationTitle = conversationTitle,
                    isGroup = isGroup,
                    sender = if (fromMe) me else item.sender.ifEmpty { conversationTitle },
                    text = item.text,
                    timestamp = item.time,
                    // savedAt = 0：不算未讀
                    savedAt = 0,
                    hiddenFromHome = true,
                    fromMe = fromMe
                )
            )
        }
        val ids = if (toAdd.isEmpty()) emptyList() else dao.insertAll(toAdd)
        val added = ids.count { it != -1L }
        Result(added = added, skipped = skipped + (toAdd.size - added))
    }

    /**
     * 官方帳號的卡片訊息（例如 LINE Pay 付款通知），匯出時前後會被加上中括號：去掉括號，
     * 才能和通知收到的同一則比對。[照片]、[貼圖] 這類標示不動。
     */
    private fun unwrapCard(text: String): String {
        if (text.length < 3 || !text.startsWith("[") || !text.endsWith("]") || MEDIA_TAG.matches(text)) return text
        val inner = text.substring(1, text.length - 1).trim()
        return inner.ifEmpty { text }
    }

    /** 通知的文字有時會被截斷（例如「…DONKI TAIW」）：是匯入內容的開頭也算同一則 */
    private fun sameText(existing: String, imported: String): Boolean {
        if (existing == imported) return true
        val head = existing.trimEnd('…', '.', ' ')
        return head.length >= 10 && imported.startsWith(head)
    }

    /** 匯出檔這一則是照片／貼圖等（只認方括號標示，一般文字提到「照片」不算） */
    private fun isMediaTag(text: String): Boolean =
        MEDIA_TAG.matches(text) && MEDIA_WORDS.any { text.contains(it) }

    /** 通知收到的這一則是照片／貼圖等（例如「傳送了照片」）；太長的是一般文字 */
    private fun isMedia(text: String): Boolean =
        text.length <= 20 && MEDIA_WORDS.any { text.contains(it) }
}
