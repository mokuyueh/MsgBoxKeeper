package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 貼圖圖片：LINE 通知裡附有貼圖的網址（LINE 官方圖片伺服器），
 * 第一次看到時下載一份存在 APP 裡，之後直接用存好的，不用再下載。
 */
object StickerStore {
    private val memory = LruCache<String, Bitmap>(60)

    fun cached(url: String): Bitmap? = memory.get(url)

    /** 確保貼圖已下載，回傳存好的檔案；下載失敗回傳 null */
    suspend fun ensure(context: Context, url: String): File? = withContext(Dispatchers.IO) {
        val file = fileFor(context, url)
        if (file.exists() && file.length() > 0) return@withContext file
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null

        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val tmp = File(file.parentFile, file.name + ".tmp")
                connection.inputStream.use { input ->
                    FileOutputStream(tmp).use { output -> input.copyTo(output) }
                }
                // 確認真的是圖片才保留
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmp.path, bounds)
                if (bounds.outWidth <= 0) {
                    tmp.delete()
                    null
                } else {
                    tmp.renameTo(file)
                    file
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        memory.get(url)?.let { return it }
        val file = ensure(context, url) ?: return null
        val bitmap = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()
        } ?: return null
        memory.put(url, bitmap)
        return bitmap
    }

    /** 給狀態欄通知用的圖片位址，並允許系統介面讀取 */
    fun shareableUri(context: Context, file: File): Uri? = runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        context.grantUriPermission("com.android.systemui", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        uri
    }.getOrNull()

    fun existingFile(context: Context, url: String): File? =
        fileFor(context, url).takeIf { it.exists() && it.length() > 0 }

    private fun fileFor(context: Context, url: String): File {
        val dir = File(context.filesDir, "stickers")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("MD5").digest(url.toByteArray(Charsets.UTF_8))
        return File(dir, digest.joinToString("") { "%02x".format(it) } + ".png")
    }
}
