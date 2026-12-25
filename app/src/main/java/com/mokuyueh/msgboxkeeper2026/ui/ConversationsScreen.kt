package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import com.mokuyueh.msgboxkeeper2026.data.Instagram
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_ALL
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_LINE
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_IG
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Edit
import com.mokuyueh.msgboxkeeper2026.MergedNotifier
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.BackgroundStore
import com.mokuyueh.msgboxkeeper2026.data.ConversationSummary
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.data.hasUnread
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip

/** 訊息頁：像 LINE 的聊天列表，每個人 / 每個群組一列；長按有選單 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationsScreen(onOpenConversation: (String) -> Unit, onOpenSearch: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).messageDao() }
    // F1：資料還沒讀到之前不顯示清單（null），返回時清單才能回到原本捲動的位置
    val loadedConversations by remember { dao.observeConversations(0) }
        .collectAsStateWithLifecycle(initialValue = null)
    val allConversations = loadedConversations ?: emptyList()
    // Y3：「檢視」＝只顯示有未讀的聊天室；G3：分類（全部／LINE／Instagram）
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var source by rememberSaveable { mutableStateOf(SOURCE_ALL) }
    val igEnabled by remember { Instagram.enabledFlow(context) }.collectAsStateWithLifecycle()
    val draftList by remember { AppDatabase.get(context).scheduledDao().observeAllDrafts() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val draftMap = remember(draftList) { draftList.associate { it.conversationKey to it.text } }
    // 排序：0 依收到訊息的時間、1 依未讀訊息（有未讀的在前）；釘選的永遠在最上面。APP 會記住選擇
    val settingsRepo = remember { SettingsRepository(context) }
    val sortMode by remember { settingsRepo.settings.map { it.conversationSort } }
        .collectAsStateWithLifecycle(initialValue = 0)
    // 目前分類（全部／LINE／Instagram）裡的聊天室
    val inSource = remember(allConversations, source, igEnabled) {
        allConversations.filter {
            when {
                !igEnabled -> !Instagram.isKey(it.conversationKey)
                source == SOURCE_LINE -> !Instagram.isKey(it.conversationKey)
                source == SOURCE_IG -> Instagram.isKey(it.conversationKey)
                else -> true
            }
        }
    }
    // K2：三個分類各自的清單（左右滑動切換時，旁邊那頁也要有內容）
    val listsBySource = remember(allConversations, sortMode, unreadOnly, igEnabled) {
        listOf(SOURCE_ALL, SOURCE_LINE, SOURCE_IG).map { src ->
            allConversations
                .filter {
                    when {
                        !igEnabled -> !Instagram.isKey(it.conversationKey)
                        src == SOURCE_LINE -> !Instagram.isKey(it.conversationKey)
                        src == SOURCE_IG -> Instagram.isKey(it.conversationKey)
                        else -> true
                    }
                }
                .filter { !unreadOnly || it.hasUnread() }
                .sortedWith(
                    compareByDescending<ConversationSummary> { it.pinned }
                        .thenByDescending { if (sortMode == 1) it.hasUnread() else false }
                        .thenByDescending { it.lastTime }
                )
        }
    }
    val conversations = listsBySource[if (igEnabled) source.coerceIn(0, 2) else SOURCE_ALL]
    var sortMenuOpen by remember { mutableStateOf(false) }
    // H6：大標題的未讀數跟著目前分類算
    val unreadTotal = remember(inSource) {
        inSource.sumOf { if (it.unreadCount > 0) it.unreadCount else if (it.markedUnread) 1 else 0 }
    }
    val listState = rememberLazyListState()
    // K2：各分類各自記住捲動位置（「全部」跟沒開 IG 時共用同一個）
    val pageStates = listOf(listState, rememberLazyListState(), rememberLazyListState())

    var menuFor by remember { mutableStateOf<ConversationSummary?>(null) }
    var deleteFor by remember { mutableStateOf<ConversationSummary?>(null) }

    // 右上角 ⋮ 選單、編輯聊天列表（多選隱藏 / 刪除）
    var topMenuOpen by remember { mutableStateOf(false) }
    // 匯入 LINE 聊天記錄（完成後直接打開那個聊天室）
    val startImport = rememberLineImport(onImported = { onOpenConversation(it) })
    var editMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var confirmMultiDelete by remember { mutableStateOf(false) }
    fun exitEdit() {
        editMode = false
        selected.clear()
    }
    BackHandler(enabled = editMode) { exitEdit() }
    // 1.4.4 C2：編輯模式的按鈕列在膠囊上方，這時膠囊固定顯示
    LockNav(editMode)
    // 換分類時把收起的膠囊叫回來
    RevealNavOn(source, unreadOnly)
    val navCapsule = LocalNavCapsule.current

    // Y3：下拉大標題顯示「N 則未讀訊息」與「檢視」按鈕（只顯示有未讀的聊天室，再按一次恢復）
    val viewUnreadAction: (@Composable () -> Unit)? = if (unreadTotal > 0 || unreadOnly) {
        {
            FilledTonalButton(onClick = { unreadOnly = !unreadOnly }) {
                Text(stringResource(if (unreadOnly) R.string.large_show_all else R.string.large_view_unread))
            }
        }
    } else null
    LargeTitleScaffold(
        title = if (unreadTotal > 0) stringResource(R.string.large_unread_title, unreadTotal) else stringResource(R.string.nav_messages),
        action = viewUnreadAction,
        topBar = { titleAlpha ->
            if (editMode) {
                TopAppBar(colors = themedTopBarColors(), windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(onClick = { exitEdit() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    title = { Text(stringResource(R.string.chats_selected_count, selected.size)) }
                )
            } else {
                TopAppBar(colors = themedTopBarColors(), windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { FadingTitle(stringResource(R.string.nav_messages), titleAlpha) },
                    actions = {
                        // Y4：排序改成標題列右側的按鈕（原本點標題名稱）
                        Box {
                            IconButton(onClick = { sortMenuOpen = true }) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.conv_sort_cd))
                            }
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                listOf(0 to R.string.conv_sort_time, 1 to R.string.conv_sort_unread).forEach { (mode, label) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(label)) },
                                        trailingIcon = {
                                            if (sortMode == mode) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            sortMenuOpen = false
                                            scope.launch { settingsRepo.setConversationSort(mode) }
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_cd))
                        }
                        Box {
                            IconButton(onClick = { topMenuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more))
                            }
                            DropdownMenu(expanded = topMenuOpen, onDismissRequest = { topMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.conv_edit_list)) },
                                    onClick = {
                                        topMenuOpen = false
                                        selected.clear()
                                        editMode = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.import_menu)) },
                                    onClick = {
                                        topMenuOpen = false
                                        startImport()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.conv_mark_all_read)) },
                                    onClick = {
                                        topMenuOpen = false
                                        scope.launch {
                                            dao.markAllRead()
                                            conversations.forEach { MergedNotifier.cancel(context, it.conversationKey) }
                                            Toast.makeText(
                                                context, context.getString(R.string.conv_marked_all_read), Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
    ) {
    Scaffold(
        bottomBar = {
            if (editMode) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp).padding(bottom = navSpace()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        OutlinedButton(
                            enabled = selected.isNotEmpty(),
                            onClick = {
                                val keys = selected.toList()
                                scope.launch {
                                    keys.forEach { dao.setHidden(it, true) }
                                    exitEdit()
                                    Toast.makeText(context, context.getString(R.string.chat_hidden_toast), Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) { Text(stringResource(R.string.hide_selected, selected.size)) }
                        Button(
                            enabled = selected.isNotEmpty(),
                            onClick = { confirmMultiDelete = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) { Text(stringResource(R.string.delete_selected, selected.size)) }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
        // G3：開啟 Instagram 測試時，上方出現「全部／LINE／Instagram」分類按鈕
        // K2：左右滑動切換「全部／LINE／Instagram」，上方按鈕跟著同步
        val pagerState = if (igEnabled && !editMode) rememberPagerState(initialPage = source.coerceIn(0, 2)) { 3 } else null
        if (pagerState != null) {
            // N20：手指拖動時照畫面上過半的那一頁；放開後立刻用「將要停在哪一頁」，不等動畫停下來
            val dragged by pagerState.interactionSource.collectIsDraggedAsState()
            LaunchedEffect(pagerState) {
                snapshotFlow { if (dragged) pagerState.currentPage else pagerState.targetPage }
                    .collect { if (it != source) source = it }
            }
            SourceFilterRow(source) { target ->
                navCapsule?.reveal()
                scope.launch {
                    // N21：已經在這個分類時，再點一次回到清單最上面
                    if (target == source) pageStates[target].animateScrollToItem(0)
                    else pagerState.animateScrollToPage(target)
                }
            }
        }
        // F1：資料讀到之後才顯示清單，返回時停在原本的位置
        val convList: @Composable (List<ConversationSummary>, LazyListState, Boolean) -> Unit = { pageItems, pageListState, showBadge ->
        LazyColumn(
            state = pageListState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp + if (editMode) 0.dp else navSpace())
        ) {
            if (pageItems.isEmpty()) {
                item { EmptyState(stringResource(R.string.messages_empty), withArt = true) }
            }
            itemsIndexed(pageItems, key = { _, it -> it.conversationKey }) { index, raw ->
                // 小幫手：名稱與預覽照目前語言顯示
                val isHelper = HelperChat.isHelper(raw.conversationKey)
                val c = if (isHelper) raw.copy(
                    conversationTitle = stringResource(R.string.helper_name),
                    lastText = stringResource(R.string.helper_preview)
                ) else raw
                val isSelected = c.conversationKey in selected
                OneTimeTip(
                    Tips.CONV_LONG_PRESS,
                    stringResource(R.string.tip_conv_long_press),
                    enabled = index == 0 && !editMode
                ) {
                ListItem(
                    // X3：大螢幕兩欄時，右邊正在看的聊天室在清單中標示
                    colors = if (LocalPaneSelection.current == c.conversationKey)
                        ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    else ListItemDefaults.colors(),
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            if (editMode) {
                                if (isSelected) selected.remove(c.conversationKey) else selected.add(c.conversationKey)
                            } else {
                                onOpenConversation(c.conversationKey)
                            }
                        },
                        onLongClick = { if (!editMode) menuFor = c }
                    ),
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (editMode) {
                                Icon(
                                    if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            SourceBadge(c.conversationKey, show = showBadge) { Avatar(c.conversationTitle, c.isGroup, imageKey = c.conversationKey) }
                        }
                    },
                    headlineContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                c.conversationTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isHelper) {
                                Spacer(Modifier.width(6.dp))
                                OfficialBadge()
                            }
                            if (c.muted) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Filled.NotificationsOff,
                                    contentDescription = stringResource(R.string.cd_muted),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (c.pinned) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = stringResource(R.string.cd_pinned),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    supportingContent = {
                        val draftText = draftMap[c.conversationKey]
                        when {
                            draftText != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.conv_draft_prefix),
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                                Text(draftText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            !isHelper && c.inputDraft.isNotBlank() -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(c.inputDraft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            else -> {
                                // H7：只有圖片沒有文字時顯示「已分享圖片」
                                val preview = if (c.lastText.isBlank() && !c.lastAttachments.isNullOrBlank()) {
                                    stringResource(R.string.preview_shared_image)
                                } else c.lastText
                                Text(
                                text = if (c.isGroup && !isHelper) "${c.lastSender}: $preview" else preview,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            }
                        }
                    },
                    trailingContent = {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatTime(c.lastTime),
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLineTheme.current?.listTimeColor ?: Color.Unspecified
                            )
                            Spacer(Modifier.height(6.dp))
                            // 未讀數字；沒有數字但被標示為未讀時顯示「N」
                            if (c.unreadCount > 0) UnreadBadge(if (c.unreadCount > 99) "99+" else c.unreadCount.toString())
                            else if (c.markedUnread) UnreadBadge("N")
                        }
                    }
                )
                }
            }
        }
        }
        if (loadedConversations == null) {
            LoadingState()
        } else {
            if (pagerState != null) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    // 來源小圖示只在「全部」那一頁顯示，跟著頁面一起滑動
                    convList(listsBySource[page], pageStates[page], page == SOURCE_ALL)
                }
            } else {
                convList(conversations, listState, igEnabled && source == SOURCE_ALL)
            }
        }
    }
    }}

    // 長按選單：隱藏 / 關閉提醒 / 釘選 / 刪除
    menuFor?.let { c ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(c.conversationTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    // 有未讀（數字或 N）→ 標示為已讀；沒有 → 標示為未讀
                    MenuOption(stringResource(if (c.hasUnread()) R.string.chat_action_mark_read else R.string.chat_action_mark_unread)) {
                        menuFor = null
                        scope.launch {
                            if (c.hasUnread()) {
                                dao.markRead(c.conversationKey)
                                MergedNotifier.cancel(context, c.conversationKey)
                            } else dao.markUnread(c.conversationKey)
                        }
                    }
                    MenuOption(stringResource(R.string.chat_action_hide)) {
                        menuFor = null
                        scope.launch {
                            dao.setHidden(c.conversationKey, true)
                            Toast.makeText(context, context.getString(R.string.chat_hidden_toast), Toast.LENGTH_SHORT).show()
                        }
                    }
                    MenuOption(stringResource(if (c.muted) R.string.chat_action_unmute else R.string.chat_action_mute)) {
                        menuFor = null
                        scope.launch {
                            dao.setMuted(c.conversationKey, !c.muted)
                            if (!c.muted) MergedNotifier.cancel(context, c.conversationKey)
                        }
                    }
                    MenuOption(stringResource(if (c.pinned) R.string.chat_action_unpin else R.string.chat_action_pin)) {
                        menuFor = null
                        scope.launch { dao.setPinned(c.conversationKey, !c.pinned) }
                    }
                    MenuOption(stringResource(R.string.chat_action_delete), destructive = true) {
                        menuFor = null
                        deleteFor = c
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // 編輯聊天列表：多選刪除的確認
    if (confirmMultiDelete) {
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.chat_delete_multi_msg, selected.size),
            destructive = true,
            onConfirm = {
                confirmMultiDelete = false
                val keys = selected.toList()
                scope.launch {
                    keys.forEach {
                        dao.deleteConversation(it)
                        MergedNotifier.cancel(context, it)
                        BackgroundStore.clear(context, it)
                    }
                    exitEdit()
                }
            },
            onDismiss = { confirmMultiDelete = false }
        )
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

/** 未讀數字：實心橢圓底，跟 LINE 的未讀樣式一樣；顏色用配色的「輔色」（1.4.0） */
@Composable
private fun UnreadBadge(label: String) {
    val t = LocalLineTheme.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (t != null) t.badgeBackground ?: MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
        contentColor = if (t != null) t.badgeText ?: MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = 22.dp)
                .padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MenuOption(label: String, destructive: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}
