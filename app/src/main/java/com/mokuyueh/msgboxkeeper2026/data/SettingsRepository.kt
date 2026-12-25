package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "settings")

/**
 * themeMode：0 跟隨系統、1 淺色、2 深色、3 黑色（1.4.0，深色＋全黑背景）
 * fontApp／fontChat：FONT_SCALES 的第幾格；zoom：ZOOM_SCALES 的第幾格（1.4.1）
 * （語言設定由 Android 系統本身保存，不在這裡）
 */
data class AppSettings(
    val themeMode: Int = 0,
    /** 字體大小：應用程式、聊天室各自的刻度 */
    val fontApp: Int = SettingsRepository.FONT_DEFAULT,
    val fontChat: Int = SettingsRepository.FONT_DEFAULT,
    /** 粗體：應用程式、聊天室各自的開關 */
    val boldApp: Boolean = false,
    val boldChat: Boolean = false,
    /** 螢幕縮放的刻度 */
    val zoom: Int = SettingsRepository.ZOOM_DEFAULT,
    /** 1.4.3 字型編號（FontStore；空字串＝系統預設） */
    val fontId: String = "",
    /** 聊天室（對話內容與收藏）一併套用選的字型；關閉時用系統預設 */
    val fontInChat: Boolean = true,
    val mergedNotifications: Boolean = true,
    /** 上次停留的分頁：home / messages / settings */
    val lastTab: String = "home",
    /** LINE 來電提醒：0 關閉、1 只跳一次、2 每 3 秒提醒一次、3 持續響鈴直到接起或掛斷 */
    val callAlertMode: Int = 1,
    /** 新聊天室的預設：移除原通知（1.4.6 以前是「隱藏 LINE 原本的通知」總開關；各聊天室另外設定） */
    val hideLineNotifications: Boolean = false,
    /** 歡迎畫面（初次使用導覽）已經看完 */
    val onboardingDone: Boolean = false,
    /** 訊息頁排序：0 依收到訊息的時間、1 依未讀訊息 */
    val conversationSort: Int = 0,
    /** 實驗室：收藏（null＝還沒決定，打開 APP 時依有沒有收藏內容決定） */
    val keepEnabled: Boolean? = null,
    /** 開發者模式（設定連點版本號開啟） */
    val devMode: Boolean = false,
    /** 通知記錄：收錄所有 APP 的通知 */
    val notiLogEnabled: Boolean = false,
    /** 通知記錄保留天數 */
    val notiLogDays: Int = 7,
    /** 通知記錄也收常駐通知（音樂播放、充電、下載進度等） */
    val notiLogOngoing: Boolean = false,
    /** 通知記錄不收錄的 APP（套件名稱） */
    val notiLogExcluded: Set<String> = emptySet(),
    /** 通知記錄裡先不顯示的 APP（照樣記錄） */
    val notiLogHidden: Set<String> = emptySet(),
    /** 通知記錄：釘選在分類列最前面的 APP（上限 5 個） */
    val notiLogPinned: Set<String> = emptySet(),
    /** 開發者選項：通知記錄的選單顯示「偵錯資訊」 */
    val notiLogDebug: Boolean = false,
    /** 實驗室：定時發送（1.4.6 從開發者選項移到實驗室） */
    val delayEnabled: Boolean = false,
    /** 定時發送首次對話框已看過（勾選不再顯示） */
    val delayIntroShown: Boolean = false,
    /** 清除通知前再次確認：單日清除 */
    val confirmClearDay: Boolean = true,
    /** 清除通知前再次確認：全部清除（整個 App／全部） */
    val confirmClearBatch: Boolean = true,
    /** 1.4.0 調色盤總開關：關閉時整個 APP 只用黑、灰、白 */
    val paletteOn: Boolean = true,
    /** 配色分頁：-1 還沒選過（預設）、0 桌布色彩、1 基本色彩、2 精選配色 */
    val paletteKind: Int = -1,
    /** 分頁裡選的第幾格（桌布色彩第 0 格＝與系統相同；基本色彩最後一格＝自訂） */
    val paletteIndex: Int = 0,
    /** 實際套用的主色／輔色（ARGB；輔色 0＝自動搭配） */
    val seedPrimary: Int = 0,
    val seedAccent: Int = 0,
    /** 「自訂」記住的主色／輔色（輔色 0＝自動搭配） */
    val customPrimary: Int = 0xFF1E88E5.toInt(),
    val customAccent: Int = 0
) {
    /** 收藏是否開啟（還沒決定時當作關閉） */
    val keepOn get() = keepEnabled == true
    /** 底部是否顯示「通知」分頁（1.1.11 起通知記錄是正式功能） */
    val notiLogTab get() = notiLogEnabled
    /** 選單是否顯示「偵錯資訊」 */
    val showDebug get() = devMode && notiLogDebug
    /** 是否可以延遲發送 */
    val delayOn get() = delayEnabled
}

