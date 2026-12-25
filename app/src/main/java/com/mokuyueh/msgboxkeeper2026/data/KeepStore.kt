package com.mokuyueh.msgboxkeeper2026.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.mokuyueh.msgboxkeeper2026.LinkFinder
import com.mokuyueh.msgboxkeeper2026.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 一個附件：照片、影片或檔案 */
data class Attachment(
    val kind: Kind,
    /** 相簿裡的原檔（content://media/…），或存進 APP 的檔案名稱（copied = true 時） */
    val uri: String,
    val name: String? = null,
    val size: Long = 0,
    val mime: String? = null,
    /** true＝已經複製一份到 APP 裡（從其他 APP 分享進來、或用迴紋針選的檔案） */
    val copied: Boolean = false,
    /** 影片長度（毫秒），不知道就是 0 */
    val durationMs: Long = 0
) {
    enum class Kind { IMAGE, VIDEO, FILE }

    val isVisual get() = kind == Kind.IMAGE || kind == Kind.VIDEO
}

/** 附件清單與資料庫文字之間的轉換 */
object Attachments {
    fun encode(list: List<Attachment>): String? {
        if (list.isEmpty()) return null
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("k", a.kind.name)
                    .put("u", a.uri)
                    .put("n", a.name ?: JSONObject.NULL)
                    .put("s", a.size)
                    .put("m", a.mime ?: JSONObject.NULL)
                    .put("c", a.copied)
                    .put("d", a.durationMs)
            )
        }
        return arr.toString()
    }

    fun decode(text: String?): List<Attachment> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val kind = runCatching { Attachment.Kind.valueOf(o.getString("k")) }.getOrNull() ?: return@mapNotNull null
                Attachment(
                    kind = kind,
                    uri = o.getString("u"),
                    name = if (o.isNull("n")) null else o.optString("n"),
                    size = o.optLong("s"),
                    mime = if (o.isNull("m")) null else o.optString("m"),
                    copied = o.optBoolean("c"),
                    durationMs = o.optLong("d")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun kindOf(mime: String?): Attachment.Kind = when {
        mime == null -> Attachment.Kind.FILE
        mime.startsWith("image/") -> Attachment.Kind.IMAGE
        mime.startsWith("video/") -> Attachment.Kind.VIDEO
        else -> Attachment.Kind.FILE
    }
}

/**
 * 收藏（Keep）：自己存放文字、照片、影片與檔案的聊天室。
 * 相簿選的照片影片只記住原檔位置；從其他 APP 分享進來或用迴紋針選的檔案，存一份到手機的
 * Pictures／MsgBoxKeeper（照片、影片）或 Download／MsgBoxKeeper（其他檔案），相簿與檔案管理員都看得到。
 * Android 9 以下沒辦法這樣存，仍複製到 APP 裡（files/keep/）。
 */
object KeepStore {
    const val KEY = "msgbox:keep"
    const val DIR = "keep"

    fun isKeep(key: String?) = key == KEY

    /**
     * 1.1.10 收藏改成「實驗室」功能：第一次開啟時決定預設值——
     * 已經有收藏內容的維持開啟，沒用過的預設關閉。之後每次開啟同步分享選單的「存到收藏」。
     */
    suspend fun decideDefault(context: Context) = withContext(Dispatchers.IO) {
        val repo = SettingsRepository(context)
        var on = repo.settings.first().keepEnabled
        if (on == null) {
            // 讀不到資料庫時保守地維持開啟，避免看不到原本的收藏
            on = runCatching { AppDatabase.get(context).messageDao().countIn(KEY) > 0 }.getOrDefault(true)
            repo.setKeepEnabled(on)
        } else {
            syncShareEntry(context, on)
        }
    }

    /** 分享選單裡的「存到收藏」（activity-alias ShareToKeep）跟著收藏開關顯示或隱藏 */
    fun syncShareEntry(context: Context, on: Boolean) {
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, "com.mokuyueh.msgboxkeeper2026.ShareToKeep"),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    private fun dir(context: Context) = File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    /** 存進 APP 的檔案本體 */
    fun fileOf(context: Context, a: Attachment): File? =
        if (a.copied) File(dir(context), a.uri).takeIf { it.exists() } else null

    /** 給畫面讀取或交給其他 APP 打開用的網址 */
    fun uriOf(context: Context, a: Attachment): Uri? =
        if (a.copied) fileOf(context, a)?.let { FileProvider.getUriForFile(context, context.packageName + ".fileprovider", it) }
        else Uri.parse(a.uri)

    /** 原檔是否還在（相簿裡被刪掉、或檔案不見了就是 false） */
    suspend fun exists(context: Context, a: Attachment): Boolean = withContext(Dispatchers.IO) {
        if (a.copied) return@withContext fileOf(context, a) != null
        // 只有「找不到檔案」才算遺失；沒有讀取權限等其他狀況當作還在，避免誤刪記錄
        try {
            context.contentResolver.openFileDescriptor(Uri.parse(a.uri), "r")?.use { true } ?: false
        } catch (_: java.io.FileNotFoundException) {
            false
        } catch (_: Exception) {
            true
        }
    }

