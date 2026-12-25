package com.mokuyueh.msgboxkeeper2026.data

import com.mokuyueh.msgboxkeeper2026.NotificationLogger

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 備份檔（1.0.1 起）是一個 .zip 壓縮檔，可以存在手機任何位置或 Google 雲端硬碟。裡面有：
 * - messages.json：所有訊息、每個聊天室的釘選／關閉提醒／隱藏設定、背景的調暗程度
 * - avatars/：好友頭貼　stickers/：貼圖　backgrounds/：聊天室背景
 * 舊版的 .json 備份檔（只有訊息）一樣可以還原。
 */
object BackupManager {
    private const val FORMAT = "msgbox-keeper-backup"
    private const val VERSION = 2
    private const val MESSAGES_ENTRY = "messages.json"
    /** 會一起打包的圖片資料夾（APP 內的資料夾名稱＝壓縮檔裡的資料夾名稱） */
    private val IMAGE_DIRS = listOf("avatars", "stickers", KeepStore.DIR)
    private const val BACKGROUND_DIR = "backgrounds"
    /** 單一圖片檔大小上限（避免壞掉的檔案把記憶體用光） */
    private const val MAX_ENTRY_BYTES = 20L * 1024 * 1024
    /** 收藏的檔案（影片、壓縮檔）可能比較大 */
    private const val MAX_KEEP_BYTES = 2L * 1024 * 1024 * 1024

    /** 備份檔讀出來的內容（還原前先給使用者確認筆數） */
    class Content(
        val uri: Uri,
        val messages: List<MessageEntity>,
        val settings: List<ConversationSettings>?,
        val backgroundDims: Map<String, Int>?,
        val isZip: Boolean
    )

