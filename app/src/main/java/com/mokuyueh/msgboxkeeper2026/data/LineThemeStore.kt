package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * LINE 主題包（實驗功能）：使用者自己匯入自己在 LINE 購買的主題檔（themefile.數字，本質是 zip）。
 * 本 APP 不附任何主題、也不提供下載方法。
 *
 * 每個匯入的主題存在 filesDir/line_themes/<識別>/：theme.json、images/、meta.json、cover.png（商店封面，有查到才有）
 */
object LineThemeStore {

    data class Meta(
        val key: String,
        /** LINE 的主題 ID（＝主題資料夾名稱＝LINE STORE 網址裡的那串），不一定有 */
        val themeId: String?,
        /** 主題檔 theme.json 裡的名稱，例如 Pokemon32 */
        val manifestName: String,
        /** 從 LINE STORE 查到的名稱，例如 寶可夢 像素圖2 */
        val storeName: String?,
        /** 使用者自己改的名稱 */
        val customName: String?,
        val importedAt: Long
    ) {
        val displayName: String get() = customName ?: storeName ?: manifestName
    }

    private const val DIR = "line_themes"
    private const val PREFS = "line_themes"
    private const val MAX_BYTES = 40L * 1024 * 1024
    private val UUID_REGEX = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    /** 檔名裡的主題 ID，連同前面的底線、連字號、空格或左括號一起去掉 */
    private val ID_IN_NAME = Regex("[_\\-\\s(\\[]*" + UUID_REGEX.pattern + "[)\\]]?")
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    private val _active = MutableStateFlow<String?>(null)
    /** 目前套用的主題（null＝預設樣式） */
    val active: StateFlow<String?> = _active
    private val _version = MutableStateFlow(0)
    /** 主題清單或名稱有變動就 +1 */
    val version: StateFlow<Int> = _version
    @Volatile private var loaded = false

