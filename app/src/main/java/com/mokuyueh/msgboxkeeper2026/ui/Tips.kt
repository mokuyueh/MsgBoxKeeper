package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Context
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mokuyueh.msgboxkeeper2026.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * 提示泡泡（Material 的「工具提示 Tooltip」）：第一次進到某頁時，在重點按鈕旁邊說明一次。
 * 看過的記在手機裡；設定 →「使用說明」→「重新顯示提示」可以全部重來。
 */
object Tips {
    const val HOME_DAY = "home_day"
    const val CONV_LONG_PRESS = "conv_long_press"
    const val CHAT_LONG_PRESS = "chat_long_press"
    const val CHAT_OPEN_LINE = "chat_open_line"
    const val CHAT_INPUT_READ = "chat_input_read"
    const val THEME_IMPORT = "theme_import"
    /** 字型下載前的提示視窗：勾選「不再顯示」後記為看過（「重新顯示提示」可以恢復） */
    const val FONT_DOWNLOAD = "font_download"

    private const val PREFS = "tips"

    /** 每次有提示看完或被重設時加 1，讓畫面重新判斷 */
    val version = MutableStateFlow(0)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun seen(context: Context, id: String): Boolean = prefs(context).getBoolean(id, false)

    fun markSeen(context: Context, id: String) {
        prefs(context).edit().putBoolean(id, true).apply()
        version.value++
    }

    fun resetAll(context: Context) {
        prefs(context).edit().clear().apply()
        version.value++
    }
}

/** 歡迎畫面蓋在上面時不要跳提示（提示是獨立的小視窗，會浮在歡迎畫面上） */
val LocalTipsAllowed = compositionLocalOf { true }

/**
 * 包住要說明的元件：還沒看過（且 enabled）就自動跳出提示，按「知道了」或點旁邊關掉後記為看過。
 * 長按元件不會觸發提示（不影響原本的長按選單）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneTimeTip(
    id: String,
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val version by Tips.version.collectAsState()
    val already = remember(id, version) { Tips.seen(context, id) }
    val allowed = LocalTipsAllowed.current
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    var wasShown by remember { mutableStateOf(false) }

    // 1.4.1：提示泡泡是另外的視窗，字體大小跟著 App（泡泡本身的大小不縮放）
    val appFont = com.mokuyueh.msgboxkeeper2026.ui.theme.appWindowDensity().fontScale

    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        tooltip = {
            RichTooltip(
                action = {
                    TextButton(onClick = { scope.launch { state.dismiss() } }) {
                        Text(stringResource(R.string.tip_got_it))
                    }
                }
            ) {
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, appFont)
                ) { Text("💡 $text", style = MaterialTheme.typography.bodyMedium) }
            }
        },
        state = state,
        enableUserInput = false,
        modifier = modifier
    ) { content() }

    LaunchedEffect(already, enabled, allowed) {
        if (!already && enabled && allowed) {
            delay(600)
            scope.launch { runCatching { state.show() } }
        }
    }
    LaunchedEffect(state.isVisible) {
        if (state.isVisible) wasShown = true
        else if (wasShown) {
            wasShown = false
            Tips.markSeen(context, id)
        }
    }
}

/** 某個提示是否已看過（看完會即時更新，用來讓下一個提示接著出現） */
@Composable
fun rememberTipSeen(id: String): Boolean {
    val context = LocalContext.current
    val version by Tips.version.collectAsState()
    return remember(id, version) { Tips.seen(context, id) }
}
