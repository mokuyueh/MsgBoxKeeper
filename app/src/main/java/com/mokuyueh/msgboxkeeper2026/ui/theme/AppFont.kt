package com.mokuyueh.msgboxkeeper2026.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.data.FontStore
import java.io.File

/**
 * 1.4.3：依字型編號取得字型；系統預設、檔案不在或讀不了時回傳 null（沿用手機的字型）。
 * 字型沒有的字，Android 會自動用手機的字型補上。
 */
@Composable
fun rememberAppFont(id: String): FontFamily? {
    val context = LocalContext.current
    val revision by FontStore.revision.collectAsStateWithLifecycle()
    // 1.4.6：換了語言、原本的字型不適合新語言時，用系統預設
    val config = LocalConfiguration.current
    return remember(id, revision, config) {
        AppFonts.load(context, if (FontStore.fits(id, FontStore.lang(context))) id else "")
    }
}

private object AppFonts {
    private val cache = HashMap<String, FontFamily>()

    @Synchronized
    fun load(context: Context, id: String): FontFamily? {
        if (id.isEmpty()) return null
        val files = FontStore.filesOf(context, id)
        if (files.isEmpty()) { cache.remove(id); return null }
        cache[id]?.let { return it }
        // 先確認讀得了，避免檔案壞掉時整個 APP 打不開
        if (files.any { !FontStore.loadable(it.first) }) return null
        return runCatching { build(files, FontStore.entry(id)?.variable == true) }.getOrNull()?.also { cache[id] = it }
    }

    private fun build(files: List<Pair<File, Int>>, variable: Boolean): FontFamily =
        if (variable) {
            val f = files.first().first
            FontFamily(listOf(400, 500, 700).map { w ->
                Font(f, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
            })
        } else {
            // 只有一種粗細時，粗體由系統模擬加粗
            FontFamily(files.map { (f, w) -> Font(f, FontWeight(w)) })
        }
}