    /** APP 啟動時讀一次目前套用的主題 */
    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val key = prefs(context).getString("active", null)
        _active.value = key?.takeIf { File(dir(context), it).resolve("theme.json").exists() }
    }

    fun setActive(context: Context, key: String?) {
        // 記住上次用的主題，「套用 LINE 主題」開關關掉再打開時用
        val last = key ?: _active.value
        prefs(context).edit().putString("active", key).apply { if (last != null) putString("last", last) }.apply()
        _active.value = key
    }

    /** 1.4.6：上次套用的主題（正在套用時就是目前這個）；沒套用過、或已刪除時回傳 null */
    fun last(context: Context): Meta? =
        (_active.value ?: prefs(context).getString("last", null))?.let { get(context, it) }

    /** 1.4.6：主題清單用格狀（封面）顯示 */
    fun grid(context: Context): Boolean = prefs(context).getBoolean("grid", false)

    fun setGrid(context: Context, on: Boolean) { prefs(context).edit().putBoolean("grid", on).apply() }

    fun themeDir(context: Context, key: String): File = File(dir(context), key)

    fun list(context: Context): List<Meta> =
        dir(context).listFiles()?.mapNotNull { readMeta(it) }?.sortedByDescending { it.importedAt }.orEmpty()

    fun get(context: Context, key: String): Meta? = readMeta(File(dir(context), key))

    /** 是不是 LINE 主題檔（不看副檔名，打開看裡面有沒有 theme.json） */
    suspend fun looksLikeTheme(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (e.name == "theme.json") return@runCatching true
                    }
                }
            }
            false
        }.getOrDefault(false)
    }

    /** 匯入時名稱怎麼取 */
    sealed class NameMode {
        /** 沿用（重新匯入同一個主題時保留之前改的名字） */
        object Keep : NameMode()
        /** 直接匯入：用檔案原本的名稱 */
        data class File(val name: String) : NameMode()
        /** 自動更名：LINE STORE 的正式名稱，沒有主題 ID 就用主題檔裡的名稱 */
        object Auto : NameMode()
    }

    /** 匯入前先看一下：主題檔裡的名稱與主題 ID（不是主題檔回傳 null） */
    data class Peek(val manifestName: String, val themeId: String?)

    suspend fun peek(context: Context, uri: Uri): Peek? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (e.name == "theme.json") {
                            val json = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                            val name = json.optJSONObject("manifest")?.optString("name")?.takeIf { it.isNotBlank() } ?: "LINE Theme"
                            return@runCatching Peek(name, themeIdOf(context, uri))
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    /** 檔案顯示的名稱（含副檔名） */
    private fun displayNameOf(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /**
     * 主題 ID：先看檔案名稱（例如「主題名稱_d6971a77-….zip」），沒有再看檔案位置（LINE 主題資料夾的編號）。
     * 1.4.5.1：很多檔案管理員給的位置只是一串流水號、不含檔名，只看位置會漏掉。
     */
    private fun themeIdOf(context: Context, uri: Uri): String? =
        (displayNameOf(context, uri)?.let { UUID_REGEX.find(it) } ?: UUID_REGEX.find(Uri.decode(uri.toString())))
            ?.value?.lowercase()

    /** 檔案原本的名稱（去掉副檔名與主題 ID）；像 themefile.24 這種沒意義的名稱回傳 null */
    fun meaningfulFileName(context: Context, uri: Uri): String? {
        val display = displayNameOf(context, uri) ?: uri.lastPathSegment?.substringAfterLast('/')
        val name = display?.trim()?.let {
            val dot = it.lastIndexOf('.')
            // 只去掉像 .zip 這種副檔名；themefile.24 的「.24」不算副檔名
            if (dot > 0 && it.substring(dot + 1).any { ch -> ch.isLetter() }) it.substring(0, dot) else it
        }?.replace(ID_IN_NAME, "")?.trim(' ', '_', '-')
        if (name.isNullOrEmpty()) return null
        if (Regex("(?i)^themefile(\\.\\d+)?$").matches(name)) return null
        return name
    }

    /**
     * 匯入主題檔。檔案位置裡如果有主題資料夾的編號（從「檔案」APP 分享時會有），
     * 就拿來當主題 ID，之後可以到 LINE STORE 查正式名稱。不是主題檔會丟出錯誤。
     */
    suspend fun import(context: Context, uri: Uri, nameMode: NameMode = NameMode.Keep): Meta = withContext(Dispatchers.IO) {
        val bytes = (context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open"))
            .use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_BYTES) throw IllegalStateException("Too large")
                }
                out.toByteArray()
            }
        // 先確認是主題檔、讀出名稱
        var manifestName: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "theme.json") {
                    val json = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    manifestName = json.optJSONObject("manifest")?.optString("name")?.takeIf { it.isNotBlank() } ?: "LINE Theme"
                    break
                }
            }
        }
        val name = manifestName ?: throw IllegalArgumentException("Not a LINE theme")

        val themeId = themeIdOf(context, uri)
        val key = themeId ?: UUID.randomUUID().toString()
        val target = File(dir(context), key)
        val old = readMeta(target)
        target.deleteRecursively()
        target.mkdirs()

        // 只取 theme.json 與 images/ 裡的圖片，其他路徑一律略過
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                val n = e.name
                val ok = n == "theme.json" ||
                    (n.startsWith("images/") && n.count { it == '/' } == 1 && !n.contains("..") && n.length > 7)
                if (!ok) continue
                val f = File(target, n)
                f.parentFile?.mkdirs()
                f.outputStream().use { zip.copyTo(it) }
            }
        }
        val meta = Meta(
            key = key,
            themeId = themeId,
            manifestName = name,
            storeName = old?.storeName,
            customName = when (nameMode) {
                NameMode.Keep -> old?.customName
                is NameMode.File -> nameMode.name
                NameMode.Auto -> null
            },
            importedAt = System.currentTimeMillis()
        )
        writeMeta(target, meta)
        _version.value++
        meta
    }

    fun rename(context: Context, key: String, newName: String?) {
        val meta = get(context, key) ?: return
        writeMeta(File(dir(context), key), meta.copy(customName = newName?.trim()?.takeIf { it.isNotEmpty() }))
        _version.value++
    }

    fun delete(context: Context, key: String) {
        File(dir(context), key).deleteRecursively()
        if (_active.value == key) setActive(context, null)
        _version.value++
    }

    /** 從使用者貼上的 LINE STORE 網址（或直接貼 ID）取出主題 ID */
    fun idFromText(text: String): String? = UUID_REGEX.find(text)?.value?.lowercase()

    fun setThemeId(context: Context, key: String, themeId: String) {
        val meta = get(context, key) ?: return
        writeMeta(File(dir(context), key), meta.copy(themeId = themeId))
        _version.value++
    }

    fun coverFile(context: Context, key: String): File? =
        File(File(dir(context), key), "cover.png").takeIf { it.exists() && it.length() > 0 }

    /**
     * 到 LINE STORE 查主題的正式名稱與封面（公開的商店頁面，不需要登入）。
     * 查不到回傳 false；不影響主題本身的套用。
     */
    suspend fun lookupStore(context: Context, key: String, replaceCustomName: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val meta = get(context, key) ?: return@withContext false
        val id = meta.themeId ?: return@withContext false
        runCatching {
            val html = httpGetText(storeUrl(id)) ?: return@runCatching false
            val title = ogContent(html, "og:title")
                ?.let { android.text.Html.fromHtml(it, android.text.Html.FROM_HTML_MODE_LEGACY).toString() }
                ?.substringBefore(" – ")?.substringBefore(" - ")?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return@runCatching false
            ogContent(html, "og:image")?.takeIf { it.startsWith("https://") }?.let { img ->
                httpGetBytes(img)?.let { File(File(dir(context), key), "cover.png").writeBytes(it) }
            }
            // 重新讀一次：查詢期間名稱可能被改過
            val now = get(context, key) ?: meta
            writeMeta(
                File(dir(context), key),
                now.copy(storeName = title, customName = if (replaceCustomName) null else now.customName)
            )
            _version.value++
            true
        }.getOrDefault(false)
    }

    /** 主題在 LINE STORE 的網址（依 APP 語言） */
    fun storeUrl(themeId: String): String = "https://store.line.me/themeshop/product/$themeId/${storeLanguage()}"

    // ── 排序 ──

    enum class Sort { NAME, DATE, CUSTOM }

    fun sort(context: Context): Sort =
        runCatching { Sort.valueOf(prefs(context).getString("sort", null) ?: "DATE") }.getOrDefault(Sort.DATE)

    fun setSort(context: Context, sort: Sort) {
        prefs(context).edit().putString("sort", sort.name).apply()
        _version.value++
    }

    /** 自訂順序：存成主題識別的清單 */
    fun setCustomOrder(context: Context, keys: List<String>) {
        prefs(context).edit()
            .putString("order", org.json.JSONArray(keys).toString())
            .putString("sort", Sort.CUSTOM.name)
            .apply()
        _version.value++
    }

    /** 依目前的排序方式排好的主題清單 */
    fun sortedList(context: Context): List<Meta> {
        val all = list(context) // 已是新的在前
        return when (sort(context)) {
            Sort.DATE -> all
            Sort.NAME -> {
                val collator = java.text.Collator.getInstance()
                all.sortedWith { a, b -> collator.compare(a.displayName, b.displayName) }
            }
            Sort.CUSTOM -> {
                val order = runCatching {
                    val arr = org.json.JSONArray(prefs(context).getString("order", "[]"))
                    (0 until arr.length()).map { arr.getString(it) }
                }.getOrDefault(emptyList())
                val index = order.withIndex().associate { it.value to it.index }
                // 排序後才新匯入的主題（不在自訂順序裡）放在最上面
                val (known, fresh) = all.partition { it.key in index }
                fresh + known.sortedBy { index[it.key] }
            }
        }
    }

    // ── 內部 ──

    private fun storeLanguage(): String {
        val l = Locale.getDefault()
        return when (l.language) {
            "zh" -> if (l.country == "CN" || l.script == "Hans") "zh-Hans" else "zh-Hant"
            "ja" -> "ja"
            "ko" -> "ko"
            "th" -> "th"
            "id", "in" -> "id"
            else -> "en"
        }
    }

    private fun ogContent(html: String, property: String): String? {
        val tag = Regex("<meta[^>]+property=[\"']$property[\"'][^>]*>", RegexOption.IGNORE_CASE).find(html)?.value
            ?: return null
        return Regex("content=[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", USER_AGENT)
        }

    private fun httpGetText(url: String): String? {
        val conn = open(url)
        return try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) null
            else conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetBytes(url: String): ByteArray? {
        val conn = open(url)
        return try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) null
            else conn.inputStream.use { it.readBytes() }.takeIf { it.size < 4 * 1024 * 1024 }
        } finally {
            conn.disconnect()
        }
    }

    private fun readMeta(dir: File): Meta? {
        val f = File(dir, "meta.json")
        if (!f.exists() || !File(dir, "theme.json").exists()) return null
        return runCatching {
            val o = JSONObject(f.readText())
            Meta(
                key = dir.name,
                themeId = o.optString("themeId").takeIf { it.isNotEmpty() },
                manifestName = o.optString("manifestName", "LINE Theme"),
                storeName = o.optString("storeName").takeIf { it.isNotEmpty() },
                customName = o.optString("customName").takeIf { it.isNotEmpty() },
                importedAt = o.optLong("importedAt")
            )
        }.getOrNull()
    }

    private fun writeMeta(dir: File, m: Meta) {
        val o = JSONObject()
            .put("themeId", m.themeId ?: "")
            .put("manifestName", m.manifestName)
            .put("storeName", m.storeName ?: "")
            .put("customName", m.customName ?: "")
            .put("importedAt", m.importedAt)
        File(dir, "meta.json").writeText(o.toString())
    }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