    /** 例如：訊息備份_2026-10-15_14-30-05.zip */
    fun suggestFileName(prefix: String): String =
        prefix + "_" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date()) + ".zip"

    /** onProgress：0～1 的進度（訊息與檔案合計），給畫面顯示進度條 */
    suspend fun export(context: Context, uri: Uri, onProgress: (Float) -> Unit = {}): Int = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(context).messageDao()
        // 小幫手不是 LINE 的資料，不放進備份
        val items = dao.getAll().filterNot { HelperChat.isHelper(it.conversationKey) }
        val settings = JSONArray()
        dao.getAllSettings().filterNot { HelperChat.isHelper(it.conversationKey) }.forEach { s ->
            settings.put(
                JSONObject()
                    .put("conversationKey", s.conversationKey)
                    .put("pinned", s.pinned)
                    .put("muted", s.muted)
                    .put("hidden", s.hidden)
                    .put("lastReadAt", s.lastReadAt)
                    .put("markedUnread", s.markedUnread)
                    .put("sourceNotif", s.sourceNotif)
            )
        }
        val dims = JSONObject()
        BackgroundStore.allDims(context).forEach { (k, v) -> dims.put(k, v) }

        // 要放進去的檔案先列好，才能算出總進度
        val files = IMAGE_DIRS.flatMap { dirName ->
            File(context.filesDir, dirName).listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".tmp") }
                ?.map { it to "$dirName/${it.name}" }.orEmpty()
        } + BackgroundStore.allFiles(context).map { it to "$BACKGROUND_DIR/${it.name}" }
        val total = (items.size + files.size).coerceAtLeast(1).toFloat()
        var lastReported = -1f
        fun report(done: Int) {
            val f = done / total
            if (f - lastReported >= 0.005f || done == total.toInt()) { lastReported = f; onProgress(f) }
        }
        report(0)

        val out = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Cannot open output")
        ZipOutputStream(out.buffered(64 * 1024)).use { zip ->
            // 文字用最快的壓縮；圖片影片本來就壓縮過，直接存放（再壓也小不了多少，只會更慢）
            zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
            // 一則一則直接寫進壓縮檔，不先組成一整串大文字（訊息很多時才不會記憶體不足）
            zip.putNextEntry(ZipEntry(MESSAGES_ENTRY))
            val w = android.util.JsonWriter(java.io.OutputStreamWriter(NonClosing(zip), Charsets.UTF_8))
            w.beginObject()
            w.name("format").value(FORMAT)
            w.name("version").value(VERSION.toLong())
            w.name("exportedAt").value(System.currentTimeMillis())
            w.name("messages").beginArray()
            items.forEachIndexed { i, m ->
                if (i % 500 == 0) report(i)
                w.beginObject()
                w.name("sourceApp").value(m.sourceApp)
                w.name("conversationKey").value(m.conversationKey)
                w.name("conversationTitle").value(m.conversationTitle)
                w.name("isGroup").value(m.isGroup)
                w.name("sender").value(m.sender)
                w.name("text").value(m.text)
                w.name("timestamp").value(m.timestamp)
                w.name("savedAt").value(m.savedAt)
                w.name("messageId").value(m.messageId)
                w.name("stickerUrl").value(m.stickerUrl)
                w.name("announcedAt").apply { m.announcedAt?.let { value(it) } ?: nullValue() }
                w.name("fromMe").value(m.fromMe)
                w.name("hiddenFromHome").value(m.hiddenFromHome)
                w.name("attachments").value(m.attachments)
                w.name("sourceLabel").value(m.sourceLabel)
                w.endObject()
            }
            w.endArray()
            w.name("conversationSettings").beginArray()
            for (i in 0 until settings.length()) {
                val s = settings.getJSONObject(i)
                w.beginObject()
                w.name("conversationKey").value(s.getString("conversationKey"))
                w.name("pinned").value(s.getBoolean("pinned"))
                w.name("muted").value(s.getBoolean("muted"))
                w.name("hidden").value(s.getBoolean("hidden"))
                w.name("lastReadAt").value(s.getLong("lastReadAt"))
                w.name("markedUnread").value(s.getBoolean("markedUnread"))
                w.name("sourceNotif").value(s.getInt("sourceNotif"))
                w.endObject()
            }
            w.endArray()
            w.name("backgroundDims").beginObject()
            dims.keys().forEach { k -> w.name(k).value(dims.getLong(k)) }
            w.endObject()
            w.endObject()
            w.close() // 只關 JsonWriter，壓縮檔由 NonClosing 擋住不被關掉
            zip.closeEntry()
            zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
            files.forEachIndexed { i, (f, name) ->
                addFile(zip, f, name)
                report(items.size + i + 1)
            }
        }
        onProgress(1f)
        items.size
    }

    /** 包一層：關掉文字寫入器時不要連壓縮檔一起關掉 */
    private class NonClosing(private val o: OutputStream) : java.io.FilterOutputStream(o) {
        override fun write(b: ByteArray, off: Int, len: Int) = o.write(b, off, len)
        override fun close() = flush()
    }

    /** 一邊讀一邊寫，收藏的大檔案（影片等）也不會把記憶體用光 */
    private fun addFile(zip: ZipOutputStream, file: File, name: String) {
        if (!file.canRead()) return
        runCatching {
            zip.putNextEntry(ZipEntry(name))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    /** 讀取並檢查備份檔（.zip 或舊版 .json）；格式不對會丟出錯誤 */
    suspend fun read(context: Context, uri: Uri): Content = withContext(Dispatchers.IO) {
        val isZip = context.contentResolver.openInputStream(uri)?.use { input ->
            val head = ByteArray(2)
            input.read(head) == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
        } ?: throw IllegalStateException("Cannot open input")

        val text = if (isZip) {
            readZipEntry(context, uri, MESSAGES_ENTRY) ?: throw IllegalArgumentException("No messages in backup")
        } else {
            (context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open input"))
                .use { it.readBytes().toString(Charsets.UTF_8) }
        }
        val root = JSONObject(text)
        require(root.optString("format") == FORMAT) { "Not a MsgBox backup" }
        val array = root.getJSONArray("messages")
        val messages = (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            MessageEntity(
                sourceApp = o.getString("sourceApp"),
                conversationKey = o.getString("conversationKey"),
                conversationTitle = o.getString("conversationTitle"),
                isGroup = o.getBoolean("isGroup"),
                sender = o.getString("sender"),
                text = o.getString("text"),
                timestamp = o.getLong("timestamp"),
                savedAt = o.optLong("savedAt", System.currentTimeMillis()),
                messageId = o.optStringOrNull("messageId"),
                stickerUrl = o.optStringOrNull("stickerUrl"),
                announcedAt = if (o.isNull("announcedAt")) null else o.optLong("announcedAt"),
                fromMe = o.optBoolean("fromMe", false),
                hiddenFromHome = o.optBoolean("hiddenFromHome", false),
                attachments = o.optStringOrNull("attachments"),
                sourceLabel = o.optStringOrNull("sourceLabel")
            )
        }
        val settings = root.optJSONArray("conversationSettings")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ConversationSettings(
                    conversationKey = o.getString("conversationKey"),
                    pinned = o.optBoolean("pinned"),
                    muted = o.optBoolean("muted"),
                    hidden = o.optBoolean("hidden"),
                    lastReadAt = o.optLong("lastReadAt"),
                    markedUnread = o.optBoolean("markedUnread"),
                    // 1.4.6 以前的備份沒有這一項：關閉提醒的聊天室兩個都關
                    sourceNotif = o.optInt("sourceNotif", if (o.optBoolean("muted")) 2 else 0)
                )
            }
        }
        val dims = root.optJSONObject("backgroundDims")?.let { o ->
            o.keys().asSequence().associateWith { o.optInt(it) }
        }
        Content(uri, messages, settings, dims, isZip)
    }

    private fun readZipEntry(context: Context, uri: Uri, entryName: String): String? {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.name == entryName) return zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        return null
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    suspend fun restore(context: Context, content: Content) = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(context).messageDao()
        // 還原不影響小幫手：先記下來，還原完放回去
        val helperMessages = dao.allInConversation(HelperChat.KEY)
        val helperSettings = dao.getAllSettings().filter { HelperChat.isHelper(it.conversationKey) }
        dao.replaceAll(content.messages.filterNot { HelperChat.isHelper(it.conversationKey) } + helperMessages.map { it.copy(id = 0) })
        // 舊版備份沒有聊天室設定：維持現有的；新版：換成備份裡的
        content.settings?.let { list -> dao.replaceAllSettings(list.filterNot { HelperChat.isHelper(it.conversationKey) } + helperSettings) }
        if (!content.isZip) return@withContext

        // 圖片：頭貼、貼圖放回原本的資料夾；背景整批換成備份裡的
        val backgrounds = mutableMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(content.uri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    val parts = e.name.split('/')
                    // 只接受「資料夾/檔名」這種形式，避免奇怪的路徑寫到別的地方
                    if (parts.size != 2 || parts[1].isEmpty() || parts[1].startsWith(".") || parts[1].contains("..")) continue
                    val dirName = parts[0]
                    val fileName = parts[1]
                    when (dirName) {
                        in IMAGE_DIRS -> {
                            val dir = File(context.filesDir, dirName).apply { if (!exists()) mkdirs() }
                            val tmp = File(dir, "$fileName.tmp")
                            val limit = if (dirName == KeepStore.DIR) MAX_KEEP_BYTES else MAX_ENTRY_BYTES
                            val ok = runCatching { tmp.outputStream().use { out -> copyLimited(zip, out, limit) } }.isSuccess
                            if (ok) tmp.renameTo(File(dir, fileName)) else tmp.delete()
                        }
                        BACKGROUND_DIR -> {
                            val bytes = java.io.ByteArrayOutputStream()
                            if (runCatching { copyLimited(zip, bytes) }.isSuccess) backgrounds[fileName] = bytes.toByteArray()
                        }
                    }
                }
            }
        }
        BackgroundStore.restoreAll(context, backgrounds, content.backgroundDims.orEmpty())
        AvatarStore.onRestored()
    }

    private fun copyLimited(input: ZipInputStream, out: OutputStream, limit: Long = MAX_ENTRY_BYTES) {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > limit) throw IllegalStateException("Entry too large")
            out.write(buffer, 0, n)
        }
    }

    // ───── 通知記錄備份（與訊息備份各自獨立）─────
    private const val NOTILOG_ENTRY = "notilog.json"
    private const val NOTILOG_ICON_DIR = "notilog_icons"

    /** 匯出通知記錄：記錄存成 notilog.json，圖示／大圖一起打包；回傳筆數 */
    suspend fun exportNotiLog(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(context).notiLogDao()
        val items = dao.allForBackup()
        val arr = JSONArray()
        items.forEach { n ->
            val o = JSONObject()
                .put("pkg", n.pkg)
                .put("appLabel", n.appLabel)
                .put("postTime", n.postTime)
                .put("sbnKey", n.sbnKey)
                .put("title", n.title)
                .put("text", n.text)
                .put("ongoing", n.ongoing)
                .put("dump", n.dump)
                .put("msgTime", n.msgTime)
            n.channelId?.let { o.put("channelId", it) }
            n.iconFile?.let { o.put("iconFile", it) }
            n.bigPictureFile?.let { o.put("bigPictureFile", it) }
            arr.put(o)
        }
        val root = JSONObject().put("format", FORMAT).put("version", VERSION).put("notilog", arr)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(NOTILOG_ENTRY))
                zip.write(root.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                NotificationLogger.iconDir(context).listFiles()?.forEach { addFile(zip, it, "$NOTILOG_ICON_DIR/${it.name}") }
            }
        }
        items.size
    }

    /** 還原通知記錄：用備份檔取代目前的通知記錄與圖示；回傳筆數 */
    suspend fun restoreNotiLog(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val json = readZipEntry(context, uri, NOTILOG_ENTRY)
            ?: throw IllegalArgumentException("No notilog in backup")
        val arr = JSONObject(json).getJSONArray("notilog")
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            NotiLogEntity(
                pkg = o.getString("pkg"),
                appLabel = o.getString("appLabel"),
                postTime = o.getLong("postTime"),
                sbnKey = o.getString("sbnKey"),
                title = o.optString("title"),
                text = o.optString("text"),
                channelId = o.optStringOrNull("channelId"),
                ongoing = o.optBoolean("ongoing"),
                dump = o.optString("dump"),
                iconFile = o.optStringOrNull("iconFile"),
                bigPictureFile = o.optStringOrNull("bigPictureFile"),
                msgTime = o.optLong("msgTime")
            )
        }
        // 還原圖示／大圖檔案到 notilog 資料夾
        val iconDir = NotificationLogger.iconDir(context)
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    val parts = e.name.split('/')
                    if (parts.size != 2 || parts[0] != NOTILOG_ICON_DIR) continue
                    val fileName = parts[1]
                    if (fileName.isEmpty() || fileName.startsWith(".") || fileName.contains("..")) continue
                    val tmp = File(iconDir, "$fileName.tmp")
                    val ok = runCatching { tmp.outputStream().use { out -> copyLimited(zip, out) } }.isSuccess
                    if (ok) tmp.renameTo(File(iconDir, fileName)) else tmp.delete()
                }
            }
        }
        val dao = AppDatabase.get(context).notiLogDao()
        dao.deleteAll()
        dao.insertAll(items.map { it.copy(id = 0) })
        items.size
    }
}
