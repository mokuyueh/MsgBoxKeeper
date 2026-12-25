package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.mokuyueh.msgboxkeeper2026.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 1.4.3 字型（V1～V5）。
 * - 名單上的字型不放在安裝檔裡，按「下載」才從網路抓；網址固定在查證過的版本，抓完比對內容是否完全相同
 * - 從手機匯入的字型：存一份在 APP 裡，編號是「my:檔案代碼」
 * - 設定裡只存字型的編號；空字串＝系統預設
 */
object FontStore {
    class Part(val file: String, val url: String, val sha256: String, val size: Long, val weight: Int)

    class Entry(
        val id: String,
        val nameRes: Int,
        val descRes: Int,
        /** 名單上用該字型寫的名稱（圖） */
        val sampleRes: Int,
        /** 可調粗細的字型：同一個檔案就能顯示一般與粗體 */
        val variable: Boolean,
        val parts: List<Part>,
        val credit: String,
        val source: String,
        /** 1.4.6：適用的 App 語言；名單只列出適合目前語言的字型 */
        val langs: Set<String> = setOf(ZH_TW, EN)
    ) {
        val totalSize = parts.sumOf { it.size }
    }

    // ── 1.4.6 字型名單跟著 App 語言 ──
    const val ZH_TW = "zh-TW"
    const val ZH_CN = "zh-CN"
    const val JA = "ja"
    const val KO = "ko"
    const val TH = "th"
    const val EN = "en"

    /** 目前 App 語言屬於哪一組（沒有翻譯的語言會顯示英文，所以算英文） */
    fun lang(context: Context): String {
        val l = context.resources.configuration.locales[0]
        return when (l.language) {
            "zh" -> if (l.script == "Hans" || (l.script.isEmpty() && l.country in setOf("CN", "SG"))) ZH_CN else ZH_TW
            "ja" -> JA
            "ko" -> KO
            "th" -> TH
            else -> EN
        }
    }

    /** 這個字型能不能用在這個語言：系統預設與自己匯入的都可以；名單上的字型只用在適合的語言 */
    fun fits(id: String, lang: String): Boolean = entry(id)?.let { lang in it.langs } ?: true

    private const val GF = "https://raw.githubusercontent.com/google/fonts/ba5b6e57f9ba58c967fbe54dafb5eaa12fcc77c9/ofl"

