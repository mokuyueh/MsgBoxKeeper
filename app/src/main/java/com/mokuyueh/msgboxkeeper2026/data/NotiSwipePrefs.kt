package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** F7：通知記錄左右滑動可以設定的動作 */
enum class SwipeAction { DELETE, MENU, SHOW_FULL, OPEN_NOTI, OPEN_APP, COPY, SHARE, EXCLUDE, JUMP_APP, DEBUG, NONE }

/** F8：滑動靈敏度＝要滑多遠才執行（卡片寬度的比例） */
/** F8／F13：要滑卡片寬度的多少才執行；flick＝快速甩一下也算數 */
enum class SwipeSensitivity(val fraction: Float, val flick: Boolean) { SLOW(0.4f, false), NORMAL(0.2f, true), FAST(0.1f, true) }

data class SwipeSettings(
    val right: SwipeAction = SwipeAction.DELETE,
    val left: SwipeAction = SwipeAction.MENU,
    val sensitivity: SwipeSensitivity = SwipeSensitivity.SLOW
)

/**
 * 通知記錄的滑動設定（預設維持原本：向右刪除、向左開選單、要滑比較遠）。
 * 關掉開發者選項後，設成「偵錯訊息」的方向改回預設。
 */
object NotiSwipePrefs {
    private const val PREFS = "notilog_swipe"
    private val _settings = MutableStateFlow(SwipeSettings())
    @Volatile private var loaded = false

    fun flow(context: Context): StateFlow<SwipeSettings> {
        if (!loaded) {
            val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            _settings.value = SwipeSettings(
                right = enumOr(p.getString("right", null), SwipeAction.DELETE),
                left = enumOr(p.getString("left", null), SwipeAction.MENU),
                sensitivity = runCatching { SwipeSensitivity.valueOf(p.getString("sensitivity", "")!!) }.getOrDefault(SwipeSensitivity.SLOW)
            )
            loaded = true
        }
        return _settings
    }

    fun update(context: Context, s: SwipeSettings) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("right", s.right.name)
            .putString("left", s.left.name)
            .putString("sensitivity", s.sensitivity.name)
            .apply()
        loaded = true
        _settings.value = s
    }

    /** 開發者選項關閉：「偵錯訊息」改回預設 */
    fun dropDebug(context: Context) {
        val s = flow(context).value
        if (s.right == SwipeAction.DEBUG || s.left == SwipeAction.DEBUG) {
            update(
                context,
                s.copy(
                    right = if (s.right == SwipeAction.DEBUG) SwipeAction.DELETE else s.right,
                    left = if (s.left == SwipeAction.DEBUG) SwipeAction.MENU else s.left
                )
            )
        }
    }

    private fun enumOr(v: String?, def: SwipeAction) = runCatching { SwipeAction.valueOf(v!!) }.getOrDefault(def)
}
