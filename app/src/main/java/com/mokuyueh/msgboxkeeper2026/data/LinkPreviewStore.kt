package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.Html
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 連結預覽（Link preview）：到網頁抓「標題、網站名稱、縮圖」。
 * 資料來自網頁裡給社群分享用的 Open Graph 標籤（og:title、og:image…），LINE、FB 也是用這個。
 * 抓過的存在 APP 資料夾，之後不用再抓、沒網路也看得到。
 */
object LinkPreviewStore {

    data class Preview(
        val url: String,
        val title: String,
        val siteName: String,
        val imageUrl: String?
    )

    /** 抓不到預覽的網址，隔這麼久才再試 */
    private const val RETRY_FAILED_MS = 24 * 60 * 60 * 1000L
    /** 連線失敗（沒網路、逾時）的網址，隔這麼久就再試 */
    private const val RETRY_NETWORK_MS = 10 * 60 * 1000L
    private const val MAX_HTML_BYTES = 600 * 1024
    private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    /** 空殼預覽隔這麼久再重抓 */
    private const val WEAK_RETRY_MS = 60 * 60 * 1000L
    /** 連結預覽機器人的身分（iMessage 等也用這組）：很多網站只把完整的預覽資料給這種身分 */
    private const val BOT_USER_AGENT = "Mozilla/5.0 (compatible) facebookexternalhit/1.1 Facebot Twitterbot/1.0"
    private val GENERIC_TITLES = setOf("youtube", "threads", "instagram", "facebook", "x", "twitter", "tiktok", "line")

    private val memory = LruCache<String, Preview>(200)
    /** 縮圖暫存：以佔用的記憶體大小計算（最多約 24MB），避免長圖太多把記憶體用光 */
    private val imageMemory = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** 已經存好的預覽（不會上網）；沒有或之前抓失敗回傳 null */
    fun cached(context: Context, url: String): Preview? {
        memory.get(url)?.let { return it }
        val f = jsonFile(context, url)
        if (!f.exists()) return null
        return runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()?.also { memory.put(url, it) }
    }

    /**
     * 「空殼」預覽：網站只回了通用頁面（標題只有 YouTube / Threads 這種網站名稱、也沒有縮圖）。
     * 這種結果可以先顯示，但不算抓好，過一陣子會再重抓。
     */
    fun isWeak(p: Preview): Boolean {
        if (p.imageUrl != null) return false
        val t = p.title.trim().lowercase()
        val host = runCatching { URL(p.url).host.removePrefix("www.").lowercase() }.getOrDefault("")
        return t in GENERIC_TITLES || t == p.siteName.trim().lowercase() || t == host
    }

    /** 取得預覽：有存就用存好的，沒有（或只有空殼）就上網抓。抓不到回傳 null */
    suspend fun get(context: Context, url: String): Preview? {
        cached(context, url)?.let { if (!isWeak(it)) return it }
        val lock = locks.getOrPut(url) { Mutex() }
        return lock.withLock {
            val old = cached(context, url)
            if (old != null) {
                if (!isWeak(old)) return@withLock old
                // 空殼：一小時內抓過就先用它，不要一直重抓
                val f = jsonFile(context, url)
                if (System.currentTimeMillis() - f.lastModified() < WEAK_RETRY_MS) return@withLock old
            } else {
                val failMark = failFile(context, url)
                if (failMark.exists() && System.currentTimeMillis() - failMark.lastModified() < RETRY_FAILED_MS) {
                    return@withLock null
                }
            }
            val outcome = withContext(Dispatchers.IO) { runCatching { fetchBest(url) } }
            val result = outcome.getOrNull()
            if (result == null || (old != null && isWeak(result))) {
                if (old != null) {
                    // 還是只有空殼：沿用舊的，一小時後再試
                    runCatching { jsonFile(context, url).setLastModified(System.currentTimeMillis()) }
                    return@withLock old
                }
                // 網頁沒有預覽資料：一天後再試；連線失敗（例如剛好沒網路）：10 分鐘後就再試
                val markTime = if (outcome.isFailure) {
                    System.currentTimeMillis() - RETRY_FAILED_MS + RETRY_NETWORK_MS
                } else {
                    System.currentTimeMillis()
                }
                runCatching {
                    val failMark = failFile(context, url)
                    failMark.writeText("")
                    failMark.setLastModified(markTime)
                }
                return@withLock null
            }
            // 先把縮圖也存好，聊天室打開就直接看得到
            result.imageUrl?.let { downloadImage(context, it) }
            runCatching {
                val f = jsonFile(context, url)
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.writeText(toJson(result).toString())
                tmp.renameTo(f)
                failFile(context, url).delete()
            }
            memory.put(url, result)
            result
        }
    }