    val catalog = listOf(
        Entry(
            "huninn", R.string.font_huninn, R.string.font_huninn_desc, R.drawable.font_name_huninn, false,
            listOf(Part("huninn.ttf",
                "https://raw.githubusercontent.com/justfont/open-huninn-font/f240f9071a78298f379bc087cae2010df11cf477/font/jf-openhuninn-2.1.ttf",
                "9d5bf4932d31fe94c18cd8cfddc98bc1b14ce10f4e354c682179db290a99c825", 4_911_464, 400)),
            "jf open 粉圓 2.1 © justfont Co., Ltd.\nKosugi Maru © MOTOYA CO., LTD. (Apache License 2.0)\nVarela Round © The Varela Round Project Authors",
            "https://justfont.com/huninn/"
        ),
        Entry(
            "iansui", R.string.font_iansui, R.string.font_iansui_desc, R.drawable.font_name_iansui, false,
            listOf(Part("iansui.ttf", "$GF/iansui/Iansui-Regular.ttf",
                "6e6340d80d618a42b48ade9370c34fa37a8210750c6fbc8efe65f23716538a2b", 9_420_560, 400)),
            "芫荽 Iansui © The Iansui Project Authors",
            "https://github.com/ButTaiwan/iansui"
        ),
        Entry(
            "xiaolai", R.string.font_xiaolai, R.string.font_xiaolai_desc, R.drawable.font_name_xiaolai, false,
            listOf(Part("xiaolai.ttf", "https://github.com/lxgw/kose-font/releases/download/v3.126/Xiaolai-Regular.ttf",
                "e2f68daf0e72777a8cf58bc83de1b98634b251e537ddbfca24b0ae50d1802da2", 22_220_806, 400)),
            "小賴字體 Xiaolai 3.126 © LXGW\nSetoFont © Nozomi Seto",
            "https://github.com/lxgw/kose-font"
        ),
        Entry(
            "wenkai", R.string.font_wenkai, R.string.font_wenkai_desc, R.drawable.font_name_wenkai, false,
            listOf(
                Part("wenkai.ttf", "$GF/lxgwwenkaitc/LXGWWenKaiTC-Regular.ttf",
                    "4fcc5aec11cbbf737b0cfab7b63796f7f280087a7a656b2f13342cd5e5318d95", 13_110_528, 400),
                Part("wenkai_bold.ttf", "$GF/lxgwwenkaitc/LXGWWenKaiTC-Bold.ttf",
                    "5c9feadfd928f3ae3860e7d001ad3d0d0c55b0157fff08cd4d51b51aca677f23", 12_881_104, 700)
            ),
            "霞鶩文楷 TC © The LXGW WenKai Project Authors",
            "https://github.com/lxgw/LxgwWenkaiTC"
        ),
        Entry(
            "notosans", R.string.font_notosans, R.string.font_notosans_desc, R.drawable.font_name_notosans, true,
            listOf(Part("notosans.ttf", "$GF/notosanstc/NotoSansTC%5Bwght%5D.ttf",
                "864727d210d54f2537bbe23b3a839436c3992af72de9322af5270897246bd44f", 11_941_968, 400)),
            "思源黑體 Noto Sans TC © Adobe, with Reserved Font Name 'Source'",
            "https://fonts.google.com/noto/specimen/Noto+Sans+TC"
        ),
        Entry(
            "notoserif", R.string.font_notoserif, R.string.font_notoserif_desc, R.drawable.font_name_notoserif, true,
            listOf(Part("notoserif.ttf", "$GF/notoseriftc/NotoSerifTC%5Bwght%5D.ttf",
                "0077e18f57c6908f4a000969880940bdb0dad057c0e8d98b49dc364c3d1b09c6", 16_851_596, 400)),
            "思源宋體 Noto Serif TC © Google Inc. / Adobe",
            "https://fonts.google.com/noto/specimen/Noto+Serif+TC"
        ),
        Entry(
            "notosanssc", R.string.font_notosanssc, R.string.font_notosanssc_desc, R.drawable.font_name_notosanssc, true,
            listOf(
                Part("notosanssc.ttf", "$GF/notosanssc/NotoSansSC%5Bwght%5D.ttf",
                    "a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da", 17_772_300, 400)
            ),
            "思源黑体 Noto Sans SC © Adobe, with Reserved Font Name 'Source'",
            "https://fonts.google.com/noto/specimen/Noto+Sans+SC",
            setOf(ZH_CN)
        ),
        Entry(
            "notoserifsc", R.string.font_notoserifsc, R.string.font_notoserifsc_desc, R.drawable.font_name_notoserifsc, true,
            listOf(
                Part("notoserifsc.ttf", "$GF/notoserifsc/NotoSerifSC%5Bwght%5D.ttf",
                    "050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9", 25_125_512, 400)
            ),
            "思源宋体 Noto Serif SC © Google Inc. / Adobe",
            "https://fonts.google.com/noto/specimen/Noto+Serif+SC",
            setOf(ZH_CN)
        ),
        Entry(
            "wenkaisc", R.string.font_wenkaisc, R.string.font_wenkaisc_desc, R.drawable.font_name_wenkaisc, false,
            listOf(
                Part("wenkaisc.ttf", "https://github.com/lxgw/LxgwWenKai/releases/download/v1.522/LXGWWenKai-Regular.ttf",
                    "39ad71264b588165b469e35e6afb162a378dacd1f95348160240ba9038ac3009", 25_575_676, 400)
            ),
            "霞鹜文楷 1.522 © LXGW\nKlee © Fontworks Inc.",
            "https://github.com/lxgw/LxgwWenKai",
            setOf(ZH_CN)
        ),
        Entry(
            "kosugimaru", R.string.font_kosugimaru, R.string.font_kosugimaru_desc, R.drawable.font_name_kosugimaru, false,
            listOf(
                Part("kosugimaru.ttf", "${GF.replace("/ofl", "/apache")}/kosugimaru/KosugiMaru-Regular.ttf",
                    "4b8d0022c8dadd090ef67cd1f71f130714767af7806cba2eb4ebe4b0271c1d68", 3_565_716, 400)
            ),
            "Kosugi Maru © MOTOYA CO., LTD. (Apache License 2.0)",
            "https://fonts.google.com/specimen/Kosugi+Maru",
            setOf(JA)
        ),
        Entry(
            "kleeone", R.string.font_kleeone, R.string.font_kleeone_desc, R.drawable.font_name_kleeone, false,
            listOf(
                Part("kleeone.ttf", "$GF/kleeone/KleeOne-Regular.ttf",
                    "bf4063f030cc2ae6adf0a11424a1888e5c0eb4438f1f6d02f52294af868e9b3a", 8_724_204, 400),
                Part("kleeone_bold.ttf", "$GF/kleeone/KleeOne-SemiBold.ttf",
                    "b031ec426c23ca1143ef1f7d58bee7a79efe119ed654152f121c922202b303fd", 8_905_128, 700)
            ),
            "Klee One © Fontworks Inc.",
            "https://fonts.google.com/specimen/Klee+One",
            setOf(JA)
        ),
        Entry(
            "notosansjp", R.string.font_notosansjp, R.string.font_notosansjp_desc, R.drawable.font_name_notosansjp, true,
            listOf(
                Part("notosansjp.ttf", "$GF/notosansjp/NotoSansJP%5Bwght%5D.ttf",
                    "c2f3b4d463500a2ddcd3849cded1fceeb9fd6d1c32e6cbecd568453ba50fc68f", 9_589_900, 400)
            ),
            "Noto Sans JP © Adobe, with Reserved Font Name 'Source'",
            "https://fonts.google.com/noto/specimen/Noto+Sans+JP",
            setOf(JA)
        ),
        Entry(
            "nanumgothic", R.string.font_nanumgothic, R.string.font_nanumgothic_desc, R.drawable.font_name_nanumgothic, false,
            listOf(
                Part("nanumgothic.ttf", "$GF/nanumgothic/NanumGothic-Regular.ttf",
                    "76f45ef4a6bcff344c837c95a7dcc26e017e38b5846d5ae0cdcb5b86be2e2d31", 2_054_744, 400),
                Part("nanumgothic_bold.ttf", "$GF/nanumgothic/NanumGothic-Bold.ttf",
                    "f96298f9fb18e364d2370f4c3ce948ac67a2b61af992d7234bc15c42b033c674", 2_073_868, 700)
            ),
            "Nanum Gothic © NHN Corporation",
            "https://fonts.google.com/specimen/Nanum+Gothic",
            setOf(KO)
        ),
        Entry(
            "gowundodum", R.string.font_gowundodum, R.string.font_gowundodum_desc, R.drawable.font_name_gowundodum, false,
            listOf(
                Part("gowundodum.ttf", "$GF/gowundodum/GowunDodum-Regular.ttf",
                    "a6e457933227483a11758fd0947bc74422a106d46f0bf057fdaa5af94a30067d", 7_229_088, 400)
            ),
            "Gowun Dodum © The Gowun Dodum Project Authors",
            "https://fonts.google.com/specimen/Gowun+Dodum",
            setOf(KO)
        ),
        Entry(
            "notosanskr", R.string.font_notosanskr, R.string.font_notosanskr_desc, R.drawable.font_name_notosanskr, true,
            listOf(
                Part("notosanskr.ttf", "$GF/notosanskr/NotoSansKR%5Bwght%5D.ttf",
                    "194018e6b2b293a7964f037b25c0249ce1418bc9ab3c971060a03aa57861e252", 10_414_588, 400)
            ),
            "Noto Sans KR © Adobe, with Reserved Font Name 'Source'",
            "https://fonts.google.com/noto/specimen/Noto+Sans+KR",
            setOf(KO)
        ),
        Entry(
            "sarabun", R.string.font_sarabun, R.string.font_sarabun_desc, R.drawable.font_name_sarabun, false,
            listOf(
                Part("sarabun.ttf", "$GF/sarabun/Sarabun-Regular.ttf",
                    "226d4f368fbc0457990ddef2692679badfd2c1a4e89e5ac4d43c10ba7743b2f1", 90_220, 400),
                Part("sarabun_bold.ttf", "$GF/sarabun/Sarabun-Bold.ttf",
                    "d38308ca27d067b9a1b79006337c1f9a66c29aa016d96a9d88d3801da7fa83b9", 89_804, 700)
            ),
            "Sarabun © The Sarabun Project Authors",
            "https://fonts.google.com/specimen/Sarabun",
            setOf(TH)
        ),
        Entry(
            "mali", R.string.font_mali, R.string.font_mali_desc, R.drawable.font_name_mali, false,
            listOf(
                Part("mali.ttf", "$GF/mali/Mali-Regular.ttf",
                    "e3212f0f9be130743d32a4f174b7d79628daa5db0d72ca4c63c799ae465597bb", 112_756, 400),
                Part("mali_bold.ttf", "$GF/mali/Mali-Bold.ttf",
                    "3e2f421036c3f91eb5ef34650a5cd2116c737a542147769437a9856a455d4462", 112_176, 700)
            ),
            "Mali © The Mali Project Authors",
            "https://fonts.google.com/specimen/Mali",
            setOf(TH)
        )
    )