class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext

    val settings: Flow<AppSettings> = appContext.settingsStore.data.map { p ->
        AppSettings(
            themeMode = p[THEME_MODE] ?: 0,
            // 1.4.1 以前只有小／標準／大／特大：換成對應的刻度，應用程式與聊天室先用同一個
            fontApp = p[FONT_APP] ?: oldFontIndex(p[FONT_SIZE]),
            fontChat = p[FONT_CHAT] ?: oldFontIndex(p[FONT_SIZE]),
            boldApp = p[BOLD_APP] ?: false,
            boldChat = p[BOLD_CHAT] ?: false,
            zoom = p[ZOOM] ?: ZOOM_DEFAULT,
            fontId = p[FONT_ID].orEmpty(),
            fontInChat = p[FONT_IN_CHAT] ?: true,
            mergedNotifications = p[MERGED] ?: true,
            lastTab = p[LAST_TAB] ?: "home",
            callAlertMode = p[CALL_ALERT] ?: 1,
            hideLineNotifications = p[HIDE_LINE] ?: false,
            onboardingDone = p[ONBOARDING_DONE] ?: false,
            conversationSort = p[CONV_SORT] ?: 0,
            keepEnabled = p[KEEP_ENABLED],
            devMode = p[DEV_MODE] ?: false,
            notiLogEnabled = p[NOTI_LOG] ?: false,
            notiLogDays = p[NOTI_LOG_DAYS] ?: 7,
            notiLogOngoing = p[NOTI_LOG_ONGOING] ?: false,
            notiLogExcluded = p[NOTI_LOG_EXCLUDED] ?: emptySet(),
            notiLogHidden = p[NOTI_LOG_HIDDEN] ?: emptySet(),
            notiLogPinned = p[NOTI_LOG_PINNED] ?: emptySet(),
            notiLogDebug = p[NOTI_LOG_DEBUG] ?: false,
            delayEnabled = p[DELAY_ENABLED] ?: false,
            delayIntroShown = p[DELAY_INTRO_SHOWN] ?: false,
            confirmClearDay = p[CONFIRM_CLEAR_DAY] ?: true,
            confirmClearBatch = p[CONFIRM_CLEAR_BATCH] ?: true,
            paletteOn = p[PALETTE_ON] ?: true,
            paletteKind = p[PALETTE_KIND] ?: -1,
            paletteIndex = p[PALETTE_INDEX] ?: 0,
            seedPrimary = p[SEED_PRIMARY] ?: 0,
            seedAccent = p[SEED_ACCENT] ?: 0,
            customPrimary = p[CUSTOM_PRIMARY] ?: 0xFF1E88E5.toInt(),
            customAccent = p[CUSTOM_ACCENT] ?: 0
        )
    }

    suspend fun setThemeMode(value: Int) {
        appContext.settingsStore.edit { it[THEME_MODE] = value }
    }

    suspend fun setPaletteOn(value: Boolean) {
        appContext.settingsStore.edit { it[PALETTE_ON] = value }
    }

    /** 選一格配色：記住是哪個分頁的第幾格，以及實際的主色／輔色 */
    suspend fun setPalette(kind: Int, index: Int, primary: Int, accent: Int) {
        appContext.settingsStore.edit {
            it[PALETTE_KIND] = kind
            it[PALETTE_INDEX] = index
            it[SEED_PRIMARY] = primary
            it[SEED_ACCENT] = accent
        }
    }

    /** 調整「自訂」的顏色（同時套用） */
    suspend fun setCustomColors(primary: Int, accent: Int, customIndex: Int) {
        appContext.settingsStore.edit {
            it[CUSTOM_PRIMARY] = primary
            it[CUSTOM_ACCENT] = accent
            it[PALETTE_KIND] = 1
            it[PALETTE_INDEX] = customIndex
            it[SEED_PRIMARY] = primary
            it[SEED_ACCENT] = accent
        }
    }

    /** 字體大小（chat＝聊天室，否則是應用程式） */
    suspend fun setFont(chat: Boolean, index: Int) {
        appContext.settingsStore.edit { it[if (chat) FONT_CHAT else FONT_APP] = index }
    }

    suspend fun setBold(chat: Boolean, value: Boolean) {
        appContext.settingsStore.edit { it[if (chat) BOLD_CHAT else BOLD_APP] = value }
    }

    suspend fun setZoom(index: Int) {
        appContext.settingsStore.edit { it[ZOOM] = index }
    }

    suspend fun setFontId(id: String) {
        appContext.settingsStore.edit { it[FONT_ID] = id }
    }

    /** 刪除字型時：正在用的就是它才換回系統預設 */
    suspend fun clearFontIf(id: String) {
        appContext.settingsStore.edit { if (it[FONT_ID] == id) it[FONT_ID] = "" }
    }

    suspend fun setFontInChat(value: Boolean) {
        appContext.settingsStore.edit { it[FONT_IN_CHAT] = value }
    }

    suspend fun setLastTab(value: String) {
        appContext.settingsStore.edit { it[LAST_TAB] = value }
    }

    suspend fun setCallAlertMode(value: Int) {
        appContext.settingsStore.edit { it[CALL_ALERT] = value }
    }

    suspend fun setMergedNotifications(value: Boolean) {
        appContext.settingsStore.edit { it[MERGED] = value }
    }

    suspend fun setHideLineNotifications(value: Boolean) {
        appContext.settingsStore.edit { it[HIDE_LINE] = value }
    }

    suspend fun setOnboardingDone(value: Boolean) {
        appContext.settingsStore.edit { it[ONBOARDING_DONE] = value }
    }

    suspend fun setConversationSort(value: Int) {
        appContext.settingsStore.edit { it[CONV_SORT] = value }
    }

    suspend fun setKeepEnabled(value: Boolean) {
        appContext.settingsStore.edit { it[KEEP_ENABLED] = value }
        KeepStore.syncShareEntry(appContext, value)
    }

    suspend fun setDevMode(value: Boolean) {
        appContext.settingsStore.edit {
            it[DEV_MODE] = value
            // 關閉開發者模式：偵錯資訊一起關掉（通知記錄與定時發送不受影響）
            if (!value) it[NOTI_LOG_DEBUG] = false
        }
    }

    suspend fun setNotiLogEnabled(value: Boolean) {
        appContext.settingsStore.edit { it[NOTI_LOG] = value }
    }

    suspend fun setNotiLogDays(value: Int) {
        appContext.settingsStore.edit { it[NOTI_LOG_DAYS] = value }
    }

    suspend fun setNotiLogOngoing(value: Boolean) {
        appContext.settingsStore.edit { it[NOTI_LOG_ONGOING] = value }
    }

    suspend fun setConfirmClearDay(value: Boolean) {
        appContext.settingsStore.edit { it[CONFIRM_CLEAR_DAY] = value }
    }

    suspend fun setConfirmClearBatch(value: Boolean) {
        appContext.settingsStore.edit { it[CONFIRM_CLEAR_BATCH] = value }
    }

    suspend fun setNotiLogHidden(pkg: String, hidden: Boolean) {
        appContext.settingsStore.edit {
            val now = it[NOTI_LOG_HIDDEN] ?: emptySet()
            it[NOTI_LOG_HIDDEN] = if (hidden) now + pkg else now - pkg
        }
    }

    suspend fun setNotiLogPinned(pkg: String, pinned: Boolean) {
        appContext.settingsStore.edit {
            val now = it[NOTI_LOG_PINNED] ?: emptySet()
            it[NOTI_LOG_PINNED] = if (pinned) now + pkg else now - pkg
        }
    }

    suspend fun setNotiLogDebug(value: Boolean) {
        appContext.settingsStore.edit { it[NOTI_LOG_DEBUG] = value }
    }

    suspend fun setDelayEnabled(value: Boolean) {
        appContext.settingsStore.edit { it[DELAY_ENABLED] = value }
    }

    suspend fun setDelayIntroShown(value: Boolean) {
        appContext.settingsStore.edit { it[DELAY_INTRO_SHOWN] = value }
    }

    suspend fun setNotiLogExcluded(pkg: String, excluded: Boolean) {
        appContext.settingsStore.edit {
            val now = it[NOTI_LOG_EXCLUDED] ?: emptySet()
            it[NOTI_LOG_EXCLUDED] = if (excluded) now + pkg else now - pkg
        }
    }

    companion object {
        private val THEME_MODE = intPreferencesKey("theme_mode")
        private val FONT_SIZE = intPreferencesKey("font_size")
        private val MERGED = booleanPreferencesKey("merged_notifications")
        private val LAST_TAB = stringPreferencesKey("last_tab")
        private val CALL_ALERT = intPreferencesKey("call_alert_mode")
        private val HIDE_LINE = booleanPreferencesKey("hide_line_notifications")
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val CONV_SORT = intPreferencesKey("conversation_sort")
        private val KEEP_ENABLED = booleanPreferencesKey("keep_enabled")
        private val DEV_MODE = booleanPreferencesKey("dev_mode")
        private val NOTI_LOG = booleanPreferencesKey("noti_log")
        private val NOTI_LOG_DAYS = intPreferencesKey("noti_log_days")
        private val NOTI_LOG_ONGOING = booleanPreferencesKey("noti_log_ongoing")
        private val NOTI_LOG_EXCLUDED = stringSetPreferencesKey("noti_log_excluded")
        private val NOTI_LOG_HIDDEN = stringSetPreferencesKey("noti_log_hidden")
        private val NOTI_LOG_PINNED = stringSetPreferencesKey("noti_log_pinned")
        private val NOTI_LOG_DEBUG = booleanPreferencesKey("noti_log_debug")
        private val DELAY_ENABLED = booleanPreferencesKey("delay_enabled")
        private val DELAY_INTRO_SHOWN = booleanPreferencesKey("delay_intro_shown")
        private val CONFIRM_CLEAR_DAY = booleanPreferencesKey("confirm_clear_day")
        private val CONFIRM_CLEAR_BATCH = booleanPreferencesKey("confirm_clear_batch")

        private val PALETTE_ON = booleanPreferencesKey("palette_on")
        private val PALETTE_KIND = intPreferencesKey("palette_kind")
        private val PALETTE_INDEX = intPreferencesKey("palette_index")
        private val SEED_PRIMARY = intPreferencesKey("seed_primary")
        private val SEED_ACCENT = intPreferencesKey("seed_accent")
        private val CUSTOM_PRIMARY = intPreferencesKey("custom_primary")
        private val CUSTOM_ACCENT = intPreferencesKey("custom_accent")

        private val FONT_APP = intPreferencesKey("font_app")
        private val FONT_CHAT = intPreferencesKey("font_chat")
        private val BOLD_APP = booleanPreferencesKey("bold_app")
        private val BOLD_CHAT = booleanPreferencesKey("bold_chat")
        private val ZOOM = intPreferencesKey("screen_zoom")
        private val FONT_ID = stringPreferencesKey("font_id")
        private val FONT_IN_CHAT = booleanPreferencesKey("font_in_chat")

        /** 字體大小 9 格（85%～145%） */
        val FONT_SCALES = listOf(0.85f, 0.925f, 1f, 1.075f, 1.15f, 1.225f, 1.3f, 1.375f, 1.45f)
        const val FONT_DEFAULT = 2

        /** 螢幕縮放 5 格（90%～130%） */
        val ZOOM_SCALES = listOf(0.9f, 1f, 1.1f, 1.2f, 1.3f)
        const val ZOOM_DEFAULT = 1

        fun fontScale(index: Int) = FONT_SCALES[index.coerceIn(0, FONT_SCALES.lastIndex)]
        fun zoomScale(index: Int) = ZOOM_SCALES[index.coerceIn(0, ZOOM_SCALES.lastIndex)]

        /** 舊的 0 小、1 標準、2 大、3 特大 → 新刻度（倍率相同） */
        private fun oldFontIndex(old: Int?): Int = when (old) {
            0 -> 0
            2 -> 4
            3 -> 6
            else -> FONT_DEFAULT
        }
    }
}