    /** 縮圖（已存好的才會有） */
    suspend fun image(context: Context, imageUrl: String): Bitmap? {
        imageMemory.get(imageUrl)?.let { return it }
        val f = imageFile(context, imageUrl)
        if (!f.exists()) downloadImage(context, imageUrl)
        if (!f.exists()) return null
        val bitmap = withContext(Dispatchers.IO) { decodeScaled(f, 720) } ?: return null
        imageMemory.put(imageUrl, bitmap)
        return bitmap
    }

    // ── 抓網頁 ──

    /**
     * 依序嘗試：YouTube 用官方影片資訊查詢（oEmbed）→ 一般瀏覽器身分 → 連結預覽機器人身分。
     * 拿到「非空殼」的就用；都只有空殼就回傳空殼。全部連線失敗會丟出錯誤。
     */
    private fun fetchBest(url: String): Preview? {
        if (isYouTube(url)) runCatching { youTubeOEmbed(url) }.getOrNull()?.let { return it }
        val browser = runCatching { fetch(url, USER_AGENT) }
        browser.getOrNull()?.let { if (!isWeak(it)) return it }
        val bot = runCatching { fetch(url, BOT_USER_AGENT) }
        bot.getOrNull()?.let { if (!isWeak(it)) return it }
        browser.getOrNull()?.let { return it }
        bot.getOrNull()?.let { return it }
        browser.exceptionOrNull()?.let { throw it }
        return null
    }

    /** N2：抓 IG 預覽圖的結果 */
    sealed interface IgImage {
        class Ok(val bitmap: Bitmap) : IgImage
        /** 網頁打得開，但沒有這段 Reel 的預覽圖（私人帳號，或 IG 要求登入） */
        object NoImage : IgImage
        /** 連不上網頁 */
        object NoNetwork : IgImage
    }

    /**
     * N2：從 IG 網頁抓 Reel 的預覽圖。先用連結預覽機器人的身分（IG 通常只給這種身分完整資料），再用一般瀏覽器。
     * 被導到登入頁時只會拿到 IG 的標誌（放在 static 開頭的網址），不能當縮圖。
     */
    suspend fun instagramImage(context: Context, url: String): IgImage = withContext(Dispatchers.IO) {
        var reached = false
        for (agent in listOf(BOT_USER_AGENT, USER_AGENT)) {
            val page = runCatching { fetch(url, agent) }
            if (page.isSuccess) reached = true
            val imageUrl = page.getOrNull()?.imageUrl ?: continue
            val host = runCatching { URL(imageUrl).host.lowercase() }.getOrDefault("")
            if (host.startsWith("static.") || "/rsrc.php" in imageUrl) continue
            image(context, imageUrl)?.let { return@withContext IgImage.Ok(it) }
        }
        if (reached) IgImage.NoImage else IgImage.NoNetwork
    }

    private fun isYouTube(url: String): Boolean {
        val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
    }

