package com.mokuyueh.msgboxkeeper2026

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.LineThemeData
import com.mokuyueh.msgboxkeeper2026.ui.AppRoot
import com.mokuyueh.msgboxkeeper2026.ui.SharedImport
import com.mokuyueh.msgboxkeeper2026.ui.theme.MsgBoxTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.colorSpec
import com.mokuyueh.msgboxkeeper2026.ui.theme.rememberAppFont
import com.mokuyueh.msgboxkeeper2026.ui.theme.textSpec
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import android.widget.Toast
import com.mokuyueh.msgboxkeeper2026.data.KeepStore

class MainActivity : AppCompatActivity() {

    /** 從通知點進來時，要直接打開的聊天室 */
    private val openConversation = mutableStateOf<String?>(null)
    private val openMessages = mutableStateOf(false)

    /** 從 LINE「傳送聊天記錄」分享進來、等著匯入的檔案 */
    private val sharedImport = mutableStateOf<SharedImport?>(null)

    /** 從分享選單「存到收藏」進來：存好後打開收藏分頁 */
    private val openKeep = mutableStateOf(false)

    /** 收到「分享」：取出檔案或文字，並清掉，避免畫面重建（例如切換語言）時又匯入一次 */
    private fun takeShare(intent: Intent?) {
        // 分享選單裡獨立的「存到收藏」
        if (intent?.component?.className?.endsWith(".ShareToKeep") == true &&
            (intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE)
        ) {
            val copy = Intent(intent)
            intent.action = null
            lifecycleScope.launch {
                val ok = KeepStore.saveShared(applicationContext, copy)
                Toast.makeText(
                    applicationContext,
                    getString(if (ok) R.string.keep_saved_toast else R.string.keep_save_failed),
                    Toast.LENGTH_SHORT
                ).show()
                openKeep.value = true
            }
            return
        }
        // 從「檔案」APP 用「開啟」點 LINE 主題檔（themefile.數字）
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            sharedImport.value = SharedImport(intent.data, null, themeOnly = true)
            intent.action = null
            return
        }
        if (intent?.action != Intent.ACTION_SEND) return
        @Suppress("DEPRECATION")
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (uri != null || !text.isNullOrBlank()) sharedImport.value = SharedImport(uri, text)
        intent.action = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openConversation.value = intent?.getStringExtra(EXTRA_CONVERSATION)
        // 用過就清掉，避免切換語言（畫面重建）時又重新打開一次
        intent?.removeExtra(EXTRA_CONVERSATION)
        openMessages.value = intent?.getBooleanExtra(EXTRA_OPEN_MESSAGES, false) ?: false
        intent?.removeExtra(EXTRA_OPEN_MESSAGES)
        // 畫面重建（例如切換語言）時不要再處理同一次分享
        if (savedInstanceState == null) takeShare(intent)
        val repo = SettingsRepository(this)

        setContent {
            // 等設定讀好再顯示畫面，才知道上次停在哪個分頁（也避免深色模式閃一下）
            val loaded by remember { repo.settings.map<AppSettings, AppSettings?> { it } }
                .collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded ?: return@setContent
            // 收藏開關還沒決定好（1.1.10 第一次開啟，MsgBoxApp 正在判斷）：先等一下
            if (settings.keepEnabled == null) return@setContent
            val scope = rememberCoroutineScope()
            // 1.4.6：換了語言，原本選的字型不適合新語言時，自動改回系統預設（下載好的檔案保留）
            val fontLang = com.mokuyueh.msgboxkeeper2026.data.FontStore.lang(this)
            LaunchedEffect(fontLang, settings.fontId) {
                if (!com.mokuyueh.msgboxkeeper2026.data.FontStore.fits(settings.fontId, fontLang)) repo.setFontId("")
            }
            // LINE 主題（實驗功能）：套用時固定淺色
            val activeTheme by LineThemeStore.active.collectAsStateWithLifecycle()
            val lineTheme = remember(activeTheme) {
                activeTheme?.let { LineThemeData.load(LineThemeStore.themeDir(this, it), it) }
            }
            val dark = when {
                lineTheme != null -> false
                settings.themeMode == 1 -> false
                settings.themeMode == 2 || settings.themeMode == 3 -> true
                else -> isSystemInDarkTheme()
            }

            // 讓狀態列圖示的深淺跟著 APP 的深色 / 淺色切換；LINE 主題指定白色圖示時用白色
            val lightStatusIcons = dark || lineTheme?.statusIconsLight == true
            DisposableEffect(dark, lightStatusIcons) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { lightStatusIcons },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { dark }
                )
                onDispose { }
            }

            MsgBoxTheme(darkTheme = dark, text = settings.textSpec(rememberAppFont(settings.fontId)), lineTheme = lineTheme, spec = settings.colorSpec()) {
                AppRoot(
                    startTab = settings.lastTab,
                    onTabRemembered = { tab -> scope.launch { repo.setLastTab(tab) } },
                    openConversation = openConversation.value,
                    onConversationOpened = { openConversation.value = null },
                    openMessagesTab = openMessages.value,
                    onMessagesTabOpened = { openMessages.value = false },
                    sharedImport = sharedImport.value,
                    onSharedImportHandled = { sharedImport.value = null },
                    showOnboarding = !settings.onboardingDone,
                    onOnboardingDone = { done -> scope.launch { repo.setOnboardingDone(done) } },
                    openKeep = openKeep.value,
                    onKeepOpened = { openKeep.value = false },
                    keepOn = settings.keepOn,
                    notiLogTab = settings.notiLogTab
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 1.1.13.4 預存原圖：打開 APP 時，Shizuku 有在執行就在背景補存還沒存的照片
        com.mokuyueh.msgboxkeeper2026.data.LineAlbum.requestPrefetch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShare(intent)
        intent.getStringExtra(EXTRA_CONVERSATION)?.let { openConversation.value = it }
        intent.removeExtra(EXTRA_CONVERSATION)
        if (intent.getBooleanExtra(EXTRA_OPEN_MESSAGES, false)) { openMessages.value = true; intent.removeExtra(EXTRA_OPEN_MESSAGES) }
    }

    companion object {
        const val EXTRA_CONVERSATION = "open_conversation"
        const val EXTRA_OPEN_MESSAGES = "open_messages"
    }
}