    fun entry(id: String) = catalog.firstOrNull { it.id == id }

    private const val MY = "my:"
    private const val PREFS = "fonts"
    /** 匯入的檔案大小上限 */
    private const val MAX_IMPORT = 80L * 1024 * 1024

    private fun dir(context: Context) = File(context.filesDir, "fonts").apply { mkdirs() }
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── 狀態 ──

    /** 下載中的字型 → 進度（0～1） */
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress

    /** 字型有增減時加一，畫面重新讀 */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    enum class Error { NETWORK, SPACE, BROKEN, NOT_FONT, TOO_BIG }

    /** 最近一次失敗的原因，顯示過後清掉 */
    private val _error = MutableStateFlow<Error?>(null)
    val error: StateFlow<Error?> = _error
    fun clearError() { _error.value = null }

    fun isReady(context: Context, e: Entry) =
        e.parts.all { p -> File(dir(context), p.file).let { it.exists() && it.length() == p.size } }

    /** 這個編號要用的檔案（檔案、粗細）；沒有或不完整時是空的，畫面改用系統預設 */
    fun filesOf(context: Context, id: String): List<Pair<File, Int>> {
        if (id.startsWith(MY)) {
            val f = File(dir(context), "my_${id.removePrefix(MY)}.font")
            return if (f.exists() && f.length() > 0) listOf(f to 400) else emptyList()
        }
        val e = entry(id) ?: return emptyList()
        return if (isReady(context, e)) e.parts.map { File(dir(context), it.file) to it.weight } else emptyList()
    }

