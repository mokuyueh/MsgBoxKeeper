package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.ui.theme.ChatTextScope
import com.mokuyueh.msgboxkeeper2026.Permissions
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors

/** 小幫手的一則說明：標題（可無）、內容、按鈕（只有「還有設定沒開」用得到） */
private data class HelperMessage(val title: String?, val body: String, val target: String?, val linkLabel: String? = null)

/**
 * 「訊息收納盒 小幫手」聊天室：像 LINE 官方帳號的歡迎訊息，
 * 一則歡迎訊息＋常用功能的文字簡介（1.5.0.1 起不再每段附按鈕）；底部是「打開使用說明」按鈕。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelperChatScreen(onBack: () -> Unit, onOpenGuide: () -> Unit, inBubble: Boolean = false) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).messageDao() }
    val rows by remember { dao.observeConversation(HelperChat.KEY) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val time = rows.firstOrNull()?.timestamp ?: System.currentTimeMillis()
    val perms = rememberPermissionState()
    val requestPost = rememberNotificationPermissionRequester()

    // 打開就算已讀
    LaunchedEffect(rows.size) { dao.markRead(HelperChat.KEY) }

    val missing = buildList {
        if (!perms.listener) add(stringResource(R.string.perm_listener))
        if (!perms.postNotifications) add(stringResource(R.string.perm_post))
        if (!perms.battery) add(stringResource(R.string.perm_battery))
    }
    val messages = buildList {
        add(HelperMessage(null, stringResource(R.string.helper_msg_welcome), null))
        add(HelperMessage("👀 " + stringResource(R.string.no_read_title), stringResource(R.string.no_read_body), null))
        if (missing.isNotEmpty()) {
            add(
                HelperMessage(
                    "⚠️ " + stringResource(R.string.helper_msg_missing_title, missing.size),
                    missing.joinToString("\n") { "• $it" } + "\n" + stringResource(R.string.helper_msg_missing_body),
                    "perm",
                    stringResource(R.string.helper_go_enable)
                )
            )
        }
        add(HelperMessage("🔔 " + stringResource(R.string.guide_merged_t), stringResource(R.string.helper_msg_merged), null))
        add(HelperMessage("💬 " + stringResource(R.string.helper_msg_chat_t), stringResource(R.string.helper_msg_chat), null))
        add(HelperMessage("⌨️ " + stringResource(R.string.guide_input_t), stringResource(R.string.helper_msg_input), null))
        add(HelperMessage("🔖 " + stringResource(R.string.guide_keep_t), stringResource(R.string.helper_msg_keep), null))
        add(HelperMessage("📋 " + stringResource(R.string.notilog_title), stringResource(R.string.helper_msg_notilog), null))
        add(HelperMessage("🎨 " + stringResource(R.string.colors_title), stringResource(R.string.helper_msg_colors), null))
        add(HelperMessage("💾 " + stringResource(R.string.helper_msg_data_t), stringResource(R.string.helper_msg_data), null))
        add(HelperMessage(null, stringResource(R.string.helper_msg_more), null))
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            colors = themedTopBarColors(),
            modifier = Modifier.themeHeader(),
            navigationIcon = {
                if (!inBubble) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            },
            title = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.helper_name), maxLines = 1)
                        Spacer(Modifier.width(6.dp))
                        OfficialBadge()
                    }
                    Text(
                        stringResource(R.string.helper_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            ChatBackground(HelperChat.KEY, Modifier.matchParentSize())
            ChatTextScope {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                formatDay(time),
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLineTheme.current?.timeColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                    items(messages) { m ->
                        // 只有「還有設定沒開」那一則有按鈕
                        HelperBubble(m, time) {
                            when {
                                !perms.listener -> Permissions.openListenerSettings(context)
                                !perms.postNotifications -> requestPost()
                                else -> Permissions.openBatterySettings(context)
                            }
                        }
                    }
                }
            }
        }
        // 底部：打開使用說明（像 LINE 官方帳號底部的選單列）
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenGuide)
                        .navigationBarsPadding()
                        .height(54.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Menu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.helper_open_guide) + " ▲",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun OfficialBadge() {
    Text(
        stringResource(R.string.helper_badge),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF43A047))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

@Composable
private fun HelperBubble(m: HelperMessage, time: Long, onLink: (String) -> Unit) {
    val t = LocalLineTheme.current
    Row(verticalAlignment = Alignment.Top) {
        AppIconImage(36.dp, corner = 18.dp)
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            BubbleFrame(send = false, highlighted = false, modifier = Modifier.weight(1f, fill = false)) { color, framed ->
                val link = t?.recvLinkColor ?: MaterialTheme.colorScheme.primary
                Column(Modifier.padding(horizontal = if (framed) 4.dp else 14.dp, vertical = if (framed) 2.dp else 10.dp)) {
                    m.title?.let {
                        Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = color)
                    }
                    Text(m.body, style = MaterialTheme.typography.bodyLarge, color = color)
                    if (m.target != null && m.linkLabel != null) {
                        Text(
                            "👉 " + m.linkLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = link,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable { onLink(m.target) }
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                formatClock(time),
                style = MaterialTheme.typography.labelSmall,
                color = t?.timeColor ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