    /** YouTube 官方公開的影片資訊（免費、不用金鑰）：標題、頻道、縮圖 */
    private fun youTubeOEmbed(url: String): Preview? {
        val api = "https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode(url, "UTF-8")
        val conn = (URL(api).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val o = JSONObject(String(readLimited(conn, 64 * 1024), Charsets.UTF_8))
            val title = o.optString("title").trim().takeIf { it.isNotEmpty() } ?: return null
            val author = o.optString("author_name").trim()
            return Preview(
                url = url,
                title = title,
                siteName = if (author.isNotEmpty()) "YouTube · $author" else "YouTube",
                imageUrl = o.optString("thumbnail_url").takeIf { it.startsWith("http") }
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun fetch(startUrl: String, userAgent: String): Preview? {
        var url = startUrl
        var redirects = 0
        while (true) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("Accept-Language", "zh-TW,zh;q=0.9,en;q=0.8,ja;q=0.7")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location") ?: return null
                    if (++redirects > 5) return null
                    url = URL(URL(url), location).toString()
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) return null
                val contentType = conn.contentType.orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html", ignoreCase = true)) return null
                val bytes = readLimited(conn, MAX_HTML_BYTES)
                val html = decode(bytes, contentType)
                return parse(startUrl, url, html)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun readLimited(conn: HttpURLConnection, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        conn.inputStream.use { input ->
            val buffer = ByteArray(8192)
            while (out.size() < limit) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
        }
        return out.toByteArray()
    }

    /** 判斷網頁用的文字編碼（台灣有些網站還在用 Big5） */
    private fun decode(bytes: ByteArray, contentType: String): String {
        val fromHeader = Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(contentType)?.groupValues?.get(1)
        val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        val fromMeta = Regex("<meta[^>]+charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
        val charset = listOfNotNull(fromHeader, fromMeta)
            .firstNotNullOfOrNull { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    private fun parse(originalUrl: String, finalUrl: String, html: String): Preview? {
        val metas = Regex("<meta\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
        fun meta(vararg names: String): String? {
            for (name in names) {
                for (tag in metas) {
                    val key = attr(tag, "property") ?: attr(tag, "name") ?: continue
                    if (!key.equals(name, ignoreCase = true)) continue
                    val content = attr(tag, "content")?.let(::unescape)?.trim()
                    if (!content.isNullOrEmpty()) return content
                }
            }
            return null
        }

        val pageTitle = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.let(::unescape)?.replace(Regex("\\s+"), " ")?.trim()
        val title = meta("og:title", "twitter:title") ?: pageTitle?.takeIf { it.isNotEmpty() } ?: return null
        val host = runCatching { URL(finalUrl).host.removePrefix("www.") }.getOrDefault("")
        val siteName = meta("og:site_name", "application-name") ?: host
        val image = meta("og:image:secure_url", "og:image", "twitter:image", "twitter:image:src")
            ?.let { runCatching { URL(URL(finalUrl), it).toString() }.getOrNull() }
            ?.takeIf { it.startsWith("http") }
        return Preview(url = originalUrl, title = title, siteName = siteName, imageUrl = image)
    }

    private fun attr(tag: String, name: String): String? =
        Regex("\\b$name\\s*=\\s*(\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE).find(tag)?.let {
            it.groupValues[2].ifEmpty { it.groupValues[3] }
        }

    private fun unescape(s: String): String = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString()

    // ── 縮圖 ──

    private suspend fun downloadImage(context: Context, imageUrl: String) = withContext(Dispatchers.IO) {
        val f = imageFile(context, imageUrl)
        if (f.exists()) return@withContext
        runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching
                val bytes = readLimited(conn, MAX_IMAGE_BYTES)
                val tmp = File(f.parentFile, f.name + ".tmp")
                FileOutputStream(tmp).use { it.write(bytes) }
                // 確認真的是圖片，並縮小再存（省空間）
                val bitmap = decodeScaled(tmp, 720)
                if (bitmap == null) {
                    tmp.delete()
                } else {
                    FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                    tmp.renameTo(f)
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun decodeScaled(file: File, maxWidth: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    // ── 存檔 ──

    private fun toJson(p: Preview) = JSONObject().apply {
        put("url", p.url)
        put("title", p.title)
        put("site", p.siteName)
        put("image", p.imageUrl ?: "")
    }

    private fun fromJson(o: JSONObject) = Preview(
        url = o.optString("url"),
        title = o.optString("title"),
        siteName = o.optString("site"),
        imageUrl = o.optString("image").takeIf { it.isNotEmpty() }
    )

    private fun dir(context: Context): File =
        File(context.filesDir, "link_previews").apply { if (!exists()) mkdirs() }

    private fun hash(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun jsonFile(context: Context, url: String) = File(dir(context), hash(url) + ".json")
    private fun failFile(context: Context, url: String) = File(dir(context), hash(url) + ".fail")
    private fun imageFile(context: Context, imageUrl: String) = File(dir(context), hash(imageUrl) + ".jpg")
}
