package com.mokuyueh.msgboxkeeper2026.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors

/**
 * 「帶我去看」會跳到的設定：「頁面#項目」。跳過去後會醒目顯示那一項（SettingHighlight）。
 * 1.5.0.1 起只用在導向設定的題目；操作類的題目（長按訊息、打字框、傳圖片、搜尋…）沒有按鈕。
 */
object GuideTarget {
    const val PERMISSIONS = "settings#permissions"
    const val TEST = "notifications#test"
    const val MERGED = "notifications#merged"
    const val CHAT_NOTIFICATIONS = "notifications#chats"
    const val CALL = "notifications#call"
    const val BUBBLES = "notifications#bubbles"
    const val NOTI_LOG = "notilog_settings#notilog"
    const val BACKGROUND = "colors#background"
    const val PALETTE = "colors#palette"
    const val LINE_THEME = "colors#line_theme"
    const val DISPLAY = "settings#display"
    const val BACKUP = "backup#backup"
    const val CLEAR = "settings#clear"
    const val KEEP = "settings#keep"
    const val LINE_ALBUM = "line_album_settings#line_album"
    const val DELAY = "settings#delay"
    const val INSTAGRAM = "settings#instagram"
}

/** 使用說明的分類 */
enum class GuideSection(val titleRes: Int) {
    START(R.string.guide_sec_start),
    NOTIFY(R.string.guide_sec_notify),
    NOTILOG(R.string.notilog_title),
    CHAT(R.string.guide_sec_chat),
    LOOK(R.string.guide_sec_look),
    DATA(R.string.guide_sec_data),
    LABS(R.string.settings_labs)
}

/** 每一題教學：分類、圖示、標題、內容、「帶我去看」要去哪（null＝沒有） */
enum class GuideTopic(
    val section: GuideSection,
    val emoji: String,
    val titleRes: Int,
    val bodyRes: Int,
    val target: String?
) {
    PERMISSIONS(GuideSection.START, "🔑", R.string.guide_permissions_t, R.string.guide_permissions_b, GuideTarget.PERMISSIONS),
    RESTRICTED(GuideSection.START, "🔒", R.string.guide_restricted_t, R.string.restricted_intro, null),
    NOT_RECEIVING(GuideSection.START, "❓", R.string.guide_not_receiving_t, R.string.guide_not_receiving_b, GuideTarget.TEST),
    READ_RECEIPT(GuideSection.START, "👀", R.string.guide_read_t, R.string.guide_read_b, null),
    DATA_SAFETY(GuideSection.START, "🛡️", R.string.guide_safe_t, R.string.guide_safe_b, null),
    MERGED(GuideSection.NOTIFY, "🔔", R.string.guide_merged_t, R.string.guide_merged_b, GuideTarget.MERGED),
    CHAT_NOTIF(GuideSection.NOTIFY, "🔕", R.string.chat_notif_title, R.string.guide_chat_notif_b, GuideTarget.CHAT_NOTIFICATIONS),
    CALL(GuideSection.NOTIFY, "📞", R.string.call_alert_title, R.string.guide_call_b, GuideTarget.CALL),
    BUBBLES(GuideSection.NOTIFY, "🫧", R.string.bubbles_title, R.string.guide_bubbles_b, GuideTarget.BUBBLES),
    NOTI_LOG(GuideSection.NOTILOG, "📋", R.string.guide_notilog_t, R.string.guide_notilog_b, GuideTarget.NOTI_LOG),
    NOTI_APPS(GuideSection.NOTILOG, "👆", R.string.guide_noti_apps_t, R.string.guide_noti_apps_b, null),
    LONG_PRESS(GuideSection.CHAT, "💬", R.string.guide_long_press_t, R.string.guide_long_press_b, null),
    INPUT(GuideSection.CHAT, "⌨️", R.string.guide_input_t, R.string.guide_input_b, null),
    SEND_IMAGES(GuideSection.CHAT, "🖼️", R.string.guide_images_t, R.string.guide_images_b, null),
    BACKGROUND(GuideSection.CHAT, "🎞️", R.string.guide_background_t, R.string.guide_background_b, GuideTarget.BACKGROUND),
    SEARCH(GuideSection.CHAT, "🔍", R.string.guide_search_t, R.string.guide_search_b, null),
    COLORS(GuideSection.LOOK, "🎨", R.string.colors_title, R.string.guide_colors_b, GuideTarget.PALETTE),
    DISPLAY(GuideSection.LOOK, "🔠", R.string.guide_display_t, R.string.guide_display_b, GuideTarget.DISPLAY),
    THEME_IMPORT(GuideSection.LOOK, "🖌️", R.string.guide_theme_t, R.string.guide_theme_b, GuideTarget.LINE_THEME),
    BIG_SCREEN(GuideSection.LOOK, "💻", R.string.guide_big_t, R.string.guide_big_b, null),
    IMPORT_CHAT(GuideSection.DATA, "📥", R.string.guide_import_t, R.string.guide_import_b, null),
    BACKUP(GuideSection.DATA, "💾", R.string.guide_backup_t, R.string.guide_backup_b, GuideTarget.BACKUP),
    CLEAR(GuideSection.DATA, "🧹", R.string.data_clear_title, R.string.guide_clear_b, GuideTarget.CLEAR),
    HIDE_DELETE(GuideSection.DATA, "🗂️", R.string.guide_hide_delete_t, R.string.guide_hide_delete_b, null),
    KEEP(GuideSection.LABS, "🔖", R.string.guide_keep_t, R.string.guide_keep_b, GuideTarget.KEEP),
    LINE_ALBUM(GuideSection.LABS, "📷", R.string.la_title, R.string.guide_album_b, GuideTarget.LINE_ALBUM),
    DELAY(GuideSection.LABS, "⏰", R.string.delay_title, R.string.delay_help, GuideTarget.DELAY),
    INSTAGRAM(GuideSection.LABS, "📸", R.string.ig_test_title, R.string.guide_ig_b, GuideTarget.INSTAGRAM)
}