    /** 自己匯入的字型：編號與名稱 */
    fun imported(context: Context): List<Pair<String, String>> =
        prefs(context).all.mapNotNull { (k, v) -> if (k.startsWith(MY) && v is String) k to v else null }
            .filter { filesOf(context, it.first).isNotEmpty() }
            .sortedBy { it.second }

    fun nameOf(context: Context, id: String): String? =
        if (filesOf(context, id).isEmpty()) null
        else if (id.startsWith(MY)) prefs(context).getString(id, null)
        else entry(id)?.let { context.getString(it.nameRes) }

    // ── 下載（V2） ──

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()

    /** 在背景下載，完成後自動套用；離開字型頁也會繼續 */
    @Synchronized
    fun download(context: Context, e: Entry) {
        val app = context.applicationContext
        if (jobs[e.id]?.isActive == true) return
        _progress.update { it + (e.id to 0f) }
        jobs[e.id] = scope.launch {
            try {
                if (dir(app).usableSpace < e.totalSize + 20L * 1024 * 1024) {
                    _error.value = Error.SPACE
                    return@launch
                }
                var done = 0L
                for (p in e.parts) {
                    val out = File(dir(app), p.file)
                    if (!(out.exists() && out.length() == p.size)) {
                        fetch(p, File(dir(app), p.file + ".part"), out) { n ->
                            _progress.update { it + (e.id to ((done + n).toFloat() / e.totalSize).coerceIn(0f, 1f)) }
                        }
                    }
                    done += p.size
                }
                if (filesOf(app, e.id).any { !loadable(it.first) }) throw BrokenFont()
                _revision.update { it + 1 }
                SettingsRepository(app).setFontId(e.id)
            } catch (c: CancellationException) {
                throw c
            } catch (b: BrokenFont) {
                e.parts.forEach { File(dir(app), it.file).delete() }
                _error.value = Error.BROKEN
            } catch (_: Exception) {
                _error.value = Error.NETWORK
            } finally {
                e.parts.forEach { File(dir(app), it.file + ".part").delete() }
                _progress.update { it - e.id }
            }
        }
    }

