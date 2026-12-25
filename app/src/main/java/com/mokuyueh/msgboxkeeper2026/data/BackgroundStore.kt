package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * 聊天室背景：一張「全部共用」的，加上各聊天室可以另外指定的。
 * 選好的圖片會縮小後複製一份存在 APP 裡（相簿刪掉也不影響）；
 * 每張背景各自記住要「調暗多少」（0～80%）。
 */
object BackgroundStore {

    data class Background(val file: File, val dimPercent: Int)

    const val MAX_DIM = 80
    private const val DEFAULT_DIM = 20
    private const val MAX_SIDE = 1600
    private const val PREFS = "chat_backgrounds"
    private const val DIR = "backgrounds"
    private const val DEFAULT_NAME = "default"

    private val memory = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private val _version = MutableStateFlow(0)
    /** 背景有變動就 +1，畫面看到會重新載入 */
    val version: StateFlow<Int> = _version

    /** 這個聊天室要顯示的背景：有個別設定用個別的，否則用共用的；都沒有回傳 null */
    fun resolve(context: Context, conversationKey: String): Background? =
        get(context, conversationKey) ?: get(context, null)

    /** conversationKey = null 代表「全部共用」的那張 */
    fun get(context: Context, conversationKey: String?): Background? {
        val name = nameFor(conversationKey)
        val f = File(dir(context), "$name.jpg")
        if (!f.exists()) return null
        return Background(f, prefs(context).getInt("dim_$name", DEFAULT_DIM))
    }

    /** 從相片挑選器選到的圖片：縮小後存成這張背景 */
    suspend fun import(context: Context, conversationKey: String?, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(context, uri) ?: return@runCatching false
            val name = nameFor(conversationKey)
            val f = File(dir(context), "$name.jpg")
            val tmp = File(f.parentFile, f.name + ".tmp")
            FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(f)
            if (!prefs(context).contains("dim_$name")) prefs(context).edit().putInt("dim_$name", DEFAULT_DIM).apply()
            memory.remove(f.path)
            _version.value = _version.value + 1
            true
        }.getOrDefault(false)
    }

    fun setDim(context: Context, conversationKey: String?, percent: Int) {
        prefs(context).edit().putInt("dim_" + nameFor(conversationKey), percent.coerceIn(0, MAX_DIM)).apply()
        _version.value = _version.value + 1
    }

    /** 移除這張背景（聊天室的話就改回用共用背景） */
    fun clear(context: Context, conversationKey: String?) {
        val name = nameFor(conversationKey)
        val f = File(dir(context), "$name.jpg")
        memory.remove(f.path)
        f.delete()
        prefs(context).edit().remove("dim_$name").apply()
        _version.value = _version.value + 1
    }

    suspend fun loadBitmap(file: File): Bitmap? {
        memory.get(file.path)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() }
            ?: return null
        memory.put(file.path, bitmap)
        return bitmap
    }

    // ── 備份用 ──

    /** 所有背景圖檔（備份時一起打包） */
    fun allFiles(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.toList().orEmpty()

    /** 各背景的調暗程度（備份時一起存） */
    fun allDims(context: Context): Map<String, Int> =
        prefs(context).all.mapNotNull { (k, v) ->
            if (k.startsWith("dim_") && v is Int) k.removePrefix("dim_") to v else null
        }.toMap()

    /** 還原：清掉現有背景，換成備份裡的 */
    fun restoreAll(context: Context, files: Map<String, ByteArray>, dims: Map<String, Int>) {
        dir(context).listFiles()?.forEach { it.delete() }
        files.forEach { (name, bytes) ->
            if (name.endsWith(".jpg") && !name.contains('/')) File(dir(context), name).writeBytes(bytes)
        }
        prefs(context).edit().clear().apply {
            dims.forEach { (k, v) -> putInt("dim_$k", v.coerceIn(0, MAX_DIM)) }
        }.apply()
        memory.evictAll()
        _version.value = _version.value + 1
    }

    // ── 內部 ──

    private fun decode(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(w, h))
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }

    private fun nameFor(conversationKey: String?): String =
        if (conversationKey == null) DEFAULT_NAME
        else "chat_" + MessageDigest.getInstance("MD5").digest(conversationKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
