package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import com.mokuyueh.msgboxkeeper2026.data.LineAlbum
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.LinkFinder
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.Attachment
import com.mokuyueh.msgboxkeeper2026.data.Attachments
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.LinkPreviewStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.launch
import java.util.Calendar

/** 資料夾裡的一個項目：某則收藏裡的一個附件，或一個連結 */
private data class FolderItem(
    val message: MessageEntity,
    val attachment: Attachment?,
    val url: String?
) {
    val time get() = message.timestamp
    val type: FolderType
        get() = when {
            url != null -> FolderType.LINK
            attachment?.kind == Attachment.Kind.IMAGE -> FolderType.PHOTO
            attachment?.kind == Attachment.Kind.VIDEO -> FolderType.VIDEO
            else -> FolderType.FILE
        }
}

private enum class FolderType(val labelRes: Int) {
    PHOTO(R.string.keep_type_photo),
    VIDEO(R.string.keep_type_video),
    FILE(R.string.keep_type_file),
    LINK(R.string.keep_type_link)
}

/**
 * 收藏資料夾：像小型檔案總管，列出收藏裡的照片、影片、檔案與連結（純文字不列入）。
 * 一般聊天室的「檔案」也用這個畫面（conversationKey＝那個聊天室）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepFolderScreen(
    onBack: () -> Unit,
    onShowInChat: (Long) -> Unit,
    conversationKey: String = KeepStore.KEY,
    onOpenAlbumSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).messageDao() }
    val isKeep = KeepStore.isKeep(conversationKey)
    val messages by remember(conversationKey) { dao.observeConversation(conversationKey) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val chatTitle = messages.lastOrNull()?.conversationTitle.orEmpty()
    var byDate by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var hideMissing by remember { mutableStateOf(KeepPrefs.hideMissing(context)) }
    var topMenu by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }

    val all = remember(messages) {
        messages.flatMap { m ->
            // 1.3.3.1 M2：IG 分享縮圖只是預覽，不列入檔案頁
            val atts = if (m.isIgPreview()) emptyList() else Attachments.decode(m.attachments).map { FolderItem(m, it, null) }
            val link = LinkFinder.firstUrl(m.text)?.let { listOf(FolderItem(m, null, it)) }.orEmpty()
            atts + link
        }.sortedByDescending { it.time }
    }
    // 原檔還在不在（相簿裡刪掉的照片影片）
    val missing by produceState(initialValue = emptySet<FolderItem>(), all, resumeTick) {
        value = all.filter { it.attachment != null && !KeepStore.exists(context, it.attachment) }.toSet()
    }
    val visible = remember(all, missing, hideMissing) { if (hideMissing) all.filterNot { it in missing } else all }
    val shown = remember(visible, filter) { filter?.let { f -> visible.filter { it.type.name == f } } ?: visible }

    var viewing by remember { mutableStateOf<ViewerItem?>(null) }
    // LINE 聊天室相簿（實驗室開啟、而且是有 LINE 聊天室編號的聊天室才有這個分頁）
    val albumChatId = remember(conversationKey) { if (isKeep) null else ShizukuReader.chatIdOf(conversationKey) }
    val showAlbum = albumChatId != null && remember { LineAlbum.enabled(context) }
    var albumTab by rememberSaveable { mutableIntStateOf(0) }
    var missingFor by remember { mutableStateOf<FolderItem?>(null) }
    var menuFor by remember { mutableStateOf<FolderItem?>(null) }
    var deleteFor by remember { mutableStateOf<FolderItem?>(null) }

    fun open(item: FolderItem) {
        val a = item.attachment
        when {
            item.url != null -> runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            a == null -> Unit
            item in missing -> missingFor = item
            a.kind == Attachment.Kind.IMAGE -> viewing = ViewerItem(item.message, a)
            else -> openWithOtherApp(context, a)
        }
    }

    fun remove(item: FolderItem) {
        scope.launch {
            val a = item.attachment
            if (a != null) KeepStore.removeAttachment(context, item.message, a)
            else KeepStore.delete(context, listOf(item.message))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = themedTopBarColors(),
                modifier = Modifier.themeHeader(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                title = {
                    if (isKeep) Text(stringResource(R.string.keep_folder_title))
                    else Column {
                        Text(stringResource(R.string.chat_files_title), maxLines = 1)
                        if (chatTitle.isNotEmpty()) {
                            Text(chatTitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                actions = {
                    if (hideMissing) {
                        Box {
                            IconButton(onClick = { topMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more)) }
                            DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.keep_show_missing)) },
                                    onClick = {
                                        topMenu = false
                                        hideMissing = false
                                        KeepPrefs.setHideMissing(context, false)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
      Column(Modifier.fillMaxSize().padding(padding)) {
        if (showAlbum) {
            TabRow(selectedTabIndex = albumTab) {
                Tab(selected = albumTab == 0, onClick = { albumTab = 0 }, text = { Text(stringResource(R.string.chat_files_title)) })
                Tab(selected = albumTab == 1, onClick = { albumTab = 1 }, text = { Text(stringResource(R.string.la_tab_album)) })
            }
        }
        if (showAlbum && albumTab == 1 && albumChatId != null) {
            LineAlbumPane(albumChatId, chatTitle, onOpenAlbumSettings, Modifier.weight(1f).navigationBarsPadding())
        } else LazyColumn(
            Modifier
                .weight(1f)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    SegmentedButton(selected = !byDate, onClick = { byDate = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text(stringResource(R.string.keep_by_type))
                    }
                    SegmentedButton(selected = byDate, onClick = { byDate = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text(stringResource(R.string.keep_by_date))
                    }
                }
            }
            if (!byDate) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.keep_type_all)) })
                        FolderType.entries.forEach { t ->
                            val n = visible.count { it.type == t }
                            FilterChip(
                                selected = filter == t.name,
                                onClick = { filter = t.name },
                                label = { Text(stringResource(t.labelRes) + " " + n) }
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                item { EmptyState(stringResource(R.string.keep_folder_empty)) }
            }
            val sections: List<Pair<String?, List<FolderItem>>> = if (byDate) {
                shown.groupBy { monthKey(it.time) }.toList().map { (k, v) -> monthLabel(k) to v }
            } else listOf(null to shown)
            sections.forEach { (label, list) ->
                if (label != null) item(key = "m-$label") { SectionTitle(label) }
                val visual = list.filter { it.type == FolderType.PHOTO || it.type == FolderType.VIDEO }
                val files = list.filter { it.type == FolderType.FILE }
                val links = list.filter { it.type == FolderType.LINK }
                if (visual.isNotEmpty()) {
                    if (!byDate && filter == null) item { SectionTitle(stringResource(R.string.keep_sec_media)) }
                    visual.chunked(4).forEach { rowItems ->
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                rowItems.forEach { fi -> GridCell(fi, fi in missing, Modifier.weight(1f), onClick = { open(fi) }, onLongClick = { menuFor = fi }) }
                                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (files.isNotEmpty()) {
                    if (!byDate && filter == null) item { SectionTitle(stringResource(R.string.keep_type_file)) }
                    items(files) { fi -> ListRow(fi, onClick = { open(fi) }, onLongClick = { menuFor = fi }) }
                }
                if (links.isNotEmpty()) {
                    if (!byDate && filter == null) item { SectionTitle(stringResource(R.string.keep_type_link)) }
                    items(links) { fi -> ListRow(fi, onClick = { open(fi) }, onLongClick = { menuFor = fi }) }
                }
            }
        }
      }
    }

    viewing?.let { start ->
        // 放大看圖：可以左右滑動看這裡所有的照片；刪除只刪記錄
        val source = remember(messages) { ViewerSource(viewerItems(messages), allowDeleteOriginal = isKeep) { item -> scope.launch { KeepStore.removeAttachment(context, item.message, item.attachment) } } }
        CompositionLocalProvider(LocalViewerSource provides source) { ImageViewerDialog(start) { viewing = null } }
    }
    missingFor?.let { fi ->
        MissingFileDialog(
            fi.attachment?.kind ?: Attachment.Kind.IMAGE,
            showHideOption = true,
            onDismiss = { missingFor = null; hideMissing = KeepPrefs.hideMissing(context) },
            onDelete = { missingFor = null; hideMissing = KeepPrefs.hideMissing(context); remove(fi) }
        )
    }
    menuFor?.let { fi ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    FolderMenuOption("💬 " + stringResource(R.string.keep_show_in_chat)) { menuFor = null; onShowInChat(fi.message.id) }
                    FolderMenuOption("↗ " + stringResource(R.string.keep_share)) {
                        menuFor = null
                        val a = fi.attachment
                        if (a != null) shareAttachment(context, a)
                        else runCatching {
                            context.startActivity(
                                Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, fi.url), null)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                    // 一般聊天室的連結是對方傳來的訊息本身，不從這裡刪除
                    if (isKeep || fi.attachment != null) {
                        FolderMenuOption("🗑 " + stringResource(R.string.chat_action_delete), destructive = true) { menuFor = null; deleteFor = fi }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    deleteFor?.let { fi ->
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.keep_folder_delete_msg),
            destructive = true,
            onConfirm = { deleteFor = null; remove(fi) },
            onDismiss = { deleteFor = null }
        )
    }
}

private fun monthKey(t: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = t }
    return c.get(Calendar.YEAR) * 100 + c.get(Calendar.MONTH)
}

private fun monthLabel(key: Int): String {
    val c = Calendar.getInstance().apply { clear(); set(key / 100, key % 100, 1) }
    val locale = displayLocale()
    return java.text.SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale).format(c.time)
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridCell(fi: FolderItem, isMissing: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    val a = fi.attachment ?: return
    val m = modifier
        .aspectRatio(1f)
        .clip(RoundedCornerShape(6.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    if (isMissing) MissingMediaBox(m) else MediaThumb(KeepStore.uriOf(context, a), a.kind, m, 110.dp, a.durationMs)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListRow(fi: FolderItem, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    val a = fi.attachment
    val preview = remember(fi.url) { fi.url?.let { LinkPreviewStore.cached(context, it) } }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (a != null) FileBadge(a) else {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                a?.name ?: preview?.title ?: fi.url.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = if (a != null) listOf(formatSize(context, a.size), formatDay(fi.time)).filter { it.isNotEmpty() }.joinToString(" · ")
            else listOf(Uri.parse(fi.url).host.orEmpty(), formatDay(fi.time)).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun FolderMenuOption(label: String, destructive: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}
