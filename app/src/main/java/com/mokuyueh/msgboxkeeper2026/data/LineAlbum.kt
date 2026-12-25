package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.Item
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.ListResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * LINE 聊天室相簿（1.1.13，完整版的實驗功能）：
 * - 開關與「依時間對應」開關（存在手機裡的小設定檔）
 * - 檔案清單與縮圖存一份在 APP 裡，Shizuku 沒開時也看得到看過的縮圖
 * - 大圖、影片要用時才複製一份到暫存區（分享、播放、存到相簿、存到收藏用）
 */
object LineAlbum {
    private const val PREFS = "line_album"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_MATCH = "match"
    private const val TMP_DIR = "line_album_tmp"

    // ── 設定 ──

    fun enabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)
    fun setEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    /** 依時間把圖片對回聊天室裡「傳送了照片」的訊息（實驗中，預設關閉） */
    fun matchEnabled(context: Context) = prefs(context).getBoolean(KEY_MATCH, false)
    fun setMatchEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_MATCH, on).apply()
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── 1.1.13.4 預存原圖：Shizuku 有在執行時，先把照片原圖存一份在 APP 裡 ──

    private const val KEY_PRE_ON = "prefetch_on"
    private const val KEY_PRE_DAYS = "prefetch_days"
    private const val KEY_PRE_LIMIT = "prefetch_limit_gb"
    private const val KEY_PRE_CHATS = "prefetch_all_chats"
    private const val FULL_DIR = "line_album_full"
    private const val DAY_MS = 24 * 60 * 60_000L

    /** 保留最近幾天的選項（0＝全部） */
    val DAY_OPTIONS = listOf(7, 14, 30, 90, 0)
    /** 容量上限的選項（GB，0＝不限） */
    val LIMIT_OPTIONS = listOf(1, 2, 5, 0)

    fun prefetchOn(context: Context) = prefs(context).getBoolean(KEY_PRE_ON, false)
    fun setPrefetchOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_PRE_ON, on).apply()
        if (on) requestPrefetch(context)
    }
    fun prefetchDays(context: Context) = prefs(context).getInt(KEY_PRE_DAYS, 7)
    fun setPrefetchDays(context: Context, days: Int) {
        prefs(context).edit().putInt(KEY_PRE_DAYS, days).apply()
        requestPrefetch(context)
    }
    fun prefetchLimitGb(context: Context) = prefs(context).getInt(KEY_PRE_LIMIT, 2)
    fun setPrefetchLimitGb(context: Context, gb: Int) {
        prefs(context).edit().putInt(KEY_PRE_LIMIT, gb).apply()
        requestPrefetch(context)
    }
    /** 「這個聊天室全部預存」：不受天數限制的聊天室 */
    fun prefetchAllChats(context: Context): Set<String> = prefs(context).getStringSet(KEY_PRE_CHATS, emptySet()) ?: emptySet()
    fun isPrefetchAll(context: Context, chatId: String) = chatId in prefetchAllChats(context)
    fun setPrefetchAll(context: Context, chatId: String, on: Boolean) {
        val set = prefetchAllChats(context).toMutableSet()
        if (on) set.add(chatId) else set.remove(chatId)
        prefs(context).edit().putStringSet(KEY_PRE_CHATS, set).apply()
        if (on) requestPrefetch(context, chatId)
    }

    private fun fullRoot(context: Context) = File(context.filesDir, FULL_DIR)
    private fun fullDir(context: Context, chatId: String) = File(fullRoot(context), chatId)

    /** 預存過的原圖（沒有回傳 null） */
    fun storedFull(context: Context, chatId: String, item: Item): File? =
        fullDir(context, chatId).listFiles()?.firstOrNull { it.name.startsWith("${item.id}.") && !it.name.endsWith(".part") && it.length() > 0 }

    /** 看大圖時暫存的那份（沒有回傳 null） */
    private fun tmpFull(context: Context, chatId: String, item: Item): File? =
        File(context.cacheDir, TMP_DIR).listFiles()?.firstOrNull {
            it.name.startsWith("${chatId}_${item.id}${if (item.hasOriginal) "o" else ""}.") && !it.name.endsWith(".part") && it.length() > 0
        }

    /** 大圖已經存在本 APP 裡（預存或看過時暫存），不用 Shizuku 也能看 */
    fun cachedFull(context: Context, chatId: String, item: Item): File? = storedFull(context, chatId, item) ?: tmpFull(context, chatId, item)

    /** A23「刪除快取」：移除存在本 APP 的大圖（預存與暫存都刪），縮圖保留 */
    fun deleteFullCache(context: Context, chatId: String, item: Item): Boolean {
        var any = false
        fullDir(context, chatId).listFiles()?.filter { it.name.startsWith("${item.id}.") }?.forEach { any = it.delete() || any }
        File(context.cacheDir, TMP_DIR).listFiles()?.filter { it.name.startsWith("${chatId}_${item.id}") }?.forEach { any = it.delete() || any }
        return any
    }

    /** 預存原圖目前佔用的空間 */
    fun prefetchSize(context: Context): Long = sizeOf(fullRoot(context))
    fun clearPrefetch(context: Context) { fullRoot(context).deleteRecursively() }

    /** 預存進度（例如 12／80）；沒在預存時是 null */
    data class Progress(val done: Int, val total: Int)
    private val _progress = MutableStateFlow<Progress?>(null)
    val progress: StateFlow<Progress?> = _progress

    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchLock = Mutex()

    /**
     * 在背景補存（打開 APP、收到「傳送了照片」、Shizuku 剛就緒時呼叫）。
     * onlyChat：只補這個聊天室；delayMs：等 LINE 先把圖下載好再開始。
     */
    fun requestPrefetch(context: Context, onlyChat: String? = null, delayMs: Long = 0) {
        val app = context.applicationContext
        if (!enabled(app) || !prefetchOn(app)) return
        prefetchScope.launch {
            if (delayMs > 0) delay(delayMs)
            runCatching { prefetch(app, onlyChat) }
        }
    }

    /** 訊息是不是「傳送了照片」這一類（用來決定要不要補存） */
    fun isPhotoMessage(text: String): Boolean = text.length <= 40 && PHOTO_WORDS.any { text.contains(it) }

    private suspend fun prefetch(context: Context, onlyChat: String?) {
        if (!prefetchLock.tryLock()) return
        try {
            if (!enabled(context) || !prefetchOn(context)) return
            if (ShizukuReader.state(context) != ShizukuReader.State.READY) return
            val days = prefetchDays(context)
            val cutoff = if (days <= 0) 0L else System.currentTimeMillis() - days * DAY_MS
            val pinned = prefetchAllChats(context)
            val chats = (onlyChat?.let { listOf(it) }
                ?: (AppDatabase.get(context).messageDao().lineChatKeys().mapNotNull { ShizukuReader.chatIdOf(it) } + pinned)).distinct()

            // 先列出要存的照片（新的先存）
            val todo = mutableListOf<Pair<String, Item>>()
            for (chatId in chats) {
                val r = refresh(context, chatId)
                if (r !is ListResult.Ok) continue
                val all = chatId in pinned
                r.items.filter { it.hasThumb && it.canOpenFull && (it.kind == 'i' || it.kind == '?') && (all || it.time >= cutoff) }
                    .filter { storedFull(context, chatId, it) == null }
                    .forEach { todo.add(chatId to it) }
            }
            todo.sortByDescending { it.second.time }
            if (todo.isNotEmpty()) _progress.value = Progress(0, todo.size)
            for ((i, pair) in todo.withIndex()) {
                if (ShizukuReader.state(context) != ShizukuReader.State.READY) break
                storeFull(context, pair.first, pair.second)
                _progress.value = Progress(i + 1, todo.size)
            }
            prune(context)
        } finally {
            _progress.value = null
            prefetchLock.unlock()
        }
    }

    /** 複製一張原圖到預存區；影片不存 */
    private suspend fun storeFull(context: Context, chatId: String, item: Item): File? = withContext(Dispatchers.IO) {
        val dir = fullDir(context, chatId).apply { mkdirs() }
        val part = File(dir, "${item.id}.part")
        val ok = runCatching {
            ShizukuReader.open(context, item.fullPath(chatId))?.use { input -> part.outputStream().use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        if (!ok || part.length() == 0L) { part.delete(); return@withContext null }
        val ext = extOf(part)
        if (ext !in IMAGE_EXTS) { part.delete(); return@withContext null }
        val out = File(dir, "${item.id}.$ext")
        if (!part.renameTo(out)) { part.delete(); return@withContext null }
        // 檔案時間記成圖片的時間：清理時依這個判斷新舊
        out.setLastModified(item.time)
        out
    }

    private val IMAGE_EXTS = setOf("jpg", "png", "gif", "webp")

    /** 超過天數的刪掉（指定全部預存的聊天室除外）；超過容量上限時從最舊的刪起 */
    private fun prune(context: Context) {
        val days = prefetchDays(context)
        val cutoff = if (days <= 0) 0L else System.currentTimeMillis() - days * DAY_MS
        val pinned = prefetchAllChats(context)
        val files = fullRoot(context).listFiles()?.filter { it.isDirectory }?.flatMap { dir ->
            dir.listFiles()?.map { dir.name to it } ?: emptyList()
        } ?: return
        val keep = files.filter { (chat, f) ->
            if (f.name.endsWith(".part") || (chat !in pinned && f.lastModified() < cutoff)) { f.delete(); false } else true
        }.map { it.second }
        val limitGb = prefetchLimitGb(context)
        if (limitGb <= 0) return
        val limit = limitGb * 1024L * 1024L * 1024L
        var total = keep.sumOf { it.length() }
        for (f in keep.sortedBy { it.lastModified() }) {
            if (total <= limit) break
            total -= f.length()
            f.delete()
        }
    }

    // ── 快取：清單與縮圖 ──

    private fun root(context: Context) = File(context.filesDir, "line_album")
    private fun chatDir(context: Context, chatId: String) = File(root(context), chatId).apply { mkdirs() }

    /** 上次讀到的清單（沒讀過是空的） */
    fun cachedItems(context: Context, chatId: String): List<Item> = runCatching {
        val f = File(root(context), "$chatId/index.json")
        if (!f.exists()) return emptyList()
        val a = JSONArray(f.readText())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Item(
                id = o.getString("id"),
                time = o.getLong("t"),
                kind = o.optString("k", "?").firstOrNull() ?: '?',
                size = o.optLong("s"),
                hasThumb = o.optBoolean("th"),
                hasPlain = o.optBoolean("pl"),
                hasOriginal = o.optBoolean("or")
            )
        }
    }.getOrDefault(emptyList())

    private fun saveIndex(context: Context, chatId: String, items: List<Item>) = runCatching {
        val a = JSONArray()
        items.forEach { i ->
            a.put(JSONObject().put("id", i.id).put("t", i.time).put("k", i.kind.toString()).put("s", i.size)
                .put("th", i.hasThumb).put("pl", i.hasPlain).put("or", i.hasOriginal))
        }
        val f = File(chatDir(context, chatId), "index.json")
        val tmp = File(f.parentFile, "index.json.tmp")
        tmp.writeText(a.toString())
        tmp.renameTo(f)
    }

    /** 讀最新的清單並存起來；Shizuku 沒就緒時回傳 NotReady（畫面改用 cachedItems） */
    suspend fun refresh(context: Context, chatId: String): ListResult = withContext(Dispatchers.IO) {
        val r = ShizukuReader.list(context, chatId)
        if (r is ListResult.Ok) saveIndex(context, chatId, r.items)
        r
    }

    /** 縮圖檔：存過的直接用，沒有就透過 Shizuku 讀一份存起來；都不行回傳 null */
    suspend fun thumbFile(context: Context, chatId: String, item: Item): File? = withContext(Dispatchers.IO) {
        val f = File(chatDir(context, chatId), "${item.id}.thumb")
        if (f.exists() && f.length() > 0) return@withContext f
        val bytes = ShizukuReader.read(context, item.thumbPath(chatId)) ?: return@withContext null
        runCatching { f.writeBytes(bytes); f }.getOrNull()
    }

    /** 快取佔用的空間（縮圖、清單與暫存的大圖影片） */
    fun cacheSize(context: Context): Long =
        sizeOf(root(context)) + sizeOf(File(context.cacheDir, TMP_DIR))

    fun clearCache(context: Context) {
        root(context).deleteRecursively()
        File(context.cacheDir, TMP_DIR).deleteRecursively()
    }

    private fun sizeOf(f: File): Long = if (f.isDirectory) f.listFiles()?.sumOf { sizeOf(it) } ?: 0 else f.length()

    // ── 大圖與影片 ──

    /** 把原檔（或原始畫質）複製一份到暫存區，副檔名依內容判斷；複製過的直接用 */
    suspend fun exportFull(context: Context, chatId: String, item: Item): File? = withContext(Dispatchers.IO) {
        // 預存或看過的大圖：直接用，不用 Shizuku
        cachedFull(context, chatId, item)?.let { return@withContext it }
        if (!item.canOpenFull) return@withContext null
        val dir = File(context.cacheDir, TMP_DIR).apply { mkdirs() }
        val tmp = File(dir, "${chatId}_${item.id}.part")
        val ok = runCatching {
            ShizukuReader.open(context, item.fullPath(chatId))?.use { input -> tmp.outputStream().use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        if (!ok || tmp.length() == 0L) { tmp.delete(); return@withContext null }
        val ext = extOf(tmp)
        val out = File(dir, "${chatId}_${item.id}${if (item.hasOriginal) "o" else ""}.$ext")
        if (tmp.renameTo(out)) out else { tmp.delete(); null }
    }

    /** 看檔案開頭判斷副檔名 */
    fun extOf(f: File): String = runCatching {
        val h = ByteArray(12)
        val n = f.inputStream().use { it.read(h) }
        fun at(i: Int, s: String) = n >= i + s.length && s.indices.all { h[i + it] == s[it].code.toByte() }
        when {
            n >= 2 && h[0] == 0xFF.toByte() && h[1] == 0xD8.toByte() -> "jpg"
            n >= 4 && h[0] == 0x89.toByte() && at(1, "PNG") -> "png"
            at(0, "GIF8") -> "gif"
            at(0, "RIFF") && at(8, "WEBP") -> "webp"
            at(4, "ftyp") && at(8, "qt") -> "mov"
            at(4, "ftyp") && (at(8, "M4A") || at(8, "M4B")) -> "m4a"
            at(4, "ftyp") -> "mp4"
            else -> "bin"
        }
    }.getOrDefault("bin")

    fun mimeOf(f: File): String = when (f.extension.lowercase()) {
        "jpg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "mov" -> "video/quicktime"
        "m4a" -> "audio/mp4"
        else -> "application/octet-stream"
    }

    private fun kindOf(f: File) = when {
        mimeOf(f).startsWith("image/") -> Attachment.Kind.IMAGE
        mimeOf(f).startsWith("video/") -> Attachment.Kind.VIDEO
        else -> Attachment.Kind.FILE
    }

    fun uriOf(context: Context, f: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)

    /** A6：存到手機相簿（Pictures／MsgBoxKeeper）。Android 9 以下不支援時回傳 false */
    suspend fun saveToGallery(context: Context, chatId: String, item: Item): Boolean = withContext(Dispatchers.IO) {
        val f = exportFull(context, chatId, item) ?: return@withContext false
        val name = "LINE_${item.id}.${f.extension}"
        runCatching { f.inputStream().use { PublicFolder.save(context, it, name, mimeOf(f), kindOf(f)) } != null }.getOrDefault(false)
    }

    /** A7：用 Android 分享選單傳給其他 APP */
    suspend fun share(context: Context, chatId: String, item: Item): Boolean {
        val f = exportFull(context, chatId, item) ?: return false
        val send = Intent(Intent.ACTION_SEND)
            .setType(mimeOf(f))
            .putExtra(Intent.EXTRA_STREAM, uriOf(context, f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        withContext(Dispatchers.Main) {
            runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        return true
    }

    /** A5：影片交給手機的播放器播放 */
    suspend fun play(context: Context, chatId: String, item: Item): Boolean {
        val f = exportFull(context, chatId, item) ?: return false
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriOf(context, f), mimeOf(f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return withContext(Dispatchers.Main) { runCatching { context.startActivity(view) }.isSuccess }
    }

    /** A8：存到本 APP 的「收藏」，來源標示成聊天室名稱 */
    suspend fun saveToKeep(context: Context, chatId: String, item: Item, chatTitle: String?): Boolean = withContext(Dispatchers.IO) {
        val f = exportFull(context, chatId, item) ?: return@withContext false
        val a = KeepStore.copyIn(context, Uri.fromFile(f), mimeOf(f)) ?: return@withContext false
        KeepStore.addMedia(context, listOf(a), sourceLabel = chatTitle)
        true
    }

    // ── A9：依時間對應 ──

    private val PHOTO_WORDS = listOf("照片", "相片", "写真", "사진", "รูป", "photo", "Photo")
    private val VIDEO_WORDS = listOf("影片", "视频", "動画", "동영상", "วิดีโอ", "video", "Video")
    /** 訊息與檔案時間相差這麼久以內，視為收到時就下載了 */
    private const val WINDOW_MS = 3 * 60_000L
    /** 手機與 LINE 伺服器的時間誤差 */
    private const val SKEW_MS = 15_000L
    /** 同一次打開 LINE 載入的檔案，彼此時間相差這麼久以內 */
    private const val BATCH_MS = 20_000L
    private const val MAX_LATE_MS = 30 * DAY_MS

    /** 是不是「傳送了照片／影片」這類、可以換成圖片的訊息 */
    fun isMediaMessage(m: MessageEntity): Boolean =
        !m.fromMe && m.stickerUrl == null && m.attachments == null && m.text.length <= 40 &&
            (PHOTO_WORDS + VIDEO_WORDS).any { m.text.contains(it) }

    // N25：手動指定的圖片。key＝訊息時間，值＝圖片的檔名編號；NONE＝這則維持文字
    const val NONE = "-"
    private fun manualPrefs(context: Context) = context.getSharedPreferences("line_album_manual", Context.MODE_PRIVATE)

    fun manualPicks(context: Context, chatId: String): Map<Long, String> =
        manualPrefs(context).getStringSet(chatId, emptySet()).orEmpty().mapNotNull { e ->
            val t = e.substringBefore('=').toLongOrNull() ?: return@mapNotNull null
            t to e.substringAfter('=')
        }.toMap()

    /** itemId：null＝恢復自動對應 */
    fun setManualPick(context: Context, chatId: String, timestamp: Long, itemId: String?) {
        val map = manualPicks(context, chatId).toMutableMap()
        if (itemId == null) map.remove(timestamp) else {
            // 一張圖只對一則訊息
            if (itemId != NONE) map.entries.removeAll { it.value == itemId }
            map[timestamp] = itemId
        }
        manualPrefs(context).edit().putStringSet(chatId, map.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    /**
     * 聊天室裡「傳送了照片／影片」這類訊息對到哪張圖。回傳：訊息編號 → 圖片。
     *
     * N24：LINE 不再預先下載照片，檔案時間常常是「打開 LINE 的時間」，比訊息晚很多，所以分三步：
     * 1. 手動指定的優先。
     * 2. 時間相近（3 分鐘內）而且沒有其他可能的，直接對應，當作前後的基準。
     * 3. 其餘用檔名的流水號順序，夾在基準之間推算：同一次打開 LINE 會把還沒看的照片一起載入，
     *    那一批的檔案數量不夠時就不猜，維持文字。
     * messages 要給這個聊天室全部的照片訊息，不能只給畫面上載入的那一批。
     */
    fun match(messages: List<MessageEntity>, items: List<Item>, manual: Map<Long, String> = emptyMap()): Map<Long, Item> {
        val visual = items.filter { it.isVisual }
        if (visual.isEmpty()) return emptyMap()
        val out = HashMap<Long, Item>()
        val used = HashSet<String>()
        // 基準點：訊息時間、流水號
        class Anchor(val time: Long, val num: Long, val message: MessageEntity?, val item: Item)
        val anchors = ArrayList<Anchor>()

        val byId = visual.associateBy { it.id }
        val auto = messages.filter { isMediaMessage(it) }.sortedBy { it.timestamp }.filter { m ->
            val pick = manual[m.timestamp] ?: return@filter true
            val item = byId[pick]
            if (item != null) {
                out[m.id] = item
                used.add(item.id)
                item.id.toLongOrNull()?.let { anchors.add(Anchor(m.timestamp, it, null, item)) }
            }
            false
        }
        fun kindOk(m: MessageEntity, item: Item): Boolean =
            if (VIDEO_WORDS.any { m.text.contains(it) }) item.kind == 'v' || item.kind == '?' else item.kind != 'v'

        // 檔名不是數字（LINE 改了命名方式）：只能照時間找最接近的
        if (visual.any { it.id.toLongOrNull() == null }) {
            auto.forEach { m ->
                visual.filter { it.id !in used && kindOk(m, it) && kotlin.math.abs(it.time - m.timestamp) <= WINDOW_MS }
                    .minByOrNull { kotlin.math.abs(it.time - m.timestamp) }
                    ?.let { out[m.id] = it; used.add(it.id) }
            }
            return out
        }

        // 流水號越大，訊息越晚；所以一張圖的訊息時間，不會晚於它自己和之後任何一張圖的檔案時間
        class File2(val num: Long, val item: Item, val latest: Long)
        var min = Long.MAX_VALUE
        val files = visual.sortedByDescending { it.id.toLong() }.map {
            min = minOf(min, it.time)
            File2(it.id.toLong(), it, min)
        }.reversed()

        // 2. 沒有其他可能的才當基準
        val near = auto.associateWith { m ->
            files.filter {
                it.item.id !in used && kindOk(m, it.item) &&
                    kotlin.math.abs(it.item.time - m.timestamp) <= WINDOW_MS && m.timestamp <= it.latest + SKEW_MS
            }
        }
        val claims = near.values.flatten().groupingBy { it.item.id }.eachCount()
        near.forEach { (m, list) ->
            val f = list.singleOrNull() ?: return@forEach
            if (claims[f.item.id] == 1) anchors.add(Anchor(m.timestamp, f.num, m, f.item))
        }
        anchors.sortBy { it.time }
        // 順序互相矛盾的剔除（取最長的遞增順序）
        val len = IntArray(anchors.size) { 1 }
        val prevOf = IntArray(anchors.size) { -1 }
        for (i in anchors.indices) for (j in 0 until i) {
            if (anchors[j].num < anchors[i].num && len[j] + 1 > len[i]) { len[i] = len[j] + 1; prevOf[i] = j }
        }
        val keep = ArrayList<Anchor>()
        var k = len.indices.maxByOrNull { len[it] } ?: -1
        while (k >= 0) { keep.add(anchors[k]); k = prevOf[k] }
        keep.reverse()
        keep.forEach { a -> a.message?.let { out[it.id] = a.item; used.add(a.item.id) } }

        // 3. 基準之間依順序推算
        val rest = auto.filter { it.id !in out }
        for (g in 0..keep.size) {
            val lo = keep.getOrNull(g - 1)
            val hi = keep.getOrNull(g)
            val seg = rest.filter { it.timestamp >= (lo?.time ?: Long.MIN_VALUE) && it.timestamp < (hi?.time ?: Long.MAX_VALUE) }
            if (seg.isEmpty()) continue
            val pool = files.filter { it.num > (lo?.num ?: -1L) && it.num < (hi?.num ?: Long.MAX_VALUE) && it.item.id !in used }
            var prev = lo?.num ?: -1L
            var i = 0
            while (i < seg.size) {
                val m = seg[i]
                val first = pool.firstOrNull {
                    it.num > prev && m.timestamp <= it.latest + SKEW_MS && it.item.time - m.timestamp <= MAX_LATE_MS
                } ?: break
                // 同一次打開 LINE 載入的檔案，和那時已經收到、還沒對應的訊息
                val batch = pool.filter { it.num >= first.num && kotlin.math.abs(it.item.time - first.item.time) <= BATCH_MS }
                val group = seg.drop(i).takeWhile { it.timestamp <= first.item.time + SKEW_MS }
                if (group.isEmpty()) break
                if (batch.size >= group.size && group.indices.all { kindOk(group[it], batch[it].item) }) {
                    group.forEachIndexed { n, msg -> out[msg.id] = batch[n].item; used.add(batch[n].item.id) }
                }
                prev = batch.last().num
                i += group.size
            }
        }
        return out
    }
}
