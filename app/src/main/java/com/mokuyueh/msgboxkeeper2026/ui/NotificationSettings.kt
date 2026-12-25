package com.mokuyueh.msgboxkeeper2026.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.LineNotificationListener
import com.mokuyueh.msgboxkeeper2026.MergedNotifier
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import kotlinx.coroutines.launch

/** 設定 → 通知（1.4.6）：合併通知、聊天室通知、來電提醒、對話泡泡、測試通知都放在這一頁 */
@Composable
fun NotificationSettingsScreen(onBack: () -> Unit, onOpenChatNotifications: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val dao = remember { AppDatabase.get(context).messageDao() }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val visible by remember { dao.observeConversations(0) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val hidden by remember { dao.observeConversations(1) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val requestPost = rememberNotificationPermissionRequester()
    var pickCall by remember { mutableStateOf(false) }
    val callLabels = listOf(
        stringResource(R.string.call_mode_off),
        stringResource(R.string.call_mode_once),
        stringResource(R.string.call_mode_repeat),
        stringResource(R.string.call_mode_insistent)
    )
    // 對話泡泡目前是否允許（從系統設定回來時重新檢查）
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val bubbleStatus = remember(resumeTick) { bubbleStatusText(context) }

    SettingsPage(stringResource(R.string.settings_notifications), onBack) {
        BlockGroup {
            BlockItem(
                modifier = Modifier.settingHighlight("merged").clickable { scope.launch { repo.setMergedNotifications(!settings.mergedNotifications) } },
                leadingContent = { Icon(Icons.Filled.ViewAgenda, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.merge_title)) },
                supportingContent = { Text(stringResource(R.string.merge_desc)) },
                trailingContent = {
                    Switch(
                        checked = settings.mergedNotifications,
                        onCheckedChange = { checked -> scope.launch { repo.setMergedNotifications(checked) } }
                    )
                }
            )
            // 聊天室通知：每個聊天室的本 APP 通知與原通知
            val off = (visible + hidden).count { it.muted && !HelperChat.isHelper(it.conversationKey) }
            BlockItem(
                modifier = Modifier.settingHighlight("chats").clickable { onOpenChatNotifications() },
                leadingContent = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.chat_notif_title)) },
                supportingContent = { Text(stringResource(R.string.chat_notif_desc, off)) },
                trailingContent = { BlockArrow() }
            )
        }
        BlockGroup {
            BlockItem(
                modifier = Modifier.settingHighlight("call").clickable { pickCall = true },
                leadingContent = { Icon(Icons.Filled.Call, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.call_alert_title)) },
                supportingContent = { Text(callLabels[settings.callAlertMode.coerceIn(0, 3)]) },
                trailingContent = { BlockArrow() }
            )
            // 對話泡泡要 Android 11 以上才有，舊手機不顯示
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BlockItem(
                    modifier = Modifier.settingHighlight("bubbles").clickable { openBubbleSettings(context) },
                    leadingContent = { Icon(Icons.Filled.BubbleChart, contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.bubbles_title)) },
                    supportingContent = { Text(bubbleStatus) }
                )
            }
        }
        BlockGroup {
            BlockItem(
                modifier = Modifier.settingHighlight("test").clickable {
                    if (!MergedNotifier.showTest(context, settings.mergedNotifications)) {
                        Toast.makeText(context, context.getString(R.string.test_need_permission), Toast.LENGTH_SHORT).show()
                        requestPost()
                    }
                },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.test_title)) },
                supportingContent = { Text(stringResource(R.string.test_desc)) }
            )
        }
    }

    SubPage(pickCall, stringResource(R.string.call_alert_title), { pickCall = false }) {
        OptionRows(callLabels, settings.callAlertMode) { index -> scope.launch { repo.setCallAlertMode(index) } }
    }
}

/** 對話泡泡的狀態文字（Android 12 起才查得到；更舊的只顯示說明） */
private fun bubbleStatusText(context: Context): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return context.getString(R.string.bubbles_desc)
    val pref = context.getSystemService(NotificationManager::class.java).bubblePreference
    return context.getString(
        when (pref) {
            NotificationManager.BUBBLE_PREFERENCE_ALL -> R.string.bubbles_all
            NotificationManager.BUBBLE_PREFERENCE_SELECTED -> R.string.bubbles_selected
            else -> R.string.bubbles_off
        }
    )
}

/** 打開系統裡本 APP 的「對話泡泡」設定 */
private fun openBubbleSettings(context: Context) {
    val bubble = Intent(Settings.ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    val notif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching { context.startActivity(bubble) }.isFailure) {
        runCatching { context.startActivity(notif) }
    }
}

/** 打開系統裡 LINE 的通知設定（把 LINE 改成靜音，避免和本 APP 的通知響兩次） */
internal fun openLineNotificationSettings(context: Context) {
    val line = LineNotificationListener.LINE_PACKAGE
    val notif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, line)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$line"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(notif) }.isFailure) runCatching { context.startActivity(details) }
}