    /** 設定「清除全部記錄」時：存進 APP 的收藏檔案一起刪除 */
    fun deleteAllFiles(context: Context) {
        File(context.filesDir, DIR).listFiles()?.forEach { it.delete() }
    }

    /** 上一則收藏用的時間：同一毫秒存兩則（例如沒有文字的照片＋檔案）時往後推 1 毫秒，避免被當成重複而沒存到 */
    private var lastTime = 0L

    private fun nextTime(): Long = synchronized(this) {
        val t = maxOf(System.currentTimeMillis(), lastTime + 1)
        lastTime = t
        t
    }

    private suspend fun insert(context: Context, text: String, attachments: List<Attachment>, sourceLabel: String?) {
        val now = nextTime()
        AppDatabase.get(context).messageDao().insertAll(
            listOf(
                MessageEntity(
                    sourceApp = HelperChat.SOURCE,
                    conversationKey = KEY,
                    conversationTitle = context.getString(R.string.nav_keep),
                    isGroup = false,
                    sender = context.getString(R.string.notif_me),
                    text = text,
                    timestamp = now,
                    savedAt = now,
                    messageId = "keep-" + UUID.randomUUID(),
                    hiddenFromHome = true,
                    fromMe = true,
                    attachments = Attachments.encode(attachments),
                    sourceLabel = sourceLabel
                )
            )
        )
    }

    suspend fun addText(context: Context, text: String, sourceLabel: String? = null) {
        if (text.isBlank()) return
        insert(context, text.trim(), emptyList(), sourceLabel)
    }

    /** 從相簿選的照片影片：一次選的放在同一則（格子排列） */
    suspend fun addMedia(context: Context, items: List<Attachment>, text: String = "", sourceLabel: String? = null) {
        if (items.isEmpty() && text.isBlank()) return
        insert(context, text.trim(), items, sourceLabel)
    }

    /** 檔案：每個檔案各一則 */
    suspend fun addFiles(context: Context, items: List<Attachment>) {
        items.forEach { a -> insert(context, "", listOf(a), null) }
    }

