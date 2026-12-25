package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 1.3.1 支線：Instagram 私訊測試（開發者選項裡的開關）。
 *
 * 已用通知記錄的偵錯資訊確認：
 * - 私訊通知的通知類別（Notification channel）是 ig_direct，樣式是對話式通知（MessagingStyle）
 * - 每個聊天室有固定編號 thread_id，寫在通知的 tag（direct|自己的編號;thread_id:xxx）與 shortcutId 裡
 * - 一則通知會帶最近幾則訊息，包含自己回的（發話人編號和「自己」相同）
 */
object Instagram {
    const val PKG = "com.instagram.android"
    const val CHANNEL_DIRECT = "ig_direct"

    private const val PREFS = "instagram_test"
    private const val KEY_ENABLED = "enabled"

    private val _enabled = MutableStateFlow(false)
    @Volatile private var loaded = false

    private fun load(context: Context) {
        if (loaded) return
        _enabled.value = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
        loaded = true
    }

    /** 開發者選項「Instagram 私訊（測試）」是否開啟 */
    fun enabled(context: Context): Boolean { load(context); return _enabled.value }

    fun enabledFlow(context: Context): StateFlow<Boolean> { load(context); return _enabled }

    fun setEnabled(context: Context, on: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, on).apply()
        loaded = true
        _enabled.value = on
    }

    // ── N2：通知沒附圖時，從網頁抓 Reel 預覽圖（實驗室開關，預設關閉）──

    private const val KEY_WEB_THUMB = "web_thumb"
    private const val KEY_WEB_RESULT = "web_thumb_result"
    private const val KEY_WEB_TIME = "web_thumb_time"

    const val WEB_OK = 1
    const val WEB_NO_IMAGE = 2
    const val WEB_NO_NETWORK = 3
    const val WEB_HAD_IMAGE = 4

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun webThumb(context: Context) = prefs(context).getBoolean(KEY_WEB_THUMB, false)
    fun setWebThumb(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_WEB_THUMB, on).apply()

    /** 上一次抓圖的結果與時間（顯示在開發者選項）；沒抓過回傳 null */
    fun webResult(context: Context): Pair<Int, Long>? =
        prefs(context).getInt(KEY_WEB_RESULT, 0).takeIf { it != 0 }?.let { it to prefs(context).getLong(KEY_WEB_TIME, 0L) }

    fun setWebResult(context: Context, result: Int) =
        prefs(context).edit().putInt(KEY_WEB_RESULT, result).putLong(KEY_WEB_TIME, System.currentTimeMillis()).apply()

    /** 通知的 ig_action 裡有 clip_id（Reel 編號）時，換成 Reel 的網址；沒有回傳 null */
    fun reelUrl(igAction: String?): String? {
        val digits = igAction?.substringAfter("clip_id=", "")?.takeWhile { it.isDigit() }.orEmpty()
        var n = digits.toBigIntegerOrNull()?.takeIf { it.signum() > 0 } ?: return null
        // IG 網址裡的代碼＝編號換成 64 進位
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val base = java.math.BigInteger.valueOf(64)
        val code = StringBuilder()
        while (n.signum() > 0) {
            code.append(table[n.mod(base).toInt()])
            n = n.divide(base)
        }
        return "https://www.instagram.com/reel/" + code.reverse() + "/"
    }

    /** IG 聊天室的識別：com.instagram.android|ig|<thread_id> */
    fun keyOf(threadId: String) = "$PKG|ig|$threadId"

    fun isKey(conversationKey: String?) = conversationKey?.startsWith("$PKG|") == true

    /** 從通知的 tag 或 shortcutId 取出 thread_id */
    fun threadIdOf(tag: String?, shortcutId: String?): String? {
        tag?.substringAfter("thread_id:", "")?.takeWhile { it.isLetterOrDigit() }?.takeIf { it.isNotEmpty() }?.let { return it }
        shortcutId?.takeIf { it.startsWith("thread_shortcut_") }?.substringAfterLast('_')?.takeIf { it.isNotEmpty() }?.let { return it }
        return null
    }

    /**
     * G8：找出 Instagram 分享選項中的「Messages」（私訊）。
     * 依序找：類別名稱含 direct、名稱是 Messages／訊息／Direct；都找不到回傳 null（改開一般分享選單）。
     */
    fun directShareTarget(context: Context, mime: String): android.content.ComponentName? = runCatching {
        val probe = Intent(Intent.ACTION_SEND).setType(mime).setPackage(PKG)
        val list = context.packageManager.queryIntentActivities(probe, 0)
        val byClass = list.firstOrNull { it.activityInfo.name.contains("direct", ignoreCase = true) }
        val byLabel = list.firstOrNull {
            val label = it.loadLabel(context.packageManager)?.toString()?.trim().orEmpty()
            label.equals("Messages", true) || label == "訊息" || label == "消息" || label == "メッセージ" ||
                label == "메시지" || label.equals("Direct", true)
        }
        (byClass ?: byLabel)?.activityInfo?.let { android.content.ComponentName(it.packageName, it.name) }
    }.getOrNull()
}

/**
 * G9：IG 通知的類別（push_category）→ 顯示文字。沒有文字的 GIF、Reel、相片等用這個代替，
 * 不顯示空白或英文代碼。
 */
fun Instagram.labelFor(category: String?, image: Boolean): String {
    val c = category?.lowercase().orEmpty()
    val res = when {
        "gif" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_gif
        "clip" in c || "reel_share" in c && "story" !in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_reel
        "story" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_story
        "media_share" in c || "post" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_post
        "voice" in c || "audio" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_voice
        "video" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_video
        "sticker" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_sticker
        "like" in c || "reaction" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_like
        image || "photo" in c || "media" in c || "visual" in c -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_photo
        else -> com.mokuyueh.msgboxkeeper2026.R.string.ig_type_other
    }
    val ctx = com.mokuyueh.msgboxkeeper2026.MsgBoxApp.instance ?: return "[$c]"
    return ctx.getString(res)
}

/** 訊息分頁的分類（全部／LINE／Instagram） */
const val SOURCE_ALL = 0
const val SOURCE_LINE = 1
const val SOURCE_IG = 2
