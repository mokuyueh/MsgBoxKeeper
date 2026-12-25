package com.mokuyueh.msgboxkeeper2026

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.LineThemeData
import com.mokuyueh.msgboxkeeper2026.ui.ChatScreen
import com.mokuyueh.msgboxkeeper2026.ui.theme.MsgBoxTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.colorSpec
import com.mokuyueh.msgboxkeeper2026.ui.theme.rememberAppFont
import com.mokuyueh.msgboxkeeper2026.ui.theme.textSpec
import kotlinx.coroutines.flow.map

/**
 * 對話泡泡（Bubbles）展開後的小視窗：顯示本 APP 裡這個聊天室，底部可以直接回覆。
 * 每個聊天室各自一個視窗，由系統管理。
 */
class BubbleActivity : AppCompatActivity() {

    private val conversationKey = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        conversationKey.value = keyFrom(intent)
        val repo = SettingsRepository(this)

        setContent {
            val loaded by remember { repo.settings.map<AppSettings, AppSettings?> { it } }
                .collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded ?: return@setContent
            val key = conversationKey.value ?: return@setContent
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
            MsgBoxTheme(darkTheme = dark, text = settings.textSpec(rememberAppFont(settings.fontId)), lineTheme = lineTheme, spec = settings.colorSpec()) {
                ChatScreen(
                    conversationKey = key,
                    onBack = { finish() },
                    inBubble = true,
                    // 「在 APP 中開啟」：打開完整的 APP 並直接進入這個聊天室（泡泡會自動收起）
                    onOpenInApp = {
                        runCatching {
                            startActivity(
                                Intent(this, MainActivity::class.java)
                                    .putExtra(MainActivity.EXTRA_CONVERSATION, key)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            )
                        }
                    },
                    // 名稱左側返回箭頭：打開完整 App 並切到「訊息」分頁（不進單一聊天室）
                    onOpenMessages = {
                        runCatching {
                            startActivity(
                                Intent(this, MainActivity::class.java)
                                    .putExtra(MainActivity.EXTRA_OPEN_MESSAGES, true)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        keyFrom(intent)?.let { conversationKey.value = it }
    }

    companion object {
        private const val SCHEME = "msgbox"
        private const val HOST = "bubble"

        /** 每個聊天室用不同的網址，系統才會把它們當成不同的泡泡 */
        fun uriFor(conversationKey: String): Uri =
            Uri.Builder().scheme(SCHEME).authority(HOST).appendPath(conversationKey).build()

        private fun keyFrom(intent: Intent?): String? =
            intent?.data?.takeIf { it.scheme == SCHEME }?.pathSegments?.firstOrNull()
    }
}
