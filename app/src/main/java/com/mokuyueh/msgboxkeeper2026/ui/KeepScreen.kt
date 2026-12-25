package com.mokuyueh.msgboxkeeper2026.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import com.mokuyueh.msgboxkeeper2026.ui.theme.ChatTextScope
import com.mokuyueh.msgboxkeeper2026.LineLauncher
import com.mokuyueh.msgboxkeeper2026.LineNotificationListener
import com.mokuyueh.msgboxkeeper2026.data.Attachments
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.launch

/** 選取模式要做什麼：刪除、分享、傳送至 LINE */
private enum class KeepSelect { DELETE, SHARE, LINE }

private sealed class KeepRow(val key: String) {
    class Day(val label: String) : KeepRow("day-$label")
    class Item(val message: MessageEntity) : KeepRow("msg-${message.id}")
}

/**
 * 收藏（Keep）：自己跟自己聊天的聊天室，用來存文字、照片、影片與檔案，內容都顯示在右邊。
 * inTab＝放在底部導覽列的「收藏」分頁（沒有返回鍵）；從搜尋結果打開時是一般頁面（有返回鍵）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepScreen(
    inTab: Boolean,
    focusMessageId: Long = -1L,
    onBack: () -> Unit = {},
    onOpenFolder: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val dao = remember { AppDatabase.get(context).messageDao() }
    val messages by remember { dao.observeConversation(KeepStore.KEY) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val rows = remember(messages) {
        buildList<KeepRow> {
            var lastDay = ""
            messages.forEach { m ->
                val day = formatDay(m.timestamp)
                if (day != lastDay) { add(KeepRow.Day(day)); lastDay = day }
                add(KeepRow.Item(m))
            }
        }
    }
    val listState = rememberLazyListState()
    var menuFor by remember { mutableStateOf<MessageEntity?>(null) }
    var editFor by remember { mutableStateOf<MessageEntity?>(null) }
    var deleteFor by remember { mutableStateOf<List<MessageEntity>?>(null) }
    var topMenu by remember { mutableStateOf(false) }
    var showBgEditor by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectFor by remember { mutableStateOf(KeepSelect.DELETE) }
    val selected = remember { mutableStateListOf<Long>() }
    fun exitSelection() { selectionMode = false; selected.clear() }
    BackHandler(enabled = selectionMode) { exitSelection() }

    // 打開時捲到最新（或搜尋結果那一則）；新增內容時跟著捲到底
    var initialScrollDone by remember { mutableStateOf(false) }
    LaunchedEffect(rows.size) {
        if (rows.isEmpty()) return@LaunchedEffect
        val target = if (!initialScrollDone && focusMessageId >= 0) {
            rows.indexOfFirst { it is KeepRow.Item && it.message.id == focusMessageId }.takeIf { it >= 0 } ?: rows.lastIndex
        } else rows.lastIndex
        if (initialScrollDone) listState.animateScrollToItem(target) else listState.scrollToItem(target)
        initialScrollDone = true
    }

    // 1.4.4 C2：打字框在膠囊上方，這個分頁的膠囊固定顯示
    LockNav(true)
    val capsule = navSpace()
    val imeBottom = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    // 打字框（含圖片格子、鍵盤）的高度：內容底部留出這麼多空間，打字框變高時內容跟著上移
    var bottomBarPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var prev = -1
        snapshotFlow { bottomBarPx }.collect { h ->
            if (prev > 0 && h != prev) runCatching { listState.scrollBy((h - prev).toFloat()) }
            prev = h
        }
    }
    val bottomBarDp = with(LocalDensity.current) { bottomBarPx.toDp() }
    // 放大看圖：可以左右滑動看收藏裡所有的照片；刪除只刪記錄
    // 收藏的刪除可以選「刪除原始檔案」
    val viewerSource = remember(messages) {
        ViewerSource(viewerItems(messages), allowDeleteOriginal = true) { item ->
            scope.launch { KeepStore.removeAttachment(context, item.message, item.attachment) }
        }
    }

    CompositionLocalProvider(LocalViewerSource provides viewerSource) {
    // 1.4.4.1：整頁打開時（從小視窗、通知進來）要有底色，滑動時才不會透出後面的頁面
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (selectionMode) {
            TopAppBar(
                colors = themedTopBarColors(),
                modifier = Modifier.themeHeader(),
                navigationIcon = {
                    IconButton(onClick = { exitSelection() }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel)) }
                },
                title = {
                    Text(
                        if (selectFor == KeepSelect.DELETE) stringResource(R.string.selected_count, selected.size)
                        else stringResource(R.string.select_messages)
                    )
                }
            )
        } else {
            TopAppBar(
                colors = themedTopBarColors(),
                modifier = Modifier.themeHeader(),
                navigationIcon = {
                    if (!inTab) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                        }
                    }
                },
                title = { Text(stringResource(R.string.keep_title_lab)) },
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_cd)) }
                    IconButton(onClick = onOpenFolder) { Icon(Icons.Filled.FolderOpen, contentDescription = stringResource(R.string.keep_folder_title)) }
                    Box {
                        IconButton(onClick = { topMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more)) }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.keep_select_delete)) },
                                onClick = { topMenu = false; selected.clear(); selectFor = KeepSelect.DELETE; selectionMode = true }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.bg_menu)) },
                                onClick = { topMenu = false; showBgEditor = true }
                            )
                        }
                    }
                }
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            ChatBackground(KeepStore.KEY, Modifier.matchParentSize())
            ChatTextScope {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp + bottomBarDp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (rows.isEmpty()) item { EmptyState(stringResource(R.string.keep_empty)) }
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is KeepRow.Day -> DayHeader(row.label)
                            is KeepRow.Item -> {
                                val m = row.message
                                MessageBubble(
                                    message = m,
                                    showSender = false,
                                    highlighted = m.id == focusMessageId,
                                    selectionMode = selectionMode,
                                    selected = m.id in selected,
                                    onClick = { if (selectionMode) { if (m.id in selected) selected.remove(m.id) else selected.add(m.id) } },
                                    onLongClick = { if (!selectionMode) menuFor = m },
                                    onDeleteMissing = { a -> scope.launch { KeepStore.removeAttachment(context, m, a) } }
                                )
                            }
                        }
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomBarPx = it.height }
                    .then(if (capsule > 0.dp) Modifier.background(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)) else Modifier)
                    // 鍵盤打開時由打字框自己讓開鍵盤，不用再加膠囊的空間
                    .padding(bottom = (capsule - imeBottom).coerceAtLeast(0.dp))
            ) {
                if (selectionMode) {
                    Surface(tonalElevation = 3.dp) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(if (inTab) Modifier else Modifier.navigationBarsPadding())
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when (selectFor) {
                                KeepSelect.DELETE -> Button(
                                    onClick = { deleteFor = messages.filter { it.id in selected } },
                                    enabled = selected.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) { Text(stringResource(R.string.delete_selected, selected.size)) }
                                // 分享／傳送至 LINE：像 LINE 的「選擇訊息」，選好後才跳轉
                                KeepSelect.SHARE, KeepSelect.LINE -> Button(
                                    onClick = {
                                        shareKeep(context, messages.filter { it.id in selected }, toLine = selectFor == KeepSelect.LINE)
                                        exitSelection()
                                    },
                                    enabled = selected.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = if (selectFor == KeepSelect.LINE) ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF06C755),
                                        contentColor = Color.White
                                    ) else ButtonDefaults.buttonColors()
                                ) {
                                    Text(
                                        stringResource(
                                            if (selectFor == KeepSelect.LINE) R.string.keep_send_line_n else R.string.keep_share_n,
                                            selected.size
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ChatInputBar(KeepStore.KEY, refreshKey = messages.size, keep = true, inTab = inTab)
                }
            }
        }
    }
    }

    // ── 長按選單：複製／編輯／刪除 ──
    menuFor?.let { m ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    if (m.text.isNotBlank()) {
                        KeepMenuOption(stringResource(R.string.msg_copy)) {
                            menuFor = null
                            clipboard.setText(AnnotatedString(m.text))
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                            }
                        }
                        KeepMenuOption(stringResource(R.string.keep_edit)) {
                            menuFor = null
                            editFor = m
                        }
                    }
                    // 分享／傳送至 LINE：進入「選擇訊息」，這一則先勾好
                    KeepMenuOption(stringResource(R.string.keep_share)) {
                        menuFor = null
                        selected.clear(); selected.add(m.id)
                        selectFor = KeepSelect.SHARE
                        selectionMode = true
                    }
                    KeepMenuOption(stringResource(R.string.keep_send_line)) {
                        menuFor = null
                        selected.clear(); selected.add(m.id)
                        selectFor = KeepSelect.LINE
                        selectionMode = true
                    }
                    KeepMenuOption(stringResource(R.string.chat_action_delete)) {
                        menuFor = null
                        deleteFor = listOf(m)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    editFor?.let { m ->
        var value by remember(m.id) { mutableStateOf(m.text) }
        AlertDialog(
            onDismissRequest = { editFor = null },
            title = { Text(stringResource(R.string.keep_edit)) },
            text = { DoubleTapSelect { OutlinedTextField(value = value, onValueChange = { value = it }, modifier = Modifier.fillMaxWidth()) } },
            confirmButton = {
                TextButton(
                    enabled = value.isNotBlank() || m.attachments != null,
                    onClick = {
                        editFor = null
                        scope.launch { dao.updateText(m.id, value.trim()) }
                    }
                ) { Text(stringResource(R.string.keep_edit_save)) }
            },
            dismissButton = { TextButton(onClick = { editFor = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    deleteFor?.let { list ->
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.keep_delete_msg, list.size),
            destructive = true,
            onConfirm = {
                deleteFor = null
                scope.launch {
                    KeepStore.delete(context, list)
                    exitSelection()
                }
            },
            onDismiss = { deleteFor = null }
        )
    }

    if (showBgEditor) BackgroundEditorDialog(KeepStore.KEY) { showBgEditor = false }
}

@Composable
private fun KeepMenuOption(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * 把選好的收藏分享出去：文字依時間接在一起，照片影片檔案一起帶上。
 * toLine＝直接交給 LINE 的「選擇傳送對象」；LINE 同時給文字和檔案時常常只收檔案，
 * 所以這時文字改成自動複製，請使用者到 LINE 貼上。
 */
