package com.mokuyueh.msgboxkeeper2026

import android.util.Patterns

/** 找出訊息文字裡的網址 */
object LinkFinder {

    data class Found(val start: Int, val end: Int, val text: String, val url: String)

    fun findAll(text: String): List<Found> {
        val result = mutableListOf<Found>()
        val m = Patterns.WEB_URL.matcher(text)
        while (m.find()) {
            var raw = m.group() ?: continue
            // 網址後面直接接中文、全形標點時，系統會把它們也算進網址；遇到非英數符號就切開
            val cut = raw.indexOfFirst { it.code < 0x21 || it.code > 0x7E }
            if (cut == 0) continue
            if (cut > 0) raw = raw.substring(0, cut)
            raw = raw.trimEnd('.', ',', '!', '?', ';', ':')
            if (raw.isEmpty()) continue
            // 只把「看起來像網址」的當連結：有 http(s):// 或 www. 開頭，或含有「/」的網域路徑
            val looksLikeLink = raw.startsWith("http://", true) || raw.startsWith("https://", true) ||
                raw.startsWith("www.", true) || raw.contains('/')
            if (!looksLikeLink) continue
            result.add(Found(m.start(), m.start() + raw.length, raw, normalize(raw)))
        }
        return result
    }

    fun firstUrl(text: String): String? = findAll(text).firstOrNull()?.url

    private fun normalize(raw: String): String =
        if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
}
