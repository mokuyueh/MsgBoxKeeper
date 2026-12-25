package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.mutableStateListOf
import androidx.activity.compose.BackHandler
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import kotlinx.coroutines.launch
import java.util.Calendar

/** 首頁的一天：當天 0 點的時間、顯示用的日期文字、當天的訊息 */
private data class DayGroup(val dayStart: Long, val label: String, val messages: List<MessageEntity>)

private sealed interface HomeDialog {
    data class ClearDay(val group: DayGroup) : HomeDialog
    data object ClearAll : HomeDialog
    data object RemoveSelected : HomeDialog
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

private fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** 首頁：所有收到的訊息，依日期分組，最新的在最上面 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(onOpenConversation: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).messageDao() }
    // K7：還沒讀到資料時是 null（顯示載入圈圈），讀到之後才判斷有沒有內容
    val loadedMessages by remember { dao.observeHome() }.collectAsStateWithLifecycle(initialValue = null)
    val allMessages = loadedMessages ?: emptyList()
    // G1：Instagram 測試關閉時不顯示 IG 訊息（記錄保留）
    val igEnabled by remember { com.mokuyueh.msgboxkeeper2026.data.Instagram.enabledFlow(context) }.collectAsStateWithLifecycle()
    val messages = remember(allMessages, igEnabled) {
        if (igEnabled) allMessages else allMessages.filterNot { com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(it.conversationKey) }
    }
    val permissions = rememberPermissionState()

    val todayLabel = stringResource(R.string.home_today)
    val yesterdayLabel = stringResource(R.string.home_yesterday)
    val today = startOfDay(System.currentTimeMillis())
    val groups = remember(messages, todayLabel, today) {
        messages.groupBy { startOfDay(it.timestamp) }
            .toSortedMap(compareByDescending { it })
            .map { (day, list) ->
                val label = when (day) {
                    today -> todayLabel
                    today - DAY_MS -> yesterdayLabel
                    else -> formatDay(day)
                }
                DayGroup(day, label, list)
            }
    }

    // 展開狀態：沒動過的話，今天展開、其他日期折疊
    val expanded = remember { mutableStateMapOf<Long, Boolean>() }
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<HomeDialog?>(null) }
    // K3：編輯模式（長按一則訊息或選單「編輯訊息」進入），勾選後從首頁移除
    var editMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    fun exitEdit() {
        editMode = false
        selected.clear()
    }
    BackHandler(enabled = editMode) { exitEdit() }
    // 1.4.4 C2：編輯模式的按鈕列在膠囊上方，這時膠囊固定顯示
    LockNav(editMode)

    // Y2：下拉大標題的說明「今天 N 則新訊息」
    val todayCount = remember(messages, today) { messages.count { startOfDay(it.timestamp) == today } }
    LargeTitleScaffold(
        title = stringResource(R.string.app_name),
        subtitle = stringResource(R.string.large_home_sub, todayCount),
        topBar = { titleAlpha ->
            if (editMode) {
                TopAppBar(colors = themedTopBarColors(), windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(onClick = { exitEdit() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    title = { Text(stringResource(R.string.home_selected_count, selected.size)) },
                    actions = {
                        // 全選／全不選
                        TextButton(onClick = {
                            if (selected.size == messages.size) selected.clear()
                            else { selected.clear(); selected.addAll(messages.map { it.id }) }
                        }) {
                            Text(stringResource(if (selected.size == messages.size && messages.isNotEmpty()) R.string.home_select_none else R.string.home_select_all))
                        }
                    }
                )
            } else
            TopAppBar(colors = themedTopBarColors(), windowInsets = WindowInsets(0, 0, 0, 0),
                title = { FadingTitle(stringResource(R.string.app_name), titleAlpha) },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.home_menu))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_edit)) },
                            onClick = {
                                menuOpen = false
                                editMode = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_delete_all)) },
                            onClick = {
                                menuOpen = false
                                dialog = HomeDialog.ClearAll
                            }
                        )
                    }
                }
            )
        }
    ) {
    Scaffold(
        bottomBar = {
            if (editMode) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp).padding(bottom = navSpace()),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Button(
                            enabled = selected.isNotEmpty(),
                            onClick = { dialog = HomeDialog.RemoveSelected },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) { Text(stringResource(R.string.home_remove_selected, selected.size)) }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 16.dp + if (editMode) 0.dp else navSpace())
        ) {
            item(key = "banner") { PermissionBanner(permissions) }

            if (loadedMessages == null) {
                item(key = "loading") { LoadingState() }
            } else if (groups.isEmpty()) {
                item(key = "empty") { EmptyState(stringResource(R.string.home_empty), withArt = true) }
            }

            groups.forEachIndexed { groupIndex, group ->
                val isExpanded = expanded[group.dayStart] ?: (group.dayStart == today)
                item(key = "day-${group.dayStart}") {
                    // 提示泡泡：第一次看到首頁時，說明日期可以折疊
                    OneTimeTip(Tips.HOME_DAY, stringResource(R.string.tip_home_day), enabled = groupIndex == 0) {
                        DayHeader(
                            label = stringResource(R.string.home_day_count, group.label, group.messages.size),
                            expanded = isExpanded,
                            onToggle = { expanded[group.dayStart] = !isExpanded },
                            onClear = { dialog = HomeDialog.ClearDay(group) }
                        )
                    }
                }
                if (isExpanded) {
                    items(group.messages, key = { it.id }) { message ->
                        val isSelected = message.id in selected
                        MessageRow(
                            message,
                            editMode = editMode,
                            selected = isSelected,
                            onLongClick = {
                                if (!editMode) {
                                    editMode = true
                                    selected.add(message.id)
                                }
                            }
                        ) {
                            if (editMode) {
                                if (isSelected) selected.remove(message.id) else selected.add(message.id)
                            } else onOpenConversation(message.conversationKey)
                        }
                    }
                }
            }
        }
    }
    }

    when (val d = dialog) {
        is HomeDialog.ClearDay -> ConfirmDialog(
            title = stringResource(R.string.home_clear_day),
            text = stringResource(R.string.home_clear_day_msg, d.group.label, d.group.messages.size),
            onConfirm = {
                dialog = null
                scope.launch {
                    dao.hideFromHomeBetween(d.group.dayStart, d.group.dayStart + DAY_MS)
                    Toast.makeText(context, context.getString(R.string.home_cleared), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { dialog = null }
        )
        HomeDialog.ClearAll -> ConfirmDialog(
            title = stringResource(R.string.home_delete_all),
            text = stringResource(R.string.home_delete_all_msg),
            onConfirm = {
                dialog = null
                scope.launch {
                    dao.hideAllFromHome()
                    Toast.makeText(context, context.getString(R.string.home_cleared), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { dialog = null }
        )
        HomeDialog.RemoveSelected -> ConfirmDialog(
            title = stringResource(R.string.home_remove_title),
            text = stringResource(R.string.home_remove_msg, selected.size),
            onConfirm = {
                dialog = null
                val ids = selected.toList()
                scope.launch {
                    dao.hideFromHomeIds(ids)
                    exitEdit()
                    Toast.makeText(context, context.getString(R.string.home_cleared), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { dialog = null },
            destructive = true
        )
        null -> Unit
    }
}

@Composable
private fun DayHeader(label: String, expanded: Boolean, onToggle: () -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClear) {
            Icon(
                Icons.Filled.DeleteSweep,
                contentDescription = stringResource(R.string.home_clear_day),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.confirm),
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: MessageEntity,
    editMode: Boolean = false,
    selected: Boolean = false,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else ListItemDefaults.colors(),
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (editMode) {
                    Icon(
                        if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                    Spacer(Modifier.width(12.dp))
                }
                SourceBadge(message.conversationKey) { Avatar(message.sender, isGroup = false, imageKey = AvatarStore.personKey(message.sourceApp, message.sender)) }
            }
        },
        overlineContent = if (message.isGroup) {
            { Text(message.conversationTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else null,
        headlineContent = { Text(message.sender, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val sticker = message.stickerUrl
            if (sticker != null) StickerImage(sticker, message.text, 80.dp) else Text(message.text)
        },
        trailingContent = {
            Text(formatTime(message.timestamp), style = MaterialTheme.typography.labelSmall)
        }
    )
}