/** 設定 →「使用說明」：分類教學清單；最下方可叫回小幫手、重播歡迎畫面、重新顯示提示 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(
    onBack: () -> Unit,
    onOpenTopic: (GuideTopic) -> Unit,
    onOpenHelper: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val context = LocalContext.current
    LargeTitleScaffold(
        title = stringResource(R.string.guide_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.guide_title), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            GuideSection.entries.forEach { section ->
                BlockHeader(stringResource(section.titleRes))
                BlockGroup {
                    GuideTopic.entries.filter { it.section == section }.forEach { topic ->
                        GuideRow(topic.emoji, stringResource(topic.titleRes)) { onOpenTopic(topic) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BlockGroup {
                GuideRow("🤖", stringResource(R.string.guide_open_helper), onClick = onOpenHelper)
                GuideRow("▶️", stringResource(R.string.guide_replay_onboarding), onClick = onReplayOnboarding)
                GuideRow("💡", stringResource(R.string.guide_reset_tips)) {
                    Tips.resetAll(context)
                    Toast.makeText(context, context.getString(R.string.guide_tips_reset_done), Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    }
}

@Composable
private fun GuideRow(emoji: String, title: String, onClick: () -> Unit) {
    BlockItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Text(emoji, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
        },
        headlineContent = { Text(title) },
        trailingContent = { BlockArrow() }
    )
}

/**
 * 一題教學的內容頁。1.5.0 改成方塊分組：每段一個方塊。
 * 內文格式：段落之間空一行；段落第一行是「# 標題」時，標題放在方塊上面。
 */
@Composable
fun GuideTopicScreen(topic: GuideTopic, onBack: () -> Unit, onGo: (String) -> Unit) {
    SettingsPage(stringResource(topic.titleRes), onBack) {
        when (topic) {
            GuideTopic.RESTRICTED -> BlockGroup(dividers = false) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) { RestrictedSettingsSteps() }
            }
            // 和「實驗室 → 定時發送」用同一份說明
            GuideTopic.DELAY -> HelpBlocks(stringResource(topic.bodyRes))
            else -> GuideBlocks(stringResource(topic.bodyRes))
        }
        if (topic == GuideTopic.READ_RECEIPT) {
            NoReadReceiptCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        topic.target?.let { target ->
            Button(
                onClick = { onGo(target) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)
            ) { Text("👉 " + stringResource(R.string.guide_take_me)) }
        }
    }
}

@Composable
private fun GuideBlocks(text: String) {
    text.trim().split("\n\n").forEach { part ->
        val titled = part.startsWith("# ")
        if (titled) BlockHeader(part.substringBefore('\n').removePrefix("# "))
        BlockGroup(dividers = false) {
            Text(
                if (titled) part.substringAfter('\n') else part,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }
}
