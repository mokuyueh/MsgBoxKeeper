package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * 頭貼存放處：從 LINE 通知裡取得的頭貼圖片，存在 APP 自己的資料夾。
 * 個人用 personKey，聊天室（含群組圖片）用 conversationKey。
 */
object AvatarStore {
    /** 超過這麼久才用新收到的圖片更新（對方換頭貼時會跟著更新） */
    private const val REFRESH_MS = 60 * 60 * 1000L

    private val memory = LruCache<String, Bitmap>(120)
    private val _version = MutableStateFlow(0)
    /** 每存一張新頭貼就 +1，畫面看到變化會重新載入 */
    val version: StateFlow<Int> = _version

    fun personKey(sourceApp: String, name: String): String = "$sourceApp|p|$name"

    fun cached(key: String): Bitmap? = memory.get(key)

    /** 還原備份後：清掉記憶中的舊頭貼，畫面重新載入 */
    fun onRestored() {
        memory.evictAll()
        _version.value = _version.value + 1
    }

    fun load(context: Context, key: String): Bitmap? {
        memory.get(key)?.let { return it }
        val f = fileFor(context, key)
        if (!f.exists()) return null
        val bitmap = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() ?: return null
        memory.put(key, bitmap)
        return bitmap
    }

    fun save(context: Context, key: String, bitmap: Bitmap) {
        val f = fileFor(context, key)
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < REFRESH_MS) return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            tmp.renameTo(f)
            memory.remove(key)
            _version.value = _version.value + 1
        }
    }

    // ── 沒有頭貼時的替代圖：名字第一個字＋彩色圓底 ──

    private val letterCache = LruCache<String, Bitmap>(60)
    private val palette = intArrayOf(
        0xFF5C6BC0.toInt(), 0xFF26A69A.toInt(), 0xFFEF5350.toInt(), 0xFFAB47BC.toInt(),
        0xFF42A5F5.toInt(), 0xFFFFA726.toInt(), 0xFF66BB6A.toInt(), 0xFFEC407A.toInt()
    )

    fun letterAvatar(name: String): Bitmap {
        val label = name.trim().take(1).ifEmpty { "?" }
        letterCache.get(name)?.let { return it }
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[(name.hashCode() and 0x7FFFFFFF) % palette.size] }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, bg)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.45f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val y = size / 2f - (text.descent() + text.ascent()) / 2f
        canvas.drawText(label, size / 2f, y, text)
        letterCache.put(name, bitmap)
        return bitmap
    }

    /** 群組文字頭像的底色：依群組名固定挑一個（App 內、通知、對話泡泡都用同一組顏色） */
    private val groupPalette = intArrayOf(
        0xFF2E7D6B.toInt(), 0xFFC77D3A.toInt(), 0xFF6750A4.toInt(), 0xFF3F6FB5.toInt(),
        0xFFB5406B.toInt(), 0xFF4F7A3A.toInt(), 0xFF8A5A2B.toInt(), 0xFF5B5BA6.toInt()
    )

    fun groupColor(name: String): Int = groupPalette[Math.floorMod(name.hashCode(), groupPalette.size)]

    /**
     * 1.4.4.2 N29：群組的頭像（名稱首字＋底色），給通知與對話泡泡用。
     * 整張塗滿底色，系統裁成圓形或圓角方形都不會露出白邊；字放在中間的可見範圍。
     */
    fun groupIcon(name: String): Bitmap {
        val key = "group|$name"
        letterCache.get(key)?.let { return it }
        val trimmed = name.trim()
        val label = if (trimmed.isEmpty()) "?" else trimmed.substring(0, trimmed.offsetByCodePoints(0, 1))
        val size = 288
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(groupColor(name))
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.32f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(label, size / 2f, size / 2f - (text.descent() + text.ascent()) / 2f, text)
        letterCache.put(key, bitmap)
        return bitmap
    }

    /**
     * 給「對話通知」用的頭貼：Android 會把圖裁成圓形且只露出中間約 2/3，
     * 所以把頭貼放在中間、四周留邊，頭貼才不會被切到。
     */
    fun forConversationIcon(avatar: Bitmap): Bitmap {
        val size = 288
        val inner = 192
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val offset = ((size - inner) / 2).toFloat()
        canvas.drawBitmap(
            avatar,
            null,
            RectF(offset, offset, offset + inner, offset + inner),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return out
    }

    private fun fileFor(context: Context, key: String): File {
        val dir = File(context.filesDir, "avatars")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(dir, "$name.png")
    }
}
