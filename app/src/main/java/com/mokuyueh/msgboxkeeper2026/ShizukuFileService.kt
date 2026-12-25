package com.mokuyueh.msgboxkeeper2026

import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.system.exitProcess

/**
 * 由 Shizuku 用「ADB 身分」啟動的小服務（跑在另一個程序裡，不是本 APP 的一般程序）。
 * 只做兩件事：列出資料夾、以唯讀方式打開檔案。真正的畫面與處理都在本 APP 裡。
 * Shizuku 規定一定要有不帶參數的建構子。
 */
class ShizukuFileService : IShizukuFileService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun list(dir: String): String = listFolderText(dir)

    override fun open(path: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)

}

/**
 * 列出資料夾：每行「時間(毫秒) 大小 種類 檔名」；資料夾不存在回傳 "!missing"，不能讀回傳 "!denied"。
 * Shizuku 小服務與 Android 10 以下的直接讀檔共用。
 */
internal fun listFolderText(dir: String): String {
    val d = File(dir)
    if (!d.exists()) return "!missing"
    val files = d.listFiles() ?: return "!denied"
    val sb = StringBuilder()
    for (f in files) {
        if (!f.isFile) continue
        val kind = if (f.name.contains('.')) '-' else kindOf(f)
        sb.append(f.lastModified()).append(' ')
            .append(f.length()).append(' ')
            .append(kind).append(' ')
            .append(f.name).append('\n')
    }
    return sb.toString()
}

/** 看檔案開頭幾個位元組判斷種類：i＝圖片、v＝影片、a＝語音、f＝其他 */
private fun kindOf(f: File): Char = runCatching {
    val h = ByteArray(12)
    val n = f.inputStream().use { it.read(h) }
    if (n < 12) return 'f'
    fun at(i: Int, s: String) = s.indices.all { h[i + it] == s[it].code.toByte() }
    when {
        h[0] == 0xFF.toByte() && h[1] == 0xD8.toByte() -> 'i'           // JPG
        h[0] == 0x89.toByte() && at(1, "PNG") -> 'i'
        at(0, "GIF8") -> 'i'
        at(0, "RIFF") && at(8, "WEBP") -> 'i'
        at(4, "ftyp") && (at(8, "M4A") || at(8, "M4B")) -> 'a'           // 語音訊息
        at(4, "ftyp") -> 'v'                                          // MP4／MOV 等影片
        else -> 'f'
    }
}.getOrDefault('f')
