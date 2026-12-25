package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.MergedNotifier
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.BackgroundStore
import com.mokuyueh.msgboxkeeper2026.data.ConversationSummary
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.launch

/**
 * 聊天室通知（設定 → 通知 → 聊天室通知），版面比照通知記錄的「管理 APP」。
 * 1.4.6：每個聊天室兩個開關：
 * - 本 APP：訊息收納盒自己的通知
 * - 原通知：LINE／Instagram 自己的通知；關閉時，等本 APP 的通知出現後移除那一則
 * 「訊息」頁長按的「關閉提醒」等於兩個一起關。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatNotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val dao = remember { AppDatabase.get(context).messageDao() }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val visible by remember { dao.observeConversations(0) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val hidden by remember { dao.observeConversations(1) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var editMode by remember { mutableStateOf(false) }
    var sortByName by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var deleteFor by remember { mutableStateOf<ConversationSummary?>(null) }
    val hiddenKeys = remember(hidden) { hidden.map { it.conversationKey }.toSet() }
    val all = remember(visible, hidden, sortByName) {
        val list = (visible + hidden).filterNot { HelperChat.isHelper(it.conversationKey) }
        if (sortByName) {
            val collator = java.text.Collator.getInstance()
            list.sortedWith { a, b -> collator.compare(a.conversationTitle, b.conversationTitle) }
        } else list.sortedByDescending { it.lastTime }
    }
    val shown = remember(all, query) {
        val q = query.trim()
        if (q.isEmpty()) all else all.filter { it.conversationTitle.contains(q, ignoreCase = true) }
    }
    // 新聊天室的預設：保留原通知
    val keepByDefault = !settings.hideLineNotifications
    fun setDefault(on: Boolean) {
        scope.launch {
            // 現有的聊天室先記住目前的設定，不跟著預設變
            dao.keepCurrentSourceNotif(keepByDefault)
            repo.setHideLineNotifications(!on)
        }
    }

    LargeTitleScaffold(
        title = stringResource(R.string.chat_notif_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.chat_notif_title), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    IconButton(onClick = { editMode = !editMode }) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.notilog_apps_edit),
                            tint = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.Filled.SwapVert, contentDescription = stringResource(R.string.notilog_apps_sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_notif_sort_recent)) },
                                onClick = { sortByName = false; sortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_sort_name)) },
                                onClick = { sortByName = true; sortMenu = false }
                            )
                        }
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item(key = "top") {
                Column {
                    Text(
                        stringResource(R.string.chat_notif_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                    )
                    TextButton(
                        onClick = { openLineNotificationSettings(context) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) { Text(stringResource(R.string.hide_line_mute_button)) }
                    BlockGroup {
                        BlockItem(
                            modifier = Modifier.clickable { setDefault(!keepByDefault) },
                            headlineContent = { Text(stringResource(R.string.chat_notif_default)) },
                            supportingContent = { Text(stringResource(R.string.chat_notif_default_desc)) },
                            trailingContent = { Switch(checked = keepByDefault, onCheckedChange = { setDefault(it) }) }
                        )
                    }
                }
            }
            item(key = "search") {
                DoubleTapSelect {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text(stringResource(R.string.chat_notif_search)) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            if (shown.isNotEmpty()) item(key = "columns") {
                Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 6.dp)) {
                    Text(
                        stringResource(R.string.data_group_chats),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (!editMode) listOf(R.string.chat_notif_col_app, R.string.chat_notif_col_source).forEach {
                        Text(
                            stringResource(it),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }
            }
            itemsIndexed(shown, key = { _, it -> it.conversationKey }) { i, c ->
                val appOn = !c.muted
                val sourceOn = when (c.sourceNotif) { 1 -> true; 2 -> false; else -> keepByDefault }
                Row(
                    Modifier.blockItem(i, shown.size).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(c.conversationTitle, c.isGroup, imageKey = c.conversationKey, size = 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.conversationTitle, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val count = stringResource(R.string.notilog_count, c.messageCount)
                        Text(
                            if (c.conversationKey in hiddenKeys) count + " · " + stringResource(R.string.chat_notif_hidden) else count,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (editMode) {
                        IconButton(onClick = { deleteFor = c }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.chat_action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Switch(checked = appOn, onCheckedChange = { on ->
                            scope.launch {
                                dao.setAppNotif(c.conversationKey, on)
                                if (!on) MergedNotifier.cancel(context, c.conversationKey)
                            }
                        })
                        Spacer(Modifier.width(10.dp))
                        Switch(checked = sourceOn, onCheckedChange = { on -> scope.launch { dao.setSourceNotif(c.conversationKey, on) } })
                    }
                }
            }
        }
    }
    }

    deleteFor?.let { c ->
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.chat_delete_msg, c.conversationTitle, c.messageCount),
            destructive = true,
            onConfirm = {
                deleteFor = null
                scope.launch {
                    dao.deleteConversation(c.conversationKey)
                    MergedNotifier.cancel(context, c.conversationKey)
                    BackgroundStore.clear(context, c.conversationKey)
                }
            },
            onDismiss = { deleteFor = null }
        )
    }
}