private fun shareKeep(context: Context, list: List<MessageEntity>, toLine: Boolean) {
    val sorted = list.sortedWith(compareBy({ it.timestamp }, { it.id }))
    val text = sorted.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
    val atts = sorted.flatMap { Attachments.decode(it.attachments) }
    val uris = atts.mapNotNull { KeepStore.uriOf(context, it) }
    val mimes = atts.map { it.mime ?: "*/*" }.distinct()
    val mime = when {
        mimes.size == 1 -> mimes[0]
        mimes.all { it.startsWith("image/") } -> "image/*"
        mimes.all { it.startsWith("video/") } -> "video/*"
        else -> "*/*"
    }
    if (toLine) {
        if (uris.isEmpty()) {
            if (!LineLauncher.shareText(context, text)) {
                Toast.makeText(context, context.getString(R.string.line_not_installed), Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (LineLauncher.shareMedia(context, uris, "", mime)) {
            if (text.isNotEmpty()) {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("MsgBox", text))
                Toast.makeText(context, context.getString(R.string.keep_text_copied), Toast.LENGTH_LONG).show()
            }
        } else {
            val installed = LineLauncher.launchIntent(context, LineNotificationListener.LINE_PACKAGE) != null
            Toast.makeText(
                context,
                context.getString(if (installed) R.string.line_cannot_receive else R.string.line_not_installed),
                Toast.LENGTH_SHORT
            ).show()
        }
        return
    }
    // 一般分享：Android 的分享選單
    val intent = when {
        uris.isEmpty() -> Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        uris.size == 1 -> Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uris[0])
        else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType(mime).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    if (uris.isNotEmpty()) {
        if (text.isNotEmpty()) intent.putExtra(Intent.EXTRA_TEXT, text)
        val clip = ClipData.newRawUri(null, uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