    @Synchronized
    fun cancel(id: String) { jobs.remove(id)?.cancel() }

    private class BrokenFont : Exception()

    private suspend fun fetch(p: Part, part: File, out: File, onProgress: (Long) -> Unit) {
        val conn = (URL(p.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var shown = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        md.update(buf, 0, n)
                        total += n
                        if (total > p.size) throw BrokenFont()
                        if (total - shown > 128 * 1024) { shown = total; onProgress(total) }
                    }
                }
            }
            if (total != p.size || hex(md) != p.sha256) throw BrokenFont()
            if (!part.renameTo(out)) throw IOException("rename")
        } finally {
            conn.disconnect()
        }
    }

    private fun hex(md: MessageDigest) = md.digest().joinToString("") { "%02x".format(it) }

    // ── 匯入（V3） ──

    /** 從手機選的檔案：檢查是不是能用的字型，存一份在 APP 裡並套用 */
    suspend fun importFont(context: Context, uri: Uri): Unit = withContext<Unit>(Dispatchers.IO) {
        val app = context.applicationContext
        val tmp = File(dir(app), "import.part")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val input = app.contentResolver.openInputStream(uri) ?: throw IOException("open")
            input.use {
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = it.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMPORT) { _error.value = Error.TOO_BIG; return@withContext }
                        output.write(buf, 0, n)
                        md.update(buf, 0, n)
                    }
                }
            }
            if (!looksLikeFont(tmp) || !loadable(tmp)) { _error.value = Error.NOT_FONT; return@withContext }
            val code = hex(md).take(16)
            val out = File(dir(app), "my_$code.font")
            if (!out.exists() && !tmp.renameTo(out)) throw IOException("rename")
            val name = displayName(app, uri)?.substringBeforeLast('.')?.trim()?.take(60).orEmpty().ifEmpty { code }
            prefs(app).edit().putString(MY + code, name).apply()
            _revision.update { it + 1 }
            SettingsRepository(app).setFontId(MY + code)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            _error.value = Error.NOT_FONT
        } finally {
            tmp.delete()
        }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /** 檔案開頭是不是 .ttf／.otf */
    private fun looksLikeFont(f: File): Boolean = runCatching {
        val h = ByteArray(4)
        f.inputStream().use { it.read(h) } == 4 &&
            (h.contentEquals(byteArrayOf(0, 1, 0, 0)) || String(h, Charsets.US_ASCII) in setOf("OTTO", "true"))
    }.getOrDefault(false)

    /** 系統讀不讀得了這個字型 */
    fun loadable(f: File): Boolean = runCatching { Typeface.Builder(f).build() != null }.getOrDefault(false)

    // ── 刪除 ──

    /** 刪除下載或匯入的字型；使用中的先換回系統預設 */
    fun delete(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            val repo = SettingsRepository(app)
            val files = filesOf(app, id)
            repo.clearFontIf(id)
            // 等畫面換回系統預設再刪檔案
            delay(600)
            files.forEach { it.first.delete() }
            if (id.startsWith(MY)) prefs(app).edit().remove(id).apply()
            _revision.update { it + 1 }
        }
    }
}