    /** G11：把通知附的縮圖複製一份到 APP 裡（不放進手機相簿） */
    suspend fun copyPrivate(context: Context, uri: Uri, mimeHint: String? = null): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = runCatching { resolver.getType(uri) }.getOrNull() ?: mimeHint?.takeIf { !it.contains('*') } ?: "image/png"
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "png"
            val stored = UUID.randomUUID().toString() + ".$ext"
            val target = File(dir(context), stored)
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return@runCatching null
            if (target.length() <= 0L) { target.delete(); return@runCatching null }
            Attachment(
                kind = Attachment.Kind.IMAGE,
                uri = stored,
                name = stored,
                size = target.length(),
                mime = mime,
                copied = true
            )
        }.getOrNull()
    }

    /** 把一張圖存進 APP 裡（N2：從網頁抓到的 Reel 預覽圖） */
    suspend fun savePrivate(context: Context, bitmap: android.graphics.Bitmap): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val stored = UUID.randomUUID().toString() + ".jpg"
            val target = File(dir(context), stored)
            target.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
            if (target.length() <= 0L) { target.delete(); return@runCatching null }
            Attachment(
                kind = Attachment.Kind.IMAGE,
                uri = stored,
                name = stored,
                size = target.length(),
                mime = "image/jpeg",
                copied = true
            )
        }.getOrNull()
    }

    /**
     * 把其他 APP 給的檔案存一份：優先存到手機的 MsgBoxKeeper 資料夾（PublicFolder），
     * 存不了（Android 9 以下等）才複製到 APP 裡。
     */
    suspend fun copyIn(context: Context, uri: Uri, mimeHint: String? = null): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var name: String? = null
            var size = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    size = if (c.isNull(1)) 0L else c.getLong(1)
                }
            }
            val mime = resolver.getType(uri) ?: mimeHint?.takeIf { !it.contains('*') }
            val ext = name?.substringAfterLast('.', "")?.takeIf { it.isNotEmpty() }
                ?: mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            val kind = Attachments.kindOf(mime)
            val displayName = name ?: ("MsgBox_" + System.currentTimeMillis() + (ext?.let { ".$it" } ?: ""))

            // 1. 存到手機的 MsgBoxKeeper 資料夾
            val publicUri = runCatching {
                resolver.openInputStream(uri)?.use { input -> PublicFolder.save(context, input, displayName, mime, kind) }
            }.getOrNull()
            if (publicUri != null) {
                return@runCatching Attachment(
                    kind = kind,
                    uri = publicUri.toString(),
                    name = displayName,
                    size = if (size > 0) size else PublicFolder.sizeOf(context, publicUri),
                    mime = mime,
                    copied = false,
                    durationMs = if (kind == Attachment.Kind.VIDEO) MediaInfo.videoDuration(context, publicUri) else 0
                )
            }

            // 2. 存不了：複製到 APP 裡
            val stored = UUID.randomUUID().toString() + (ext?.let { ".$it" } ?: "")
            val target = File(dir(context), stored)
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return@runCatching null
            if (size <= 0) size = target.length()
            Attachment(
                kind = kind,
                uri = stored,
                name = displayName,
                size = size,
                mime = mime,
                copied = true,
                durationMs = if (kind == Attachment.Kind.VIDEO) MediaInfo.videoDuration(context, Uri.fromFile(target)) else 0
            )
        }.getOrNull()
    }

    /**
     * 1.1.6 以前存在 APP 裡的收藏檔案（以及從舊備份還原回來的），搬到手機的 MsgBoxKeeper 資料夾。
     * 每次打開 APP 時檢查一次；搬不了的下次再試。
     */
    suspend fun moveCopiedToPublic(context: Context) = withContext(Dispatchers.IO) {
        if (!PublicFolder.supported) return@withContext
        val dao = AppDatabase.get(context).messageDao()
        dao.allInConversation(KEY).forEach { m ->
            val atts = Attachments.decode(m.attachments)
            if (atts.none { it.copied }) return@forEach
            val moved = mutableListOf<File>()
            val updated = atts.map { a ->
                if (!a.copied) return@map a
                val f = fileOf(context, a) ?: return@map a
                val u = runCatching {
                    f.inputStream().use { PublicFolder.save(context, it, a.name ?: f.name, a.mime, a.kind) }
                }.getOrNull() ?: return@map a
                moved.add(f)
                a.copy(uri = u.toString(), copied = false)
            }
            if (moved.isNotEmpty()) {
                // 先改記錄再刪 APP 裡的舊檔，中途被關掉也不會遺失
                dao.updateAttachments(m.id, Attachments.encode(updated))
                moved.forEach { it.delete() }
            }
        }
    }

    /** 從 Android 分享選單「存到收藏」進來的內容 */
    suspend fun saveShared(context: Context, intent: Intent): Boolean {
        val uris = mutableListOf<Uri>()
        @Suppress("DEPRECATION")
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val u = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
                u?.let { uris.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                list?.let { uris.addAll(it) }
            }
            else -> return false
        }
        // 有些 APP 分享的文字帶格式（不是單純字串），用 getCharSequenceExtra 才拿得到
        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        val copied = uris.mapNotNull { copyIn(context, it, intent.type) }
        val visual = copied.filter { it.isVisual }
        val files = copied.filterNot { it.isVisual }
        val caption = when {
            text.isBlank() -> ""
            subject != null && !text.contains(subject) && LinkFinder.firstUrl(text) != null -> "$subject\n$text"
            else -> text
        }
        if (visual.isNotEmpty()) addMedia(context, visual, caption)
        else if (caption.isNotBlank()) addText(context, caption)
        if (files.isNotEmpty()) addFiles(context, files)
        return copied.isNotEmpty() || caption.isNotBlank()
    }

    /** 刪除一則收藏：存在 APP 裡的複本一起刪（手機相簿與 MsgBoxKeeper 資料夾裡的檔案不受影響） */
    suspend fun delete(context: Context, messages: List<MessageEntity>) = withContext(Dispatchers.IO) {
        messages.forEach { m -> Attachments.decode(m.attachments).forEach { a -> fileOf(context, a)?.delete() } }
        AppDatabase.get(context).messageDao().deleteByIds(messages.map { it.id })
    }

    /**
     * 從一則訊息移除某個附件（資料夾或看圖畫面刪除單一張照片）；移光又沒有文字就刪掉整則。
     * 只刪本 APP 的記錄：手機相簿與 MsgBoxKeeper 資料夾裡的檔案不動（只有存在 APP 裡的複本會一起刪）。
     */
    suspend fun removeAttachment(context: Context, message: MessageEntity, attachment: Attachment) {
        val dao = AppDatabase.get(context).messageDao()
        // 用資料庫裡最新的內容（連續刪同一則裡的好幾張時，畫面上的資料可能還沒更新）
        val latest = dao.getById(message.id) ?: return
        val left = Attachments.decode(latest.attachments).filterNot { it.uri == attachment.uri && it.copied == attachment.copied }
        fileOf(context, attachment)?.delete()
        if (left.isEmpty() && latest.text.isBlank()) dao.deleteByIds(listOf(latest.id))
        else dao.updateAttachments(latest.id, Attachments.encode(left))
    }

    fun hasLink(m: MessageEntity) = LinkFinder.firstUrl(m.text) != null
}
